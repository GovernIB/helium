package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import es.caib.helium.bpmn.handler.DadesRetroces;
import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;
import es.caib.helium.logic.bpmn.HeliumHandlerFactory;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.persistence.repository.AccioRepository;
import org.springframework.transaction.PlatformTransactionManager;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.FluxExpedientDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreComparacioDto;
import es.caib.helium.commons.dto.RetrocesCanviDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.commons.utils.ResumCanvis;
import es.caib.helium.logic.helper.AlertaHelper;
import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.ExpedientDadaHelper;
import es.caib.helium.logic.helper.ExpedientDocumentHelper;
import es.caib.helium.logic.helper.ExpedientLoggerHelper;
import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.EstatRepository;
import es.caib.helium.persistence.repository.ExpedientDocumentRepository;
import es.caib.helium.persistence.repository.ExpedientLoggerRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;

/**
 * Execució dels retrocessos ({@link RetrocesExecucioHelper}): conflictes i valors mantinguts en el mode selectiu,
 * retrocés temporal amb el motor i les tasques recreades, i refer.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings("unchecked")
public class RetrocesExecucioHelperTest {

	private static final String PROCES_ID = "p1";

	@Mock
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Mock
	private RetrocesEnCursHelper retrocesEnCursHelper;
	@Mock
	private ExpedientLoggerRepository expedientLoggerRepository;
	@Mock
	private ExpedientDocumentRepository expedientDocumentRepository;
	@Mock
	private DocumentStoreRepository documentStoreRepository;
	@Mock
	private ExpedientLoggerHelper expedientLoggerHelper;
	@Mock
	private RetrocesHelper retrocesHelper;
	@Mock
	private RetrocesConfig config;
	@Mock
	private ExpedientDadaHelper expedientDadaHelper;
	@Mock
	private ExpedientDocumentHelper expedientDocumentHelper;
	@Mock
	private DocumentHelperV3 documentHelper;
	@Mock
	private AlertaHelper alertaHelper;
	@Mock
	private WorkflowEngineApi workflowEngineApi;
	@Mock
	private HeliumHandlerFactory heliumHandlerFactory;
	@Mock
	private ExpedientHelper expedientHelper;
	@Mock
	private AccioRepository accioRepository;
	@Mock
	private PlatformTransactionManager transactionManager;
	@Mock
	private HeliumApi heliumApi;
	@Mock
	private EstatRepository estatRepository;
	@Mock
	private es.caib.helium.persistence.repository.RetrocesDocumentRepository retrocesDocumentRepository;
	@Mock
	private es.caib.helium.logic.helper.PluginHelper pluginHelper;

	@InjectMocks
	private RetrocesExecucioHelper helper;

	private Expedient expedient;
	private ExpedientLog logRetroces;

	@BeforeEach
	void setUp() {
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setId(10L);
		tipus.setAmbRetroaccio(true);
		expedient = new Expedient();
		expedient.setId(1L);
		expedient.setTipus(tipus);
		expedient.setProcessInstanceId(PROCES_ID);
		when(config.isActiu(tipus)).thenReturn(true);
		logRetroces = new ExpedientLog(expedient, "admin", PROCES_ID, ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR);
		logRetroces.setId(999L);
		when(expedientLoggerHelper.afegirLogExpedient(any(), any(), any())).thenReturn(logRetroces);
		when(retrocesHelper.ignorat(any(), eq("secret"), any(), anyBoolean(), anyMap())).thenReturn(true);
		HandlerProva.reiniciar();
		when(expedientHelper.crearHeliumApi(any(), any())).thenReturn(heliumApi);
		when(heliumHandlerFactory.resoldreClasse(eq(HandlerProva.class.getName()), any())).thenAnswer(inv -> HandlerProva.class);
		when(heliumHandlerFactory.crearHandler(eq(HandlerProva.class), anyMap())).thenAnswer(inv -> {
			HandlerProva handler = new HandlerProva();
			handler.setParam(((Map<String, String>) inv.getArgument(1)).get("param"));
			return handler;
		});
		when(expedientLoggerRepository.findAllById(any())).thenAnswer(inv -> {
			List<ExpedientLog> logs = new java.util.ArrayList<>();
			for (Object id : (Iterable<?>) inv.getArgument(0)) {
				expedientLoggerRepository.findById((Long) id).ifPresent(logs::add);
			}
			return logs;
		});
	}

	@Test
	void selectiuRestauraNomesElQueNoHaCanviatSenseForcar() {
		RetrocesOperacio operacio = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("a", "1", "2"),
				dada("b", "x", "y"),
				dada("secret", "s1", "s2"));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("2"));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "b")).thenReturn(json("canviat després"));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertEquals(RetrocesCanviDto.Estat.RESTAURAR, canvi(prev, "a").getEstat());
		assertEquals(RetrocesCanviDto.Estat.CONFLICTE, canvi(prev, "b").getEstat());
		assertEquals(RetrocesCanviDto.Estat.MANTINGUT, canvi(prev, "secret").getEstat());
		assertEquals("1", canvi(prev, "a").getValorRestaurat());
		assertEquals(1, prev.getNumConflictes());
		assertFalse(prev.isMouMotor());

		// Amb conflictes, sense forçar no es fa res
		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false));
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), any(), any());

		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, false);
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("1"));
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "b", json("x"));
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), eq("secret"), any());
		verify(workflowEngineApi, never()).restaurarEstatMotor(anyString(), any());
		assertEquals(RetrocesOperacio.Estat.RETROCEDIT, operacio.getEstat());
		assertEquals(999L, operacio.getRetrocesLogId());
		RetrocesDades extra = extraDesat();
		assertEquals(operacio.getId(), extra.getOperacions().get(0).getId());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, extra.getOperacions().get(0).getEstatAnterior());
	}

	@Test
	void unCanviDEstatEsDesfaAmbLaPilaDEstatsAnteriors() {
		// Expedient per estats: Inici (3) → Tramitació (5) → Revisió (7); es desfà el darrer canvi
		expedient.getTipus().setTipus(ExpedientTipusTipusEnumDto.ESTAT);
		estat(3L, "Inici");
		Estat tramitacio = estat(5L, "Tramitació");
		Estat revisio = estat(7L, "Revisió");
		expedient.setEstat(revisio);
		expedient.setEstatsPrevis("3,5");
		operacio(5L, ExpedientLogAccioTipus.EXPEDIENT_ESTAT_CANVIAR, false, null,
				campExpedient("estat", "5", "7"),
				campExpedient("estatsPrevis", "3", "3,5"));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertEquals(RetrocesCanviDto.Estat.RESTAURAR, canvi(prev, "estat").getEstat());
		assertEquals("Revisió", canvi(prev, "estat").getValorActual());
		assertEquals("Tramitació", canvi(prev, "estat").getValorRestaurat());
		assertEquals("Expedient", canvi(prev, "estat").getAmbit());
		assertEquals(RetrocesCanviDto.Estat.RESTAURAR, canvi(prev, "estatsPrevis").getEstat());
		assertEquals("Inici → Tramitació", canvi(prev, "estatsPrevis").getValorActual());
		assertEquals("Inici", canvi(prev, "estatsPrevis").getValorRestaurat());

		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false);

		assertEquals(tramitacio, expedient.getEstat());
		assertEquals("3", expedient.getEstatsPrevis());
		verify(workflowEngineApi, never()).restaurarEstatMotor(anyString(), any());
	}

	private Estat estat(Long id, String nom) {
		Estat estat = new Estat();
		estat.setId(id);
		estat.setNom(nom);
		when(estatRepository.findById(id)).thenReturn(Optional.of(estat));
		return estat;
	}

	private static RetrocesDelta campExpedient(String camp, String abans, String despres) {
		RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.EXPEDIENT, null, null, camp);
		delta.setE(true);
		delta.setA(abans);
		delta.setH(RetrocesHelper.hash(despres));
		return delta;
	}

	@Test
	void unaVariableQueNoExistiaEsTornaAEsborrar() {
		RetrocesDelta nova = new RetrocesDelta(RetrocesDelta.Tipus.DADA, PROCES_ID, null, "nova");
		nova.setH(RetrocesHelper.hash(json("v")));
		operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_CREAR, false, null, nova);
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "nova")).thenReturn(json("v"));

		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false);

		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "nova", null);
	}

	@Test
	void temporalDesfaLesPosteriorsITornaElMotorALaFoto() {
		EstatMotorDto foto = foto("t1");
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto, dada("a", "1", "2"));
		RetrocesOperacio posterior = operacio(6L, ExpedientLogAccioTipus.PROCES_EXECUCIO_AUTOMATICA, false, null,
				dada("a", "2", "3"),
				dada("c", "x", "y"));
		when(retrocesOperacioRepository.findPosteriors(1L, tasca.getData(), tasca.getId()))
				.thenReturn(List.of(posterior, tasca));
		// Encara que el valor hagi canviat, en mode temporal no hi ha conflictes: es desfà tot
		when(expedientDadaHelper.getDadaJson(any(), any(), any(), eq("c"))).thenReturn(json("altre"));
		when(workflowEngineApi.comprovarRestauracioEstatMotor(eq(PROCES_ID), any())).thenReturn(List.of());
		when(workflowEngineApi.getEstatMotor(PROCES_ID)).thenReturn(foto("t9"));
		when(workflowEngineApi.restaurarEstatMotor(eq(PROCES_ID), any())).thenReturn(Map.of("t1", "t2"));
		when(expedientLoggerHelper.afegirLogExpedient(any(), eq(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES), any()))
				.thenReturn(logRetroces);

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false);
		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertTrue(prev.isMouMotor());
		assertEquals(2, prev.getOperacions().size());
		assertEquals(0, prev.getNumConflictes());
		// La variable modificada per les dues operacions torna al valor d'abans de la més antiga
		assertEquals("1", canvi(prev, "a").getValorRestaurat());

		helper.executar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false, false);

		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("1"));
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "c", json("x"));
		verify(workflowEngineApi).restaurarEstatMotor(eq(PROCES_ID), any());
		verify(expedientDadaHelper).copiarDadesTasca(expedient, PROCES_ID, "t1", "t2");
		verify(expedientDocumentHelper).copiarDocumentsTasca(expedient, "t1", "t2");
		assertEquals(RetrocesOperacio.Estat.RETROCEDIT, tasca.getEstat());
		assertEquals(RetrocesOperacio.Estat.RETROCEDIT, posterior.getEstat());
		RetrocesDades extra = extraDesat();
		assertTrue(extra.isMouMotor());
		assertEquals(Map.of("t1", "t2"), extra.getTasquesNoves());
	}

	@Test
	void tornarElFluxMouNomesElMotor() {
		EstatMotorDto foto = foto("t1");
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto, dada("a", "1", "2"));
		RetrocesOperacio posterior = operacio(6L, ExpedientLogAccioTipus.PROCES_EXECUCIO_AUTOMATICA, false, null,
				dada("a", "2", "3"));
		when(workflowEngineApi.comprovarRestauracioEstatMotor(eq(PROCES_ID), any())).thenReturn(List.of());
		when(workflowEngineApi.getEstatMotor(PROCES_ID)).thenReturn(foto("t9"));
		when(workflowEngineApi.restaurarEstatMotor(eq(PROCES_ID), any())).thenReturn(Map.of("t1", "t2"));
		when(expedientLoggerHelper.afegirLogExpedient(any(), eq(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_FLUX), any()))
				.thenReturn(logRetroces);

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.FLUX, false);
		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertTrue(prev.isMouMotor());
		assertTrue(prev.getOperacions().isEmpty());
		assertTrue(prev.getCanvis().isEmpty());

		helper.executar(expedient, 5L, RetrocesModeEnumDto.FLUX, false, false);

		verify(workflowEngineApi).restaurarEstatMotor(eq(PROCES_ID), any());
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), any(), any());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, tasca.getEstat());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, posterior.getEstat());
		assertTrue(extraDesat().isMouMotor());
	}

	@Test
	void senseFotoElFluxNomesEsMouSiEsUnic() {
		expedient.getTipus().setTipus(ExpedientTipusTipusEnumDto.FLOW);
		when(retrocesOperacioRepository.findByExpedientIdPerData(1L)).thenReturn(List.of());
		FluxExpedientDto.Proces proces = new FluxExpedientDto.Proces();
		proces.setProcessInstanceId(PROCES_ID);
		FluxExpedientDto.Activitat revisar = new FluxExpedientDto.Activitat();
		revisar.setActivityId("revisar");
		revisar.setActivityType("userTask");
		revisar.setTaskId("t0");
		revisar.setNom("Revisar");
		revisar.setFi(new Date());
		proces.getActivitats().add(revisar);
		when(workflowEngineApi.getRecorregut(PROCES_ID)).thenReturn(List.of(proces));
		EstatMotorDto actual = foto("t9");
		actual.getInstancies().get(0).getActivitats().set(0, "aprovar");
		actual.getInstancies().get(0).getExecucions().add("e1");
		when(workflowEngineApi.getEstatMotor(PROCES_ID)).thenReturn(actual);
		when(workflowEngineApi.comprovarRestauracioEstatMotor(eq(PROCES_ID), any())).thenReturn(List.of());
		when(workflowEngineApi.restaurarEstatMotor(eq(PROCES_ID), any())).thenReturn(Map.of());
		when(expedientLoggerHelper.afegirLogExpedient(any(), eq(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_FLUX), any()))
				.thenReturn(logRetroces);

		RetrocesPrevisualitzacioDto prev = helper.previsualitzarFlux(expedient, "t0", false);
		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertEquals("t0", prev.getTaskId());

		helper.executarFlux(expedient, "t0", false, false);

		org.mockito.ArgumentCaptor<EstatMotorDto> desti = org.mockito.ArgumentCaptor.forClass(EstatMotorDto.class);
		verify(workflowEngineApi).restaurarEstatMotor(eq(PROCES_ID), desti.capture());
		assertEquals(List.of("revisar"), desti.getValue().getInstancies().get(0).getActivitats());
		assertEquals(List.of("e1"), desti.getValue().getInstancies().get(0).getExecucions());

		// Amb dos fluxos en curs, sense foto no es pot
		actual.getInstancies().get(0).getActivitats().add("signar");
		assertFalse(helper.previsualitzarFlux(expedient, "t0", false).isPossible());
	}

	@Test
	void laTramitacioDUnaTascaNoEsDesfaEnModeSelectiu() {
		operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto("t1"), dada("a", "1", "2"));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertFalse(prev.isPossible());
	}

	@Test
	void temporalNomesDesDeLaTramitacioDUnaTasca() {
		operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null, dada("a", "1", "2"));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false);

		assertFalse(prev.isPossible());
	}

	@Test
	void siElMotorNoEsPotRestaurarNoEsFaRes() {
		EstatMotorDto foto = foto("t1");
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto, dada("a", "1", "2"));
		when(retrocesOperacioRepository.findPosteriors(1L, tasca.getData(), tasca.getId())).thenReturn(List.of(tasca));
		when(workflowEngineApi.comprovarRestauracioEstatMotor(eq(PROCES_ID), any()))
				.thenReturn(List.of("El procés de l'expedient ha finalitzat"));

		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false, false));
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), any(), any());
		verify(expedientLoggerHelper, never()).afegirLogExpedient(any(), any(), any());
	}

	@Test
	void temporalReactivaElProcesPrincipalFinalitzatIDesfaLaFinalitzacio() {
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto("t1"), dada("a", "1", "2"));
		when(retrocesOperacioRepository.findPosteriors(1L, tasca.getData(), tasca.getId())).thenReturn(List.of(tasca));
		expedient.setDataFi(new java.util.Date());
		when(workflowEngineApi.getRootProcessInstance(PROCES_ID)).thenReturn(procesAcabat());
		when(expedientHelper.estatArxiuNoObert(expedient)).thenReturn(null);
		when(workflowEngineApi.comprovarRestauracioEstatMotor(eq(PROCES_ID), any())).thenReturn(List.of());
		when(workflowEngineApi.getEstatMotor(PROCES_ID)).thenReturn(null);
		when(workflowEngineApi.restaurarEstatMotor(eq(PROCES_ID), any())).thenReturn(Map.of("t1", "t2"));
		when(expedientLoggerHelper.afegirLogExpedient(any(), eq(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES), any()))
				.thenReturn(logRetroces);

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false);
		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertTrue(prev.getAvisos().stream().anyMatch(a -> a.contains("el retrocés el reactivarà")), String.valueOf(prev.getAvisos()));
		assertTrue(prev.getMotorDesti().get(0).startsWith("Procés de l'expedient (finalitzat: es reactiva)"),
				String.valueOf(prev.getMotorDesti()));

		helper.executar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false, false);

		verify(workflowEngineApi).restaurarEstatMotor(eq(PROCES_ID), any());
		assertNull(expedient.getDataFi(), "Es desfà la finalització");
	}

	@Test
	void unExpedientTancatALArxiuNoEsReactiva() {
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto("t1"));
		when(retrocesOperacioRepository.findPosteriors(1L, tasca.getData(), tasca.getId())).thenReturn(List.of(tasca));
		expedient.setDataFi(new java.util.Date());
		when(workflowEngineApi.getRootProcessInstance(PROCES_ID)).thenReturn(procesAcabat());
		when(expedientHelper.estatArxiuNoObert(expedient)).thenReturn("TANCAT");

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false);
		assertFalse(prev.isPossible());
		assertTrue(prev.getErrors().stream().anyMatch(e -> e.contains("tancat a l'Arxiu (TANCAT)")), String.valueOf(prev.getErrors()));
	}

	@Test
	void unExpedientFinalitzatManualmentCalDesfinalitzarlo() {
		RetrocesOperacio tasca = operacio(5L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto("t1"));
		when(retrocesOperacioRepository.findPosteriors(1L, tasca.getData(), tasca.getId())).thenReturn(List.of(tasca));
		expedient.setDataFi(new java.util.Date());
		// Finalització manual: les instàncies estan suspeses, no acabades
		when(workflowEngineApi.getRootProcessInstance(PROCES_ID)).thenReturn(new WProcessInstance());

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false);
		assertFalse(prev.isPossible());
		assertTrue(prev.getErrors().stream().anyMatch(e -> e.contains("cal desfinalitzar-lo")), String.valueOf(prev.getErrors()));
		verify(expedientHelper, never()).estatArxiuNoObert(any());
	}

	@Test
	void unRetrocesQueVaReactivarElProcesNoEsPotRefer() {
		RetrocesDades dadesRetroces = new RetrocesDades();
		dadesRetroces.setMouMotor(true);
		// La foto del motor d'abans del retrocés és nul·la: el procés havia finalitzat
		RetrocesOperacio retroces = operacio(7L, ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES, true, null);
		retroces.setDades(RetrocesHelper.comprimir(dadesRetroces));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 7L, RetrocesModeEnumDto.REFER, false);
		assertFalse(prev.isPossible());
		assertTrue(prev.getErrors().stream().anyMatch(e -> e.contains("no es pot refer")), String.valueOf(prev.getErrors()));
	}

	private static WProcessInstance procesAcabat() {
		WProcessInstance proces = new WProcessInstance();
		proces.setId(PROCES_ID);
		proces.setEndTime(new java.util.Date());
		return proces;
	}

	@Test
	void referTornaLesOperacionsALEstatDAbansDelRetroces() {
		RetrocesOperacio original = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null, dada("a", "1", "2"));
		original.setEstat(RetrocesOperacio.Estat.RETROCEDIT);
		original.setRetrocesLogId(7L);
		RetrocesDades dadesRetroces = new RetrocesDades();
		dadesRetroces.getDeltes().add(dada("a", "2", "1"));
		dadesRetroces.getOperacions().add(new RetrocesDades.OperacioAfectada(5L, RetrocesOperacio.Estat.DISPONIBLE, null));
		RetrocesOperacio retroces = operacio(7L, ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR, false, null);
		retroces.setDades(RetrocesHelper.comprimir(dadesRetroces));
		when(retrocesOperacioRepository.findById(5L)).thenReturn(Optional.of(original));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("1"));

		// Un retrocés no es desfà amb un altre retrocés selectiu
		assertFalse(helper.previsualitzar(expedient, 7L, RetrocesModeEnumDto.SELECTIU, false).isPossible());

		helper.executar(expedient, 7L, RetrocesModeEnumDto.REFER, false, false);

		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("2"));
		assertEquals(RetrocesOperacio.Estat.REFET, original.getEstat());
		assertEquals(null, original.getRetrocesLogId());
		assertEquals(RetrocesOperacio.Estat.RETROCEDIT, retroces.getEstat());
	}

	@Test
	void lesOperacionsBloquejantsNomesEsPodenForcarAmbAdministracio() {
		RetrocesOperacio operacio = operacio(5L, ExpedientLogAccioTipus.EXPEDIENT_FINALITZAR, false, null, dada("a", "1", "2"));
		operacio.setBloquejant(true);
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("2"));

		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, false));
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, true);
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("1"));
	}

	@Test
	void noEsPotRetrocedirUnaOperacioDUnAltreExpedient() {
		Expedient altre = new Expedient();
		altre.setId(2L);
		ExpedientLog log = new ExpedientLog(altre, "u", PROCES_ID, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR);
		log.setId(5L);
		when(expedientLoggerRepository.findById(5L)).thenReturn(Optional.of(log));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true);

		assertFalse(prev.isPossible());
		verify(retrocesOperacioRepository, never()).findByLogId(any());
	}

	@Test
	void detallDeCanvisAmbValorAnteriorIPosterior() {
		// Operació 5: a 1→2, b x→y, c → (canvi sense registrar després). Operació 6 torna a modificar b (y→z).
		RetrocesOperacio op5 = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("a", "1", "2"),
				dada("b", "x", "y"),
				dada("c", "p", "q"));
		RetrocesOperacio op6 = operacio(6L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("b", "y", "z"));
		expedientLoggerRepository.findById(5L).get().setResumCanvis("Dades: a, b, c, secret. Expedient: comentari");
		when(retrocesOperacioRepository.findPosteriors(1L, op5.getData(), op5.getId())).thenReturn(List.of(op6, op5));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("2"));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "c")).thenReturn(json("r"));

		RegistreCanvisDto detall = helper.detallCanvis(expedient, 5L);

		assertEquals("1", canviDetall(detall, "a").getValorAnterior());
		assertEquals("2", canviDetall(detall, "a").getValorNou());
		assertEquals("x", canviDetall(detall, "b").getValorAnterior());
		assertEquals("y", canviDetall(detall, "b").getValorNou());
		assertEquals("p", canviDetall(detall, "c").getValorAnterior());
		assertNull(canviDetall(detall, "c").getValorNou());
		assertNotNull(canviDetall(detall, "c").getNota());
		// Elements del resum sense valors desats
		assertNull(canviDetall(detall, "secret").getValorAnterior());
		assertNotNull(canviDetall(detall, "secret").getNota());
		assertEquals(RetrocesCanviDto.Tipus.EXPEDIENT, canviDetall(detall, "comentari").getTipus());
		assertEquals(5, detall.getCanvis().size());
	}

	@Test
	void comparadorEntreDosMomentsAmbElsDeltesDEntremig() {
		// 5: a 1→2, b x→y · 6: a 2→3, c p→q · 7: b y→x, a 3→4 · 8: operació sense valors desats
		RetrocesOperacio op5 = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("a", "1", "2"), dada("b", "x", "y"));
		RetrocesOperacio op6 = operacio(6L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("a", "2", "3"), dada("c", "p", "q"));
		RetrocesOperacio op7 = operacio(7L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("b", "y", "x"), dada("a", "3", "4"));
		when(retrocesOperacioRepository.findByExpedientIdPerData(1L)).thenReturn(List.of(op5, op6, op7));
		List<ExpedientLog> logs = new java.util.ArrayList<>();
		for (long id = 5; id <= 7; id++) {
			ExpedientLog log = expedientLoggerRepository.findById(id).get();
			log.setData(new Date(1_000_000L * id));
			logs.add(log);
		}
		ExpedientLog sense = new ExpedientLog(expedient, "u", PROCES_ID, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR);
		sense.setId(8L);
		sense.setData(new Date(8_000_000L));
		sense.setResumCanvis("Dades: d");
		logs.add(sense);
		when(expedientLoggerRepository.findOperacionsPerData(1L)).thenReturn(logs);
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("4"));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "b")).thenReturn(json("x"));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "c")).thenReturn(json("q"));

		// Després de la 5 fins després de la 6: només la 6; el valor final d'a surt de la 7
		RegistreComparacioDto entre = helper.comparar(
				expedient,
				new RetrocesExecucioHelper.Tall(op5.getData(), true),
				new RetrocesExecucioHelper.Tall(op6.getData(), true));
		assertEquals(1, entre.getNumOperacions());
		assertEquals(2, entre.getCanvis().size());
		assertEquals("2", canviComparat(entre, "a").getValorAnterior());
		assertEquals("3", canviComparat(entre, "a").getValorNou());
		assertEquals("p", canviComparat(entre, "c").getValorAnterior());
		assertEquals("q", canviComparat(entre, "c").getValorNou());
		assertTrue(entre.getAvisos().isEmpty());

		// De l'inici a ara: b ha tornat a x (no surt); l'operació 8 no té valors (avís)
		RegistreComparacioDto tot = helper.comparar(expedient, null, null);
		assertEquals(4, tot.getNumOperacions());
		assertEquals("1", canviComparat(tot, "a").getValorAnterior());
		assertEquals("4", canviComparat(tot, "a").getValorNou());
		assertEquals("q", canviComparat(tot, "c").getValorNou());
		assertTrue(tot.getCanvis().stream().noneMatch(c -> "b".equals(c.getCodi())));
		assertEquals(1, tot.getAvisos().size());

		// Abans de la 6 (punt d'un handler) fins abans de la 7: la 6
		RegistreComparacioDto abans = helper.comparar(
				expedient,
				new RetrocesExecucioHelper.Tall(op6.getData(), false),
				new RetrocesExecucioHelper.Tall(op7.getData(), false));
		assertEquals(1, abans.getNumOperacions());
		assertEquals("2", canviComparat(abans, "a").getValorAnterior());
	}

	@Test
	void tornarAUnPuntDesDUnaOperacioQualsevolAmbLaFotoDeLaPrimeraQueEnTe() {
		// 5: canvi de dada (sense foto) · 6: tramitar una tasca (foto del motor)
		RetrocesOperacio op5 = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null, dada("a", "1", "2"));
		RetrocesOperacio op6 = operacio(6L, ExpedientLogAccioTipus.TASCA_COMPLETAR, true, foto("t1"), dada("a", "2", "3"));
		when(retrocesOperacioRepository.findPosteriors(1L, op5.getData(), op5.getId())).thenReturn(List.of(op6, op5));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("canviat fora"));

		// El temporal no hi pot començar; el punt sí, sense conflictes, i torna el procés a la foto de la 6
		assertFalse(helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.TEMPORAL, false).isPossible());
		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.PUNT, false);
		assertTrue(prev.isPossible(), String.valueOf(prev.getErrors()));
		assertTrue(prev.isMouMotor());
		assertEquals(2, prev.getOperacions().size());
		assertEquals(RetrocesCanviDto.Estat.RESTAURAR, canvi(prev, "a").getEstat());
		assertEquals("1", canvi(prev, "a").getValorRestaurat());

		// Sense cap operació amb foto, el motor no es mou
		when(retrocesOperacioRepository.findPosteriors(1L, op5.getData(), op5.getId())).thenReturn(List.of(op5));
		assertFalse(helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.PUNT, false).isMouMotor());
	}

	private static RegistreCanvisDto.Canvi canviComparat(RegistreComparacioDto comparacio, String codi) {
		return comparacio.getCanvis().stream().filter(c -> codi.equals(c.getCodi())).findFirst().orElseThrow();
	}

	@Test
	void siElFitxerDeLaInformacioDeRetrocesNoHiEsNoEsPotRetrocedirPeroElDetallUsaElResum() {
		RetrocesOperacio operacio = operacio(5L, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR, false, null,
				dada("a", "1", "2"));
		// Desada al sistema de fitxers, en un fitxer que ja no hi és
		operacio.sincronitzarFitxerSencer("retroces/ENT/TIPUS/1/202601-n1.pack");
		expedientLoggerRepository.findById(5L).get().setResumCanvis("Dades: a");

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertFalse(prev.isPossible());
		assertTrue(prev.getErrors().get(0).contains("no és accessible"), String.valueOf(prev.getErrors()));
		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, true));
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), any(), any());

		RegistreCanvisDto detall = helper.detallCanvis(expedient, 5L);
		assertTrue(detall.getAvis().contains("no és accessible"), detall.getAvis());
		assertNotNull(canviDetall(detall, "a"));
	}

	@Test
	void detallDeCanvisSenseRetrocesUsaElResum() {
		ExpedientLog log = new ExpedientLog(expedient, "u", PROCES_ID, ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR);
		log.setId(7L);
		log.setResumCanvis("Dades: a (1 → 2), b");
		when(expedientLoggerRepository.findById(7L)).thenReturn(Optional.of(log));

		RegistreCanvisDto detall = helper.detallCanvis(expedient, 7L);

		assertNotNull(detall.getAvis());
		assertEquals("1", canviDetall(detall, "a").getValorAnterior());
		assertEquals("2", canviDetall(detall, "a").getValorNou());
		assertNull(canviDetall(detall, "b").getValorAnterior());
	}

	@Test
	void lesCompensacionsEsFanAbansDeRestaurarAmbUnaHeliumApiDeNomesLectura() {
		RetrocesOperacio operacio = operacioAmbCompensacions(5L, compensacio("c1", RetrocesCompensacio.Mode.COMPENSABLE));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("2"));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);
		assertEquals(1, prev.getCompensacions().size());

		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false);

		assertEquals(List.of("c1:p1:doc-7"), HandlerProva.RETROCEDITS);
		assertTrue(HandlerProva.ESCRIPTURA_BLOQUEJADA, "La HeliumApi de la compensació ha de ser de només lectura");
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("1"));
		assertEquals(RetrocesCompensacio.Estat.EXECUTADA, compensacionsDesades(operacio).get(0).getEstat());
		assertEquals(RetrocesOperacio.Estat.RETROCEDIT, operacio.getEstat());
	}

	@Test
	void siUnaCompensacioFallaNoEsTocaCapDadaINomesUnAdministradorLaPotOmetre() {
		HandlerProva.FALLAR = true;
		RetrocesOperacio operacio = operacioAmbCompensacions(5L, compensacio("c1", RetrocesCompensacio.Mode.COMPENSABLE));
		when(expedientDadaHelper.getDadaJson(expedient, PROCES_ID, null, "a")).thenReturn(json("2"));

		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false));
		verify(expedientDadaHelper, never()).restaurarDadaJson(any(), any(), any(), any(), any());
		assertEquals(RetrocesOperacio.Estat.PARCIAL, operacio.getEstat());
		assertEquals(RetrocesCompensacio.Estat.ERROR, compensacionsDesades(operacio).get(0).getEstat());

		// Sense permís d'administració, forçar no l'omet: es torna a intentar
		HandlerProva.FALLAR = true;
		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, false));
		assertTrue(helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true).isCompensacionsAmbError());

		HandlerProva.FALLAR = true;
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, true, true);
		assertTrue(HandlerProva.FALLAR, "Una compensació omesa no s'executa");
		assertEquals(RetrocesCompensacio.Estat.OMESA, compensacionsDesades(operacio).get(0).getEstat());
		verify(expedientDadaHelper).restaurarDadaJson(expedient, PROCES_ID, null, "a", json("1"));
	}

	@Test
	void elsEfectesNoRetrocediblesBloquegenIElsDesconegutsAvisen() {
		RetrocesOperacio operacio = operacioAmbCompensacions(5L,
				compensacio("c1", RetrocesCompensacio.Mode.NO_RETROCEDIBLE),
				compensacio("c2", RetrocesCompensacio.Mode.DESCONEGUT));
		operacio.setBloquejant(true);

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertEquals(1, prev.getBloquejos().size());
		assertTrue(prev.getBloquejos().get(0).contains("notificar"), prev.getBloquejos().get(0));
		assertTrue(prev.getAvisos().stream().anyMatch(a -> a.contains("no declara")), String.valueOf(prev.getAvisos()));
		assertTrue(prev.getCompensacions().isEmpty());
	}

	@Test
	void resumDeCanvisSeparatPerElements() {
		List<ResumCanvis.Element> elements = ResumCanvis.llegir(
				"Dades: a, b (x, y. Documents: z → 2), c. Documents: doc1. Expedient: titol, comentari");
		assertEquals(6, elements.size());
		assertEquals("b", elements.get(1).getCodi());
		assertEquals("x, y. Documents: z → 2", elements.get(1).getValors());
		assertEquals(ResumCanvis.Seccio.DOCUMENTS, elements.get(3).getSeccio());
		assertEquals("doc1", elements.get(3).getCodi());
		assertEquals(ResumCanvis.Seccio.EXPEDIENT, elements.get(5).getSeccio());
		assertEquals("comentari", elements.get(5).getCodi());
		assertTrue(ResumCanvis.llegir(null).isEmpty());
	}

	@Test
	void elsDocumentsEsRetrocedeixenALaVersioTriada() {
		es.caib.helium.persistence.entity.DocumentStore document = document(50L);
		// Op 4: v1 → v2; op 5: v2 → v3 (actual). Es desfà la 5: per defecte torna a v2; es pot triar v1 o deixar v3
		operacio(4L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(50L, "v1.pdf", document));
		operacio(5L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(50L, "v2.pdf", document));
		when(retrocesDocumentRepository.findByDocumentStoreIdOrderByDataDesc(50L)).thenReturn(List.of(
				versio(50L, 5L, "v2.pdf"), versio(50L, 4L, "v1.pdf")));

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		assertEquals(1, prev.getDocuments().size());
		es.caib.helium.commons.dto.RetrocesDocumentDto triable = prev.getDocuments().get(0);
		assertEquals("5", triable.getSeleccionada());
		assertEquals(List.of("ACTUAL", "5", "4"),
				triable.getOpcions().stream().map(es.caib.helium.commons.dto.RetrocesDocumentDto.Opcio::getValor)
						.collect(java.util.stream.Collectors.toList()));

		// Per defecte: la del punt
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false, Map.of());
		verify(documentHelper).restaurarDocument(eq(expedient), eq(document),
				org.mockito.ArgumentMatchers.argThat(m -> "v2.pdf".equals(m.get("arxiuNom"))));
		org.mockito.Mockito.clearInvocations(documentHelper);

		// Una altra versió conservada: la d'abans de l'operació 4
		operacio(5L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(50L, "v2.pdf", document));
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false, Map.of(50L, "4"));
		verify(documentHelper).restaurarDocument(eq(expedient), eq(document),
				org.mockito.ArgumentMatchers.argThat(m -> "v1.pdf".equals(m.get("arxiuNom"))));
		org.mockito.Mockito.clearInvocations(documentHelper);

		// Deixar l'actual
		operacio(5L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(50L, "v2.pdf", document));
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false, Map.of(50L, "ACTUAL"));
		verify(documentHelper, never()).restaurarDocument(any(), any(), any());

		// Una opció que no és de la llista
		operacio(5L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(50L, "v2.pdf", document));
		assertThrows(ValidacioException.class,
				() -> helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false, Map.of(50L, "77")));
	}

	@Test
	void unDocumentSignatNoTornaAUnaVersioAnterior() {
		es.caib.helium.persistence.entity.DocumentStore document = document(51L);
		operacio(5L, ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR, false, null, contingut(51L, "v1.pdf", document));
		when(retrocesDocumentRepository.findByDocumentStoreIdOrderByDataDesc(51L)).thenReturn(List.of(versio(51L, 5L, "v1.pdf")));
		when(retrocesHelper.motiuDocumentNoRestaurable(document)).thenReturn("El document està signat.");

		RetrocesPrevisualitzacioDto prev = helper.previsualitzar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false);

		es.caib.helium.commons.dto.RetrocesDocumentDto triable = prev.getDocuments().get(0);
		assertEquals("ACTUAL", triable.getSeleccionada());
		assertEquals(1, triable.getOpcions().size());
		assertEquals(RetrocesCanviDto.Estat.NO_RESTAURABLE, prev.getCanvis().get(0).getEstat());
		helper.executar(expedient, 5L, RetrocesModeEnumDto.SELECTIU, false, false, Map.of(51L, "5"));
		verify(documentHelper, never()).restaurarDocument(any(), any(), any());
	}

	private es.caib.helium.persistence.entity.DocumentStore document(Long id) {
		es.caib.helium.persistence.entity.DocumentStore document = new es.caib.helium.persistence.entity.DocumentStore();
		document.setId(id);
		document.setCodi("doc" + id);
		document.setArxiuNom("v3.pdf");
		document.setProcessInstanceId(PROCES_ID);
		document.setArxiuContingut(new byte[] {3});
		document.setDataModificacio(new Date());
		when(documentStoreRepository.findById(id)).thenReturn(Optional.of(document));
		return document;
	}

	private static RetrocesDelta contingut(Long documentStoreId, String nomAnterior,
			es.caib.helium.persistence.entity.DocumentStore actual) {
		RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.DOCUMENT_CONTINGUT, PROCES_ID, null, documentStoreId.toString());
		delta.setA("{\"arxiuNom\":\"" + nomAnterior + "\",\"contingut\":\"AQ==\"}");
		delta.setH(RetrocesHelper.empremtaDocument(actual));
		return delta;
	}

	private static es.caib.helium.persistence.entity.RetrocesDocument versio(Long documentStoreId, Long logId, String nom) {
		es.caib.helium.persistence.entity.RetrocesDocument versio = new es.caib.helium.persistence.entity.RetrocesDocument();
		versio.setExpedientId(1L);
		versio.setDocumentStoreId(documentStoreId);
		versio.setLogId(logId);
		versio.setData(new Date(1_000_000L * logId));
		versio.setOrigen(es.caib.helium.persistence.entity.RetrocesDocument.Origen.HELIUM);
		versio.setArxiuNom(nom);
		return versio;
	}

	// ---------------------------------------------------------------------------------------------------------------

	private RetrocesOperacio operacio(
			Long logId,
			ExpedientLogAccioTipus tipus,
			boolean temporal,
			EstatMotorDto motor,
			RetrocesDelta... deltes) {
		ExpedientLog log = new ExpedientLog(expedient, "usuari1", PROCES_ID, tipus);
		log.setId(logId);
		when(expedientLoggerRepository.findById(logId)).thenReturn(Optional.of(log));
		RetrocesDades dades = new RetrocesDades();
		dades.getDeltes().addAll(List.of(deltes));
		dades.setMotor(motor);
		RetrocesOperacio operacio = new RetrocesOperacio();
		operacio.setId(logId * 10);
		operacio.setExpedientId(1L);
		operacio.setLogId(logId);
		operacio.setData(new Date(1_000_000L * logId));
		operacio.setEstat(RetrocesOperacio.Estat.DISPONIBLE);
		operacio.setTemporal(temporal);
		operacio.setDades(RetrocesHelper.comprimir(dades));
		when(retrocesOperacioRepository.findByLogId(logId)).thenReturn(operacio);
		return operacio;
	}

	private RetrocesOperacio operacioAmbCompensacions(Long logId, RetrocesCompensacio... compensacions) {
		RetrocesOperacio operacio = operacio(logId, ExpedientLogAccioTipus.TASCA_COMPLETAR, false, null, dada("a", "1", "2"));
		RetrocesDades dades = RetrocesHelper.descomprimir(operacio.getDades());
		dades.getCompensacions().addAll(List.of(compensacions));
		operacio.setDades(RetrocesHelper.comprimir(dades));
		return operacio;
	}

	private static RetrocesCompensacio compensacio(String clau, RetrocesCompensacio.Mode mode) {
		RetrocesCompensacio compensacio = new RetrocesCompensacio();
		compensacio.setOrigen(RetrocesCompensacio.Origen.HANDLER);
		compensacio.setMode(mode);
		compensacio.setClau(clau);
		compensacio.setNom("notificar");
		compensacio.setClasse(HandlerProva.class.getName());
		compensacio.setProcessInstanceId(PROCES_ID);
		compensacio.getParametres().put("param", "p1");
		compensacio.getDades().put("documentId", "doc-7");
		return compensacio;
	}

	private static List<RetrocesCompensacio> compensacionsDesades(RetrocesOperacio operacio) {
		return RetrocesHelper.descomprimir(operacio.getDades()).getCompensacions();
	}

	/** Handler retrocedible de prova: anota les compensacions i comprova que no pot escriure dades. */
	public static class HandlerProva implements HeliumBpmnHandlerRetrocedible {
		static final List<String> RETROCEDITS = new java.util.ArrayList<>();
		static boolean FALLAR;
		static boolean ESCRIPTURA_BLOQUEJADA;
		private String param;

		static void reiniciar() {
			RETROCEDITS.clear();
			FALLAR = false;
			ESCRIPTURA_BLOQUEJADA = false;
		}

		public void setParam(String param) {
			this.param = param;
		}

		@Override
		public void execute(HeliumApi heliumApi) {
		}

		@Override
		public void retrocedir(HeliumApi heliumApi, DadesRetroces dades) {
			if (FALLAR) {
				FALLAR = false;
				throw new HeliumHandlerException("servei extern no disponible");
			}
			try {
				heliumApi.setVariable("x", "y");
			} catch (HeliumHandlerException ex) {
				ESCRIPTURA_BLOQUEJADA = true;
			}
			heliumApi.getVariable("a");
			RETROCEDITS.add(dades.getClauIdempotencia() + ":" + param + ":" + dades.get("documentId"));
		}
	}

	private static RetrocesDelta dada(String codi, String abans, String despres) {
		RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.DADA, PROCES_ID, null, codi);
		delta.setE(true);
		delta.setA(json(abans));
		delta.setH(RetrocesHelper.hash(json(despres)));
		return delta;
	}

	private static EstatMotorDto foto(String taskId) {
		EstatMotorDto foto = new EstatMotorDto();
		EstatMotorDto.Instancia instancia = new EstatMotorDto.Instancia();
		instancia.setProcessInstanceId(PROCES_ID);
		instancia.getActivitats().add("revisar");
		EstatMotorDto.Tasca tasca = new EstatMotorDto.Tasca();
		tasca.setTaskId(taskId);
		tasca.setTaskDefinitionKey("revisar");
		instancia.getTasques().add(tasca);
		foto.getInstancies().add(instancia);
		return foto;
	}

	private static String json(String valor) {
		return "{\"v\":\"" + valor + "\",\"t\":\"s\"}";
	}

	private static RetrocesCanviDto canvi(RetrocesPrevisualitzacioDto prev, String codi) {
		return prev.getCanvis().stream().filter(c -> codi.equals(c.getCodi())).findFirst().orElseThrow();
	}

	private static RegistreCanvisDto.Canvi canviDetall(RegistreCanvisDto detall, String codi) {
		return detall.getCanvis().stream().filter(c -> codi.equals(c.getCodi())).findFirst().orElseThrow();
	}

	private RetrocesDades extraDesat() {
		ArgumentCaptor<RetrocesDades> captor = ArgumentCaptor.forClass(RetrocesDades.class);
		verify(retrocesHelper).setDadesRetroces(eq(expedient), captor.capture());
		return captor.getValue();
	}

}
