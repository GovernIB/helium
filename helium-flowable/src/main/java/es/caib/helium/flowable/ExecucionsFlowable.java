package es.caib.helium.flowable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.flowable.bpmn.model.Activity;
import org.flowable.bpmn.model.BoundaryEvent;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.CompensateEventDefinition;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowElementsContainer;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.bpmn.model.ValuedDataObject;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.impl.delegate.ActivityBehavior;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;
import org.flowable.engine.impl.persistence.entity.ExecutionEntityManager;
import org.flowable.engine.impl.util.CommandContextUtil;

/**
 * Construcció directa d'execucions de Flowable per al retrocés: posa fluxos a unes activitats concretes, amb els
 * àmbits dels subprocessos incrustats que les contenen, sense executar les activitats anteriors. És el que fa el
 * {@code ChangeActivityState} de Flowable, però dins una instància o un àmbit que el retrocés acaba de crear (instància
 * d'un subprocés multiinstància, subprocés reactivat).
 *
 * <p>S'ha de cridar dins una comanda de Flowable.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class ExecucionsFlowable {

	private ExecucionsFlowable() {
	}

	/**
	 * Crea un flux a cada activitat. Cada activitat s'executa des del principi (crea la tasca, els timers...), però no
	 * les anteriors.
	 *
	 * @param ambits execucions d'àmbit ja existents per id del contenidor (el procés o el subprocés incrustat); s'hi
	 *            afegeixen les que es creen
	 * @param crida si no és null, les activitats de crida (no multiinstància) no s'executen: es crea l'execució que hi
	 *            espera i es passa a aquest consumidor, que n'ha de crear el subprocés
	 */
	static void crearFluxos(
			CommandContext commandContext,
			BpmnModel model,
			Map<String, ExecutionEntity> ambits,
			List<String> activitats,
			BiConsumer<ExecutionEntity, CallActivity> crida) {
		ExecutionEntityManager execucions = CommandContextUtil.getExecutionEntityManager(commandContext);
		for (String activitat : activitats) {
			FlowElement element = model.getFlowElement(activitat);
			if (element == null) {
				throw new IllegalStateException("L'activitat " + activitat + " no existeix al procés.");
			}
			ExecutionEntity pare = ambit(commandContext, element.getParentContainer(), ambits);
			ExecutionEntity fulla = execucions.createChildExecution(pare);
			fulla.setCurrentFlowElement(element);
			if (crida != null && element instanceof CallActivity && !((CallActivity) element).hasMultiInstanceLoopCharacteristics()) {
				CallActivity callActivity = (CallActivity) element;
				fulla.setActive(true);
				CommandContextUtil.getActivityInstanceEntityManager(commandContext).recordActivityStart(fulla);
				crearEventsFrontera(commandContext, fulla, callActivity.getBoundaryEvents());
				crida.accept(fulla, callActivity);
			} else {
				CommandContextUtil.getAgenda(commandContext).planContinueProcessOperation(fulla);
			}
		}
	}

	/** Execució d'àmbit del contenidor; la crea (amb els àmbits pare que calguin) si és un subprocés incrustat. */
	static ExecutionEntity ambit(
			CommandContext commandContext,
			FlowElementsContainer contenidor,
			Map<String, ExecutionEntity> ambits) {
		String id = contenidor instanceof SubProcess
				? ((SubProcess) contenidor).getId()
				: ((Process) contenidor).getId();
		ExecutionEntity existent = ambits.get(id);
		if (existent != null) {
			return existent;
		}
		if (!(contenidor instanceof SubProcess)) {
			throw new IllegalStateException("No hi ha l'execució del procés " + id + ".");
		}
		SubProcess subproces = (SubProcess) contenidor;
		ExecutionEntity pare = ambit(commandContext, subproces.getParentContainer(), ambits);
		ExecutionEntity ambit = CommandContextUtil.getExecutionEntityManager(commandContext).createChildExecution(pare);
		ambit.setCurrentFlowElement(subproces);
		ambit.setScope(true);
		ambit.setVariablesLocal(objectesDades(subproces.getDataObjects()));
		CommandContextUtil.getActivityInstanceEntityManager(commandContext).recordActivityStart(ambit);
		crearEventsFrontera(commandContext, ambit, subproces.getBoundaryEvents());
		processarEventSubprocessos(commandContext, ambit, subproces);
		ambits.put(id, ambit);
		return ambit;
	}

	/** Events de frontera d'una activitat on espera l'execució (com {@code ContinueProcessOperation}). */
	static void crearEventsFrontera(CommandContext commandContext, ExecutionEntity execucio, List<BoundaryEvent> fronteres) {
		if (fronteres == null) {
			return;
		}
		for (BoundaryEvent frontera : fronteres) {
			if (frontera.getEventDefinitions().isEmpty()
					|| frontera.getEventDefinitions().get(0) instanceof CompensateEventDefinition) {
				continue;
			}
			ExecutionEntity fill = CommandContextUtil.getExecutionEntityManager(commandContext).createChildExecution(execucio);
			fill.setCurrentFlowElement(frontera);
			fill.setScope(false);
			CommandContextUtil.getActivityInstanceEntityManager(commandContext).recordActivityStart(fill);
			((ActivityBehavior) frontera.getBehavior()).execute(fill);
		}
	}

	/** Subprocessos d'event que s'han d'escoltar dins l'àmbit. */
	static void processarEventSubprocessos(CommandContext commandContext, ExecutionEntity ambit, FlowElementsContainer contenidor) {
		CommandContextUtil.getProcessEngineConfiguration(commandContext)
			.getProcessInstanceHelper()
			.processAvailableEventSubProcesses(ambit, contenidor, commandContext);
	}

	static Map<String, Object> objectesDades(Collection<ValuedDataObject> objectes) {
		Map<String, Object> variables = new HashMap<>();
		if (objectes != null) {
			for (ValuedDataObject objecte : objectes) {
				variables.put(objecte.getName(), objecte.getValue());
			}
		}
		return variables;
	}

	static boolean esMultiinstancia(FlowElement element) {
		return element instanceof Activity && ((Activity) element).hasMultiInstanceLoopCharacteristics();
	}

}
