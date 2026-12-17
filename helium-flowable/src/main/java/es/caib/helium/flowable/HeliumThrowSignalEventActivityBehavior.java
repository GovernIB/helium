package es.caib.helium.flowable;

import java.util.ArrayList;
import java.util.List;

import org.flowable.bpmn.model.Signal;
import org.flowable.bpmn.model.SignalEventDefinition;
import org.flowable.bpmn.model.ThrowEvent;
import org.flowable.common.engine.api.delegate.event.FlowableEngineEventType;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.event.impl.FlowableEventBuilder;
import org.flowable.engine.impl.bpmn.behavior.IntermediateThrowSignalEventActivityBehavior;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.impl.context.Context;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;
import org.flowable.engine.impl.util.CommandContextUtil;
import org.flowable.engine.impl.event.EventDefinitionExpressionUtil;
import org.flowable.engine.impl.util.EventSubscriptionUtil;
import org.flowable.engine.impl.util.ProcessDefinitionUtil;
import org.flowable.eventsubscription.service.EventSubscriptionService;
import org.flowable.eventsubscription.service.impl.persistence.entity.SignalEventSubscriptionEntity;

import es.caib.helium.bpmn.handler.HeliumBpmnXml;

/**
 * Llançament d'un senyal amb l'abast de Helium «expedient» ({@link HeliumBpmnXml#SCOPE_EXPEDIENT}, el per defecte;
 * l'event porta {@code helium:abastSenyal}, veure HeliumBpmnXmlAdaptador):
 * arriba als events que l'esperen a qualsevol instància de procés del mateix expedient (la principal i tots els
 * subprocessos, també el pare de qui el llança), i a cap altra. Els abasts de Flowable (global, processInstance)
 * es deixen al comportament original.
 */
public class HeliumThrowSignalEventActivityBehavior extends IntermediateThrowSignalEventActivityBehavior {

	private static final long serialVersionUID = 1L;

	private final boolean abastExpedient;

	public HeliumThrowSignalEventActivityBehavior(ThrowEvent throwEvent, SignalEventDefinition signalEventDefinition,
			Signal signal) {
		super(throwEvent, signalEventDefinition, signal);
		this.abastExpedient = HeliumBpmnXml.SCOPE_EXPEDIENT.equals(
			throwEvent.getAttributeValue(HeliumBpmnXml.NAMESPACE, HeliumBpmnXml.ATRIBUT_ABAST_SENYAL));
	}

	@Override
	public void execute(DelegateExecution execution) {
		if (!abastExpedient) {
			super.execute(execution);
			return;
		}
		CommandContext commandContext = Context.getCommandContext();
		ProcessEngineConfigurationImpl configuracio = CommandContextUtil.getProcessEngineConfiguration(commandContext);
		String nom = EventDefinitionExpressionUtil.determineSignalName(commandContext, signalEventDefinition,
			ProcessDefinitionUtil.getBpmnModel(execution.getProcessDefinitionId()), execution);
		EventSubscriptionService servei = configuracio.getEventSubscriptionServiceConfiguration().getEventSubscriptionService();
		List<SignalEventSubscriptionEntity> subscripcions = new ArrayList<>();
		for (String instancia : ArbreInstancies.instancies(configuracio.getRuntimeService(), execution.getProcessInstanceId())) {
			subscripcions.addAll(servei.findSignalEventSubscriptionsByProcessInstanceAndEventName(instancia, nom));
		}
		for (SignalEventSubscriptionEntity subscripcio : subscripcions) {
			configuracio.getEventDispatcher().dispatchEvent(FlowableEventBuilder.createSignalEvent(
				FlowableEngineEventType.ACTIVITY_SIGNALED, subscripcio.getActivityId(), nom, null,
				subscripcio.getExecutionId(), subscripcio.getProcessInstanceId(), subscripcio.getProcessDefinitionId()),
				configuracio.getEngineCfgKey());
			EventSubscriptionUtil.eventReceived(subscripcio, null, signalEventDefinition.isAsync());
		}
		CommandContextUtil.getAgenda(commandContext).planTakeOutgoingSequenceFlowsOperation((ExecutionEntity) execution, true);
	}
}
