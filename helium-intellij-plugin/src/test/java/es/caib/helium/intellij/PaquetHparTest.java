package es.caib.helium.intellij;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import es.caib.helium.intellij.PaquetHpar.Contingut;

public class PaquetHparTest {

	private static final String PAQUET = "es.limit.prova.hpar.";
	private static final String DIR = "es/limit/prova/hpar/";
	private static final List<String> HANDLERS = List.of(PAQUET + "ProvaHandler", PAQUET + "AccioHandler");
	/** Classes "compilades" del projecte: les fixtures de es.limit (no el JDK). */
	private static final Function<String, byte[]> CLASSES =
			intern -> intern.startsWith("es/limit/") ? DependenciesClasseTest.classe(intern) : null;

	@Test
	public void tipusDExpedientAmbElsHandlersDeCadaDefinicio() throws IOException {
		PaquetHpar.Proces alta = proces("alta", Set.of(
				PAQUET + "ProvaHandler",
				"es.caib.helium.disseny.handler.ExpedientIniciarHandler",
				"es.limit.altre.NoExisteix"));
		PaquetHpar.Proces baixa = proces("baixa", Set.of());

		Generat generat = generar(new PaquetHpar(Contingut.TIPUS_EXPEDIENT, List.of(alta, baixa), HANDLERS, CLASSES)
				.expedientTipus(" LIC ")
				.versions("0.1.0", "4.0.3"));

		assertEquals(List.of(
				"helium.json",
				"processos/alta.bpmn",
				"processos/alta/" + DIR + "Model.class",
				"processos/alta/" + DIR + "ProvaHandler.class",
				"processos/alta/" + DIR + "Utilitat.class",
				"processos/alta/" + DIR + "Utilitat$Intern.class",
				"processos/baixa.bpmn",
				"recursos/" + DIR + "AccioHandler.class"), generat.noms());
		assertEquals(2, generat.resultat().processos());
		assertEquals(5, generat.resultat().classes());
		// Les classes de Helium no s'avisen; les que no són al projecte, sí
		assertTrue(generat.resultat().avisos().stream().anyMatch(a -> a.contains("es.limit.altre.NoExisteix")));
		assertFalse(generat.resultat().avisos().stream().anyMatch(a -> a.contains("ExpedientIniciarHandler")));

		JsonObject manifest = generat.manifest();
		assertEquals(1, manifest.get("format").getAsInt());
		assertEquals("TIPUS_EXPEDIENT", manifest.get("contingut").getAsString());
		assertEquals("LIC", manifest.get("expedientTipus").getAsString());
		assertEquals("0.1.0", manifest.get("plugin").getAsString());
		assertEquals("4.0.3", manifest.get("heliumDisseny").getAsString());
		assertEquals("recursos/", manifest.getAsJsonObject("recursos").get("carpeta").getAsString());
		assertEquals(List.of(PAQUET + "AccioHandler"), llista(manifest));
		assertFalse(manifest.has("handlers"));
		JsonObject manifestAlta = manifest.getAsJsonArray("processos").get(0).getAsJsonObject();
		assertEquals(Set.of("codi", "nom", "fitxer", "recursos"), manifestAlta.keySet());
		assertEquals("alta", manifestAlta.get("codi").getAsString());
		assertEquals("Procés alta", manifestAlta.get("nom").getAsString());
		assertEquals("processos/alta.bpmn", manifestAlta.get("fitxer").getAsString());
		assertEquals("processos/alta/", manifestAlta.getAsJsonObject("recursos").get("carpeta").getAsString());
		assertEquals(List.of(PAQUET + "ProvaHandler"), llista(manifestAlta));
		// Totes les classes de la carpeta: el handler i les que fa servir
		assertEquals(List.of(PAQUET + "Model", PAQUET + "ProvaHandler", PAQUET + "Utilitat", PAQUET + "Utilitat$Intern"),
				manifestAlta.getAsJsonObject("recursos").getAsJsonArray("classes").asList().stream()
						.map(e -> e.getAsString()).toList());
		assertFalse(manifest.getAsJsonArray("processos").get(1).getAsJsonObject().has("recursos"));
		assertEquals("<bpmn alta/>", new String(generat.entrades().get("processos/alta.bpmn"), StandardCharsets.UTF_8));
	}

