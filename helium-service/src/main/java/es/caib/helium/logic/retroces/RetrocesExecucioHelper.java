package es.caib.helium.logic.retroces;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Resource;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.handler.DadesRetroces;
import es.caib.helium.bpmn.handler.HeliumBpmnHandler;
import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;
import es.caib.helium.logic.bpmn.HeliumHandlerFactory;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.persistence.entity.Accio;
import es.caib.helium.persistence.repository.AccioRepository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreComparacioDto;
import es.caib.helium.commons.dto.RetrocesCanviDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.dto.FluxExpedientDto;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.commons.utils.ResumCanvis;
import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.logic.helper.AlertaHelper;
import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.ExpedientDadaHelper;
import es.caib.helium.logic.helper.ExpedientDocumentHelper;
import es.caib.helium.logic.helper.AuditoriaAccioHelper;
import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientDocument;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.RetrocesDocument;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.commons.dto.RetrocesDocumentDto;
import es.caib.helium.commons.dto.DocumentVersionsRetrocesDto;
import es.caib.helium.commons.dto.ArxiuDto;
import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.fitxers.PaquetsRetroces;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.EstatRepository;
import es.caib.helium.persistence.repository.ExpedientDocumentRepository;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;
import es.caib.helium.persistence.repository.UnitatOrganitzativaRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Previsualització i execució dels retrocessos.
 *
 * <ul>
 *   <li><b>Selectiu</b>: desfà els canvis d'una operació. Un valor només es restaura si encara és el que va deixar
 *   l'operació (es compara el hash); si no, és un conflicte i cal forçar-lo.</li>
 *   <li><b>Temporal</b> ("retrocedir fins aquí"): desfà l'operació i totes les posteriors, de la més recent a la més
 *   antiga, i torna el motor a la foto d'abans de l'operació. Les tasques recreades recuperen les dades i els
 *   documents de les de la foto.</li>
 *   <li><b>Refer</b>: desfà un retrocés (que és una operació més, amb els seus propis canvis i, si va moure el
 *   procés, la foto d'abans de moure'l).</li>
 * </ul>
 *
 * <p>En tots els modes, les variables i documents "No retrocedir valor" conserven el valor actual. El retrocés
 * s'executa en una sola transacció i és ell mateix una operació capturada (per això es pot refer).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class RetrocesExecucioHelper {

	private static final Set<AuditoriaAccioTipus> RETROCESSOS = EnumSet.of(
		AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR,
		AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES,
		AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_FLUX,
		AuditoriaAccioTipus.EXPEDIENT_REFER);
	private static final Set<RetrocesOperacio.Estat> APLICADES = EnumSet.of(
		RetrocesOperacio.Estat.DISPONIBLE,
		RetrocesOperacio.Estat.REFET,
		RetrocesOperacio.Estat.PARCIAL);

	@Resource
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Resource
	private es.caib.helium.commons.utils.MessageHelper messageHelper;
	@Resource
	private AuditoriaAccioRepository auditoriaAccioRepository;
	@Resource
	private ExpedientDocumentRepository expedientDocumentRepository;
	@Resource
	private DocumentStoreRepository documentStoreRepository;
	@Resource
	private EstatRepository estatRepository;
	@Resource
	private UnitatOrganitzativaRepository unitatOrganitzativaRepository;
	@Resource
	private AuditoriaAccioHelper auditoriaAccioHelper;
	@Resource
	private RetrocesHelper retrocesHelper;
	@Resource
	private RetrocesConfig config;
	@Resource
	private ExpedientDadaHelper expedientDadaHelper;
	@Resource
	private ExpedientDocumentHelper expedientDocumentHelper;
	@Resource
	private DocumentHelperV3 documentHelper;
	@Resource
	@Lazy
	private es.caib.helium.logic.helper.PluginHelper pluginHelper;
	@Resource
	private es.caib.helium.persistence.repository.RetrocesDocumentRepository retrocesDocumentRepository;
	@Resource
	private AlertaHelper alertaHelper;
	@Resource
	@Lazy
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	@Lazy
	private HeliumHandlerFactory heliumHandlerFactory;
	@Resource
	@Lazy
	private ExpedientHelper expedientHelper;
	@Resource
	private AccioRepository accioRepository;
	@Resource
	private PlatformTransactionManager transactionManager;
	@Resource
	@Lazy
	private AuditoriaArxiuHelper auditoriaArxiuHelper;
	@Resource
	private RetrocesEnCursHelper retrocesEnCursHelper;

	/** El que farà el retrocés, sense fer res. */
	public RetrocesPrevisualitzacioDto previsualitzar(
			Expedient expedient,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean administrador) {
		return calcularPla(expedient, accioId, mode, administrador).previsualitzacio;
	}

	/**
	 * Executa el retrocés.
	 *
	 * @param forcar restaura també els valors en conflicte i travessa les operacions bloquejants (aquestes només
	 *               amb permís d'administració).
	 */
	public void executar(
			Expedient expedient,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar,
			boolean administrador) {
		executar(expedient, accioId, mode, forcar, administrador, null);
	}

	/**
	 * Executa el retrocés amb la versió triada per a cada document de la secció «Documents» de la previsualització
	 * ({@link RetrocesDocumentDto}: {@link RetrocesDocumentDto#ACTUAL} o l'id de l'operació d'abans de la qual és la
	 * versió). Els documents que no hi són tenen la versió seleccionada per defecte.
	 */
	public void executar(
			Expedient expedient,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar,
			boolean administrador,
			Map<Long, String> versionsDocuments) {
		executarPla(expedient, calcularPla(expedient, accioId, mode, administrador), mode, forcar, administrador,
				versionsDocuments);
	}

	private void executarPla(
			Expedient expedient,
			Pla pla,
			RetrocesModeEnumDto mode,
			boolean forcar,
			boolean administrador,
			Map<Long, String> versionsDocuments) {
		RetrocesPrevisualitzacioDto previsualitzacio = pla.previsualitzacio;
		if (!previsualitzacio.isPossible()) {
			throw new ValidacioException(String.join(" ", previsualitzacio.getErrors()));
		}
		if (!previsualitzacio.getBloquejos().isEmpty() && !(forcar && administrador)) {
			throw new ValidacioException("Hi ha operacions amb efectes que no es poden desfer: "
					+ String.join(" ", previsualitzacio.getBloquejos())
					+ " Només un administrador ho pot forçar.");
		}
		if (previsualitzacio.getNumConflictes() > 0 && !forcar) {
			throw new ValidacioException("Hi ha " + previsualitzacio.getNumConflictes() + " valors que han canviat "
					+ "després de l'operació. Revisau-los i forçau el retrocés per sobreescriure'ls.");
		}
		// Marca "retrocés en curs" (transacció pròpia, visible als altres nodes): fins que acabi aquesta transacció
		// ningú no pot tramitar l'expedient ni començar-ne un altre retrocés
		retrocesEnCursHelper.marcar(expedient.getId(), RetrocesHelper.usuariActual());
		// 0. Efectes externs (saga): cada compensació desa el seu estat en una transacció pròpia, i així un reintent
		// no repeteix les que ja s'han fet. Si una falla, s'atura abans de tocar les dades.
		executarCompensacions(expedient, pla, forcar && administrador);

		AuditoriaAccioTipus tipus;
		switch (mode) {
			case TEMPORAL:
				tipus = AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES;
				break;
			case REFER:
				tipus = AuditoriaAccioTipus.EXPEDIENT_REFER;
				break;
			case FLUX:
				tipus = AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_FLUX;
				break;
			case PUNT:
				// Si mou el motor, com un retrocés temporal (en desa la foto per poder-lo refer)
				tipus = pla.motor != null
						? AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES
						: AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR;
				break;
			default:
				tipus = AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR;
		}
		// L'operació de retrocés: la primera fila d'auditoria de la transacció (amb la foto del motor si en pot moure)
		AuditoriaAccio accioRetroces = auditoriaAccioHelper.registrarAccio(
				expedient.getId(),
				tipus,
				pla.arrel != null ? pla.arrel.getId().toString() : null);
		accioRetroces.setDescripcio(pla.arrel != null ? descripcioOperacio(pla.arrel) : pla.descripcio);
		RetrocesDades extra = new RetrocesDades();

		// 1. Dades, documents i camps de l'expedient
		Map<Long, RetrocesDocumentDto> documents = new HashMap<>();
		for (RetrocesDocumentDto document : previsualitzacio.getDocuments()) {
			documents.put(document.getDocumentStoreId(), document);
		}
		for (CanviPla canvi : pla.canvis) {
			RetrocesDocumentDto document = canvi.delta.getT() == RetrocesDelta.Tipus.DOCUMENT_CONTINGUT
					? documents.get(Long.valueOf(canvi.delta.getC()))
					: null;
			if (document != null) {
				restaurarVersioTriada(expedient, canvi, document,
						versionsDocuments != null ? versionsDocuments.get(document.getDocumentStoreId()) : null);
				continue;
			}
			RetrocesCanviDto.Estat estat = canvi.dto.getEstat();
			if (estat == RetrocesCanviDto.Estat.RESTAURAR || (estat == RetrocesCanviDto.Estat.CONFLICTE && forcar)) {
				restaurar(expedient, canvi.delta);
			}
		}
		// 2. Motor
		if (pla.motor != null) {
			Map<String, String> tasquesNoves = workflowEngineApi.restaurarEstatMotor(expedient.getProcessInstanceId(), pla.motor);
			for (Map.Entry<String, String> tasca : tasquesNoves.entrySet()) {
				String processInstanceId = processDeTasca(pla.motor, tasca.getKey());
				expedientDadaHelper.copiarDadesTasca(expedient, processInstanceId, tasca.getKey(), tasca.getValue());
				expedientDocumentHelper.copiarDocumentsTasca(expedient, tasca.getKey(), tasca.getValue());
			}
			extra.setMouMotor(true);
			extra.setTasquesNoves(tasquesNoves);
			if (pla.reactivaProces) {
				// El procés principal torna a estar en curs: es desfà la finalització (l'arxiu és obert, s'ha comprovat)
				expedient.setDataFi(null);
			}
		}
		// 3. Estat de les operacions
		if (mode == RetrocesModeEnumDto.REFER) {
			for (RetrocesDades.OperacioAfectada afectada : pla.dadesArrel.getOperacions()) {
				RetrocesOperacio operacio = retrocesOperacioRepository.findById(afectada.getId()).orElse(null);
				if (operacio == null) {
					continue;
				}
				extra.getOperacions().add(new RetrocesDades.OperacioAfectada(
						operacio.getId(), operacio.getEstat(), operacio.getRetrocesAccioId()));
				operacio.setEstat(afectada.getEstatAnterior() == RetrocesOperacio.Estat.DISPONIBLE
						? RetrocesOperacio.Estat.REFET
						: afectada.getEstatAnterior());
				operacio.setRetrocesAccioId(afectada.getRetrocesAccioIdAnterior());
			}
		}
		for (RetrocesOperacio operacio : pla.operacions) {
			extra.getOperacions().add(new RetrocesDades.OperacioAfectada(
					operacio.getId(), operacio.getEstat(), operacio.getRetrocesAccioId()));
			operacio.setEstat(RetrocesOperacio.Estat.RETROCEDIT);
			operacio.setRetrocesAccioId(accioRetroces.getId());
		}
		retrocesHelper.setDadesRetroces(expedient, extra);
		avisar(expedient, mode, pla.arrel != null ? descripcioOperacio(pla.arrel) : pla.descripcio);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Tornar el flux a una tasca (modal Flux de la pestanya Registre)

	private static final String AVIS_FLUX = "Només es mou el flux: les dades, els documents i els efectes externs "
			+ "(handlers) de les operacions posteriors no es desfan.";

	/**
	 * Marca les tasques del recorregut on es pot tornar el flux: les ja tramitades (no cancel·lades) que tenen
	 * l'operació de tramitar-les amb la foto del motor ({@code retrocesAccioId}: retrocés temporal o mode
	 * {@link RetrocesModeEnumDto#FLUX}) o, si no en tenen (retrocés inactiu o purgat), quan el flux és simple
	 * ({@code tornarFlux}: una sola instància amb un sol flux, vegeu {@link #previsualitzarFlux}).
	 */
	public void marcarDestinsFlux(Expedient expedient, List<FluxExpedientDto.Proces> processos) {
		if (expedient.getProcessInstanceId() == null || processos.isEmpty()) {
			return;
		}
		Map<String, Long> operacionsTasca = operacionsTasca(expedient);
		Boolean simple = null;
		for (FluxExpedientDto.Proces proces : processos) {
			for (FluxExpedientDto.Activitat activitat : proces.getActivitats()) {
				if (!esDestiFlux(activitat)) {
					continue;
				}
				Long accioId = operacionsTasca.get(activitat.getTaskId());
				if (accioId != null) {
					activitat.setRetrocesAccioId(accioId);
				} else if (expedient.getProcessInstanceId().equals(proces.getProcessInstanceId())) {
					if (simple == null) {
						simple = expedient.getDataFi() == null && motiuFluxNoSimple(
								workflowEngineApi.getEstatMotor(expedient.getProcessInstanceId()),
								expedient.getProcessInstanceId()) == null;
					}
					activitat.setTornarFlux(simple);
				}
			}
		}
	}

	/**
	 * Previsualitza tornar el flux a la tasca tramitada {@code taskId} sense tocar dades. Si la tramitació té la foto
	 * del motor, és el mode {@link RetrocesModeEnumDto#FLUX} d'aquella operació. Si no (retrocés inactiu o purgat),
	 * només es pot si el flux és simple: la instància principal sense subprocessos en curs, amb un sol flux i sense
	 * multiinstàncies, i la tasca n'és; aquest flux es mou a la tasca, que es torna a crear amb l'assignació del
	 * disseny.
	 */
	public RetrocesPrevisualitzacioDto previsualitzarFlux(Expedient expedient, String taskId, boolean administrador) {
		return calcularPlaFlux(expedient, taskId, administrador).previsualitzacio;
	}

	/** Executa {@link #previsualitzarFlux}. */
	public void executarFlux(Expedient expedient, String taskId, boolean forcar, boolean administrador) {
		executarPla(expedient, calcularPlaFlux(expedient, taskId, administrador), RetrocesModeEnumDto.FLUX, forcar,
				administrador, null);
	}

	private Pla calcularPlaFlux(Expedient expedient, String taskId, boolean administrador) {
		Long accioId = expedient.getProcessInstanceId() != null ? operacionsTasca(expedient).get(taskId) : null;
		Pla pla;
		if (accioId != null) {
			pla = calcularPla(expedient, accioId, RetrocesModeEnumDto.FLUX, administrador);
		} else {
			pla = new Pla();
			pla.previsualitzacio = new RetrocesPrevisualitzacioDto();
			calcularFluxSenseFoto(expedient, taskId, pla);
		}
		RetrocesPrevisualitzacioDto prev = pla.previsualitzacio;
		prev.setExpedientId(expedient.getId());
		prev.setMode(RetrocesModeEnumDto.FLUX);
		prev.setTaskId(taskId);
		prev.setPotForcar(administrador);
		return pla;
	}

	private void calcularFluxSenseFoto(Expedient expedient, String taskId, Pla pla) {
		RetrocesPrevisualitzacioDto prev = pla.previsualitzacio;
		if (expedient.getTipus().getTipus() != ExpedientTipusTipusEnumDto.FLOW || expedient.getProcessInstanceId() == null) {
			prev.getErrors().add("L'expedient no té flux.");
			return;
		}
		if (expedient.getDataFi() != null) {
			prev.getErrors().add("L'expedient està finalitzat i la tramitació de la tasca no té la foto del motor: no "
					+ "es pot reactivar el procés.");
			return;
		}
		String rootId = expedient.getProcessInstanceId();
		FluxExpedientDto.Activitat desti = null;
		for (FluxExpedientDto.Proces proces : workflowEngineApi.getRecorregut(rootId)) {
			for (FluxExpedientDto.Activitat activitat : proces.getActivitats()) {
				if (taskId.equals(activitat.getTaskId()) && esDestiFlux(activitat)
						&& rootId.equals(proces.getProcessInstanceId())) {
					desti = activitat;
				}
			}
		}
		if (desti == null) {
			prev.getErrors().add("La tasca no és una tasca tramitada del procés principal de l'expedient.");
			return;
		}
		EstatMotorDto actual = workflowEngineApi.getEstatMotor(rootId);
		String motiu = motiuFluxNoSimple(actual, rootId);
		if (motiu != null) {
			prev.getErrors().add(motiu + " La tramitació de la tasca no té la foto del motor (el retrocés no era actiu o "
					+ "s'ha purgat), i sense foto només es pot moure un flux únic.");
			return;
		}
		EstatMotorDto.Instancia instancia = actual.getInstancies().get(0);
		EstatMotorDto.Instancia nova = new EstatMotorDto.Instancia();
		nova.setProcessInstanceId(instancia.getProcessInstanceId());
		nova.setProcessDefinitionId(instancia.getProcessDefinitionId());
		nova.setSuspesa(instancia.isSuspesa());
		nova.getActivitats().add(desti.getActivityId());
		nova.getExecucions().addAll(instancia.getExecucions());
		// Sense tasques a la foto: la tasca nova té l'assignació del disseny (no se'n coneixen els candidats d'abans)
		EstatMotorDto foto = new EstatMotorDto();
		foto.setVersio(actual.getVersio());
		foto.getInstancies().add(nova);
		pla.motor = foto;
		pla.descripcio = desti.getNom() != null ? desti.getNom() : desti.getActivityId();
		prev.getErrors().addAll(workflowEngineApi.comprovarRestauracioEstatMotor(rootId, foto));
		prev.setMotorActual(descripcioMotor(actual, null));
		prev.setMotorDesti(descripcioMotor(foto, actual));
		prev.getAvisos().add(AVIS_FLUX);
		prev.getAvisos().add("La tramitació de la tasca no té la foto del motor: la tasca es tornarà a crear amb "
				+ "l'assignació del disseny i les dades actuals de l'expedient.");
	}

	/** Per què el flux no es pot moure sense foto, o null si és simple. */
	private static String motiuFluxNoSimple(EstatMotorDto actual, String rootId) {
		if (actual == null || actual.getInstancies().isEmpty()) {
			return "El procés de l'expedient no està en curs.";
		}
		if (actual.getInstancies().size() > 1) {
			return "Hi ha subprocessos en curs.";
		}
		EstatMotorDto.Instancia instancia = actual.getInstancies().get(0);
		if (!rootId.equals(instancia.getProcessInstanceId())) {
			return "El procés principal no està en curs.";
		}
		if (instancia.getActivitats().size() != 1 || !instancia.getMultiinstancies().isEmpty()) {
			return "El procés té diversos fluxos en curs.";
		}
		return null;
	}

	private static boolean esDestiFlux(FluxExpedientDto.Activitat activitat) {
		return "userTask".equals(activitat.getActivityType())
				&& activitat.getTaskId() != null
				&& activitat.getFi() != null
				&& !activitat.isCancelada();
	}

	/** Tasca tramitada → operació aplicada que la va tramitar i en té la foto del motor. */
	private Map<String, Long> operacionsTasca(Expedient expedient) {
		Map<String, Long> resultat = new HashMap<>();
		if (!config.isActiu(expedient.getTipus())) {
			return resultat;
		}
		List<Long> accioIds = retrocesOperacioRepository.findByExpedientIdPerData(expedient.getId()).stream()
				.filter(o -> o.isTemporal() && APLICADES.contains(o.getEstat()))
				.map(RetrocesOperacio::getAccioId)
				.collect(Collectors.toList());
		if (accioIds.isEmpty()) {
			return resultat;
		}
		for (AuditoriaAccio log : auditoriaAccioRepository.findAllById(accioIds)) {
			if (log.getAccioTipus() == AuditoriaAccioTipus.TASCA_COMPLETAR && log.getTargetId() != null) {
				resultat.put(log.getTargetId(), log.getId());
			}
		}
		return resultat;
	}

	// ---------------------------------------------------------------------------------------------------------------

	private Pla calcularPla(Expedient expedient, Long accioId, RetrocesModeEnumDto mode, boolean administrador) {
		Pla pla = new Pla();
		RetrocesPrevisualitzacioDto prev = new RetrocesPrevisualitzacioDto();
		pla.previsualitzacio = prev;
		prev.setExpedientId(expedient.getId());
		prev.setAccioId(accioId);
		prev.setMode(mode);
		prev.setPotForcar(administrador);
		AuditoriaAccio arrel = auditoriaAccioRepository.findById(accioId).orElse(null);
		if (arrel == null || arrel.getExpedient() == null || !expedient.getId().equals(arrel.getExpedient().getId())) {
			prev.getErrors().add("L'operació no és d'aquest expedient.");
			return pla;
		}
		pla.arrel = arrel;
		if (arrel.getOperacioPareId() != null) {
			prev.getErrors().add("Aquesta acció forma part d'una altra operació: s'ha de retrocedir l'operació sencera.");
			return pla;
		}
		if (!config.isActiu(expedient.getTipus())) {
			prev.getErrors().add(config.motiuInactiu(expedient.getTipus()));
			return pla;
		}
		RetrocesOperacio retroces = retrocesOperacioRepository.findByAccioId(accioId);
		if (retroces == null) {
			prev.getErrors().add("Aquesta operació no té informació de retrocés: no va modificar res, el retrocés "
					+ "no era actiu o ja s'ha purgat.");
			return pla;
		}
		if (expedient.getDataFi() != null) {
			comprovarFinalitzacio(expedient, mode, pla);
		}
		pla.dadesArrel = dades(retroces, prev.getErrors());
		if (pla.dadesArrel == null) {
			pla.dadesArrel = new RetrocesDades();
			return pla;
		}
		boolean esRetroces = RETROCESSOS.contains(arrel.getAccioTipus());
		switch (mode) {
			case SELECTIU:
				if (esRetroces) {
					prev.getErrors().add("Un retrocés no es desfà amb un altre retrocés: feu servir l'opció de refer.");
				}
				if (!APLICADES.contains(retroces.getEstat())) {
					prev.getErrors().add("Aquesta operació ja està retrocedida.");
				}
				// Desfer-la només amb les dades deixaria el procés endavant i l'operació marcada com a retrocedida
				if (retroces.isTemporal() && pla.dadesArrel.getMotor() != null) {
					prev.getErrors().add("Aquesta operació va tramitar una tasca: feu servir «Retrocedir fins aquí» "
							+ "per tornar el procés enrere.");
				}
				pla.operacions.add(retroces);
				break;
			case TEMPORAL:
				if (!retroces.isTemporal() || pla.dadesArrel.getMotor() == null) {
					prev.getErrors().add("Només es pot retrocedir fins a la tramitació d'una tasca.");
				}
				if (!APLICADES.contains(retroces.getEstat())) {
					prev.getErrors().add("Aquesta operació ja està retrocedida.");
				}
				pla.operacions.addAll(retrocesOperacioRepository.findPosteriors(
						expedient.getId(),
						retroces.getData(),
						retroces.getId()));
				pla.motor = pla.dadesArrel.getMotor();
				break;
			case FLUX:
				// Només el motor: les operacions posteriors continuen aplicades (no se'n desfà cap dada ni efecte extern)
				if (!retroces.isTemporal() || pla.dadesArrel.getMotor() == null) {
					prev.getErrors().add("Només es pot tornar el flux a una tasca tramitada.");
				}
				if (!APLICADES.contains(retroces.getEstat())) {
					prev.getErrors().add("Aquesta operació ja està retrocedida.");
				}
				pla.motor = pla.dadesArrel.getMotor();
				prev.getAvisos().add(AVIS_FLUX);
				break;
			case PUNT:
				// Totes les operacions des d'aquesta, per ordre (també les ja retrocedides i els retrocessos: els seus
				// deltes desfets de la més recent a la més antiga deixen l'estat que hi havia abans d'aquesta)
				pla.operacions.addAll(retrocesOperacioRepository.findPosteriors(
						expedient.getId(),
						retroces.getData(),
						retroces.getId()));
				// El motor: la foto (estat d'abans) de la primera operació que en té
				for (int i = pla.operacions.size() - 1; i >= 0 && pla.motor == null; i--) {
					RetrocesOperacio operacio = pla.operacions.get(i);
					RetrocesDades dades = operacio == retroces || operacio.getId().equals(retroces.getId())
							? pla.dadesArrel
							: dades(operacio, prev.getErrors());
					pla.motor = dades != null ? dades.getMotor() : null;
				}
				if (pla.reactivaProces && pla.motor == null) {
					prev.getErrors().add("El procés de l'expedient ha finalitzat i cap de les operacions posteriors al "
							+ "punt no té la foto del motor per reactivar-lo.");
				}
				break;
			case REFER:
				if (!esRetroces) {
					prev.getErrors().add("Només es poden refer els retrocessos.");
				}
				if (retroces.getEstat() != RetrocesOperacio.Estat.DISPONIBLE && retroces.getEstat() != RetrocesOperacio.Estat.REFET) {
					prev.getErrors().add("Aquest retrocés ja s'ha desfet.");
				}
				if (pla.dadesArrel.isMouMotor()) {
					pla.motor = pla.dadesArrel.getMotor();
					if (pla.motor == null) {
						// Abans del retrocés el procés principal havia finalitzat: el motor no el pot tornar a acabar
						prev.getErrors().add("Aquest retrocés va reactivar el procés de l'expedient, que havia finalitzat: "
								+ "no es pot refer, perquè el motor no pot tornar a finalitzar el procés. Cal tramitar-lo "
								+ "de nou.");
					}
					if (retrocesOperacioRepository.countTemporalsPosteriors(expedient.getId(), retroces.getData(), APLICADES) > 0) {
						prev.getErrors().add("Després del retrocés s'han tramitat tasques: retrocediu-les primer.");
					}
				}
				pla.operacions.add(retroces);
				break;
			default:
				break;
		}
		if (!administrador) {
			comprovarLimits(expedient, retroces, prev);
		}
		// Operacions afectades, bloquejos, efectes externs i avisos
		Map<Long, AuditoriaAccio> logs = new HashMap<>();
		for (AuditoriaAccio log : auditoriaAccioRepository.findAllById(
				pla.operacions.stream().map(RetrocesOperacio::getAccioId).collect(Collectors.toList()))) {
			logs.put(log.getId(), log);
		}
		for (RetrocesOperacio operacio : pla.operacions) {
			RetrocesDades dades = operacio == retroces ? pla.dadesArrel : dades(operacio, prev.getErrors());
			if (dades == null) {
				dades = new RetrocesDades();
			}
			pla.dadesOperacions.put(operacio.getId(), dades);
			AuditoriaAccio log = logs.get(operacio.getAccioId());
			String descripcio = log != null ? descripcioOperacio(log) : String.valueOf(operacio.getAccioId());
			if (log != null) {
				prev.getOperacions().add(toDto(log, operacio));
			}
			List<String> noRetrocedibles = new ArrayList<>();
			List<RetrocesCompensacio> compensacions = new ArrayList<>(dades.getCompensacions());
			Collections.reverse(compensacions);
			for (RetrocesCompensacio compensacio : compensacions) {
				switch (compensacio.getMode()) {
					case COMPENSABLE:
						pla.compensacions.add(new CompensacioPla(operacio, compensacio));
						prev.setCompensacionsAmbError(prev.isCompensacionsAmbError()
								|| compensacio.getEstat() == RetrocesCompensacio.Estat.ERROR);
						prev.setCompensacionsAmbError(prev.isCompensacionsAmbError()
								|| compensacio.getEstat() == RetrocesCompensacio.Estat.ERROR);
						prev.getCompensacions().add(compensacio.descripcio() + " — " + textEstat(compensacio));
						break;
					case NO_RETROCEDIBLE:
						noRetrocedibles.add(compensacio.descripcio());
						break;
					default:
						prev.getAvisos().add(compensacio.descripcio() + ", a l'operació " + descripcio
								+ ", no declara si té efectes externs: si en té, el retrocés no els desfà.");
						break;
				}
			}
			if (operacio.isBloquejant()) {
				prev.getBloquejos().add("L'operació " + descripcio + " té efectes que no es poden desfer"
						+ (noRetrocedibles.isEmpty()
								? " (p. ex. finalitzar l'expedient)."
								: ": " + String.join(", ", noRetrocedibles) + "."));
			}
		}
		if (mode == RetrocesModeEnumDto.REFER) {
			// Refer no torna a fer els efectes externs que el retrocés va desfer
			List<String> desfets = new ArrayList<>();
			for (RetrocesDades.OperacioAfectada afectada : pla.dadesArrel.getOperacions()) {
				retrocesOperacioRepository.findById(afectada.getId()).ifPresent(operacio -> {
					RetrocesDades dadesAfectada = dades(operacio, prev.getAvisos());
					for (RetrocesCompensacio compensacio : dadesAfectada != null ? dadesAfectada.getCompensacions() : List.<RetrocesCompensacio>of()) {
						if (compensacio.getEstat() == RetrocesCompensacio.Estat.EXECUTADA) {
							desfets.add(compensacio.descripcio());
						}
					}
				});
			}
			if (!desfets.isEmpty()) {
				prev.getAvisos().add("El retrocés va desfer efectes externs que refer no torna a fer: "
						+ String.join(", ", desfets) + ". Caldrà repetir-los manualment.");
			}
		}
		// Canvis: per a cada element, el valor de l'operació més antiga (s'apliquen de la més recent a la més antiga)
		Map<String, CanviPla> canvis = new LinkedHashMap<>();
		for (RetrocesOperacio operacio : pla.operacions) {
			RetrocesDades dades = pla.dadesOperacions.get(operacio.getId());
			for (RetrocesDelta delta : dades.getDeltes()) {
				CanviPla canvi = new CanviPla();
				canvi.delta = delta;
				canvi.accioId = operacio.getAccioId();
				canvis.put(delta.getClau(), canvi);
			}
		}
		Map<String, Set<String>> ignorats = new HashMap<>();
		boolean ambConflictes = mode != RetrocesModeEnumDto.TEMPORAL && mode != RetrocesModeEnumDto.PUNT;
		for (CanviPla canvi : canvis.values()) {
			canvi.dto = previsualitzarCanvi(expedient, canvi.delta, ambConflictes, ignorats);
			prev.getCanvis().add(canvi.dto);
			pla.canvis.add(canvi);
			if (canvi.delta.getT() == RetrocesDelta.Tipus.DOCUMENT_CONTINGUT
					&& canvi.dto.getEstat() != RetrocesCanviDto.Estat.MANTINGUT) {
				RetrocesDocumentDto document = documentAmbVersions(canvi);
				if (document != null) {
					prev.getDocuments().add(document);
				}
			}
		}
		// Motor
		if (pla.motor != null) {
			prev.getErrors().addAll(workflowEngineApi.comprovarRestauracioEstatMotor(expedient.getProcessInstanceId(), pla.motor));
			EstatMotorDto actual = workflowEngineApi.getEstatMotor(expedient.getProcessInstanceId());
			prev.setMotorActual(descripcioMotor(actual, null));
			// Si el procés principal ha finalitzat, totes les instàncies de la foto es reactiven
			prev.setMotorDesti(descripcioMotor(pla.motor, actual != null ? actual : new EstatMotorDto()));
		}
		return pla;
	}

	/**
	 * Expedient finalitzat. Si el procés principal ha arribat al seu event de fi, el retrocés temporal el reactiva i
	 * desfà la finalització, sempre que l'expedient no estigui tancat a l'Arxiu. Si s'ha finalitzat manualment (les
	 * instàncies estan suspeses, no acabades), cal desfinalitzar-lo primer.
	 */
	private void comprovarFinalitzacio(Expedient expedient, RetrocesModeEnumDto mode, Pla pla) {
		RetrocesPrevisualitzacioDto prev = pla.previsualitzacio;
		WProcessInstance principal = expedient.getProcessInstanceId() != null
				? workflowEngineApi.getRootProcessInstance(expedient.getProcessInstanceId())
				: null;
		if (principal == null || principal.getEndTime() == null) {
			prev.getErrors().add("L'expedient està finalitzat: cal desfinalitzar-lo abans de retrocedir.");
			return;
		}
		if (mode == RetrocesModeEnumDto.SELECTIU) {
			prev.getErrors().add("El procés de l'expedient ha finalitzat: només es pot reactivar retrocedint fins a la "
					+ "tramitació d'una tasca («Retrocedir fins aquí»).");
			return;
		}
		String estatArxiu;
		try {
			estatArxiu = expedientHelper.estatArxiuNoObert(expedient);
		} catch (Exception ex) {
			prev.getErrors().add("No s'ha pogut consultar l'estat de l'expedient a l'Arxiu: " + ex.getMessage());
			return;
		}
		if (estatArxiu != null) {
			prev.getErrors().add("L'expedient està tancat a l'Arxiu (" + estatArxiu + "): no es pot reactivar el procés.");
			return;
		}
		pla.reactivaProces = true;
		prev.getAvisos().add("El procés de l'expedient ha finalitzat: el retrocés el reactivarà i desfarà la "
				+ "finalització de l'expedient. Els terminis que es van cancel·lar en finalitzar no es reprenen.");
	}

	private void comprovarLimits(Expedient expedient, RetrocesOperacio retroces, RetrocesPrevisualitzacioDto prev) {
		int dies = config.getLimitDies(expedient.getTipus());
		if (dies > 0) {
			Calendar limit = Calendar.getInstance();
			limit.add(Calendar.DAY_OF_MONTH, -dies);
			if (retroces.getData().before(limit.getTime())) {
				prev.getErrors().add("Només un administrador pot retrocedir operacions de fa més de " + dies + " dies.");
			}
		}
		int maxim = config.getLimitOperacions(expedient.getTipus());
		if (maxim > 0) {
			int posteriors = retrocesOperacioRepository.findPosteriors(
					expedient.getId(),
					retroces.getData(),
					retroces.getId()).size();
			if (posteriors > maxim) {
				prev.getErrors().add("Només un administrador pot retrocedir més enllà de les darreres " + maxim
						+ " operacions.");
			}
		}
	}

	private RetrocesCanviDto previsualitzarCanvi(
			Expedient expedient,
			RetrocesDelta delta,
			boolean ambConflictes,
			Map<String, Set<String>> ignorats) {
		RetrocesCanviDto dto = new RetrocesCanviDto();
		dto.setCodi(delta.getC());
		dto.setAmbit(ambit(expedient, delta));
		String actual = valorActual(expedient, delta);
		switch (delta.getT()) {
			case DADA:
				dto.setTipus(RetrocesCanviDto.Tipus.DADA);
				dto.setValorActual(RetrocesHelper.resumValorDada(actual));
				dto.setValorRestaurat(delta.isNr() ? null : RetrocesHelper.resumValorDada(delta.getA()));
				if (retrocesHelper.ignorat(expedient, delta.getC(), delta.getP(), false, ignorats)) {
					dto.setEstat(RetrocesCanviDto.Estat.MANTINGUT);
					return dto;
				}
				break;
			case DOCUMENT:
				dto.setTipus(RetrocesCanviDto.Tipus.DOCUMENT);
				dto.setValorActual(nomDocument(actual));
				dto.setValorRestaurat(nomDocument(delta.getA()));
				if (retrocesHelper.ignorat(expedient, delta.getC(), delta.getP(), true, ignorats)) {
					dto.setEstat(RetrocesCanviDto.Estat.MANTINGUT);
					return dto;
				}
				if (delta.isNr()) {
					dto.setEstat(RetrocesCanviDto.Estat.NO_RESTAURABLE);
					dto.setMotiu("El document era massa gran per conservar-lo en esborrar-lo.");
					return dto;
				}
				if (delta.getA() != null && !documentStoreRepository.existsById(Long.valueOf(delta.getA()))) {
					dto.setEstat(RetrocesCanviDto.Estat.NO_RESTAURABLE);
					dto.setMotiu("El document anterior ja no existeix.");
					return dto;
				}
				break;
			case DOCUMENT_CONTINGUT:
				dto.setTipus(RetrocesCanviDto.Tipus.DOCUMENT);
				DocumentStore documentStore = documentStoreRepository.findById(Long.valueOf(delta.getC())).orElse(null);
				if (documentStore != null) {
					dto.setCodi(documentStore.getCodi());
					dto.setValorActual(documentStore.getArxiuNom() + " (" + data(documentStore.getDataModificacio()) + ")");
					if (retrocesHelper.ignorat(expedient, documentStore.getCodi(), documentStore.getProcessInstanceId(), true, ignorats)) {
						dto.setEstat(RetrocesCanviDto.Estat.MANTINGUT);
						return dto;
					}
				}
				if (!delta.isNr()) {
					Map<String, Object> metadades = metadades(delta.getA());
					Object modificacio = metadades.get("dataModificacio");
					dto.setValorRestaurat(metadades.get("arxiuNom") + (modificacio instanceof Number
							? " (" + data(new Date(((Number) modificacio).longValue())) + ")"
							: ""));
				}
				if (documentStore == null) {
					dto.setEstat(RetrocesCanviDto.Estat.NO_RESTAURABLE);
					dto.setMotiu("El document ja no existeix.");
					return dto;
				}
				break;
			case EXPEDIENT:
				dto.setTipus(RetrocesCanviDto.Tipus.EXPEDIENT);
				dto.setValorActual(valorCampExpedient(delta.getC(), actual));
				dto.setValorRestaurat(valorCampExpedient(delta.getC(), delta.getA()));
				break;
			default:
				break;
		}
		if (delta.isNr()) {
			dto.setEstat(RetrocesCanviDto.Estat.NO_RESTAURABLE);
			dto.setMotiu(delta.getT() == RetrocesDelta.Tipus.DADA
					? "El valor anterior era massa gran per desar-lo."
					: "El contingut anterior no es va desar (és a l'Arxiu o és massa gran).");
			return dto;
		}
		if (ambConflictes && !Objects.equals(RetrocesHelper.hash(actual), delta.getH())) {
			dto.setEstat(RetrocesCanviDto.Estat.CONFLICTE);
			dto.setMotiu("El valor ha canviat després de l'operació.");
			return dto;
		}
		dto.setEstat(RetrocesCanviDto.Estat.RESTAURAR);
		return dto;
	}

	/** Valor actual de l'element en el mateix format que els deltes. */
	private String valorActual(Expedient expedient, RetrocesDelta delta) {
		switch (delta.getT()) {
			case DADA:
				return expedientDadaHelper.getDadaJson(expedient, delta.getP(), delta.getK(), delta.getC());
			case DOCUMENT:
				ExpedientDocument enllac = expedientDocumentRepository.findByCodi(
						delta.getC(), expedient.getId(), delta.getP(), delta.getK());
				return enllac != null ? enllac.getDocumentStore().getId().toString() : null;
			case DOCUMENT_CONTINGUT:
				return documentStoreRepository.findById(Long.valueOf(delta.getC()))
						.map(RetrocesHelper::empremtaDocument)
						.orElse(null);
			case EXPEDIENT:
				return RetrocesHelper.campsExpedient(expedient).get(delta.getC());
			default:
				return null;
		}
	}

	private void restaurar(Expedient expedient, RetrocesDelta delta) {
		switch (delta.getT()) {
			case DADA:
				expedientDadaHelper.restaurarDadaJson(
						expedient,
						delta.getP(),
						delta.getK(),
						delta.getC(),
						delta.isE() ? (delta.getA() != null ? delta.getA() : "null") : null);
				break;
			case DOCUMENT:
				DocumentStore anterior = delta.getA() != null
						? documentStoreRepository.findById(Long.valueOf(delta.getA())).orElse(null)
						: null;
				expedientDocumentHelper.restaurarEnllac(expedient, delta.getP(), delta.getK(), delta.getC(), anterior);
				break;
			case DOCUMENT_CONTINGUT:
				documentStoreRepository.findById(Long.valueOf(delta.getC())).ifPresent(documentStore ->
						documentHelper.restaurarDocument(expedient, documentStore, metadades(delta.getA())));
				break;
			case EXPEDIENT:
				restaurarCampExpedient(expedient, delta.getC(), delta.getA());
				break;
			default:
				break;
		}
	}

	/**
	 * Document de la secció «Documents» de la previsualització: versions que es poden triar (l'actual i les
	 * conservades), amb la del punt de destí seleccionada. Null si no s'hi ha de mostrar: el document ja no existeix
	 * o se'n va treure el contingut en esborrar-lo (es restaura sempre amb l'enllaç).
	 */
	private RetrocesDocumentDto documentAmbVersions(CanviPla canvi) {
		DocumentStore documentStore = documentStoreRepository.findById(Long.valueOf(canvi.delta.getC())).orElse(null);
		if (documentStore == null || senseContingut(documentStore)) {
			return null;
		}
		RetrocesDocumentDto document = new RetrocesDocumentDto();
		document.setDocumentStoreId(documentStore.getId());
		document.setCodi(documentStore.getCodi());
		document.setActual(documentStore.getArxiuNom() + " (" + data(documentStore.getDataModificacio()) + ")");
		document.getOpcions().add(new RetrocesDocumentDto.Opcio(RetrocesDocumentDto.ACTUAL, "Deixar la versió actual"));
		String motiu = retrocesHelper.motiuDocumentNoRestaurable(documentStore);
		if (motiu != null) {
			document.setMotiu(motiu + " No es pot tornar a una versió anterior: el contingut ja s'ha fet servir fora de Helium.");
			document.setSeleccionada(RetrocesDocumentDto.ACTUAL);
			canvi.dto.setEstat(RetrocesCanviDto.Estat.NO_RESTAURABLE);
			canvi.dto.setMotiu(motiu);
			return document;
		}
		String perDefecte = RetrocesDocumentDto.ACTUAL;
		for (RetrocesDocument versio : retrocesDocumentRepository.findByDocumentStoreIdOrderByDataDesc(documentStore.getId())) {
			String valor = versio.getAccioId().toString();
			document.getOpcions().add(new RetrocesDocumentDto.Opcio(valor, descripcioVersio(versio)));
			if (versio.getAccioId().equals(canvi.accioId)) {
				perDefecte = valor;
			}
		}
		document.setSeleccionada(perDefecte);
		if (canvi.delta.getV() != null && documentStore.getArxiuUuid() != null) {
			document.setAvis(avisVersioArxiu(documentStore, canvi.delta.getV()));
		}
		if (canvi.dto.getEstat() == RetrocesCanviDto.Estat.CONFLICTE) {
			// L'usuari tria explícitament la versió: no és un conflicte que s'hagi de forçar
			canvi.dto.setEstat(RetrocesCanviDto.Estat.RESTAURAR);
			canvi.dto.setMotiu("Ha canviat després de l'operació: es restaura la versió triada a «Documents».");
			document.setAvis((document.getAvis() != null ? document.getAvis() + " " : "")
					+ "El document ha canviat després de l'operació.");
		}
		return document;
	}

	/** Contingut tret de la base de dades en esborrar-lo (retrocés al sistema de fitxers): ni Arxiu ni contingut. */
	private static boolean senseContingut(DocumentStore documentStore) {
		return (documentStore.getArxiuUuid() == null || documentStore.getArxiuUuid().isEmpty())
				&& documentStore.getFitxer() == null
				&& documentStore.getArxiuContingut() == null;
	}

	/** "Abans de <acció> (data, usuari) · nom [Arxiu, versió v]". */
	String descripcioVersio(RetrocesDocument versio) {
		AuditoriaAccio log = auditoriaAccioRepository.findById(versio.getAccioId()).orElse(null);
		return "Abans de: " + (log != null ? nomAccio(log) + " (" + data(versio.getData()) + ", " + log.getUsuari() + ")"
						: data(versio.getData()))
				+ " · " + versio.getArxiuNom()
				+ (versio.getOrigen() == RetrocesDocument.Origen.ARXIU ? " [Arxiu, versió " + versio.getArxiuVersio() + "]" : "");
	}

	/** Avís si la versió actual de l'Arxiu no és la que va deixar Helium (modificat fora de Helium). */
	private String avisVersioArxiu(DocumentStore documentStore, String versioDeixada) {
		try {
			es.caib.pluginsib.arxiu.api.Document actual = pluginHelper.arxiuDocumentInfo(
					documentStore.getArxiuUuid(), null, false, false);
			if (actual != null && actual.getVersio() != null && !actual.getVersio().equals(versioDeixada)) {
				return "El document s'ha modificat a l'Arxiu fora de Helium (versió actual " + actual.getVersio()
						+ ", Helium va deixar la " + versioDeixada + ").";
			}
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut consultar la versió del document {} a l'Arxiu: {}", documentStore.getId(), ex.getMessage());
		}
		return null;
	}

	/**
	 * Restaura la versió triada d'un document: la del delta del pla (la del punt de destí), una altra versió
	 * conservada (l'estat d'abans d'una altra operació) o cap ({@link RetrocesDocumentDto#ACTUAL}).
	 */
	private void restaurarVersioTriada(Expedient expedient, CanviPla canvi, RetrocesDocumentDto document, String triada) {
		String valor = triada != null ? triada : document.getSeleccionada();
		if (document.getMotiu() != null || RetrocesDocumentDto.ACTUAL.equals(valor)) {
			return;
		}
		if (document.getOpcions().stream().noneMatch(o -> o.getValor().equals(valor))) {
			throw new ValidacioException("La versió triada per al document " + document.getCodi() + " no és vàlida.");
		}
		if (valor.equals(String.valueOf(canvi.accioId))) {
			restaurar(expedient, canvi.delta);
			return;
		}
		RetrocesDelta delta = deltaVersio(Long.valueOf(valor), document.getDocumentStoreId());
		restaurar(expedient, delta);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Versions d'un document (pestanya Documents)

	/** Versions conservades del document, de la més recent a la més antiga, i si es poden restaurar. */
	public DocumentVersionsRetrocesDto versionsDocument(Expedient expedient, DocumentStore documentStore) {
		DocumentVersionsRetrocesDto versions = new DocumentVersionsRetrocesDto();
		versions.setDocumentStoreId(documentStore.getId());
		versions.setCodi(documentStore.getCodi());
		versions.setActual(documentStore.getArxiuNom() + " (" + data(documentStore.getDataModificacio()) + ")");
		for (RetrocesDocument versio : versionsDelDocument(expedient, documentStore)) {
			DocumentVersionsRetrocesDto.Versio dto = new DocumentVersionsRetrocesDto.Versio();
			dto.setAccioId(versio.getAccioId());
			dto.setData(versio.getData());
			dto.setArxiuNom(versio.getArxiuNom());
			dto.setArxiuVersio(versio.getArxiuVersio());
			auditoriaAccioRepository.findById(versio.getAccioId()).ifPresent(log -> {
				dto.setUsuari(log.getUsuari());
				dto.setOperacio(nomAccio(log));
			});
			versions.getVersions().add(dto);
		}
		versions.setMotiu(motiuNoRestaurarVersio(expedient, documentStore));
		return versions;
	}

	/** Contingut d'una versió conservada (descarregar-la). */
	public ArxiuDto contingutVersio(Expedient expedient, DocumentStore documentStore, Long accioId) {
		comprovarVersio(expedient, documentStore, accioId);
		RetrocesDelta delta = deltaVersio(accioId, documentStore.getId());
		return documentHelper.contingutVersio(documentStore, metadades(delta.getA()));
	}

	/**
	 * Torna el document a una versió conservada. És una operació més de l'expedient
	 * ({@code PROCES_DOCUMENT_VERSIO_RESTAURAR}): desa la versió que substitueix, per això es pot tornar a la nova
	 * restaurant-la o desfent l'operació.
	 */
	public void restaurarVersio(Expedient expedient, DocumentStore documentStore, Long accioId) {
		String motiu = motiuNoRestaurarVersio(expedient, documentStore);
		if (motiu != null) {
			throw new ValidacioException(motiu);
		}
		comprovarVersio(expedient, documentStore, accioId);
		RetrocesDelta delta = deltaVersio(accioId, documentStore.getId());
		AuditoriaAccio log = auditoriaAccioHelper.registrarAccioProces(
				expedient.getId(),
				documentStore.getProcessInstanceId(),
				AuditoriaAccioTipus.PROCES_DOCUMENT_VERSIO_RESTAURAR,
				documentStore.getCodi());
		log.setDescripcio(documentStore.getCodi() + ": versió d'abans de " + data(retrocesDocumentData(documentStore, accioId)));
		restaurar(expedient, delta);
	}

	private List<RetrocesDocument> versionsDelDocument(Expedient expedient, DocumentStore documentStore) {
		List<RetrocesDocument> versions = new ArrayList<>();
		for (RetrocesDocument versio : retrocesDocumentRepository.findByDocumentStoreIdOrderByDataDesc(documentStore.getId())) {
			if (expedient.getId().equals(versio.getExpedientId())) {
				versions.add(versio);
			}
		}
		return versions;
	}

	private void comprovarVersio(Expedient expedient, DocumentStore documentStore, Long accioId) {
		if (versionsDelDocument(expedient, documentStore).stream().noneMatch(v -> v.getAccioId().equals(accioId))) {
			throw new ValidacioException("Aquesta versió del document no es conserva (o ja s'ha purgat).");
		}
	}

	private Date retrocesDocumentData(DocumentStore documentStore, Long accioId) {
		return retrocesDocumentRepository.findByDocumentStoreIdOrderByDataDesc(documentStore.getId()).stream()
				.filter(v -> v.getAccioId().equals(accioId))
				.map(RetrocesDocument::getData)
				.findFirst()
				.orElse(null);
	}

	/** Per què no es pot restaurar cap versió del document, o null. */
	private String motiuNoRestaurarVersio(Expedient expedient, DocumentStore documentStore) {
		if (!config.isActiu(expedient.getTipus())) {
			return config.motiuInactiu(expedient.getTipus());
		}
		String motiu = retrocesHelper.motiuDocumentNoRestaurable(documentStore);
		if (motiu != null) {
			return motiu + " El contingut ja s'ha fet servir fora de Helium.";
		}
		if (documentStore.getArxiuUuid() != null && !documentStore.getArxiuUuid().isEmpty()) {
			String estatArxiu = expedientHelper.estatArxiuNoObert(expedient);
			if (estatArxiu != null) {
				return "L'expedient no està obert a l'Arxiu (" + estatArxiu + ").";
			}
		}
		return null;
	}

	/** Delta {@code DOCUMENT_CONTINGUT} del document a l'operació (estat del document d'abans de l'operació). */
	RetrocesDelta deltaVersio(Long accioId, Long documentStoreId) {
		RetrocesOperacio operacio = retrocesOperacioRepository.findByAccioId(accioId);
		if (operacio == null) {
			throw new ValidacioException("La versió del document ja no es conserva (informació de retrocés purgada).");
		}
		List<String> noDisponibles = new ArrayList<>();
		RetrocesDades dades = dades(operacio, noDisponibles);
		if (dades == null) {
			throw new ValidacioException(noDisponibles.get(0));
		}
		return dades.getDeltes().stream()
				.filter(d -> d.getT() == RetrocesDelta.Tipus.DOCUMENT_CONTINGUT
						&& documentStoreId.toString().equals(d.getC()) && !d.isNr() && d.getA() != null)
				.findFirst()
				.orElseThrow(() -> new ValidacioException("Aquesta operació no conserva la versió del document."));
	}

	private void restaurarCampExpedient(Expedient expedient, String camp, String valor) {
		switch (camp) {
			case "numero":
				expedient.setNumero(valor);
				break;
			case "titol":
				expedient.setTitol(valor);
				break;
			case "responsableCodi":
				expedient.setResponsableCodi(valor);
				break;
			case "dataInici":
				expedient.setDataInici(valor != null ? new Date(Long.parseLong(valor)) : null);
				break;
			case "comentari":
				expedient.setComentari(valor);
				break;
			case RetrocesHelper.CAMP_ESTAT:
				expedient.setEstat(valor != null ? estatRepository.findById(Long.valueOf(valor)).orElse(null) : null);
				break;
			case RetrocesHelper.CAMP_ESTATS_PREVIS:
				expedient.setEstatsPrevis(valor);
				break;
			case RetrocesHelper.CAMP_UNITAT_ORGANITZATIVA:
				expedient.setUnitatOrganitzativa(valor != null ? unitatOrganitzativaRepository.findByCodi(valor) : null);
				break;
			case "geoPosX":
				expedient.setGeoPosX(valor != null ? Double.valueOf(valor) : null);
				break;
			case "geoPosY":
				expedient.setGeoPosY(valor != null ? Double.valueOf(valor) : null);
				break;
			case "geoReferencia":
				expedient.setGeoReferencia(valor);
				break;
			case "grupCodi":
				expedient.setGrupCodi(valor);
				break;
			case "infoAturat":
				expedient.setInfoAturat(valor);
				break;
			default:
				log.warn("Camp de l'expedient desconegut al retrocés: {}", camp);
		}
	}

	private void avisar(Expedient expedient, RetrocesModeEnumDto mode, String descripcio) {
		String usuari = RetrocesHelper.usuariActual();
		String responsable = expedient.getResponsableCodi();
		if (responsable == null || responsable.equals(usuari)) {
			return;
		}
		String text = (mode == RetrocesModeEnumDto.REFER ? "S'ha refet" : "S'ha retrocedit")
				+ (mode == RetrocesModeEnumDto.FLUX ? " el flux fins a \"" : " l'operació \"")
				+ descripcio + "\" de l'expedient " + RetrocesHelper.numeroExpedient(expedient)
				+ " (usuari: " + usuari + ").";
		try {
			alertaHelper.crearAlerta(expedient.getEntorn(), expedient, new Date(), responsable, text);
		} catch (Exception ex) {
			log.warn("No s'ha pogut crear l'alerta del retrocés: {}", ex.getMessage());
		}
	}

	// ---------------------------------------------------------------------------------------------------------------

	/**
	 * Detall dels canvis d'una operació: per a cada element, el valor anterior (desat a l'operació) i el que hi va
	 * deixar. El posterior és el valor anterior de la primera operació següent que el torna a modificar o, si cap no
	 * ho fa, el valor actual (si el hash coincideix amb el que va deixar l'operació). Els elements del resum sense
	 * valors desats (retrocés inactiu, purgat o "No retrocedir valor") hi surten amb una nota.
	 */
	public RegistreCanvisDto detallCanvis(Expedient expedient, Long accioId) {
		AuditoriaAccio log = auditoriaAccioRepository.findById(accioId).orElse(null);
		List<AuditoriaAccio> fills = null;
		if (log == null && auditoriaArxiuHelper != null && auditoriaArxiuHelper.teArxivada(expedient)) {
			// Auditoria arxivada (expedient finalitzat): no té informació de retrocés
			List<AuditoriaAccio> arxivats = auditoriaArxiuHelper.accionsArxivades(expedient);
			log = arxivats.stream().filter(l -> accioId.equals(l.getId())).findFirst().orElse(null);
			fills = arxivats.stream().filter(l -> accioId.equals(l.getOperacioPareId())).collect(Collectors.toList());
		}
		if (log == null || log.getExpedient() == null || !expedient.getId().equals(log.getExpedient().getId())) {
			throw new ValidacioException("L'operació no és d'aquest expedient.");
		}
		RetrocesOperacio retroces = retrocesOperacioRepository.findByAccioId(accioId);
		RegistreCanvisDto detall = new RegistreCanvisDto();
		AuditoriaAccioDto operacio = toDto(log, retroces);
		for (AuditoriaAccio fill : fills != null ? fills : auditoriaAccioRepository.findByOperacioPareIdOrderByIdAsc(accioId)) {
			operacio.getFills().add(toDto(fill, null));
		}
		detall.setOperacio(operacio);
		Set<String> codisDades = new HashSet<>();
		Set<String> codisDocuments = new HashSet<>();
		Set<String> campsExpedient = new HashSet<>();
		List<String> noDisponibles = new ArrayList<>();
		RetrocesDades dadesRetroces = retroces != null ? dades(retroces, noDisponibles) : null;
		if (!noDisponibles.isEmpty()) {
			detall.setAvis(noDisponibles.get(0) + " Només se'n coneixen els elements modificats"
					+ (config.isAuditoriaValors(expedient.getTipus()) ? " i els valors resumits a l'auditoria." : "."));
		} else if (dadesRetroces != null) {
			for (RetrocesCompensacio compensacio : dadesRetroces.getCompensacions()) {
				String text;
				switch (compensacio.getMode()) {
					case COMPENSABLE:
						text = "es desfà en retrocedir (" + textEstat(compensacio) + ")";
						break;
					case NO_RETROCEDIBLE:
						text = "no es pot desfer: l'operació és bloquejant";
						break;
					default:
						text = "no declara si té efectes externs";
						break;
				}
				detall.getEfectesExterns().add(compensacio.descripcio() + ": " + text);
			}
			List<RetrocesDelta> deltes = dadesRetroces.getDeltes();
			Map<String, RetrocesDelta> posteriors = deltesPosteriors(expedient, retroces, deltes);
			for (RetrocesDelta delta : deltes) {
				RegistreCanvisDto.Canvi canvi = canviDetall(expedient, delta, posteriors.get(delta.getClau()));
				detall.getCanvis().add(canvi);
				switch (delta.getT()) {
					case DADA: codisDades.add(canvi.getCodi()); break;
					case EXPEDIENT: campsExpedient.add(canvi.getCodi()); break;
					default: codisDocuments.add(canvi.getCodi()); break;
				}
			}
		} else if (operacio.getResumCanvis() != null) {
			detall.setAvis("Aquesta operació no té els valors desats: el tipus d'expedient no tenia el retrocés actiu "
					+ "o ja s'han purgat. Només se'n coneixen els elements modificats"
					+ (config.isAuditoriaValors(expedient.getTipus()) ? " i els valors resumits a l'auditoria." : "."));
		}
		for (ResumCanvis.Element element : ResumCanvis.llegir(operacio.getResumCanvis())) {
			if (element.getSeccio() == null) {
				continue;
			}
			Set<String> coneguts;
			RetrocesCanviDto.Tipus tipus;
			switch (element.getSeccio()) {
				case DADES: coneguts = codisDades; tipus = RetrocesCanviDto.Tipus.DADA; break;
				case DOCUMENTS: coneguts = codisDocuments; tipus = RetrocesCanviDto.Tipus.DOCUMENT; break;
				default: coneguts = campsExpedient; tipus = RetrocesCanviDto.Tipus.EXPEDIENT; break;
			}
			if (coneguts.contains(element.getCodi())) {
				continue;
			}
			RegistreCanvisDto.Canvi canvi = new RegistreCanvisDto.Canvi();
			canvi.setTipus(tipus);
			canvi.setCodi(element.getCodi());
			canvi.setAmbit(tipus == RetrocesCanviDto.Tipus.EXPEDIENT ? "Expedient" : null);
			if (element.getValors() != null && element.getValors().contains(" → ")) {
				int separador = element.getValors().indexOf(" → ");
				canvi.setValorAnterior(element.getValors().substring(0, separador));
				canvi.setValorNou(element.getValors().substring(separador + 3));
			} else if (retroces != null) {
				canvi.setNota(RetrocesHelper.CAMP_DATA_FI.equals(element.getCodi()) && tipus == RetrocesCanviDto.Tipus.EXPEDIENT
						? "Finalitzar l'expedient no desa el valor anterior."
						: "No se'n desa el valor (marcat \"No retrocedir valor\").");
			}
			detall.getCanvis().add(canvi);
		}
		return detall;
	}

	/**
	 * Moment de l'expedient per comparar: l'estat just després de les operacions amb data anterior a {@code data}
	 * (i també les de la mateixa data si {@code inclou}). Null vol dir l'inici (com a primer moment) o ara (com a
	 * segon).
	 */
	@lombok.Value
	public static class Tall {
		Date data;
		boolean inclou;

		boolean conte(Date d) {
			return inclou ? !d.after(data) : d.before(data);
		}
	}

	/**
	 * Estat de l'expedient entre dos moments a partir dels deltes de les operacions que hi ha entremig: per a cada
	 * element modificat, el valor al primer moment (l'anterior del primer delta) i al segon (l'anterior del primer
	 * delta posterior o, si no n'hi ha, el valor actual si el hash coincideix amb el que va deixar el darrer).
	 */
	public RegistreComparacioDto comparar(Expedient expedient, Tall des, Tall fins) {
		RegistreComparacioDto comparacio = new RegistreComparacioDto();
		Map<String, RetrocesDelta> primers = new LinkedHashMap<>();
		Map<String, RetrocesDelta> darrers = new HashMap<>();
		Map<String, RetrocesDelta> posteriors = new HashMap<>();
		Set<Long> accionsAmbDades = new HashSet<>();
		int numOperacions = 0;
		List<String> noDisponibles = new ArrayList<>();
		for (RetrocesOperacio operacio : retrocesOperacioRepository.findByExpedientIdPerData(expedient.getId())) {
			Date data = operacio.getData();
			boolean despresDes = des == null || !des.conte(data);
			boolean finsFins = fins == null || fins.conte(data);
			if (!despresDes) {
				continue;
			}
			if (finsFins) {
				RetrocesDades dades = dades(operacio, noDisponibles);
				if (dades == null) {
					continue;
				}
				numOperacions++;
				accionsAmbDades.add(operacio.getAccioId());
				for (RetrocesDelta delta : dades.getDeltes()) {
					primers.putIfAbsent(delta.getClau(), delta);
					darrers.put(delta.getClau(), delta);
				}
			} else {
				RetrocesDades dades = dades(operacio, noDisponibles);
				for (RetrocesDelta delta : dades != null ? dades.getDeltes() : List.<RetrocesDelta>of()) {
					if (primers.containsKey(delta.getClau())) {
						posteriors.putIfAbsent(delta.getClau(), delta);
					}
				}
			}
		}
		for (Map.Entry<String, RetrocesDelta> entrada : primers.entrySet()) {
			RetrocesDelta primer = entrada.getValue();
			RetrocesDelta darrer = darrers.get(entrada.getKey());
			// Valor d'abans del primer delta i el que va deixar el darrer
			RetrocesDelta combinat = new RetrocesDelta(primer.getT(), primer.getP(), primer.getK(), primer.getC());
			combinat.setA(primer.getA());
			combinat.setE(primer.isE());
			combinat.setNr(primer.isNr());
			combinat.setH(darrer.getH());
			combinat.setD(darrer.getD());
			RegistreCanvisDto.Canvi canvi = canviDetall(expedient, combinat, posteriors.get(entrada.getKey()));
			if (canvi.getNota() == null && Objects.equals(canvi.getValorAnterior(), canvi.getValorNou())) {
				// Ha canviat i ha tornat al mateix valor
				continue;
			}
			comparacio.getCanvis().add(canvi);
		}
		int senseDades = 0;
		for (AuditoriaAccio log : auditoriaAccioRepository.findOperacionsPerData(expedient.getId())) {
			Date data = log.getData();
			if ((des == null || !des.conte(data)) && (fins == null || fins.conte(data))
					&& log.getResumCanvis() != null && !accionsAmbDades.contains(log.getId())) {
				senseDades++;
			}
		}
		comparacio.setNumOperacions(numOperacions + senseDades);
		if (senseDades > 0) {
			comparacio.getAvisos().add(senseDades + " operacions del període no tenen els valors desats (retrocés "
					+ "inactiu en aquell moment, informació ja purgada o fitxer no accessible): els seus canvis no hi surten.");
		}
		noDisponibles.stream().distinct().forEach(comparacio.getAvisos()::add);
		return comparacio;
	}

	/** Per a cada delta, el de la primera operació posterior que modifica el mateix element. */
	private Map<String, RetrocesDelta> deltesPosteriors(
			Expedient expedient,
			RetrocesOperacio retroces,
			List<RetrocesDelta> deltes) {
		Map<String, RetrocesDelta> posteriors = new HashMap<>();
		Set<String> pendents = deltes.stream().map(RetrocesDelta::getClau).collect(Collectors.toSet());
		List<RetrocesOperacio> operacions = new ArrayList<>(retrocesOperacioRepository.findPosteriors(
				expedient.getId(),
				retroces.getData(),
				retroces.getId()));
		Collections.reverse(operacions);
		for (RetrocesOperacio operacio : operacions) {
			if (pendents.isEmpty()) {
				break;
			}
			if (operacio.getId().equals(retroces.getId())) {
				continue;
			}
			RetrocesDades dades = dades(operacio, new ArrayList<>());
			for (RetrocesDelta delta : dades != null ? dades.getDeltes() : List.<RetrocesDelta>of()) {
				if (pendents.remove(delta.getClau())) {
					posteriors.put(delta.getClau(), delta);
				}
			}
		}
		return posteriors;
	}

	private RegistreCanvisDto.Canvi canviDetall(Expedient expedient, RetrocesDelta delta, RetrocesDelta posterior) {
		RegistreCanvisDto.Canvi canvi = new RegistreCanvisDto.Canvi();
		canvi.setCodi(delta.getC());
		canvi.setAmbit(ambit(expedient, delta));
		// Valor que va deixar l'operació (en el format dels deltes), si es coneix
		String deixat = null;
		boolean deixatConegut = false;
		boolean deixatNoDesat = false;
		if (posterior != null) {
			deixatConegut = !posterior.isNr();
			deixatNoDesat = posterior.isNr();
			deixat = posterior.isE() ? posterior.getA() : null;
		} else if (delta.getT() != RetrocesDelta.Tipus.DOCUMENT) {
			String actual = valorActual(expedient, delta);
			if (Objects.equals(RetrocesHelper.hash(actual), delta.getH())) {
				deixatConegut = true;
				deixat = actual;
			}
		}
		switch (delta.getT()) {
			case DADA:
				canvi.setTipus(RetrocesCanviDto.Tipus.DADA);
				canvi.setValorAnterior(delta.isNr() ? null
						: !delta.isE() ? "(no existia)"
						: RetrocesHelper.resumValorDada(delta.getA(), 2000));
				canvi.setValorNou(!deixatConegut ? null
						: deixat == null ? "(esborrada)"
						: RetrocesHelper.resumValorDada(deixat, 2000));
				break;
			case DOCUMENT:
				canvi.setTipus(RetrocesCanviDto.Tipus.DOCUMENT);
				canvi.setValorAnterior(nomDocument(delta.isE() ? delta.getA() : null));
				canvi.setValorNou(nomDocument(delta.getD() != null ? delta.getD().toString() : null));
				deixatConegut = true;
				break;
			case DOCUMENT_CONTINGUT:
				canvi.setTipus(RetrocesCanviDto.Tipus.DOCUMENT);
				DocumentStore documentStore = documentStoreRepository.findById(Long.valueOf(delta.getC())).orElse(null);
				if (documentStore != null) {
					canvi.setCodi(documentStore.getCodi());
				}
				canvi.setValorAnterior(delta.isNr() ? null : descripcioVersio(metadades(delta.getA())));
				if (posterior != null && deixatConegut) {
					canvi.setValorNou(descripcioVersio(metadades(posterior.getA())));
				} else if (deixatConegut && documentStore != null) {
					canvi.setValorNou(documentStore.getArxiuNom() + " (" + data(documentStore.getDataModificacio()) + ")");
				}
				break;
			case EXPEDIENT:
				canvi.setTipus(RetrocesCanviDto.Tipus.EXPEDIENT);
				canvi.setValorAnterior(valorCampExpedient(delta.getC(), delta.isE() ? delta.getA() : null));
				canvi.setValorNou(deixatConegut ? valorCampExpedient(delta.getC(), deixat) : null);
				break;
			default:
				break;
		}
		List<String> notes = new ArrayList<>();
		if (delta.isNr()) {
			notes.add(delta.getT() == RetrocesDelta.Tipus.DADA
					? "El valor anterior era massa gran per desar-lo."
					: "El contingut anterior no es va desar (és a l'Arxiu o és massa gran).");
		}
		if (deixatNoDesat) {
			notes.add("El valor posterior era massa gran per desar-lo.");
		} else if (!deixatConegut) {
			notes.add("El valor ha tornat a canviar sense quedar registrat: no se'n coneix el valor posterior.");
		}
		canvi.setNota(notes.isEmpty() ? null : String.join(" ", notes));
		// Un valor buit es mostra com a tal (null vol dir que no es coneix)
		if ("".equals(canvi.getValorAnterior())) {
			canvi.setValorAnterior("(buit)");
		}
		if ("".equals(canvi.getValorNou())) {
			canvi.setValorNou("(buit)");
		}
		return canvi;
	}

	private static String descripcioVersio(Map<String, Object> metadades) {
		Object modificacio = metadades.get("dataModificacio");
		return metadades.get("arxiuNom") + (modificacio instanceof Number
				? " (" + data(new Date(((Number) modificacio).longValue())) + ")"
				: "");
	}

	public static AuditoriaAccioDto toDto(AuditoriaAccio log, RetrocesOperacio retroces) {
		AuditoriaAccioDto dto = new AuditoriaAccioDto();
		dto.setId(log.getId());
		dto.setData(log.getData());
		dto.setUsuari(log.getUsuari());
		dto.setAccioTipus(log.getAccioTipus().name());
		dto.setAccioParams(log.getAccioParams());
		dto.setTargetId(log.getTargetId());
		dto.setTargetTasca(log.isTargetTasca());
		dto.setTargetProces(log.isTargetProces());
		dto.setTargetExpedient(log.isTargetExpedient());
		AuditoriaCategoriaEnumDto categoria = log.getCategoria() != null
				? log.getCategoria()
				: AuditoriaAccio.categoriaPer(log.getAccioTipus());
		dto.setCategoria(categoria != null ? categoria.name() : null);
		dto.setOrigen(log.getOrigen() != null ? log.getOrigen().name() : null);
		dto.setResultat(log.getResultat() != null ? log.getResultat().name() : AuditoriaAccio.AuditoriaAccioResultat.OK.name());
		dto.setError(log.getError());
		dto.setDescripcio(log.getDescripcio());
		dto.setResumCanvis(log.getResumCanvis());
		dto.setOperacioPareId(log.getOperacioPareId());
		dto.setExecucioMassivaId(log.getExecucioMassivaId());
		dto.setExpedientNumero(log.getExpedientNumero());
		dto.setProcessInstanceId(log.getProcessInstanceId());
		if (retroces != null) {
			dto.setRetrocesEstat(retroces.getEstat().name());
			dto.setRetrocesTemporal(retroces.isTemporal());
			dto.setRetrocesBloquejant(retroces.isBloquejant());
			dto.setRetrocesAccioId(retroces.getRetrocesAccioId());
		}
		return dto;
	}

	/** "Nom de l'acció [descripció] (#id)", amb el nom traduït de l'acció (el codi si no té traducció). */
	private String descripcioOperacio(AuditoriaAccio log) {
		return nomAccio(log) + (log.getDescripcio() != null ? " " + log.getDescripcio() : "") + " (#" + log.getId() + ")";
	}

	private String nomAccio(AuditoriaAccio log) {
		String codi = log.getAccioTipus().name();
		if (messageHelper == null) {
			return codi;
		}
		String nom = messageHelper.getMessage("auditoria.accio." + codi);
		return nom == null || nom.startsWith("???") ? codi : nom;
	}

	private String ambit(Expedient expedient, RetrocesDelta delta) {
		if (delta.getT() == RetrocesDelta.Tipus.EXPEDIENT) {
			return "Expedient";
		}
		if (delta.getK() != null) {
			try {
				WTaskInstance task = workflowEngineApi.getTaskById(delta.getK());
				if (task != null) {
					return "Tasca " + (task.getTaskName() != null ? task.getTaskName() : task.getName());
				}
			} catch (Exception ex) {
				// tasca finalitzada o inexistent
			}
			return "Tasca " + delta.getK();
		}
		if (delta.getP() == null || delta.getP().equals(expedient.getProcessInstanceId())) {
			// Els expedients per estats no tenen procés: les dades són de l'expedient
			return ExpedientTipusTipusEnumDto.ESTAT.equals(expedient.getTipus().getTipus()) ? "Expedient" : "Procés principal";
		}
		return "Subprocés " + delta.getP();
	}

	private String nomDocument(String documentStoreId) {
		if (documentStoreId == null) {
			return "—";
		}
		return documentStoreRepository.findById(Long.valueOf(documentStoreId))
				.map(d -> d.isAdjunt() && d.getAdjuntTitol() != null ? d.getAdjuntTitol() : d.getArxiuNom())
				.orElse("(document " + documentStoreId + " esborrat)");
	}

	private String valorCampExpedient(String camp, String valor) {
		if (valor == null) {
			return "—";
		}
		try {
			switch (camp) {
				case "dataInici":
				case RetrocesHelper.CAMP_DATA_FI:
					return data(new Date(Long.parseLong(valor)));
				case RetrocesHelper.CAMP_ESTAT:
					return estatRepository.findById(Long.valueOf(valor)).map(Estat::getNom).orElse(valor);
				case RetrocesHelper.CAMP_ESTATS_PREVIS:
					return nomsEstats(valor);
				default:
					return valor;
			}
		} catch (RuntimeException ex) {
			return valor;
		}
	}

	/** Noms dels estats d'una llista d'ids separats per comes (estatsPrevis). */
	private String nomsEstats(String ids) {
		List<String> noms = new ArrayList<>();
		for (String id : ids.split(",")) {
			String text = id.trim();
			if (text.isEmpty()) {
				continue;
			}
			noms.add(estatRepository.findById(Long.valueOf(text)).map(Estat::getNom).orElse(text));
		}
		return noms.isEmpty() ? "" : String.join(" → ", noms);
	}

	/**
	 * Descripció de l'estat del motor per a la previsualització.
	 *
	 * @param actual si no és null, els subprocessos de l'estat que no hi són en curs es marquen com a reactivats
	 */
	private static List<String> descripcioMotor(EstatMotorDto estat, EstatMotorDto actual) {
		List<String> descripcio = new ArrayList<>();
		if (estat == null) {
			descripcio.add("(procés finalitzat)");
			return descripcio;
		}
		Set<String> enCurs = actual != null
				? actual.getInstancies().stream().map(EstatMotorDto.Instancia::getProcessInstanceId).collect(Collectors.toSet())
				: null;
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			List<String> tasques = instancia.getTasques().stream()
					.map(t -> t.getNom() != null ? t.getNom() : t.getTaskDefinitionKey())
					.collect(Collectors.toList());
			List<String> activitats = new ArrayList<>();
			for (String activitat : instancia.getActivitats()) {
				EstatMotorDto.MultiInstancia mi = instancia.getMultiinstancies().stream()
						.filter(m -> activitat.equals(m.getActivitatId()))
						.findFirst()
						.orElse(null);
				activitats.add(mi != null ? activitat + " (" + descripcioMultiinstancia(mi) + ")" : activitat);
			}
			String text = String.join(", ", activitats);
			if (!tasques.isEmpty()) {
				text += " — tasques: " + String.join(", ", tasques);
			}
			boolean reactivat = enCurs != null && !enCurs.contains(instancia.getProcessInstanceId());
			if (instancia.getPareProcessInstanceId() != null) {
				text = "Subprocés (" + instancia.getPareActivitatId() + (reactivat ? ", finalitzat: es reactiva" : "")
						+ "): " + text;
			} else if (reactivat) {
				text = "Procés de l'expedient (finalitzat: es reactiva): " + text;
			}
			descripcio.add(text);
		}
		return descripcio;
	}

	private static String descripcioMultiinstancia(EstatMotorDto.MultiInstancia mi) {
		int acabades = mi.isSequencial()
				? (mi.getNrCompletades() != null ? mi.getNrCompletades() : 0)
				: (int) mi.getInstancies().stream().filter(i -> !i.isActiva()).count();
		int total = mi.getNrInstancies() != null ? mi.getNrInstancies() : mi.getInstancies().size();
		return "multiinstància" + (mi.isSequencial() ? " seqüencial" : "") + ": " + acabades + " de " + total
				+ " acabades";
	}

	private static String processDeTasca(EstatMotorDto estat, String taskId) {
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			for (EstatMotorDto.Tasca tasca : instancia.getTasques()) {
				if (tasca.getTaskId().equals(taskId)) {
					return instancia.getProcessInstanceId();
				}
			}
		}
		return null;
	}

	private static Map<String, Object> metadades(String json) {
		if (json == null) {
			return new HashMap<>();
		}
		try {
			return RetrocesHelper.MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
		} catch (IOException ex) {
			throw new IllegalStateException("No s'han pogut llegir les metadades del document", ex);
		}
	}

	private static String data(Date data) {
		return data != null ? new SimpleDateFormat("dd/MM/yyyy HH:mm").format(data) : "";
	}

	private void executarCompensacions(Expedient expedient, Pla pla, boolean ometreErrors) {
		for (CompensacioPla item : pla.compensacions) {
			RetrocesCompensacio compensacio = item.compensacio;
			if (compensacio.getEstat() == RetrocesCompensacio.Estat.EXECUTADA
					|| compensacio.getEstat() == RetrocesCompensacio.Estat.OMESA) {
				continue;
			}
			if (compensacio.getEstat() == RetrocesCompensacio.Estat.ERROR && ometreErrors) {
				compensacio.setEstat(RetrocesCompensacio.Estat.OMESA);
				compensacio.setUsuari(RetrocesHelper.usuariActual());
				compensacio.setDataCompensacio(new Date());
				desarCompensacions(item.operacio, pla, null);
				continue;
			}
			try {
				executarCompensacio(expedient, compensacio);
				compensacio.setEstat(RetrocesCompensacio.Estat.EXECUTADA);
				compensacio.setError(null);
			} catch (Exception ex) {
				Throwable causa = ex.getCause() != null && ex instanceof java.lang.reflect.UndeclaredThrowableException ? ex.getCause() : ex;
				log.error("No s'ha pogut desfer l'efecte extern {} (expedientId={})", compensacio.descripcio(), expedient.getId(), causa);
				compensacio.setEstat(RetrocesCompensacio.Estat.ERROR);
				compensacio.setError(abreujar(causa.getMessage() != null ? causa.getMessage() : causa.getClass().getName(), 1000));
				compensacio.setUsuari(RetrocesHelper.usuariActual());
				compensacio.setDataCompensacio(new Date());
				desarCompensacions(item.operacio, pla, RetrocesOperacio.Estat.PARCIAL);
				throw new ValidacioException("No s'ha pogut desfer l'efecte extern " + compensacio.descripcio() + ": "
						+ compensacio.getError() + ". No s'ha modificat cap dada de l'expedient. Es pot tornar a "
						+ "intentar (les compensacions ja fetes no es repeteixen) o, amb permís d'administració, "
						+ "forçar el retrocés per ometre-la.");
			}
			compensacio.setUsuari(RetrocesHelper.usuariActual());
			compensacio.setDataCompensacio(new Date());
			desarCompensacions(item.operacio, pla, null);
		}
	}

	/**
	 * Executa la compensació: el mètode {@code retrocedir} d'una instància nova del handler (amb els mateixos
	 * paràmetres) o l'script de retrocés de l'acció, amb una HeliumApi de només lectura.
	 */
	private void executarCompensacio(Expedient expedient, RetrocesCompensacio compensacio) throws Exception {
		HeliumApi heliumApi = HeliumApiNomesLectura.crear(
				expedientHelper.crearHeliumApi(expedient, compensacio.getProcessInstanceId()));
		DadesRetroces dades = new DadesRetroces(
				compensacio.getClau(),
				compensacio.getData(),
				compensacio.getProcessInstanceId(),
				compensacio.getDades());
		if (compensacio.getOrigen() == RetrocesCompensacio.Origen.SCRIPT) {
			Accio accio = compensacio.getAccioId() != null ? accioRepository.findById(compensacio.getAccioId()).orElse(null) : null;
			if (accio == null || accio.getScriptRetroces() == null || accio.getScriptRetroces().trim().isEmpty()) {
				throw new IllegalStateException("L'acció " + compensacio.getNom() + " ja no existeix o ja no té script de retrocés");
			}
			Map<String, Object> variables = new HashMap<>();
			variables.put("dadesRetroces", dades);
			workflowEngineApi.evaluateScript(heliumApi, accio.getScriptRetroces(), variables);
			return;
		}
		Class<? extends HeliumBpmnHandler> handlerClass = heliumHandlerFactory.resoldreClasse(
				compensacio.getClasse(),
				() -> new HeliumHandlerFactory.ContextRecursos(expedient.getTipus().getId(), compensacio.getDefinicioProcesId()));
		HeliumBpmnHandler handler = heliumHandlerFactory.crearHandler(handlerClass, compensacio.getParametres());
		if (!(handler instanceof HeliumBpmnHandlerRetrocedible)) {
			throw new IllegalStateException("El handler " + handlerClass.getName() + " ja no implementa "
					+ HeliumBpmnHandlerRetrocedible.class.getSimpleName());
		}
		((HeliumBpmnHandlerRetrocedible) handler).retrocedir(heliumApi, dades);
	}

	/**
	 * Dades de retrocés de l'operació o, si són al sistema de fitxers i no es poden llegir (fitxer absent, arrel no
	 * configurada, hash diferent), {@code null} i un missatge a {@code missatges}.
	 */
	private RetrocesDades dades(RetrocesOperacio operacio, List<String> missatges) {
		try {
			return RetrocesHelper.descomprimir(operacio.getDades());
		} catch (FitxerNoDisponibleException ex) {
			log.warn("Informació de retrocés no disponible (operació {}): {}", operacio.getAccioId(), ex.getMessage());
			missatges.add("La informació de retrocés d'una operació (" + data(operacio.getData())
					+ ") no és accessible al sistema de fitxers (" + ex.getFitxer() + ").");
			return null;
		}
	}

	/** Desa l'estat de les compensacions de l'operació en una transacció pròpia (sobreviu si el retrocés falla). */
	private void desarCompensacions(RetrocesOperacio operacio, Pla pla, RetrocesOperacio.Estat estat) {
		byte[] blob = RetrocesHelper.comprimir(pla.dadesOperacions.get(operacio.getId()));
		RetrocesOperacio.Estat estatNou = estat != null ? estat : operacio.getEstat();
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		PaquetsRetroces.Referencia[] referencia = new PaquetsRetroces.Referencia[1];
		template.executeWithoutResult(status -> {
			// Al sistema de fitxers: entrada nova al .pack (l'anterior queda com a espai mort); un fitxer antic sencer
			// s'esborra si es confirma
			List<Object[]> anterior = retrocesOperacioRepository.findFitxerById(operacio.getId());
			PaquetsRetroces.Referencia nova = MagatzemFitxers.isActiuRetroces()
					? MagatzemFitxers.desarRetroces(operacio.getExpedientId(), operacio.getAccioId(), blob)
					: null;
			if (!anterior.isEmpty() && anterior.get(0)[0] != null && anterior.get(0)[1] == null) {
				MagatzemFitxers.esborrarEnConfirmar((String)anterior.get(0)[0]);
			}
			retrocesOperacioRepository.actualitzarDades(
					operacio.getId(),
					RetrocesOperacio.dadesBd(nova, blob),
					nova != null ? nova.getFitxer() : null,
					nova != null ? nova.getPosicio() : null,
					nova != null ? nova.getLongitud() : null,
					nova != null ? nova.getHash() : null,
					blob.length,
					estatNou);
			referencia[0] = nova;
		});
		// La còpia de la transacció del retrocés ha de quedar igual (si no, en confirmar sobreescriuria el BLOB),
		// sense escriure cap altre fitxer
		operacio.sincronitzar(referencia[0], blob);
		operacio.setMida(blob.length);
		operacio.setEstat(estatNou);
	}

	private static String textEstat(RetrocesCompensacio compensacio) {
		switch (compensacio.getEstat()) {
			case EXECUTADA:
				return "ja desfet";
			case OMESA:
				return "omès";
			case ERROR:
				return "error en l'intent anterior: " + compensacio.getError();
			default:
				return "es desfarà";
		}
	}

	private static String abreujar(String text, int max) {
		return text.length() > max ? text.substring(0, max) : text;
	}

	private static class CompensacioPla {
		private final RetrocesOperacio operacio;
		private final RetrocesCompensacio compensacio;

		CompensacioPla(RetrocesOperacio operacio, RetrocesCompensacio compensacio) {
			this.operacio = operacio;
			this.compensacio = compensacio;
		}
	}

	private static class Pla {
		private final Map<Long, RetrocesDades> dadesOperacions = new HashMap<>();
		/** Compensacions a executar: de l'operació més recent a la més antiga i, dins cada una, en ordre invers. */
		private final List<CompensacioPla> compensacions = new ArrayList<>();
		private RetrocesPrevisualitzacioDto previsualitzacio;
		private AuditoriaAccio arrel;
		private RetrocesDades dadesArrel = new RetrocesDades();
		/** Operacions que es desfan, de la més recent a la més antiga. */
		private final List<RetrocesOperacio> operacions = new ArrayList<>();
		private final List<CanviPla> canvis = new ArrayList<>();
		private EstatMotorDto motor;
		/** El procés principal ha finalitzat i el retrocés el reactiva (i desfà la finalització de l'expedient). */
		private boolean reactivaProces;
		/** Descripció de l'operació quan no n'hi ha cap d'arrel (tornar el flux sense foto: el nom de la tasca). */
		private String descripcio;
	}

	private static class CanviPla {
		private RetrocesDelta delta;
		private RetrocesCanviDto dto;
		/** Operació (log) del delta. */
		private Long accioId;
	}

}
