package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.Collectors;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Comprova {@link FlowableEngineImpl#enviarSenyal}: la tornada d'un handler asíncron (portasignatures) pot fer
 * continuar el procés per un o altre event de senyal d'una passarel·la basada en events, indicant l'id del senyal.
 */
public class FlowableEngineImplSenyalsTest {

	private static final String BPMN =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" targetNamespace=\"http://www.caib.es/helium\">\n" +
		"  <signal id=\"portafirmesOk\" name=\"Portafirmes OK\"/>\n" +
		"  <signal id=\"portafirmesKo\" name=\"Portafirmes KO\"/>\n" +
		"  <process id=\"procesSenyals\" isExecutable=\"true\">\n" +
		"    <startEvent id=\"inici\"/>\n" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"espera\"/>\n" +
		"    <eventBasedGateway id=\"espera\"/>\n" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"espera\" targetRef=\"ok\"/>\n" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"espera\" targetRef=\"ko\"/>\n" +
		"    <intermediateCatchEvent id=\"ok\"><signalEventDefinition signalRef=\"portafirmesOk\"/></intermediateCatchEvent>\n" +
		"    <intermediateCatchEvent id=\"ko\"><signalEventDefinition signalRef=\"portafirmesKo\"/></intermediateCatchEvent>\n" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"ok\" targetRef=\"tascaOk\"/>\n" +
		"    <sequenceFlow id=\"f5\" sourceRef=\"ko\" targetRef=\"tascaKo\"/>\n" +
		"    <userTask id=\"tascaOk\"/>\n" +
		"    <userTask id=\"tascaKo\"/>\n" +
		"  </process>\n" +
		"</definitions>";

	private static ProcessEngine processEngine;
	private static FlowableEngineImpl engine;

	@BeforeAll
	static void arrancar() throws Exception {
		org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl configuration =
			(org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl) ProcessEngineConfiguration
				.createStandaloneInMemProcessEngineConfiguration()
				.setJdbcUrl("jdbc:h2:mem:helium-senyals;DB_CLOSE_DELAY=-1");
		FlowableConfig.afegirHeliumPreDeployer(configuration);
		es.caib.helium.logic.intf.bpmn.MotorHeliumService motor =
			org.mockito.Mockito.mock(es.caib.helium.logic.intf.bpmn.MotorHeliumService.class);
		FlowableConfig.afegirDadesSubprocessos(configuration, () -> motor);
		processEngine = configuration.buildProcessEngine();
		processEngine.getRepositoryService().createDeployment().addString("senyals.bpmn20.xml", BPMN).deploy();
		processEngine.getRepositoryService().createDeployment()
			.addString("llancar.bpmn20.xml", llancar("llancarInstancia", ""))
			.addString("llancarGlobal.bpmn20.xml", llancar("llancarGlobal", " helium:scope=\"global\""))
			.addString("llancarInstanciaProces.bpmn20.xml", llancar("llancarInstanciaProces", " helium:scope=\"processInstance\""))
			.addString("pare.bpmn20.xml", PARE)
			.addString("fill.bpmn20.xml", FILL)
			.deploy();
		engine = new FlowableEngineImpl();
		Field camp = FlowableEngineImpl.class.getDeclaredField("processEngine");
		camp.setAccessible(true);
		camp.set(engine, processEngine);
	}

	private static final String CAPCALERA =
		"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
		"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" xmlns:helium=\"http://www.caib.es/helium/bpmn\" targetNamespace=\"http://www.caib.es/helium\">\n";

	/** Pare: crida el fill i, en paral·lel, espera el senyal «fet» que llença el fill. */
	private static final String PARE = CAPCALERA +
		"  <signal id=\"fet\" name=\"Fet\"/>\n" +
		"  <process id=\"pareSenyal\" isExecutable=\"true\">\n" +
		"    <startEvent id=\"inici\"/>\n" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"crida\"/>\n" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"inici\" targetRef=\"espera\"/>\n" +
		"    <callActivity id=\"crida\" calledElement=\"fillSenyal\"/>\n" +
		"    <intermediateCatchEvent id=\"espera\"><signalEventDefinition signalRef=\"fet\"/></intermediateCatchEvent>\n" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"espera\" targetRef=\"rebutPare\"/>\n" +
		"    <userTask id=\"rebutPare\"/>\n" +
		"    <sequenceFlow id=\"f4\" sourceRef=\"crida\" targetRef=\"fi\"/>\n" +
		"    <endEvent id=\"fi\"/>\n" +
		"  </process>\n" +
		"</definitions>";

	private static final String FILL = CAPCALERA +
		"  <signal id=\"fet\" name=\"Fet\"/>\n" +
		"  <process id=\"fillSenyal\" isExecutable=\"true\">\n" +
		"    <startEvent id=\"inici\"/>\n" +
		"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"tascaFill\"/>\n" +
		"    <userTask id=\"tascaFill\"/>\n" +
		"    <sequenceFlow id=\"f2\" sourceRef=\"tascaFill\" targetRef=\"llanca\"/>\n" +
		"    <intermediateThrowEvent id=\"llanca\"><signalEventDefinition signalRef=\"fet\"/></intermediateThrowEvent>\n" +
		"    <sequenceFlow id=\"f3\" sourceRef=\"llanca\" targetRef=\"fi\"/>\n" +
		"    <endEvent id=\"fi\"/>\n" +
		"  </process>\n" +
		"</definitions>";

	/** Procés que espera el senyal «avis» en una branca i el llença en una altra (amb l'abast indicat). */
	private static String llancar(String id, String abast) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
			"<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" xmlns:helium=\"http://www.caib.es/helium/bpmn\" targetNamespace=\"http://www.caib.es/helium\">\n" +
			"  <signal id=\"avis\" name=\"Avís " + id + "\"" + abast + "/>\n" +
			"  <process id=\"" + id + "\" isExecutable=\"true\">\n" +
			"    <startEvent id=\"inici\"/>\n" +
			"    <sequenceFlow id=\"f1\" sourceRef=\"inici\" targetRef=\"espera\"/>\n" +
			"    <intermediateCatchEvent id=\"espera\"><signalEventDefinition signalRef=\"avis\"/></intermediateCatchEvent>\n" +
			"    <sequenceFlow id=\"f2\" sourceRef=\"espera\" targetRef=\"rebut\"/>\n" +
			"    <userTask id=\"rebut\"/>\n" +
			"    <userTask id=\"llencar\"/>\n" +
			"    <sequenceFlow id=\"f3\" sourceRef=\"inici\" targetRef=\"llencar\"/>\n" +
			"    <sequenceFlow id=\"f4\" sourceRef=\"llencar\" targetRef=\"llanca\"/>\n" +
			"    <intermediateThrowEvent id=\"llanca\"><signalEventDefinition signalRef=\"avis\"/></intermediateThrowEvent>\n" +
			"    <sequenceFlow id=\"f5\" sourceRef=\"llanca\" targetRef=\"fi\"/>\n" +
			"    <endEvent id=\"fi\"/>\n" +
			"  </process>\n" +
			"</definitions>";
	}

	private void completar(String pi, String tasca) {
		processEngine.getTaskService().complete(processEngine.getTaskService().createTaskQuery()
			.processInstanceId(pi).taskDefinitionKey(tasca).singleResult().getId());
	}

	@Test
	void perDefecteUnSenyalLlencatNomesArribaASevaInstancia() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("llancarInstancia");
		ProcessInstance b = processEngine.getRuntimeService().startProcessInstanceByKey("llancarInstancia");
		completar(a.getId(), "llencar");
		assertEquals(List.of("rebut"), tasques(a.getId()));
		assertEquals(List.of("llencar"), tasques(b.getId()));
	}

	@Test
	void ambAbastGlobalArribaATotesLesInstancies() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("llancarGlobal");
		ProcessInstance b = processEngine.getRuntimeService().startProcessInstanceByKey("llancarGlobal");
		completar(a.getId(), "llencar");
		assertEquals(List.of("rebut"), tasques(a.getId()));
		assertTrue(tasques(b.getId()).contains("rebut"));
	}

	@Test
	void perDefecteElSenyalDUnSubprocesArribaAlPareIANoAUnAltreExpedient() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("pareSenyal");
		ProcessInstance b = processEngine.getRuntimeService().startProcessInstanceByKey("pareSenyal");
		String fillA = processEngine.getRuntimeService().createProcessInstanceQuery()
			.superProcessInstanceId(a.getId()).singleResult().getId();
		completar(fillA, "tascaFill");
		assertEquals(List.of("rebutPare"), tasques(a.getId()));
		assertEquals(List.of(), tasques(b.getId()));
	}

	@Test
	void ambAbastDInstanciaNomesArribaASevaInstancia() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("llancarInstanciaProces");
		ProcessInstance b = processEngine.getRuntimeService().startProcessInstanceByKey("llancarInstanciaProces");
		completar(a.getId(), "llencar");
		assertEquals(List.of("rebut"), tasques(a.getId()));
		assertEquals(List.of("llencar"), tasques(b.getId()));
	}

	@AfterAll
	static void aturar() {
		processEngine.close();
	}

	private List<String> tasques(String pi) {
		return processEngine.getTaskService().createTaskQuery().processInstanceId(pi).list().stream()
			.map(t -> t.getTaskDefinitionKey()).collect(Collectors.toList());
	}

	@Test
	void elSenyalIndicatPerIdFaContinuarNomesPelSeuEvent() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("procesSenyals");
		ProcessInstance b = processEngine.getRuntimeService().startProcessInstanceByKey("procesSenyals");
		assertTrue(engine.enviarSenyal(a.getId(), "portafirmesKo"));
		assertEquals(List.of("tascaKo"), tasques(a.getId()));
		// L'altra instància no l'ha rebut
		assertEquals(List.of(), tasques(b.getId()));
		assertTrue(engine.enviarSenyal(b.getId(), "Portafirmes OK"));
		assertEquals(List.of("tascaOk"), tasques(b.getId()));
	}

	@Test
	void unSenyalQueNingúEsperaNoFaRes() {
		ProcessInstance a = processEngine.getRuntimeService().startProcessInstanceByKey("procesSenyals");
		assertFalse(engine.enviarSenyal(a.getId(), "f2"));
		assertFalse(engine.enviarSenyal(a.getId(), null));
		assertEquals(List.of(), tasques(a.getId()));
	}
}