	@Test
	public void ambTotsElsHandlersAlTipus() throws IOException {
		PaquetHpar.Proces alta = proces("alta", Set.of(PAQUET + "ProvaHandler"));

		Generat generat = generar(new PaquetHpar(Contingut.TIPUS_EXPEDIENT, List.of(alta), HANDLERS, CLASSES)
				.handlersAmbDefinicio(false));

		assertEquals(List.of(
				"helium.json",
				"processos/alta.bpmn",
				"recursos/" + DIR + "AccioHandler.class",
				"recursos/" + DIR + "Model.class",
				"recursos/" + DIR + "ProvaHandler.class",
				"recursos/" + DIR + "Utilitat.class",
				"recursos/" + DIR + "Utilitat$Intern.class"), generat.noms());
		assertFalse(generat.manifest().getAsJsonArray("processos").get(0).getAsJsonObject().has("recursos"));
	}

	@Test
	public void unaDefinicioNomesPortaElsSeusHandlers() throws IOException {
		PaquetHpar.Proces alta = proces("alta", Set.of(PAQUET + "ProvaHandler"));

		Generat generat = generar(new PaquetHpar(Contingut.DEFINICIO, List.of(alta), HANDLERS, CLASSES));

		assertFalse(generat.noms().stream().anyMatch(n -> n.contains("AccioHandler")));
		assertFalse(generat.manifest().has("recursos"));
		assertEquals("DEFINICIO", generat.manifest().get("contingut").getAsString());
	}

	@Test
	public void nomesHandlers() throws IOException {
		Generat generat = generar(new PaquetHpar(Contingut.HANDLERS, List.of(proces("alta", Set.of())), HANDLERS,
				CLASSES));

		assertEquals(0, generat.resultat().processos());
		assertFalse(generat.noms().stream().anyMatch(n -> n.startsWith("processos/")));
		assertTrue(generat.noms().contains("recursos/" + DIR + "AccioHandler.class"));
		assertTrue(generat.noms().contains("recursos/" + DIR + "Utilitat.class"));
		assertEquals(0, generat.manifest().getAsJsonArray("processos").size());
		assertEquals("recursos/", generat.manifest().getAsJsonObject("recursos").get("carpeta").getAsString());
		assertEquals(HANDLERS.stream().sorted().toList(), llista(generat.manifest()));
	}

	@Test
	public void nomesHandlersMarcatsANivellDeDefinicio() throws IOException {
		// Només AccioHandler (l'usuari ha desmarcat ProvaHandler), per desar a la definició "alta": a processos/alta/
		Generat generat = generar(new PaquetHpar(Contingut.HANDLERS, List.of(), List.of(PAQUET + "AccioHandler"),
				CLASSES).nivellHandlers(PaquetHpar.Nivell.DEFINICIO, " alta "));

		assertTrue(generat.noms().contains("processos/alta/" + DIR + "AccioHandler.class"));
		assertFalse(generat.noms().stream().anyMatch(n -> n.startsWith("recursos/") || n.endsWith(".bpmn")));
		assertFalse(generat.noms().stream().anyMatch(n -> n.contains("ProvaHandler")));
		assertFalse(generat.manifest().has("recursos"));
		JsonObject alta = generat.manifest().getAsJsonArray("processos").get(0).getAsJsonObject();
		assertEquals(Set.of("codi", "recursos"), alta.keySet());
		assertEquals("alta", alta.get("codi").getAsString());
		assertEquals("processos/alta/", alta.getAsJsonObject("recursos").get("carpeta").getAsString());
		assertEquals(List.of(PAQUET + "AccioHandler"), llista(alta));
		// Cap BPMN: el resultat no compta cap definició de procés
		assertEquals(0, generat.resultat().processos());

		// El codi de la definició és obligatori
		assertThrows(IllegalArgumentException.class, () -> generar(new PaquetHpar(Contingut.HANDLERS, List.of(),
				HANDLERS, CLASSES).nivellHandlers(PaquetHpar.Nivell.DEFINICIO, " ")));
	}

