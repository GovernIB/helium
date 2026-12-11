package es.caib.helium.flowable;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.flowable.bpmn.model.Activity;
import org.flowable.bpmn.model.BoundaryEvent;
import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowNode;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.common.engine.impl.util.CollectionUtil;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.FlowableEngineAgenda;
import org.flowable.engine.FlowableEngineAgendaFactory;
import org.flowable.engine.impl.agenda.ContinueProcessOperation;
import org.flowable.engine.impl.agenda.DefaultFlowableEngineAgenda;
import org.flowable.engine.impl.agenda.TakeOutgoingSequenceFlowsOperation;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;

/**
 * Agenda de Flowable que permet sortir d'una activitat per una transició concreta.
 *
 * <p>Amb jBPM 3 una tasca es completava indicant la transició de sortida. En BPMN, quan una activitat acaba,
 * Flowable segueix tots els <i>sequence flows</i> de sortida que no tenen condició o que la compleixen. Per
 * mantenir el comportament de Helium, abans de completar la tasca es registra al context de la comanda quin
 * <i>sequence flow</i> ha triat l'usuari per a l'execució de la tasca ({@link #seleccionarTransicio}). Quan
 * l'activitat surt, aquesta agenda només segueix aquell flux, sense avaluar-ne la condició (ha estat una
 * elecció explícita de l'usuari).</p>
 *
 * <p>La resta del comportament de sortida és el de Flowable: s'executen els <i>listeners</i> de fi
 * d'activitat, es registra la fi a l'historial, s'eliminen els esdeveniments de frontera i es respecta
 * l'<i>asynchronous leave</i>.</p>
 *
 * <p>També permet que el retrocés entri a una activitat multiinstància creant-ne només l'execució arrel
 * ({@link #crearNomesArrelMultiinstancia}): les instàncies les crea el retrocés tal com eren a la foto, sense executar
 * les activitats que hi hagi abans de la primera espera (p. ex. handlers a l'inici d'un subprocés). I que entri a una
 * activitat de crida sense iniciar-ne un subprocés nou ({@link #substituirEntradaCrida}), per reactivar-hi el de la
 * foto.</p>
 */
public class HeliumFlowableEngineAgenda extends DefaultFlowableEngineAgenda {

	/** Atribut del context de la comanda amb el mapa {@code executionId → SequenceFlow} triat. */
	static final String ATRIBUT_TRANSICIONS = "helium.transicionsSeleccionades";

	/** Atribut del context de la comanda amb les activitats multiinstància de les quals només s'ha de crear l'arrel. */
	static final String ATRIBUT_ARRELS_MULTIINSTANCIA = "helium.arrelsMultiinstancia";

	/** Atribut del context de la comanda amb el que s'ha de fer en entrar a cada activitat de crida, en lloc d'executar-la. */
	static final String ATRIBUT_ENTRADES_CRIDA = "helium.entradesCrida";

	public HeliumFlowableEngineAgenda(CommandContext commandContext) {
		super(commandContext);
	}

	/**
	 * Dins la mateixa comanda, quan una execució entri a una d'aquestes activitats multiinstància (un cop per
	 * aparició a la llista), només se'n crea l'execució arrel amb els seus events de frontera, sense instàncies.
	 */
	@SuppressWarnings("unchecked")
	public static void crearNomesArrelMultiinstancia(CommandContext commandContext, Collection<String> activitats) {
		List<String> pendents = (List<String>) commandContext.getAttribute(ATRIBUT_ARRELS_MULTIINSTANCIA);
		if (pendents == null) {
			pendents = new java.util.ArrayList<>();
			commandContext.addAttribute(ATRIBUT_ARRELS_MULTIINSTANCIA, pendents);
		}
		pendents.addAll(activitats);
	}

	/**
	 * Dins la mateixa comanda, quan una execució entri a aquesta activitat de crida (no multiinstància), no se n'inicia
	 * cap subprocés: l'execució queda activa a l'activitat i es passa a l'acció (un cop per crida a aquest mètode).
	 */
	@SuppressWarnings("unchecked")
	public static void substituirEntradaCrida(CommandContext commandContext, String activitat, Consumer<ExecutionEntity> accio) {
		Map<String, Deque<Consumer<ExecutionEntity>>> entrades = (Map<String, Deque<Consumer<ExecutionEntity>>>) commandContext
			.getAttribute(ATRIBUT_ENTRADES_CRIDA);
		if (entrades == null) {
			entrades = new HashMap<>();
			commandContext.addAttribute(ATRIBUT_ENTRADES_CRIDA, entrades);
		}
		entrades.computeIfAbsent(activitat, a -> new ArrayDeque<>()).add(accio);
	}

	@Override
	@SuppressWarnings("unchecked")
	public void planContinueProcessOperation(ExecutionEntity execution) {
		List<String> pendents = (List<String>) commandContext.getAttribute(ATRIBUT_ARRELS_MULTIINSTANCIA);
		Map<String, Deque<Consumer<ExecutionEntity>>> entrades = (Map<String, Deque<Consumer<ExecutionEntity>>>) commandContext
			.getAttribute(ATRIBUT_ENTRADES_CRIDA);
		FlowElement element = execution != null ? execution.getCurrentFlowElement() : null;
		Deque<Consumer<ExecutionEntity>> accions = entrades != null && element instanceof CallActivity
				&& !((CallActivity) element).hasMultiInstanceLoopCharacteristics()
				? entrades.get(element.getId())
				: null;
		if (accions != null && !accions.isEmpty()) {
			// El canvi d'estat de Flowable ja n'ha registrat l'inici i n'ha creat els events de frontera
			Consumer<ExecutionEntity> accio = accions.poll();
			planOperation(() -> {
				execution.setActive(true);
				accio.accept(execution);
			}, execution);
		} else if (pendents != null
				&& element instanceof Activity
				&& ((Activity) element).hasMultiInstanceLoopCharacteristics()
				&& pendents.remove(element.getId())) {
			planOperation(new CrearArrelMultiinstanciaOperation(commandContext, execution), execution);
		} else {
			super.planContinueProcessOperation(execution);
		}
	}

