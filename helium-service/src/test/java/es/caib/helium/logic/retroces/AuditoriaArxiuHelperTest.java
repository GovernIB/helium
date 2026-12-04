package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import es.caib.helium.commons.dto.ExpedientLogCategoriaEnumDto;
import es.caib.helium.persistence.entity.AuditoriaResum;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaResumRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.ExpedientLoggerRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;

/**
 * Arxivat de l'auditoria en un document intern ({@link AuditoriaArxiuHelper}): contingut i hash, lectura
 * transparent, índex resum i desarxivat en esborrar l'expedient.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AuditoriaArxiuHelperTest {

	@Mock
	private RetrocesConfig config;
	@Mock
	private ExpedientRepository expedientRepository;
	@Mock
	private ExpedientTipusRepository expedientTipusRepository;
	@Mock
	private ExpedientLoggerRepository expedientLoggerRepository;
	@Mock
	private AuditoriaResumRepository auditoriaResumRepository;
	@Mock
	private DocumentStoreRepository documentStoreRepository;
	@Mock
	private RetrocesPurgaHelper retrocesPurgaHelper;
	@Mock
	private AuditoriaSegellHelper auditoriaSegellHelper;
	@Mock
	private es.caib.helium.persistence.repository.AuditoriaCadenaRepository auditoriaCadenaRepository;
	@Mock
	private AuditoriaConsultaHelper auditoriaConsultaHelper;

	@InjectMocks
	private AuditoriaArxiuHelper helper;

	private Expedient expedient;
	private final Map<Long, DocumentStore> documents = new HashMap<>();
	private final AtomicLong ids = new AtomicLong(1000);

	@BeforeEach
	void setUp() {
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setId(10L);
		tipus.setCodi("TIP");
		Entorn entorn = new Entorn();
		entorn.setId(3L);
		expedient = new Expedient();
		expedient.setId(1L);
		expedient.setTipus(tipus);
		expedient.setEntorn(entorn);
		expedient.setNumero("EXP-1");
		expedient.setProcessInstanceId("p1");
		when(expedientRepository.findById(1L)).thenReturn(Optional.of(expedient));
		when(config.isAuditoriaArxivarResum(any())).thenReturn(true);
		when(documentStoreRepository.save(any())).thenAnswer(inv -> {
			DocumentStore document = inv.getArgument(0);
			document.setId(ids.incrementAndGet());
			documents.put(document.getId(), document);
			return document;
		});
		when(documentStoreRepository.findById(any())).thenAnswer(inv -> Optional.ofNullable(documents.get((Long) inv.getArgument(0))));
		when(expedientLoggerRepository.save(any())).thenAnswer(inv -> {
			ExpedientLog log = inv.getArgument(0);
			log.setId(ids.incrementAndGet());
			return log;
		});
	}

	@Test
	void arxivaLesFilesEnUnDocumentAmbHashIEsPodenTornarALlegir() {
		List<ExpedientLog> files = files();
		when(expedientLoggerRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files);

		assertEquals(3, helper.arxivar(1L));

		assertNotNull(expedient.getAuditoriaDocumentId());
		DocumentStore document = documents.get(expedient.getAuditoriaDocumentId());
		assertEquals(AuditoriaArxiuHelper.hash(document.getArxiuContingut()), expedient.getAuditoriaHash());
		assertEquals(AuditoriaArxiuHelper.PREFIX_PROCES + "1", document.getProcessInstanceId());
		assertEquals(Integer.valueOf(2), expedient.getAuditoriaOperacions());
		verify(expedientLoggerRepository).deleteByExpedientId(1L);
		verify(retrocesPurgaHelper).purgarTot(1L);

		List<ExpedientLog> llegits = helper.logsArxivats(expedient);
		assertEquals(3, llegits.size());
		ExpedientLog niada = llegits.stream().filter(l -> l.getOperacioPareId() != null).findFirst().orElseThrow();
		assertEquals(Long.valueOf(1L), niada.getOperacioPareId());
		assertEquals("valor (a → b)", llegits.get(0).getResumCanvis());
		assertEquals(ExpedientLogCategoriaEnumDto.DADES, llegits.get(0).getCategoria());
	}

	@Test
	void lIndexResumTeUnaFilaPerUsuari() {
		when(expedientLoggerRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());

		helper.arxivar(1L);

		ArgumentCaptor<AuditoriaResum> captor = ArgumentCaptor.forClass(AuditoriaResum.class);
		verify(auditoriaResumRepository, org.mockito.Mockito.times(2)).save(captor.capture());
		AuditoriaResum anna = captor.getAllValues().stream().filter(r -> "anna".equals(r.getUsuari())).findFirst().orElseThrow();
		assertEquals(1, anna.getOperacions());
		assertEquals("DADES=1", anna.getCategories());
		assertEquals("EXP-1", anna.getExpedientNumero());
		assertEquals(Long.valueOf(3L), anna.getEntornId());
	}

	@Test
	void siElDocumentEsModificaNoEsLlegeix() {
		when(expedientLoggerRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);

		expedient.setAuditoriaHash("0".repeat(64));

		assertThrows(IllegalStateException.class, () -> helper.logsArxivats(expedient));
	}

	@Test
	void desarxivarTornaLesFilesALaTaulaAmbLesAccionsEnllacadesALesOperacionsNoves() {
		when(expedientLoggerRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);
		Long documentId = expedient.getAuditoriaDocumentId();
		List<ExpedientLog> desades = new ArrayList<>();
		org.mockito.Mockito.doAnswer(inv -> {
			ExpedientLog log = inv.getArgument(0);
			log.setId(ids.incrementAndGet());
			desades.add(log);
			return log;
		}).when(expedientLoggerRepository).save(any());

		helper.desarxivar(expedient);

		assertEquals(3, desades.size());
		ExpedientLog operacio = desades.stream().filter(l -> l.getAccioTipus() == ExpedientLogAccioTipus.TASCA_COMPLETAR).findFirst().orElseThrow();
		ExpedientLog niada = desades.stream().filter(l -> l.getOperacioPareId() != null).findFirst().orElseThrow();
		assertEquals(operacio.getId(), niada.getOperacioPareId());
		assertNull(expedient.getAuditoriaDocumentId());
		verify(documentStoreRepository).deleteById(documentId);
	}

	/** Dues operacions (de dos usuaris) i una acció niada dins la segona. */
	private List<ExpedientLog> files() {
		List<ExpedientLog> files = new ArrayList<>();
		ExpedientLog dades = log(5L, "anna", ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, 1000);
		dades.setResumCanvis("valor (a → b)");
		files.add(dades);
		ExpedientLog completar = log(1L, "pere", ExpedientLogAccioTipus.TASCA_COMPLETAR, 2000);
		files.add(completar);
		ExpedientLog niada = log(2L, "pere", ExpedientLogAccioTipus.PROCES_SCRIPT_EXECUTAR, 2001);
		niada.setOperacioPareId(1L);
		files.add(niada);
		return files;
	}

	private ExpedientLog log(Long id, String usuari, ExpedientLogAccioTipus tipus, long data) {
		ExpedientLog log = new ExpedientLog(expedient, usuari, "t" + id, tipus);
		log.setId(id);
		log.setData(new Date(data));
		log.setProcessInstanceId("p1");
		return log;
	}

}
