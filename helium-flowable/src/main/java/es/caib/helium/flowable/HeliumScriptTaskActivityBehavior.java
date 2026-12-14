package es.caib.helium.flowable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.function.Supplier;

import org.flowable.bpmn.model.ScriptTask;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.impl.bpmn.behavior.ScriptTaskActivityBehavior;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.logic.intf.bpmn.ExecucioHandler;
import es.caib.helium.logic.intf.bpmn.MotorHeliumService;
import groovy.lang.Binding;
import groovy.lang.GroovyShell;

/**
 * Tasca de script ({@code bpmn:scriptTask}) que treballa amb les dades de l'expedient, no amb les variables del motor.
 *
 * <p>A Helium les dades de l'expedient es desen a {@code ExpedientDades} (veure {@link HeliumDadesELResolver}). Les
 * variables del motor són internes: no es veuen a l'expedient, tapen les dades a les expressions i el retrocés no les
 * restaura. Per això l'script s'executa com els de les accions i "Executar script"
 * ({@code WorkflowEngineApi.evaluateScript}): Groovy, amb la variable {@code heliumApi} de la instància de procés, i
 * a més:</p>
 * <ul>
 * <li>les dades de la instància de procés es poden llegir pel seu codi ({@code import + 1}); es llegeixen de Helium
 * i es tornen a llegir després de cada {@code heliumApi.setVariable};</li>
 * <li>s'escriuen amb {@code heliumApi.setVariable}; amb {@code autoStoreVariables} també les variables de primer
 * nivell que l'script assigna ({@code total = 3});</li>
 * <li>el resultat es desa a la dada {@code resultVariable}, si n'hi ha.</li>
 * </ul>
 * <p>No es passa l'execució del motor ({@code execution}): no hi ha manera d'escriure'n variables. Només s'admet
 * Groovy (format buit o {@code groovy}).</p>
 */
public class HeliumScriptTaskActivityBehavior extends ScriptTaskActivityBehavior {

	private static final long serialVersionUID = 1L;

	/** Variable amb la {@link HeliumApi} de la instància de procés, com als altres scripts. */
	public static final String VARIABLE_HELIUM_API = "heliumApi";

	private final transient Supplier<MotorHeliumService> motorHeliumService;

	public HeliumScriptTaskActivityBehavior(ScriptTask scriptTask, Supplier<MotorHeliumService> motorHeliumService) {
		super(
			scriptTask.getId(),
			scriptTask.getScript(),
			scriptTask.getScriptFormat(),
			scriptTask.getResultVariable(),
			scriptTask.getSkipExpression(),
			scriptTask.isAutoStoreVariables());
		this.motorHeliumService = motorHeliumService;
	}

	/** Si el format de l'script és Groovy (o no se n'indica cap). */
	static boolean esGroovy(String format) {
		return format == null || format.isBlank() || "groovy".equalsIgnoreCase(format.trim());
	}

	@Override
	protected void executeScript(DelegateExecution execution) {
		if (!esGroovy(language)) {
			throw new FlowableException("La tasca de script " + scriptTaskId + " és en " + language
				+ ": a Helium les tasques de script han de ser Groovy");
		}
		String processInstanceId = execution.getProcessInstanceId();
		MotorHeliumService motor = motorHeliumService.get();
		HeliumApi heliumApi = motor.getHeliumApi(processInstanceId);
		DadesBinding binding = new DadesBinding(() -> motor.getDadesProces(processInstanceId), storeScriptVariables ? heliumApi : null);
		binding.vincular(VARIABLE_HELIUM_API, ambRelectura(heliumApi, binding));
		// Com als handlers: context de l'execució (token per a les respostes asíncrones, dades de retrocés)
		ExecucioHandler execucio = ExecucioHandler.obrir(execution.getId(), processInstanceId);
		Object resultat;
		try {
			resultat = new GroovyShell(Thread.currentThread().getContextClassLoader(), binding).evaluate(script);
		} catch (FlowableException ex) {
			throw ex;
		} catch (RuntimeException ex) {
			throw new FlowableException("Error executant l'script de la tasca " + scriptTaskId + ": " + ex.getMessage(), ex);
		} finally {
			execucio.tancar();
		}
		if (resultVariable != null && !resultVariable.isBlank()) {
			heliumApi.setVariable(resultVariable, resultat);
		}
	}

	/** {@link HeliumApi} que, després de cada {@code setVariable}, fa que les dades es tornin a llegir. */
	private static HeliumApi ambRelectura(HeliumApi heliumApi, DadesBinding binding) {
		return (HeliumApi) Proxy.newProxyInstance(
			HeliumApi.class.getClassLoader(),
			new Class<?>[] { HeliumApi.class },
			(proxy, metode, arguments) -> {
				try {
					return metode.invoke(heliumApi, arguments);
				} catch (InvocationTargetException ex) {
					throw ex.getCause();
				} finally {
					if ("setVariable".equals(metode.getName())) {
						binding.invalidar();
					}
				}
			});
	}

	/**
	 * Variables de l'script: les pròpies (assignades per l'script o vinculades) i, si no n'hi ha cap amb aquest nom,
	 * les dades de la instància de procés. Un nom que no és ni una cosa ni l'altra dona l'error habitual de Groovy.
	 */
	static final class DadesBinding extends Binding {

		private final Supplier<Map<String, Object>> font;
		/** Amb {@code autoStoreVariables}: on es desen les variables que assigna l'script; si no, null. */
		private final HeliumApi desar;
		private Map<String, Object> dades;

		DadesBinding(Supplier<Map<String, Object>> font, HeliumApi desar) {
			this.font = font;
			this.desar = desar;
		}

		/** Afegeix una variable de context, que no es desa a les dades. */
		void vincular(String nom, Object valor) {
			super.setVariable(nom, valor);
		}

		void invalidar() {
			dades = null;
		}

		private Map<String, Object> dades() {
			if (dades == null) {
				Map<String, Object> llegides = font.get();
				dades = llegides != null ? llegides : Map.of();
			}
			return dades;
		}

		@Override
		public Object getVariable(String name) {
			if (!super.hasVariable(name)) {
				Map<String, Object> dadesProces = dades();
				if (dadesProces.containsKey(name)) {
					return dadesProces.get(name);
				}
			}
			return super.getVariable(name);
		}

		@Override
		public boolean hasVariable(String name) {
			return super.hasVariable(name) || dades().containsKey(name);
		}

		@Override
		public void setVariable(String name, Object value) {
			super.setVariable(name, value);
			if (desar != null && !VARIABLE_HELIUM_API.equals(name)) {
				desar.setVariable(name, value);
			}
		}

	}

}
