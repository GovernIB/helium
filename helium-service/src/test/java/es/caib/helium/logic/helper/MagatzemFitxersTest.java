package es.caib.helium.logic.helper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
import es.caib.helium.persistence.fitxers.MagatzemFitxers;

/** Contingut dels documents al sistema de fitxers ({@link MagatzemFitxers} i {@link DocumentStore}). */
class MagatzemFitxersTest {

	@TempDir
	Path arrel;

	@AfterEach
	void netejar() {
		MagatzemFitxers.configurar(null);
		MagatzemFitxers.setResolutor(null);
		MagatzemFitxers.setAbast(null);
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
		MagatzemFitxers.configurar(arrel);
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
		MagatzemFitxers.configurar(arrel);
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		MagatzemFitxers.setResolutor(pid -> { throw new IllegalStateException("no trobat"); });
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		assertTrue(document.getFitxer().matches("documents/_altres/\\d{4}/\\d{2}/f_[0-9a-f]{8}\\.pdf"), document.getFitxer());
	}

	@Test
	void elsNomsEsNetegen() {
		MagatzemFitxers.configurar(arrel);
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		MagatzemFitxers.setResolutor(pid -> "TIPUS/../../fora");
		DocumentStore document = new DocumentStore("pi", "doc", new Date(), new Date(), "Sol·licitud d'ajuda 2026.pdf");
		document.setArxiuContingut(new byte[] {1});
		assertTrue(document.getFitxer().matches("documents/TIPUS/fora/Sol_licitud_d_ajuda_2026_[0-9a-f]{8}\\.pdf"), document.getFitxer());
	}

	@Test
	void unContingutNouEsborraElFitxerAnteriorNomesEnConfirmar() {
		MagatzemFitxers.configurar(arrel);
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
		MagatzemFitxers.configurar(arrel);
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
		MagatzemFitxers.configurar(arrel);
		MagatzemFitxers.setAbast(MagatzemFitxers.Abast.TOTS);
		assertThrows(IllegalArgumentException.class, () -> MagatzemFitxers.llegir("../fora"));
	}

	@Test
	void perDefecteNomesVanAFitxerElRetrocesILAuditoria() {
		MagatzemFitxers.configurar(arrel);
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
		});
		DocumentStore document = document("doc");
		document.setArxiuContingut(new byte[] {1});
		assertNull(document.getFitxer());
		DocumentStore auditoria = new DocumentStore("AUDITORIA:7", "__auditoria__", new Date(), new Date(), "auditoria-7.jsonl.gz");
		auditoria.setArxiuContingut(new byte[] {2});
		assertTrue(auditoria.getFitxer().startsWith("auditoria/REG_FLOW/id-7/"));
		RetrocesOperacio operacio = new RetrocesOperacio();
		operacio.setExpedientId(7L);
		operacio.setDades(new byte[] {3, 4});
		assertTrue(operacio.getFitxer().matches("retroces/REG_FLOW/id-7/\\d{8}-\\d{6}_[0-9a-f]{8}\\.gz"), operacio.getFitxer());
		assertArrayEquals(new byte[] {3, 4}, operacio.getDades());
		RetrocesOperacio llegida = new RetrocesOperacio();
		llegida.sincronitzar(operacio.getFitxer(), null);
		assertArrayEquals(new byte[] {3, 4}, llegida.getDades());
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
