	/**
 *
 */
package es.caib.helium.logic.service;

import es.caib.helium.logic.retroces.AuditoriaConsultaHelper;
import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

import javax.activation.MimetypesFileTypeMap;
import javax.annotation.PostConstruct;
import javax.annotation.Resource;

import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.acls.domain.BasePermission;
import org.springframework.security.acls.model.Permission;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.google.common.base.Strings;
import com.itextpdf.text.pdf.AcroFields;
import com.itextpdf.text.pdf.PdfReader;

import es.caib.helium.commons.config.PropertyConfig;
import es.caib.helium.commons.dto.AnotacioAnnexEstatEnumDto;
import es.caib.helium.commons.dto.AnotacioDto;
import es.caib.helium.commons.dto.ArxiuDetallDto;
import es.caib.helium.commons.dto.ArxiuDto;
import es.caib.helium.commons.dto.ArxiuEstat;
import es.caib.helium.commons.dto.ArxiuFirmaDto;
import es.caib.helium.commons.dto.ArxiuFirmaValidacioDetallDto;
import es.caib.helium.commons.dto.DadesEnviamentDto;
import es.caib.helium.commons.dto.DadesEnviamentDto.EntregaPostalTipus;
import es.caib.helium.commons.dto.DadesNotificacioDto;
import es.caib.helium.commons.dto.DocumentDto;
import es.caib.helium.commons.dto.DocumentFinalitzarDto;
import es.caib.helium.commons.dto.DocumentInfoDto;
import es.caib.helium.commons.dto.DocumentListDto;
import es.caib.helium.commons.dto.DocumentStoreDto;
import es.caib.helium.commons.dto.ExpedientDocumentDto;
import es.caib.helium.commons.dto.ExpedientDto;
import es.caib.helium.commons.dto.ExpedientFinalitzarDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.FirmaResultatDto;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.dto.IntegracioAccioTipusEnumDto;
import es.caib.helium.commons.dto.IntegracioParametreDto;
import es.caib.helium.commons.dto.InteressatTipusEnumDto;
import es.caib.helium.commons.dto.NtiEstadoElaboracionEnumDto;
import es.caib.helium.commons.dto.NtiOrigenEnumDto;
import es.caib.helium.commons.dto.NtiTipoDocumentalEnumDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PaginacioParamsDto.OrdreDireccioDto;
import es.caib.helium.commons.dto.PaginacioParamsDto.OrdreDto;
import es.caib.helium.commons.dto.PersonaDto;
import es.caib.helium.commons.dto.PortafirmesCarrecDto;
import es.caib.helium.commons.dto.PortafirmesFluxBlocDto;
import es.caib.helium.commons.dto.PortafirmesSimpleTipusEnumDto;
import es.caib.helium.commons.dto.PortafirmesTipusEnumDto;
import es.caib.helium.commons.dto.PortasignaturesDto;
import es.caib.helium.commons.dto.RespostaValidacioSignaturaDto;
import es.caib.helium.commons.dto.document.DocumentDetallDto;
import es.caib.helium.commons.dto.document.NtiDetallDto;
import es.caib.helium.commons.dto.document.PsignaDetallDto;
import es.caib.helium.commons.dto.document.RegistreDetallDto;
import es.caib.helium.commons.dto.document.SignaturaDetallDto;
import es.caib.helium.commons.dto.document.SignaturaValidacioDetallDto;
import es.caib.helium.commons.dto.regles.CampFormProperties;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.commons.exception.SistemaExternException;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.commons.utils.PdfUtils;
import es.caib.helium.commons.utils.StringUtilsHelium;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.ExpedientDocumentHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.AuditoriaAccioHelper;
import es.caib.helium.logic.helper.MonitorIntegracioHelper;
import es.caib.helium.logic.helper.NotificacioHelper;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.helper.PluginHelper;
import es.caib.helium.logic.helper.TascaHelper;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.logic.intf.service.ExpedientDocumentService;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.logic.regles.ReglaHelper;
import es.caib.helium.logic.security.ExtendedPermission;
import es.caib.helium.persistence.entity.Anotacio;
import es.caib.helium.persistence.entity.AnotacioAnnex;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.Document;
import es.caib.helium.persistence.entity.DocumentNotificacio;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.Interessat;
import es.caib.helium.persistence.entity.PeticioPinbal;
import es.caib.helium.persistence.entity.Portasignatures;
import es.caib.helium.persistence.repository.AnotacioRepository;
import es.caib.helium.persistence.repository.DocumentNotificacioRepository;
import es.caib.helium.persistence.repository.DocumentRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.EstatRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.InteressatRepository;
import es.caib.helium.persistence.repository.PeticioPinbalRepository;
import es.caib.helium.persistence.repository.PortasignaturesRepository;
import es.caib.pluginsib.arxiu.api.ContingutArxiu;
import es.caib.pluginsib.arxiu.api.DocumentMetadades;
import es.caib.pluginsib.arxiu.api.Firma;


