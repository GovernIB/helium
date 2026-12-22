package es.caib.helium.logic.helper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.fitxers.PaquetsRetroces;

/** Contingut dels documents al sistema de fitxers ({@link MagatzemFitxers} i {@link DocumentStore}). */
class MagatzemFitxersTest {

	@TempDir
	Path arrel;

	@AfterEach
	void netejar() {
		MagatzemFitxers.setPlugin(null);
		MagatzemFitxers.setResolutor(null);
		MagatzemFitxers.setAbast(null);
		MagatzemFitxers.setRetroces(false);
		PaquetsRetroces.setNode(null);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
	}

	@Test
	void senseArrelElContingutVaALaBaseDeDades() {
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1, 2, 3});
		assertNull(document.getFitxer());
		assertArrayEquals(new byte[] {1, 2, 3}, document.getArxiuContingut());
	}

	@Test
	void ambArrelElContingutVaALaCarpetaDeLExpedient() throws Exception {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		MagatzemFitxers.setResolutor(pid -> pid.equals("pi") ? "REG_FLOW/2026/0001" : null);
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1, 2, 3});
		assertTrue(document.getFitxer().matches("documents/REG_FLOW/2026/0001/f_[0-9a-f]{8}\\.pdf"), document.getFitxer());
		assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(arrel.resolve(document.getFitxer())));
		assertArrayEquals(new byte[] {1, 2, 3}, document.getArxiuContingut());
		DocumentStore auditoria = new DocumentStore("AUDITORIA:7", "__auditoria__", new Date(), new Date(), "auditoria-7.jsonl.gz");
		MagatzemFitxers.setResolutor(pid -> pid.equals("AUDITORIA:7") ? "REG_FLOW/id-7" : null);
		auditoria.setArxiuContingut(new byte[] {4});
		assertTrue(auditoria.getFitxer().matches("auditoria/REG_FLOW/id-7/auditoria-7.jsonl_[0-9a-f]{8}\\.gz"), auditoria.getFitxer());
	}

	@Test
	void senseExpedientVaAAltresPerMes() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		MagatzemFitxers.setResolutor(pid -> { throw new IllegalStateException("no trobat"); });
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		assertTrue(document.getFitxer().matches("documents/_altres/\\d{4}/\\d{2}/f_[0-9a-f]{8}\\.pdf"), document.getFitxer());
	}

	@Test
	void elsNomsEsNetegen() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		MagatzemFitxers.setResolutor(pid -> "TIPUS/../../fora");
		DocumentStore document = new DocumentStore("pi", "doc", new Date(), new Date(), "Sol·licitud d'ajuda 2026.pdf");
		document.setArxiuContingut(new byte[] {1});
		assertTrue(document.getFitxer().matches("documents/TIPUS/fora/Sol_licitud_d_ajuda_2026_[0-9a-f]{8}\\.pdf"), document.getFitxer());
	}

	@Test
	void unContingutNouEsborraElFitxerAnteriorNomesEnConfirmar() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		String anterior = document.getFitxer();
		TransactionSynchronizationManager.initSynchronization();
		document.setArxiuContingut(new byte[] {2});
		String nou = document.getFitxer();
		assertTrue(Files.exists(arrel.resolve(anterior)));
		completar(TransactionSynchronization.STATUS_COMMITTED);
		assertFalse(Files.exists(arrel.resolve(anterior)));
		assertTrue(Files.exists(arrel.resolve(nou)));
	}

	@Test
	void siEsDesfaLaTransaccioEsborraElFitxerNouIConservaLAnterior() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		String anterior = document.getFitxer();
		TransactionSynchronizationManager.initSynchronization();
		document.setArxiuContingut(new byte[] {2});
		String nou = document.getFitxer();
		completar(TransactionSynchronization.STATUS_ROLLED_BACK);
		assertFalse(Files.exists(arrel.resolve(nou)));
		assertTrue(Files.exists(arrel.resolve(anterior)));
	}

	@Test
	void noEsPotLlegirForaDeLArrel() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		assertThrows(java.io.UncheckedIOException.class, () -> MagatzemFitxers.llegir("../fora"));
	}

	@Test
	void elPluginEsCreaAmbLaCarpetaArrelDeLesPropietats() {
		new MagatzemFitxers(entorn(java.util.Map.of()));
		assertNull(MagatzemFitxers.getDescripcio());
		new MagatzemFitxers(entorn(java.util.Map.of(MagatzemFitxers.PROPIETAT_PLUGIN_ARREL, arrel.toString())));
		assertTrue(MagatzemFitxers.isActiuRetrocesAuditoria());
		assertTrue(MagatzemFitxers.getDescripcio().contains(arrel.toString()));
		// La propietat antiga es continua acceptant.
		new MagatzemFitxers(entorn(java.util.Map.of(MagatzemFitxers.PROPIETAT_ARREL, arrel.resolve("antiga").toString())));
		assertTrue(MagatzemFitxers.getDescripcio().contains("antiga"));
		// Una classe que no implementa el plugin no s'accepta.
		assertThrows(IllegalStateException.class, () -> new MagatzemFitxers(
				entorn(java.util.Map.of(MagatzemFitxers.PROPIETAT_PLUGIN_CLASSE, "java.lang.String"))));
	}

	private static org.springframework.core.env.Environment entorn(java.util.Map<String, Object> propietats) {
		org.springframework.core.env.StandardEnvironment entorn = new org.springframework.core.env.StandardEnvironment();
		entorn.getPropertySources().addFirst(new org.springframework.core.env.MapPropertySource("prova", propietats));
		return entorn;
	}

	@Test
	void ambArrelNomesVaAFitxerLAuditoriaIElRetrocesNomesAmbLaPropietat() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setAbast(null);
		MagatzemFitxers.setResolutor(new MagatzemFitxers.ResolutorCarpeta() {
			@Override
			public String carpetaExpedient(String processInstanceId) {
				return "REG_FLOW/id-7";
			}
			@Override
			public String carpetaExpedient(Long expedientId) {
				return "REG_FLOW/id-" + expedientId;
			}
			@Override
			public String carpetaRetroces(Long expedientId) {
				return "ENT/REG_FLOW/id-" + expedientId;
			}
		});
		PaquetsRetroces.setNode("node 1");
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		assertNull(document.getFitxer());
		DocumentStore auditoria = new DocumentStore("AUDITORIA:7", "__auditoria__", new Date(), new Date(), "auditoria-7.jsonl.gz");
		auditoria.setArxiuContingut(new byte[] {2});
		assertTrue(auditoria.getFitxer().startsWith("auditoria/REG_FLOW/id-7/"));
		// Sense la propietat del retrocés, a la base de dades
		RetrocesOperacio aBd = operacio(7L, 70L);
		aBd.setDades(new byte[] {9});
		assertNull(aBd.getFitxer());
		// Amb la propietat, entrada al .pack del mes (entorn/tipus/expedient, mes i node)
		MagatzemFitxers.setRetroces(true);
		RetrocesOperacio operacio = operacio(7L, 71L);
		operacio.setDades(new byte[] {3, 4});
		assertTrue(operacio.getFitxer().matches("retroces/ENT/REG_FLOW/id-7/\\d{6}-node_1\\.pack"), operacio.getFitxer());
		assertEquals(0L, operacio.getPosicio());
		assertEquals(2, operacio.getLongitud());
		assertArrayEquals(new byte[] {3, 4}, operacio.getDades());
		RetrocesOperacio llegida = new RetrocesOperacio();
		llegida.sincronitzar(new PaquetsRetroces.Referencia(operacio.getFitxer(), operacio.getPosicio(), operacio.getLongitud(), operacio.getHash()), null);
		assertArrayEquals(new byte[] {3, 4}, llegida.getDades());
		// L'operació desada a la base de dades es continua llegint d'allà
		assertArrayEquals(new byte[] {9}, aBd.getDades());
	}

	@Test
	void lesOperacionsDUnExpedientComparteixenElFitxerDelMes() throws Exception {
		configurarRetroces();
		RetrocesOperacio primera = operacio(7L, 1L);
		primera.setDades(new byte[] {1, 2, 3});
		RetrocesOperacio segona = operacio(7L, 2L);
		segona.setDades(new byte[] {4, 5});
		RetrocesOperacio altre = operacio(8L, 3L);
		altre.setDades(new byte[] {6});
		assertEquals(primera.getFitxer(), segona.getFitxer());
		assertEquals(PaquetsRetroces.CAPCALERA + 3, segona.getPosicio());
		assertFalse(primera.getFitxer().equals(altre.getFitxer()));
		assertEquals(2L * PaquetsRetroces.CAPCALERA + 5, Files.size(arrel.resolve(primera.getFitxer())));
		assertArrayEquals(new byte[] {1, 2, 3}, rellegir(primera));
		assertArrayEquals(new byte[] {4, 5}, rellegir(segona));
		// Dades actualitzades (estat de les compensacions): entrada nova, l'anterior queda com a espai mort
		segona.setDades(new byte[] {7});
		assertEquals(2L * PaquetsRetroces.CAPCALERA + 5, segona.getPosicio());
		assertArrayEquals(new byte[] {7}, rellegir(segona));
		assertArrayEquals(new byte[] {1, 2, 3}, rellegir(primera));
	}

	@Test
	void unFitxerQueNoHiEsOAlteratNoEsPotLlegir() throws Exception {
		configurarRetroces();
		RetrocesOperacio operacio = operacio(7L, 1L);
		operacio.setDades(new byte[] {1, 2, 3});
		Path fitxer = arrel.resolve(operacio.getFitxer());
		byte[] bytes = Files.readAllBytes(fitxer);
		bytes[bytes.length - 1] = 9;
		Files.write(fitxer, bytes);
		assertThrows(FitxerNoDisponibleException.class, () -> rellegir(operacio));
		Files.delete(fitxer);
		FitxerNoDisponibleException ex = assertThrows(FitxerNoDisponibleException.class, () -> rellegir(operacio));
		assertEquals(operacio.getFitxer(), ex.getFitxer());
		// Sense arrel, tampoc (i no és un error intern)
		MagatzemFitxers.setPlugin(null);
		assertThrows(FitxerNoDisponibleException.class, () -> rellegir(operacio));
	}

	@Test
	void unFitxerAnticSencerEsContinuaLlegintIEsBorraEnDesarDadesNoves() throws Exception {
		configurarRetroces();
		Path antic = arrel.resolve("retroces/REG_FLOW/id-7/20260101-000000_abcdef12.gz");
		Files.createDirectories(antic.getParent());
		Files.write(antic, new byte[] {5, 6});
		RetrocesOperacio operacio = operacio(7L, 1L);
		operacio.sincronitzarFitxerSencer("retroces/REG_FLOW/id-7/20260101-000000_abcdef12.gz");
		assertArrayEquals(new byte[] {5, 6}, operacio.getDades());
		TransactionSynchronizationManager.initSynchronization();
		operacio.setDades(new byte[] {8});
		assertTrue(operacio.getFitxer().endsWith(".pack"));
		completar(TransactionSynchronization.STATUS_COMMITTED);
		assertFalse(Files.exists(antic));
		assertArrayEquals(new byte[] {8}, rellegir(operacio));
	}

	private void configurarRetroces() {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		MagatzemFitxers.setRetroces(true);
		PaquetsRetroces.setNode("n1");
		MagatzemFitxers.setResolutor(new MagatzemFitxers.ResolutorCarpeta() {
			@Override
			public String carpetaExpedient(String processInstanceId) {
				return null;
			}
			@Override
			public String carpetaRetroces(Long expedientId) {
				return "ENT/TIPUS/id-" + expedientId;
			}
		});
	}

	private static RetrocesOperacio operacio(Long expedientId, Long accioId) {
		RetrocesOperacio operacio = new RetrocesOperacio();
		operacio.setExpedientId(expedientId);
		operacio.setAccioId(accioId);
		return operacio;
	}

	/** Com una operació carregada de la base de dades (sense les dades en memòria). */
	private static byte[] rellegir(RetrocesOperacio operacio) {
		RetrocesOperacio llegida = new RetrocesOperacio();
		llegida.sincronitzar(new PaquetsRetroces.Referencia(operacio.getFitxer(), operacio.getPosicio(), operacio.getLongitud(), operacio.getHash()), null);
		return llegida.getDades();
	}

	@Test
	void senseArrelLesDadesDeRetrocesVanALaBaseDeDades() {
		RetrocesOperacio operacio = new RetrocesOperacio();
		operacio.setExpedientId(7L);
		operacio.setDades(new byte[] {3});
		assertNull(operacio.getFitxer());
		assertArrayEquals(new byte[] {3}, operacio.getDades());
	}

	private static void completar(int estat) {
		for (TransactionSynchronization sincronitzacio : TransactionSynchronizationManager.getSynchronizations()) {
			sincronitzacio.afterCompletion(estat);
		}
		TransactionSynchronizationManager.clearSynchronization();
	}

	private static DocumentStore document(String codi) {
		return new DocumentStore("pi", codi, new Date(), new Date(), "f.pdf");
	}

}
