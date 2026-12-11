package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.flowable.common.engine.impl.identity.Authentication;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Reactivació de processos acabats en el retrocés del motor ({@link ReactivacioProcessosFlowable}): el subprocés o el
 * procés principal es torna a crear amb el mateix identificador, a les activitats de la foto, sense executar-ne
 * l'inici.
 */
public class HeliumReactivacioProcessosFlowableTest {

	private static final String CAP =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"" +
		" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">";

	/** Subprocés cridat: un pas automàtic que compta, t1 i t2 (dins un subprocés incrustat). */
	private static final String BPMN_FILL = CAP +
		"  <process id=\"fill\" isExecutable=\"true\">" +
		"    <startEvent id=\"iniciFill\"/>" +
		"    <sequenceFlow id=\"g0\" sourceRef=\"iniciFill\" targetRef=\"comptar\"/>" +
		"    <serviceTask id=\"comptar\" flowable:class=\"" + HeliumReactivacioProcessosFlowableTest.Comptador.class.getName() + "\"/>" +
		"    <sequenceFlow id=\"g1\" sourceRef=\"comptar\" targetRef=\"t1\"/>" +
		"    <userTask id=\"t1\" name=\"T1\" flowable:assignee=\"${nom}\"/>" +
		"    <sequenceFlow id=\"g2\" sourceRef=\"t1\" targetRef=\"sp\"/>" +
		"    <subProcess id=\"sp\">" +
		"      <startEvent id=\"iniciSp\"/>" +
		"      <sequenceFlow id=\"k1\" sourceRef=\"iniciSp\" targetRef=\"t2\"/>" +
		"      <userTask id=\"t2\" name=\"T2\" flowable:assignee=\"${nom}\"/>" +
		"      <sequenceFlow id=\"k2\" sourceRef=\"t2\" targetRef=\"fiSp\"/>" +
		"      <endEvent id=\"fiSp\"/>" +
		"    </subProcess>" +
		"    <sequenceFlow id=\"g3\" sourceRef=\"sp\" targetRef=\"fiFill\"/>" +
		"    <endEvent id=\"fiFill\"/>" +
		"  </process>" +
		"</definitions>";

	/** Procés que crida {@code fill}; després de b pot tornar a la crida ({@code tornar}). */
	private static final String BPMN_PARE = CAP +
		"  <process id=\"pare\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\" flowable:initiator=\"iniciador\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"crida\"/>" +
		"    <callActivity id=\"crida\" calledElement=\"fill\">" +
		"      <extensionElements><flowable:in source=\"nom\" target=\"nom\"/></extensionElements>" +
		"    </callActivity>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"crida\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"g\"/>" +
		"    <exclusiveGateway id=\"g\" default=\"f6\"/>" +
		"    <sequenceFlow id=\"f5\" sourceRef=\"g\" targetRef=\"crida\">" +
		"      <conditionExpression>${tornar}</conditionExpression>" +
		"    </sequenceFlow>" +
		"    <sequenceFlow id=\"f6\" sourceRef=\"g\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	/** Dos nivells: {@code pareNiat} crida {@code intermedi}, que crida {@code fill}. */
	private static final String BPMN_NIAT = CAP +
		"  <process id=\"pareNiat\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"crida\"/>" +
		"    <callActivity id=\"crida\" calledElement=\"intermedi\">" +
		"      <extensionElements><flowable:in source=\"nom\" target=\"nom\"/></extensionElements>" +
		"    </callActivity>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"crida\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"  <process id=\"intermedi\" isExecutable=\"true\">" +
		"    <startEvent id=\"iniciIntermedi\"/>" +
		"    <sequenceFlow id=\"h1\" sourceRef=\"iniciIntermedi\" targetRef=\"crida2\"/>" +
		"    <callActivity id=\"crida2\" calledElement=\"fill\">" +
		"      <extensionElements><flowable:in source=\"nom\" target=\"nom\"/></extensionElements>" +
		"    </callActivity>" +
		"    <sequenceFlow id=\"h2\" sourceRef=\"crida2\" targetRef=\"x\"/>" +
		"    <userTask id=\"x\" name=\"X\"/>" +
		"    <sequenceFlow id=\"h3\" sourceRef=\"x\" targetRef=\"fiIntermedi\"/>" +
		"    <endEvent id=\"fiIntermedi\"/>" +
		"  </process>" +
		"</definitions>";

