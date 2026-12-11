package es.caib.helium.flowable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.flowable.bpmn.model.Activity;
import org.flowable.bpmn.model.BoundaryEvent;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.CompensateEventDefinition;
import org.flowable.bpmn.model.EventSubProcess;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowElementsContainer;
import org.flowable.bpmn.model.MultiInstanceLoopCharacteristics;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.bpmn.model.ValuedDataObject;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.impl.delegate.ActivityBehavior;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;
import org.flowable.engine.impl.persistence.entity.ExecutionEntityManager;
import org.flowable.engine.impl.util.CommandContextUtil;
import org.flowable.engine.impl.util.ProcessDefinitionUtil;
import org.flowable.engine.impl.util.TaskHelper;
import org.flowable.engine.impl.variable.ParallelMultiInstanceLoopVariable;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.flowable.task.service.impl.persistence.entity.TaskEntity;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Foto i restauració de l'estat de les activitats multiinstància per al retrocés ({@link EstatMotorFlowable}).
 *
 * <p>A Flowable, una multiinstància és una execució arrel amb una execució filla per instància (amb l'índex i
 * l'element de la col·lecció com a variables locals). En les paral·leles, les instàncies acabades queden com a filles
 * inactives fins que s'acaba tota l'activitat, i els comptadors es calculen a partir de les filles; en les
 * seqüencials hi ha una sola filla i els comptadors són variables de l'arrel. En un subprocés incrustat, cada filla
 * és l'àmbit de la instància i en penja el recorregut intern; en una activitat de crida, cada filla té la seva
 * instància de procés.</p>
 *
 * <p>Per al moviment entre activitats, la multiinstància compta com un sol flux (l'arrel). Si s'hi ha d'entrar,
 * l'agenda de Helium només en crea l'arrel ({@link HeliumFlowableEngineAgenda#crearNomesArrelMultiinstancia}).
 * Després, {@link #restaurar} deixa les instàncies com eren a la foto: elimina les que sobren, marca com a acabades les
 * que ho estaven (sense executar-ne la sortida) i torna a crear les que estaven en curs amb el seu índex i el seu
 * element, sense tornar a avaluar la col·lecció. En els subprocessos incrustats, els fluxos interns es posen
 * directament a les activitats de la foto, sense executar les anteriors.</p>
 *
 * <p>En una activitat de crida, una instància es conserva si el seu subprocés és el de la foto i és en curs. Si no,
 * se'n torna a crear l'execució i el subprocés de la foto es reactiva amb el mateix identificador
 * ({@link ReactivacioSubprocessosFlowable}).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class MultiInstanciaFlowable {

	static final String NR_INSTANCIES = "nrOfInstances";
	static final String NR_COMPLETADES = "nrOfCompletedInstances";
	static final String NR_ACTIVES = "nrOfActiveInstances";
	private static final String INDEX_PER_DEFECTE = "loopCounter";
	private static final String MOTIU = "Retrocés de l'expedient";

	private final ProcessEngine processEngine;
	private final ReactivacioSubprocessosFlowable reactivacio;

	MultiInstanciaFlowable(ProcessEngine processEngine, ReactivacioSubprocessosFlowable reactivacio) {
		this.processEngine = processEngine;
		this.reactivacio = reactivacio;
	}

	static boolean esMultiinstancia(BpmnModel model, String activitatId) {
		return caracteristiques(model, activitatId) != null;
	}

	static boolean esArrel(Execution execucio) {
		return execucio instanceof ExecutionEntity && ((ExecutionEntity) execucio).isMultiInstanceRoot();
	}

	/**
	 * Índex de la instància multiinstància a què pertany la tasca (la de la mateixa tasca o la del subprocés
	 * multiinstància que la conté més a prop); null si no en pertany a cap.
	 */
	Integer index(Task tasca, List<Execution> totes, BpmnModel model) {
		if (tasca.getExecutionId() == null) {
			return null;
		}
		Map<String, Execution> perId = perId(totes);
		Execution execucio = perId.get(tasca.getExecutionId());
		while (execucio != null) {
			Execution pare = execucio.getParentId() != null ? perId.get(execucio.getParentId()) : null;
			if (pare != null && esArrel(pare)) {
				MultiInstanceLoopCharacteristics caracteristiques = caracteristiques(model, pare.getActivityId());
				return caracteristiques != null
						? enter(processEngine.getRuntimeService().getVariableLocal(execucio.getId(), variableIndex(caracteristiques)))
						: null;
			}
			execucio = pare;
		}
		return null;
	}

	/** Foto d'una multiinstància en curs a partir de la seva execució arrel. */
	EstatMotorDto.MultiInstancia foto(Execution arrel, List<Execution> totes, BpmnModel model) {
		Activity activitat = (Activity) model.getFlowElement(arrel.getActivityId());
		MultiInstanceLoopCharacteristics caracteristiques = activitat.getLoopCharacteristics();
		EstatMotorDto.MultiInstancia mi = new EstatMotorDto.MultiInstancia();
		mi.setActivitatId(arrel.getActivityId());
		mi.setExecucioId(arrel.getId());
		mi.setSequencial(caracteristiques.isSequential());
		mi.setAmbit(activitat instanceof SubProcess || activitat instanceof CallActivity);
		mi.setNrInstancies(enter(processEngine.getRuntimeService().getVariableLocal(arrel.getId(), NR_INSTANCIES)));
		if (mi.isSequencial()) {
			mi.setNrCompletades(enter(processEngine.getRuntimeService().getVariableLocal(arrel.getId(), NR_COMPLETADES)));
		}
		Map<String, String> subprocessos = activitat instanceof CallActivity
				? subprocessosPerExecucio(arrel.getProcessInstanceId())
				: Map.of();
		String variableIndex = variableIndex(caracteristiques);
		String variableElement = caracteristiques.getElementVariable();
		for (Execution fill : totes) {
			if (!arrel.getId().equals(fill.getParentId())) {
				continue;
			}
			EstatMotorDto.InstanciaMultiinstancia instancia = new EstatMotorDto.InstanciaMultiinstancia();
			Integer index = enter(processEngine.getRuntimeService().getVariableLocal(fill.getId(), variableIndex));
			instancia.setIndex(index != null ? index : -1);
			instancia.setActiva(((ExecutionEntity) fill).isActive());
			instancia.setExecucioId(fill.getId());
			if (variableElement != null && !variableElement.isEmpty()) {
				Object element = processEngine.getRuntimeService().getVariableLocal(fill.getId(), variableElement);
				if (element == null || esSimple(element)) {
					instancia.setElement(element);
				} else {
					instancia.setElementDesat(false);
				}
			}
			if (instancia.isActiva() && activitat instanceof SubProcess) {
				instancia.setFluxos(fluxosInterns(fill, totes, model));
			}
			instancia.setSubprocesId(subprocessos.get(fill.getId()));
			mi.getInstancies().add(instancia);
		}
		mi.getInstancies().sort(Comparator.comparingInt(EstatMotorDto.InstanciaMultiinstancia::getIndex));
		return mi;
	}

	/**
	 * Comprova si es pot tornar a l'estat de les multiinstàncies de la foto.
	 *
	 * @param versio versió de la foto ({@link EstatMotorDto#getVersio()})
	 * @param desti activitats de la foto on ara no hi ha cap flux (el moviment hi crearà la multiinstància de nou)
	 * @param totes execucions actuals de la instància
	 * @param estat foto sencera (subprocessos de les activitats de crida)
	 * @return el motiu pel qual no es pot, o null
	 */
	String comprovar(
			int versio,
			EstatMotorDto.Instancia foto,
			List<String> desti,
			List<Execution> totes,
			BpmnModel model,
			String proces,
			EstatMotorDto estat) {
		String prefix = "El procés " + proces + " no es pot tornar a l'estat de l'operació: ";
		if (versio < EstatMotorDto.VERSIO_MULTIINSTANCIA_TASQUES) {
			for (String activitat : foto.getActivitats()) {
				if (esMultiinstancia(model, activitat)) {
					return prefix + "la foto és anterior al retrocés de les multiinstàncies i no té l'estat de les "
							+ "instàncies de l'activitat " + activitat + ".";
				}
			}
			return null;
		}
		for (EstatMotorDto.MultiInstancia mi : foto.getMultiinstancies()) {
			if (mi.isAmbit() && versio < EstatMotorDto.VERSIO_ACTUAL) {
				return prefix + "la foto és anterior al retrocés de les multiinstàncies de subprocessos i no té l'estat "
						+ "de les instàncies de l'activitat " + mi.getActivitatId() + ".";
			}
			Activity activitat = (Activity) model.getFlowElement(mi.getActivitatId());
			Execution arrel = desti.contains(mi.getActivitatId()) ? null : arrelActual(totes, mi);
			Map<String, String> subprocessos = activitat instanceof CallActivity && arrel != null
					? subprocessosPerExecucio(arrel.getProcessInstanceId())
					: Map.of();
			for (EstatMotorDto.InstanciaMultiinstancia instancia : mi.getInstancies()) {
				if (!instancia.isActiva()) {
					continue;
				}
				Execution fill = arrel != null ? fill(arrel, totes, instancia.getIndex(), model) : null;
				boolean enCurs = fill != null && ((ExecutionEntity) fill).isActive();
				if (activitat instanceof CallActivity) {
					boolean mateix = enCurs && Objects.equals(subprocessos.get(fill.getId()), instancia.getSubprocesId());
					// Si no és el mateix subprocés, el de la foto s'ha de reactivar (la seva entrada de la foto ho comprova)
					if (!mateix && estat.getInstancies().stream()
							.noneMatch(i -> i.getProcessInstanceId().equals(instancia.getSubprocesId()))) {
						return prefix + "no hi ha a la foto el subprocés de la instància " + instancia.getIndex()
								+ " de l'activitat de crida " + mi.getActivitatId() + ".";
					}
					continue;
				}
				if (!enCurs && !instancia.isElementDesat()) {
					return prefix + "l'element de la instància " + instancia.getIndex() + " de l'activitat "
							+ mi.getActivitatId() + " no és un valor simple i no es pot tornar a iniciar.";
				}
				boolean reconstruir = !enCurs || !fluxosInterns(fill, totes, model).equals(instancia.getFluxos());
				if (activitat instanceof SubProcess && reconstruir) {
					for (String flux : instancia.getFluxos()) {
						String motiu = fluxNoAdmes(model, flux, mi.getActivitatId());
						if (motiu != null) {
							return prefix + "no es pot tornar a crear la instància " + instancia.getIndex()
									+ " del subprocés multiinstància " + mi.getActivitatId() + ": " + motiu + ".";
						}
					}
				}
			}
		}
		return null;
	}

	/** Deixa les instàncies de la multiinstància com eren a la foto. Es crida després del moviment. */
	void restaurar(String processInstanceId, EstatMotorDto.MultiInstancia mi, EstatMotorDto estat) {
		processEngine.getManagementService().executeCommand(commandContext -> {
			ExecutionEntityManager execucions = CommandContextUtil.getExecutionEntityManager(commandContext);
			List<ExecutionEntity> arrels = execucions.findChildExecutionsByProcessInstanceId(processInstanceId)
				.stream()
				.filter(e -> mi.getActivitatId().equals(e.getActivityId()) && e.isMultiInstanceRoot())
				.collect(Collectors.toList());
			ExecutionEntity arrel = arrels.stream()
				.filter(e -> e.getId().equals(mi.getExecucioId()))
				.findFirst()
				.orElse(arrels.size() == 1 ? arrels.get(0) : null);
			if (arrel == null) {
				throw new IllegalStateException("No s'ha pogut tornar a l'estat de la multiinstància "
						+ mi.getActivitatId() + ": " + (arrels.isEmpty()
							? "el motor no l'ha creada."
							: "n'hi ha més d'una en curs."));
			}
			BpmnModel model = ProcessDefinitionUtil.getBpmnModel(arrel.getProcessDefinitionId());
			Activity activitat = (Activity) model.getFlowElement(mi.getActivitatId());
			MultiInstanceLoopCharacteristics caracteristiques = activitat.getLoopCharacteristics();
			Context context = new Context(commandContext, model, arrel, activitat, variableIndex(caracteristiques),
					caracteristiques.getElementVariable(), estat);
			if (caracteristiques.isSequential()) {
				restaurarSequencial(context, mi);
			} else {
				restaurarParallela(context, mi);
			}
			return null;
		});
	}

	private void restaurarParallela(Context context, EstatMotorDto.MultiInstancia mi) {
		Map<Integer, ExecutionEntity> perIndex = new HashMap<>();
		for (ExecutionEntity fill : context.execucions().findChildExecutionsByParentExecutionId(context.arrel.getId())) {
			Integer index = enter(fill.getVariableLocal(context.variableIndex));
			if (index == null || perIndex.containsKey(index)) {
				eliminar(context, fill);
			} else {
				perIndex.put(index, fill);
			}
		}
		for (EstatMotorDto.InstanciaMultiinstancia instancia : mi.getInstancies()) {
			ExecutionEntity fill = perIndex.remove(instancia.getIndex());
			if (instancia.isActiva()) {
				if (fill != null && fill.isActive()) {
					conservar(context, fill, instancia);
					continue;
				}
				if (fill != null) {
					eliminar(context, fill);
				}
				iniciar(context, instancia);
			} else if (fill == null) {
				crearAcabada(context, instancia);
			} else if (fill.isActive()) {
				acabarSenseExecutar(context, fill);
			}
		}
		perIndex.values().forEach(fill -> eliminar(context, fill));
		context.arrel.setVariableLocal(NR_INSTANCIES, mi.getNrInstancies());
		// Comptadors calculats a partir de les filles, com els deixa Flowable (si l'arrel l'ha creada el retrocés, no hi són)
		if (context.arrel.getVariableInstanceLocal(NR_COMPLETADES) == null) {
			context.arrel.setVariableLocal(NR_COMPLETADES, ParallelMultiInstanceLoopVariable.completed(context.arrel.getId()));
		}
		if (context.arrel.getVariableInstanceLocal(NR_ACTIVES) == null) {
			context.arrel.setVariableLocal(NR_ACTIVES, ParallelMultiInstanceLoopVariable.active(context.arrel.getId()));
		}
		context.arrel.setActive(false);
	}

	private void restaurarSequencial(Context context, EstatMotorDto.MultiInstancia mi) {
		EstatMotorDto.InstanciaMultiinstancia activa = mi.getInstancies().stream()
			.filter(EstatMotorDto.InstanciaMultiinstancia::isActiva)
			.findFirst()
			.orElseThrow(() -> new IllegalStateException(
					"La foto de la multiinstància " + mi.getActivitatId() + " no té cap instància en curs."));
		List<ExecutionEntity> fills = context.execucions().findChildExecutionsByParentExecutionId(context.arrel.getId());
		boolean mateixa = fills.size() == 1
				&& fills.get(0).isActive()
				&& Objects.equals(enter(fills.get(0).getVariableLocal(context.variableIndex)), activa.getIndex())
				&& Objects.equals(enter(context.arrel.getVariableLocal(NR_COMPLETADES)), mi.getNrCompletades())
				&& Objects.equals(enter(context.arrel.getVariableLocal(NR_INSTANCIES)), mi.getNrInstancies());
		if (mateixa) {
			conservar(context, fills.get(0), activa);
			return;
		}
		fills.forEach(fill -> eliminar(context, fill));
		context.arrel.setVariableLocal(NR_INSTANCIES, mi.getNrInstancies());
		context.arrel.setVariableLocal(NR_COMPLETADES, mi.getNrCompletades());
		context.arrel.setVariableLocal(NR_ACTIVES, 1);
		iniciar(context, activa);
	}

	/**
	 * Instància en curs que es conserva: en un subprocés incrustat, se'n refà el recorregut intern si ha canviat; en
	 * una activitat de crida, si el subprocés no és el de la foto, es torna a crear amb el de la foto.
	 */
	private void conservar(Context context, ExecutionEntity fill, EstatMotorDto.InstanciaMultiinstancia instancia) {
		if (context.activitat instanceof SubProcess && !fluxosInterns(context, fill).equals(instancia.getFluxos())) {
			context.execucions().deleteChildExecutions(fill, MOTIU, false);
			ExecucionsFlowable.processarEventSubprocessos(context.commandContext, fill, (SubProcess) context.activitat);
			crearInterior(context, fill, instancia.getFluxos());
		} else if (context.activitat instanceof CallActivity) {
			ExecutionEntity subproces = fill.getSubProcessInstance();
			if (subproces == null || !subproces.getId().equals(instancia.getSubprocesId())) {
				eliminar(context, fill);
				iniciar(context, instancia);
			}
		}
	}

	/** Torna a crear la instància en curs amb el seu índex i el seu element (no torna a avaluar la col·lecció). */
	private void iniciar(Context context, EstatMotorDto.InstanciaMultiinstancia instancia) {
		if (context.activitat instanceof CallActivity) {
			iniciarCrida(context, instancia);
			return;
		}
		ExecutionEntity fill = context.execucions().createChildExecution(context.arrel);
		fill.setCurrentFlowElement(context.activitat);
		fill.setActive(true);
		if (context.variableElement != null && !context.variableElement.isEmpty()) {
			fill.setVariableLocal(context.variableElement, instancia.getElement());
		}
		if (context.activitat instanceof SubProcess) {
			// Àmbit de la instància amb els fluxos interns directament a les activitats de la foto
			SubProcess subproces = (SubProcess) context.activitat;
			fill.setScope(true);
			fill.setVariableLocal(context.variableIndex, instancia.getIndex());
			fill.setVariablesLocal(ExecucionsFlowable.objectesDades(subproces.getDataObjects()));
			CommandContextUtil.getActivityInstanceEntityManager(context.commandContext).recordActivityStart(fill);
			ExecucionsFlowable.processarEventSubprocessos(context.commandContext, fill, subproces);
			crearInterior(context, fill, instancia.getFluxos());
		} else {
			fill.setScope(false);
			CommandContextUtil.getAgenda(context.commandContext)
				.planContinueMultiInstanceOperation(fill, context.arrel, instancia.getIndex());
		}
	}

	/**
	 * Instància d'una activitat de crida: execució de la instància (amb l'índex i l'element) i el subprocés de la foto
	 * reactivat amb el mateix identificador.
	 */
	private void iniciarCrida(Context context, EstatMotorDto.InstanciaMultiinstancia instancia) {
		EstatMotorDto.Instancia subproces = context.estat.getInstancies().stream()
			.filter(i -> i.getProcessInstanceId().equals(instancia.getSubprocesId()))
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("No hi ha a la foto el subprocés de la instància "
					+ instancia.getIndex() + " de l'activitat de crida " + context.activitat.getId() + "."));
		ExecutionEntity fill = context.execucions().createChildExecution(context.arrel);
		fill.setCurrentFlowElement(context.activitat);
		fill.setActive(true);
		fill.setScope(false);
		fill.setVariableLocal(context.variableIndex, instancia.getIndex());
		if (context.variableElement != null && !context.variableElement.isEmpty()) {
			fill.setVariableLocal(context.variableElement, instancia.getElement());
		}
		CommandContextUtil.getActivityInstanceEntityManager(context.commandContext).recordActivityStart(fill);
		reactivacio.reactivar(context.commandContext, fill, subproces, context.estat);
	}

	/**
	 * Crea els fluxos interns d'una instància d'un subprocés incrustat a les activitats indicades, amb els àmbits dels
	 * subprocessos niats que calguin (i els seus events de frontera). Cada activitat s'executa des del principi (crea
	 * la tasca, els timers...), però no les anteriors, com en un moviment de Flowable.
	 */
	private void crearInterior(Context context, ExecutionEntity instancia, List<String> fluxos) {
		Map<String, ExecutionEntity> ambits = new HashMap<>();
		ambits.put(context.activitat.getId(), instancia);
		ExecucionsFlowable.crearFluxos(context.commandContext, context.model, ambits, fluxos, null);
	}

	/** Instància paral·lela acabada que ara no hi és: filla inactiva, com les que deixa Flowable. */
	private void crearAcabada(Context context, EstatMotorDto.InstanciaMultiinstancia instancia) {
		ExecutionEntity fill = context.execucions().createChildExecution(context.arrel);
		fill.setCurrentFlowElement(context.activitat);
		fill.setScope(context.activitat instanceof SubProcess);
		fill.setVariableLocal(context.variableIndex, instancia.getIndex());
		if (context.variableElement != null && !context.variableElement.isEmpty() && instancia.getElement() != null) {
			fill.setVariableLocal(context.variableElement, instancia.getElement());
		}
		fill.setActive(false);
	}

	/**
	 * Marca com a acabada una instància paral·lela en curs sense executar-ne la sortida: en cancel·la la tasca, el
	 * recorregut intern (subprocés incrustat) o el subprocés (activitat de crida).
	 */
	private void acabarSenseExecutar(Context context, ExecutionEntity fill) {
		for (TaskEntity tasca : CommandContextUtil.getTaskService(context.commandContext).findTasksByExecutionId(fill.getId())) {
			TaskHelper.deleteTask(tasca, MOTIU, false, true, true);
		}
		// Els events de frontera, el recorregut intern i la instància de procés del subprocés pengen de la filla
		context.execucions().deleteChildExecutions(fill, MOTIU, false);
		CommandContextUtil.getActivityInstanceEntityManager(context.commandContext).recordActivityEnd(fill, MOTIU);
		fill.setActive(false);
	}

	private void eliminar(Context context, ExecutionEntity fill) {
		context.execucions().deleteChildExecutions(fill, MOTIU, false);
		context.execucions().deleteExecutionAndRelatedData(fill, MOTIU, false);
	}

	private Execution arrelActual(List<Execution> totes, EstatMotorDto.MultiInstancia mi) {
		List<Execution> arrels = totes.stream()
			.filter(e -> mi.getActivitatId().equals(e.getActivityId()) && esArrel(e))
			.collect(Collectors.toList());
		return arrels.stream()
			.filter(e -> e.getId().equals(mi.getExecucioId()))
			.findFirst()
			.orElse(arrels.size() == 1 ? arrels.get(0) : null);
	}

	private Execution fill(Execution arrel, List<Execution> totes, int index, BpmnModel model) {
		String variableIndex = variableIndex(caracteristiques(model, arrel.getActivityId()));
		return totes.stream()
			.filter(e -> arrel.getId().equals(e.getParentId()))
			.filter(e -> Objects.equals(enter(processEngine.getRuntimeService().getVariableLocal(e.getId(), variableIndex)), index))
			.findFirst()
			.orElse(null);
	}

	/** Instància de procés de cada execució d'activitat de crida de la instància ({@code superExecutionId → id}). */
	private Map<String, String> subprocessosPerExecucio(String processInstanceId) {
		Map<String, String> subprocessos = new HashMap<>();
		for (ProcessInstance subproces : processEngine.getRuntimeService()
				.createProcessInstanceQuery()
				.superProcessInstanceId(processInstanceId)
				.list()) {
			if (subproces.getSuperExecutionId() != null) {
				subprocessos.put(subproces.getSuperExecutionId(), subproces.getId());
			}
		}
		return subprocessos;
	}

	/** Motiu pel qual no es pot crear un flux intern en aquesta activitat, o null. */
	private static String fluxNoAdmes(BpmnModel model, String activitatId, String subprocesId) {
		FlowElement element = model.getFlowElement(activitatId);
		if (element == null) {
			return "l'activitat " + activitatId + " ja no existeix";
		}
		if (element instanceof Activity && ((Activity) element).hasMultiInstanceLoopCharacteristics()) {
			return "l'activitat " + activitatId + " és una multiinstància niada";
		}
		if (element instanceof CallActivity) {
			return "l'activitat de crida " + activitatId + " en tornaria a iniciar el subprocés";
		}
		FlowElementsContainer contenidor = element.getParentContainer();
		while (contenidor instanceof SubProcess && !subprocesId.equals(((SubProcess) contenidor).getId())) {
			SubProcess subproces = (SubProcess) contenidor;
			if (subproces instanceof EventSubProcess) {
				return "l'activitat " + activitatId + " és dins el subprocés d'event " + subproces.getId();
			}
			if (subproces.hasMultiInstanceLoopCharacteristics()) {
				return "l'activitat " + activitatId + " és dins el subprocés multiinstància niat " + subproces.getId();
			}
			contenidor = subproces.getParentContainer();
		}
		return contenidor instanceof SubProcess ? null : "l'activitat " + activitatId + " no és dins el subprocés";
	}

	/** Activitats on esperen els fluxos de dins una instància (ordenades), a partir de les execucions de la foto. */
	private static List<String> fluxosInterns(Execution instancia, List<Execution> totes, BpmnModel model) {
		Map<String, Execution> perId = perId(totes);
		List<Execution> descendents = totes.stream()
			.filter(e -> descendeix(e, instancia.getId(), perId))
			.collect(Collectors.toList());
		return fulles(descendents, model, Execution::getId, Execution::getParentId, Execution::getActivityId);
	}

	/** El mateix, dins una comanda de Flowable. */
	private static List<String> fluxosInterns(Context context, ExecutionEntity instancia) {
		List<ExecutionEntity> descendents = context.execucions().collectChildren(instancia).stream()
			.filter(e -> Objects.equals(e.getProcessInstanceId(), instancia.getProcessInstanceId()))
			.filter(e -> !e.isDeleted() && !e.isEnded())
			.collect(Collectors.toList());
		return fulles(descendents, context.model, ExecutionEntity::getId, ExecutionEntity::getParentId, ExecutionEntity::getActivityId);
	}

	/** Fulles de l'arbre en una activitat, sense els events de frontera ni els inicis dels subprocessos d'event. */
	private static <E> List<String> fulles(
			List<E> execucions,
			BpmnModel model,
			java.util.function.Function<E, String> id,
			java.util.function.Function<E, String> pare,
			java.util.function.Function<E, String> activitat) {
		List<E> filtrades = execucions.stream()
			.filter(e -> {
				String activitatId = activitat.apply(e);
				FlowElement element = activitatId != null ? model.getFlowElement(activitatId) : null;
				return !(element instanceof BoundaryEvent) && !(element instanceof StartEvent);
			})
			.collect(Collectors.toList());
		Set<String> pares = new HashSet<>();
		filtrades.forEach(e -> pares.add(pare.apply(e)));
		List<String> fluxos = new ArrayList<>();
		for (E e : filtrades) {
			if (!pares.contains(id.apply(e)) && activitat.apply(e) != null) {
				fluxos.add(activitat.apply(e));
			}
		}
		fluxos.sort(null);
		return fluxos;
	}

	static boolean descendeix(Execution execucio, String avantpassatId, Map<String, Execution> perId) {
		String pare = execucio.getParentId();
		while (pare != null) {
			if (pare.equals(avantpassatId)) {
				return true;
			}
			Execution seguent = perId.get(pare);
			pare = seguent != null ? seguent.getParentId() : null;
		}
		return false;
	}

	private static Map<String, Execution> perId(List<Execution> totes) {
		Map<String, Execution> perId = new HashMap<>();
		totes.forEach(e -> perId.put(e.getId(), e));
		return perId;
	}

	private static MultiInstanceLoopCharacteristics caracteristiques(BpmnModel model, String activitatId) {
		FlowElement element = activitatId != null ? model.getFlowElement(activitatId) : null;
		return element instanceof Activity ? ((Activity) element).getLoopCharacteristics() : null;
	}

	private static String variableIndex(MultiInstanceLoopCharacteristics caracteristiques) {
		String variable = caracteristiques.getElementIndexVariable();
		return variable != null && !variable.isEmpty() ? variable : INDEX_PER_DEFECTE;
	}

	/** Valors que es poden desar a la foto (JSON) i recuperar amb el mateix tipus. */
	private static boolean esSimple(Object valor) {
		return valor instanceof String || valor instanceof Integer || valor instanceof Long
				|| valor instanceof Double || valor instanceof Boolean;
	}

	private static Integer enter(Object valor) {
		return valor instanceof Number ? ((Number) valor).intValue() : null;
	}

	private static class Context {
		private final CommandContext commandContext;
		private final BpmnModel model;
		private final ExecutionEntity arrel;
		private final Activity activitat;
		private final String variableIndex;
		private final String variableElement;
		private final EstatMotorDto estat;

		private Context(
				CommandContext commandContext,
				BpmnModel model,
				ExecutionEntity arrel,
				Activity activitat,
				String variableIndex,
				String variableElement,
				EstatMotorDto estat) {
			this.commandContext = commandContext;
			this.model = model;
			this.arrel = arrel;
			this.activitat = activitat;
			this.variableIndex = variableIndex;
			this.variableElement = variableElement;
			this.estat = estat;
		}

		private ExecutionEntityManager execucions() {
			return CommandContextUtil.getExecutionEntityManager(commandContext);
		}
	}

}
