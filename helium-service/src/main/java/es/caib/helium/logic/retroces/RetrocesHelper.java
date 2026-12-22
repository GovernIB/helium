package es.caib.helium.logic.retroces;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Date;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.codahale.metrics.MetricRegistry;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;
import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.utils.OrigenOperacio;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientDocument;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.RetrocesPunt;
import es.caib.helium.persistence.repository.RetrocesPuntRepository;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioResultat;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.RetrocesDocument;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.repository.CampRepository;
import es.caib.helium.persistence.repository.DefinicioProcesRepository;
import es.caib.helium.persistence.repository.DocumentRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.ExpedientDocumentRepository;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Captura de les operacions sobre expedients per a l'auditoria i el retrocés.
 *
 * <p>Cada transacció té un {@link OperacioContext}. La primera fila d'auditoria d'un expedient dins la transacció és
 * l'operació; les que s'hi afegeixin després en pengen ({@code operacio_pare_id}). Els helpers que escriuen dades
 * ({@code ExpedientDadaHelper}, {@code ExpedientDocumentHelper}, {@code DocumentHelperV3}) avisen de cada canvi amb el
 * valor anterior, i els camps de l'expedient es comparen amb els que tenia en obrir l'operació. En confirmar la
 * transacció s'escriu una sola fila comprimida a {@code hel_retroces_operacio} (si el tipus té el retrocés actiu) i
 * el resum de canvis a l'auditoria. Si la transacció es desfà, l'intent queda a l'auditoria amb resultat ERROR.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class RetrocesHelper {

	public static final String USUARI_SISTEMA = "Sistema";

	/** Operacions que guarden la foto del motor (poden ser destí d'un retrocés temporal o d'un refer). */
	private static final Set<AuditoriaAccioTipus> AMB_FOTO_MOTOR = EnumSet.of(
		AuditoriaAccioTipus.TASCA_COMPLETAR,
		AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES,
		AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_FLUX,
		AuditoriaAccioTipus.EXPEDIENT_REFER);

	/** Mapper de la informació de retrocés: foto del motor en format compacte ({@link EstatMotorJson}). */
	static final ObjectMapper MAPPER = EstatMotorJson.registrar(new ObjectMapper()
		.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false));

	@Autowired
	private RetrocesConfig config;
	@Autowired
	private ExpedientRepository expedientRepository;
	@Autowired
	private AuditoriaAccioRepository auditoriaAccioRepository;
	@Autowired
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Autowired
	private ExpedientDocumentRepository expedientDocumentRepository;
	@Autowired
	private DocumentStoreRepository documentStoreRepository;
	@Autowired
	private CampRepository campRepository;
	@Autowired
	private DocumentRepository documentRepository;
	@Autowired
	private DefinicioProcesRepository definicioProcesRepository;
	@Autowired
	@Lazy
	private WorkflowEngineApi workflowEngineApi;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private RetrocesEnCursHelper retrocesEnCursHelper;
	@Autowired
	private RetrocesPuntRepository retrocesPuntRepository;
	@Autowired(required = false)
	private MetricRegistry metricRegistry;
	@Autowired
	@org.springframework.context.annotation.Lazy
	private es.caib.helium.logic.helper.PluginHelper pluginHelper;
	@Autowired
	private es.caib.helium.persistence.repository.DocumentNotificacioRepository documentNotificacioRepository;
	@Autowired
	private es.caib.helium.persistence.repository.RetrocesDocumentRepository retrocesDocumentRepository;

	// ---------------------------------------------------------------------------------------------------------------
	// Operacions i auditoria

	/**
	 * Operació en curs sobre l'expedient (es crea si no n'hi ha). Null si no hi ha cap transacció d'escriptura o si el
	 * tipus de l'expedient no desa auditoria (llavors tampoc no hi ha retrocés).
	 */
	public OperacioExpedient operacio(Expedient expedient) {
		if (expedient == null || expedient.getId() == null || !config.isAuditoriaActiva(expedient.getTipus())) {
			return null;
		}
		OperacioContext context = OperacioContext.obtenir(this);
		if (context == null || context.isTancat()) {
			return null;
		}
		return context.getOperacions().computeIfAbsent(expedient.getId(), id -> crearOperacio(expedient));
	}

	/**
	 * Assegura que hi ha una operació oberta per a l'expedient: els camps de l'expedient es comparen amb els que té
	 * ara. Es crida abans que un handler o un script pugui modificar l'expedient (p. ex. en una execució del motor
	 * sense cap operació d'usuari).
	 */
	public void obrirOperacio(Expedient expedient) {
		operacio(expedient);
	}

	/**
	 * Marca un punt de retrocés amb nom just abans de l'operació en curs (handlers i scripts: "abans d'enviar a
	 * signar"). Es desa en tancar l'operació, quan ja en té la fila arrel.
	 *
	 * @return fals si el tipus no desa auditoria o no hi ha cap transacció d'escriptura
	 */
	public boolean marcarPunt(Expedient expedient, String nom) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio == null) {
			return false;
		}
		operacio.getPunts().add(nom);
		return true;
	}

	public boolean isActiu(Expedient expedient) {
		return expedient != null && config.isActiu(expedient.getTipus());
	}

	/**
	 * Desa una fila d'auditoria: hi afegeix l'origen, el tipus i el número de l'expedient i, si ja hi ha una operació
	 * en curs, la penja d'aquesta. La primera de la transacció és l'operació. Si el tipus de l'expedient no desa
	 * auditoria, no es desa i es retorna la mateixa fila.
	 */
	public AuditoriaAccio desarAccio(AuditoriaAccio accioAuditoria) {
		Expedient expedient = accioAuditoria.getExpedient();
		if (expedient != null && !config.isAuditoriaActiva(expedient.getTipus())) {
			// Tipus sense auditoria: la fila no es desa (qui la crida la pot continuar modificant sense efecte)
			return accioAuditoria;
		}
		OperacioExpedient operacio = operacio(expedient);
		omplirAuditoria(accioAuditoria, accioAuditoria.getExpedient(), operacio);
		if (operacio != null && operacio.getArrel() != null) {
			accioAuditoria.setOperacioPareId(operacio.getArrel().getId());
		}
		AuditoriaAccio desat = auditoriaAccioRepository.save(accioAuditoria);
		if (operacio != null) {
			if (operacio.getArrel() == null) {
				operacio.setArrel(desat);
				if (operacio.isRetrocesActiu() && AMB_FOTO_MOTOR.contains(desat.getAccioTipus())) {
					capturarMotor(operacio);
				}
			} else {
				operacio.getAccions().add(desat);
			}
		}
		return desat;
	}

	/** Informació d'una operació de retrocés o de refer que s'ha de desar amb els seus canvis. */
	public void setDadesRetroces(Expedient expedient, RetrocesDades dades) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null) {
			operacio.setExtra(dades);
		}
	}

	/**
	 * S'ha executat un handler (al motor o en una acció). Segons la classe, se'n desa la compensació
	 * ({@code HeliumBpmnHandlerRetrocedible}), l'operació passa a ser bloquejant ({@code @HeliumRetroces(NO_RETROCEDIBLE)})
	 * o queda com a efecte desconegut (sense declaració), per avisar-ne en retrocedir.
	 */
	public void handlerExecutat(
			Expedient expedient,
			Class<?> handlerClass,
			String classe,
			String nom,
			String processInstanceId,
			Long definicioProcesId,
			Map<String, String> parametres,
			Map<String, String> dadesRetroces) {
		RetrocesCompensacio.Mode mode = modeHandler(handlerClass);
		if (mode == null) {
			return;
		}
		OperacioExpedient operacio = operacio(expedient);
		if (operacio == null || !operacio.isRetrocesActiu()) {
			return;
		}
		if (mode == RetrocesCompensacio.Mode.NO_RETROCEDIBLE) {
			operacio.setBloquejant(true);
		}
		RetrocesCompensacio compensacio = new RetrocesCompensacio();
		compensacio.setOrigen(RetrocesCompensacio.Origen.HANDLER);
		compensacio.setMode(mode);
		compensacio.setClau(java.util.UUID.randomUUID().toString());
		compensacio.setData(new java.util.Date());
		compensacio.setClasse(classe);
		compensacio.setNom(nom);
		compensacio.setProcessInstanceId(processInstanceId);
		compensacio.setDefinicioProcesId(definicioProcesId);
		if (mode == RetrocesCompensacio.Mode.COMPENSABLE) {
			if (parametres != null) {
				compensacio.getParametres().putAll(parametres);
			}
			if (dadesRetroces != null) {
				compensacio.getDades().putAll(dadesRetroces);
			}
		}
		operacio.getCompensacions().add(compensacio);
	}

	/**
	 * S'ha executat l'script d'una acció: si l'acció té script de retrocés, se'n desa la compensació; si no, queda
	 * com a efecte desconegut.
	 */
	public void scriptExecutat(
			Expedient expedient,
			Long accioId,
			String accioCodi,
			boolean ambScriptRetroces,
			String processInstanceId,
			Map<String, String> dadesRetroces) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio == null || !operacio.isRetrocesActiu()) {
			return;
		}
		RetrocesCompensacio compensacio = new RetrocesCompensacio();
		compensacio.setOrigen(RetrocesCompensacio.Origen.SCRIPT);
		compensacio.setMode(ambScriptRetroces ? RetrocesCompensacio.Mode.COMPENSABLE : RetrocesCompensacio.Mode.DESCONEGUT);
		compensacio.setClau(java.util.UUID.randomUUID().toString());
		compensacio.setData(new java.util.Date());
		compensacio.setNom(accioCodi);
		compensacio.setAccioId(accioId);
		compensacio.setProcessInstanceId(processInstanceId);
		if (ambScriptRetroces && dadesRetroces != null) {
			compensacio.getDades().putAll(dadesRetroces);
		}
		operacio.getCompensacions().add(compensacio);
	}

	/** Què cal fer amb els efectes d'un handler en retrocedir; null si no en té d'externs. */
	static RetrocesCompensacio.Mode modeHandler(Class<?> handlerClass) {
		if (handlerClass == null) {
			return RetrocesCompensacio.Mode.DESCONEGUT;
		}
		if (HeliumBpmnHandlerRetrocedible.class.isAssignableFrom(handlerClass)) {
			return RetrocesCompensacio.Mode.COMPENSABLE;
		}
		HeliumRetroces anotacio = handlerClass.getAnnotation(HeliumRetroces.class);
		if (anotacio == null) {
			return RetrocesCompensacio.Mode.DESCONEGUT;
		}
		return anotacio.value() == HeliumRetroces.Tipus.NO_RETROCEDIBLE
				? RetrocesCompensacio.Mode.NO_RETROCEDIBLE
				: null;
	}

	/**
	 * Canvi de la data de fi que el retrocés temporal pot desfer: la finalització perquè el procés principal ha
	 * arribat al seu event de fi (no la manual, que suspèn les instàncies) i la reactivació que en fa el retrocés.
	 */
	private boolean finalitzacioReversible(OperacioExpedient operacio, String abans, String despres) {
		if (abans == null && despres != null) {
			if (operacio.getProcessInstanceId() == null) {
				// Tipus per estats: no hi ha procés al motor
				return false;
			}
			WProcessInstance principal = workflowEngineApi.getRootProcessInstance(operacio.getProcessInstanceId());
			return principal != null && principal.getEndTime() != null;
		}
		if (abans != null && despres == null) {
			AuditoriaAccio arrel = operacio.getArrel();
			return arrel != null && (arrel.getAccioTipus() == AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES
					|| arrel.getAccioTipus() == AuditoriaAccioTipus.EXPEDIENT_RETROCEDIR_FLUX);
		}
		return false;
	}

	/**
	 * Marca l'operació com a bloquejant (té efectes que no es poden desfer). Punt d'extensió per a operacions noves
	 * (guia de desenvolupadors, 10.1): avui els bloquejants surten dels handlers NO_RETROCEDIBLE i del canvi de dataFi.
	 */
	public void marcarBloquejant(Expedient expedient) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null) {
			operacio.setBloquejant(true);
		}
	}

	/**
	 * Desa el motiu de l'error a les operacions en curs: si la transacció es desfà, l'intent fallit queda a
	 * l'auditoria amb aquest missatge.
	 */
	public static void marcarError(Throwable error) {
		OperacioContext context = OperacioContext.actual();
		if (context == null || error == null) {
			return;
		}
		Throwable causa = error;
		while (causa.getCause() != null && causa.getCause() != causa && causa.getMessage() == null) {
			causa = causa.getCause();
		}
		String missatge = causa.getMessage() != null
				? causa.getMessage()
				: causa.getClass().getSimpleName();
		for (OperacioExpedient operacio : context.getOperacions().values()) {
			if (operacio.getError() == null) {
				operacio.setError(missatge);
			}
		}
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Captura (la criden els helpers que escriuen)

	/**
	 * Una variable de l'expedient ha canviat. Els valors són el {@code DadesValor} en JSON: "null" si la variable hi
	 * és amb valor nul i null si no hi és.
	 */
	public void dadaModificada(Expedient expedient, String processId, String taskId, String codi, String anterior, String nou) {
		if (Objects.equals(anterior, nou)) {
			return;
		}
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null) {
			operacio.registrarDada(processId, taskId, codi, anterior, nou);
		}
	}

	/** Abans d'enllaçar, substituir o desenllaçar un document d'un procés o d'una tasca. */
	public void documentEnllacModificat(Expedient expedient, String processId, String taskId, String codi, Long documentStoreAnterior) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null) {
			operacio.registrarEnllac(processId, taskId, codi, documentStoreAnterior);
		}
	}

	/**
	 * Amb retrocés, si un document que s'esborra s'ha de conservar sense enllaç (esborrat lògic) per poder-lo tornar a
	 * enllaçar. Es conserva si el contingut és a l'Arxiu (a la base de dades només en queden les metadades) o si no
	 * supera el màxim de bytes dels documents ({@code DOCUMENT_MAX_BYTES}, el mateix que en modificar-ne el contingut).
	 * Si és més gran, s'esborra de debò i el desenllaç de l'operació queda com a no restaurable.
	 */
	public boolean conservarDocumentEsborrat(Expedient expedient, DocumentStore documentStore) {
		if (documentStore.getArxiuUuid() != null && !documentStore.getArxiuUuid().isEmpty()) {
			return true;
		}
		if (MagatzemFitxers.isActiuRetroces() && documentStore.getFitxer() == null
				&& documentStore.getArxiuContingut() != null && motiuDocumentNoRestaurable(documentStore) == null) {
			// Retrocés al sistema de fitxers: el contingut passa a la informació de retrocés de l'operació (delta
			// DOCUMENT_CONTINGUT, que el torna a posar si es desfà) i no queda a la base de dades
			OperacioExpedient operacio = operacio(expedient);
			if (operacio != null && operacio.isRetrocesActiu()) {
				documentContingutModificat(expedient, documentStore);
				if (operacio.teContingut(documentStore.getId())) {
					documentStore.setArxiuContingut(null);
					return true;
				}
			}
		}
		byte[] contingut = documentStore.getArxiuContingut();
		if (contingut == null || contingut.length <= config.getDocumentMaxBytes(expedient.getTipus())) {
			return true;
		}
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null) {
			operacio.marcarDocumentNoConservat(documentStore.getId());
		}
		return false;
	}

	/** Abans de modificar les metadades o el contingut d'un document. */
	public void documentContingutModificat(Expedient expedient, DocumentStore documentStore) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio == null || documentStore == null || documentStore.getId() == null) {
			return;
		}
		if (!operacio.isRetrocesActiu()) {
			operacio.getCodisDocuments().add(documentStore.getCodi());
			return;
		}
		if (operacio.teContingut(documentStore.getId())) {
			operacio.getCodisDocuments().add(documentStore.getCodi());
			return;
		}
		String anterior = estatAnteriorDocument(expedient, documentStore, operacio.getDocumentMaxBytes());
		boolean noRestaurable = anterior == null;
		operacio.registrarContingut(
				documentStore.getId(),
				documentStore.getCodi(),
				documentStore.getProcessInstanceId(),
				anterior,
				noRestaurable);
	}

	/**
	 * Estat anterior d'un document (JSON de {@link #metadadesDocument} amb el contingut), o null si no es pot
	 * restaurar:
	 * <ul>
	 * <li>signats, registrats o notificats: el contingut ja s'ha fet servir fora de Helium;</li>
	 * <li>a l'Arxiu: amb versionat ({@link RetrocesConfig#isArxiuVersionat()}), la versió actual
	 * ({@code arxiuVersio}); sense, el contingut descarregat. No es pot si l'Arxiu falla (l'expedient hi ha d'estar
	 * obert, perquè el document s'hi modificarà just després);</li>
	 * <li>fora de l'Arxiu: el contingut, si no supera el màxim (sense màxim amb el retrocés al sistema de
	 * fitxers).</li>
	 * </ul>
	 */
	private String estatAnteriorDocument(Expedient expedient, DocumentStore documentStore, int maxBytes) {
		String motiu = motiuDocumentNoRestaurable(documentStore);
		if (motiu != null) {
			return null;
		}
		Map<String, Object> metadades = metadadesDocument(documentStore, true);
		if (documentStore.getArxiuUuid() != null && !documentStore.getArxiuUuid().isEmpty()) {
			try {
				if (config.isArxiuVersionat()) {
					es.caib.pluginsib.arxiu.api.Document actual = pluginHelper.arxiuDocumentInfo(
							documentStore.getArxiuUuid(), null, false, false);
					if (actual == null || actual.getVersio() == null) {
						return null;
					}
					metadades.put(CLAU_ARXIU_VERSIO, actual.getVersio());
				} else {
					es.caib.pluginsib.arxiu.api.Document actual = pluginHelper.arxiuDocumentInfo(
							documentStore.getArxiuUuid(), null, true, false);
					byte[] contingut = actual != null && actual.getContingut() != null ? actual.getContingut().getContingut() : null;
					if (contingut == null || contingut.length > maxBytes) {
						return null;
					}
					metadades.put("contingut", Base64.getEncoder().encodeToString(contingut));
					metadades.put(CLAU_CONTENT_TYPE, actual.getContingut().getTipusMime());
				}
			} catch (RuntimeException ex) {
				log.warn("Retrocés: no s'ha pogut desar l'estat anterior del document {} de l'Arxiu: {}",
						documentStore.getId(), ex.getMessage());
				return null;
			}
			return escriure(metadades);
		}
		if (documentStore.getArxiuContingut() != null && documentStore.getArxiuContingut().length > maxBytes) {
			return null;
		}
		return escriure(metadades);
	}

	/** Índex de les versions dels documents que desa l'operació ({@link RetrocesDocument}). */
	private void desarVersionsDocuments(Expedient expedient, RetrocesOperacio retroces, List<RetrocesDelta> deltes) {
		for (RetrocesDelta delta : deltes) {
			if (delta.getT() != RetrocesDelta.Tipus.DOCUMENT_CONTINGUT || delta.isNr() || delta.getA() == null) {
				continue;
			}
			Map<String, Object> metadades = llegirMetadades(delta.getA());
			RetrocesDocument versio = new RetrocesDocument();
			versio.setExpedientId(expedient.getId());
			versio.setDocumentStoreId(Long.valueOf(delta.getC()));
			versio.setAccioId(retroces.getAccioId());
			versio.setData(retroces.getData());
			Object arxiuVersio = metadades.get(CLAU_ARXIU_VERSIO);
			versio.setOrigen(arxiuVersio != null ? RetrocesDocument.Origen.ARXIU : RetrocesDocument.Origen.HELIUM);
			versio.setArxiuVersio(arxiuVersio != null ? arxiuVersio.toString() : null);
			Object nom = metadades.get("arxiuNom");
			versio.setArxiuNom(nom != null ? abreujarNom(nom.toString()) : null);
			retrocesDocumentRepository.save(versio);
		}
	}

	private static String abreujarNom(String nom) {
		return nom.length() > 255 ? nom.substring(0, 255) : nom;
	}

	/** Metadades d'un estat anterior de document (JSON de {@link #metadadesDocument}); buit si no es pot llegir. */
	@SuppressWarnings("unchecked")
	public static Map<String, Object> llegirMetadades(String json) {
		if (json == null) {
			return new LinkedHashMap<>();
		}
		try {
			return MAPPER.readValue(json, LinkedHashMap.class);
		} catch (Exception ex) {
			return new LinkedHashMap<>();
		}
	}

	/** Metadada de l'estat anterior d'un document: versió de l'Arxiu. */
	public static final String CLAU_ARXIU_VERSIO = "arxiuVersio";
	/** Metadada de l'estat anterior d'un document: tipus MIME del contingut descarregat de l'Arxiu. */
	public static final String CLAU_CONTENT_TYPE = "contentType";

	/**
	 * Per què no es pot tornar a una versió anterior del document (signat, registrat o notificat: el contingut ja
	 * s'ha fet servir fora de Helium), o null.
	 */
	public String motiuDocumentNoRestaurable(DocumentStore documentStore) {
		if (documentStore.isSignat()) {
			return "El document està signat.";
		}
		if (documentStore.getRegistreNumero() != null) {
			return "El document està registrat.";
		}
		if (documentStore.getId() != null && documentNotificacioRepository.countByDocumentId(documentStore.getId()) > 0) {
			return "El document s'ha notificat.";
		}
		return null;
	}

	/** Després de pujar un document a l'Arxiu: versió que hi ha deixat l'operació (per detectar canvis posteriors). */
	public void documentArxiuActualitzat(Expedient expedient, DocumentStore documentStore, String versio) {
		OperacioExpedient operacio = operacio(expedient);
		if (operacio != null && documentStore.getId() != null && versio != null) {
			operacio.registrarVersioArxiu(documentStore.getId(), versio);
		}
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Tancament de la transacció

	public void tancar(OperacioContext context) {
		for (OperacioExpedient operacio : context.getOperacions().values()) {
			long inici = System.nanoTime();
			try {
				tancar(operacio);
			} catch (Exception ex) {
				log.error("No s'ha pogut desar l'auditoria i el retrocés de l'operació (expedientId={})",
						operacio.getExpedientId(), ex);
			}
			if (metricRegistry != null) {
				metricRegistry.timer(MetricRegistry.name(RetrocesHelper.class, "captura"))
					.update(System.nanoTime() - inici, TimeUnit.NANOSECONDS);
			}
		}
	}

	private void tancar(OperacioExpedient operacio) {
		Expedient expedient = expedientRepository.findById(operacio.getExpedientId()).orElse(null);
		if (expedient == null) {
			// Esborrat dins la mateixa transacció
			return;
		}
		List<String> campsModificats = new ArrayList<>();
		if (operacio.getCampsExpedient() != null) {
			Map<String, String> ara = campsExpedient(expedient);
			for (Map.Entry<String, String> camp : operacio.getCampsExpedient().entrySet()) {
				String abans = camp.getValue();
				String despres = ara.get(camp.getKey());
				if (Objects.equals(abans, despres)) {
					continue;
				}
				campsModificats.add(camp.getKey());
				if (CAMP_DATA_FI.equals(camp.getKey())) {
					// Finalitzar l'expedient no es pot desfer restaurant un camp: s'ha de desfinalitzar. Excepte quan
					// el procés principal arriba al seu event de fi: el retrocés temporal el reactiva i desfà la data
					// de fi (RetrocesExecucioHelper), i aquesta reactivació tampoc no bloqueja
					if (!finalitzacioReversible(operacio, abans, despres)) {
						operacio.setBloquejant(true);
					}
				} else if (operacio.isRetrocesActiu()) {
					RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.EXPEDIENT, null, null, camp.getKey());
					delta.setE(true);
					delta.setA(abans);
					delta.setH(hash(despres));
					operacio.getDeltes().put(delta.getClau(), delta);
				}
			}
		}
		if (operacio.isRetrocesActiu()) {
			completarDeltes(operacio, expedient);
		}
		if (operacio.getArrel() == null) {
			if (!operacio.teCanvis() && campsModificats.isEmpty() && operacio.getPunts().isEmpty()) {
				return;
			}
			AuditoriaAccio automatica = new AuditoriaAccio(
					expedient,
					usuariActual(),
					expedient.getProcessInstanceId(),
					AuditoriaAccioTipus.PROCES_EXECUCIO_AUTOMATICA);
			automatica.setProcessInstanceId(expedient.getProcessInstanceId());
			omplirAuditoria(automatica, expedient, operacio);
			operacio.setArrel(auditoriaAccioRepository.save(automatica));
		}
		AuditoriaAccio arrel = operacio.getArrel();
		arrel.setResumCanvis(resum(expedient, operacio, campsModificats));
		for (String nom : operacio.getPunts()) {
			RetrocesPunt punt = new RetrocesPunt();
			punt.setExpedientId(expedient.getId());
			punt.setAccioId(arrel.getId());
			punt.setAbans(true);
			punt.setNom(nom);
			punt.setUsuari(usuariActual());
			punt.setData(new Date());
			punt.setOrigen(RetrocesPunt.Origen.HANDLER);
			retrocesPuntRepository.save(punt);
		}
		if (!operacio.isRetrocesActiu()) {
			return;
		}
		if (operacio.getDeltes().isEmpty() && operacio.getMotor() == null && operacio.getExtra() == null
				&& operacio.getCompensacions().isEmpty() && !operacio.isBloquejant()) {
			return;
		}
		RetrocesDades dades = operacio.getExtra() != null ? operacio.getExtra() : new RetrocesDades();
		dades.setDeltes(new ArrayList<>(operacio.getDeltes().values()));
		dades.setMotor(operacio.getMotor());
		dades.getCompensacions().addAll(operacio.getCompensacions());
		byte[] blob = comprimir(dades);
		RetrocesOperacio retroces = new RetrocesOperacio();
		retroces.setExpedientId(expedient.getId());
		retroces.setExpedientTipusId(expedient.getTipus().getId());
		retroces.setAccioId(arrel.getId());
		retroces.setData(arrel.getData());
		retroces.setEstat(RetrocesOperacio.Estat.DISPONIBLE);
		retroces.setBloquejant(operacio.isBloquejant());
		retroces.setTemporal(operacio.getMotor() != null
				&& arrel.getAccioTipus() == AuditoriaAccioTipus.TASCA_COMPLETAR);
		retroces.setTeDocuments(dades.getDeltes().stream().anyMatch(d ->
				d.getT() == RetrocesDelta.Tipus.DOCUMENT || d.getT() == RetrocesDelta.Tipus.DOCUMENT_CONTINGUT));
		retroces.setMida(blob.length);
		retroces.setDades(blob);
		retrocesOperacioRepository.save(retroces);
		desarVersionsDocuments(expedient, retroces, dades.getDeltes());
		if (metricRegistry != null) {
			metricRegistry.histogram(MetricRegistry.name(RetrocesHelper.class, "bytes")).update(blob.length);
			metricRegistry.histogram(MetricRegistry.name(RetrocesHelper.class, "bytes", expedient.getTipus().getCodi()))
				.update(blob.length);
		}
	}

	/**
	 * Calcula el hash del que ha deixat l'operació als documents i descarta els deltes que no han canviat res i els
	 * de les variables i documents "No retrocedir valor".
	 */
	private void completarDeltes(OperacioExpedient operacio, Expedient expedient) {
		Map<String, Set<String>> ignorats = new HashMap<>();
		Iterator<RetrocesDelta> it = operacio.getDeltes().values().iterator();
		while (it.hasNext()) {
			RetrocesDelta delta = it.next();
			switch (delta.getT()) {
				case DADA:
					if (ignorat(expedient, delta.getC(), delta.getP(), false, ignorats)
							|| (!delta.isNr() && Objects.equals(hash(delta.getA()), delta.getH()))) {
						it.remove();
					}
					break;
				case DOCUMENT:
					ExpedientDocument enllac = expedientDocumentRepository.findByCodi(
							delta.getC(),
							expedient.getId(),
							delta.getP(),
							delta.getK());
					Long documentStoreId = enllac != null ? enllac.getDocumentStore().getId() : null;
					String actual = documentStoreId != null ? documentStoreId.toString() : null;
					delta.setD(documentStoreId);
					delta.setH(hash(actual));
					if (ignorat(expedient, delta.getC(), delta.getP(), true, ignorats)
							|| Objects.equals(delta.getA(), actual)) {
						it.remove();
					}
					break;
				case DOCUMENT_CONTINGUT:
					Long id = Long.valueOf(delta.getC());
					String[] info = operacio.getDocumentsContingut().get(id);
					if (info != null && ignorat(expedient, info[0], info[1], true, ignorats)) {
						it.remove();
						break;
					}
					DocumentStore documentStore = documentStoreRepository.findById(id).orElse(null);
					delta.setH(hash(documentStore != null ? empremtaDocument(documentStore) : null));
					break;
				default:
					break;
			}
		}
	}

	/**
	 * Escriu els intents fallits a l'auditoria, en una transacció nova (la de l'operació s'ha desfet). Només les
	 * operacions que havien arribat a crear la seva fila d'auditoria.
	 */
	public void registrarErrors(OperacioContext context) {
		for (OperacioExpedient operacio : context.getOperacions().values()) {
			AuditoriaAccio original = operacio.getArrel();
			if (original == null) {
				continue;
			}
			try {
				TransactionTemplate template = new TransactionTemplate(transactionManager);
				template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
				template.executeWithoutResult(status -> {
					Expedient expedient = expedientRepository.findById(operacio.getExpedientId()).orElse(null);
					AuditoriaAccio error = new AuditoriaAccio(
							expedient,
							original.getUsuari(),
							original.getTargetId(),
							original.getAccioTipus());
					error.setProcessInstanceId(original.getProcessInstanceId());
					error.setAccioParams(original.getAccioParams());
					error.setDescripcio(original.getDescripcio());
					error.setOrigen(operacio.getOrigen());
					error.setExecucioMassivaId(operacio.getExecucioMassivaId());
					error.setExpedientTipusId(operacio.getExpedientTipusId());
					error.setEntornId(operacio.getEntornId());
					error.setExpedientNumero(operacio.getExpedientNumero());
					error.setResultat(AuditoriaAccioResultat.ERROR);
					error.setError(operacio.getError() != null
							? operacio.getError()
							: "L'operació no s'ha pogut completar i s'han desfet els canvis.");
					auditoriaAccioRepository.save(error);
				});
			} catch (Exception ex) {
				log.warn("No s'ha pogut registrar l'intent fallit a l'auditoria (expedientId={}): {}",
						operacio.getExpedientId(), ex.getMessage());
			}
		}
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Utilitats

	private OperacioExpedient crearOperacio(Expedient expedient) {
		// Primera modificació de l'expedient en aquesta transacció: no es permet si un altre en té un retrocés en curs
		retrocesEnCursHelper.comprovar(expedient.getId());
		OperacioExpedient operacio = new OperacioExpedient(expedient.getId());
		ExpedientTipus tipus = expedient.getTipus();
		operacio.setExpedientTipusId(tipus != null ? tipus.getId() : null);
		operacio.setEntornId(expedient.getEntorn() != null ? expedient.getEntorn().getId() : null);
		operacio.setExpedientNumero(numeroExpedient(expedient));
		operacio.setProcessInstanceId(expedient.getProcessInstanceId());
		operacio.setRetrocesActiu(config.isActiu(tipus));
		operacio.setValorMaxBytes(config.getValorMaxBytes(tipus));
		operacio.setDocumentMaxBytes(config.getDocumentMaxBytes(tipus));
		operacio.setAuditoriaValors(config.isAuditoriaValors(tipus));
		operacio.setOrigen(OrigenOperacio.getOrigen());
		operacio.setExecucioMassivaId(OrigenOperacio.getExecucioMassivaId());
		operacio.setCampsExpedient(campsExpedient(expedient));
		return operacio;
	}

	private void omplirAuditoria(AuditoriaAccio accioAuditoria, Expedient expedient, OperacioExpedient operacio) {
		if (accioAuditoria.getCategoria() == null) {
			accioAuditoria.setCategoria(AuditoriaAccio.categoriaPer(accioAuditoria.getAccioTipus()));
		}
		accioAuditoria.setOrigen(operacio != null ? operacio.getOrigen() : OrigenOperacio.getOrigen());
		accioAuditoria.setExecucioMassivaId(operacio != null
				? operacio.getExecucioMassivaId()
				: OrigenOperacio.getExecucioMassivaId());
		if (accioAuditoria.getResultat() == null) {
			accioAuditoria.setResultat(AuditoriaAccioResultat.OK);
		}
		if (expedient != null) {
			try {
				accioAuditoria.setExpedientTipusId(expedient.getTipus() != null ? expedient.getTipus().getId() : null);
				accioAuditoria.setEntornId(expedient.getEntorn() != null ? expedient.getEntorn().getId() : null);
				accioAuditoria.setExpedientNumero(numeroExpedient(expedient));
			} catch (Exception ex) {
				log.debug("No s'han pogut desnormalitzar les dades de l'expedient al log: {}", ex.getMessage());
			}
		}
	}

	private void capturarMotor(OperacioExpedient operacio) {
		if (operacio.getMotor() != null || operacio.getProcessInstanceId() == null) {
			return;
		}
		try {
			operacio.setMotor(workflowEngineApi.getEstatMotor(operacio.getProcessInstanceId()));
		} catch (Exception ex) {
			log.warn("No s'ha pogut fer la foto del motor per al retrocés (expedientId={}): {}",
					operacio.getExpedientId(), ex.getMessage());
		}
	}

	/** Les variables i documents "No retrocedir valor" no es capturen ni es restauren. */
	public boolean ignorat(Expedient expedient, String codi, String processInstanceId, boolean document, Map<String, Set<String>> cache) {
		if (codi == null) {
			return false;
		}
		try {
			ExpedientTipus tipus = expedient.getTipus();
			if (tipus.isAmbInfoPropia() || ExpedientTipusTipusEnumDto.ESTAT.equals(tipus.getTipus())) {
				String clau = "T" + document;
				Set<String> codis = cache.computeIfAbsent(clau, c -> Set.copyOf(document
						? documentRepository.findCodisIgnoratsByExpedientTipus(tipus.getId())
						: campRepository.findCodisIgnoratsByExpedientTipus(tipus.getId())));
				return codis.contains(codi);
			}
			String pid = processInstanceId != null ? processInstanceId : expedient.getProcessInstanceId();
			if (pid == null) {
				return false;
			}
			String clau = "P" + pid + document;
			Set<String> codis = cache.computeIfAbsent(clau, c -> {
				String processDefinitionId = workflowEngineApi.getProcessInstance(pid).getProcessDefinitionId();
				DefinicioProces definicioProces = definicioProcesRepository.findByBpmId(processDefinitionId);
				if (definicioProces == null) {
					return Set.of();
				}
				return Set.copyOf(document
						? documentRepository.findCodisIgnoratsByDefinicioProces(definicioProces.getId())
						: campRepository.findCodisIgnoratsByDefinicioProces(definicioProces.getId()));
			});
			return codis.contains(codi);
		} catch (Exception ex) {
			log.debug("No s'ha pogut comprovar si el codi {} és \"No retrocedir valor\": {}", codi, ex.getMessage());
			return false;
		}
	}

	private String resum(Expedient expedient, OperacioExpedient operacio, List<String> campsModificats) {
		StringBuilder resum = new StringBuilder();
		Map<String, Set<String>> ignorats = new HashMap<>();
		if (!operacio.getCodisDades().isEmpty()) {
			resum.append("Dades: ");
			boolean primer = true;
			for (String codi : operacio.getCodisDades()) {
				if (!primer) {
					resum.append(", ");
				}
				primer = false;
				resum.append(codi);
				// Les dades "No retrocedir valor" són sensibles: l'auditoria n'anota el nom, no el valor
				if (operacio.isAuditoriaValors() && operacio.getValorsAuditoria().containsKey(codi)
						&& !ignorat(expedient, codi, operacio.getProcessosValorsAuditoria().get(codi), false, ignorats)) {
					resum.append(" (")
						.append(operacio.getValorsAuditoria().get(codi))
						.append(" → ")
						.append(operacio.getValorsAuditoria().get(codi + "→"))
						.append(")");
				}
			}
		}
		if (!operacio.getCodisDocuments().isEmpty()) {
			if (resum.length() > 0) {
				resum.append(". ");
			}
			resum.append("Documents: ").append(String.join(", ", operacio.getCodisDocuments()));
		}
		if (!campsModificats.isEmpty()) {
			if (resum.length() > 0) {
				resum.append(". ");
			}
			resum.append("Expedient: ").append(String.join(", ", campsModificats));
		}
		return resum.length() > 0 ? resum.toString() : null;
	}

	static final String CAMP_DATA_FI = "dataFi";
	static final String CAMP_ESTAT = "estat";
	static final String CAMP_ESTATS_PREVIS = "estatsPrevis";
	static final String CAMP_UNITAT_ORGANITZATIVA = "unitatOrganitzativa";

	/** Camps de l'expedient que es poden retrocedir, en text. */
	static Map<String, String> campsExpedient(Expedient expedient) {
		Map<String, String> camps = new LinkedHashMap<>();
		camps.put("numero", expedient.getNumero());
		camps.put("titol", expedient.getTitol());
		camps.put("responsableCodi", expedient.getResponsableCodi());
		camps.put("dataInici", expedient.getDataInici() != null ? Long.toString(expedient.getDataInici().getTime()) : null);
		camps.put("comentari", expedient.getComentari());
		camps.put(CAMP_ESTAT, expedient.getEstat() != null ? expedient.getEstat().getId().toString() : null);
		// Expedients per estats: ids dels estats anteriors (pila del botó de tornar a l'estat anterior), separats per comes
		// Buit = null: el primer canvi d'estat hi posa "" (Oracle el desa com a null) i no és cap canvi
		String estatsPrevis = expedient.getEstatsPrevis();
		camps.put(CAMP_ESTATS_PREVIS, estatsPrevis != null && !estatsPrevis.isEmpty() ? estatsPrevis : null);
		camps.put(CAMP_UNITAT_ORGANITZATIVA, expedient.getUnitatOrganitzativa() != null ? expedient.getUnitatOrganitzativa().getCodi() : null);
		camps.put("geoPosX", expedient.getGeoPosX() != null ? expedient.getGeoPosX().toString() : null);
		camps.put("geoPosY", expedient.getGeoPosY() != null ? expedient.getGeoPosY().toString() : null);
		camps.put("geoReferencia", expedient.getGeoReferencia());
		camps.put("grupCodi", expedient.getGrupCodi());
		camps.put("infoAturat", expedient.getInfoAturat());
		camps.put(CAMP_DATA_FI, expedient.getDataFi() != null ? Long.toString(expedient.getDataFi().getTime()) : null);
		return camps;
	}

	/** Metadades (i contingut, si es demana i és a la base de dades) d'un document, per restaurar-lo. */
	static Map<String, Object> metadadesDocument(DocumentStore documentStore, boolean ambContingut) {
		Map<String, Object> camps = new LinkedHashMap<>();
		camps.put("dataDocument", documentStore.getDataDocument() != null ? documentStore.getDataDocument().getTime() : null);
		camps.put("dataModificacio", documentStore.getDataModificacio() != null ? documentStore.getDataModificacio().getTime() : null);
		camps.put("adjuntTitol", documentStore.getAdjuntTitol());
		camps.put("arxiuNom", documentStore.getArxiuNom());
		camps.put("signat", documentStore.isSignat());
		camps.put("documentValid", documentStore.isDocumentValid());
		camps.put("documentError", documentStore.getDocumentError());
		camps.put("ntiOrigen", documentStore.getNtiOrigen() != null ? documentStore.getNtiOrigen().name() : null);
		camps.put("ntiEstadoElaboracion", documentStore.getNtiEstadoElaboracion() != null ? documentStore.getNtiEstadoElaboracion().name() : null);
		camps.put("ntiTipoDocumental", documentStore.getNtiTipoDocumental() != null ? documentStore.getNtiTipoDocumental().name() : null);
		camps.put("ntiIdDocumentoOrigen", documentStore.getNtiIdDocumentoOrigen());
		camps.put("ntiNombreFormato", documentStore.getNtiNombreFormato() != null ? documentStore.getNtiNombreFormato().name() : null);
		if (ambContingut && documentStore.getArxiuContingut() != null) {
			camps.put("contingut", Base64.getEncoder().encodeToString(documentStore.getArxiuContingut()));
		}
		return camps;
	}

	/** Empremta del que identifica una versió d'un document (per detectar si s'ha modificat després). */
	static String empremtaDocument(DocumentStore documentStore) {
		return (documentStore.getDataModificacio() != null ? documentStore.getDataModificacio().getTime() : "")
				+ "|" + documentStore.getArxiuNom()
				+ "|" + (documentStore.getArxiuContingut() != null ? documentStore.getArxiuContingut().length : -1)
				+ "|" + documentStore.isSignat();
	}

	static String numeroExpedient(Expedient expedient) {
		try {
			String numero = expedient.getNumeroIdentificador();
			return numero != null ? numero : expedient.getNumero();
		} catch (Exception ex) {
			return expedient.getNumero();
		}
	}

	static String usuariActual() {
		try {
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			if (auth != null && auth.getName() != null) {
				return auth.getName();
			}
		} catch (Exception ex) {
			// sense usuari
		}
		return USUARI_SISTEMA;
	}

	/** Hash curt d'un valor; "-" si no n'hi ha. */
	public static String hash(String valor) {
		if (valor == null) {
			return "-";
		}
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().withoutPadding().encodeToString(digest).substring(0, 22);
		} catch (NoSuchAlgorithmException ex) {
			return Integer.toHexString(valor.hashCode());
		}
	}

	/** Text curt per mostrar el valor d'una variable (DadesValor en JSON). */
	public static String resumValorDada(String json) {
		return resumValorDada(json, 200);
	}

	/** Valor d'una variable (DadesValor en JSON) en text, retallat a {@code max} caràcters. */
	public static String resumValorDada(String json, int max) {
		if (json == null) {
			return "—";
		}
		try {
			JsonNode node = MAPPER.readTree(json);
			if (node == null || node.isNull()) {
				return "";
			}
			JsonNode valor = node.get("v");
			String text = valor == null || valor.isNull() ? "" : (valor.isValueNode() ? valor.asText() : valor.toString());
			return text.length() > max ? text.substring(0, max) + "…" : text;
		} catch (IOException ex) {
			return json.length() > max ? json.substring(0, max) + "…" : json;
		}
	}

	static String escriure(Object valor) {
		try {
			return MAPPER.writeValueAsString(valor);
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut convertir a JSON", ex);
		}
	}

	public static byte[] comprimir(RetrocesDades dades) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
			MAPPER.writeValue(gzip, dades);
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut comprimir la informació de retrocés", ex);
		}
		return bytes.toByteArray();
	}

	public static RetrocesDades descomprimir(byte[] blob) {
		if (blob == null || blob.length == 0) {
			return new RetrocesDades();
		}
		try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(blob))) {
			return MAPPER.readValue(gzip, RetrocesDades.class);
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut llegir la informació de retrocés", ex);
		}
	}

}
