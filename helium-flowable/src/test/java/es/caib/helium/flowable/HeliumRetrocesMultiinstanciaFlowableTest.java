package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Retrocés del motor amb activitats multiinstància ({@link MultiInstanciaFlowable}): es torna a l'estat de les
 * instàncies de la foto (quines estaven acabades i quines en curs, amb el seu element), també dins la mateixa
 * activitat, entrant-hi i sortint-ne.
 */
public class HeliumRetrocesMultiinstanciaFlowableTest {

	private static final List<String> REVISORS = List.of("anna", "biel", "cesc");

	private static String bpmnRevisio(String id, boolean sequencial) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
			"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"" +
			" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">" +
			"  <process id=\"" + id + "\" isExecutable=\"true\">" +
			"    <startEvent id=\"inici\"/>" +
			"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
			"    <userTask id=\"a\" name=\"A\"/>" +
			"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"revisar\"/>" +
			"    <userTask id=\"revisar\" name=\"Revisar\" flowable:assignee=\"${revisor}\">" +
			"      <multiInstanceLoopCharacteristics isSequential=\"" + sequencial + "\"" +
			"          flowable:collection=\"revisors\" flowable:elementVariable=\"revisor\"/>" +
			"    </userTask>" +
			"    <sequenceFlow id=\"f3\" sourceRef=\"revisar\" targetRef=\"b\"/>" +
			"    <userTask id=\"b\" name=\"B\"/>" +
			"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
			"    <endEvent id=\"fi\"/>" +
			"  </process>" +
			"</definitions>";
	}

	/** Subprocés incrustat multiinstància (dues instàncies) amb dues tasques. */
	private static final String BPMN_SUBPROCES =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"" +
		" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"miSubproces\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"sp\"/>" +
		"    <subProcess id=\"sp\">" +
		"      <multiInstanceLoopCharacteristics isSequential=\"false\"><loopCardinality>2</loopCardinality></multiInstanceLoopCharacteristics>" +
		"      <startEvent id=\"iniciSp\"/>" +
		"      <sequenceFlow id=\"k1\" sourceRef=\"iniciSp\" targetRef=\"s1\"/>" +
		"      <userTask id=\"s1\" name=\"S1\"/>" +
		"      <sequenceFlow id=\"k2\" sourceRef=\"s1\" targetRef=\"s2\"/>" +
		"      <userTask id=\"s2\" name=\"S2\"/>" +
		"      <sequenceFlow id=\"k3\" sourceRef=\"s2\" targetRef=\"fiSp\"/>" +
		"      <endEvent id=\"fiSp\"/>" +
		"    </subProcess>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"sp\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	private static ProcessEngine processEngine;
	private static FlowableEngineImpl engine;

	@BeforeAll
	static void arrancarMotor() throws Exception {
		ProcessEngineConfigurationImpl configuration = (ProcessEngineConfigurationImpl) ProcessEngineConfiguration
			.createStandaloneInMemProcessEngineConfiguration()
			.setJdbcUrl("jdbc:h2:mem:helium-retroces-mi;DB_CLOSE_DELAY=-1");
		FlowableConfig.afegirAgendaHelium(configuration);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService()
			.createDeployment()
			.addString("miParalel.bpmn20.xml", bpmnRevisio("miParalel", false))
			.addString("miSequencial.bpmn20.xml", bpmnRevisio("miSequencial", true))
			.addString("miSubproces.bpmn20.xml", BPMN_SUBPROCES)
			.deploy();
		engine = new FlowableEngineImpl();
		Field camp = FlowableEngineImpl.class.getDeclaredField("processEngine");
		camp.setAccessible(true);
		camp.set(engine, processEngine);
	}

	@AfterAll
	static void aturarMotor() {
		if (processEngine != null) {
			processEngine.close();
		}
	}

	@Test
	void paralelaDesferUnaRevisioDinsLaMateixaActivitat() {
		ProcessInstance pi = iniciar("miParalel");
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertEquals(List.of("anna", "biel", "cesc"), revisors(pi));
		Task biel = revisio(pi, "biel");
		completar(biel);
		assertEquals(List.of("anna", "cesc"), revisors(pi));

		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("anna", "biel", "cesc"), revisors(pi));
		// La tasca de la foto s'enllaça amb la nova de la mateixa instància
		assertEquals(revisio(pi, "biel").getId(), tasquesNoves.get(biel.getId()));

		// Cal acabar les tres revisions per sortir de l'activitat
		completar(revisio(pi, "anna"));
		completar(revisio(pi, "biel"));
		assertEquals(List.of("cesc"), revisors(pi));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void paralelaTornarDinsLaMultiinstanciaDesDespres() {
		ProcessInstance pi = iniciar("miParalel");
		completar(pi, "a");
		completar(revisio(pi, "anna"));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(revisio(pi, "biel"));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));

		// La multiinstància es crea de nou amb anna ja acabada
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("biel", "cesc"), revisors(pi));
		assertEquals(3, processEngine.getRuntimeService().getVariable(arrel(pi), MultiInstanciaFlowable.NR_INSTANCIES));
		completar(revisio(pi, "biel"));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi), "Anna ja comptava com a acabada");
	}

	@Test
	void paralelaReferMarcaAcabadaSenseExecutarLaTasca() {
		ProcessInstance pi = iniciar("miParalel");
		completar(pi, "a");
		EstatMotorDto fotoInici = engine.getEstatMotor(pi.getId());
		completar(revisio(pi, "anna"));
		EstatMotorDto fotoAnnaAcabada = engine.getEstatMotor(pi.getId());

		engine.restaurarEstatMotor(pi.getId(), fotoInici);
		assertEquals(List.of("anna", "biel", "cesc"), revisors(pi));
		// Com en refer: anna torna a estar acabada, sense que se n'executi la sortida
		engine.restaurarEstatMotor(pi.getId(), fotoAnnaAcabada);
		assertEquals(List.of("biel", "cesc"), revisors(pi));
		completar(revisio(pi, "biel"));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void paralelaSortirDeLaMultiinstanciaCapALaTascaAnterior() {
		ProcessInstance pi = iniciar("miParalel");
		EstatMotorDto fotoA = engine.getEstatMotor(pi.getId());
		completar(pi, "a");
		completar(revisio(pi, "anna"));

		engine.restaurarEstatMotor(pi.getId(), fotoA);
		assertEquals(List.of("a"), tasques(pi));
		completar(pi, "a");
		assertEquals(List.of("anna", "biel", "cesc"), revisors(pi));
	}

	@Test
	void sequencialTornarALaInstanciaAnterior() {
		ProcessInstance pi = iniciar("miSequencial");
		completar(pi, "a");
		completar(revisio(pi, "anna"));
		assertEquals(List.of("biel"), revisors(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(revisio(pi, "biel"));
		assertEquals(List.of("cesc"), revisors(pi));

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("biel"), revisors(pi));
		completar(revisio(pi, "biel"));
		assertEquals(List.of("cesc"), revisors(pi));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void sequencialTornarDinsLaMultiinstanciaDesDespres() {
		ProcessInstance pi = iniciar("miSequencial");
		completar(pi, "a");
		completar(revisio(pi, "anna"));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(revisio(pi, "biel"));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("biel"), revisors(pi));
		assertEquals(1, processEngine.getRuntimeService().getVariable(arrel(pi), MultiInstanciaFlowable.NR_COMPLETADES));
		completar(revisio(pi, "biel"));
		completar(revisio(pi, "cesc"));
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void unaFotoAnteriorAmbMultiinstanciaNoEsPotRestaurar() {
		ProcessInstance pi = iniciar("miParalel");
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		foto.setVersio(0);
		completar(revisio(pi, "anna"));
		List<String> errors = engine.comprovarRestauracioEstatMotor(pi.getId(), foto);
		assertFalse(errors.isEmpty());
		assertTrue(errors.get(0).contains("anterior"), errors.get(0));
	}

	@Test
	void unElementQueNoEsUnValorSimpleNoEsPotTornarAIniciar() {
		// Elements que són llistes: no es desen a la foto
		ProcessInstance pi = processEngine.getRuntimeService().startProcessInstanceByKey(
				"miParalel", Map.of("revisors", List.of(List.of("anna"), List.of("biel"))));
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty(), "Sense canvis no cal");
		processEngine.getTaskService().createTaskQuery().processInstanceId(pi.getId()).list().forEach(this::completar);
		assertEquals(List.of("b"), tasques(pi));

		List<String> errors = engine.comprovarRestauracioEstatMotor(pi.getId(), foto);
		assertFalse(errors.isEmpty());
		assertTrue(errors.get(0).contains("no és un valor simple"), errors.get(0));
	}

	@Test
	void unSubprocesMultiinstanciaNomesSAdmetSiNoHaCanviat() {
		ProcessInstance pi = iniciar("miSubproces");
		EstatMotorDto fotoA = engine.getEstatMotor(pi.getId());
		completar(pi, "a");
		EstatMotorDto fotoDins = engine.getEstatMotor(pi.getId());
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), fotoDins).isEmpty(), "Sense canvis");

		// Una instància avança: no se'n pot recrear l'estat
		completar(processEngine.getTaskService().createTaskQuery().processInstanceId(pi.getId())
			.taskDefinitionKey("s1").list().get(0));
		List<String> errors = engine.comprovarRestauracioEstatMotor(pi.getId(), fotoDins);
		assertFalse(errors.isEmpty());
		assertTrue(errors.get(0).contains("subprocés multiinstància"), errors.get(0));

		// Sortir-ne sí que es pot
		engine.restaurarEstatMotor(pi.getId(), fotoA);
		assertEquals(List.of("a"), tasques(pi));
	}

	private ProcessInstance iniciar(String clau) {
		return processEngine.getRuntimeService().startProcessInstanceByKey(clau, Map.of("revisors", REVISORS));
	}

	private void completar(ProcessInstance pi, String clau) {
		completar(processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.taskDefinitionKey(clau)
			.singleResult());
	}

	private void completar(Task tasca) {
		processEngine.getTaskService().complete(tasca.getId());
	}

	private Task revisio(ProcessInstance pi, String revisor) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.taskDefinitionKey("revisar")
			.taskAssignee(revisor)
			.singleResult();
	}

	/** Revisors amb la tasca oberta (l'assignació ve de l'element de la instància). */
	private List<String> revisors(ProcessInstance pi) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.taskDefinitionKey("revisar")
			.list()
			.stream()
			.map(Task::getAssignee)
			.sorted()
			.collect(Collectors.toList());
	}

	private List<String> tasques(ProcessInstance pi) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.list()
			.stream()
			.map(Task::getTaskDefinitionKey)
			.sorted()
			.collect(Collectors.toList());
	}

	private String arrel(ProcessInstance pi) {
		return processEngine.getRuntimeService().createExecutionQuery()
			.processInstanceId(pi.getId())
			.list()
			.stream()
			// La consulta per activityId només torna execucions actives, i l'arrel no ho és
			.filter(e -> "revisar".equals(e.getActivityId()))
			.filter(MultiInstanciaFlowable::esArrel)
			.map(org.flowable.engine.runtime.Execution::getId)
			.findFirst()
			.orElseThrow();
	}

}
