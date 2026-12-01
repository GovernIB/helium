package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
 * Foto i restauració de l'estat del motor per al retrocés ({@link EstatMotorFlowable}): el procés torna a les
 * activitats de la foto sense tornar a executar les del mig, les tasques recreades s'enllacen amb les de la foto i
 * en recuperen l'assignació.
 */
public class HeliumRetrocesMotorFlowableTest {

	private static final String BPMN_LINEAL =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"lineal\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <boundaryEvent id=\"temps\" attachedToRef=\"a\" cancelActivity=\"true\">" +
		"      <timerEventDefinition><timeDuration>PT1H</timeDuration></timerEventDefinition>" +
		"    </boundaryEvent>" +
		"    <sequenceFlow id=\"fTemps\" sourceRef=\"temps\" targetRef=\"fiTemps\"/>" +
		"    <endEvent id=\"fiTemps\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"b\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	private static final String BPMN_PARALEL =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"paralel\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"p1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"p2\" sourceRef=\"a\" targetRef=\"fork\"/>" +
		"    <parallelGateway id=\"fork\"/>" +
		"    <sequenceFlow id=\"p3\" sourceRef=\"fork\" targetRef=\"b\"/>" +
		"    <sequenceFlow id=\"p4\" sourceRef=\"fork\" targetRef=\"c\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <userTask id=\"c\" name=\"C\"/>" +
		"    <sequenceFlow id=\"p5\" sourceRef=\"b\" targetRef=\"join\"/>" +
		"    <sequenceFlow id=\"p6\" sourceRef=\"c\" targetRef=\"join\"/>" +
		"    <parallelGateway id=\"join\"/>" +
		"    <sequenceFlow id=\"p7\" sourceRef=\"join\" targetRef=\"d\"/>" +
		"    <userTask id=\"d\" name=\"D\"/>" +
		"    <sequenceFlow id=\"p8\" sourceRef=\"d\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	private static final String BPMN_PARE =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"pare\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"s1\" sourceRef=\"inici\" targetRef=\"p\"/>" +
		"    <userTask id=\"p\" name=\"P\"/>" +
		"    <sequenceFlow id=\"s2\" sourceRef=\"p\" targetRef=\"crida\"/>" +
		"    <callActivity id=\"crida\" calledElement=\"fill\"/>" +
		"    <sequenceFlow id=\"s3\" sourceRef=\"crida\" targetRef=\"q\"/>" +
		"    <userTask id=\"q\" name=\"Q\"/>" +
		"    <sequenceFlow id=\"s4\" sourceRef=\"q\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	private static final String BPMN_FILL =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"fill\" isExecutable=\"true\">" +
		"    <startEvent id=\"iniciFill\"/>" +
		"    <sequenceFlow id=\"t1\" sourceRef=\"iniciFill\" targetRef=\"s\"/>" +
		"    <userTask id=\"s\" name=\"S\"/>" +
		"    <sequenceFlow id=\"t2\" sourceRef=\"s\" targetRef=\"fiFill\"/>" +
		"    <endEvent id=\"fiFill\"/>" +
		"  </process>" +
		"</definitions>";

	private static ProcessEngine processEngine;
	private static FlowableEngineImpl engine;

