package es.caib.helium.logic.retroces;

import java.util.Map;

import es.caib.helium.persistence.entity.DocumentStore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.utils.OrigenOperacio;
import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.repository.CampRepository;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;

/**
 * Captura de les operacions ({@link RetrocesHelper}): una sola fila de retrocés per operació amb els valors
 * anteriors (coalescents), sense els valors que no han canviat ni els "No retrocedir valor"; auditoria amb origen,
 * operacions niades i resum de canvis; operacions automàtiques i intents fallits.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class RetrocesHelperTest {

	private static final String PROCES_ID = "p1";

	@Mock
	private RetrocesConfig config;
	@Mock
	private RetrocesEnCursHelper retrocesEnCursHelper;
	@Mock
	private es.caib.helium.persistence.repository.RetrocesPuntRepository retrocesPuntRepository;
	@Mock
	private ExpedientRepository expedientRepository;
	@Mock
	private AuditoriaAccioRepository auditoriaAccioRepository;
	@Mock
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Mock
	private CampRepository campRepository;
	@Mock
	private es.caib.helium.persistence.repository.DocumentRepository documentRepository;
	@Mock
	private es.caib.helium.persistence.repository.ExpedientDocumentRepository expedientDocumentRepository;
	@Mock
	private WorkflowEngineApi workflowEngineApi;
	@Mock
	private PlatformTransactionManager transactionManager;

	@InjectMocks
	private RetrocesHelper helper;

	private Expedient expedient;
	private long seguentId = 100;

	@BeforeEach
	void setUp() {
		TransactionSynchronizationManager.initSynchronization();
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setId(10L);
		tipus.setCodi("TIPUS");
		tipus.setAmbRetroaccio(true);
		tipus.setAmbInfoPropia(true);
		expedient = new Expedient();
		expedient.setId(1L);
		expedient.setTipus(tipus);
		expedient.setNumero("EXP-1");
		expedient.setTitol("Títol");
		expedient.setProcessInstanceId(PROCES_ID);
		when(config.isActiu(tipus)).thenReturn(true);
		when(config.isAuditoriaActiva(tipus)).thenReturn(true);
		when(config.getValorMaxBytes(tipus)).thenReturn(1000);
		when(config.getDocumentMaxBytes(tipus)).thenReturn(1000);
		when(expedientRepository.findById(1L)).thenReturn(Optional.of(expedient));
		when(auditoriaAccioRepository.save(any(AuditoriaAccio.class))).thenAnswer(inv -> {
			AuditoriaAccio log = inv.getArgument(0);
			if (log.getId() == null) {
				log.setId(seguentId++);
			}
			return log;
		});
		when(campRepository.findCodisIgnoratsByExpedientTipus(10L)).thenReturn(List.of("secret"));
		when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
	}

	@AfterEach
	void tearDown() {
		// clear() no desvincula els recursos: el context d'una prova no ha d'arribar a la següent
		new java.util.ArrayList<>(TransactionSynchronizationManager.getResourceMap().keySet())
			.forEach(TransactionSynchronizationManager::unbindResource);
		TransactionSynchronizationManager.clear();
		OrigenOperacio.netejar();
	}

	@Test
	void ambValorsALAuditoriaLesDadesNoRetrocedirValorNomesHiSurtenPelNom() {
		when(config.isAuditoriaValors(expedient.getTipus())).thenReturn(true);
		AuditoriaAccio arrel = helper.desarAccio(log(AuditoriaAccioTipus.TASCA_FORM_GUARDAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));
		helper.dadaModificada(expedient, PROCES_ID, null, "secret", json("s1"), json("s2"));

		confirmar();

		String resum = arrel.getResumCanvis();
		assertTrue(resum.startsWith("Dades: a ("), resum);
		assertTrue(resum.endsWith(", secret"), resum);
		assertFalse(resum.contains("s1") || resum.contains("s2"), resum);
	}

	@Test
	void unaFilaPerOperacioAmbElValorDAbansIElHashDelDarrer() {
		OrigenOperacio.establir(OrigenOperacioEnumDto.UI);
		AuditoriaAccio arrel = helper.desarAccio(log(AuditoriaAccioTipus.TASCA_FORM_GUARDAR));
		// La mateixa variable escrita diverses vegades: un sol delta amb el valor d'abans de l'operació
		helper.dadaModificada(expedient, PROCES_ID, "t1", "a", null, json("x"));
		helper.dadaModificada(expedient, PROCES_ID, "t1", "a", json("x"), json("y"));
		// Torna al valor inicial: no hi ha res a retrocedir
		helper.dadaModificada(expedient, PROCES_ID, null, "b", json("1"), json("2"));
		helper.dadaModificada(expedient, PROCES_ID, null, "b", json("2"), json("1"));
		// Mateix valor: no es captura res
		helper.dadaModificada(expedient, PROCES_ID, null, "c", json("z"), json("z"));
		// "No retrocedir valor"
		helper.dadaModificada(expedient, PROCES_ID, null, "secret", json("s1"), json("s2"));
		AuditoriaAccio niada = helper.desarAccio(log(AuditoriaAccioTipus.TASCA_ACCIO_EXECUTAR));
		expedient.setTitol("Títol nou");

		confirmar();

		assertNull(arrel.getOperacioPareId());
		assertEquals(arrel.getId(), niada.getOperacioPareId());
		assertEquals(OrigenOperacioEnumDto.UI, arrel.getOrigen());
		assertEquals(AuditoriaCategoriaEnumDto.DADES, arrel.getCategoria());
		assertEquals("EXP-1", arrel.getExpedientNumero());
		assertEquals(10L, arrel.getExpedientTipusId());
		assertEquals(AuditoriaAccio.AuditoriaAccioResultat.OK, arrel.getResultat());
		assertEquals("Dades: a, b, secret. Expedient: titol", arrel.getResumCanvis());

		RetrocesOperacio retroces = retrocesDesat();
		assertEquals(arrel.getId(), retroces.getAccioId());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, retroces.getEstat());
		assertFalse(retroces.isTemporal());
		RetrocesDades dades = RetrocesHelper.descomprimir(retroces.getDades());
		assertEquals(2, dades.getDeltes().size());
		RetrocesDelta a = dades.getDeltes().get(0);
		assertEquals(RetrocesDelta.Tipus.DADA, a.getT());
		assertEquals("a", a.getC());
		assertEquals("t1", a.getK());
		assertFalse(a.isE());
		assertNull(a.getA());
		assertEquals(RetrocesHelper.hash(json("y")), a.getH());
		RetrocesDelta titol = dades.getDeltes().get(1);
		assertEquals(RetrocesDelta.Tipus.EXPEDIENT, titol.getT());
		assertEquals("titol", titol.getC());
		assertEquals("Títol", titol.getA());
	}

	@Test
	void nomesEsConservenEnEsborrarLosDocumentsQueNoSuperenElMaxim() {
		helper.desarAccio(log(AuditoriaAccioTipus.PROCES_DOCUMENT_ESBORRAR));
		DocumentStore petit = document(11L, new byte[1000], null);
		DocumentStore gran = document(12L, new byte[1001], null);
		DocumentStore aLArxiu = document(13L, null, "uuid-arxiu");
		helper.documentEnllacModificat(expedient, PROCES_ID, null, "petit", 11L);
		helper.documentEnllacModificat(expedient, PROCES_ID, null, "gran", 12L);
		helper.documentEnllacModificat(expedient, PROCES_ID, null, "arxiu", 13L);

		assertTrue(helper.conservarDocumentEsborrat(expedient, petit));
		assertFalse(helper.conservarDocumentEsborrat(expedient, gran));
		assertTrue(helper.conservarDocumentEsborrat(expedient, aLArxiu));
		confirmar();

		// El desenllaç del document massa gran queda com a no restaurable
		Map<String, RetrocesDelta> deltes = new java.util.HashMap<>();
		RetrocesHelper.descomprimir(retrocesDesat().getDades()).getDeltes().forEach(d -> deltes.put(d.getC(), d));
		assertFalse(deltes.get("petit").isNr());
		assertTrue(deltes.get("gran").isNr());
		assertFalse(deltes.get("arxiu").isNr());
	}

	private static DocumentStore document(Long id, byte[] contingut, String arxiuUuid) {
		DocumentStore document = new DocumentStore();
		document.setId(id);
		document.setArxiuContingut(contingut);
		document.setArxiuUuid(arxiuUuid);
		return document;
	}

	@Test
	void ambElRetrocesDesactivatNomesSEscriuLAuditoria() {
		when(config.isActiu(expedient.getTipus())).thenReturn(false);
		AuditoriaAccio arrel = helper.desarAccio(log(AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));

		confirmar();

		assertEquals("Dades: a", arrel.getResumCanvis());
		verify(retrocesOperacioRepository, never()).save(any());
	}

	@Test
	void senseAuditoriaNoSEscriuCapFilaNiInformacioDeRetroces() {
		when(config.isAuditoriaActiva(expedient.getTipus())).thenReturn(false);
		AuditoriaAccio log = helper.desarAccio(log(AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));
		helper.obrirOperacio(expedient);
		expedient.setTitol("Títol nou");

		confirmar();

		// La fila es retorna sense desar (qui la crida la pot continuar modificant)
		assertNull(log.getId());
		assertNull(helper.operacio(expedient));
		verify(auditoriaAccioRepository, never()).save(any());
		verify(retrocesOperacioRepository, never()).save(any());
	}

	@Test
	void unCanviSenseOperacioEsRegistraComExecucioAutomatica() {
		helper.obrirOperacio(expedient);
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));

		confirmar();

		ArgumentCaptor<AuditoriaAccio> logs = ArgumentCaptor.forClass(AuditoriaAccio.class);
		verify(auditoriaAccioRepository).save(logs.capture());
		AuditoriaAccio automatica = logs.getValue();
		assertEquals(AuditoriaAccioTipus.PROCES_EXECUCIO_AUTOMATICA, automatica.getAccioTipus());
		assertEquals(OrigenOperacioEnumDto.SISTEMA, automatica.getOrigen());
		assertEquals(RetrocesHelper.USUARI_SISTEMA, automatica.getUsuari());
		assertEquals(automatica.getId(), retrocesDesat().getAccioId());
	}

	@Test
	void unPuntMarcatPerUnHandlerSAncoraAbansDeLOperacio() {
		AuditoriaAccio arrel = helper.desarAccio(log(AuditoriaAccioTipus.TASCA_COMPLETAR));
		assertTrue(helper.marcarPunt(expedient, "Abans d'enviar a signar"));

		confirmar();

		ArgumentCaptor<es.caib.helium.persistence.entity.RetrocesPunt> captor =
				ArgumentCaptor.forClass(es.caib.helium.persistence.entity.RetrocesPunt.class);
		verify(retrocesPuntRepository).save(captor.capture());
		es.caib.helium.persistence.entity.RetrocesPunt punt = captor.getValue();
		assertEquals("Abans d'enviar a signar", punt.getNom());
		assertEquals(arrel.getId(), punt.getAccioId());
		assertTrue(punt.isAbans());
		assertEquals(es.caib.helium.persistence.entity.RetrocesPunt.Origen.HANDLER, punt.getOrigen());
	}

	@Test
	void unPuntSenseCapCanviTambeObreLOperacio() {
		helper.obrirOperacio(expedient);
		helper.marcarPunt(expedient, "Punt");

		confirmar();

		verify(auditoriaAccioRepository).save(any());
		verify(retrocesPuntRepository).save(any());
	}

	@Test
	void sensCanvisNiOperacioNoSEscriuRes() {
		helper.obrirOperacio(expedient);

		confirmar();

		verify(auditoriaAccioRepository, never()).save(any());
		verify(retrocesOperacioRepository, never()).save(any());
	}

	@Test
	void completarUnaTascaDesaLaFotoDelMotor() {
		EstatMotorDto foto = new EstatMotorDto();
		EstatMotorDto.Instancia instancia = new EstatMotorDto.Instancia();
		instancia.setProcessInstanceId(PROCES_ID);
		instancia.getActivitats().add("revisar");
		foto.getInstancies().add(instancia);
		when(workflowEngineApi.getEstatMotor(PROCES_ID)).thenReturn(foto);

		helper.desarAccio(log(AuditoriaAccioTipus.TASCA_COMPLETAR));

		confirmar();

		RetrocesOperacio retroces = retrocesDesat();
		assertTrue(retroces.isTemporal());
		RetrocesDades dades = RetrocesHelper.descomprimir(retroces.getDades());
		assertNotNull(dades.getMotor());
		assertEquals(List.of("revisar"), dades.getMotor().getInstancies().get(0).getActivitats());
		assertTrue(dades.getDeltes().isEmpty());
	}

	@Test
	void unCanviDEstatCapturaLEstatILaPilaDEstatsAnteriors() {
		// Expedient per estats: el log s'escriu abans de canviar l'estat (ExpedientHelper.estatCanviar)
		expedient.getTipus().setTipus(ExpedientTipusTipusEnumDto.ESTAT);
		expedient.setEstat(estat(5L));
		expedient.setEstatsPrevis("3");
		AuditoriaAccio arrel = helper.desarAccio(log(AuditoriaAccioTipus.EXPEDIENT_ESTAT_CANVIAR));
		expedient.setEstat(estat(7L));
		expedient.setEstatsPrevis("3,5");

		confirmar();

		assertEquals("Expedient: estat, estatsPrevis", arrel.getResumCanvis());
		RetrocesDades dades = RetrocesHelper.descomprimir(retrocesDesat().getDades());
		assertEquals(2, dades.getDeltes().size());
		RetrocesDelta estat = dades.getDeltes().get(0);
		assertEquals(RetrocesDelta.Tipus.EXPEDIENT, estat.getT());
		assertEquals("estat", estat.getC());
		assertEquals("5", estat.getA());
		assertEquals(RetrocesHelper.hash("7"), estat.getH());
		RetrocesDelta previs = dades.getDeltes().get(1);
		assertEquals("estatsPrevis", previs.getC());
		assertEquals("3", previs.getA());
		assertEquals(RetrocesHelper.hash("3,5"), previs.getH());
	}

	private static Estat estat(Long id) {
		Estat estat = new Estat();
		estat.setId(id);
		return estat;
	}

	@Test
	void finalitzarLExpedientFaLOperacioBloquejant() {
		helper.desarAccio(log(AuditoriaAccioTipus.EXPEDIENT_FINALITZAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));
		expedient.setDataFi(new java.util.Date());

		confirmar();

		assertTrue(retrocesDesat().isBloquejant());
	}

	@Test
	void laFinalitzacioPerLEventDeFiDelProcesNoEsBloquejant() {
		helper.desarAccio(log(AuditoriaAccioTipus.TASCA_COMPLETAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", json("1"), json("2"));
		expedient.setDataFi(new java.util.Date());
		// El procés principal ha arribat al seu event de fi: el retrocés temporal el pot reactivar
		es.caib.helium.bpmn.engine.WProcessInstance principal = new es.caib.helium.bpmn.engine.WProcessInstance();
		principal.setEndTime(new java.util.Date());
		when(workflowEngineApi.getRootProcessInstance(PROCES_ID)).thenReturn(principal);

		confirmar();

		assertFalse(retrocesDesat().isBloquejant());
	}

	@Test
	void unValorMassaGranEsMarcaComNoRestaurable() {
		String gran = json("x".repeat(2000));
		helper.desarAccio(log(AuditoriaAccioTipus.PROCES_VARIABLE_MODIFICAR));
		helper.dadaModificada(expedient, PROCES_ID, null, "a", gran, json("petit"));

		confirmar();

		RetrocesDelta delta = RetrocesHelper.descomprimir(retrocesDesat().getDades()).getDeltes().get(0);
		assertTrue(delta.isNr());
		assertTrue(delta.isE());
		assertNull(delta.getA());
	}

	@Test
	void unIntentFallitQuedaALAuditoriaAmbElMissatge() {
		AuditoriaAccio arrel = log(AuditoriaAccioTipus.TASCA_COMPLETAR);
		helper.desarAccio(arrel);
		RetrocesHelper.marcarError(new IllegalStateException("Falten dades obligatòries"));

		for (TransactionSynchronization sincronitzacio : TransactionSynchronizationManager.getSynchronizations()) {
			sincronitzacio.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
		}

		ArgumentCaptor<AuditoriaAccio> logs = ArgumentCaptor.forClass(AuditoriaAccio.class);
		verify(auditoriaAccioRepository, org.mockito.Mockito.times(2)).save(logs.capture());
		AuditoriaAccio error = logs.getAllValues().get(1);
		assertEquals(AuditoriaAccio.AuditoriaAccioResultat.ERROR, error.getResultat());
		assertEquals("Falten dades obligatòries", error.getError());
		assertEquals(AuditoriaAccioTipus.TASCA_COMPLETAR, error.getAccioTipus());
		verify(retrocesOperacioRepository, never()).save(any());
	}

	@Test
	void laCompressioEsReversible() {
		RetrocesDades dades = new RetrocesDades();
		RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.DOCUMENT, PROCES_ID, null, "informe");
		delta.setA("33");
		delta.setE(true);
		delta.setD(34L);
		delta.setH(RetrocesHelper.hash("34"));
		dades.getDeltes().add(delta);
		dades.getOperacions().add(new RetrocesDades.OperacioAfectada(5L, RetrocesOperacio.Estat.DISPONIBLE, null));

		RetrocesDades llegides = RetrocesHelper.descomprimir(RetrocesHelper.comprimir(dades));

		RetrocesDelta llegit = llegides.getDeltes().get(0);
		assertEquals("33", llegit.getA());
		assertEquals(34L, llegit.getD());
		assertEquals(delta.getClau(), llegit.getClau());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, llegides.getOperacions().get(0).getEstatAnterior());
	}

	@Test
	void elResumDUnValorEsElSeuValorVisible() {
		assertEquals("hola", RetrocesHelper.resumValorDada(json("hola")));
		assertEquals("", RetrocesHelper.resumValorDada("null"));
		assertEquals("—", RetrocesHelper.resumValorDada(null));
	}

	private AuditoriaAccio log(AuditoriaAccioTipus tipus) {
		AuditoriaAccio log = new AuditoriaAccio(expedient, "usuari1", PROCES_ID, tipus);
		log.setProcessInstanceId(PROCES_ID);
		return log;
	}

	private static String json(String valor) {
		return "{\"v\":\"" + valor + "\",\"t\":\"s\"}";
	}

	private static void confirmar() {
		for (TransactionSynchronization sincronitzacio : TransactionSynchronizationManager.getSynchronizations()) {
			sincronitzacio.beforeCommit(false);
		}
	}

	private RetrocesOperacio retrocesDesat() {
		ArgumentCaptor<RetrocesOperacio> captor = ArgumentCaptor.forClass(RetrocesOperacio.class);
		verify(retrocesOperacioRepository).save(captor.capture());
		return captor.getValue();
	}

	@Test
	void elModeDeRetrocesDelsHandlersEsDeclaraALaClasse() {
		assertEquals(RetrocesCompensacio.Mode.COMPENSABLE, RetrocesHelper.modeHandler(es.caib.helium.logic.bpmn.PortasignaturesHandler.class));
		assertEquals(RetrocesCompensacio.Mode.NO_RETROCEDIBLE, RetrocesHelper.modeHandler(es.caib.helium.logic.bpmn.NotificacioAltaHandler.class));
		assertEquals(null, RetrocesHelper.modeHandler(es.caib.helium.logic.bpmn.ExpedientTitolModificarHandler.class));
		// Pinbal: l'anotació és a la classe abstracta i s'hereta
		assertEquals(null, RetrocesHelper.modeHandler(es.caib.helium.logic.bpmn.PinbalConsultaGenericaHandler.class));
		assertEquals(RetrocesCompensacio.Mode.DESCONEGUT, RetrocesHelper.modeHandler(HandlerSenseDeclaracio.class));
	}

	public static class HandlerSenseDeclaracio implements es.caib.helium.bpmn.handler.HeliumBpmnHandler {
		@Override
		public void execute(es.caib.helium.bpmn.api.HeliumApi heliumApi) {
		}
	}

}