	@Test
	public void lesClassesDeHeliumNoSInclouen() throws IOException {
		// Un handler del projecte dins es.caib.helium: Helium el carregaria de l'aplicació
		Generat generat = generar(new PaquetHpar(Contingut.HANDLERS, List.of(),
				List.of("es.caib.helium.intellij.PaquetHparTest"), DependenciesClasseTest::classe));

		assertEquals(List.of("helium.json"), generat.noms());
		assertTrue(generat.resultat().avisos().stream().anyMatch(a -> a.contains("es.caib.helium")));
	}

	@Test
	public void avisaDeLesClassesQueHeliumNoPotCarregar() throws IOException {
		Generat generat = generar(new PaquetHpar(Contingut.HANDLERS, List.of(), HANDLERS, CLASSES));
		boolean java11 = DependenciesClasse.versioMajor(DependenciesClasseTest.classe(DIR + "AccioHandler"))
				<= PaquetHpar.VERSIO_CLASSE_HELIUM;

		assertEquals(!java11, generat.resultat().avisos().stream().anyMatch(a -> a.contains("Java 11")));
	}

	@Test
	public void assignacioRevisadaPerLUsuari() throws IOException {
		PaquetHpar.Proces alta = proces("alta", Set.of(PAQUET + "ProvaHandler"));
		PaquetHpar.Proces baixa = proces("baixa", Set.of(PAQUET + "Model"));
		// ProvaHandler passa al tipus; AccioHandler (que no fa servir cap BPMN) va a les dues definicions; Model, que
		// fa servir baixa, no va enlloc
		PaquetHpar.Assignacio assignacio = new PaquetHpar.Assignacio(
				Map.of(PAQUET + "AccioHandler", Set.of("alta", "baixa")),
				Set.of(PAQUET + "ProvaHandler"));

		Generat generat = generar(new PaquetHpar(Contingut.TIPUS_EXPEDIENT, List.of(alta, baixa), HANDLERS, CLASSES)
				.assignacio(assignacio));

		assertEquals(List.of(
				"helium.json",
				"processos/alta.bpmn",
				"processos/alta/" + DIR + "AccioHandler.class",
				"processos/baixa.bpmn",
				"processos/baixa/" + DIR + "AccioHandler.class",
				"recursos/" + DIR + "Model.class",
				"recursos/" + DIR + "ProvaHandler.class",
				"recursos/" + DIR + "Utilitat.class",
				"recursos/" + DIR + "Utilitat$Intern.class"), generat.noms());
		// Model és al tipus com a dependència de ProvaHandler, però baixa no la té assignada
		assertTrue(generat.resultat().avisos().stream()
				.anyMatch(a -> a.contains(PAQUET + "Model") && a.contains("ni a la definició ni al tipus")));
	}

	@Test
	public void assignacioPerDefecte() {
		List<PaquetHpar.Proces> processos = List.of(
				proces("alta", Set.of(PAQUET + "ProvaHandler", "es.caib.helium.disseny.handler.X", "es.altre.Y")),
				proces("baixa", Set.of(PAQUET + "ProvaHandler")));
		Set<String> delProjecte = Set.of(PAQUET + "ProvaHandler");

		PaquetHpar.Assignacio tipus = PaquetHpar.assignacioPerDefecte(
				Contingut.TIPUS_EXPEDIENT, processos, HANDLERS, true, delProjecte::contains);
		assertEquals(Map.of(PAQUET + "ProvaHandler", Set.of("alta", "baixa")), tipus.definicions());
		assertEquals(Set.of(PAQUET + "AccioHandler"), tipus.tipus());

		PaquetHpar.Assignacio totAlTipus = PaquetHpar.assignacioPerDefecte(
				Contingut.TIPUS_EXPEDIENT, processos, HANDLERS, false, delProjecte::contains);
		assertTrue(totAlTipus.definicions().isEmpty());
		assertEquals(Set.copyOf(HANDLERS), totAlTipus.tipus());

		PaquetHpar.Assignacio definicio = PaquetHpar.assignacioPerDefecte(
				Contingut.DEFINICIO, processos.subList(0, 1), HANDLERS, true, delProjecte::contains);
		assertEquals(Map.of(PAQUET + "ProvaHandler", Set.of("alta")), definicio.definicions());
		assertTrue(definicio.tipus().isEmpty());

		PaquetHpar.Assignacio nomesHandlers = PaquetHpar.assignacioPerDefecte(
				Contingut.HANDLERS, processos, HANDLERS, true, delProjecte::contains);
		assertTrue(nomesHandlers.definicions().isEmpty());
		assertEquals(Set.copyOf(HANDLERS), nomesHandlers.tipus());
	}

