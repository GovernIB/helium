package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.ExecutionListener;
import org.flowable.engine.delegate.JavaDelegate;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Retrocés del motor amb activitats multiinstància ({@link MultiInstanciaFlowable}): es torna a l'estat de les
 * instàncies de la foto (quines estaven acabades i quines en curs, amb el seu element i, en els subprocessos
 * incrustats, el seu recorregut intern), també dins la mateixa activitat, entrant-hi i sortint-ne. En les activitats de
 * crida, cada subprocés es restaura com a instància pròpia.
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

	/**
	 * Subprocés incrustat multiinstància (una instància per revisor) amb un pas automàtic que compta les execucions
	 * ({@link Comptador}) i dues tasques.
	 */
	private static String bpmnSubproces(String id, boolean sequencial) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
			"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"" +
			" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">" +
			"  <process id=\"" + id + "\" isExecutable=\"true\">" +
			"    <startEvent id=\"inici\"/>" +
			"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
			"    <userTask id=\"a\" name=\"A\"/>" +
			"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"sp\"/>" +
			"    <subProcess id=\"sp\">" +
			"      <multiInstanceLoopCharacteristics isSequential=\"" + sequencial + "\"" +
			"          flowable:collection=\"revisors\" flowable:elementVariable=\"revisor\"/>" +
			"      <startEvent id=\"iniciSp\"/>" +
			"      <sequenceFlow id=\"k0\" sourceRef=\"iniciSp\" targetRef=\"comptar\"/>" +
			"      <serviceTask id=\"comptar\" flowable:class=\"" + Comptador.class.getName() + "\"/>" +
			"      <sequenceFlow id=\"k1\" sourceRef=\"comptar\" targetRef=\"s1\"/>" +
			"      <userTask id=\"s1\" name=\"S1\" flowable:assignee=\"${revisor}\"/>" +
			"      <sequenceFlow id=\"k2\" sourceRef=\"s1\" targetRef=\"s2\"/>" +
			"      <userTask id=\"s2\" name=\"S2\" flowable:assignee=\"${revisor}\"/>" +
			"      <sequenceFlow id=\"k3\" sourceRef=\"s2\" targetRef=\"fiSp\"/>" +
			"      <endEvent id=\"fiSp\"/>" +
			"    </subProcess>" +
			"    <sequenceFlow id=\"f3\" sourceRef=\"sp\" targetRef=\"b\"/>" +
			"    <userTask id=\"b\" name=\"B\"/>" +
			"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
			"    <endEvent id=\"fi\"/>" +
			"  </process>" +
			"</definitions>";
	}

	/** Activitat de crida multiinstància (un subprocés {@code miFill} per revisor). */
	private static final String BPMN_CRIDA =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\"" +
		" xmlns:flowable=\"http://flowable.org/bpmn\" targetNamespace=\"http://www.caib.es/helium/test\">" +
		"  <process id=\"miCrida\" isExecutable=\"true\">" +
		"    <startEvent id=\"inici\"/>" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"a\"/>" +
		"    <userTask id=\"a\" name=\"A\"/>" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"a\" targetRef=\"crida\"/>" +
		"    <callActivity id=\"crida\" calledElement=\"miFill\">" +
		"      <extensionElements><flowable:in source=\"revisor\" target=\"revisor\"/></extensionElements>" +
		"      <multiInstanceLoopCharacteristics isSequential=\"false\"" +
		"          flowable:collection=\"revisors\" flowable:elementVariable=\"revisor\"/>" +
		"    </callActivity>" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"crida\" targetRef=\"b\"/>" +
		"    <userTask id=\"b\" name=\"B\"/>" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"b\" targetRef=\"fi\"/>" +
		"    <endEvent id=\"fi\"/>" +
		"  </process>" +
		"  <process id=\"miFill\" isExecutable=\"true\">" +
		"    <startEvent id=\"iniciFill\">" +
		"      <extensionElements><flowable:executionListener event=\"end\" class=\"" + EntradaDades.class.getName() + "\"/></extensionElements>" +
		"    </startEvent>" +
		"    <sequenceFlow id=\"g1\" sourceRef=\"iniciFill\" targetRef=\"t1\"/>" +
		"    <userTask id=\"t1\" name=\"T1\" flowable:assignee=\"${revisor}\"/>" +
		"    <sequenceFlow id=\"g2\" sourceRef=\"t1\" targetRef=\"t2\"/>" +
		"    <userTask id=\"t2\" name=\"T2\" flowable:assignee=\"${revisor}\"/>" +
		"    <sequenceFlow id=\"g3\" sourceRef=\"t2\" targetRef=\"fiFill\"/>" +
		"    <endEvent id=\"fiFill\"/>" +
		"  </process>" +
		"</definitions>";

	/** Compta les execucions del pas automàtic del subprocés: el retrocés no l'ha de tornar a executar. */
	public static class Comptador implements JavaDelegate {
		static final AtomicInteger EXECUCIONS = new AtomicInteger();

		@Override
		public void execute(DelegateExecution execution) {
			EXECUCIONS.incrementAndGet();
		}
	}

	/**
	 * Converteix la variable d'entrada {@code revisor} de {@code miFill} en una dada de Helium de la instància, com les
	 * entrades del subprocés: les tasques la llegeixen ({@code ${revisor}}) de les dades de Helium, no del motor.
	 */
	public static class EntradaDades implements ExecutionListener {
		@Override
		public void notify(DelegateExecution execution) {
			Object revisor = execution.getVariable("revisor");
			if (revisor != null) {
				dades(execution.getProcessInstanceId()).put("revisor", revisor);
				execution.removeVariable("revisor");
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
			.setJdbcUrl("jdbc:h2:mem:helium-retroces-mi;DB_CLOSE_DELAY=-1");
		FlowableConfig.afegirAgendaHelium(configuration);
		FlowableConfig.afegirResolutorDadesHelium(configuration, HeliumRetrocesMultiinstanciaFlowableTest::dades);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService()
			.createDeployment()
			.addString("miParalel.bpmn20.xml", bpmnRevisio("miParalel", false))
			.addString("miSequencial.bpmn20.xml", bpmnRevisio("miSequencial", true))
			.addString("miSubproces.bpmn20.xml", bpmnSubproces("miSubproces", false))
			.addString("miSubprocesSeq.bpmn20.xml", bpmnSubproces("miSubprocesSeq", true))
			.addString("miCrida.bpmn20.xml", BPMN_CRIDA)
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
	void subprocesParalelDesferUnPasDinsUnaInstancia() {
		ProcessInstance pi = iniciar("miSubproces");
		completar(pi, "a");
		assertEquals(List.of("anna:s1", "biel:s1", "cesc:s1"), passos(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty(), "Sense canvis");
		Task anna = pas(pi, "anna", "s1");
		Task biel = pas(pi, "biel", "s1");
		completar(anna);
		assertEquals(List.of("anna:s2", "biel:s1", "cesc:s1"), passos(pi));

		int execucions = Comptador.EXECUCIONS.get();
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		Map<String, String> tasquesNoves = engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("anna:s1", "biel:s1", "cesc:s1"), passos(pi));
		assertEquals(execucions, Comptador.EXECUCIONS.get(), "No s'executa el pas anterior a la tasca");
		assertEquals(pas(pi, "anna", "s1").getId(), tasquesNoves.get(anna.getId()));
		assertEquals(biel.getId(), pas(pi, "biel", "s1").getId(), "Les altres instàncies no es toquen");

		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void subprocesParalelTornarDinsDesDespres() {
		ProcessInstance pi = iniciar("miSubproces");
		completar(pi, "a");
		completar(pas(pi, "anna", "s1"));
		completar(pas(pi, "anna", "s2"));
		completar(pas(pi, "biel", "s1"));
		assertEquals(List.of("biel:s2", "cesc:s1"), passos(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));

		int execucions = Comptador.EXECUCIONS.get();
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("biel:s2", "cesc:s1"), passos(pi), "Anna ja havia acabat");
		assertEquals(execucions, Comptador.EXECUCIONS.get());
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi), "Anna compta com a acabada");
	}

	@Test
	void subprocesParalelReferMarcaAcabadaUnaInstancia() {
		ProcessInstance pi = iniciar("miSubproces");
		completar(pi, "a");
		completar(pas(pi, "anna", "s1"));
		EstatMotorDto fotoAnnaS2 = engine.getEstatMotor(pi.getId());
		completar(pas(pi, "anna", "s2"));
		EstatMotorDto fotoAnnaAcabada = engine.getEstatMotor(pi.getId());

		engine.restaurarEstatMotor(pi.getId(), fotoAnnaS2);
		assertEquals(List.of("anna:s2", "biel:s1", "cesc:s1"), passos(pi));
		engine.restaurarEstatMotor(pi.getId(), fotoAnnaAcabada);
		assertEquals(List.of("biel:s1", "cesc:s1"), passos(pi));
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void subprocesSequencialTornarDinsDesDespres() {
		ProcessInstance pi = iniciar("miSubprocesSeq");
		completar(pi, "a");
		completar(pas(pi, "anna", "s1"));
		completar(pas(pi, "anna", "s2"));
		completar(pas(pi, "biel", "s1"));
		assertEquals(List.of("biel:s2"), passos(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));

		int execucions = Comptador.EXECUCIONS.get();
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("biel:s2"), passos(pi));
		assertEquals(execucions, Comptador.EXECUCIONS.get());
		completar(pas(pi, "biel", "s2"));
		assertEquals(List.of("cesc:s1"), passos(pi));
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void subprocesSortirCapALaTascaAnterior() {
		ProcessInstance pi = iniciar("miSubproces");
		EstatMotorDto fotoA = engine.getEstatMotor(pi.getId());
		completar(pi, "a");
		completar(pas(pi, "anna", "s1"));

		engine.restaurarEstatMotor(pi.getId(), fotoA);
		assertEquals(List.of("a"), tasques(pi));
		completar(pi, "a");
		assertEquals(List.of("anna:s1", "biel:s1", "cesc:s1"), passos(pi));
	}

	@Test
	void cridaDesferUnPasDinsUnSubproces() {
		ProcessInstance pi = iniciar("miCrida");
		completar(pi, "a");
		assertEquals(List.of("anna:t1", "biel:t1", "cesc:t1"), passos(pi));
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		assertEquals(4, foto.getInstancies().size(), "El procés i un subprocés per instància");
		completar(pas(pi, "anna", "t1"));
		assertEquals(List.of("anna:t2", "biel:t1", "cesc:t1"), passos(pi));

		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("anna:t1", "biel:t1", "cesc:t1"), passos(pi));
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void cridaUnaInstanciaAmbElSubprocesAcabatEsReactiva() {
		ProcessInstance pi = iniciar("miCrida");
		completar(pi, "a");
		EstatMotorDto foto = engine.getEstatMotor(pi.getId());
		completar(pas(pi, "anna", "t1"));
		completar(pas(pi, "anna", "t2"));
		assertEquals(List.of("biel:t1", "cesc:t1"), passos(pi));

		// El subprocés d'anna es reactiva (ReactivacioProcessosFlowable); el responsable surt de les seves dades de
		// Helium, no d'una variable del motor
		assertTrue(engine.comprovarRestauracioEstatMotor(pi.getId(), foto).isEmpty());
		engine.restaurarEstatMotor(pi.getId(), foto);
		assertEquals(List.of("anna:t1", "biel:t1", "cesc:t1"), passos(pi));
		acabarSubproces(pi);
		assertEquals(List.of("b"), tasques(pi));
	}

	@Test
	void cridaSortirCapALaTascaAnterior() {
		ProcessInstance pi = iniciar("miCrida");
		EstatMotorDto fotoA = engine.getEstatMotor(pi.getId());
		completar(pi, "a");
		completar(pas(pi, "anna", "t1"));

		engine.restaurarEstatMotor(pi.getId(), fotoA);
		assertEquals(List.of("a"), tasques(pi));
		assertEquals(List.of(), passos(pi), "Els subprocessos s'han eliminat");
		completar(pi, "a");
		assertEquals(List.of("anna:t1", "biel:t1", "cesc:t1"), passos(pi));
	}

	/** Completa les tasques dels subprocessos (de dins el subprocés incrustat o dels cridats) fins que no en queda cap. */
	private void acabarSubproces(ProcessInstance pi) {
		List<Task> pendents = tasquesRevisors(pi);
		while (!pendents.isEmpty()) {
			pendents.forEach(this::completar);
			pendents = tasquesRevisors(pi);
		}
	}

	private List<Task> tasquesRevisors(ProcessInstance pi) {
		List<String> instancies = processEngine.getRuntimeService()
			.createProcessInstanceQuery()
			.superProcessInstanceId(pi.getId())
			.list()
			.stream()
			.map(ProcessInstance::getId)
			.collect(Collectors.toList());
		instancies.add(pi.getId());
		return processEngine.getTaskService()
			.createTaskQuery()
			.processInstanceIdIn(instancies)
			.list()
			.stream()
			.filter(t -> t.getAssignee() != null)
			.collect(Collectors.toList());
	}

	/** Tasques assignades a un revisor, com a {@code revisor:tasca}. */
	private List<String> passos(ProcessInstance pi) {
		return tasquesRevisors(pi).stream()
			.map(t -> t.getAssignee() + ":" + t.getTaskDefinitionKey())
			.sorted()
			.collect(Collectors.toList());
	}

	private Task pas(ProcessInstance pi, String revisor, String clau) {
		return tasquesRevisors(pi).stream()
			.filter(t -> revisor.equals(t.getAssignee()) && clau.equals(t.getTaskDefinitionKey()))
			.findFirst()
			.orElseThrow(() -> new AssertionError("No hi ha " + revisor + ":" + clau + " a " + passos(pi)));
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