	/**
	 * Indica que, quan l'execució surti de l'activitat on és ara, ha de seguir només el flux indicat. Només
	 * té efecte dins la mateixa comanda de Flowable.
	 */
	@SuppressWarnings("unchecked")
	public static void seleccionarTransicio(
			CommandContext commandContext,
			String executionId,
			SequenceFlow transicio) {
		Map<String, SequenceFlow> transicions = (Map<String, SequenceFlow>) commandContext.getAttribute(ATRIBUT_TRANSICIONS);
		if (transicions == null) {
			transicions = new HashMap<>();
			commandContext.addAttribute(ATRIBUT_TRANSICIONS, transicions);
		}
		transicions.put(executionId, transicio);
	}

	@Override
	public void planTakeOutgoingSequenceFlowsOperation(ExecutionEntity execution, boolean evaluateConditions) {
		SequenceFlow transicio = consumirTransicio(execution);
		if (transicio != null) {
			planOperation(new SortirPerTransicioOperation(commandContext, execution, transicio, false), execution);
		} else {
			super.planTakeOutgoingSequenceFlowsOperation(execution, evaluateConditions);
		}
	}

	@Override
	public void planTakeOutgoingSequenceFlowsSynchronousOperation(ExecutionEntity execution, boolean evaluateConditions) {
		SequenceFlow transicio = consumirTransicio(execution);
		if (transicio != null) {
			planOperation(new SortirPerTransicioOperation(commandContext, execution, transicio, true), execution);
		} else {
			super.planTakeOutgoingSequenceFlowsSynchronousOperation(execution, evaluateConditions);
		}
	}

	/** Retorna (i esborra) la transició seleccionada si l'execució surt de l'activitat origen d'aquesta. */
	@SuppressWarnings("unchecked")
	private SequenceFlow consumirTransicio(ExecutionEntity execution) {
		Map<String, SequenceFlow> transicions = (Map<String, SequenceFlow>) commandContext.getAttribute(ATRIBUT_TRANSICIONS);
		if (transicions == null || execution == null) {
			return null;
		}
		SequenceFlow transicio = transicions.get(execution.getId());
		FlowElement actual = execution.getCurrentFlowElement();
		if (transicio == null || !(actual instanceof FlowNode) || !actual.getId().equals(transicio.getSourceRef())) {
			return null;
		}
		transicions.remove(execution.getId());
		return transicio;
	}

	/** Factoria que registra l'agenda a la configuració del motor. */
	public static class Factory implements FlowableEngineAgendaFactory {
		@Override
		public FlowableEngineAgenda createAgenda(CommandContext commandContext) {
			return new HeliumFlowableEngineAgenda(commandContext);
		}
	}

	/**
	 * Entrada a una activitat multiinstància que només en crea l'execució arrel i els events de frontera, com
	 * {@code ContinueProcessOperation}, però sense executar-ne el comportament (que crearia i iniciaria les instàncies).
	 */
	static class CrearArrelMultiinstanciaOperation extends ContinueProcessOperation {

		CrearArrelMultiinstanciaOperation(CommandContext commandContext, ExecutionEntity execution) {
			super(commandContext, execution);
		}

		@Override
		protected void continueThroughFlowNode(FlowNode flowNode) {
			execution.setActive(true);
			if (!hasMultiInstanceRootExecution(execution, flowNode)) {
				execution = createMultiInstanceRootExecution(execution);
			}
			List<BoundaryEvent> boundaryEvents = ((Activity) flowNode).getBoundaryEvents();
			if (CollectionUtil.isNotEmpty(boundaryEvents)) {
				List<ExecutionEntity> boundaryEventExecutions = createBoundaryEvents(boundaryEvents, execution);
				executeBoundaryEvents(boundaryEvents, boundaryEventExecutions);
			}
		}
	}

	/** Operació de sortida que només segueix la transició seleccionada. */
	static class SortirPerTransicioOperation extends TakeOutgoingSequenceFlowsOperation {

		private final SequenceFlow transicio;

		SortirPerTransicioOperation(
				CommandContext commandContext,
				ExecutionEntity execution,
				SequenceFlow transicio,
				boolean forcedSynchronous) {
			super(commandContext, execution, false, forcedSynchronous);
			this.transicio = transicio;
		}

		@Override
		protected void handleAsynchronousLeave(FlowElement currentFlowElement, FlowNode sourceFlowNode) {
			// El job de sortida asíncrona continuarà directament per la transició seleccionada
			super.handleAsynchronousLeave(transicio, sourceFlowNode);
		}

		@Override
		protected void leaveFlowNode(FlowNode flowNode) {
			execution.setCurrentFlowElement(transicio);
			execution.setActive(false);
			agenda.planContinueProcessOperation(execution);
		}
	}

}