	@BeforeAll
	static void arrancarMotor() throws Exception {
		ProcessEngineConfigurationImpl configuration = (ProcessEngineConfigurationImpl) ProcessEngineConfiguration
			.createStandaloneInMemProcessEngineConfiguration()
			.setJdbcUrl("jdbc:h2:mem:helium-retroces;DB_CLOSE_DELAY=-1");
		FlowableConfig.afegirAgendaHelium(configuration);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService()
			.createDeployment()
			.addString("lineal.bpmn20.xml", BPMN_LINEAL)
			.addString("paralel.bpmn20.xml", BPMN_PARALEL)
			.addString("pare.bpmn20.xml", BPMN_PARE)
			.addString("fill.bpmn20.xml", BPMN_FILL)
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
	void tornaALaTascaAnteriorAmbUnaTascaNovaIAmbLAssignacio() {
		ProcessInstance pi = iniciar("lineal");
		Task a = tasca(pi, "a");
		processEngine.getTaskService().setAssignee(a.getId(), "usuari1");
		processEngine.getTaskService().addCandidateGroup(a.getId(), "grup1");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertEquals(List.of("a"), foto.getInstancies().get(0).getActivitats(),
			"L'event de frontera no és un flux en espera");

		processEngine.getTaskService().complete(a.getId());
		assertEquals(List.of("b"), activitats(pi));
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());

		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("a"), activitats(pi));
		Task novaA = tasca(pi, "a");
		assertNotEquals(a.getId(), novaA.getId());
		assertEquals(Map.of(a.getId(), novaA.getId()), tasquesNoves);
		assertEquals("usuari1", novaA.getAssignee());
		assertTrue(processEngine.getTaskService().getIdentityLinksForTask(novaA.getId()).stream()
			.anyMatch(l -> "grup1".equals(l.getGroupId())));
		assertEquals(1, processEngine.getManagementService().createTimerJobQuery().processInstanceId(pi.getId()).count(),
			"El timer de frontera es torna a crear en entrar a la tasca");
	}

	@Test
	void sensseCanvisNoMouResINomesRestauraLAssignacio() {
		ProcessInstance pi = iniciar("lineal");
		Task a = tasca(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().setAssignee(a.getId(), "altre");

		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);
		assertTrue(tasquesNoves.isEmpty());
		Task mateixa = tasca(pi, "a");
		assertEquals(a.getId(), mateixa.getId());
		assertNull(mateixa.getAssignee());
	}

	@Test
	void desfaElForkIElJoinParcial() {
		ProcessInstance pi = iniciar("paralel");
		EstatMotorDto fotoA = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(pi, "a").getId());
		assertEquals(List.of("b", "c"), activitats(pi));
		EstatMotorDto fotoBC = engine.getEstatMotor(pi.getId());

		// Una branca arriba al join i espera l'altra
		processEngine.getTaskService().complete(tasca(pi, "b").getId());
		assertEquals(List.of("c", "join"), engine.getEstatMotor(pi.getId()).getInstancies().get(0).getActivitats());
		engine.restaurarEstatMotor(pi.getId(), fotoBC);
		assertEquals(List.of("b", "c"), activitats(pi));

		// Les dues branques tornen a l'activitat d'abans del fork
		engine.restaurarEstatMotor(pi.getId(), fotoA);
		assertEquals(List.of("a"), activitats(pi));

		// I el procés continua amb normalitat
		processEngine.getTaskService().complete(tasca(pi, "a").getId());
		processEngine.getTaskService().complete(tasca(pi, "b").getId());
		processEngine.getTaskService().complete(tasca(pi, "c").getId());
		assertEquals(List.of("d"), activitats(pi));
	}

	@Test
	void desprésDelJoinTornaALesDuesBranques() {
		ProcessInstance pi = iniciar("paralel");
		processEngine.getTaskService().complete(tasca(pi, "a").getId());
		processEngine.getTaskService().complete(tasca(pi, "b").getId());
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(pi, "c").getId());
		assertEquals(List.of("d"), activitats(pi));

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("c"), activitats(pi));
		processEngine.getTaskService().complete(tasca(pi, "c").getId());
		assertEquals(List.of("d"), activitats(pi), "La branca que esperava al join encara hi és");
	}

	@Test
	void eliminaElSubprocesIniciatDespres() {
		ProcessInstance pi = iniciar("pare");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(pi, "p").getId());
		ProcessInstance fill = processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(pi.getId()).singleResult();
		assertNotNull(fill);
		EstatMotorDto fotoFill = engine.getEstatMotor(pi.getId());
		assertEquals(2, fotoFill.getInstancies().size());
		assertEquals("crida", fotoFill.getInstancies().get(1).getPareActivitatId());

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("p"), activitats(pi));
		assertNull(processEngine.getRuntimeService().createProcessInstanceQuery()
			.processInstanceId(fill.getId()).singleResult());
	}

	@Test
	void noEsPotTornarAUnSubprocesFinalitzat() {
		ProcessInstance pi = iniciar("pare");
		processEngine.getTaskService().complete(tasca(pi, "p").getId());
		ProcessInstance fill = processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(pi.getId()).singleResult();
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(fill, "s").getId());
		assertEquals(List.of("q"), activitats(pi));

		List<String> errors = engine.comprovarRestauracioEstatMotor(pi.getId(), foto);
		assertFalse(errors.isEmpty());
		assertThrows(IllegalStateException.class, () -> engine.restaurarEstatMotor(pi.getId(), foto));
		assertEquals(List.of("q"), activitats(pi), "Si no es pot, no es toca res");
	}

	@Test
	void noEsPotReactivarUnProcesFinalitzat() {
		ProcessInstance pi = iniciar("lineal");
		processEngine.getTaskService().complete(tasca(pi, "a").getId());
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(pi, "b").getId());
		assertNull(engine.getEstatMotor(pi.getId()));
		assertFalse(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
	}

	private ProcessInstance iniciar(String clau) {
		return processEngine.getRuntimeService().startProcessInstanceByKey(clau);
	}

	private Task tasca(ProcessInstance pi, String clau) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.taskDefinitionKey(clau)
			.singleResult();
	}

	private List<String> activitats(ProcessInstance pi) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi.getId())
			.list()
			.stream()
			.map(Task::getTaskDefinitionKey)
			.sorted()
			.collect(Collectors.toList());
	}

}