	/** Activitat de crida multiinstància: un {@code fill} per revisor. */
	private static final String BPMN_MI = CAP +
		"  <process id=\"pareMi\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"crida\"/>" +
		"    <callActivity id=\"crida\" calledElement=\"fill\">" +
		"      <extensionElements><flowable:in source=\"revisor\" target=\"nom\"/></extensionElements>" +
		"      <multiInstanceLoopCharacteristics isSequential=\"false\"" +
		"          flowable:collection=\"revisors\" flowable:elementVariable=\"revisor\"/>" +
		"    </callActivity>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"crida\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"</definitions>";

	/**
	 * Pas automàtic de l'inici de {@code fill}: en compta les execucions (la reactivació no l'ha de repetir) i converteix
	 * la variable d'entrada {@code nom} en una dada de Helium de la instància, com les entrades del subprocés: les
	 * tasques la llegeixen ({@code ${nom}}) de les dades de Helium, no del motor.
	 */
	public static class Comptador implements JavaDelegate {
		static final AtomicInteger EXECUCIONS = new AtomicInteger();

		@Override
		public void execute(DelegateExecution execution) {
			EXECUCIONS.incrementAndGet();
			Object nom = execution.getVariable("nom");
			if (nom != null) {
				dades(execution.getProcessInstanceId()).put("nom", nom);
				execution.removeVariable("nom");
			}
		}
	}

	/** Dades de Helium ({@code ExpedientDades}) per instància de procés. */
	private static final Map<String, Map<String, Object>> DADES = new ConcurrentHashMap<>();

	private static Map<String, Object> dades(String processInstanceId) {
		return DADES.computeIfAbsent(processInstanceId, k -> new ConcurrentHashMap<>());
	}

	private static ProcessEngine processEngine;
	private static FlowableEngineImpl engine;

