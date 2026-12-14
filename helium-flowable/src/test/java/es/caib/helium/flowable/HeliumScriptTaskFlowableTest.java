package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.flowable.common.engine.api.FlowableException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.logic.intf.bpmn.MotorHeliumService;

/**
 * Tasques de script ({@code bpmn:scriptTask}): llegeixen i escriuen les dades de l'expedient (ExpedientDades, aquí el
 * mapa {@code DADES}) i no creen variables del motor.
 */
public class HeliumScriptTaskFlowableTest {

	private static final String CAPCALERA =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
		"<bpmn:definitions xmlns:bpmn=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"\n" +
		"                  xmlns:helium=\"http://www.caib.es/helium/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">\n";

	/** Procés amb una tasca de script (atributs i script indicats) seguida d'una condició i una tasca d'usuari. */
	private static String bpmn(String id, String atributs, String script) {
		return CAPCALERA +
			"  <bpmn:process id=\"" + id + "\" isExecutable=\"true\">\n" +
			"    <bpmn:startEvent id=\"inici\"/>\n" +
			"    <bpmn:sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"script\"/>\n" +
			"    <bpmn:scriptTask id=\"script\" " + atributs + "><bpmn:script><![CDATA[" + script + "]]></bpmn:script></bpmn:scriptTask>\n" +
			"    <bpmn:sequenceFlow id=\"f2\" sourceRef=\"script\" targetRef=\"espera\"/>\n" +
			"    <bpmn:userTask id=\"espera\"/>\n" +
			"    <bpmn:sequenceFlow id=\"f3\" sourceRef=\"espera\" targetRef=\"fi\"/>\n" +
			"    <bpmn:endEvent id=\"fi\"/>\n" +
			"  </bpmn:process>\n" +
			"</bpmn:definitions>";
	}

	private static final Map<String, Map<String, Object>> DADES = new ConcurrentHashMap<>();
	private static ProcessEngine processEngine;

	@BeforeAll
	static void arrancarMotor() {
		HeliumServiceTaskXMLConverter.registrar();
		MotorHeliumService motor = mock(MotorHeliumService.class);
		// Com a Helium, cada lectura en dona una còpia: l'script ha de tornar a llegir després d'escriure
		when(motor.getDadesProces(anyString())).thenAnswer(i -> new HashMap<>(dades(i.getArgument(0))));
		when(motor.getHeliumApi(anyString())).thenAnswer(i -> heliumApi(i.getArgument(0)));
		ProcessEngineConfigurationImpl configuration = (ProcessEngineConfigurationImpl) ProcessEngineConfiguration
			.createStandaloneInMemProcessEngineConfiguration()
			.setJdbcUrl("jdbc:h2:mem:helium-scripts;DB_CLOSE_DELAY=-1");
		Map<Object, Object> beans = new HashMap<>();
		beans.put(HeliumHandlerJavaDelegate.BEAN_NAME, new HeliumHandlerJavaDelegate(motor));
		configuration.setBeans(beans);
		FlowableConfig.afegirHeliumPreDeployer(configuration);
		FlowableConfig.afegirAgendaHelium(configuration);
		FlowableConfig.afegirResolutorDadesHelium(configuration, HeliumScriptTaskFlowableTest::dades);
		FlowableConfig.afegirDadesSubprocessos(configuration, () -> motor);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService().createDeployment()
			.addString("llegir.bpmn20.xml", bpmn("scriptLlegir", "scriptFormat=\"groovy\" helium:resultVariable=\"resultat\"",
				"heliumApi.setVariable('doble', quantitat * 2)\n" +
				"heliumApi.setVariable('quantitat', 7)\n" +
				"quantitat + 1"))
			.addString("desar.bpmn20.xml", bpmn("scriptDesar", "helium:autoStoreVariables=\"true\"",
				"total = quantitat + 1\n" +
				"def local = 3\n" +
				"for (int i = 0; i < 2; i++) { total += local }"))
			.addString("js.bpmn20.xml", bpmn("scriptJs", "scriptFormat=\"javascript\"", "var a = 1;"))
			.addString("error.bpmn20.xml", bpmn("scriptError", "", "inexistent + 1"))
			.deploy();
	}

	@AfterAll
	static void aturarMotor() {
		if (processEngine != null) {
			processEngine.close();
		}
	}

	@Test
	void lScriptLlegeixIEscriuLesDadesDeLExpedientINoLesDelMotor() {
		String pid = iniciar("scriptLlegir", Map.of("quantitat", 5L));
		Map<String, Object> dades = dades(pid);
		// Llegeix la dada pel codi i, després de setVariable, en veu el valor nou
		assertEquals(10L, dades.get("doble"));
		assertEquals(7, dades.get("quantitat"));
		// El resultat va a la dada resultVariable
		assertEquals(8, dades.get("resultat"));
		assertTrue(processEngine.getRuntimeService().getVariables(pid).isEmpty(),
			"L'script no ha de crear variables del motor");
	}

	@Test
	void ambAutoStoreLesVariablesAssignadesEsDesenALesDades() {
		String pid = iniciar("scriptDesar", Map.of("quantitat", 5L));
		Map<String, Object> dades = dades(pid);
		assertEquals(12L, dades.get("total"));
		// Les variables locals (def) no es desen
		assertFalse(dades.containsKey("local"));
		assertFalse(dades.containsKey("heliumApi"));
		assertTrue(processEngine.getRuntimeService().getVariables(pid).isEmpty());
	}

	@Test
	void nomesSAdmetenScriptsGroovy() {
		FlowableException ex = assertThrows(FlowableException.class, () -> iniciar("scriptJs", Map.of()));
		assertTrue(ex.getMessage().contains("han de ser Groovy"), ex.getMessage());
	}

	@Test
	void unaVariableQueNoEsDadaDonaError() {
		FlowableException ex = assertThrows(FlowableException.class, () -> iniciar("scriptError", Map.of()));
		assertTrue(ex.getMessage().contains("Error executant l'script de la tasca script"), ex.getMessage());
		assertTrue(ex.getMessage().contains("inexistent"), ex.getMessage());
	}

	private static String iniciar(String clau, Map<String, Object> dadesInicials) {
		String pid = clau + "-" + System.nanoTime();
		dades(pid).putAll(dadesInicials);
		ProcessInstance instancia = processEngine.getRuntimeService().createProcessInstanceBuilder()
			.processDefinitionKey(clau)
			.predefineProcessInstanceId(pid)
			.start();
		return instancia.getId();
	}

	private static Map<String, Object> dades(String processInstanceId) {
		return DADES.computeIfAbsent(processInstanceId, k -> new ConcurrentHashMap<>());
	}

	private static HeliumApi heliumApi(String processInstanceId) {
		HeliumApi api = mock(HeliumApi.class);
		doAnswer(i -> {
			Object valor = i.getArgument(1);
			if (valor == null) {
				dades(processInstanceId).remove(i.getArgument(0));
			} else {
				dades(processInstanceId).put(i.getArgument(0), valor);
			}
			return null;
		}).when(api).setVariable(anyString(), any());
		return api;
	}

}
