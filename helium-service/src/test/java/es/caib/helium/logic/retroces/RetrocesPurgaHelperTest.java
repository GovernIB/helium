package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;

/**
 * Purga del retrocés ({@link RetrocesPurgaHelper}).
 */
public class RetrocesPurgaHelperTest {

	@TempDir
	Path arrel;

	@AfterEach
	void netejar() {
		MagatzemFitxers.setPlugin(null);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
	}

	/** La data de tall "sense límit" ha de ser vàlida per a Oracle (any màxim 9999). */
	@Test
	void laDataSenseLimitEsValidaPerOracle() {
		Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
		calendar.setTime(RetrocesPurgaHelper.senseLimit());
		assertEquals(9999, calendar.get(Calendar.YEAR));
	}

	/** Un fitxer .pack només s'esborra (en confirmar) quan ja no el referencia cap operació. */
	@Test
	void nomesEsborraElsFitxersQueJaNoReferenciaCapOperacio() throws Exception {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		Path buit = fitxer("retroces/E/T/1/202601-n1.pack");
		Path usat = fitxer("retroces/E/T/1/202602-n1.pack");
		RetrocesOperacioRepository repository = mock(RetrocesOperacioRepository.class);
		when(repository.countByFitxer("retroces/E/T/1/202601-n1.pack")).thenReturn(0L);
		when(repository.countByFitxer("retroces/E/T/1/202602-n1.pack")).thenReturn(3L);
		RetrocesPurgaHelper helper = new RetrocesPurgaHelper();
		java.lang.reflect.Field camp = RetrocesPurgaHelper.class.getDeclaredField("retrocesOperacioRepository");
		camp.setAccessible(true);
		camp.set(helper, repository);

		TransactionSynchronizationManager.initSynchronization();
		helper.esborrarFitxersSenseUs(List.of("retroces/E/T/1/202601-n1.pack", "retroces/E/T/1/202602-n1.pack"));
		assertTrue(Files.exists(buit), "No s'esborra fins que es confirma la transacció");
		for (TransactionSynchronization sincronitzacio : TransactionSynchronizationManager.getSynchronizations()) {
			sincronitzacio.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
		}

		assertFalse(Files.exists(buit));
		assertTrue(Files.exists(usat));
	}

	private Path fitxer(String ruta) throws Exception {
		Path fitxer = arrel.resolve(ruta);
		Files.createDirectories(fitxer.getParent());
		Files.write(fitxer, new byte[] {1});
		return fitxer;
	}

}
