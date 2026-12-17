package es.caib.helium.flowable;

import java.util.function.Supplier;

import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.ScriptTask;
import org.flowable.bpmn.model.Signal;
import org.flowable.bpmn.model.SignalEventDefinition;
import org.flowable.bpmn.model.ThrowEvent;
import org.flowable.engine.impl.bpmn.behavior.IntermediateThrowSignalEventActivityBehavior;
import org.flowable.engine.impl.bpmn.behavior.CallActivityBehavior;
import org.flowable.engine.impl.bpmn.behavior.ScriptTaskActivityBehavior;
import org.flowable.engine.impl.bpmn.parser.factory.DefaultActivityBehaviorFactory;

import es.caib.helium.logic.intf.bpmn.MotorHeliumService;

/**
 * Fàbrica dels comportaments de les activitats: la de Flowable, excepte la crida a subprocés, que també passa dades
 * de l'expedient entre el procés i el subprocés (veure {@link HeliumCallActivityBehavior}), i la tasca de script, que
 * treballa amb les dades de l'expedient i no amb les variables del motor (veure
 * {@link HeliumScriptTaskActivityBehavior}), i el llançament de senyals amb l'abast «expedient» (veure
 * {@link HeliumThrowSignalEventActivityBehavior}).
 */
public class HeliumActivityBehaviorFactory extends DefaultActivityBehaviorFactory {

	private final Supplier<MotorHeliumService> motorHeliumService;

	public HeliumActivityBehaviorFactory(Supplier<MotorHeliumService> motorHeliumService) {
		this.motorHeliumService = motorHeliumService;
	}

	@Override
	public CallActivityBehavior createCallActivityBehavior(CallActivity callActivity) {
		return new HeliumCallActivityBehavior(callActivity, motorHeliumService);
	}

	@Override
	public ScriptTaskActivityBehavior createScriptTaskActivityBehavior(ScriptTask scriptTask) {
		return new HeliumScriptTaskActivityBehavior(scriptTask, motorHeliumService);
	}

	@Override
	public IntermediateThrowSignalEventActivityBehavior createIntermediateThrowSignalEventActivityBehavior(
			ThrowEvent throwEvent, SignalEventDefinition signalEventDefinition, Signal signal) {
		return new HeliumThrowSignalEventActivityBehavior(throwEvent, signalEventDefinition, signal);
	}

}