	@BeforeAll
	static void arrancarMotor() throws Exception {
		ProcessEngineConfigurationImpl configuration = (ProcessEngineConfigurationImpl) ProcessEngineConfiguration
			.createStandaloneInMemProcessEngineConfiguration()
			.setJdbcUrl("jdbc:h2:mem:helium-retroces-reactivacio;DB_CLOSE_DELAY=-1");
		FlowableConfig.afegirAgendaHelium(configuration);
		FlowableConfig.afegirResolutorDadesHelium(configuration, HeliumReactivacioProcessosFlowableTest::dades);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService()
			.createDeployment()
			.addString("fill.bpmn20.xml", BPMN_FILL)
			.addString("pare.bpmn20.xml", BPMN_PARE)
			.addString("pareNiat.bpmn20.xml", BPMN_NIAT)
			.addString("pareMi.bpmn20.xml", BPMN_MI)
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
	void reactivaUnSubprocesAcabatAmbElMateixId() {
		ProcessInstance pi = iniciar("pare", Map.of("nom", "anna"));
		completar(pi, "a");
		String fill = subprocessos(pi).get(0);
		completarPas(pi, "t1");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		Task t2 = tasca(fill, "t2");
		completar(t2);
		assertNull(enCurs(fill), "El subprocés ha acabat");
		assertEquals(List.of("b"), tasques(pi.getId()));

		int execucions = Comptador.EXECUCIONS.get();
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);

		assertNotNull(enCurs(fill), "Es reactiva amb el mateix id");
		assertEquals(List.of(fill), subprocessos(pi));
		assertEquals(List.of(), tasques(pi.getId()));
		assertEquals(List.of("t2"), tasques(fill));
		assertEquals("anna", tasca(fill, "t2").getAssignee(), "Les dades de Helium del subprocés es conserven");
		assertNull(processEngine.getRuntimeService().getVariable(fill, "nom"), "No hi ha variable del motor");
		assertEquals(execucions, Comptador.EXECUCIONS.get(), "No es torna a executar l'inici del subprocés");
		assertEquals(tasca(fill, "t2").getId(), tasquesNoves.get(t2.getId()));
		HistoricProcessInstance historica = processEngine.getHistoryService()
			.createHistoricProcessInstanceQuery()
			.processInstanceId(fill)
			.singleResult();
		assertNull(historica.getEndTime(), "L'historial torna a estar obert");

		// El subprocés continua i torna al pare
		completar(tasca(fill, "t2"));
		assertNull(enCurs(fill));
		assertEquals(List.of("b"), tasques(pi.getId()));

		// I es pot tornar a reactivar
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("t2"), tasques(fill));
		assertEquals("anna", tasca(fill, "t2").getAssignee());
	}

	@Test
	void tornarALaCridaSubstitueixElSubprocesNou() {
		ProcessInstance pi = iniciar("pare", Map.of("nom", "anna"));
		completar(pi, "a");
		String primer = subprocessos(pi).get(0);
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(tasca(primer, "t1"));
		completar(tasca(primer, "t2"));
		processEngine.getTaskService().complete(tasca(pi.getId(), "b").getId(), Map.of("tornar", true));
		String segon = subprocessos(pi).get(0);
		assertFalse(primer.equals(segon));
		assertEquals(List.of("t1"), tasques(segon));

		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of(primer), subprocessos(pi), "El subprocés nou s'elimina i es reactiva el de la foto");
		assertNull(enCurs(segon));
		assertEquals(List.of("t1"), tasques(primer));
	}

	@Test
	void reactivaSubprocessosNiats() {
		ProcessInstance pi = iniciar("pareNiat", Map.of("nom", "biel"));
		completar(pi, "a");
		String intermedi = subprocessos(pi).get(0);
		String fill = subprocessos(intermedi).get(0);
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(tasca(fill, "t1"));
		completar(tasca(fill, "t2"));
		completar(tasca(intermedi, "x"));
		assertNull(enCurs(intermedi));
		assertEquals(List.of("b"), tasques(pi.getId()));

		int execucions = Comptador.EXECUCIONS.get();
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty(),
				engine.comprovarRestauracioEstatMotor(pi.getId(), foto).toString());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of(intermedi), subprocessos(pi));
		assertEquals(List.of(fill), subprocessos(intermedi));
		assertEquals(List.of("t1"), tasques(fill));
		assertEquals("biel", tasca(fill, "t1").getAssignee());
		assertEquals(execucions, Comptador.EXECUCIONS.get());

		completar(tasca(fill, "t1"));
		completar(tasca(fill, "t2"));
		assertEquals(List.of("x"), tasques(intermedi), "En acabar, el subprocés torna al seu pare");
		completar(tasca(intermedi, "x"));
		assertEquals(List.of("b"), tasques(pi.getId()));
	}

	@Test
	void reactivaInstanciesDUnaCridaMultiinstancia() {
		ProcessInstance pi = iniciar("pareMi", Map.of("revisors", List.of("anna", "biel")));
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		List<String> fills = subprocessos(pi);
		assertEquals(2, fills.size());
		String anna = fills.stream().filter(f -> "anna".equals(tasca(f, "t1").getAssignee())).findFirst().orElseThrow();
		completar(tasca(anna, "t1"));
		completar(tasca(anna, "t2"));
		assertNull(enCurs(anna));

		// Una instància acabada dins la multiinstància
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty(),
				engine.comprovarRestauracioEstatMotor(pi.getId(), foto).toString());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(fills.stream().sorted().collect(Collectors.toList()), subprocessos(pi));
		assertEquals(List.of("t1"), tasques(anna));
		assertEquals("anna", tasca(anna, "t1").getAssignee());

		// Totes acabades i fora de la multiinstància
		for (String f : subprocessos(pi)) {
			completar(tasca(f, "t1"));
			completar(tasca(f, "t2"));
		}
		assertEquals(List.of("b"), tasques(pi.getId()));
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(fills.stream().sorted().collect(Collectors.toList()), subprocessos(pi));
		for (String f : fills) {
			assertEquals(List.of("t1"), tasques(f));
		}
		for (String f : fills) {
			completar(tasca(f, "t1"));
			completar(tasca(f, "t2"));
		}
		assertEquals(List.of("b"), tasques(pi.getId()), "Les instàncies reactivades compten en acabar");
	}

	@Test
	void reactivaElProcesPrincipalAcabatIElSubprocesOnEsperava() {
		ProcessInstance pi = iniciar("pare", Map.of("nom", "cesc"));
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		String fill = subprocessos(pi).get(0);
		completar(tasca(fill, "t1"));
		completar(tasca(fill, "t2"));
		processEngine.getTaskService().complete(tasca(pi.getId(), "b").getId(), Map.of("tornar", false));
		assertNull(enCurs(pi.getId()), "El procés principal ha arribat al seu event de fi");
		assertNull(engine.getEstatMotor(pi.getId()));

		int execucions = Comptador.EXECUCIONS.get();
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty(),
				engine.comprovarRestauracioEstatMotor(pi.getId(), foto).toString());
		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);

		assertNotNull(enCurs(pi.getId()), "Es reactiva amb el mateix id");
		assertEquals(List.of(fill), subprocessos(pi), "I el subprocés on esperava, també");
		assertEquals(List.of("t1"), tasques(fill));
		assertEquals("cesc", tasca(fill, "t1").getAssignee());
		assertEquals("usuari", processEngine.getRuntimeService().getVariable(pi.getId(), "iniciador"),
				"L'iniciador es recupera");
		assertEquals(1, processEngine.getHistoryService().createHistoricVariableInstanceQuery()
			.processInstanceId(pi.getId()).variableName("iniciador").count(), "Sense variables històriques duplicades");
		assertNull(processEngine.getRuntimeService().getVariable(pi.getId(), "nom"),
				"Cap altra variable del motor no es recupera: les dades es llegeixen de Helium");
		assertEquals(execucions, Comptador.EXECUCIONS.get());
		assertEquals(1, tasquesNoves.size());
		assertNull(processEngine.getHistoryService().createHistoricProcessInstanceQuery()
			.processInstanceId(pi.getId()).singleResult().getEndTime(), "L'historial torna a estar obert");
		assertNotNull(engine.getEstatMotor(pi.getId()));

		// Continua fins al final una altra vegada
		completar(tasca(fill, "t1"));
		completar(tasca(fill, "t2"));
		processEngine.getTaskService().complete(tasca(pi.getId(), "b").getId(), Map.of("tornar", false));
		assertNull(enCurs(pi.getId()));
		assertNotNull(processEngine.getHistoryService().createHistoricProcessInstanceQuery()
			.processInstanceId(pi.getId()).singleResult().getEndTime());
	}

	@Test
	void reactivaElProcesPrincipalAUnaTasca() {
		ProcessInstance pi = iniciar("pare", Map.of("nom", "dani"));
		completar(pi, "a");
		String fill = subprocessos(pi).get(0);
		completar(tasca(fill, "t1"));
		completar(tasca(fill, "t2"));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertEquals(List.of("b"), tasques(pi.getId()));
		processEngine.getTaskService().complete(tasca(pi.getId(), "b").getId(), Map.of("tornar", false));
		assertNull(enCurs(pi.getId()));

		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("b"), tasques(pi.getId()));
		assertEquals(List.of(), subprocessos(pi), "El subprocés acabat abans de la foto no es reactiva");
		processEngine.getTaskService().complete(tasca(pi.getId(), "b").getId(), Map.of("tornar", true));
		assertEquals(1, subprocessos(pi).size(), "El procés reactivat continua tramitant-se");
	}

	@Test
	void unProcesPrincipalEsborratNoEsReactiva() {
		ProcessInstance pi = iniciar("pare", Map.of("nom", "eva"));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		processEngine.getRuntimeService().deleteProcessInstance(pi.getId(), "esborrat");

		List<String> errors = engine.comprovarRestauracioEstatMotor(pi.getId(), foto);
		assertFalse(errors.isEmpty());
		assertTrue(errors.get(0).contains("no consta que hagi arribat al seu event de fi"), errors.get(0));
	}

	private ProcessInstance iniciar(String clau, Map<String, Object> variables) {
		Authentication.setAuthenticatedUserId("usuari");
		try {
			return processEngine.getRuntimeService().startProcessInstanceByKey(clau, variables);
		} finally {
			Authentication.setAuthenticatedUserId(null);
		}
	}

	private void completar(ProcessInstance pi, String clau) {
		completar(tasca(pi.getId(), clau));
	}

	/** Completa la tasca del primer subprocés del procés. */
	private void completarPas(ProcessInstance pi, String clau) {
		completar(tasca(subprocessos(pi).get(0), clau));
	}

	private void completar(Task tasca) {
		processEngine.getTaskService().complete(tasca.getId());
	}

	private Task tasca(String processInstanceId, String clau) {
		Task tasca = processEngine.getTaskService().createTaskQuery()
			.processInstanceId(processInstanceId)
			.taskDefinitionKey(clau)
			.singleResult();
		assertNotNull(tasca, "No hi ha la tasca " + clau + " a " + processInstanceId + ": " + tasques(processInstanceId));
		return tasca;
	}

	private List<String> tasques(String processInstanceId) {
		return processEngine.getTaskService().createTaskQuery()
			.processInstanceId(processInstanceId)
			.list()
			.stream()
			.map(Task::getTaskDefinitionKey)
			.sorted()
			.collect(Collectors.toList());
	}

	private List<String> subprocessos(ProcessInstance pi) {
		return subprocessos(pi.getId());
	}

	private List<String> subprocessos(String processInstanceId) {
		return new ArrayList<>(processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(processInstanceId)
			.list()
			.stream()
			.map(ProcessInstance::getId)
			.sorted()
			.collect(Collectors.toList()));
	}

	private ProcessInstance enCurs(String processInstanceId) {
		return processEngine.getRuntimeService().createProcessInstanceQuery()
			.processInstanceId(processInstanceId)
			.singleResult();
	}

}
