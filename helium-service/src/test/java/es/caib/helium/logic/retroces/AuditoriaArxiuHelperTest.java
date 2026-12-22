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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.persistence.entity.AuditoriaBloc;
import es.caib.helium.persistence.entity.AuditoriaConsulta;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.repository.AuditoriaBlocRepository;
import es.caib.helium.persistence.repository.AuditoriaConsultaRepository;
import es.caib.helium.persistence.entity.AuditoriaResum;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaResumRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;

/**
 * Arxivat de l'auditoria en blocs ({@link AuditoriaArxiuHelper}): contingut i hash, a la base de dades o en
 * segments del sistema de fitxers, lectura transparent (també del document del format anterior), índex resum,
 * arxivat per antiguitat, resum de consultes i desarxivat en esborrar l'expedient.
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
	private AuditoriaAccioRepository auditoriaAccioRepository;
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
	@Mock
	private AuditoriaBlocRepository auditoriaBlocRepository;
	@Mock
	private AuditoriaConsultaRepository auditoriaConsultaRepository;
	@Mock
	private AuditoriaManifestHelper auditoriaManifestHelper;

	@TempDir
	java.nio.file.Path arrel;

	@InjectMocks
	private AuditoriaArxiuHelper helper;

	private Expedient expedient;
	private final Map<Long, DocumentStore> documents = new HashMap<>();
	private final List<AuditoriaBloc> blocs = new ArrayList<>();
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
		when(auditoriaAccioRepository.save(any())).thenAnswer(inv -> {
			AuditoriaAccio log = inv.getArgument(0);
			log.setId(ids.incrementAndGet());
			return log;
		});
		when(auditoriaBlocRepository.save(any())).thenAnswer(inv -> {
			AuditoriaBloc bloc = inv.getArgument(0);
			bloc.setId(ids.incrementAndGet());
			blocs.add(bloc);
			return bloc;
		});
		when(auditoriaBlocRepository.findByExpedientIdAndContingutTipusOrderByIdAsc(any(), any())).thenAnswer(inv -> {
			List<AuditoriaBloc> resultat = new ArrayList<>();
			for (AuditoriaBloc bloc : blocs) {
				if (inv.getArgument(0).equals(bloc.getExpedientId()) && inv.getArgument(1).equals(bloc.getContingutTipus())) {
					resultat.add(bloc);
				}
			}
			return resultat;
		});
		MagatzemFitxers.setPlugin(null);
	}

	@AfterEach
	void tearDown() {
		MagatzemFitxers.setPlugin(null);
	}

	@Test
	void arxivaLesFilesEnUnBlocAmbHashIEsPodenTornarALlegir() {
		List<AuditoriaAccio> files = files();
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files);

		assertEquals(3, helper.arxivar(1L));

		assertEquals(1, blocs.size());
		AuditoriaBloc bloc = blocs.get(0);
		assertEquals(AuditoriaBloc.OPERACIONS, bloc.getContingutTipus());
		assertNull(bloc.getFitxer());
		assertEquals(AuditoriaArxiuHelper.hash(bloc.getContingut()), bloc.getHash());
		assertEquals(3, bloc.getFiles());
		assertEquals(2, bloc.getOperacions());
		assertNotNull(expedient.getAuditoriaDataArxivat());
		assertNull(expedient.getAuditoriaDocumentId());
		assertEquals(Integer.valueOf(2), expedient.getAuditoriaOperacions());
		verify(auditoriaAccioRepository).deleteByExpedientId(1L);
		verify(retrocesPurgaHelper).purgarTot(1L);

		List<AuditoriaAccio> llegits = helper.accionsArxivades(expedient);
		assertEquals(3, llegits.size());
		AuditoriaAccio niada = llegits.stream().filter(l -> l.getOperacioPareId() != null).findFirst().orElseThrow();
		assertEquals(Long.valueOf(1L), niada.getOperacioPareId());
		assertEquals("valor (a → b)", llegits.get(0).getResumCanvis());
		assertEquals(AuditoriaCategoriaEnumDto.DADES, llegits.get(0).getCategoria());
	}

	@Test
	void unSegonArxivatAfegeixUnBlocSenseReescriureElPrimerINLlegeixTotsDos() {
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);
		byte[] primer = blocs.get(0).getContingut().clone();
		// Desfinalitzat i tornat a finalitzar: noves files a la taula
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(
				List.of(log(9L, "joan", AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR, 5000)));

		helper.arxivar(1L);

		assertEquals(2, blocs.size());
		org.junit.jupiter.api.Assertions.assertArrayEquals(primer, blocs.get(0).getContingut());
		assertEquals(Integer.valueOf(3), expedient.getAuditoriaOperacions());
		List<AuditoriaAccio> llegits = helper.accionsArxivades(expedient);
		assertEquals(4, llegits.size());
		assertEquals(Long.valueOf(9L), llegits.get(3).getId());
	}

	@Test
	void ambSistemaDeFitxersElsBlocsVanAlSegmentDelTipusIElSegmentEsUnGzipValid() throws Exception {
		MagatzemFitxers.setPlugin(new es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers(arrel));
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(
				List.of(log(9L, "joan", AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR, 5000)));
		helper.arxivar(1L);

		AuditoriaBloc primer = blocs.get(0);
		AuditoriaBloc segon = blocs.get(1);
		assertNull(primer.getContingut());
		assertNotNull(primer.getFitxer());
		assertEquals(primer.getFitxer(), segon.getFitxer());
		java.time.LocalDate avui = java.time.LocalDate.now();
		org.junit.jupiter.api.Assertions.assertTrue(primer.getFitxer().startsWith(
				String.format("auditoria/TIP/%04d/%02d-", avui.getYear(), avui.getMonthValue())), primer.getFitxer());
		assertEquals(Long.valueOf(0L), primer.getPosicio());
		assertEquals(Long.valueOf(primer.getLongitud()), segon.getPosicio());
		assertEquals(4, helper.accionsArxivades(expedient).size());
		// El segment sencer (dos membres gzip) es llegeix com un sol .jsonl.gz
		List<String> linies = new ArrayList<>();
		try (java.io.BufferedReader lector = new java.io.BufferedReader(new java.io.InputStreamReader(
				new java.util.zip.GZIPInputStream(java.nio.file.Files.newInputStream(arrel.resolve(primer.getFitxer()))),
				java.nio.charset.StandardCharsets.UTF_8))) {
			lector.lines().forEach(linies::add);
		}
		assertEquals(4, linies.size());

		// Si el segment es modifica, el bloc no supera la verificació
		java.nio.file.Path segment = arrel.resolve(primer.getFitxer());
		byte[] bytes = java.nio.file.Files.readAllBytes(segment);
		bytes[20] ^= 0x01;
		java.nio.file.Files.write(segment, bytes);
		assertThrows(IllegalStateException.class, () -> helper.accionsArxivades(expedient));
	}

	@Test
	void lesOperacionsAntiguesDUnExpedientObertEsArxivenAmbLesSevesAccions() {
		AuditoriaAccio arrel1 = log(1L, "pere", AuditoriaAccioTipus.TASCA_COMPLETAR, 2000);
		AuditoriaAccio fill = log(2L, "pere", AuditoriaAccioTipus.PROCES_SCRIPT_EXECUTAR, 2001);
		fill.setOperacioPareId(1L);
		Date data = new Date(10_000);
		when(auditoriaAccioRepository.findOperacionsArxivables(1L, data)).thenReturn(List.of(arrel1));
		when(auditoriaAccioRepository.findByOperacioPareIdIn(any())).thenReturn(List.of(fill));

		assertEquals(2, helper.arxivarAntigues(1L, data));

		assertEquals(1, blocs.size());
		assertEquals(1, blocs.get(0).getOperacions());
		org.mockito.InOrder ordre = org.mockito.Mockito.inOrder(auditoriaAccioRepository);
		ordre.verify(auditoriaAccioRepository).deleteByIdIn(List.of(2L));
		ordre.verify(auditoriaAccioRepository).deleteByIdIn(List.of(1L));
		org.mockito.Mockito.verify(retrocesPurgaHelper, org.mockito.Mockito.never()).purgarTot(any());

		// Un expedient finalitzat no s'arxiva per antiguitat (ho fa l'arxivat en finalitzar)
		expedient.setDataFi(new Date());
		assertEquals(0, helper.arxivarAntigues(1L, data));
	}

	@Test
	void lesConsultesAntiguesEsResumeixenPerUsuariIDiaIElDetallVaAUnBloc() {
		Date data = new Date();
		List<AuditoriaConsulta> detall = List.of(
				consulta(1L, "anna", AuditoriaConsultaElementEnumDto.DADES, "2026-01-05T10:00:00Z"),
				consulta(2L, "anna", AuditoriaConsultaElementEnumDto.DOCUMENT, "2026-01-05T11:00:00Z"),
				consulta(3L, "anna", AuditoriaConsultaElementEnumDto.DOCUMENT, "2026-01-05T12:00:00Z"),
				consulta(4L, "pere", AuditoriaConsultaElementEnumDto.EXPEDIENT, "2026-01-05T12:00:00Z"),
				consulta(5L, "anna", AuditoriaConsultaElementEnumDto.DADES, "2026-01-07T09:00:00Z"));
		when(auditoriaConsultaRepository.findDetallFins(1L, data)).thenReturn(detall);

		assertEquals(5, helper.arxivarConsultes(1L, data));

		assertEquals(1, blocs.size());
		assertEquals(AuditoriaBloc.CONSULTES, blocs.get(0).getContingutTipus());
		assertEquals(5, blocs.get(0).getFiles());
		ArgumentCaptor<AuditoriaConsulta> captor = ArgumentCaptor.forClass(AuditoriaConsulta.class);
		verify(auditoriaConsultaRepository, org.mockito.Mockito.times(3)).save(captor.capture());
		AuditoriaConsulta anna = captor.getAllValues().get(0);
		assertEquals(AuditoriaConsultaElementEnumDto.RESUM_DIA, anna.getElement());
		assertEquals(Integer.valueOf(3), anna.getConsultes());
		org.junit.jupiter.api.Assertions.assertTrue(anna.getDescripcio().startsWith("3 consultes: dades ×1, descàrrega de document ×2"),
				anna.getDescripcio());
		verify(auditoriaConsultaRepository).deleteAll(detall);
		// Els blocs de consultes no surten amb les operacions
		assertEquals(0, helper.accionsArxivades(expedient).size());

		// El detall arxivat d'una fila resum: les consultes del mateix usuari i dia
		when(auditoriaBlocRepository.findById(blocs.get(0).getId())).thenReturn(Optional.of(blocs.get(0)));
		assertEquals(String.valueOf(blocs.get(0).getId()), anna.getElementId());
		List<AuditoriaConsulta> llegides = helper.consultesArxivades(anna);
		assertEquals(List.of(1L, 2L, 3L), llegides.stream().map(AuditoriaConsulta::getId).collect(java.util.stream.Collectors.toList()));
		assertEquals(AuditoriaConsultaElementEnumDto.DOCUMENT, llegides.get(1).getElement());
		// Si el bloc es modifica, no es llegeix
		blocs.get(0).getContingut()[10] ^= 0x01;
		assertThrows(IllegalStateException.class, () -> helper.consultesArxivades(anna));
	}

	private AuditoriaConsulta consulta(Long id, String usuari, AuditoriaConsultaElementEnumDto element, String data) {
		AuditoriaConsulta consulta = new AuditoriaConsulta();
		consulta.setId(id);
		consulta.setUsuari(usuari);
		consulta.setExpedientId(1L);
		consulta.setExpedientTipusId(10L);
		consulta.setEntornId(3L);
		consulta.setElement(element);
		consulta.setData(Date.from(java.time.Instant.parse(data)));
		return consulta;
	}

	@Test
	void lIndexResumTeUnaFilaPerUsuari() {
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());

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
	void siElBlocEsModificaNoEsLlegeix() {
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);

		blocs.get(0).getContingut()[10] ^= 0x01;

		assertThrows(IllegalStateException.class, () -> helper.accionsArxivades(expedient));
	}

	@Test
	void elDocumentDelFormatAnteriorEsContinuaLlegintAmbElsBlocs() {
		// Document arxivat amb el format anterior (un document intern per expedient)
		byte[] contingut = AuditoriaArxiuHelper.escriure(List.of(AuditoriaArxiuHelper.Fila.de(
				log(7L, "anna", AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR, 500))));
		DocumentStore document = new DocumentStore();
		document.setArxiuContingut(contingut);
		documentStoreRepository.save(document);
		expedient.setAuditoriaDocumentId(document.getId());
		expedient.setAuditoriaHash(AuditoriaArxiuHelper.hash(contingut));
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());

		helper.arxivar(1L);

		List<AuditoriaAccio> llegits = helper.accionsArxivades(expedient);
		assertEquals(4, llegits.size());
		assertEquals(Long.valueOf(7L), llegits.get(0).getId());
		org.junit.jupiter.api.Assertions.assertTrue(helper.teArxivada(expedient));
	}

	@Test
	void desarxivarTornaLesFilesALaTaulaAmbLesAccionsEnllacadesALesOperacionsNoves() {
		when(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(1L)).thenReturn(files());
		helper.arxivar(1L);
		List<AuditoriaAccio> desades = new ArrayList<>();
		org.mockito.Mockito.doAnswer(inv -> {
			AuditoriaAccio log = inv.getArgument(0);
			log.setId(ids.incrementAndGet());
			desades.add(log);
			return log;
		}).when(auditoriaAccioRepository).save(any());

		helper.desarxivar(expedient);

		assertEquals(3, desades.size());
		AuditoriaAccio operacio = desades.stream().filter(l -> l.getAccioTipus() == AuditoriaAccioTipus.TASCA_COMPLETAR).findFirst().orElseThrow();
		AuditoriaAccio niada = desades.stream().filter(l -> l.getOperacioPareId() != null).findFirst().orElseThrow();
		assertEquals(operacio.getId(), niada.getOperacioPareId());
		assertNull(expedient.getAuditoriaDataArxivat());
		verify(auditoriaBlocRepository).deleteOperacionsByExpedientId(1L);
	}

	/** Dues operacions (de dos usuaris) i una acció niada dins la segona. */
	private List<AuditoriaAccio> files() {
		List<AuditoriaAccio> files = new ArrayList<>();
		AuditoriaAccio dades = log(5L, "anna", AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR, 1000);
		dades.setResumCanvis("valor (a → b)");
		files.add(dades);
		AuditoriaAccio completar = log(1L, "pere", AuditoriaAccioTipus.TASCA_COMPLETAR, 2000);
		files.add(completar);
		AuditoriaAccio niada = log(2L, "pere", AuditoriaAccioTipus.PROCES_SCRIPT_EXECUTAR, 2001);
		niada.setOperacioPareId(1L);
		files.add(niada);
		return files;
	}

	private AuditoriaAccio log(Long id, String usuari, AuditoriaAccioTipus tipus, long data) {
		AuditoriaAccio log = new AuditoriaAccio(expedient, usuari, "t" + id, tipus);
		log.setId(id);
		log.setData(new Date(data));
		log.setProcessInstanceId("p1");
		return log;
	}

}
