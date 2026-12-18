package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.Parametre;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.ParametreRepository;

/**
 * Paràmetres del retrocés i l'auditoria ({@link RetrocesConfig}): valor del tipus, global o per defecte, validació,
 * desat i reprogramació de la purga quan canvia el cron.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class RetrocesConfigTest {

	@Mock
	private ParametreRepository parametreRepository;
	@Mock
	private ExpedientTipusRepository expedientTipusRepository;
	@Mock
	private ApplicationEventPublisher applicationEventPublisher;
	@Mock
	private org.springframework.core.env.Environment environment;

	@InjectMocks
	private RetrocesConfig config;

	private final Map<String, Parametre> globals = new HashMap<>();
	private final List<Object[]> perTipus = new ArrayList<>();
	private ExpedientTipus tipus;

	@BeforeEach
	void setUp() {
		tipus = new ExpedientTipus();
		tipus.setId(7L);
		tipus.setCodi("LIC");
		tipus.setAmbRetroaccio(true);
		when(parametreRepository.findAll()).thenAnswer(inv -> new ArrayList<>(globals.values()));
		when(parametreRepository.findByCodi(any())).thenAnswer(inv -> globals.get((String) inv.getArgument(0)));
		when(parametreRepository.save(any())).thenAnswer(inv -> {
			Parametre parametre = inv.getArgument(0);
			globals.put(parametre.getCodi(), parametre);
			return parametre;
		});
		org.mockito.Mockito.doAnswer(inv -> globals.remove(((Parametre) inv.getArgument(0)).getCodi()))
				.when(parametreRepository).delete(any());
		when(expedientTipusRepository.findParametresRetroces()).thenAnswer(inv -> perTipus);
	}

	@Test
	void senseValorsPrenElPerDefecte() {
		assertEquals(90, config.getPurgaDies(tipus));
		assertEquals(RetrocesConfig.ModeArxivat.NO, config.getAuditoriaArxivarMode(tipus));
		assertTrue(config.isActiu(tipus));
		assertEquals("0 0 2 * * *", config.getPurgaCron());
	}

	@Test
	void elTipusSobreescriuElGlobal() {
		global(RetrocesParametreEnumDto.PURGA_DIES, "30");
		global(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_MODE, "DOCUMENT");
		perTipus.add(new Object[] {7L, RetrocesParametreEnumDto.PURGA_DIES.getCodi(), "5"});
		// Un paràmetre només global desat al tipus (p. ex. per SQL) no s'aplica
		perTipus.add(new Object[] {7L, RetrocesParametreEnumDto.PURGA_LOT.getCodi(), "3"});
		config.recarregar();

		assertEquals(5, config.getPurgaDies(tipus));
		assertEquals(RetrocesConfig.ModeArxivat.DOCUMENT, config.getAuditoriaArxivarMode(tipus));
		ExpedientTipus altre = new ExpedientTipus();
		altre.setId(8L);
		assertEquals(30, config.getPurgaDies(altre));
		assertEquals(1000, config.getPurgaLot());
	}

	@Test
	void elTipusSenseRetroaccioNoEsActiuIElGlobalElDesactivaTot() {
		tipus.setAmbRetroaccio(false);
		assertFalse(config.isActiu(tipus));
		tipus.setAmbRetroaccio(true);
		global(RetrocesParametreEnumDto.ACTIU, "false");
		config.recarregar();
		assertFalse(config.isActiu(tipus));
	}

	@Test
	void senseAuditoriaNoHiHaRetrocesNiRegistreDeConsultes() {
		tipus.setAmbRetroaccio(true);
		perTipus.add(new Object[] {7L, RetrocesParametreEnumDto.AUDITORIA_CONSULTES.getCodi(), "true"});
		config.recarregar();
		assertTrue(config.isActiu(tipus));
		assertTrue(config.isAuditoriaConsultes(tipus));
		tipus.setAmbAuditoria(false);
		assertFalse(config.isAuditoriaActiva(tipus));
		assertFalse(config.isActiu(tipus));
		assertFalse(config.isAuditoriaConsultes(tipus));
		// Les files sense tipus (administració) sempre s'auditen
		assertTrue(config.isAuditoriaActiva(null));
	}

	@Test
	void ambValorsNoValidsNoEsDesaRes() {
		Map<String, String> valors = new HashMap<>();
		valors.put(RetrocesParametreEnumDto.PURGA_DIES.name(), "20");
		valors.put(RetrocesParametreEnumDto.PURGA_LOT.name(), "0");
		valors.put(RetrocesParametreEnumDto.PURGA_CRON.name(), "cada dia");
		valors.put(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_MODE.name(), "FITXER");

		Map<String, String> errors = config.desarGlobals(valors);

		assertEquals(3, errors.size());
		assertEquals("ENTER", errors.get(RetrocesParametreEnumDto.PURGA_LOT.name()));
		assertEquals("CRON", errors.get(RetrocesParametreEnumDto.PURGA_CRON.name()));
		assertEquals("OPCIONS", errors.get(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_MODE.name()));
		verify(parametreRepository, never()).save(any());
	}

	@Test
	void desarGlobalsCreaModificaIEsborra() {
		global(RetrocesParametreEnumDto.PURGA_DIES, "30");
		global(RetrocesParametreEnumDto.LIMIT_DIES, "4");
		Map<String, String> valors = new HashMap<>();
		valors.put(RetrocesParametreEnumDto.PURGA_DIES.name(), " 45 ");
		valors.put(RetrocesParametreEnumDto.LIMIT_DIES.name(), "");
		valors.put(RetrocesParametreEnumDto.AUDITORIA_VALORS.name(), "TRUE");

		assertTrue(config.desarGlobals(valors).isEmpty());

		assertEquals("45", globals.get(RetrocesParametreEnumDto.PURGA_DIES.getCodi()).getValor());
		assertFalse(globals.containsKey(RetrocesParametreEnumDto.LIMIT_DIES.getCodi()));
		assertEquals("true", globals.get(RetrocesParametreEnumDto.AUDITORIA_VALORS.getCodi()).getValor());
		// Sense transacció, es recarrega a l'instant
		assertEquals(45, config.getPurgaDies(tipus));
		assertEquals(0, config.getLimitDies(tipus));
		assertTrue(config.isAuditoriaValors(tipus));
		assertEquals(Map.of(
				RetrocesParametreEnumDto.PURGA_DIES.name(), "45",
				RetrocesParametreEnumDto.AUDITORIA_VALORS.name(), "true"), config.getValorsGlobals());
	}

	@Test
	void desarTipusNomesAdmetElsParametresPerTipus() {
		tipus.getParametresRetroces().put(RetrocesParametreEnumDto.PURGA_LOT.getCodi(), "3");
		Map<String, String> valors = new HashMap<>();
		valors.put(RetrocesParametreEnumDto.PURGA_DIES.name(), "10");
		valors.put(RetrocesParametreEnumDto.PURGA_CRON.name(), "no és un cron");

		assertTrue(config.desarTipus(tipus, valors).isEmpty());

		assertEquals(Map.of(RetrocesParametreEnumDto.PURGA_DIES.getCodi(), "10"), tipus.getParametresRetroces());
	}

	@Test
	void siCanviaElCronEsNotifica() {
		config.getPurgaCron();
		config.recarregar();
		verify(applicationEventPublisher, never()).publishEvent(any(Object.class));

		Map<String, String> valors = new HashMap<>();
		valors.put(RetrocesParametreEnumDto.PURGA_CRON.name(), "0 30 3 * * *");
		config.desarGlobals(valors);

		ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
		verify(applicationEventPublisher).publishEvent(event.capture());
		assertEquals("0 30 3 * * *", ((RetrocesConfig.PurgaCronCanviat) event.getValue()).getCron());
		assertEquals("0 30 3 * * *", config.getPurgaCron());
	}

	@Test
	void elsParametresQueEreOPropietatsPrenenLaPropietatSiNoEsDesen() {
		when(environment.getProperty(RetrocesParametreEnumDto.ARXIU_VERSIONAT.getCodi())).thenReturn(" TRUE ");
		when(environment.getProperty(RetrocesParametreEnumDto.AUDITORIA_MANIFEST_SIGNAR.getCodi())).thenReturn("true");
		config.recarregar();
		assertTrue(config.isArxiuVersionat());
		assertTrue(config.isManifestSignar());
		// La propietat és el valor per defecte (no un valor desat)
		assertFalse(config.getValorsGlobals().containsKey(RetrocesParametreEnumDto.ARXIU_VERSIONAT.name()));
		assertEquals("true", config.getValorsDefecte().get(RetrocesParametreEnumDto.ARXIU_VERSIONAT.name()));
		// El valor desat mana sobre la propietat
		global(RetrocesParametreEnumDto.AUDITORIA_MANIFEST_SIGNAR, "false");
		config.recarregar();
		assertFalse(config.isManifestSignar());
		// Les altres propietats no compten
		when(environment.getProperty(RetrocesParametreEnumDto.PURGA_DIES.getCodi())).thenReturn("5");
		config.recarregar();
		assertEquals(90, config.getPurgaDies(tipus));
	}

	@Test
	void elRetrocesAlSistemaDeFitxersNoEsPotActivarSenseArrel() {
		Map<String, String> valors = new HashMap<>();
		valors.put(RetrocesParametreEnumDto.RETROCES_FITXERS.name(), "true");
		Map<String, String> errors = config.desarGlobals(valors);
		assertEquals("SENSE_ARREL", errors.get(RetrocesParametreEnumDto.RETROCES_FITXERS.name()));
	}

	private void global(RetrocesParametreEnumDto parametre, String valor) {
		globals.put(parametre.getCodi(), Parametre.getBuilder(parametre.getCodi(), parametre.name(), null, valor).build());
	}

}
