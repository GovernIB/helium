package es.caib.helium.logic.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

/**
 * Valor d'una dada del formulari d'una tasca ({@link VariableHelper#valorDadaTasca}): el de la tasca i, si no en té i
 * el camp es llegeix del procés, el del procés.
 */
public class VariableHelperDadaTascaTest {

	private static final Map<String, Object> PROCES = Map.of("dada", "valor del procés");

	@Test
	void ambValorALaTascaEsFaServirElDeLaTasca() {
		assertEquals("valor de la tasca", VariableHelper.valorDadaTasca(
			"dada", true, Map.of("dada", "valor de la tasca"), () -> PROCES));
	}

	@Test
	void senseValorALaTascaEsLlegeixDelProces() {
		assertEquals("valor del procés", VariableHelper.valorDadaTasca("dada", true, Map.of(), () -> PROCES));
	}

	@Test
	void unaDadaBuidadaAlFormulariNoTornaAlValorDelProces() {
		Map<String, Object> tasca = new HashMap<>();
		tasca.put("dada", null);
		assertNull(VariableHelper.valorDadaTasca("dada", true, tasca, () -> PROCES));
	}

	@Test
	void senseReadFromNoEsLlegeixDelProces() {
		Supplier<Map<String, Object>> proces = () -> {
			throw new AssertionError("No s'han de llegir les dades del procés");
		};
		assertNull(VariableHelper.valorDadaTasca("dada", false, Map.of(), proces));
	}

}
