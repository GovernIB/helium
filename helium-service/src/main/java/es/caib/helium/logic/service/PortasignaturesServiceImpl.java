package es.caib.helium.logic.service;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;

import es.caib.helium.integracio.plugins.portasignatures.PortafirmesEstatResposta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.engine.WToken;
import es.caib.helium.commons.dto.ConsultesPortafibFiltreDto;
import es.caib.helium.commons.dto.DocumentDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PortafirmesEstatEnum;
import es.caib.helium.commons.dto.PortasignaturesDto;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.commons.utils.MessageHelper;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.ExceptionHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.ExpedientLoggerHelper;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.helper.PluginHelper;
import es.caib.helium.logic.helper.UsuariActualHelper;
import es.caib.helium.logic.intf.service.ExpedientTipusService;
import es.caib.helium.logic.intf.service.PortasignaturesService;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.common.ThreadLocalInfo;
import es.caib.helium.persistence.entity.Alerta;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.Portasignatures;
import es.caib.helium.persistence.repository.AlertaRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.PortasignaturesRepository;
import es.caib.pluginsib.arxiu.api.FirmaPerfil;
import es.caib.pluginsib.arxiu.api.FirmaTipus;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class PortasignaturesServiceImpl implements PortasignaturesService {

	@Autowired private PluginHelper pluginHelper;
	@Autowired private ConversioTipusHelper conversioTipusHelper;
	@Autowired private PaginacioHelper paginacioHelper;
	@Autowired private UsuariActualHelper usuariActualHelper;
	@Autowired private DocumentHelperV3 documentHelperV3;
	@Autowired private ExceptionHelper exceptionHelper;
	@Autowired private ExpedientTipusService expedientTipusService;
	@Autowired private ExpedientLoggerHelper expedientLogHelper;
	@Autowired private ExpedientHelper expedientHelper;
	@Autowired private MessageHelper messageHelper;
	@Autowired private AlertaRepository alertaRepository;
	@Autowired private PortasignaturesRepository portasignaturesRepository;
	@Autowired private DocumentStoreRepository documentStoreRepository;
	@Autowired private ExpedientRepository expedientRepository;
	@Autowired private WorkflowEngineApi workflowEngineApi;

	private List<Integer> idsDocumentsProcessant = new ArrayList<Integer>();

	@Override
	@Transactional(readOnly=true)
	public PaginaDto<PortasignaturesDto> findAmbFiltrePaginat(PaginacioParamsDto paginacioParams, ConsultesPortafibFiltreDto filtreDto) {

		Long entornActualId = null;
		List<Long> tipusPermesos = null;
		//Si ets admin, no es filtra per entorn seleccionat
		if (!usuariActualHelper.isAdministrador()) {

			/**
			 * Si ets admin, no es filtra per entorn seleccionat ni per tipus permesos
			 * Pero si has seleccionat un expedient tipus al filtre, si que es té en compte
			 */
			//Si no ets admin, es filtra per l'entorn del filtre, que es de la sessió.
			entornActualId = filtreDto.getEntornId();
			//També es filtra per els tipus de expedient amb permis admin
			tipusPermesos = new ArrayList<Long>();
			if (entornActualId!=null) {
				List<ExpedientTipusDto> tipusPermisAdmin = expedientTipusService.findAmbEntornPermisConsultar(entornActualId);
				if (tipusPermisAdmin!=null) {
					for (ExpedientTipusDto etDto: tipusPermisAdmin) {
						tipusPermesos.add(etDto.getId());
					}
				}
			}
		}

		//Intentam revertir la conversió del estat que es produirá a ConversioTipusHelper lin 532
		Portasignatures.Transicio transicio = null;
		if (filtreDto.getEstat()!=null) {
			switch (filtreDto.getEstat()) {
			case BLOQUEJAT: break;	//Es queda com esta: Filtra per estat=BLOQUEJAT
			case PENDENT: break;	//Es queda com esta: Filtra per estat=PENDENT
			case SIGNAT:
				//Filtra per estat=PROCESSAT, TRANSCIO=SIGNAT
				filtreDto.setEstat(PortafirmesEstatEnum.PROCESSAT);
				transicio = Portasignatures.Transicio.SIGNAT;
				break;
			case REBUTJAT:
				//Filtra per estat=PROCESSAT, TRANSCIO=REBUTJAT
				filtreDto.setEstat(PortafirmesEstatEnum.PROCESSAT);
				transicio = Portasignatures.Transicio.REBUTJAT;
				break;
			case PROCESSAT: break;	//Es queda com esta: Filtra per estat=PROCESSAT
			case CANCELAT: break;	//Es queda com esta: Filtra per estat=CANCELAT
			case ERROR: break;		//Es queda com esta: Filtra per estat=ERROR
			case ESBORRAT: break;	//Es queda com esta: Filtra per estat=ESBORRAT
			default:
				break;
			}
		}

		Date dataInicial = null;
		if (filtreDto.getDataPeticioIni() != null) {
			// Corregeix la data final per arribar a les 00:00:00h del dia següent.
			Calendar c = new GregorianCalendar();
			c.setTime(filtreDto.getDataPeticioIni());
			c.set(Calendar.HOUR_OF_DAY, 0);
			c.set(Calendar.MINUTE, 0);
			c.set(Calendar.SECOND, 0);
			c.set(Calendar.MILLISECOND, 0);
			dataInicial = c.getTime();
		}

		Date dataFinal = null;
		if (filtreDto.getDataPeticioFi() != null) {
			// Corregeix la data final per arribar a les 00:00:00h del dia següent.
			Calendar c = new GregorianCalendar();
			c.setTime(filtreDto.getDataPeticioFi());
			c.set(Calendar.HOUR_OF_DAY, 23);
			c.set(Calendar.MINUTE, 59);
			c.set(Calendar.SECOND, 59);
			c.set(Calendar.MILLISECOND, 999);
			dataFinal = c.getTime();
		}

		paginacioParams.canviaCamp("tipusExpedientNom", "expedient.tipus.nom");
		paginacioParams.canviaCamp("expedientIdentificador", "expedient.numero");

		// No es pot afegir un array buit a una query HQL
		// https://github.com/GovernIB/helium/issues/2000
		boolean sensePermisos = (tipusPermesos==null || tipusPermesos.isEmpty());
		if(sensePermisos) {
			tipusPermesos = new ArrayList<Long>();
			tipusPermesos.add(0L);
		}

		PaginaDto<PortasignaturesDto> pagina = paginacioHelper.toPaginaDto(
				portasignaturesRepository.findByFiltrePaginat(
						entornActualId == null,
						entornActualId,
						sensePermisos,
						tipusPermesos,
						filtreDto.getTipusId() == null,
						filtreDto.getTipusId(),
						filtreDto.getExpedientId() == null,
						filtreDto.getExpedientId(),
						filtreDto.getNumeroExpedient() == null,
						filtreDto.getNumeroExpedient(),
						filtreDto.getDocumentNom() == null,
						filtreDto.getDocumentNom(),
						filtreDto.getEstat() == null,
						filtreDto.getEstat(),
						transicio == null,
						transicio,
						dataInicial == null,
						dataInicial,
						dataFinal == null,
						dataFinal,
						filtreDto.getDocumentId() == null,
						filtreDto.getDocumentId(),
						paginacioHelper.toSpringDataPageable(paginacioParams)),
						PortasignaturesDto.class);

		for (PortasignaturesDto pf : pagina.getContingut() ) {
			if (filtreDto.getEstat()!=null) {
				pf.setEstat(filtreDto.getEstat().toString());
			}
			DocumentStore document = documentStoreRepository.findById(pf.getDocumentStoreId()).orElse(null);
			String nom = pf.getDocumentNom();
			if (document != null) {
				nom = document.getArxiuNom();
				pf.setDocumentUUID(document.getArxiuUuid());
			}
			pf.setDocumentNom(nom);
		}

		 return pagina;
	}

	@Override
	@Transactional(readOnly=true)
	public PortasignaturesDto findById(Long portafirmesId) throws PermisDenegatException {
		Portasignatures ps = portasignaturesRepository.findById(portafirmesId).orElse(null);
		PortasignaturesDto resultat = conversioTipusHelper.convertir(ps, PortasignaturesDto.class);
		DocumentStore document = documentStoreRepository.findById(resultat.getDocumentStoreId()).orElse(null);
		String nom = resultat.getDocumentNom();
		if (document != null) {
			nom = document.getArxiuNom();
			resultat.setDocumentUUID(document.getArxiuUuid());
		}
		resultat.setDocumentNom(nom);

		return resultat;
	}

	@Override
	@Transactional
	public boolean processarDocumentCallbackPortasignatures(Integer id, boolean rebujat, String motiuRebuig) {
		try {
			Portasignatures portasignatures = portasignaturesRepository.findByDocumentId(id);
			if (portasignatures != null) {
				if (PortafirmesEstatEnum.PENDENT.equals(portasignatures.getEstat())) {
					portasignatures.setDataSignatRebutjat(new Date());
					if (!rebujat) {
						portasignatures.setEstat(PortafirmesEstatEnum.SIGNAT);
						portasignatures.setTransition(Portasignatures.Transicio.SIGNAT);
					} else {
						portasignatures.setEstat(PortafirmesEstatEnum.REBUTJAT);
						portasignatures.setTransition(Portasignatures.Transicio.REBUTJAT);
						portasignatures.setMotiuRebuig(motiuRebuig);
					}
					portasignaturesRepository.save(portasignatures);

					if (!idsDocumentsProcessant.contains(portasignatures.getDocumentId())) {
						idsDocumentsProcessant.add(portasignatures.getDocumentId());
						try {
							processarDocumentPendentPortasignatures(id, portasignatures);
						} finally {
							idsDocumentsProcessant.remove(portasignatures.getDocumentId());
						}
					}

					return true;
				} else if (PortafirmesEstatEnum.ESBORRAT.equals(portasignatures.getEstat())) {
					return true;
				} else if (PortafirmesEstatEnum.PROCESSAT.equals(portasignatures.getEstat())) {
					return true;
				} else {
					log.error("El document rebut al callback (id=" + id + ") no està pendent del callback, el seu estat és " + portasignatures.getEstat());
				}
			} else {
				log.error("El document rebut al callback (id=" + id + ") no s'ha trobat entre els documents enviats al portasignatures");
			}
		} catch (Exception ex) {
			log.error("El document rebut al callback (id=" + id + ") ha produit una excepció al ser processat: " + ex.getMessage());
			log.debug("El document rebut al callback (id=" + id + ") ha produit una excepció al ser processat", ex);
		}
		return false;
	}

	@Override
	@Transactional
	public boolean processarDocumentCallbackPortasignatures(Integer documentId) {
		// Si la petició a Helium està en estat d'error llavors es reintenta el processament
		Portasignatures portasignatures = portasignaturesRepository.findByDocumentId(documentId);
		if (portasignatures != null && PortafirmesEstatEnum.ERROR.equals(portasignatures.getEstat())) {
			return processarDocumentPendentPortasignatures(documentId, portasignatures);
		}
		// Altrament es consulta l'estat al portasignatures i si està signat o rebutjat llavors es processa
		PortafirmesEstatResposta estatResposta = pluginHelper.portafirmesCheckEstat(documentId);
		if (PortafirmesEstatEnum.SIGNAT.equals(estatResposta.getEstat())
				|| PortafirmesEstatEnum.REBUTJAT.equals(estatResposta.getEstat()))
		{
			return processarDocumentCallbackPortasignatures(
					documentId,
					PortafirmesEstatEnum.REBUTJAT.equals(estatResposta.getEstat()),
					estatResposta.getRejectionReason());				
		} else {
			return false;
		}
	}

	@Override
	@Transactional
	public boolean processarDocumentPendentPortasignatures(Integer id) {
		return processarDocumentPendentPortasignatures(id, portasignaturesRepository.findByDocumentId(id));
	}

	private boolean processarDocumentPendentPortasignatures(
		Integer id,
		Portasignatures portasignatures) {
		boolean resposta = false;
		if (portasignatures != null) {
			if (portasignatures.getDataProcessamentPrimer() == null)
				portasignatures.setDataProcessamentPrimer(new Date());
			portasignatures.setDataProcessamentDarrer(new Date());
			DocumentStore documentStore = documentStoreRepository.getReferenceById(portasignatures.getDocumentStoreId());

			// Execució del handler que ha enviat el document. Només es reprèn si està aturada a una receive task
			// esperant la resposta (com el node d'estat de jBPM).
			String tokenId = portasignatures.getTokenId();
			WToken tokenExecucio = tokenId != null ? workflowEngineApi.getTokenById(tokenId) : null;
			WToken token = tokenExecucio != null && tokenExecucio.isReceiveTask() ? tokenExecucio : null;
			// Avís per si el flux no continua: ni receive task ni senyal (es decideix més avall, a cada branca)
			String avisSenseContinuar = tokenId != null && token == null
				? "L'execució " + tokenId + " del document enviat al portasignatures (id=" +
					portasignatures.getDocumentId() + ") no espera a cap receive task (" +
					(tokenExecucio != null ? "és al node " + tokenExecucio.getNodeName() : "ja no existeix") +
					") i la transició no és cap senyal que s'esperi: el document es processa sense continuar el flux"
				: null;
			String processInstanceId;
			if (tokenExecucio != null) {
				processInstanceId = tokenExecucio.getProcessInstanceId();
			} else if (portasignatures.getProcessInstanceId() != null) {
				processInstanceId = portasignatures.getProcessInstanceId();
			} else {
				processInstanceId = documentStore != null ? documentStore.getProcessInstanceId() : null;
			}

			if (documentStore != null) {
				if (PortafirmesEstatEnum.SIGNAT.equals(portasignatures.getEstat()) ||
					(PortafirmesEstatEnum.ERROR.equals(portasignatures.getEstat()) && Portasignatures.Transicio.SIGNAT.equals(portasignatures.getTransition()))) {
					Expedient expedient = portasignatures.getExpedient();
					// Processa els documents signats
					try {
						ThreadLocalInfo.clearProcessInstanceFinalitzatIds();
						expedientLogHelper.afegirLogExpedientPerProces(
							expedient.getId(),
							processInstanceId,
							ExpedientLog.ExpedientLogAccioTipus.PROCES_DOCUMENT_PORTAFIRMES,
							Boolean.toString(true));
						if (portasignatures.getDataSignalIntent() == null)
							portasignatures.setDataSignalIntent(new Date());
						portasignatures.setDataSignalOk(new Date());
						portasignatures.setEstat(PortafirmesEstatEnum.PROCESSAT);

						// Guarda el document
						this.recuperarGuardarDocument(
								expedient,
								portasignatures,
								documentStore);

						boolean senyal = ExpedientTipusTipusEnumDto.FLOW.equals(expedient.getTipus().getTipus())
							&& enviarSenyal(processInstanceId, portasignatures.getTransicioOK());
						if (!senyal && avisSenseContinuar != null)
							log.warn(avisSenseContinuar);
						if (senyal || (token != null && ExpedientTipusTipusEnumDto.FLOW.equals(expedient.getTipus().getTipus()))) {
							// Avança el flux: amb el senyal indicat com a transició o per la transició de la receive task
							if (!senyal)
								workflowEngineApi.signalToken(
									tokenId,
									portasignatures.getTransicioOK());

							//Actualitzem l'estat de l'expedient, ja que si tot el procés de firma i de custòdia
							// ha anat bé, és possible que s'avanci cap al node "fi"
							expedientHelper.verificarFinalitzacioExpedient(
								expedient);
						}
						portasignatures.setErrorCallbackProcessant(null);
						resposta = true;
					} catch (Exception pex) {
						errorProcesPsigna(
							portasignatures,
							exceptionHelper.getMissageFinalCadenaExcepcions(pex));
						log.error("Error al processar el document firmat pel callback (id=" + portasignatures.getDocumentId() + "): " + exceptionHelper.getMissageFinalCadenaExcepcions(pex), pex);
					}
					portasignaturesRepository.save(portasignatures);
				} else if (PortafirmesEstatEnum.REBUTJAT.equals(portasignatures.getEstat()) ||
					(PortafirmesEstatEnum.ERROR.equals(portasignatures.getEstat()) && Portasignatures.Transicio.REBUTJAT.equals(portasignatures.getTransition()))) {
					// Processa els documents rebutjats
					try {
						expedientLogHelper.afegirLogExpedientPerProces(
							portasignatures.getExpedient().getId(),
							processInstanceId,
							ExpedientLog.ExpedientLogAccioTipus.PROCES_DOCUMENT_PORTAFIRMES,
							Boolean.toString(false));
						Expedient expedientKo = portasignatures.getExpedient();
						boolean senyal = expedientKo != null
							&& ExpedientTipusTipusEnumDto.FLOW.equals(expedientKo.getTipus().getTipus())
							&& enviarSenyal(processInstanceId, portasignatures.getTransicioKO());
						if (!senyal && avisSenseContinuar != null)
							log.warn(avisSenseContinuar);
						if (senyal || token != null) {

							Expedient expedient = expedientKo;
							if (expedient == null) {
								WProcessInstance rootProcessInstance = workflowEngineApi.getRootProcessInstance(
									token.getProcessInstanceId());
								expedient = expedientRepository.findByProcessInstanceId(rootProcessInstance.getId());
							}

							if (ExpedientTipusTipusEnumDto.FLOW.equals(expedient.getTipus().getTipus())) {
								if (!senyal)
									workflowEngineApi.signalToken(
										tokenId,
										portasignatures.getTransicioKO());

								//Actualitzem l'estat de l'expedient, ja que si tot el procés de firma i de custòdia
								// ha anat malament també és possible que s'avanci cap al node "fi"
								expedientHelper.verificarFinalitzacioExpedient(
									expedient);
							}
						}
						portasignatures.setEstat(PortafirmesEstatEnum.PROCESSAT);
						portasignatures.setErrorCallbackProcessant(null);
						resposta = true;
					} catch (Exception ex) {
						errorProcesPsigna(
							portasignatures,
							exceptionHelper.getMissageFinalCadenaExcepcions(ex));
						log.error("Error al processar el document rebutjat pel callback (id=" + portasignatures.getDocumentId() + ")", ex);
					}
					portasignaturesRepository.save(portasignatures);
				} else {
					String error = "El document de portasignatures (id=" + portasignatures.getDocumentId() + ") no està pendent de processar, està en estat " + portasignatures.getEstat().toString();
					errorProcesPsigna(
						portasignatures,
						error);
					log.error(error);
				}
			} else {
				String error = "El document rebut al callback (id=" + portasignatures.getDocumentId() + ") fa referència a un documentStore inexistent (id=" + portasignatures.getDocumentStoreId() + ")";
				errorProcesPsigna(
					portasignatures,
					error);
				log.error(error);
			}
			List<Portasignatures> ambErrors = portasignaturesRepository.findByExpedientAndEstat(portasignatures.getExpedient(), PortafirmesEstatEnum.ERROR);
			portasignatures.getExpedient().setErrorsIntegracions(!ambErrors.isEmpty());
		} else {
			log.error("El document de portasignatures (id=" + id + ") no s'ha trobat");
		}
		return resposta;
	}

	/** Recupera el document firmat del portasignatures i el guarda al documentStore
	 * @param expedient
	 * @param portasignatures
	 * @param documentStore
	 * @throws Exception
	 */
	private void recuperarGuardarDocument(Expedient expedient, Portasignatures portasignatures, DocumentStore documentStore) throws Exception {
		if (documentStore != null) {
			List<byte[]> signatures = pluginHelper.portasignaturesObtenirSignaturesDocument(expedient, portasignatures.getDocumentId());
			if (signatures != null && signatures.size() == 1) {
				// Guarda la firma asociada al document, es dona per fet que és un PDF
				documentHelperV3.guardarDocumentFirmat(
						documentStore.getProcessInstanceId(),
						documentStore.getId(),
						"document_firmat.pdf",
						"application/pdf",
						FirmaTipus.PADES.name(),
						"TF06",
						FirmaPerfil.EPES.name(),
						signatures.get(0),
						null);
			} else {
				if (signatures == null) {
					throw new Exception(messageHelper.getMessage("error.pluginService.capSignatura"));
				} else {
					throw new Exception(
							"El nombre de signatures del document és de " + signatures.size() + " en comptes de 1");
				}
			}
		} else {
			throw new IllegalStateException(messageHelper.getMessage("error.pluginService.noDisponible"));
		}
	}

	private void errorProcesPsigna(
		Portasignatures portasignatures,
		String errorCallback) {
		portasignatures.setErrorCallbackProcessant(errorCallback);
		portasignatures.setEstat(PortafirmesEstatEnum.ERROR);
		String expedientResponsable = portasignatures.getExpedient().getResponsableCodi();
		if (expedientResponsable != null) {
			Alerta alerta = new Alerta(
				new Date(),
				expedientResponsable,
				"",
				portasignatures.getExpedient().getEntorn());
			alerta.setExpedient(portasignatures.getExpedient());
			DocumentDto document = documentHelperV3.getDocumentSenseContingut(portasignatures.getDocumentStoreId());
			String causa = null;
			if (document != null)
				causa = "Error al processar resposta del portasignatures per al document \"" + document.getDocumentNom() + "\": " + errorCallback;
			else
				causa = "Error al processar resposta del portasignatures amb id " + portasignatures.getDocumentId();
			if (causa.length() > 255)
				alerta.setCausa(causa.substring(0, 248) + "[...]");
			else
				alerta.setCausa(causa);
			alertaRepository.save(alerta);
		}
	}

	/**
	 * Si la transició de tornada és l'id (o el nom) d'un senyal que algun event de captura de l'expedient espera,
	 * l'envia. Així el procés pot esperar la resposta amb events de senyal en lloc d'una receive task.
	 */
	private boolean enviarSenyal(String processInstanceId, String transicio) {
		if (processInstanceId == null || transicio == null || transicio.isBlank()) {
			return false;
		}
		try {
			return workflowEngineApi.enviarSenyal(processInstanceId, transicio);
		} catch (Exception ex) {
			log.warn("No s'ha pogut enviar el senyal '" + transicio + "' a la instància " + processInstanceId, ex);
			return false;
		}
	}
}
