package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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

	/** Dues branques paral·leles de dues passes; la primera es torna a bifurcar (x i y) abans de b2. */
	private static final String BPMN_NIAT =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"niat\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"n1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"n2\" sourceRef=\"a\" targetRef=\"fork\"/>" +
		"    <parallelGateway id=\"fork\"/>" +
		"    <sequenceFlow id=\"n3\" sourceRef=\"fork\" targetRef=\"b1\"/>" +
		"    <sequenceFlow id=\"n4\" sourceRef=\"fork\" targetRef=\"c1\"/>" +
		"    <userTask id=\"b1\" name=\"B1\"/>" +
		"    <sequenceFlow id=\"n5\" sourceRef=\"b1\" targetRef=\"forkB\"/>" +
		"    <parallelGateway id=\"forkB\"/>" +
		"    <sequenceFlow id=\"n6\" sourceRef=\"forkB\" targetRef=\"x\"/>" +
		"    <sequenceFlow id=\"n7\" sourceRef=\"forkB\" targetRef=\"y\"/>" +
		"    <userTask id=\"x\" name=\"X\"/>" +
		"    <userTask id=\"y\" name=\"Y\"/>" +
		"    <sequenceFlow id=\"n8\" sourceRef=\"x\" targetRef=\"joinB\"/>" +
		"    <sequenceFlow id=\"n9\" sourceRef=\"y\" targetRef=\"joinB\"/>" +
		"    <parallelGateway id=\"joinB\"/>" +
		"    <sequenceFlow id=\"n10\" sourceRef=\"joinB\" targetRef=\"b2\"/>" +
		"    <userTask id=\"b2\" name=\"B2\"/>" +
		"    <sequenceFlow id=\"n11\" sourceRef=\"b2\" targetRef=\"join\"/>" +
		"    <userTask id=\"c1\" name=\"C1\"/>" +
		"    <sequenceFlow id=\"n12\" sourceRef=\"c1\" targetRef=\"c2\"/>" +
		"    <userTask id=\"c2\" name=\"C2\"/>" +
		"    <sequenceFlow id=\"n13\" sourceRef=\"c2\" targetRef=\"join\"/>" +
		"    <parallelGateway id=\"join\"/>" +
		"    <sequenceFlow id=\"n14\" sourceRef=\"join\" targetRef=\"d\"/>" +
		"    <userTask id=\"d\" name=\"D\"/>" +
		"    <sequenceFlow id=\"n15\" sourceRef=\"d\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	/** Una branca dins un subprocés incrustat (s1 → s2) i una altra fora (c1 → c2). */
	private static final String BPMN_AMBIT =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"ambit\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"m1\" sourceRef=\"inici\" targetRef=\"fork\"/>" +
		"    <parallelGateway id=\"fork\"/>" +
		"    <sequenceFlow id=\"m2\" sourceRef=\"fork\" targetRef=\"sp\"/>" +
		"    <sequenceFlow id=\"m3\" sourceRef=\"fork\" targetRef=\"c1\"/>" +
		"    <subProcess id=\"sp\">" +
		"      <startEvent id=\"iniciSp\"/>" +
		"      <sequenceFlow id=\"k1\" sourceRef=\"iniciSp\" targetRef=\"s1\"/>" +
		"      <userTask id=\"s1\" name=\"S1\"/>" +
		"      <sequenceFlow id=\"k2\" sourceRef=\"s1\" targetRef=\"s2\"/>" +
		"      <userTask id=\"s2\" name=\"S2\"/>" +
		"      <sequenceFlow id=\"k3\" sourceRef=\"s2\" targetRef=\"fiSp\"/>" +
		"      <endEvent id=\"fiSp\"/>" +
		"    </subProcess>" +
		"    <sequenceFlow id=\"m4\" sourceRef=\"sp\" targetRef=\"join\"/>" +
		"    <userTask id=\"c1\" name=\"C1\"/>" +
		"    <sequenceFlow id=\"m5\" sourceRef=\"c1\" targetRef=\"c2\"/>" +
		"    <userTask id=\"c2\" name=\"C2\"/>" +
		"    <sequenceFlow id=\"m6\" sourceRef=\"c2\" targetRef=\"join\"/>" +
		"    <parallelGateway id=\"join\"/>" +
		"    <sequenceFlow id=\"m7\" sourceRef=\"join\" targetRef=\"d\"/>" +
		"    <userTask id=\"d\" name=\"D\"/>" +
		"    <sequenceFlow id=\"m8\" sourceRef=\"d\" targetRef=\"fi\"/>" +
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
			.addString("niat.bpmn20.xml", BPMN_NIAT)
			.addString("ambit.bpmn20.xml", BPMN_AMBIT)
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
	void duesBranquesQueHanAvancatTornenCadaUnaASaPassa() {
		// 2→2: c2 i un flux que espera al join tornen a b2 i c1
		ProcessInstance pi = iniciar("niat");
		completar(pi, "a", "b1", "x", "y");
		assertEquals(List.of("b2", "c1"), activitats(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(pi, "b2", "c1");
		assertEquals(List.of("c2", "join"), engine.getEstatMotor(pi.getId()).getInstancies().get(0).getActivitats());

		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("b2", "c1"), activitats(pi));

		// El join compta bé les arribades: cal completar les dues branques
		completar(pi, "b2", "c1");
		assertEquals(List.of("c2"), activitats(pi));
		completar(pi, "c2");
		assertEquals(List.of("d"), activitats(pi));
	}

	@Test
	void tresFluxosTornenADuesActivitatsIRefer() {
		ProcessInstance pi = iniciar("niat");
		completar(pi, "a");
		EstatMotorDto fotoB1C1 = engine.getEstatMotor(pi.getId());
		completar(pi, "b1", "c1");
		assertEquals(List.of("c2", "x", "y"), activitats(pi));
		EstatMotorDto fotoXYC2 = engine.getEstatMotor(pi.getId());

		// 3→2: x i y s'ajunten a b1, c2 torna a c1
		engine.restaurarEstatMotor(pi.getId(), fotoB1C1);
		assertEquals(List.of("b1", "c1"), activitats(pi));

		// 2→3 (com en refer): b1 es bifurca a x i y, c1 avança a c2. Ja no són les execucions de la foto
		engine.restaurarEstatMotor(pi.getId(), fotoXYC2);
		assertEquals(List.of("c2", "x", "y"), activitats(pi));

		// joinB espera x i y, i el join espera b2 i c2
		completar(pi, "x");
		assertEquals(List.of("c2", "y"), activitats(pi));
		completar(pi, "y", "b2");
		assertEquals(List.of("c2"), activitats(pi));
		completar(pi, "c2");
		assertEquals(List.of("d"), activitats(pi));
	}

	@Test
	void unaFotoSenseExecucionsTambeSAparella() {
		// Fotos d'abans de desar les execucions: s'aparellen per l'historial i el graf
		ProcessInstance pi = iniciar("niat");
		completar(pi, "a", "b1", "x", "y");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		foto.getInstancies().forEach(i -> i.getExecucions().clear());
		completar(pi, "b2", "c1");

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("b2", "c1"), activitats(pi));
		completar(pi, "b2", "c1", "c2");
		assertEquals(List.of("d"), activitats(pi));
	}

	@Test
	void cadaFluxTornaDinsElSeuAmbitSenseTancarElSubprocesIncrustat() {
		ProcessInstance pi = iniciar("ambit");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertEquals(List.of("c1", "s1"), activitats(pi));
		String subproces = execucioSubproces(pi);
		completar(pi, "s1", "c1");
		assertEquals(List.of("c2", "s2"), activitats(pi));

		// Fotos antigues i noves: sense les execucions, l'àmbit i el graf també aparellen s2 → s1 i c2 → c1
		for (boolean ambExecucions : new boolean[] {true, false}) {
			EstatMotorDto copia = engine.getEstatMotor(pi.getId());
			if (!ambExecucions) {
				foto.getInstancies().forEach(i -> i.getExecucions().clear());
			}
			engine.restaurarEstatMotor(pi.getId(), foto);
			assertEquals(List.of("c1", "s1"), activitats(pi));
			assertEquals(subproces, execucioSubproces(pi), "El subprocés incrustat no s'ha tancat i tornat a obrir");
			engine.restaurarEstatMotor(pi.getId(), copia);
			assertEquals(List.of("c2", "s2"), activitats(pi));
			assertEquals(subproces, execucioSubproces(pi));
		}

		completar(pi, "s2", "c2");
		assertEquals(List.of("d"), activitats(pi));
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
	void esPotTornarAUnSubprocesFinalitzat() {
		ProcessInstance pi = iniciar("pare");
		processEngine.getTaskService().complete(tasca(pi, "p").getId());
		ProcessInstance fill = processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(pi.getId()).singleResult();
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(fill, "s").getId());
		assertEquals(List.of("q"), activitats(pi));

		// Es reactiva amb el mateix id (HeliumReactivacioProcessosFlowableTest en prova els detalls)
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of(), activitats(pi), "El pare torna a esperar a la crida");
		assertEquals(fill.getId(), processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(pi.getId()).singleResult().getId());
		assertEquals(List.of("s"), activitats(fill));
	}

	@Test
	void esPotReactivarUnProcesFinalitzat() {
		ProcessInstance pi = iniciar("lineal");
		processEngine.getTaskService().complete(tasca(pi, "a").getId());
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getTaskService().complete(tasca(pi, "b").getId());
		assertNull(engine.getEstatMotor(pi.getId()));

		// Es reactiva amb el mateix id (HeliumReactivacioProcessosFlowableTest en prova els detalls)
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("b"), activitats(pi));
	}

	private ProcessInstance iniciar(String clau) {
		return processEngine.getRuntimeService().startProcessInstanceByKey(clau);
	}

	private String execucioSubproces(ProcessInstance pi) {
		return processEngine.getRuntimeService().createExecutionQuery()
			.processInstanceId(pi.getId())
			.activityId("sp")
			.list()
			.stream()
			.filter(e -> !e.isEnded())
			.map(org.flowable.engine.runtime.Execution::getId)
			.findFirst()
			.orElse(null);
	}

	private void completar(ProcessInstance pi, String... claus) {
		for (String clau : claus) {
			processEngine.getTaskService().complete(tasca(pi, clau).getId());
		}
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
