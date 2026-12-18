package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.env.Environment;

import es.caib.helium.integracio.plugins.firma.FirmaResposta;
import es.caib.helium.logic.helper.PluginHelper;
import es.caib.helium.persistence.entity.AuditoriaBloc;
import es.caib.helium.persistence.entity.AuditoriaManifest;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.repository.AuditoriaBlocRepository;
import es.caib.helium.persistence.repository.AuditoriaManifestRepository;

/** Manifests diaris de l'auditoria arxivada ({@link AuditoriaManifestHelper}): cadena, signatura i verificació. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AuditoriaManifestHelperTest {

	@Mock
	private AuditoriaBlocRepository auditoriaBlocRepository;
	@Mock
	private AuditoriaManifestRepository auditoriaManifestRepository;
	@Mock
	private PluginHelper pluginHelper;
	@Mock
	private Environment environment;
	@Mock
	private AuditoriaArxiuHelper arxiu;

	@InjectMocks
	private AuditoriaManifestHelper helper;

	private final List<AuditoriaBloc> blocs = new ArrayList<>();
	private final List<AuditoriaManifest> manifests = new ArrayList<>();
	private final AtomicLong ids = new AtomicLong();

	@BeforeEach
	void setUp() {
		MagatzemFitxers.configurar(null);
		when(environment.getProperty(eq(AuditoriaManifestHelper.PROPIETAT_SIGNAR), anyString())).thenReturn("false");
		when(auditoriaManifestRepository.save(any())).thenAnswer(inv -> {
			AuditoriaManifest manifest = inv.getArgument(0);
			if (manifest.getId() == null) {
				manifest.setId(ids.incrementAndGet());
				manifests.add(manifest);
			}
			return manifest;
		});
		when(auditoriaManifestRepository.findTopByOrderByIdDesc()).thenAnswer(inv -> manifests.isEmpty() ? null : manifests.get(manifests.size() - 1));
		when(auditoriaManifestRepository.findAllByOrderByIdAsc()).thenAnswer(inv -> manifests);
		when(auditoriaBlocRepository.findSenseManifestFins(any(), any())).thenAnswer(inv -> blocs.stream()
				.filter(b -> b.getManifestId() == null && b.getDataArxivat().before(inv.getArgument(0)))
				.sorted((a, b) -> a.getDataArxivat().compareTo(b.getDataArxivat()))
				.collect(Collectors.toList()));
		when(auditoriaBlocRepository.findByManifestIdOrderByIdAsc(any())).thenAnswer(inv -> blocs.stream()
				.filter(b -> inv.getArgument(0).equals(b.getManifestId())).collect(Collectors.toList()));
	}

	@AfterEach
	void tearDown() {
		MagatzemFitxers.configurar(null);
	}

	@Test
	void unManifestPerDiaTancatEncadenatAmbLAnterior() {
		bloc(1L, "2026-01-05T10:00:00Z");
		bloc(2L, "2026-01-05T18:00:00Z");
		bloc(3L, "2026-01-06T09:00:00Z");
		AuditoriaBloc avui = bloc(4L, null);
		Date fins = Date.from(java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());

		Long primer = helper.generarUn(fins);
		Long segon = helper.generarUn(fins);

		assertNull(helper.generarUn(fins));
		assertEquals(2, manifests.size());
		assertEquals(2, manifests.get(0).getBlocs());
		assertNull(manifests.get(0).getHashAnterior());
		assertEquals(manifests.get(0).getHash(), manifests.get(1).getHashAnterior());
		assertEquals(primer, blocs.get(0).getManifestId());
		assertEquals(segon, blocs.get(2).getManifestId());
		assertNull(avui.getManifestId());
		assertTrue(helper.verificar(false, Long.MAX_VALUE, arxiu).isEmpty());
		verify(pluginHelper, never()).firmaServidorContingut(any(), any(), any(), any(), any());
	}

	@Test
	void laVerificacioDetectaUnBlocOUnManifestModificats() {
		bloc(1L, "2026-01-05T10:00:00Z");
		bloc(2L, "2026-01-06T10:00:00Z");
		Date fins = new Date();
		helper.generarUn(fins);
		helper.generarUn(fins);

		blocs.get(0).setHash("0".repeat(64));
		manifests.get(1).setHashAnterior("f".repeat(64));

		List<String> errors = helper.verificar(false, Long.MAX_VALUE, arxiu);
		assertEquals(2, errors.size(), errors.toString());
		assertTrue(errors.get(0).startsWith("Bloc 1"), errors.toString());
		assertTrue(errors.get(1).contains("cadena trencada"), errors.toString());
	}

	@Test
	void ambSignaturaEsSignaIEsDesaAlSistemaDeFitxers(@org.junit.jupiter.api.io.TempDir java.nio.file.Path arrel) {
		MagatzemFitxers.configurar(arrel);
		when(environment.getProperty(eq(AuditoriaManifestHelper.PROPIETAT_SIGNAR), anyString())).thenReturn("true");
		FirmaResposta resposta = new FirmaResposta();
		resposta.setContingut(new byte[] {1, 2, 3});
		resposta.setTipusFirmaEni("TF04");
		when(pluginHelper.firmaServidorContingut(any(), any(), any(), any(), eq("application/json"))).thenReturn(resposta);
		bloc(1L, "2026-01-05T10:00:00Z");

		helper.generarUn(new Date());

		AuditoriaManifest manifest = manifests.get(0);
		assertEquals("TF04", manifest.getSignaturaTipus());
		assertTrue(manifest.getFitxer().startsWith("auditoria/manifests/2026/20260105-"), manifest.getFitxer());
		assertTrue(java.nio.file.Files.exists(arrel.resolve(manifest.getFitxer() + ".sig")));
		assertTrue(helper.verificar(true, Long.MAX_VALUE, arxiu).isEmpty());
	}

	private AuditoriaBloc bloc(Long id, String data) {
		AuditoriaBloc bloc = new AuditoriaBloc();
		bloc.setId(id);
		bloc.setExpedientId(100L + id);
		bloc.setLongitud(10);
		bloc.setHash(String.valueOf(id).repeat(64).substring(0, 64));
		bloc.setDataArxivat(data != null ? Date.from(java.time.Instant.parse(data)) : new Date());
		blocs.add(bloc);
		return bloc;
	}
}
