package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Pageable;

import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import es.caib.helium.persistence.entity.AuditoriaCadena;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaCadenaRepository;
import es.caib.helium.persistence.repository.ExpedientLoggerRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.RetrocesPurgaRepository;

/**
 * Segells encadenats de l'auditoria ({@link AuditoriaSegellHelper}): segellat, verificació i detecció de
 * manipulacions (fila modificada, esborrada, inserida, darreres files esborrades), purgues legítimes i clau HMAC.
 * Els repositoris són una taula en memòria.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AuditoriaSegellHelperTest {

	@Mock
	private ExpedientLoggerRepository expedientLoggerRepository;
	@Mock
	private AuditoriaCadenaRepository auditoriaCadenaRepository;
	@Mock
	private RetrocesPurgaRepository retrocesPurgaRepository;
	@Mock
	private ExpedientRepository expedientRepository;
	@Mock
	private AuditoriaArxiuHelper auditoriaArxiuHelper;
	@Mock
	private RetrocesConfig config;
	@Mock
	private Environment environment;

	@InjectMocks
	private AuditoriaSegellHelper helper;

	private final Map<Long, ExpedientLog> taula = new TreeMap<>();
	private final Map<String, AuditoriaCadena> cadenes = new HashMap<>();
	private Expedient expedient;
	private long seguentId = 100;

	@BeforeEach
	void setUp() {
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setId(10L);
		Entorn entorn = new Entorn();
		entorn.setId(3L);
		expedient = new Expedient();
		expedient.setId(7L);
		expedient.setTipus(tipus);
		expedient.setEntorn(entorn);
		expedient.setNumero("EXP-7");
		when(expedientRepository.findById(7L)).thenReturn(Optional.of(expedient));
		when(environment.getProperty(AuditoriaSegellHelper.PROPIETAT_CLAU)).thenReturn("clau-secreta");

		when(expedientLoggerRepository.findPendentsSegellar(any(Pageable.class))).thenAnswer(inv -> taula.values().stream()
				.filter(l -> l.getSegellOrdre() == null)
				.map(ExpedientLog::getId)
				.limit(((Pageable) inv.getArgument(0)).getPageSize())
				.collect(Collectors.toList()));
		when(expedientLoggerRepository.findAllById(any())).thenAnswer(inv -> {
			List<ExpedientLog> resultat = new ArrayList<>();
			for (Object id : (Iterable<?>) inv.getArgument(0)) {
				resultat.add(taula.get(id));
			}
			return resultat;
		});
		when(expedientLoggerRepository.existsById(anyLong())).thenAnswer(inv -> taula.containsKey(inv.getArgument(0)));
		when(expedientLoggerRepository.findSegellOrdre(anyLong())).thenAnswer(inv -> {
			ExpedientLog fila = taula.get(inv.getArgument(0));
			return fila != null ? fila.getSegellOrdre() : null;
		});
		when(expedientLoggerRepository.segellar(anyLong(), anyString(), anyLong(), any(), any(), anyString(), anyString(), any(), any(), any(), any()))
				.thenAnswer(inv -> {
					ExpedientLog fila = taula.get(inv.getArgument(0));
					if (fila == null || fila.getSegellOrdre() != null) {
						return 0;
					}
					fila.setCadena(inv.getArgument(1));
					fila.setSegellOrdre(inv.getArgument(2));
					fila.setSegellPare(inv.getArgument(3));
					fila.setSegellAnterior(inv.getArgument(4));
					fila.setSegellHash(inv.getArgument(5));
					fila.setSegellAlgorisme(inv.getArgument(6));
					fila.setResumHash(inv.getArgument(7));
					fila.setExpedientNumero(inv.getArgument(8));
					fila.setExpedientTipusId(inv.getArgument(9));
					fila.setEntornId(inv.getArgument(10));
					return 1;
				});
		when(expedientLoggerRepository.findSegelladesPerCadena(anyString())).thenAnswer(inv -> taula.values().stream()
				.filter(l -> inv.getArgument(0).equals(l.getCadena()) && l.getSegellOrdre() != null)
				.sorted(Comparator.comparing(ExpedientLog::getSegellOrdre))
				.collect(Collectors.toList()));
		when(expedientLoggerRepository.countPendentsSegellarCadena(anyString())).thenAnswer(inv -> taula.values().stream()
				.filter(l -> inv.getArgument(0).equals(l.getCadena()) && l.getSegellOrdre() == null)
				.count());
		when(auditoriaCadenaRepository.findById(anyString())).thenAnswer(inv -> Optional.ofNullable(cadenes.get(inv.getArgument(0))));
		when(auditoriaCadenaRepository.save(any(AuditoriaCadena.class))).thenAnswer(inv -> {
			AuditoriaCadena cadena = inv.getArgument(0);
			cadenes.put(cadena.getCadena(), cadena);
			return cadena;
		});
		when(auditoriaArxiuHelper.logsArxivats(any())).thenReturn(new ArrayList<>());
	}

	@Test
	void segellaIVerificaUnaCadenaAmbOperacionsIFills() {
		ExpedientLog operacio = afegir(null, ExpedientLogAccioTipus.TASCA_COMPLETAR, "canvis A");
		afegir(operacio.getId(), ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, null);
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);

		assertEquals(3, helper.segellarLot());
		assertEquals(0, helper.segellarLot());

		ExpedientLog fill = taula.get(operacio.getId() + 1);
		assertEquals("X7", fill.getCadena());
		assertEquals(2L, fill.getSegellOrdre());
		assertEquals(1L, fill.getSegellPare());
		assertEquals(operacio.getSegellHash(), fill.getSegellAnterior());
		assertEquals(AuditoriaSegellHelper.ALGORISME_HMAC, operacio.getSegellAlgorisme());
		// Desnormalitzat en segellar
		assertEquals("EXP-7", operacio.getExpedientNumero());
		assertEquals(10L, operacio.getExpedientTipusId());
		assertEquals(3L, cadenes.get("X7").getOrdre());

		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertTrue(resultat.isOk(), resultat.getErrors().toString());
		assertEquals(3, resultat.getFilesVerificades());
		assertTrue(resultat.getAlgorismes().contains(AuditoriaSegellHelper.ALGORISME_HMAC));
	}

	@Test
	void detectaUnaFilaModificada() {
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		ExpedientLog fila = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();

		fila.setUsuari("altre");

		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertFalse(resultat.isOk());
		assertTrue(conte(resultat, "s'ha modificat"), resultat.getErrors().toString());
	}

	@Test
	void detectaUnaFilaEsborradaAlMig() {
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		ExpedientLog mig = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();

		taula.remove(mig.getId());

		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertFalse(resultat.isOk());
		assertTrue(conte(resultat, "Falten les files 2"), resultat.getErrors().toString());
	}

	@Test
	void detectaLesDarreresFilesEsborrades() {
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		ExpedientLog darrera = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();

		taula.remove(darrera.getId());

		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertFalse(resultat.isOk());
		assertTrue(conte(resultat, "Falten les darreres files"), resultat.getErrors().toString());
	}

	@Test
	void detectaUnaFilaInseridaAmbSegellFals() {
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();
		// Algú afegeix una fila a mà copiant el format (sense la clau no pot calcular l'HMAC)
		ExpedientLog falsa = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		falsa.setCadena("X7");
		falsa.setSegellOrdre(2L);
		falsa.setSegellAnterior(taula.get(falsa.getId() - 1).getSegellHash());
		falsa.setSegellAlgorisme(AuditoriaSegellHelper.ALGORISME_HMAC);
		falsa.setSegellHash(AuditoriaSegellHelper.sha256("qualsevol cosa"));

		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertFalse(resultat.isOk());
		assertTrue(conte(resultat, "s'ha modificat"), resultat.getErrors().toString());
		assertTrue(conte(resultat, "posteriors al darrer segell"), resultat.getErrors().toString());
	}

	@Test
	void detectaUnResumDeCanvisModificatPeroAcceptaLaDegradacio() {
		ExpedientLog fila = afegir(null, ExpedientLogAccioTipus.TASCA_COMPLETAR, "valor: 1 → 2");
		helper.segellarLot();

		fila.setResumCanvis("valor: 1 → 3");
		assertFalse(helper.verificar("X7").isOk());

		// La degradació esborra el resum: el segell continua sent vàlid (n'hi ha el hash)
		fila.setResumCanvis(null);
		assertTrue(helper.verificar("X7").isOk());
	}

	@Test
	void acceptaLesFilesPurgadesPerRetencio() {
		ExpedientLog primera = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		ExpedientLog segona = afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();

		taula.remove(primera.getId());
		taula.remove(segona.getId());
		assertFalse(helper.verificar("X7").isOk());

		cadenes.get("X7").setOrdrePurgat(2L);
		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertTrue(resultat.isOk(), resultat.getErrors().toString());
		assertEquals(2, resultat.getFilesPurgades());
	}

	@Test
	void senseClauSegellaAmbShaIAvisaSiFaltaLaClau() {
		when(environment.getProperty(AuditoriaSegellHelper.PROPIETAT_CLAU)).thenReturn(null);
		afegir(null, ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR, null);
		helper.segellarLot();
		ExpedientLog fila = taula.values().iterator().next();
		assertEquals(AuditoriaSegellHelper.ALGORISME_SHA, fila.getSegellAlgorisme());
		assertTrue(helper.verificar("X7").isOk());

		// Una fila HMAC no es pot verificar sense la clau
		fila.setSegellAlgorisme(AuditoriaSegellHelper.ALGORISME_HMAC);
		AuditoriaVerificacioDto resultat = helper.verificar("X7");
		assertFalse(resultat.isOk());
		assertTrue(conte(resultat, AuditoriaSegellHelper.PROPIETAT_CLAU), resultat.getErrors().toString());
	}

	@Test
	void elSegellDepenDeLaClau() {
		String contingut = "contingut";
		assertNotEquals(
				AuditoriaSegellHelper.segell(AuditoriaSegellHelper.ALGORISME_HMAC, "clau1", "", contingut),
				AuditoriaSegellHelper.segell(AuditoriaSegellHelper.ALGORISME_HMAC, "clau2", "", contingut));
		assertEquals(
				AuditoriaSegellHelper.segell(AuditoriaSegellHelper.ALGORISME_SHA, null, "a", contingut),
				AuditoriaSegellHelper.segell(AuditoriaSegellHelper.ALGORISME_SHA, null, "a", contingut));
	}

	@Test
	void lesAccionsSenseExpedientVanALaCadenaDelTipusODeLEntorn() {
		assertEquals("X7", ExpedientLog.cadenaPer(7L, 10L, 3L));
		assertEquals("T10", ExpedientLog.cadenaPer(null, 10L, 3L));
		assertEquals("N3", ExpedientLog.cadenaPer(null, null, 3L));
		assertEquals("G", ExpedientLog.cadenaPer(null, null, null));
		assertEquals(7L, AuditoriaSegellHelper.expedientIdDeCadena("X7"));
		assertNull(AuditoriaSegellHelper.expedientIdDeCadena("T10"));
	}

	private ExpedientLog afegir(Long operacioPareId, ExpedientLogAccioTipus tipus, String resumCanvis) {
		ExpedientLog fila = new ExpedientLog(expedient, "usuari", "target", tipus);
		fila.setId(seguentId++);
		fila.setData(new Date(1_700_000_000_000L + fila.getId()));
		fila.setOperacioPareId(operacioPareId);
		fila.setResumCanvis(resumCanvis);
		fila.calcularCadena();
		taula.put(fila.getId(), fila);
		return fila;
	}

	private static boolean conte(AuditoriaVerificacioDto resultat, String text) {
		return resultat.getErrors().stream().anyMatch(e -> e.contains(text));
	}

}
