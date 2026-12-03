package es.caib.helium.intellij;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import es.caib.helium.intellij.ExportarHparDialog.ModelAssignacio;

/** La taula on l'usuari revisa on va cada handler. */
public class ModelAssignacioTest {

	@Test
	public void columnesIValors() {
		ModelAssignacio model = model();

		assertEquals(List.of("Handler", "Tipus d'expedient", "alta", "baixa"),
				List.of(model.getColumnName(0), model.getColumnName(1), model.getColumnName(2), model.getColumnName(3)));
		assertEquals("a.Accio", model.getValueAt(0, 0));
		assertEquals(true, model.getValueAt(0, 1));
		assertEquals(false, model.getValueAt(1, 1));
		assertEquals(true, model.getValueAt(1, 2));
		assertEquals(false, model.getValueAt(1, 3));
		assertFalse(model.isCellEditable(0, 0));
		assertTrue(model.isCellEditable(0, 3));
	}

	@Test
	public void elTipusIlesDefinicionsSExclouen() {
		ModelAssignacio model = model();

		// Accio: del tipus a la definició baixa
		model.setValueAt(true, 0, 3);
		// Alta: també a baixa, i després al tipus (deixa les definicions)
		model.setValueAt(true, 1, 3);
		assertEquals(Map.of("a.Accio", Set.of("baixa"), "a.Alta", Set.of("alta", "baixa")),
				model.assignacio().definicions());
		assertTrue(model.assignacio().tipus().isEmpty());
		model.setValueAt(true, 1, 1);
		assertEquals(Map.of("a.Accio", Set.of("baixa")), model.assignacio().definicions());
		assertEquals(Set.of("a.Alta"), model.assignacio().tipus());

		// Sense cap casella: no s'inclou
		model.setValueAt(false, 0, 3);
		assertFalse(model.assignacio().definicions().containsKey("a.Accio"));
		assertFalse(model.assignacio().tipus().contains("a.Accio"));
	}

	private static ModelAssignacio model() {
		ModelAssignacio model = new ModelAssignacio();
		model.carregar(List.of("alta", "baixa"),
				new PaquetHpar.Assignacio(Map.of("a.Alta", Set.of("alta")), Set.of("a.Accio")),
				List.of("a.Accio", "a.Alta"));
		return model;
	}

}