/**
 * Implementació dels mètodes del servei ExpedientDocumentService.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class ExpedientDocumentServiceImpl implements ExpedientDocumentService {

	@org.springframework.beans.factory.annotation.Autowired
	private AuditoriaConsultaHelper auditoriaConsultaHelper;
	@org.springframework.beans.factory.annotation.Autowired
	@org.springframework.context.annotation.Lazy
	private es.caib.helium.logic.retroces.RetrocesExecucioHelper retrocesExecucioHelper;

	private static List<Long> currentlyMigratingDocuments = Collections.synchronizedList(new ArrayList<Long>());

	private ExpedientDocumentService self;
	@Autowired
	private ApplicationContext applicationContext;
	@Resource
	private DocumentRepository documentRepository;
	@Resource
	private DocumentStoreRepository documentStoreRepository;
	@Resource
	private DocumentNotificacioRepository documentNotificacioRepository;
	@Resource
	private PortasignaturesRepository portasignaturesRepository;
	@Resource
	private InteressatRepository interessatRepository;
	@Resource
	private PaginacioHelper paginacioHelper;
	@Resource
	private AnotacioRepository anotacioRepository;
	@Resource
	private PeticioPinbalRepository peticioPinbalRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private EstatRepository estatRepository;
	@Resource
	private PluginHelper pluginHelper;
	@Resource
	private ExpedientHelper expedientHelper;
	@Resource(name = "documentHelperV3")
	private DocumentHelperV3 documentHelper;
	@Resource
	private TascaHelper tascaHelper;
	@Resource
	private WorkflowEngineApi workflowEnigineApi;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource
	private AuditoriaAccioHelper auditoriaAccioHelper;
	@Resource
	private DocumentHelperV3 documentHelperV3;
	@Resource
	private NotificacioHelper notificacioHelper;
	@Resource
	private ReglaHelper reglaHelper;
	@Resource
	private ExpedientDocumentHelper expedientDocumentHelper;
	@Resource
	private MonitorIntegracioHelper monitorIntegracioHelper;

	private ConcurrentMap<String, Object> enviamentsInPorcess = new ConcurrentHashMap<String, Object>();

	@PostConstruct
	public void postContruct() {
		self = applicationContext.getBean(ExpedientDocumentService.class);
	}

	@Override
	@Transactional
	public DocumentStoreDto create(
			Long expedientId,
			String processInstanceId,
			String documentCodi,
			Date data,
			String adjuntTitol,
			String arxiuNom,
			byte[] arxiuContingut,
			String arxiuContentType,
			boolean ambFirma,
			boolean firmaSeparada,
			byte[] firmaContingut,
			NtiOrigenEnumDto ntiOrigen,
			NtiEstadoElaboracionEnumDto ntiEstadoElaboracion,
			NtiTipoDocumentalEnumDto ntiTipoDocumental,
			String ntiIdOrigen,
			List<ExpedientDocumentDto> annexosPerNotificar) {
		logger.debug("Crear document a dins l'expedient (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentCodi=" + documentCodi + ", " +
				"data=" + data + ", " +
				"adjuntTitol=" + adjuntTitol + ", " +
				"arxiuNom=" + arxiuNom + ", " +
				"arxiuContingut=" + arxiuContingut + ", " +
				"arxiuContentType=" + arxiuContentType + ", " +
				"ambFirma=" + ambFirma + ", " +
				"firmaSeparada=" + firmaSeparada + ", " +
				"firmaContingut=" + firmaContingut + ", " +
				"ntiOrigen=" + ntiOrigen + ", " +
				"ntiEstadoElaboracion=" + ntiEstadoElaboracion + ", " +
				"ntiTipoDocumental=" + ntiTipoDocumental + ", " +
				"ntiIdOrigen=" + ntiIdOrigen + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		boolean isAdjunt = documentCodi == null;
		AuditoriaAccio accioCrear = auditoriaAccioHelper.registrarAccioProces(
				expedientId,
				processInstanceId,
				isAdjunt ?
						AuditoriaAccioTipus.PROCES_DOCUMENT_ADJUNTAR
						: AuditoriaAccioTipus.PROCES_DOCUMENT_AFEGIR,
				documentCodi);
		// Auditoria: un adjunt no té codi, s'identifica pel títol
		accioCrear.setDescripcio(isAdjunt ? adjuntTitol : documentCodi);


		boolean isValid = true;
		String validationMessage = null;
		PdfReader pdfReader;
		boolean isSignat = false;
		try {
			if(arxiuContentType.equals("application/pdf") && !(firmaSeparada && firmaContingut != null)) {
				pdfReader = new PdfReader(arxiuContingut);
				AcroFields acroFields = pdfReader.getAcroFields();
				List<String> signatures = acroFields.getSignatureNames();
				isSignat = !(signatures == null || signatures.isEmpty());
			}
		} catch (IOException e) {
			logger.error("Error inesperat comprovant firma de document " + arxiuNom + " a expedient amb ID: " + expedientId, e);
		}

		if(isSignat || (firmaSeparada && firmaContingut != null)) {
			ArxiuFirmaValidacioDetallDto firmaValidacio =
				pluginHelper.validaSignaturaObtenirDetalls(arxiuContingut, firmaContingut);
			isValid = firmaValidacio.isValid();
			validationMessage = firmaValidacio.getMessage();
		}

		DocumentStore documentStoreCreat = documentHelper.crearDocument(
				null,
				processInstanceId,
				documentCodi,
				data,
				isAdjunt,
				isAdjunt ? adjuntTitol : null,
				arxiuNom,
				arxiuContingut,
				null, // arxiuUuid
				arxiuContentType,
				ambFirma,
				firmaSeparada,
				firmaContingut,
				ntiOrigen,
				ntiEstadoElaboracion,
				ntiTipoDocumental,
				ntiIdOrigen,
				isValid,
				validationMessage,
				null,
				annexosPerNotificar);


		return conversioTipusHelper.convertir(documentStoreCreat, DocumentStoreDto.class);
	}

	@Override
	@Transactional
	public DocumentStoreDto update(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId,
			Date data,
			String adjuntTitol,
			String arxiuNom,
			byte[] arxiuContingut,
			String arxiuContentType,
			boolean ambFirma,
			boolean firmaSeparada,
			byte[] firmaContingut,
			NtiOrigenEnumDto ntiOrigen,
			NtiEstadoElaboracionEnumDto ntiEstadoElaboracion,
			NtiTipoDocumentalEnumDto ntiTipoDocumental,
			String ntiIdOrigen) {
		logger.debug("Modificar document de l'expedient (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ", " +
				"data=" + data + ", " +
				"adjuntTitol=" + adjuntTitol + ", " +
				"arxiuNom=" + arxiuNom + ", " +
				"arxiuContingut=" + arxiuContingut + ", " +
				"arxiuContentType=" + arxiuContentType + ", " +
				"ambFirma=" + ambFirma + ", " +
				"firmaSeparada=" + firmaSeparada + ", " +
				"firmaContingut=" + firmaContingut + ", " +
				"ntiOrigen=" + ntiOrigen + ", " +
				"ntiEstadoElaboracion=" + ntiEstadoElaboracion + ", " +
				"ntiTipoDocumental=" + ntiTipoDocumental + ", " +
				"ntiIdOrigen=" + ntiIdOrigen + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		DocumentStore documentStore = documentStoreRepository.findByIdAndProcessInstanceId(
				documentStoreId,
				processInstanceId);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		String documentCodi = documentStore.getCodiDocument();
		String arxiuNomAntic = documentStore.getArxiuNom();
		auditoriaAccioHelper.registrarAccioProces(
				expedientId,
				processInstanceId,
				AuditoriaAccioTipus.PROCES_DOCUMENT_MODIFICAR,
				documentCodi);

		DocumentStore documentStoreModificat = documentHelper.actualitzarDocument(
				documentStoreId,
				null,
				processInstanceId,
				data,
				documentStore.isAdjunt() ? adjuntTitol : null,
				arxiuNom,
				arxiuContingut,
				arxiuContentType,
				ambFirma,
				firmaSeparada,
				firmaContingut,
				ntiOrigen,
				ntiEstadoElaboracion,
				ntiTipoDocumental,
				ntiIdOrigen);

		return conversioTipusHelper.convertir(documentStoreModificat, DocumentStoreDto.class);
	}

	@Override
	@Transactional
	public Long guardarDocumentProces(
			String processInstanceId,
			String documentCodi,
			Date data,
			String arxiu,
			byte[] contingut,
			List<ExpedientDocumentDto> annexosPerNotificar) {

		logger.debug("Guardar document procés (" +
				"processInstanceId=" + processInstanceId + ", " +
				"documentCodi=" + documentCodi + ", " +
				"data=" + data + ", " +
				"arxiu=" + arxiu + ")");

		Long documentStoreId = null;

		Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(processInstanceId);
		ExpedientDocumentDto expDocDto = null;
		if(documentCodi != null)
			expDocDto = this.findOneAmbInstanciaProces(expedient.getId(), processInstanceId, documentCodi);

		if(expDocDto != null) {
			documentStoreId = expDocDto.getId();
			this.update(
					expedient.getId(),
					processInstanceId,
					expDocDto.getId(), //Long documentStoreId,
					(data != null ? data : expDocDto.getDataDocument()),
					expDocDto.getAdjuntTitol(), //String adjuntTitol
					arxiu,
					contingut,
					new MimetypesFileTypeMap().getContentType(arxiu),
					false, //boolean ambFirma,
					false, //boolean firmaSeparada,
					null, //byte[] firmaContingut,
					expDocDto.getNtiOrigen(), //NtiOrigenEnumDto ntiOrigen,
					expDocDto.getNtiEstadoElaboracion(), //NtiEstadoElaboracionEnumDto ntiEstadoElaboracion,
					expDocDto.getNtiTipoDocumental(), //NtiTipoDocumentalEnumDto ntiTipoDocumental,
					expDocDto.getNtiIdOrigen() //String ntiIdOrigen
					);
		} else {
			documentStoreId = this.create(
					expedient.getId(),
					processInstanceId,
					documentCodi, // null en el cas dels adjunts
					(data != null ? data : new Date()),
					this.getExtensio(arxiu)!= null && this.getExtensio(arxiu).equals("zip") ? arxiu : null, // Títol en el cas dels adjunts (al crear ja li posa el nom del document)
					arxiu,
					contingut,
					documentHelper.getContentType(arxiu),
					false, //command.isAmbFirma(),
					false, //DocumentTipusFirmaEnumDto.SEPARAT.equals(command.getTipusFirma()),
					null, //firmaContingut,
					null, //command.getNtiOrigen(),
					null, //command.getNtiEstadoElaboracion(),
					null, //command.getNtiTipoDocumental(),
					null,  //command.getNtiIdOrigen()
					annexosPerNotificar).getId();
		}
		return documentStoreId;
	}

	@Override
	@Transactional
	public DadesNotificacioDto notificarDocument(
			Long expedientId,
			Long documentStoreId,
			List<DocumentStoreDto> documentsDinsZip,
			DadesNotificacioDto dadesNotificacioDto,
			Long interessatId,
			Long representantId) {

		// Comprova els permisos
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});

		// Prepara les dades d'enviament
		DadesEnviamentDto dadesEnviamentDto = new DadesEnviamentDto();

		ExpedientTipus expedientTipus = expedient.getTipus();
		dadesNotificacioDto.setEmisorDir3Codi(expedientTipus.getNotibEmisor());
		dadesNotificacioDto.setProcedimentCodi(expedientTipus.getNotibCodiProcediment());
		dadesNotificacioDto.setExpedientId(expedientId);
		dadesNotificacioDto.setDocumentId(documentStoreId);
		dadesNotificacioDto.setEnviamentTipus(dadesNotificacioDto.getEnviamentTipus());

		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null); //OBTENIR PER ID

		if(documentStore.getArxiuUuid() != null) {
			dadesNotificacioDto.setDocumentArxiuUuid(documentStore.getArxiuUuid());
			dadesNotificacioDto.setDocumentArxiuNom(documentStore.getArxiuNom());
		} else {
			/* obtenir document com la descàrrega. */
			ArxiuDto arxiuDto = documentHelperV3.getArxiuPerDocumentStoreId(
				documentStoreId,
				false, //per signar
				true,  //amb segell signatura
				true,  //per notificar
				null); //versió
			dadesNotificacioDto.setDocumentArxiuContingut(arxiuDto.getContingut());
			dadesNotificacioDto.setDocumentArxiuNom(arxiuDto.getNom());
			dadesNotificacioDto.setDocumentArxiuUuid(null);
		}

		//Si es tracta d'un zip amb un llistat de documents, els posem dins annexos
		dadesNotificacioDto.setDocumentsDinsZip(documentsDinsZip);

		// De moment envia només a un interessat titular però es pot crear un enviament per cada titular amb la llista de destinataris
		Interessat interessatEntity	= interessatRepository.findById(interessatId).orElse(null);

		// Afegeix un enviament per interessat a la notificació com a titular de la mateixa
		List<DadesEnviamentDto> enviaments = new ArrayList<DadesEnviamentDto>();

		//Titular
		PersonaDto titular = new PersonaDto();
		titular.setDni(StringUtilsHelium.retallaString(interessatEntity.getDocumentIdent(), 9));
		titular.setCodiDir3(StringUtilsHelium.retallaString(interessatEntity.getDir3Codi(), 9));
		if (InteressatTipusEnumDto.FISICA.equals(interessatEntity.getTipus())) {
			titular.setNom(StringUtilsHelium.retallaString(interessatEntity.getNom(), 30));
		} else {
			//InteressatTipusEnumDto.ADMINISTRACIO OR InteressatTipusEnumDto.JURIDICA
			titular.setRaoSocial(StringUtilsHelium.retallaString(interessatEntity.getRaoSocial(), 30));
			titular.setNom(StringUtilsHelium.retallaString(interessatEntity.getRaoSocial(), 30));
		}
		titular.setLlinatge1(StringUtilsHelium.retallaString(interessatEntity.getLlinatge1(), 30));
		titular.setLlinatge2(StringUtilsHelium.retallaString(interessatEntity.getLlinatge2(), 30));
		titular.setTelefon(StringUtilsHelium.retallaString(interessatEntity.getTelefon(), 16));
		titular.setEmail(StringUtilsHelium.retallaString(interessatEntity.getEmail(), 160));
		titular.setTipus(interessatEntity.getTipus());
		dadesEnviamentDto.setTitular(titular);
		// Destinataris
		List<PersonaDto> destinataris = new ArrayList<PersonaDto>();
		if (representantId != null) {
			Interessat representantEntity = interessatRepository.findById(representantId).orElse(null);
			PersonaDto destinatari = new PersonaDto();
			if (InteressatTipusEnumDto.FISICA.equals(representantEntity.getTipus())) {
				destinatari.setNom(StringUtilsHelium.retallaString(representantEntity.getNom(), 30));
			} else {
				//InteressatTipusEnumDto.ADMINISTRACIO OR InteressatTipusEnumDto.JURIDICA
				destinatari.setRaoSocial(StringUtilsHelium.retallaString(representantEntity.getRaoSocial(), 30));
				destinatari.setNom(StringUtilsHelium.retallaString(representantEntity.getRaoSocial(), 30));

			}
			destinatari.setLlinatge1(StringUtilsHelium.retallaString(representantEntity.getLlinatge1(), 30));
			destinatari.setLlinatge2(StringUtilsHelium.retallaString(representantEntity.getLlinatge2(), 30));
			destinatari.setDni(StringUtilsHelium.retallaString(representantEntity.getDocumentIdent(), 9));
			destinatari.setCodiDir3(StringUtilsHelium.retallaString(representantEntity.getDir3Codi(), 9));
			destinatari.setTelefon(StringUtilsHelium.retallaString(representantEntity.getTelefon(), 16));
			destinatari.setEmail(StringUtilsHelium.retallaString(representantEntity.getEmail(), 160));
			destinatari.setTipus(representantEntity.getTipus());
			destinataris.add(destinatari);
		}
		dadesEnviamentDto.setDestinataris(destinataris);
		// Entrega postal
		if (interessatEntity.isEntregaPostal()) {
			dadesEnviamentDto.setEntregaPostalActiva(false);//(interessatEntity.isEntregaPostal());//Forcem false issue #1675
			dadesEnviamentDto.setEntregaPostalTipus(EntregaPostalTipus.valueOf(interessatEntity.getEntregaTipus().name()));
			dadesEnviamentDto.setEntregaPostalLinea1(interessatEntity.getLinia1());
			dadesEnviamentDto.setEntregaPostalLinea2(interessatEntity.getLinia2());
			if (interessatEntity.getCodiPostal() != null)
				dadesEnviamentDto.setEntregaPostalCodiPostal(interessatEntity.getCodiPostal());
			else
				dadesEnviamentDto.setEntregaPostalCodiPostal("00000");
		}
		// Entrega DEH
		if (interessatEntity.isEntregaDeh()) {
			dadesEnviamentDto.setEntregaDehActiva(interessatEntity.isEntregaDeh());
			dadesEnviamentDto.setEntregaDehProcedimentCodi(expedientTipus.getNtiClasificacion());
			dadesEnviamentDto.setEntregaDehObligat(interessatEntity.isEntregaDehObligat());
		}
		dadesEnviamentDto.setServeiTipusEnum(dadesNotificacioDto.getServeiTipusEnum());
		enviaments.add(dadesEnviamentDto);
		dadesNotificacioDto.setEnviaments(enviaments);
		// Notifica i guarda la informació
		DocumentNotificacio notificacio = notificacioHelper.altaNotificacio(expedient, dadesNotificacioDto);

		return notificacioHelper.toDadesNotificacioDto(notificacio, expedient.isArxiuActiu());
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void delete(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		logger.debug("Esborra un document de l'instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		DocumentStore documentStore = documentStoreRepository.getReferenceById(documentStoreId);
		String procesId = processInstanceId != null ? processInstanceId : expedient.getProcessInstanceId();
		// L'operació (abans d'esborrar, perquè el canvi hi pengi i no quedi com a execució automàtica)
		AuditoriaAccio accioAuditoria = auditoriaAccioHelper.registrarAccioProces(
				expedient.getId(),
				procesId,
				AuditoriaAccioTipus.PROCES_DOCUMENT_ESBORRAR,
				documentStore.getCodi());
		accioAuditoria.setDescripcio(documentStore.isAdjunt() && documentStore.getAdjuntTitol() != null
				? documentStore.getAdjuntTitol()
				: documentStore.getCodi());
		documentHelperV3.esborrarDocument(
				null,
				procesId,
				documentStoreId);
	}

	@Override
	@Transactional(readOnly = true)
	public es.caib.helium.commons.dto.DocumentVersionsRetrocesDto findVersionsRetroces(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, true, false, false, false);
		DocumentStore documentStore = documentDeLExpedient(expedient, documentStoreId);
		return retrocesExecucioHelper.versionsDocument(expedient, documentStore);
	}

	@Override
	@Transactional(readOnly = true)
	public ArxiuDto arxiuFindVersioRetroces(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId,
			Long accioId) {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, true, false, false, false);
		DocumentStore documentStore = documentDeLExpedient(expedient, documentStoreId);
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, documentStoreId.toString(),
				documentStore.getCodi() + " (versió anterior)");
		return retrocesExecucioHelper.contingutVersio(expedient, documentStore, accioId);
	}

	@Override
	@Transactional
	public void restaurarVersioRetroces(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId,
			Long accioId) {
		logger.debug("Restaura una versió anterior del document (expedientId=" + expedientId
				+ ", documentStoreId=" + documentStoreId + ", accioId=" + accioId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		DocumentStore documentStore = documentDeLExpedient(expedient, documentStoreId);
		retrocesExecucioHelper.restaurarVersio(expedient, documentStore, accioId);
	}

	/** Document d'alguna instància de procés de l'expedient. */
	private DocumentStore documentDeLExpedient(Expedient expedient, Long documentStoreId) {
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(DocumentStore.class, documentStoreId);
		}
		expedientHelper.comprovarInstanciaProces(expedient, documentStore.getProcessInstanceId());
		return documentStore;
	}

    @Override
	@Transactional(readOnly = true)
	public ExpedientFinalitzarDto findDocumentsFinalitzar(Long expedientId) throws Exception {

    	ExpedientFinalitzarDto expedientFinalitzarDto = new ExpedientFinalitzarDto();
    	List<DocumentFinalitzarDto> resultat =	new ArrayList<DocumentFinalitzarDto>();
    	List<DocumentFinalitzarDto> pendents =	new ArrayList<DocumentFinalitzarDto>();

		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false, //permís de escritura, el mateix que per mostrar el botó de finalitzar
				false,
				false);

		expedientFinalitzarDto.setExpedient(conversioTipusHelper.convertir(expedient, ExpedientDto.class));

		if (expedientFinalitzarDto.getExpedient().getDataFi()!=null) {
			throw new Exception ("L'expedient ja està finalitzat.");
		}

		if (!expedient.isArxiuActiu() || expedient.getArxiuUuid() == null) {
			expedientFinalitzarDto.setExpedientNti(true);
			return expedientFinalitzarDto;
		}

		//1.- Obtenim la llista inicial de documents del proces principal / subprocessos
    	if (ExpedientTipusTipusEnumDto.ESTAT.equals(expedient.getTipus().getTipus())) {

    		List<Portasignatures> pendentsFirma = pluginHelper.findPendentsPortasignaturesPerProcessInstanceId(expedient.getProcessInstanceId());

			if (pendentsFirma!=null && pendentsFirma.size()>0) {
				//Si hi ha documents pendents de firma no fa falta anar a cercar els documents
				expedientFinalitzarDto.setPendentsFirma(true);
				for (Portasignatures p: pendentsFirma) {
					DocumentFinalitzarDto dpf = new DocumentFinalitzarDto();
					DocumentStore sdPf = documentStoreRepository.findById(p.getDocumentStoreId()).orElse(null);
					dpf.setArxiuNom(sdPf.getArxiuNom());
					dpf.setDocumentCodi(sdPf.getCodiDocument());
					dpf.setAnotacioDesc((p.getEstat()!=null?p.getEstat().toString():"")+(p.getTransition()!=null?" "+p.getTransition().toString():""));
					pendents.add(dpf);
				}
			} else {

	    		List<DocumentListDto> documentsExpEstat = findDocumentsExpedient(expedientId, null, true, new PaginacioParamsDto());
				for (DocumentListDto ed: documentsExpEstat) {
					ArxiuEstat arxiuEstat = null;
					if (ed.getId() != null && ed.getArxiuUuid()!=null && !"".equals(ed.getArxiuUuid())) {
						ArxiuDetallDto arxiuDetallDto = getArxiuDetall(expedientId, expedient.getProcessInstanceId(), ed.getId());
						if (arxiuDetallDto!=null) {
							arxiuEstat = arxiuDetallDto.getArxiuEstat();
						}
					}
					if (ed.getId()!=null && (!ed.isSignat() || arxiuEstat==null || arxiuEstat.equals(ArxiuEstat.ESBORRANY))) {
						DocumentFinalitzarDto aux = conversioTipusHelper.convertir(ed, DocumentFinalitzarDto.class);
						if (aux.getDocumentCodi()==null) {
							aux.setDocumentCodi(ed.getNom());
						}
						aux.setArxiuEstat(arxiuEstat);
						resultat.add(aux);
					}
				}
			}
    	} else {

    		List<InstanciaProcesDto> arbreProcessos = expedientHelper.getArbreInstanciesProces(expedient.getProcessInstanceId());

    		for (InstanciaProcesDto instanciaProces : arbreProcessos) {

				List<Portasignatures> pendentsFirma = pluginHelper.findPendentsPortasignaturesPerProcessInstanceId(instanciaProces.getId());

				if (pendentsFirma!=null && pendentsFirma.size()>0) {
					//Si hi ha documents pendents de firma no fa falta anar a cercar els documents
					expedientFinalitzarDto.setPendentsFirma(true);

					for (Portasignatures p: pendentsFirma) {
						DocumentFinalitzarDto dpf = new DocumentFinalitzarDto();
						DocumentStore sdPf = documentStoreRepository.findById(p.getDocumentStoreId()).orElse(null);
						if(sdPf!=null) {
							dpf.setArxiuNom(sdPf.getArxiuNom());
							dpf.setDocumentCodi(sdPf.getCodiDocument());
							dpf.setAnotacioDesc((p.getEstat()!=null?p.getEstat().toString():"")+(p.getTransition()!=null?" "+p.getTransition().toString():""));
							pendents.add(dpf);
						}
					}
				} else {

    				List<ExpedientDocumentDto> documentsExpedientDto = findAmbInstanciaProces(expedient.getId(), instanciaProces.getId());
    				if (documentsExpedientDto!=null) {
    					for (ExpedientDocumentDto ed: documentsExpedientDto) {
    						ArxiuEstat arxiuEstat = null;
    						if (ed.getArxiuUuid()!=null && !"".equals(ed.getArxiuUuid())) {
    							ArxiuDetallDto arxiuDetallDto = getArxiuDetall(expedientId, instanciaProces.getId(), ed.getId());
    							if (arxiuDetallDto!=null) {
    								arxiuEstat = arxiuDetallDto.getArxiuEstat();
    							}
    						}
    						if (ed.getId()!=null && (!ed.isSignat() || arxiuEstat==null || arxiuEstat.equals(ArxiuEstat.ESBORRANY))) {
	    						DocumentFinalitzarDto aux = conversioTipusHelper.convertir(ed, DocumentFinalitzarDto.class);
	    						//documentNom (conversor) > documentCodi > titol > nomArxiu
	    						if (aux.getDocumentCodi()==null) {
	    							aux.setDocumentCodi(ed.getDocumentCodi());
		    						if (aux.getDocumentCodi()==null) {
		    							aux.setDocumentCodi(ed.getAdjuntTitol());
		        						if (aux.getDocumentCodi()==null) {
		        							aux.setDocumentCodi(ed.getArxiuNom());
		        						}
		    						}
	    						}
	    						aux.setArxiuEstat(arxiuEstat);
	    						resultat.add(aux);
    						}
    					}
    				}
				}
    		}
    	}

    	//2.- Obtenim els annexes de les ANOTACIONS, pot ser ja estiguin a la llista anterior o pot ser no
    	List<Anotacio> anotacionsExpedient = anotacioRepository.findByExpedientId(expedientId);
    	List<DocumentFinalitzarDto> docsAux = new ArrayList<DocumentFinalitzarDto>(); //Evitam ConcurrentModificationException
    	if (anotacionsExpedient!=null) {
    		for (Anotacio anotacio: anotacionsExpedient) {
    			if (anotacio.getAnnexos()!=null) {
    				String anotacioDesc = anotacio.getIdentificador();
    				for (AnotacioAnnex anotacioAnnex: anotacio.getAnnexos()) {

    					DocumentFinalitzarDto docIncl = anotacioAnnexJaIncluit(anotacioAnnex, resultat);

    					if (docIncl==null) {
    						//El annex no está incluit als documents del expedient recuperats inicialment
    						//L'afegim en cas de que no estigui signat o no estigui encara mogut al arxiu
    						if (anotacioAnnex.getFirmaTipus()==null ||
    							anotacioAnnex.getEstat()==null ||
    							!AnotacioAnnexEstatEnumDto.MOGUT.equals(anotacioAnnex.getEstat())) {

	    						DocumentFinalitzarDto docAnotacio = conversioTipusHelper.convertir(anotacioAnnex, DocumentFinalitzarDto.class);
	    						docAnotacio.setAnnexAnotacioId(anotacioAnnex.getId());
	    						docAnotacio.setAnotacioDesc(anotacioDesc);
	    						docAnotacio.setArxiuNom(anotacioAnnex.getNom());
	    						docAnotacio.setDocumentCodi(anotacioAnnex.getTitol());
	    						if (docAnotacio.getDocumentCodi()==null) {
	    							docAnotacio.setDocumentCodi(anotacioAnnex.getNom());
	    						}
	    						docAnotacio.setAnotacioAnnexNoMogut(
	    								anotacioAnnex.getEstat()==null ||
	    								!AnotacioAnnexEstatEnumDto.MOGUT.equals(anotacioAnnex.getEstat()));
	    						docAnotacio.setFirmaInvalida(!anotacioAnnex.isDocumentValid());
	    						//No fa falta mirar el estat del arxiu, si no esta incorporat al expedient, no tenim uuid propi de document helium.

//	    						ArxiuEstat arxiuEstat = null;
//	    						if (ed.getArxiuUuid()!=null && !"".equals(ed.getArxiuUuid())) {
//	    							ArxiuDetallDto arxiuDetallDto = getArxiuDetall(expedientId, expedient.getProcessInstanceId(), ed.getId());
//	    							if (arxiuDetallDto!=null) {
//	    								arxiuEstat = arxiuDetallDto.getArxiuEstat();
//	    							}
//	    						}
//	    						aux.setArxiuEstat(arxiuEstat);

	    						docsAux.add(docAnotacio);
    						}
    					} else {
    						docIncl.setAnnexAnotacioId(anotacioAnnex.getId());
    						docIncl.setAnotacioDesc(anotacioDesc);
    						docIncl.setFirmaInvalida(!anotacioAnnex.isDocumentValid());
    						docIncl.setAnotacioAnnexNoMogut(
    								anotacioAnnex.getEstat()==null ||
    								!AnotacioAnnexEstatEnumDto.MOGUT.equals(anotacioAnnex.getEstat()));
    					}
    				}
    			}
    		}
    	}
    	resultat.addAll(docsAux);

    	//3.- Obtenim els documents NOTIFICATS, pot ser ja estiguin a la llista anterior o pot ser no
    	List<DocumentNotificacio> notificacionsExpedient = notificacioHelper.findNotificacionsNotibPerExpedientId(expedientId);
    	docsAux = new ArrayList<DocumentFinalitzarDto>();
    	if (notificacionsExpedient!=null) {
    		for (DocumentNotificacio notificacio: notificacionsExpedient) {
    			if (notificacio.getAnnexos()!=null) {
    				String notifDesc = notificacio.getConcepte();
    				for (DocumentStore notificacioAnnex: notificacio.getAnnexos()) {
    					if (!notificacioAnnex.isSignat()) {
	    					DocumentFinalitzarDto docIncl = notificacioAnnexJaIncluit(notificacioAnnex, resultat);
	    					if (docIncl==null) {
	    						DocumentFinalitzarDto docNotificat = conversioTipusHelper.convertir(notificacioAnnex, DocumentFinalitzarDto.class);
	    						docNotificat.setNotificacioId(notificacioAnnex.getId());
	    						docNotificat.setNotificacioDesc(notifDesc);
	    						docNotificat.setDocumentCodi(notificacioAnnex.getCodiDocument());
	    						if (docNotificat.getDocumentCodi()==null) {
	    							docNotificat.setDocumentCodi(notificacioAnnex.getArxiuNom());
	    						}
	    						docNotificat.setSeleccionat(true);//Seleccionat per defecte, pero no estará disabled.
	    						//No fa falta mirar el estat del arxiu, si no esta incorporat al expedient, no tenim uuid propi de document helium.
	    						docsAux.add(docNotificat);
	    					} else {
	    						docIncl.setNotificacioId(notificacioAnnex.getId());
	    						docIncl.setNotificacioDesc(notifDesc);
	    						docIncl.setSeleccionat(true);//Seleccionat per defecte, pero no estará disabled.
	    					}
    					}
    				}
    			}
    		}
    	}
    	resultat.addAll(docsAux);

    	//4.- Obtenim els justificants PINBAL, pot ser ja estiguin a la llista anterior o pot ser no
    	List<PeticioPinbal> pinbalsExpedient = peticioPinbalRepository.findByExpedientId(expedientId);
    	docsAux = new ArrayList<DocumentFinalitzarDto>();
    	if (pinbalsExpedient!=null) {
    		for (PeticioPinbal pinbal: pinbalsExpedient) {
    			if (pinbal.getDocument()!=null && !pinbal.getDocument().isSignat()) {
    				DocumentFinalitzarDto docPinbal = null;
    				for (DocumentFinalitzarDto expedientDocumentDto: resultat) {
    					if (pinbal.getDocument().getId().compareTo(expedientDocumentDto.getDocumentStoreId())==0) {
    						docPinbal = expedientDocumentDto; //El document de la peticio pinbal actual, ja es troba dins la llista de documents del expedient.
    						break;
    					}
    				}
    				if (docPinbal==null) {
						docPinbal = conversioTipusHelper.convertir(pinbal.getDocument(), DocumentFinalitzarDto.class);
						docPinbal.setPeticioPinbalId(pinbal.getId());
						docPinbal.setPeticioPinbalDesc(pinbal.getProcediment() + " - " + pinbal.getPinbalId());
						docPinbal.setDocumentCodi(pinbal.getDocument().getCodiDocument());
						if (docPinbal.getDocumentCodi()==null) {
							docPinbal.setDocumentCodi(pinbal.getDocument().getArxiuNom());
						}
						docPinbal.setSeleccionat(true);//Seleccionat per defecte, pero no estará disabled.
						//No fa falta mirar el estat del arxiu, si no esta incorporat al expedient, no tenim uuid propi de document helium.
						docsAux.add(docPinbal);
    				} else {
						docPinbal.setPeticioPinbalId(pinbal.getId());
						docPinbal.setPeticioPinbalDesc(pinbal.getProcediment() + " - " + pinbal.getPinbalId());
						docPinbal.setSeleccionat(true);//Seleccionat per defecte, pero no estará disabled.
    				}
    			}
    		}
    	}
    	resultat.addAll(docsAux);

		if(expedient.getTipus().getTipus() == ExpedientTipusTipusEnumDto.FLOW) {
			for (DocumentFinalitzarDto df : resultat) {
				if (df.getProcessInstanceId() != null && !"".equals(df.getProcessInstanceId())) {
					InstanciaProcesDto ipDto = expedientHelper.getInstanciaProcesById(df.getProcessInstanceId());
					if (ipDto != null) {
						if (ipDto.getInstanciaProcesPareId() == null) {
							df.setProcessInstanceNom("Procés principal");
						} else {
							df.setProcessInstanceNom(ipDto.getTitol());
						}
					}
				}
			}
		}

    	expedientFinalitzarDto.setDocumentsFinalitzar(resultat);
    	expedientFinalitzarDto.setDocumentsPendentsFirma(pendents);
    	if (pendents.size()>0) {
    		expedientFinalitzarDto.setError(true);
    	}

    	return expedientFinalitzarDto;
	}

    private DocumentFinalitzarDto anotacioAnnexJaIncluit(AnotacioAnnex anotacioAnnex, List<DocumentFinalitzarDto> expedientDocuments) {

    	if (expedientDocuments!=null && expedientDocuments.size()>0) {
    		for (DocumentFinalitzarDto expedientDocumentDto: expedientDocuments) {
    			if (expedientDocumentDto.getAnnexAnotacioId()!=null && expedientDocumentDto.getAnnexAnotacioId().compareTo(anotacioAnnex.getId())==0) {
    				return expedientDocumentDto; //El annex del parametre 1, ja esta inclós als documents de la instancia de procés (2)
    			}
    		}
    	}

    	return null;
    }

    private DocumentFinalitzarDto notificacioAnnexJaIncluit(DocumentStore notificacioAnnex, List<DocumentFinalitzarDto> expedientDocuments) {

    	if (expedientDocuments!=null && expedientDocuments.size()>0) {
    		for (DocumentFinalitzarDto expedientDocumentDto: expedientDocuments) {
    			if (expedientDocumentDto.getDocumentStoreId().compareTo(notificacioAnnex.getId())==0) {
    				return expedientDocumentDto; //El annex del parametre 1, ja esta inclós als documents de la instancia de procés (2)
    			}
    		}
    	}

    	return null;
    }

    @Override
	@Transactional
    public boolean validarFinalitzaExpedient(Long expedientId) throws Exception {

    	//Retorna excepcio si el expedient no es troba o no es te els permisos indicats
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.READ,
						ExtendedPermission.WRITE,
						ExtendedPermission.ADMINISTRATION});

		if (expedient.getDataFi()!=null) {
			throw new Exception ("L'expedient ja està finalitzat.");
		}

		List<Portasignatures> pendentsFirma = new ArrayList<Portasignatures>();
    	if (ExpedientTipusTipusEnumDto.ESTAT.equals(expedient.getTipus().getTipus())) {
    		pendentsFirma.addAll(pluginHelper.findPendentsPortasignaturesPerProcessInstanceId(expedient.getProcessInstanceId()));
    	} else {
    		List<InstanciaProcesDto> arbreProcessos = expedientHelper.getArbreInstanciesProces(expedient.getProcessInstanceId());
    		for (InstanciaProcesDto instanciaProces : arbreProcessos) {
    			pendentsFirma.addAll(pluginHelper.findPendentsPortasignaturesPerProcessInstanceId(instanciaProces.getId()));
    		}
    	}

    	if (pendentsFirma.size()>0) {
    		throw new Exception("Hi ha "+pendentsFirma.size()+" documents en procés de firma, cancelau o finalitzau les firmes en curs.");
    	}

		List<Anotacio> anotacionsExpedient = anotacioRepository.findByExpedientId(expedientId);
    	if (anotacionsExpedient!=null) {
    		for (Anotacio anotacio: anotacionsExpedient) {
    			if (anotacio.getAnnexos()!=null) {
    				for (AnotacioAnnex anotacioAnnex: anotacio.getAnnexos()) {
    					if (anotacioAnnex.getEstat()==null || !AnotacioAnnexEstatEnumDto.MOGUT.equals(anotacioAnnex.getEstat())) {
    						throw new Exception("Hi ha annexos d'anotacions de l'expedient que no han estat incorporats a l'arxiu.");
    					}
    				}
    			}
    		}
    	}
    	return true;
    }

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<ExpedientDocumentDto> findAmbInstanciaProces(
			Long expedientId,
			String processInstanceId) {
		logger.debug("Consulta els documents de la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENTS, null, null);
		return findExpedientDocumentsByExpedient(expedientId, processInstanceId);
	}

    @Override
	@Transactional(readOnly = true)
    public List<DocumentListDto> findDocumentsExpedient(Long expedientId, Long nextEstatId, Boolean tots, PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException {
		logger.debug("Consulta els documents de l'expedient' (expedientId=" + expedientId + ")");

		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENTS, null, null);
		List<Document> documentsTipusExpedient = documentRepository.findByExpedientTipusId(expedient.getTipus().getId());


		Estat estat = expedient.getEstat();
		if(nextEstatId != null) {
			estat = estatRepository.findById(nextEstatId).orElse(null);
		}

		String processInstanceId = expedient.getProcessInstanceId();

		List<ExpedientDocumentDto> documentsExpedient;
		if(expedient.getTipus().getTipus().equals(ExpedientTipusTipusEnumDto.ESTAT)) {
			documentsExpedient = findExpedientDocumentsByExpedient(expedientId, null);
		} else {
			documentsExpedient = findExpedientDocumentsByExpedient(expedientId, expedient.getProcessInstanceId());
		}

		Map<String, CampFormProperties> documentsFormProperties = reglaHelper.getDocumentFormProperties(expedient.getTipus(), estat);
		List<DocumentListDto> documents = new ArrayList<DocumentListDto>();
		List<String> documentCodis = new ArrayList<String>();

		// Documents definits al tipus d'expedient
		for (Document dTipExp: documentsTipusExpedient) {
			documentCodis.add(dTipExp.getCodi());
			CampFormProperties documentFormProperties = documentsFormProperties.get(dTipExp.getCodi());
			if (!tots && documentFormProperties != null && !documentFormProperties.isVisible())
				continue;

			ExpedientDocumentDto dExp = getDocumentExpedient(documentsExpedient, dTipExp.getCodi());
			PortasignaturesDto dPsigna = dExp != null ? getDocumentPsigna(processInstanceId, dExp.getId()) : null;

			DocumentListDto document = null;
			if (dExp == null) {
				document = DocumentListDto.builder()
						.codi(dTipExp.getCodi())
						.nom(dTipExp.getNom())
						.tipoDocumental(dTipExp.getNtiTipoDocumental())
						.processInstanceId(processInstanceId)
						.expedientId(expedientId)
						.visible(documentFormProperties != null ? documentFormProperties.isVisible() : true)
						.editable(documentFormProperties != null ? documentFormProperties.isEditable() : true)
						.obligatori(documentFormProperties != null ? documentFormProperties.isObligatori() : false)
						.obligatoriEntrada(documentFormProperties != null ? documentFormProperties.isObligatoriEntrada() : false)
						.obligatoriSignat(documentFormProperties != null ? documentFormProperties.isObligatoriSignat() : false)
						.obligatoriNotificat(documentFormProperties != null ? documentFormProperties.isObligatoriNotificat() : false)
						.build();
				document.setPinbalActiu(dTipExp.isPinbalActiu());
			} else {
				document = toDocumentList(expedient, processInstanceId, dTipExp, dExp, dPsigna, documentFormProperties);
				document.setNotificable(PdfUtils.isArxiuConvertiblePdf(dExp.getArxiuNom()));
			}
			documents.add(document);
		}

		// Documents adjunts
		for(ExpedientDocumentDto dExp: documentsExpedient) {
			if (documentCodis.contains(dExp.getDocumentCodi()))
				continue;

			CampFormProperties documentFormProperties = documentsFormProperties.get(dExp.getDocumentCodi());
			if (documentFormProperties != null && !documentFormProperties.isVisible())
				continue;

			PortasignaturesDto dPsigna = dExp != null ? getDocumentPsigna(processInstanceId, dExp.getId()) : null;

			DocumentListDto document = toDocumentList(expedient, processInstanceId, null, dExp, dPsigna, documentFormProperties);
			document.setNotificable(PdfUtils.isArxiuConvertiblePdf(dExp.getArxiuNom()));
			documents.add(document);
		}

		List<OrdreDto> ordres = paginacioParams.getOrdres();
		OrdreDto ordreDto = null;
		OrdreDto ordreDto2 = null;

		if (ordres != null && !ordres.isEmpty()) {
			ordreDto = ordres.get(0);
			if (ordres.size() > 1)
				ordreDto2 = ordres.get(1);
		}

		final String ordre = ordreDto != null ? ordreDto.getCamp() : "nom";
		final String ordre2 = ordreDto2 != null ? ordreDto2.getCamp() : null;
		final OrdreDireccioDto direccio = ordreDto != null ? ordreDto.getDireccio() : OrdreDireccioDto.ASCENDENT;
		final OrdreDireccioDto direccio2 = ordreDto2 != null ? ordreDto2.getDireccio() : null;

		Collections.sort(documents, new Comparator<DocumentListDto>() {
			@Override
			public int compare(DocumentListDto o1, DocumentListDto o2) {
				int result = compareDocByCamp(o1, o2, ordre);
				if (result != 0 || ordre2 == null)
					return OrdreDireccioDto.ASCENDENT.equals(direccio) ? result : -result;
				result = compareDocByCamp(o1, o2, ordre2);
				return OrdreDireccioDto.ASCENDENT.equals(direccio2) ? result : -result;
			}
		});

		return documents;
    }

	private int compareDocByCamp(DocumentListDto o1, DocumentListDto o2, String camp) {
		int result = 0;
		if ("nom".equals(camp)) {
			result = o1.getNom() == null ? -1 : o2.getNom() == null ? 1 : o1.getNom().toUpperCase().compareTo(o2.getNom().toUpperCase());
		} else if ("tipoDocumental".equals(camp)) {
			result = o1.getTipoDocumental() == null ? -1 : o2.getTipoDocumental() == null ? 1 : o1.getTipoDocumental().name().toUpperCase().compareTo(o2.getTipoDocumental().name().toUpperCase());
		} else if ("dataCreacio".equals(camp)) {
			result = o1.getDataCreacio() == null ? -1 : o2.getDataCreacio() == null ? 1 : o1.getDataCreacio().compareTo(o2.getDataCreacio());
		} else if ("dataDocument".equals(camp)) {
			result = o1.getDataDocument() == null ? -1 : o2.getDataDocument() == null ? 1 : o1.getDataDocument().compareTo(o2.getDataDocument());
		}
		return result;
	}

	private static DocumentListDto toDocumentList(Expedient expedient, String processInstanceId, Document dTipExp, ExpedientDocumentDto dExp, PortasignaturesDto dPsigna, CampFormProperties documentFormProperties) {
		DocumentListDto document;
		document = DocumentListDto.builder()
				.id(dExp.getId())
				.codi(dExp.getDocumentCodi())
				.nom(dExp.isAdjunt() ? dExp.getAdjuntTitol() : dExp.getDocumentNom())
				.dataCreacio(dExp.getDataCreacio())
				.dataDocument(dExp.getDataDocument())
				.tipoDocumental(dTipExp != null ? dTipExp.getNtiTipoDocumental() : dExp.getNtiTipoDocumental())
				.processInstanceId(processInstanceId)
				.expedientId(expedient.getId())
				.adjunt(dExp.isAdjunt())
				.extensio(dExp.getArxiuExtensio() != null ? dExp.getArxiuExtensio().toUpperCase() : null)
				.signat(dExp.isSignat())
				.notificat(dExp.isNotificat())
				.arxiuActiu(dExp.isArxiuActiu())
				.ntiActiu(expedient.isNtiActiu())
				.pinbalActiu(dExp.isPinbal())
				.registrat(dExp.isRegistrat())
				.docValid(dExp.isDocumentValid())
				.psActiu(dExp.isPortafirmesActiu())
				.psError(dPsigna != null ? dPsigna.isError() : false)
				.signUrlVer(dExp.getSignaturaUrlVerificacio())
				.psPendent(dPsigna != null)
				.ntiCsv(dExp.getNtiCsv())
				.psEstat(dPsigna != null ? dPsigna.getEstat() : null)
				.psDocId(dPsigna != null ? dPsigna.getDocumentId() : null)
				.arxiuUuid(dExp.getArxiuUuid())
				.expUuid(expedient.getArxiuUuid())
				.anotacioId(dExp.getAnotacioId())
				.anotacioIdf(dExp.getAnotacioIdentificador())
				.error(dExp.getError())
				.docError(dExp.getDocumentError())
				.visible(documentFormProperties != null ? documentFormProperties.isVisible() : true)
				.editable(documentFormProperties != null ? documentFormProperties.isEditable() : true)
				.obligatori(documentFormProperties != null ? documentFormProperties.isObligatori() : false)
				.obligatoriEntrada(documentFormProperties != null ? documentFormProperties.isObligatoriEntrada() : false)
				.obligatoriSignat(documentFormProperties != null ? documentFormProperties.isObligatoriSignat() : false)
				.obligatoriNotificat(documentFormProperties != null ? documentFormProperties.isObligatoriNotificat() : false)
				.build();
		return document;
	}

	private ExpedientDocumentDto getDocumentExpedient(List<ExpedientDocumentDto> documentsExpedient, String documentCodi) {
		for(ExpedientDocumentDto docExpedient: documentsExpedient) {
			if (docExpedient.getDocumentCodi() != null && docExpedient.getDocumentCodi().equals(documentCodi))
				return docExpedient;
		}
		return null;
	}

	/** Troba la darrera petició feta al portafirmes.
	 * @param processInstanceId */
	private PortasignaturesDto getDocumentPsigna(String processInstanceId, Long documentStoreId) {


		PortasignaturesDto ret = null;
		List<PortasignaturesDto> portasignatures = getPortasignaturesByProcessInstanceAndDocumentStoreId(processInstanceId, documentStoreId);
		if (!portasignatures.isEmpty()) {
			// La primera és la darrera
			ret = portasignatures.get(0);
		}
		return ret;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientDocumentDto findOneAmbInstanciaProces(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		logger.debug("Consulta un document de la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);

		return findExpedientDocumentByDocumentStoreId(expedientId, documentStoreId);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientDocumentDto findOneAmbInstanciaProces(
			Long expedientId,
			String processInstanceId,
			String documentCodi) {
		logger.debug("Consulta un document de la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentCodi=" + documentCodi + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		return documentHelper.findOnePerInstanciaProces(
				processInstanceId,
				documentCodi,
				expedient.isArxiuActiu());
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ArxiuDto arxiuFindAmbDocument(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		logger.debug("Consulta de l'arxiu del document de la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		expedientHelper.comprovarInstanciaProces(
				expedient,
				documentStore.getProcessInstanceId());
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, documentStoreId.toString(), documentStore.getCodi());
		return documentHelper.getArxiuPerDocumentStoreId(
				documentStoreId,
				false,
				true,
				null);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public ArxiuDto arxiuFindAmbDocumentVersio(Long expedientId, String processInstanceId, Long documentStoreId,
			String versio) throws NoTrobatException, PermisDenegatException {
		logger.debug("Consulta de l'arxiu del document de la instància de procés segons versió (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ", " +
				"versioId=" + versio + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		expedientHelper.comprovarInstanciaProces(
				expedient,
				documentStore.getProcessInstanceId());
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, documentStoreId.toString(), documentStore.getCodi() + " (versió " + versio + ")");

		return documentHelper.getArxiuPerDocumentStoreIdAndVersio(
				documentStoreId,
				versio);
	}

	@Override
	@Transactional(readOnly = true)
	public ArxiuDto arxiuPdfFindAmbDocument(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		ArxiuDto arxiuDto = arxiuFindAmbDocument(expedientId, processInstanceId, documentStoreId);
		if ("application/pdf".equals(arxiuDto.getTipusMime()))
			return arxiuDto;
		return documentHelperV3.converteixPdf(arxiuDto);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ArxiuDto arxiuFindAmbDocumentStoreId(Long documentStoreId) throws NoTrobatException {
		logger.debug("Consulta de l'arxiu del document per documentStoreId (" +
				"documentStoreId=" + documentStoreId + ")");

		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		return documentHelper.getArxiuPerDocumentStoreId(
				documentStoreId,
				false,
				true,
				null);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ArxiuDto arxiuFindOriginal(
			Long expedientId,
			Long documentStoreId) throws NoTrobatException {
		logger.debug("Consulta de l'arxiu del document original (" +
				"expedientId=" + expedientId + ", " +
				"documentStoreId=" + documentStoreId + ")");

		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);

		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}

		expedientHelper.comprovarInstanciaProces(
				expedient,
				documentStore.getProcessInstanceId());

		ArxiuDto arxiu = new ArxiuDto();
		String arxiuNom = documentStore.getArxiuNom();
		if (documentStore.getArxiuContingut() == null && documentStore.getArxiuUuid() != null) {
			es.caib.pluginsib.arxiu.api.Document documentArxiu = pluginHelper.arxiuDocumentOriginal(documentStore.getArxiuUuid(), null);
			if (documentArxiu != null && documentArxiu.getContingut() != null) {
				arxiu.setContingut(documentArxiu.getContingut().getContingut());
				arxiu.setTipusMime(documentArxiu.getContingut().getTipusMime());
				// Si l'extensió de l'Arxiu és diferent al nom original canvia l'extensió
				if (documentArxiu.getDocumentMetadades() != null
						&& documentArxiu.getMetadades().getExtensio() != null
						&& ! arxiuNom.toLowerCase().endsWith(documentArxiu.getMetadades().getExtensio().toString().toLowerCase())) {
					arxiuNom = FilenameUtils.removeExtension(arxiuNom)  + documentArxiu.getMetadades().getExtensio();
				}
			}
		} else {
			arxiu.setContingut(documentStore.getArxiuContingut());
			arxiu.setTipusMime(documentHelperV3.getContentType(arxiuNom));
		}
		arxiu.setNom(arxiuNom);

		return arxiu;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<PortasignaturesDto> portasignaturesFindPendents(
			Long expedientId,
			String processInstanceId) {
		logger.debug("Consulta dels documents pendents del portafirmes (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ")");
		List<Portasignatures> pendents = pluginHelper.findPendentsPortasignaturesPerProcessInstanceId(processInstanceId);
		return conversioTipusHelper.convertirList(pendents, PortasignaturesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ArxiuDto generarAmbPlantilla(
			Long expedientId,
			String processInstanceId,
			String documentCodi) {
		logger.debug("Generant document del procés amb plantilla (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentCodi=" + documentCodi + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		ExpedientTipus expedientTipus = expedient.getTipus();
		Document document;
		if (expedientTipus.isAmbInfoPropia()) {
			document = documentRepository.findByExpedientTipusAndCodi(
					expedientTipus.getId(),
					documentCodi,
					expedientTipus.getExpedientTipusPare() != null);
		} else
			document = documentRepository.findByDefinicioProcesAndCodi(
					expedientHelper.findDefinicioProcesByProcessInstanceId(
							processInstanceId),
					documentCodi);
		Date documentData = new Date();
		return documentHelper.generarDocumentAmbPlantillaIConvertir(
				expedient,
				document,
				null,
				(processInstanceId != null) ? processInstanceId : expedient.getProcessInstanceId(),
				documentData);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public boolean isExtensioPermesa(
			Long expedientId,
			String processInstanceId,
			String documentCodi,
			String arxiuNom) throws NoTrobatException, PermisDenegatException {
		logger.debug("Verificant extensions permeses per document (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentCodi=" + documentCodi + ", " +
				"arxiuNom=" + arxiuNom + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		ExpedientTipus expedientTipus = expedient.getTipus();
		Document document;
		if (expedientTipus.isAmbInfoPropia())
			document = documentRepository.findByExpedientTipusAndCodi(
					expedientTipus.getId(),
					documentCodi,
					false);
		else
			document = documentRepository.findByDefinicioProcesAndCodi(
					expedientHelper.findDefinicioProcesByProcessInstanceId(
							processInstanceId),
					documentCodi);
		return document.isExtensioPermesa(
				getExtensio(arxiuNom));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ArxiuDto generarAmbPlantillaPerTasca(
			String taskInstanceId,
			String documentCodi) {
		logger.debug("Generant document de la tasca amb plantilla (" +
				"taskInstanceId=" + taskInstanceId + ", " +
				"documentCodi=" + documentCodi + ")");
		WTaskInstance task = tascaHelper.getTascaComprovacionsTramitacio(
				taskInstanceId,
				true,
				true);
		Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(
				task.getProcessInstanceId());
		ExpedientTipus expedientTipus = expedient.getTipus();
		Document document;
		if (expedientTipus.isAmbInfoPropia())
			document = documentRepository.findByExpedientTipusAndCodi(
					expedientTipus.getId(),
					documentCodi,
					true);
		else
			document = documentRepository.findByDefinicioProcesAndCodi(
					expedientHelper.findDefinicioProcesByProcessInstanceId(
							task.getProcessInstanceId()),
					documentCodi);
		if(document == null)
			throw new NoTrobatException(Document.class, documentCodi);

		Date documentData = new Date();
		ArxiuDto arxiu = documentHelper.generarDocumentAmbPlantillaIConvertir(
				expedient,
				document,
				taskInstanceId,
				task.getProcessInstanceId(),
				documentData);
		if (document.isAdjuntarAuto()) {
			documentHelper.crearDocument(
					taskInstanceId,
					task.getProcessInstanceId(),
					document.getCodi(),
					documentData,
					false,
					null,
					arxiu.getNom(),
					arxiu.getContingut(),
					null, // nti
					null,
					null,
					null);
			return null;
		} else {
			return arxiu;
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public boolean isExtensioPermesaPerTasca(
			String tascaId,
			Long documentId,
			String arxiuNom) throws NoTrobatException, PermisDenegatException {
		logger.debug("Verificant extensions permeses per document a la tasca (" +
				"tascaId=" + tascaId + ", " +
				"documentId=" + documentId + ", " +
				"arxiuNom=" + arxiuNom + ")");
		WTaskInstance task = tascaHelper.getTascaComprovacionsTramitacio(
				tascaId,
				true,
				true);
		Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(task.getProcessInstanceId());
		ExpedientTipus expedientTipus = expedient.getTipus();

		// Troba el camp de la tasca
		Document document = documentRepository.findById(documentId).orElse(null);
		if (expedientTipus.isAmbInfoPropia()) {
			document = documentRepository.findByExpedientTipusAndCodi(
					expedientTipus.getId(),
					document.getCodi(),
					expedientTipus.isAmbHerencia());
		} else {
			DefinicioProces definicioProces = expedientHelper.findDefinicioProcesByProcessInstanceId(
					task.getProcessInstanceId());
			document = documentRepository.findByDefinicioProces(
					definicioProces.getId(),
					documentId);
		}
		if (document == null)
			throw new NoTrobatException(Document.class);

		return document.isExtensioPermesa(
				getExtensio(arxiuNom));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<RespostaValidacioSignaturaDto> verificarSignatura(Long documentStoreId) {
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(DocumentStore.class, documentStoreId);
		}
		return documentHelper.getRespostasValidacioSignatura(documentStore);
	}

	@Override
	@Transactional(readOnly = true)
	public PortasignaturesDto getPortasignaturesByDocumentId(Integer documentId) {
		Portasignatures portasignatures = null;
		if (documentId != null) {
			portasignatures = portasignaturesRepository.findByDocumentId(documentId);
		}
		return conversioTipusHelper.convertir(portasignatures, PortasignaturesDto.class);

	}

	@Override
	@Transactional(readOnly = true)
	public PortasignaturesDto getPortasignaturesByDocumentStoreId(String processInstanceId, Long documentStoreId) {
		Portasignatures portasignatures = null;
		if (documentStoreId != null) {
			List<Portasignatures> peticions = portasignaturesRepository.findByProcessInstanceIdAndDocumentStoreId(processInstanceId, documentStoreId);
			if (!peticions.isEmpty()) {
				if (peticions.size() > 1) {
					logger.warn("S'ha trobat més d'una petició pendent pel document amb documentStoreId = " + documentStoreId + ". Es retorna la primera petició");
				}
				portasignatures = peticions.get(0);
			}
		}
		return conversioTipusHelper.convertir(portasignatures, PortasignaturesDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PortasignaturesDto> getPortasignaturesByProcessInstanceAndDocumentStoreId(
			String processInstanceId,
			Long documentStoreId) {
		List<Portasignatures> portasignatures = new ArrayList<Portasignatures>();
		if (!Strings.isNullOrEmpty(processInstanceId) && documentStoreId != null) {
			portasignatures = portasignaturesRepository.findByProcessInstanceIdAndDocumentStoreId(
					processInstanceId,
					documentStoreId);
			}
		return conversioTipusHelper.convertirList(portasignatures, PortasignaturesDto.class);

	}


	@Override
	@Transactional(readOnly = true)
	public ArxiuDto findArxiuAmbTokenPerMostrar(String token) {
		Long documentStoreId = documentHelper.getDocumentStoreIdPerToken(token);
		DocumentStore document = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (document == null) {
			return null;
		}
		DocumentDto dto = null;
		if (document.isSignat() || document.isRegistrat()) {
			dto = documentHelper.toDocumentDto(
					documentStoreId,
					false,
					false,
					true,
					false,
					false, // Per notificar
					false);
		} else {
			dto = documentHelper.toDocumentDto(
					documentStoreId,
					true,
					false,
					false,
					false,
					false, // Per notificar
					false);
		}
		if (dto == null) {
			return null;
		}
		return new ArxiuDto(dto.getVistaNom(), dto.getVistaContingut());
	}

	@Override
	@Transactional(readOnly = true)
	public ArxiuDto findArxiuAmbTokenPerSignar(String token) {
		Long documentStoreId = documentHelper.getDocumentStoreIdPerToken(token);
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		DocumentDto dto = documentHelper.toDocumentDto(
				documentStoreId,
				false,
				false,
				true,
				true,
				false, // Per notificar
				(documentStore == null || documentStore.getArxiuUuid() == null));
		if (dto == null) {
			return null;
		}
		return new ArxiuDto(dto.getVistaNom(), dto.getVistaContingut());
	}

	@Override
	@Transactional(readOnly = true)
	public DocumentDto findDocumentAmbId(Long documentStoreId) {
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		DocumentDto dto = documentHelper.toDocumentDto(
				documentStoreId,
				false,
				false,
				true,
				false,
				false, // Per notificar
				(documentStore == null || documentStore.getArxiuUuid() == null));
		if (dto == null) {
			throw new NoTrobatException(DocumentDto.class, documentStoreId);
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public DocumentDetallDto getDocumentDetalls(Long expedientId, Long documentStoreId) {
		// Expedient
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				true,
				false,
				false,
				false);


		// Document
		ExpedientDocumentDto document = findExpedientDocumentByDocumentStoreId(expedientId, documentStoreId);
		/*
		ExpedientDocumentDto document = findOneAmbInstanciaProces(
				expedientId,
				expedient.getProcessInstanceId(),
				documentStoreId);
		 */

		// Detalls del document
		DocumentDetallDto.DocumentDetallDtoBuilder documentDetallBuilder = DocumentDetallDto.builder()
				.documentStoreId(documentStoreId)
				.documentNom(document.getDocumentNom())
				.arxiuNom(document.getArxiuNom())
				.extensio(document.getArxiuExtensio())
				.adjunt(document.isAdjunt())
				.adjuntTitol(document.getAdjuntTitol())
				.dataCreacio(document.getDataCreacio())
				.dataModificacio(document.getDataModificacio())
				.dataDocument(document.getDataDocument())
				.arxiuUuid(document.getArxiuUuid())
				.ntiCsv(document.getNtiCsv())
				.nti(expedient.isNtiActiu() && !expedient.isArxiuActiu())
				.arxiu(expedient.isNtiActiu() && expedient.isArxiuActiu())
				.signat(document.isSignat())
				.registrat(document.isRegistrat())
				.deAnotacio(document.getAnotacioId() != null)
				//.notificat(document.isNotificat())
				.deAnotacio(document.getAnotacioId() != null);



		// Registre
		if (document.isRegistrat()) {
			documentDetallBuilder.registreDetall(RegistreDetallDto.builder()
					.registreOficinaNom(document.getRegistreOficinaNom())
					.registreData(document.getRegistreData())
					.registreEntrada(document.isRegistreEntrada())
					.registreNumero(document.getRegistreNumero())
					.build());
		}

		// NTI
		documentDetallBuilder.ntiDetall(NtiDetallDto.builder()
				.ntiVersion(document.getNtiVersion())
				.ntiIdentificador(document.getNtiIdentificador())
				.ntiOrgano(document.getNtiOrgano())
				.ntiOrigen(document.getNtiOrigen())
				.ntiEstadoElaboracion(document.getNtiEstadoElaboracion())
				.ntiNombreFormato(document.getNtiNombreFormato())
				.ntiTipoDocumental(document.getNtiTipoDocumental())
				.ntiIdOrigen(document.getNtiIdOrigen())
				.ntiTipoFirma(document.getNtiTipoFirma())
				.ntiCsv(document.getNtiCsv())
				.ntiDefinicionGenCsv(document.getNtiDefinicionGenCsv())
				.arxiuUuid(document.getArxiuUuid())
				.build());
		if (expedient.isArxiuActiu()) {
			if (!StringUtils.isEmpty(document.getArxiuUuid())) {
				documentDetallBuilder.arxiuDetall(getArxiuDetall(
						expedientId,
						expedient.getProcessInstanceId(),
						documentStoreId));
			} else {
				documentDetallBuilder.errorArxiuNoUuid(true);
			}
			if (expedient.getNtiOrgano() == null) {
				documentDetallBuilder.errorMetadadesNti(true);
			}
		}

		// Signatura / Url de verificació
		if (document.isSignat()) {
			SignaturaValidacioDetallDto.SignaturaValidacioDetallDtoBuilder signaturaValidacioDetallBuilder = SignaturaValidacioDetallDto.builder().signat(true);
			if (expedient.isArxiuActiu()) {
				if (document.getNtiCsv() != null) {
					signaturaValidacioDetallBuilder.urlVerificacio(document.getSignaturaUrlVerificacio());
				} else {
					// La crida a arxiuDetall ha actualitzar el CSV al documnet. Per tant el tornam a consultar
					ExpedientDocumentDto expedientDocument = findOneAmbInstanciaProces(
							expedientId,
							expedient.getProcessInstanceId(),
							documentStoreId);
					signaturaValidacioDetallBuilder.urlVerificacio("redirect:" + expedientDocument.getSignaturaUrlVerificacio());
				}
			} else {
				if (!StringUtils.isEmpty(document.getSignaturaUrlVerificacio())) {
					signaturaValidacioDetallBuilder.urlVerificacio(document.getSignaturaUrlVerificacio());
				} else {
					DocumentDto signatura = findDocumentAmbId(documentStoreId);
					signaturaValidacioDetallBuilder.tokenSignatura(signatura.getTokenSignatura());
					DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
					if (documentStore == null)
						throw new NoTrobatException(DocumentStore.class, documentStoreId);
					List<RespostaValidacioSignaturaDto> signatures = documentHelper.getRespostasValidacioSignatura(documentStore);
					List<SignaturaDetallDto> signaturaValidacioDetall = new ArrayList<SignaturaDetallDto>();
					for (RespostaValidacioSignaturaDto sign : signatures) {
						String nomResponsable = null;
						String nifResponsable = null;
						if (sign.getDadesCertificat() != null && !sign.getDadesCertificat().isEmpty()) {
							nomResponsable = sign.getDadesCertificat().get(0).getNombreCompletoResponsable();
							nifResponsable = sign.getDadesCertificat().get(0).getNifResponsable();
						}
						signaturaValidacioDetall.add(SignaturaDetallDto.builder()
								.estatOk(sign.isEstatOk())
								.nomResponsable(nomResponsable)
								.nifResponsable(nifResponsable)
								.build());
					}
					signaturaValidacioDetallBuilder.signatures(signaturaValidacioDetall);
				}
			}
			documentDetallBuilder.signaturaValidacioDetall(signaturaValidacioDetallBuilder.build());
		}

		// Psigna
		List<PortasignaturesDto> portasignatures = getPortasignaturesByProcessInstanceAndDocumentStoreId(
				expedient.getProcessInstanceId(),
				documentStoreId);
		if (!portasignatures.isEmpty()) {
			// Agafa la darrera estigui o no processada
			PortasignaturesDto peticio = portasignatures.get(0);
			documentDetallBuilder
			.psignaPendent(!"PROCESSAT".equals(peticio.getEstat()))
			.psignaDetall(PsignaDetallDto.builder()
					.documentId(peticio.getDocumentId())
					.dataEnviat(peticio.getDataEnviat())
					.estat(peticio.getEstat())
					.error(peticio.isError())
					.errorProcessant(peticio.getErrorProcessant())
					.motiuRebuig(peticio.getMotiuRebuig())
					.dataProcessamentPrimer(peticio.getDataProcessamentPrimer())
					.dataProcessamentDarrer(peticio.getDataProcessamentDarrer())
					.build());
		} else {
			documentDetallBuilder.psignaPendent(false);
		}


		// Anotacio
		if (document.getAnotacioId() != null) {
			Anotacio anotacio = anotacioRepository.findById(document.getAnotacioId()).orElse(null);
			if (anotacio == null) {
				throw new NoTrobatException(Anotacio.class, document.getAnotacioId());
			}
			documentDetallBuilder.anotacio(conversioTipusHelper.convertir(anotacio, AnotacioDto.class));
		}

		// Notificacio
		List<DocumentNotificacio> enviaments = documentNotificacioRepository.findByExpedientAndDocumentId(expedient, documentStoreId);
		enviaments.addAll(documentNotificacioRepository.findByExpedientAndDocumentIdInZIP(expedient, documentStoreId));
		if (!enviaments.isEmpty()) {
			List<DadesNotificacioDto> notificaionsDetalls = new ArrayList<DadesNotificacioDto>();
			for (DocumentNotificacio enviament: enviaments) {
				notificaionsDetalls.add(notificacioHelper.toDadesNotificacioDto(enviament, expedient.isArxiuActiu()));
			}
			documentDetallBuilder.notificacions(notificaionsDetalls);
			documentDetallBuilder.notificat(!notificaionsDetalls.isEmpty());
		}

		return documentDetallBuilder.build();
	}

	@Transactional
	@Override
	public ArxiuDetallDto getArxiuDetall(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId) {
		logger.debug("Obtenint informació de l'arxiu pel document (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"documentStoreId=" + documentStoreId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						BasePermission.READ,
						BasePermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		DocumentStore documentStore = documentStoreRepository.findByIdAndProcessInstanceId(
				documentStoreId,
				processInstanceId);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		ArxiuDetallDto arxiuDetall = null;
		if (expedient.isArxiuActiu()) {
			if (StringUtils.isEmpty(documentStore.getArxiuUuid()))
				throw new ValidacioException("El document no té UUID d'Arxiu per consultar el detall");
			arxiuDetall = new ArxiuDetallDto();
			es.caib.pluginsib.arxiu.api.Document arxiuDocument = pluginHelper.arxiuDocumentInfo(
					documentStore.getArxiuUuid(),
					null,
					false,
					true);
			DocumentMetadades metadades = arxiuDocument.getMetadades();
			Map<String,Object> metadadesAdicionals = metadades!=null ? metadades.getMetadadesAddicionals() : null;
			if(metadadesAdicionals!=null) {
				arxiuDetall.setExpedientTancat(metadadesAdicionals.get("eni:fecha_fin_exp")!=null ? true : false);
			}
			List<ArxiuDetallDto> versions =  new ArrayList<ArxiuDetallDto>();
			try {
				versions = pluginHelper.versions(documentStore.getArxiuUuid(), arxiuDetall.isExpedientTancat());
			} catch (Exception e) {
				logger.error("Error obtenint les versions del document amb uuid: " + documentStore.getArxiuUuid(), e);
			}

			documentHelper.actualitzarNtiFirma(documentStore, arxiuDocument);
			arxiuDetall.setIdentificador(arxiuDocument.getIdentificador());
			arxiuDetall.setNom(arxiuDocument.getNom());
			arxiuDetall.setVersionsDocument(versions);
			if (arxiuDocument.getEstat() != null) {
				switch(arxiuDocument.getEstat()) {
				case DEFINITIU:
					arxiuDetall.setArxiuEstat(ArxiuEstat.DEFINITIU);
					break;
				case ESBORRANY:
					arxiuDetall.setArxiuEstat(ArxiuEstat.ESBORRANY);
					break;
				}
			}
			List<Firma> firmes = arxiuDocument.getFirmes();
			//DocumentMetadades metadades = arxiuDocument.getMetadades();
			if (metadades != null) {
				arxiuDetall.setEniVersio(metadades.getVersioNti());
				arxiuDetall.setEniIdentificador(metadades.getIdentificador());
				arxiuDetall.setEniDataCaptura(metadades.getDataCaptura());
				arxiuDetall.setEniCsv(metadades.getCsv());
				arxiuDetall.setEniCsvDef(metadades.getCsvDef());
				if (metadades.getOrigen() != null) {
					switch (metadades.getOrigen()) {
					case CIUTADA:
						arxiuDetall.setEniOrigen(NtiOrigenEnumDto.CIUTADA);
						break;
					case ADMINISTRACIO:
						arxiuDetall.setEniOrigen(NtiOrigenEnumDto.ADMINISTRACIO);
						break;
					}
				}
				if (metadades.getEstatElaboracio() != null) {
					switch (metadades.getEstatElaboracio()) {
					case ORIGINAL:
						arxiuDetall.setEniEstatElaboracio(NtiEstadoElaboracionEnumDto.ORIGINAL);
						break;
					case COPIA_CF:
						arxiuDetall.setEniEstatElaboracio(NtiEstadoElaboracionEnumDto.COPIA_CF);
						break;
					case COPIA_DP:
						arxiuDetall.setEniEstatElaboracio(NtiEstadoElaboracionEnumDto.COPIA_DP);
						break;
					case COPIA_PR:
						arxiuDetall.setEniEstatElaboracio(NtiEstadoElaboracionEnumDto.COPIA_PR);
						break;
					case ALTRES:
						arxiuDetall.setEniEstatElaboracio(NtiEstadoElaboracionEnumDto.ALTRES);
						break;
					}
				}
				if (metadades.getTipusDocumental() != null) {
					switch (metadades.getTipusDocumental()) {
					case RESOLUCIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.RESOLUCIO);
						break;
					case ACORD:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ACORD);
						break;
					case CONTRACTE:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.CONTRACTE);
						break;
					case CONVENI:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.CONVENI);
						break;
					case DECLARACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.DECLARACIO);
						break;
					case COMUNICACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.COMUNICACIO);
						break;
					case NOTIFICACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.NOTIFICACIO);
						break;
					case PUBLICACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.PUBLICACIO);
						break;
					case JUSTIFICANT_RECEPCIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.JUSTIFICANT_RECEPCIO);
						break;
					case ACTA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ACTA);
						break;
					case CERTIFICAT:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.CERTIFICAT);
						break;
					case DILIGENCIA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.DILIGENCIA);
						break;
					case INFORME:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INFORME);
						break;
					case SOLICITUD:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.SOLICITUD);
						break;
					case DENUNCIA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.DENUNCIA);
						break;
					case ALEGACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ALEGACIO);
						break;
					case RECURS:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.RECURS);
						break;
					case COMUNICACIO_CIUTADA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.COMUNICACIO_CIUTADA);
						break;
					case FACTURA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.FACTURA);
						break;
					case ALTRES_INCAUTATS:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ALTRES_INCAUTATS);
						break;
					case ALTRES:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ALTRES);
						break;
					case COMPAREIXENSA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.COMPAREIXENSA);
						break;
					case CONVOCATORIA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.CONVOCATORIA);
						break;
					case DICTAMEN_COMISSIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.DICTAMEN_COMISSIO);
						break;
					case ESCRIT:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ESCRIT);
						break;
					case ESMENA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ESMENA);
						break;
					case INFORME_PONENCIA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INFORME_PONENCIA);
						break;
					case INICIATIVA_LEGISLATIVA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INICIATIVA_LEGISLATIVA);
						break;
					case INICIATIVA__LEGISLATIVA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INICIATIVA__LEGISLATIVA);
						break;
					case INSTRUCCIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INSTRUCCIO);
						break;
					case INTERPELACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.INTERPELACIO);
						break;
					case LLEI:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.LLEI);
						break;
					case MOCIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.MOCIO);
						break;
					case ORDRE_DIA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.ORDRE_DIA);
						break;
					case PETICIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.PETICIO);
						break;
					case PREGUNTA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.PREGUNTA);
						break;
					case PROPOSICIO_NO_LLEI:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.PROPOSICIO_NO_LLEI);
						break;
					case PROPOSTA_RESOLUCIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.PROPOSTA_RESOLUCIO);
						break;
					case RESPOSTA:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.RESPOSTA);
						break;
					case SOLICITUD_INFORMACIO:
						arxiuDetall.setEniTipusDocumental(NtiTipoDocumentalEnumDto.SOLICITUD_INFORMACIO);
						break;
					}
				}
				arxiuDetall.setEniOrgans(metadades.getOrgans());
				if (metadades.getFormat() != null) {
					arxiuDetall.setEniFormat(metadades.getFormat().toString());
				}
				if (metadades.getExtensio() != null) {
					arxiuDetall.setEniExtensio(metadades.getExtensio().toString());
				}
				arxiuDetall.setEniDocumentOrigenId(metadades.getIdentificadorOrigen());
				arxiuDetall.setMetadadesAddicionals(metadades.getMetadadesAddicionals());
				if (arxiuDocument.getContingut() != null) {
					arxiuDetall.setContingutArxiuNom(
							arxiuDocument.getContingut().getArxiuNom());
					arxiuDetall.setContingutTipusMime(
							arxiuDocument.getContingut().getTipusMime());
				}
			}
			if (firmes != null) {
				arxiuDetall.setFirmes(PluginHelper.toArxiusFirmesDto(firmes));
			}
		}
		return arxiuDetall;
	}

	@Override
	@Transactional(readOnly = true)
	public ArxiuFirmaDto getArxiuFirma(
			Long expedientId,
			Long documentStoreId,
			int firmaIndex) {
		logger.debug("Obtenint la firma de l'arxiu pel document (" +
				"expedientId=" + expedientId + ", " +
				"documentStoreId=" + documentStoreId + ", " +
				"firmaIndex=" + firmaIndex + ")");

		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, documentStoreId.toString(), documentStore.getCodi() + " (firma " + firmaIndex + ")");
		ArxiuFirmaDto arxiuFirma = null;
		if (expedient.isArxiuActiu()) {
			es.caib.pluginsib.arxiu.api.Document arxiuDocument = pluginHelper.arxiuDocumentInfo(
					documentStore.getArxiuUuid(),
					null,
					true,
					true);
			List<Firma> firmes = arxiuDocument.getFirmes();
			if (firmes != null) {
				List<ArxiuFirmaDto> firmesDtos = PluginHelper.toArxiusFirmesDto(firmes);
				if (firmesDtos.size() > firmaIndex)
					arxiuFirma = firmesDtos.get(firmaIndex);
			}
		}
		return arxiuFirma;
	}

	private String getExtensio(String arxiuNom) {
		int index = arxiuNom.lastIndexOf('.');
		if (index == -1) {
			return "";
		} else {
			return arxiuNom.substring(index + 1);
		}
	}

	@Transactional
	@Override
	public void notificacioActualitzarEstat(
			String identificador,
			String referencia) {

		Object lock;
		if(referencia != null) {
			Object objVal = new Object();
			lock = enviamentsInPorcess.putIfAbsent(referencia, objVal);
			if(lock == null)
				lock = objVal;
		} else {
			lock = new Object();
		}
		synchronized(lock) {
			List<IntegracioParametreDto> parametres = new ArrayList<IntegracioParametreDto>();
			parametres.add(new IntegracioParametreDto("identificador", identificador));
			parametres.add(new IntegracioParametreDto("referenciaEnviament", referencia));

			long t0 = System.currentTimeMillis();
			String accio = "Notificació de canvi d'estat";
			try {
				DocumentNotificacio notificacio = documentNotificacioRepository.findByEnviamentIdentificadorAndEnviamentReferencia(
					identificador,
					referencia);
				if (notificacio == null) {
					throw new NoTrobatException(DocumentNotificacio.class);
				}

				try {
					pluginHelper.notificacioActualitzarEstatEnviament(notificacio);
					pluginHelper.notificacioActualitzarEstat(notificacio);

					monitorIntegracioHelper.addAccioOk(
						MonitorIntegracioHelper.INTCODI_NOTIB,
						accio,
						IntegracioAccioTipusEnumDto.RECEPCIO,
						System.currentTimeMillis() - t0,
						parametres.toArray(new IntegracioParametreDto[parametres.size()]));
				} catch (Exception ex) {
					String errorDescripcio = "Error al accedir al plugin de notificacions";
					logger.error(errorDescripcio, ex);
					throw new RuntimeException(ex);
				}
			} catch (Throwable ex) {
				monitorIntegracioHelper.addAccioError(
					MonitorIntegracioHelper.INTCODI_NOTIB,
					accio,
					IntegracioAccioTipusEnumDto.RECEPCIO,
					System.currentTimeMillis() - t0,
					"Error actualitzant l'estat de les notificacions",
					ex,
					parametres.toArray(new IntegracioParametreDto[parametres.size()]));

			} finally {
				if (referencia != null)
					enviamentsInPorcess.remove(referencia);
			}
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void migrarArxiu(Long expedientId, Long documentStoreId) {
		// Comprovam si ja s'esta executant la migració per aquest document
		if(isCurrentlyMigrating(documentStoreId))
			return;
		logger.debug("Migrar el document (documentStoreId=" + documentStoreId + ") a l'arxiu");

		// Es llança una excepció si l'usuari conectat no te permisos sobre l'expedient
		expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.WRITE,
						ExtendedPermission.ADMINISTRATION});
		try {
			addCurrentlyMigrating(documentStoreId);
			this.migrateDocument(expedientId, documentStoreId);
		} finally {
			deleteCurrentlyMigrating(documentStoreId);
		}
	}

	@Transactional(propagation=Propagation.REQUIRES_NEW)
	public void trySincronitzarArxiu(
			Long expedientId,
			Long documentStoreId) {
		// Comprovam si ja s'esta executant la migració per aquest document
		if(isCurrentlyMigrating(documentStoreId))
			return;
		try {
			addCurrentlyMigrating(documentStoreId);
			self.migrateDocument(expedientId, documentStoreId);
		} catch(Exception e) {
			logger.debug(e.getMessage());
			DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
			Long reintents = documentStore.getSyncReintents();
			documentStore.setSyncReintentData(new Date());
			documentStore.setSyncReintents(reintents != null? reintents + 1 : 1);
		} finally {
			deleteCurrentlyMigrating(documentStoreId);
		}
	}

	@Transactional(propagation=Propagation.REQUIRES_NEW)
	public void migrateDocument(Long expedientId, Long documentStoreId) {
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		DocumentStore documentStore = documentStoreRepository.findById(documentStoreId).orElse(null);
		try {
			// Fa validacions prèvies
			if (!expedient.isArxiuActiu())
				throw new ValidacioException("Aquest document no es pot migrar perquè l'expedient no té activada la intagració amb l'arxiu");

			if (expedient.getArxiuUuid() == null || expedient.getArxiuUuid().isEmpty())
				throw new ValidacioException("L'expedient del document no està integrat a l'arxiu");

			// Valida que els documents siguin convertibles
			if(!PdfUtils.isArxiuConvertiblePdf(documentStore.getArxiuNom()))
				throw new ValidacioException("No es pot migrar el document perquè no és convertible a PDF");


			Document document = documentHelper.findDocumentPerInstanciaProcesICodi(
					expedient.getProcessInstanceId(),
					documentStore.getCodiDocument());

			ArxiuDto arxiu = documentHelper.getArxiuPerDocumentStoreId(
					documentStore.getId(),
					false,
					false,
					null);

			if (arxiu.getTipusMime() == null)
				arxiu.setTipusMime(documentHelper.getContentType(arxiu.getNom()));


			String documentNom = documentHelperV3.inArxiu(expedient.getProcessInstanceId(), "-", arxiu.getNom());
			String documentDescripcio =  documentStore.isAdjunt() ? documentStore.getAdjuntTitol() :  document.getNom();

			ContingutArxiu contingutArxiu = pluginHelper.arxiuDocumentCrearActualitzar(
					expedient,
					documentNom,
					documentDescripcio,
					documentStore,
					arxiu);
			documentStore.setArxiuUuid(contingutArxiu.getIdentificador());
			es.caib.pluginsib.arxiu.api.Document documentArxiu = pluginHelper.arxiuDocumentInfo(
					contingutArxiu.getIdentificador(),
					null,
					false,
					true);
			documentStore.setNtiIdentificador(
					documentArxiu.getMetadades().getIdentificador());

			if (documentStore.isSignat()) {

				pluginHelper.arxiuDocumentGuardarPdfFirmat(
						expedient,
						documentStore,
						documentNom,
						documentDescripcio,
						arxiu);
				documentArxiu = pluginHelper.arxiuDocumentInfo(
						documentStore.getArxiuUuid(),
						null,
						false,
						true);
				documentHelper.actualitzarNtiFirma(documentStore, documentArxiu);
			}
			documentStore.setArxiuContingut(null);
			documentStore.setDocumentValid(true);
			documentStore.setDocumentError(null);
		} catch (Exception ex) {
			String errorDescripcio = "Error migrant el document " + documentStore.getArxiuNom() + " de l'expedeient " + expedient.getTitol() + " a l'arxiu: " + ex.getMessage();
			logger.error(errorDescripcio, ex);
			throw new RuntimeException(
					errorDescripcio,
					ex);
		}
	}

	@Override
	@Transactional(readOnly = true)
	public Set<Long> findIdsDocumentsByExpedient(Long expedientId) {
				Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {ExtendedPermission.READ});
		return expedientDocumentHelper
			.findByExpedientAndProcess(expedientId, expedient.getProcessInstanceId())
			.stream()
			.map(DocumentStore::getId)
			.collect(Collectors.toSet());
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void processarFirmaClient(
			Long expedientId,
			String processInstanceId,
			Long documentStoreId,
			String arxiuNom,
			byte[] contingutFirmat) throws PermisDenegatException {
		logger.debug("Processar la firma en client (expedientId=" + expedientId + ", processInstanceId=" + processInstanceId + ", documentStoreId=" + documentStoreId + ", arxiuNom=" + arxiuNom + ")");

		// Comprova els permisos per modificar documents a l'expedient
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.DOC_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		DocumentStore documentStore = documentStoreRepository.findByIdAndProcessInstanceId(
				documentStoreId,
				processInstanceId);
		if (documentStore == null) {
			throw new NoTrobatException(
					DocumentStore.class,
					documentStoreId);
		}
		// Actualitza la informació del document firmat
		documentHelper.actualitzarDocument(
				documentStore.getId(),
				null,
				expedient.getProcessInstanceId(),
				documentStore.getDataDocument(),
				documentStore.getAdjuntTitol(),
				arxiuNom,
				contingutFirmat,
				new MimetypesFileTypeMap().getContentType(arxiuNom),
				true,
				false,
				null,
				documentStore.getNtiOrigen(),
				documentStore.getNtiEstadoElaboracion(),
				documentStore.getNtiTipoDocumental(),
				documentStore.getNtiIdDocumentoOrigen());

		// Enregistra la firma del document als logs

		// Afegeix el log a l'expedient
		AuditoriaAccio accioAuditoria = auditoriaAccioHelper.registrarAccioExpedient(
				expedient.getId(),
				AuditoriaAccioTipus.PROCES_DOCUMENT_FIRMAR,
				documentStore.isAdjunt() ?
						documentStore.getAdjuntTitol()
						:documentStore.getCodiDocument());

	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void enviarPortasignatures(
			DocumentDto document,
			List<DocumentDto> annexos,
			ExpedientDto expedientDto,
			String importancia,
			Date dataLimit,
			String tokenId,
			String processInstanceId,
			String transicioOK,
			String transicioKO,
			PortafirmesSimpleTipusEnumDto portafirmesTipus,
			String[] responsables,
			String portafirmesFluxId,
			PortafirmesTipusEnumDto fluxTipus) throws SistemaExternException {

		Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(String.valueOf(processInstanceId));

		List<PortafirmesFluxBlocDto> blocList = null;
		if (portafirmesFluxId == null) {
			blocList = new ArrayList<PortafirmesFluxBlocDto>();
			PortafirmesFluxBlocDto bloc = null;
			String[] responsablesCodis = responsables;
			if (responsablesCodis!=null && portafirmesTipus.equals(PortafirmesSimpleTipusEnumDto.SERIE)) {
				for (int i = 0; i < responsablesCodis.length; i++) {
					List<String> personesPas = new ArrayList<String>();
					bloc = new PortafirmesFluxBlocDto();
					personesPas.add(responsablesCodis[i]);
					bloc.setDestinataris(personesPas);
					bloc.setMinSignataris(1);
					bloc.setObligatorietats(new boolean[] {true});
					blocList.add(bloc);
				}
			} else { // PortafirmesSimpleTipusEnumDto.PARALEL
				bloc = new PortafirmesFluxBlocDto();
				List<String> personesPas = new ArrayList<String>();
				bloc.setMinSignataris(responsablesCodis.length);
				for (int i = 0; i < responsablesCodis.length; i++) {
					personesPas.add(responsablesCodis[i]);
				}
				bloc.setDestinataris(personesPas);
				boolean[] obligatorietats = new boolean[responsablesCodis.length];
				Arrays.fill(obligatorietats, true);
				bloc.setObligatorietats(obligatorietats);
				blocList.add(bloc);
			}
		}


		pluginHelper.portasignaturesEnviar(
				document,
				annexos,
				blocList,
				expedient,
				importancia,
				dataLimit,
				tokenId,
				processInstanceId,
				transicioOK,
				transicioKO,
				portafirmesTipus,
				portafirmesFluxId,
				fluxTipus);
	}

	private PersonaDto findPersonaCarrecAmbCodi(String codi) {
		logger.debug("Obtenint usuari/càrrec amb codi (codi=" + codi + ")");
		PersonaDto persona = null;
		try {
			persona = pluginHelper.personaFindAmbCodi(codi);
		} catch (NoTrobatException ex) {
			logger.error("No s'ha trobat cap usuari amb el codi " + codi + ". Procedim a cercar si és un càrrec.");
			persona = new PersonaDto();
			PortafirmesCarrecDto carrec = pluginHelper.portafirmesRecuperarCarrec(codi);
			if (carrec != null) {
				persona.setCodi(carrec.getCarrecId());
				persona.setNom(carrec.getCarrecName() + (carrec.getUsuariPersonaNom() != null ? " - " + carrec.getUsuariPersonaNom() : "") );
				persona.setDni(carrec.getUsuariPersonaNif());
			} else {
				throw new NoTrobatException(PersonaDto.class, codi);
			}
		}
		return persona;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void portafirmesCancelar(Integer documentId)
			throws SistemaExternException {
		pluginHelper.portasignaturesCancelar(documentId);

	}

    @Override
	@Transactional(readOnly = true)
    public List<DocumentInfoDto> getDocumentsNoUtilitzatsPerEstats(Long expedientId) {
		logger.debug("Consultant els documents no utilitzats de l'expedient (expedientId=" + expedientId + ")");
		List<DocumentInfoDto> documentsNoUtilitzats = new ArrayList<DocumentInfoDto>();
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, true, false, false, false);

		List<Document> documents = documentRepository.findByExpedientTipusId(expedient.getTipus().getId());
		List<ExpedientDocumentDto> documentsExpedient = documentHelper.findDocumentsPerInstanciaProces(expedient.getProcessInstanceId());
		Map<String, CampFormProperties> documentFormProperties = reglaHelper.getDocumentFormProperties(expedient.getTipus(), expedient.getEstat());

		if (documentsExpedient != null && !documentsExpedient.isEmpty()) {
			// Posa els codis dels documents utilitzats en un Set
			Set<String> codisDocumentsExistents = new HashSet<String>();
			for (ExpedientDocumentDto documentExpedient : documentsExpedient)
				codisDocumentsExistents.add(documentExpedient.getDocumentCodi());
			// Mira quins documents no s'han utilitzat i els retorna
			for(Document document: documents)
				if (!codisDocumentsExistents.contains(document.getCodi()) && !document.isPinbalActiu())
					documentsNoUtilitzats.add(toDocumentInfo(document, documentFormProperties.get(document.getCodi())));
			return documentsNoUtilitzats;
		} else {
			for(Document document: documents)
				if (!document.isPinbalActiu())
					documentsNoUtilitzats.add(toDocumentInfo(document, documentFormProperties.get(document.getCodi())));
		}
        return documentsNoUtilitzats;
    }

	private DocumentInfoDto toDocumentInfo(Document document, CampFormProperties campFormProperties) {
		return DocumentInfoDto.builder()
				.codi(document.getCodi())
				.documentNom(document.getNom())
				.plantilla(document.isPlantilla())
				.ntiOrigen(document.getNtiOrigen())
				.ntiEstadoElaboracion(document.getNtiEstadoElaboracion())
				.ntiTipoDocumental(document.getNtiTipoDocumental())
				.generarNomesTasca(document.isGenerarNomesTasca())
				.visible(campFormProperties != null ? campFormProperties.isVisible() : true)
				.editable(campFormProperties != null ? campFormProperties.isEditable() : true)
				.obligatori(campFormProperties != null ? campFormProperties.isObligatori() : false)
				.build();
	}

	public ExpedientDocumentDto findExpedientDocumentByDocumentStoreId(Long expedientId, Long documentStoreId) {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
			expedientId,
			true,
			false,
			false,
			false);
		DocumentStore ds = documentStoreRepository.getReferenceById(documentStoreId);
		Document document = documentRepository.findByExpedientTipusAndCodi(
			expedient.getTipus().getId(),
			ds.getCodi(),
			expedient.getTipus().getExpedientTipusPare() != null);
		return crearDtoPerDocumentExpedient(document, ds, expedient.isArxiuActiu());
	}

	private List<ExpedientDocumentDto> findExpedientDocumentsByExpedient(Long expedientId, String processInstanceId) {
		List<ExpedientDocumentDto> resultat = new ArrayList<ExpedientDocumentDto>();
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
			expedientId,
			true,
			false,
			false,
			false);

		List<Document> documentsTipusExpedient = documentRepository.findByExpedientTipusId(expedient.getTipus().getId());

		if(processInstanceId != null) {
			DefinicioProces definicioProces = expedientHelper.findDefinicioProcesByProcessInstanceId(processInstanceId);
			documentsTipusExpedient.addAll(documentRepository.findByDefinicioProcesId(definicioProces.getId()));
		}

		List<DocumentStore> documentStoreList = null;
		if(processInstanceId != null) {
			documentStoreList = expedientDocumentHelper.findByExpedientAndProcess(expedientId, processInstanceId);
		} else {
			documentStoreList = expedientDocumentHelper.findByExpedient(expedientId);
		}

		for(DocumentStore ds : documentStoreList) {
			ExpedientDocumentDto expedientDocument = null;
			for(Document d : documentsTipusExpedient) {
				if(d.getCodi().equals(ds.getCodi())) {
					expedientDocument = crearDtoPerDocumentExpedient(d, ds, expedient.isArxiuActiu());
					List<DocumentNotificacio> notificacios = documentNotificacioRepository.findByExpedientAndDocumentId(expedient, ds.getId());
					expedientDocument.setNotificat(!notificacios.isEmpty());
					break;
				}
			}
			if(expedientDocument != null) {
				resultat.add(expedientDocument);
			} else {
				resultat.add(crearDtoPerDocumentExpedient(null, ds, expedient.isArxiuActiu()));
			}
		}
		return resultat;
	}

	private ExpedientDocumentDto crearDtoPerDocumentExpedient(
		Document document,
		DocumentStore documentStore,
		boolean arxiuActiu) {
		ExpedientDocumentDto dto = new ExpedientDocumentDto();
		dto.setId(documentStore.getId());
		dto.setDataCreacio(documentStore.getDataCreacio());
		dto.setDataModificacio(documentStore.getDataModificacio());
		dto.setDataDocument(documentStore.getDataDocument());
		dto.setArxiuNom(calcularArxiuNom(documentStore, false));
		dto.setProcessInstanceId(documentStore.getProcessInstanceId());
		if(document != null) {
			dto.setDocumentId(document.getId());
			dto.setDocumentCodi(document.getCodi());
			dto.setDocumentNom(document.getNom());
			dto.setPortafirmesActiu(document.isPortafirmesActiu());
			dto.setPlantilla(document.isPlantilla());
			dto.setSignat(documentStore.isSignat());
		} else {
			dto.setAdjunt(documentStore.isAdjunt());
			dto.setAdjuntId(null);
			dto.setAdjuntTitol(documentStore.getAdjuntTitol());
			// Si el document no pertany a un tipus del tipus d'expedient s'ha de permetre enviar a portafirmes
			// https://github.com/GovernIB/helium/issues/1899
			dto.setPortafirmesActiu(true);
		}

		dto.setSignat(documentStore.isSignat());
		if (documentStore.isSignat()) {
			this.setSignautraUrlVerificacio(dto, documentStore, arxiuActiu);
		}
		dto.setRegistrat(documentStore.isRegistrat());
		if (documentStore.isRegistrat()) {
			dto.setRegistreEntrada(documentStore.isRegistreEntrada());
			dto.setRegistreNumero(documentStore.getRegistreNumero());
			dto.setRegistreData(documentStore.getRegistreData());
			dto.setRegistreOficinaCodi(documentStore.getRegistreOficinaCodi());
			dto.setRegistreOficinaNom(documentStore.getRegistreOficinaNom());
		}
		dto.setNtiVersion(documentStore.getNtiVersion());
		dto.setNtiIdentificador(documentStore.getNtiIdentificador());
		dto.setNtiOrgano(documentStore.getNtiOrgano());
		dto.setNtiOrigen(documentStore.getNtiOrigen());
		dto.setNtiEstadoElaboracion(documentStore.getNtiEstadoElaboracion());
		dto.setNtiNombreFormato(documentStore.getNtiNombreFormato());
		dto.setNtiTipoDocumental(documentStore.getNtiTipoDocumental());
		dto.setNtiIdOrigen(documentStore.getNtiIdDocumentoOrigen());
		dto.setNtiTipoFirma(documentStore.getNtiTipoFirma());
		dto.setNtiCsv(documentStore.getNtiCsv());
		dto.setNtiDefinicionGenCsv(documentStore.getNtiDefinicionGenCsv());
		dto.setArxiuUuid(documentStore.getArxiuUuid());
		dto.setDocumentValid(documentStore.isDocumentValid());
		dto.setDocumentError(documentStore.getDocumentError());
		dto.setAnotacioAnnexId(documentStore.getAnnexId());

		return dto;
	}

	/** Mètode per obtenir la URL per verificar la signatura. Si el documentStore té uuid s'asumeix que és a l'Arxiu i si no
	 * a Custòdia. En cas d'error informa de l'error en el DTO i enregistra l'error als logs.
	 *
	 * @param dto
	 * @param documentStore
	 */
	private void setSignautraUrlVerificacio(ExpedientDocumentDto dto, DocumentStore documentStore, boolean arxiuActiu) {
		String arxiuVerificacioBaseUrl = GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_ARXIU_VERIFICACIO_BASEURL);
		// Arxiu
		dto.setSignaturaUrlVerificacio(arxiuVerificacioBaseUrl + documentStore.getNtiCsv());
	}

	private String calcularArxiuNom(
		DocumentStore documentStore,
		boolean perSignar) {
		String nomOriginal = calcularArxiuNomOriginal(documentStore);
		String extensioDesti = calcularArxiuExtensioDesti(
			nomOriginal,
			documentStore,
			perSignar);
		return getNomArxiuAmbExtensio(
			documentStore.getArxiuNom(),
			extensioDesti);
	}

	private String calcularArxiuNomOriginal(
		DocumentStore documentStore) {
		String nomOriginal;
		if (documentStore.isSignat() && isSignaturaFileAttached() && PdfUtils.isArxiuConvertiblePdf(documentStore.getArxiuNom())) {
			nomOriginal = getNomArxiuAmbExtensio(
				documentStore.getArxiuNom(),
				getExtensioArxiuSignat());
		} else {
			nomOriginal = documentStore.getArxiuNom();
		}
		return nomOriginal;
	}
	private String calcularArxiuExtensioDesti(
		String nomOriginal,
		DocumentStore documentStore,
		boolean perSignar) {
		String extensioActual = null;
		int indexPunt = nomOriginal.lastIndexOf(".");
		if (indexPunt != -1)
			extensioActual = nomOriginal.substring(indexPunt + 1);
		String extensioDesti = extensioActual;
		if (perSignar && isActiuConversioSignatura()) {
			extensioDesti = getExtensioArxiuSignat();
		} else if (documentStore.isRegistrat()) {
			extensioDesti = getExtensioArxiuRegistrat();
		}
		return extensioDesti;
	}
	private String getNomArxiuAmbExtensio(
		String arxiuNomOriginal,
		String extensio) {
		if (!isActiuConversioSignatura())
			return arxiuNomOriginal;
		if (extensio == null)
			extensio = "";
		int indexPunt = arxiuNomOriginal.lastIndexOf(".");
		if (indexPunt != -1) {
			return arxiuNomOriginal.substring(0, indexPunt) + "." + extensio;
		} else {
			return arxiuNomOriginal + "." + extensio;
		}
	}

	@Override
	public String firmaSimpleWebStart(PersonaDto persona, ArxiuDto arxiu, String signId, String motiu, String lloc, String urlRetorn) {

		return pluginHelper.firmaSimpleWebStart(
				arxiu,
				signId,
				motiu,
				lloc,
				persona,
				urlRetorn);
	}

	@Override
	public FirmaResultatDto firmaSimpleWebEnd(String transactionID) {

		return pluginHelper.firmaSimpleWebEnd(transactionID);
	}

	@Override
	@Transactional(readOnly = true)
	public DocumentDto generarIndexExpedient(Long expedientId) throws Exception {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, new Permission[] {ExtendedPermission.READ});
		return documentHelperV3.generarIndexExpedient(expedient);
	}

	@Override
	@Transactional(readOnly = true)
	public DocumentDto exportarEniDocumentsAmbIndex(Long expedientId) throws Exception {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, new Permission[] {ExtendedPermission.READ});
		return documentHelperV3.exportarEniDocumentsAmbIndex(expedient);
	}

	@Override
	@Transactional(readOnly = true)
	public DocumentDto exportarEniExpedient(Long expedientId) throws Exception {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, new Permission[] {ExtendedPermission.READ});
		return documentHelperV3.exportarEniExpedient(expedient);
	}

	private static void addCurrentlyMigrating(Long expedientId) {
		synchronized(currentlyMigratingDocuments) {
			if(!currentlyMigratingDocuments.contains(expedientId))
				currentlyMigratingDocuments.add(expedientId);
		}
	}

	private static void deleteCurrentlyMigrating(Long id) {
		synchronized(currentlyMigratingDocuments) {
			currentlyMigratingDocuments.remove(id);
		}
	}

	private static boolean isCurrentlyMigrating(Long id) {
		synchronized(currentlyMigratingDocuments) {
			return currentlyMigratingDocuments.contains(id);
		}
	}

	@Override
	@Transactional
	public void firmaServidor(String processInstanceId, Long documentStoreId, String motiu, byte[] arxiuContingut) {
		documentHelperV3.firmaServidor(processInstanceId, documentStoreId, motiu, arxiuContingut);
	}

	private String getExtensioArxiuSignat() {
		return (String)GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CONVERSIO_SIGNATURA_EXTENSION);
	}
	private String getExtensioArxiuRegistrat() {
		return (String)GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CONVERSIO_REGISTRE_EXTENSION);
	}
	private boolean isSignaturaFileAttached() {
		return "true".equalsIgnoreCase((String)GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_SIGNATURA_PLUGIN_FILE_ATTACHED));
	}
	private boolean isActiuConversioSignatura() {
		String actiuConversio = (String)GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CONVERSIO_ACTIU);
		if (!"true".equalsIgnoreCase(actiuConversio))
			return false;
		String actiuConversioSignatura = (String)GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CONVERSIO_SIGNATURA_ACTIU);
		return "true".equalsIgnoreCase(actiuConversioSignatura);
	}

	private static final Logger logger = LoggerFactory.getLogger(ExpedientDocumentServiceImpl.class);
}
