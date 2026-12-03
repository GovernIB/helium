package es.caib.helium.intellij;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;

public class TipusExpedientProjecteTest {

	@Test
	public void validacions() {
		assertNull(TipusExpedientProjecte.validarCodi("LIC_OBRES-2"));
		assertNotNull(TipusExpedientProjecte.validarCodi(" "));
		assertNotNull(TipusExpedientProjecte.validarCodi("LIC OBRES"));
		assertNotNull(TipusExpedientProjecte.validarCodi("LLICÈNCIA"));
		assertNotNull(TipusExpedientProjecte.validarCodi("X".repeat(65)));
		assertNull(TipusExpedientProjecte.validarNom("Llicències d'obres"));
		assertNotNull(TipusExpedientProjecte.validarNom(""));
		assertNull(TipusExpedientProjecte.validarPaquet("es.caib.lic"));
		assertNotNull(TipusExpedientProjecte.validarPaquet("es.caib.helium.lic"));
		assertNotNull(TipusExpedientProjecte.validarPaquet("es.caib.helium"));
		assertNull(TipusExpedientProjecte.validarPaquet("es.caib.heliumlic"));
		assertNotNull(TipusExpedientProjecte.validarPaquet("es..lic"));
		assertNotNull(TipusExpedientProjecte.validarPaquet("es.2lic"));
		assertNull(TipusExpedientProjecte.validarVersio("4.0.0-SNAPSHOT"));
		assertNotNull(TipusExpedientProjecte.validarVersio(""));
	}

	@Test
	public void valorsDerivatsDelCodi() {
		assertEquals("es.caib.lic_obres", TipusExpedientProjecte.paquetPerDefecte("LIC-OBRES"));
		assertEquals("es.caib.tipus_2026", TipusExpedientProjecte.paquetPerDefecte("2026"));
		assertEquals("es.caib.tipus", TipusExpedientProjecte.paquetPerDefecte(""));
		assertEquals("lic-obres", TipusExpedientProjecte.artifactId("LIC_OBRES"));
	}

	@Test
	public void versionsDeHeliumDisseny() {
		assertEquals(List.of("4.0.10", "4.0.9", "4.0.0", "3.2.1"),
				TipusExpedientProjecte.ordenarVersions(List.of("4.0.0", "4.0.10", "3.2.1", "4.0.9")));
		assertEquals("4.1.0", TipusExpedientProjecte.versioMesAlta(List.of("4.0.12", "4.1.0", "4.0.2")));
		assertEquals(TipusExpedientProjecte.VERSIO_DISSENY,
				TipusExpedientProjecte.versioMesAlta(TipusExpedientProjecte.VERSIONS_DISSENY));
	}

	@Test
	public void elFitxerDelTipusEsLlegeixIEsGenera() {
		TipusExpedientProjecte tipus = new TipusExpedientProjecte("LIC", "Llicències \"d'obres\"");
		assertEquals(tipus, TipusExpedientProjecte.llegir(tipus.json()));
		assertNull(TipusExpedientProjecte.llegir("{\"nom\": \"sense codi\"}"));
		assertNull(TipusExpedientProjecte.llegir("no és json"));
		assertNull(TipusExpedientProjecte.llegir("[]"));
	}

	@Test
	public void fitxersDUnProjecteNou() throws Exception {
		TipusExpedientProjecte tipus = new TipusExpedientProjecte("LIC", "Llicències & obres");

		Map<String, String> fitxers = tipus.fitxersProjecte(" es.caib.lic ", "4.0.3", "<bpmn/>");

		assertEquals(List.of("helium-tipus.json", "pom.xml", ".gitignore", "processos/lic.bpmn",
				"src/main/java/es/caib/lic/package-info.java",
				"src/main/java/es/caib/lic/ExempleHandler.java",
				"src/main/java/es/caib/lic/ExempleRetrocedibleHandler.java"), List.copyOf(fitxers.keySet()));
		assertEquals("<bpmn/>", fitxers.get("processos/lic.bpmn"));
		String exemple = fitxers.get("src/main/java/es/caib/lic/ExempleHandler.java");
		assertTrue(exemple.startsWith("package es.caib.lic;"));
		assertTrue(exemple.contains("@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)"));
		String retrocedible = fitxers.get("src/main/java/es/caib/lic/ExempleRetrocedibleHandler.java");
		assertTrue(retrocedible.contains("implements HeliumBpmnHandlerRetrocedible"));
		assertTrue(retrocedible.contains("heliumApi.setDadaRetroces("));
		assertEquals(tipus, TipusExpedientProjecte.llegir(fitxers.get("helium-tipus.json")));
		assertTrue(fitxers.get("src/main/java/es/caib/lic/package-info.java").contains("package es.caib.lic;"));
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		Document pom = factory.newDocumentBuilder().parse(
				new ByteArrayInputStream(fitxers.get("pom.xml").getBytes(StandardCharsets.UTF_8)));
		assertEquals("es.caib.lic", text(pom, "groupId"));
		assertEquals("lic", text(pom, "artifactId"));
		assertEquals("LIC - Llicències & obres", text(pom, "name"));
		assertEquals("4.0.3", text(pom, "helium-disseny.version"));
		assertEquals("11", text(pom, "maven.compiler.release"));
	}

	private static String text(Document document, String element) {
		return document.getElementsByTagName(element).item(0).getTextContent();
	}

}
