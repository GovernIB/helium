package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.flowable.engine.HistoryService;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Purga de l'historial del motor ({@link HistoricMotorFlowable}): esborra activitats i variables d'un procés acabat i
 * dels seus subprocessos, i en conserva les instàncies i les tasques.
 */
public class HistoricMotorFlowableTest {

	private static final String CAPCALERA =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
		"<bpmn:definitions xmlns:bpmn=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">\n";

	private static ProcessEngine processEngine;

	@BeforeAll
	static void arrancarMotor() {
		processEngine = ProcessEngineConfiguration
			.createStandaloneInMemProcessEngineConfiguration()
			.setJdbcUrl("jdbc:h2:mem:helium-historic;DB_CLOSE_DELAY=-1")
			.buildProcessEngine();
		processEngine.getRepositoryService().createDeployment()
			.addString("fill.bpmn20.xml", CAPCALERA +
				"  <bpmn:process id=\"fill\" isExecutable=\"true\">\n" +
				"    <bpmn:startEvent id=\"i\"/><bpmn:sequenceFlow id=\"f1\" sourceRef=\"i\" targetRef=\"t\"/>\n" +
				"    <bpmn:userTask id=\"t\"/><bpmn:sequenceFlow id=\"f2\" sourceRef=\"t\" targetRef=\"f\"/>\n" +
				"    <bpmn:endEvent id=\"f\"/>\n" +
				"  </bpmn:process>\n</bpmn:definitions>")
			.addString("pare.bpmn20.xml", CAPCALERA +
				"  <bpmn:process id=\"pare\" isExecutable=\"true\">\n" +
				"    <bpmn:startEvent id=\"i\"/><bpmn:sequenceFlow id=\"f1\" sourceRef=\"i\" targetRef=\"t\"/>\n" +
				"    <bpmn:userTask id=\"t\"/><bpmn:sequenceFlow id=\"f2\" sourceRef=\"t\" targetRef=\"c\"/>\n" +
				"    <bpmn:callActivity id=\"c\" calledElement=\"fill\"/><bpmn:sequenceFlow id=\"f3\" sourceRef=\"c\" targetRef=\"f\"/>\n" +
				"    <bpmn:endEvent id=\"f\"/>\n" +
				"  </bpmn:process>\n</bpmn:definitions>")
			.deploy();
	}

	@AfterAll
	static void aturarMotor() {
		if (processEngine != null) {
			processEngine.close();
		}
	}

	@Test
	void purgaLesActivitatsIVariablesIConservaInstanciesITasques() {
		String pid = processEngine.getRuntimeService()
			.startProcessInstanceByKey("pare", Map.of("text", "x".repeat(5000), "valor", 1)).getId();
		completarTasques(pid);
		String fill = processEngine.getHistoryService().createHistoricProcessInstanceQuery()
			.superProcessInstanceId(pid).singleResult().getId();
		completarTasques(fill);
		HistoryService historyService = processEngine.getHistoryService();
		assertTrue(historyService.createHistoricActivityInstanceQuery().processInstanceId(fill).count() > 0);
		assertTrue(historyService.createHistoricVariableInstanceQuery().processInstanceId(pid).count() > 0);

		long bytearraysAbans = bytearrays();
		int esborrades = HistoricMotorFlowable.purgar(processEngine, pid);

		assertTrue(esborrades > 0);
		for (String id : new String[] { pid, fill }) {
			assertEquals(0, historyService.createHistoricActivityInstanceQuery().processInstanceId(id).count());
			assertEquals(0, historyService.createHistoricVariableInstanceQuery().processInstanceId(id).count());
			assertNotNull(historyService.createHistoricProcessInstanceQuery().processInstanceId(id).singleResult());
			assertEquals(1, historyService.createHistoricTaskInstanceQuery().processInstanceId(id).count());
		}
		// El contingut binari de la variable llarga també s'ha esborrat
		assertTrue(bytearrays() < bytearraysAbans, "ACT_GE_BYTEARRAY: " + bytearraysAbans + " -> " + bytearrays());
	}

	@Test
	void noTocaUnProcesQueNoHaAcabat() {
		String pid = processEngine.getRuntimeService().startProcessInstanceByKey("pare").getId();
		assertEquals(-1, HistoricMotorFlowable.purgar(processEngine, pid));
		assertTrue(processEngine.getHistoryService().createHistoricActivityInstanceQuery().processInstanceId(pid).count() > 0);
	}

	private static long bytearrays() {
		return processEngine.getManagementService().getTableCount().entrySet().stream()
			.filter(e -> e.getKey().equalsIgnoreCase("ACT_GE_BYTEARRAY")).mapToLong(Map.Entry::getValue).sum();
	}

	private static void completarTasques(String processInstanceId) {
		processEngine.getTaskService().createTaskQuery().processInstanceId(processInstanceId).list()
			.forEach(tasca -> processEngine.getTaskService().complete(tasca.getId()));
	}

}
