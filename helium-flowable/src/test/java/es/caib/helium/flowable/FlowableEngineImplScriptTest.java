package es.caib.helium.flowable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import es.caib.helium.commons.dto.ScriptErrorDto;

/**
 * Validació de la sintaxi dels scripts Groovy de l'editor ({@link FlowableEngineImpl#validarScript}).
 */
public class FlowableEngineImplScriptTest {

	private static final Map<String, String> VARIABLES = Map.of("heliumApi", "es.caib.helium.bpmn.api.HeliumApi");

	private final FlowableEngineImpl motor = new FlowableEngineImpl();

	private List<ScriptErrorDto> validar(String script) {
		return motor.validarScript(script, VARIABLES);
	}

	@Test
	void unScriptCorrecteNoTeErrors() {
		assertTrue(validar("def valor = heliumApi.getVariable(\"codi\")\nheliumApi.setVariable(\"altre\", valor)").isEmpty());
	}

	@Test
	void unErrorDeSintaxiIndicaLaLinia() {
		List<ScriptErrorDto> errors = validar("def a = 1\ndef b = = 2\nprintln a");

		assertEquals(1, errors.size());
		assertEquals(2, errors.get(0).getLinia());
	}

	@Test
	void validarNoExecutaLesTransformacionsDeCompilacio() {
		System.clearProperty("helium.prova.astTest");

		validar("@groovy.transform.ASTTest(value = { System.setProperty('helium.prova.astTest', 'executat') })\n"
				+ "def a = 1");

		assertNull(System.getProperty("helium.prova.astTest"));
	}

	@Test
	void lesVariablesNoDefinidesSonErrors() {
		List<ScriptErrorDto> errors = validar("heliumApi.setVariable(codi, valor);\nasfd;\ndef b = = 2;");

		assertEquals(List.of(
				"1: La variable «codi» no està definida",
				"1: La variable «valor» no està definida",
				"2: La variable «asfd» no està definida",
				"3: Unexpected input: '='"),
				errors.stream().map(e -> e.getLinia() + ": " + e.getMissatge()).sorted().collect(Collectors.toList()));
	}

	@Test
	void sAcceptenDeclaracionsAssignacionsClassesIClosures() {
		String script = "import groovy.json.*\n"
				+ "def llista = [1, 2, 3]\n"
				+ "total = 0\n"
				+ "llista.each { total += it }\n"
				+ "llista.eachWithIndex { v, i -> println v + i }\n"
				+ "for (x in llista) { println x }\n"
				+ "def dades = new JsonSlurper().parseText('{}')\n"
				+ "def ara = new Date(); def m = Math.max(1, 2); def u = new java.net.URL('http://x')\n"
				+ "try { println JsonOutput.toJson(dades) } catch (Exception e) { println e.message }\n"
				+ "String nom = heliumApi.getVariable('nom')\n"
				+ "println total";

		assertTrue(validar(script).isEmpty(), () -> validar(script).stream().map(ScriptErrorDto::getMissatge).collect(Collectors.joining(", ")));
	}

	@Test
	void elsMetodesInexistentsDeHeliumApiSonErrors() {
		List<ScriptErrorDto> errors = validar("heliumApi.setVariabl('a', 1)\nheliumApi.setVariable('a')\nheliumApi.getVariable('a').toString()");

		assertEquals(2, errors.size());
		assertEquals("El mètode «setVariabl» no existeix a HeliumApi", errors.get(0).getMissatge());
		assertEquals("El mètode «setVariable» de HeliumApi espera 2 paràmetres i en rep 1", errors.get(1).getMissatge());
	}

	@Test
	void lesClassesQueNoSImportenPerDefecteSonErrors() {
		List<ScriptErrorDto> errors = validar("def json = JsonOutput.toJson([a: 1])\ndef total = new BigDecimal('1')");

		assertEquals(1, errors.size());
		assertEquals("La variable «JsonOutput» no està definida", errors.get(0).getMissatge());
	}

	@Test
	void unaDeclaracioAmbErrorDeSintaxiNoFaQueLaVariableNoEstiguiDefinida() {
		List<ScriptErrorDto> errors = validar("x-def escriptor = new StringWriter()\nprintln escriptor.toString()");

		assertEquals(1, errors.size());
		assertEquals(1, errors.get(0).getLinia());
	}

}