	@Test
	public void validaElContingut() {
		PaquetHpar.Proces alta = proces("alta", Set.of());
		assertThrows(IllegalArgumentException.class, () -> generar(
				new PaquetHpar(Contingut.DEFINICIO, List.of(alta, proces("baixa", Set.of())), HANDLERS, CLASSES)));
		assertThrows(IllegalArgumentException.class, () -> generar(
				new PaquetHpar(Contingut.TIPUS_EXPEDIENT, List.of(), HANDLERS, CLASSES)));
		assertThrows(IllegalArgumentException.class, () -> generar(
				new PaquetHpar(Contingut.TIPUS_EXPEDIENT, List.of(alta, proces("alta", Set.of())), HANDLERS, CLASSES)));
	}

	@Test
	public void nomDelFitxer() {
		LocalDate data = LocalDate.of(2026, 12, 3);
		assertEquals("LIC_alta_20261203.hpar", PaquetHpar.nomFitxer(Contingut.DEFINICIO, "LIC", "alta", "p", data));
		assertEquals("alta_20261203.hpar", PaquetHpar.nomFitxer(Contingut.DEFINICIO, "", "alta", "p", data));
		assertEquals("LIC_20261203.hpar", PaquetHpar.nomFitxer(Contingut.TIPUS_EXPEDIENT, "LIC", null, "p", data));
		assertEquals("el_meu_projecte_20261203.hpar",
				PaquetHpar.nomFitxer(Contingut.TIPUS_EXPEDIENT, null, null, "el meu projecte", data));
		assertEquals("LIC_handlers_20261203.hpar", PaquetHpar.nomFitxer(Contingut.HANDLERS, "LIC", null, "p", data));
		assertEquals("LIC_alta_handlers_20261203.hpar",
				PaquetHpar.nomFitxer(Contingut.HANDLERS, "LIC", "alta", "p", data));
	}

	private static List<String> llista(JsonObject json) {
		return json.getAsJsonObject("recursos").getAsJsonArray("llista").asList().stream()
				.map(e -> e.getAsString()).toList();
	}

	private static PaquetHpar.Proces proces(String clau, Set<String> classes) {
		return new PaquetHpar.Proces(clau, "Procés " + clau, "bpmn/" + clau + ".bpmn",
				("<bpmn " + clau + "/>").getBytes(StandardCharsets.UTF_8), classes);
	}

	private record Generat(PaquetHpar.Resultat resultat, Map<String, byte[]> entrades) {

		List<String> noms() {
			return new ArrayList<>(entrades.keySet());
		}

		JsonObject manifest() {
			return JsonParser.parseString(new String(entrades.get(PaquetHpar.MANIFEST), StandardCharsets.UTF_8))
					.getAsJsonObject();
		}

	}

	private static Generat generar(PaquetHpar paquet) throws IOException {
		ByteArrayOutputStream sortida = new ByteArrayOutputStream();
		PaquetHpar.Resultat resultat = paquet.generat(Instant.parse("2026-12-03T10:00:00Z")).escriure(sortida);
		Map<String, byte[]> entrades = new LinkedHashMap<>();
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(sortida.toByteArray()))) {
			ZipEntry entrada;
			while ((entrada = zip.getNextEntry()) != null) {
				entrades.put(entrada.getName(), zip.readAllBytes());
			}
		}
		assertEquals(resultat.entrades(), new ArrayList<>(entrades.keySet()));
		return new Generat(resultat, entrades);
	}

}
