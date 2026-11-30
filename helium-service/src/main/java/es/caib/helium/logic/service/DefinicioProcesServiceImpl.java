/**
 *
 */
package es.caib.helium.logic.service;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Resource;

import es.caib.helium.bpmn.engine.WProcessDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.dto.CampDto;
import es.caib.helium.commons.dto.CampTascaDto;
import es.caib.helium.commons.dto.ConsultaDto;
import es.caib.helium.commons.dto.DefinicioProcesDto;
import es.caib.helium.commons.dto.DocumentDto;
import es.caib.helium.commons.dto.DocumentTascaDto;
import es.caib.helium.commons.dto.FirmaTascaDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.TascaDto;
import es.caib.helium.commons.dto.TerminiDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacio;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacioCommandDto;
import es.caib.helium.commons.utils.EntornActual;
import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.DefinicioProcesHelper;
import es.caib.helium.logic.helper.EntornHelper;
import es.caib.helium.logic.helper.ExpedientTipusHelper;
import es.caib.helium.logic.helper.HerenciaHelper;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.intf.service.DefinicioProcesService;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Camp;
import es.caib.helium.persistence.entity.CampTasca;
import es.caib.helium.persistence.entity.Consulta;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.Document;
import es.caib.helium.persistence.entity.DocumentTasca;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.FirmaTasca;
import es.caib.helium.persistence.entity.Tasca;
import es.caib.helium.persistence.entity.Termini;
import es.caib.helium.persistence.repository.CampAgrupacioRepository;
import es.caib.helium.persistence.repository.CampRegistreRepository;
import es.caib.helium.persistence.repository.CampRepository;
import es.caib.helium.persistence.repository.CampTascaRepository;
import es.caib.helium.persistence.repository.ConsultaRepository;
import es.caib.helium.persistence.repository.DefinicioProcesRepository;
import es.caib.helium.persistence.repository.DocumentRepository;
import es.caib.helium.persistence.repository.DocumentTascaRepository;
import es.caib.helium.persistence.repository.EnumeracioRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.FirmaTascaRepository;
import es.caib.helium.persistence.repository.TascaRepository;
import es.caib.helium.persistence.repository.TerminiRepository;

/**
 * Implementació del servei per a gestionar definicions de procés.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class DefinicioProcesServiceImpl implements DefinicioProcesService {

	@Resource
	private DefinicioProcesRepository definicioProcesRepository;
	@Resource
	private TascaRepository tascaRepository;
	@Resource
	private ConsultaRepository consultaRepository;
	@Resource
	private CampTascaRepository campTascaRepository;
	@Resource
	private CampRepository campRepository;
	@Resource
	private DocumentTascaRepository documentTascaRepository;
	@Resource
	private DocumentRepository documentRepository;
	@Resource
	private FirmaTascaRepository firmaTascaRepository;
	@Resource
	private TerminiRepository terminiRepository;
	@Resource
	private CampAgrupacioRepository campAgrupacioRepository;
	@Resource
	private EnumeracioRepository enumeracioRepository;
	@Resource
	private CampRegistreRepository campRegistreRepository;
	@Autowired
	private ExpedientTipusRepository expedientTipusRepository;

	@Resource
	private DefinicioProcesHelper definicioProcesHelper;
	@Resource
	private EntornHelper entornHelper;
	@Resource
	private ExpedientTipusHelper expedientTipusHelper;
	@Resource
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource
	private PaginacioHelper paginacioHelper;

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto findById(
			Long definicioProcesId) {
		logger.debug(
				"Consultant la definicio proces amb id (" +
				"definicioProcesId = " + definicioProcesId + ")");
		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);

		return conversioTipusHelper.convertir(
				definicioProces,
				DefinicioProcesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto findByEntornTipusIdAndBpmKey(
			Long entornId,
			Long expedientTipusId,
			String bpmKey) {
		logger.debug(
				"Consultant darrera versió definicio proces amb entornId, expedientTipusId i bpmKey (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"jbmpKey = " + bpmKey + ")");

		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);

		DefinicioProces definicioProces = definicioProcesRepository.findDarreraVersioAmbEntornTipusIBpmKey(
				entorn.getId(),
				expedientTipusId == null,
				expedientTipusId != null ? expedientTipusId : 0L,
			bpmKey);

		DefinicioProcesDto dto = null;
		if (definicioProces != null) {
			// Comprova l'accés
			if (definicioProces.getExpedientTipus() != null)
				expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(
						definicioProces.getExpedientTipus().getId());
			else
				entornHelper.getEntornComprovantPermisos(EntornActual.getEntornId(), true, true);

			dto = conversioTipusHelper.convertir(
					definicioProces,
					DefinicioProcesDto.class);
		}
		return dto;
	}

	/**
	 * Claus (bpmKey) dels processos que criden (activitats de crida), directament o a través d'altres subprocessos,
	 * les darreres versions de les definicions de procés del tipus d'expedient i, si n'hereta, del tipus pare.
	 */
	private Set<String> getClausProcessosCridats(Long entornId, ExpedientTipus expedientTipus, boolean ambHerencia) {
		List<DefinicioProces> definicions = new ArrayList<DefinicioProces>(
				definicioProcesRepository.findListDarreraVersioByAll(entornId, false, expedientTipus.getId(), false));
		if (ambHerencia) {
			definicions.addAll(definicioProcesRepository.findListDarreraVersioByAll(
					entornId,
					false,
					expedientTipus.getExpedientTipusPare().getId(),
					false));
		}
		Set<String> claus = new HashSet<String>();
		Set<String> visitades = new HashSet<String>();
		Deque<String> pendents = new ArrayDeque<String>();
		for (DefinicioProces definicio : definicions) {
			if (definicio.getBpmId() != null) {
				pendents.add(definicio.getBpmId());
			}
		}
		while (!pendents.isEmpty()) {
			String bpmId = pendents.poll();
			if (!visitades.add(bpmId)) {
				continue;
			}
			List<WProcessDefinition> cridats;
			try {
				cridats = workflowEngineApi.getSubProcessDefinitions(bpmId);
			} catch (Exception ex) {
				logger.warn("No s'han pogut consultar els subprocessos de la definició de procés " + bpmId, ex);
				continue;
			}
			for (WProcessDefinition cridat : cridats) {
				if (cridat != null) {
					claus.add(cridat.getKey());
					pendents.add(cridat.getId());
				}
			}
		}
		return claus;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<DefinicioProcesDto> findSubDefinicionsProces(Long definicioProcesId) {
		logger.debug(
				"Consultant la llista de sub processos per a una definició de procés (" +
				"definicioProcesId = " + definicioProcesId + ")");
		List<DefinicioProcesDto> resposta = new ArrayList<DefinicioProcesDto>();
		DefinicioProces definicioProces = definicioProcesRepository.getReferenceById(definicioProcesId);
		for (WProcessDefinition pd : workflowEngineApi.getSubProcessDefinitions(definicioProces.getBpmId())) {
			resposta.add(conversioTipusHelper.convertir(
				definicioProcesRepository.findByBpmId(pd.getId()),
				DefinicioProcesDto.class));
		}

		return resposta;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<DefinicioProcesDto> findAll(
			Long entornId,
			Long expedientTipusId,
			boolean incloureGlobals) {
		logger.debug(
				"Consultant la llista de definicions de processos (" +
				"entornId = " + entornId + ", " +
				"expedientTipusId = " + expedientTipusId + ", " +
				"incloureGlobals = " + incloureGlobals + ")");
		List<DefinicioProces> definicions = definicioProcesRepository.findListDarreraVersioByAll(
				entornId,
				expedientTipusId == null,
				expedientTipusId,
				incloureGlobals);
		return conversioTipusHelper.convertirList(
									definicions,
									DefinicioProcesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<DefinicioProcesDto> findPerDatatable(
			Long entornId,
			Long expedientTipusId,
			boolean incloureGlobals,
			boolean nomesGlobalsUtilitzades,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant les definicions de processos per datatable (" +
				"entornId=" + entornId + ", " +
				"filtre=" + filtre + ")");

		ExpedientTipus expedientTipus = expedientTipusId != null? expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(expedientTipusId) : null;

		// Determina si hi ha herència
		boolean ambHerencia = HerenciaHelper.ambHerencia(expedientTipus);

		// Globals: totes, o només les que criden les definicions del tipus d'expedient. La consulta no admet una llista buida.
		boolean totesGlobals = expedientTipus == null || !nomesGlobalsUtilitzades;
		Set<String> clausGlobals = totesGlobals || !incloureGlobals
				? new HashSet<String>()
				: getClausProcessosCridats(entornId, expedientTipus, ambHerencia);
		if (clausGlobals.isEmpty()) {
			clausGlobals.add("");
		}
		Page<DefinicioProces> page = definicioProcesRepository.findByFiltrePaginat(
				entornId,
				expedientTipusId == null,
				expedientTipusId,
				incloureGlobals,
				filtre == null || "".equals(filtre),
				filtre != null? filtre : "",
				ambHerencia,
				totesGlobals,
				clausGlobals,
				paginacioHelper.toSpringDataPageable(
						paginacioParams));

		PaginaDto<DefinicioProcesDto> pagina = paginacioHelper.toPaginaDto(
				page,
				DefinicioProcesDto.class);

		// Consulta els valors pels comptadors
		// List< Object[String jbpmKey, Long count]>
		List<String> paginaBpmKeys = new ArrayList<String>();
		for (DefinicioProcesDto d : pagina.getContingut()) {
					paginaBpmKeys.add(d.getBpmKey());
		}
		if (paginaBpmKeys.size() > 0) {
			// <[jbpmKey, expedientTipusId, count]>
			List<Object[]> countVersions = definicioProcesRepository.countVersions(
					entornId,
					paginaBpmKeys);
			// Omple els comptadors de tipus de camps
			String bpmKey;
			Long etId;
			Long count;
			List<Object[]> processats = new ArrayList<Object[]>();	// per esborrar la informació processada i reduir la cerca
			for (DefinicioProcesDto definicio: pagina.getContingut()) {
				for (Object[] countVersio: countVersions) {
					bpmKey = (String) countVersio[0];
					etId = (Long) countVersio[1];
					if (definicio.getBpmKey().equals(bpmKey)
							&& (
								(definicio.getExpedientTipus() == null && etId == null)
								|| (definicio.getExpedientTipus() != null && definicio.getExpedientTipus().getId().equals(etId)))) {
						count = (Long) countVersio[2];
						definicio.setVersioCount(count);
						processats.add(countVersio);
					}
				}
				countVersions.removeAll(processats);
				processats.clear();

				// Herencia
				if (ambHerencia
						&& definicio.getExpedientTipus() != null
						&& !expedientTipusId.equals(definicio.getExpedientTipus().getId()))
					definicio.setHeretat(true);
				if (ambHerencia) {
					// Llista d'heretats
					Set<Long> heretatsIds = new HashSet<Long>();
					for (DefinicioProces dp : page.getContent())
						if ( dp.getExpedientTipus() != null && !expedientTipusId.equals(dp.getExpedientTipus().getId()))
							heretatsIds.add(dp.getId());
					// Llistat d'elements sobreescrits
					Set<String> sobreescritsCodis = new HashSet<String>();
					for (DefinicioProces dp : definicioProcesRepository.findSobreescrits(
							expedientTipus.getId()))
						sobreescritsCodis.add(dp.getBpmKey());
					// Completa l'informació del dto
					for (DefinicioProcesDto dto: pagina.getContingut()) {
						// Sobreescriu, les globals no es marquen sobreescrites
						if (dto.getExpedientTipus() != null && sobreescritsCodis.contains(dto.getBpmKey()))
							dto.setSobreescriu(true);
						// Heretat
						if (heretatsIds.contains(dto.getId()) && ! dto.isSobreescriu())
							dto.setHeretat(true);
					}
				}
			}
		}
		return pagina;
	}

	@Override
	@Transactional(readOnly = true)
	public String getXml(Long entornId, Long definicioProcesId) {
		logger.debug(
			"Obtenint l'XML de la definició de procés (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId = " + definicioProcesId + ")");
		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (definicioProces != null) {
			try {
				return workflowEngineApi.getXml(definicioProces.getBpmId());
			} catch (IOException ex) {
				logger.error("Error obtenint l'XML de la definició de procés (" +
					"definicioProcesId=" + definicioProcesId + ")",
					ex);
				return null;
			}
		} else {
			throw new NoTrobatException(DefinicioProces.class, definicioProcesId);
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public DefinicioProcesDto importar(
			Long entornId,
			Long expedientTipusId,
			Long definicioProcesId,
			DefinicioProcesExportacioCommandDto command,
			DefinicioProcesExportacio importacio) {
		DefinicioProcesDto ret = null;
		logger.debug(
				"Important una definicio de proces (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + expedientTipusId + ", " +
				"definicioProcesId = " + definicioProcesId + ", " +
				"command = " + command + ", " +
				"importacio = " + importacio + ")");
		// Control d'accés
		entornHelper.getEntornComprovantPermisos(
				entornId,
				true);

		DefinicioProces importat = definicioProcesHelper.importar(
				entornId,
				expedientTipusId,
				definicioProcesId,
				importacio,
				command,
				command != null ? command.isSobreEscriure() : true);

		if (importat != null)
			ret = conversioTipusHelper.convertir(importat, DefinicioProcesDto.class);
		return ret;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesExportacio exportar(
		Long entornId,
		Long definicioProcesId,
		DefinicioProcesExportacioCommandDto command) {
		logger.debug(
			"Exportant la definició de proces (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId = " + definicioProcesId + ", " +
				"command = " + command + ")");
		// Control d'accés
		entornHelper.getEntornComprovantPermisos(
			entornId,
			true);
		// Obté l'objecte d'exportació
		DefinicioProcesExportacio definicioExortacio =
			definicioProcesHelper.getExportacio(
				definicioProcesId,
				command);
		return definicioExortacio;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void delete(
			Long entornId,
			Long definicioProcesId) throws Exception {
		logger.debug(
				"Esborrant una definicio de proces (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId = " + definicioProcesId + ")");
		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		Long expedientTipusId = null;
		// Control d'accés
		if (definicioProces.getExpedientTipus() != null) {
			expedientTipusId = definicioProces.getExpedientTipus().getId();
			expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		} else
			entornHelper.getEntornComprovantPermisos(EntornActual.getEntornId(), true, true);

		workflowEngineApi.esborrarDesplegament(
				definicioProces.getBpmId());
		//
		definicioProcesRepository.delete(definicioProces);
		if (definicioProces.getExpedientTipus() != null) {
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(definicioProces.getExpedientTipus().getId()).orElse(null);
			// Si era darrera versió de la definició de procés inicial del tipus d'expedient posa la propietat a null
			if (definicioProces.getBpmKey().equals(definicioProces.getExpedientTipus().getBpmProcessDefinitionKey())) {
				// Troba la darrera definició de procés
				definicioProces = definicioProcesRepository.findDarreraVersioAmbEntornTipusIBpmKey(
						expedientTipus.getEntorn().getId(),
						expedientTipusId == null,
						expedientTipusId != null ? expedientTipusId : 0L,
						definicioProces.getBpmKey());
				if (definicioProces == null) {
					expedientTipus.setBpmProcessDefinitionKey(null);
					expedientTipusRepository.save(expedientTipus);
				}
			} else {
				expedientTipus.getDefinicionsProces().remove(definicioProces);
				definicioProcesHelper.relacionarDarreresVersionsDefinicionsProces(expedientTipus.getDefinicionsProces());
			}
		}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void copiarDefinicioProces(Long origenId, Long destiId) {
		definicioProcesHelper.copiarDefinicioProces(origenId, destiId);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public String consultarStartTaskName(Long definicioProcesId) {
		logger.debug(
				"Consultant el nom de la tasca inicial de la definició de procés (" +
				"definicioProcesId = " + definicioProcesId + ")");

		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (definicioProces == null)
			throw new NoTrobatException(DefinicioProces.class, definicioProcesId);
		return definicioProces.getStartTaskName();
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<TascaDto> tascaFindPerDatatable(
			Long entornId,
			Long expedientTipusId,
			Long definicioProcesId,
			String filtre,
			PaginacioParamsDto paginacioParams) throws NoTrobatException {
		logger.debug(
				"Consultant les tasques de la definicio de proces pel datatable (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"definicioProcesId=" + definicioProcesId + ", " +
				"filtre=" + filtre + ")");

		PaginaDto<TascaDto> pagina = paginacioHelper.toPaginaDto(
				tascaRepository.findByFiltrePaginat(
						definicioProcesId,
						filtre == null || "".equals(filtre),
						filtre,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				TascaDto.class);

		// Marca la tasca com a incicial
		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (definicioProces.isHasStartTask()
				&& definicioProces.getStartTaskName() != null)
		{
			String startTaskName = definicioProces.getStartTaskName();
			if (startTaskName != null)
				for (TascaDto tasca : pagina.getContingut())
					if(tasca.getBpmName().equals(startTaskName)) {
						tasca.setInicial(true);
						break;
					}
		}

		ExpedientTipus expedientTipus = null;
		if ( expedientTipusId != null)
			expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(expedientTipusId);
		else if (definicioProces.getExpedientTipus() != null) {
			expedientTipus = definicioProces.getExpedientTipus();
			expedientTipusId = expedientTipus.getId();
		}

		// Determina si les tasques són heretades
		boolean definicioProcesHeretada = definicioProcesHelper.isDefinicioProcesHeretada(definicioProces, expedientTipus);
		if (definicioProcesHeretada) {
			for(TascaDto tasca : pagina.getContingut())
				tasca.setHeretat(true);
		}
		// S'han de llevar els camps, documents i firmes afegides per altres tipus d'expedients
		if (expedientTipusId != null) {
			for (TascaDto tasca : pagina.getContingut())
				this.filtrarDadesPerTipusExpedientId(tasca, expedientTipusId);
		}
		return pagina;
	}

	/** Mètode per treure de la llista de camps, documents i firmes aquelles que estiguin incloses per un tipus d'expedient diferent
	 * al de la definició de procés o que no estigui heretada. Filtra aquells no relacionats amb el tipus d'expedient o que no siguin
	 * heretats del tipus d'expedient pare.
	 * @param tasca
	 * @param expedientTipusId
	 */
	private void filtrarDadesPerTipusExpedientId(TascaDto tasca, Long expedientTipusId) {

		// Filtra els camps d'altres tipus d'expedients
		boolean campCorrecte;
		List<CampTascaDto> campsEsborrar = new ArrayList<CampTascaDto>();
		for (CampTascaDto camp : tasca.getCamps()) {
			// Camp directament relacionat a la definició de procés de la tasca o afegit pel tipus d'expedient
			campCorrecte = camp.getExpedientTipusId() == null || camp.getExpedientTipusId().equals(expedientTipusId);
			if (!campCorrecte)
				campsEsborrar.add(camp);
		}
		tasca.getCamps().removeAll(campsEsborrar);

		// Filtra els documents d'altres tipus d'expedients
		boolean documentCorrecte;
		List<DocumentTascaDto> documentsEsborrar = new ArrayList<DocumentTascaDto>();
		for (DocumentTascaDto document : tasca.getDocuments()) {
			// Camp directament relacionat a la definició de procés de la tasca o afegit pel tipus d'expedient
			documentCorrecte = document.getExpedientTipusId() == null || document.getExpedientTipusId().equals(expedientTipusId);
			if (!documentCorrecte)
				documentsEsborrar.add(document);
		}
		tasca.getDocuments().removeAll(documentsEsborrar);

		// Filtra les firmes d'altres tipus d'expedients
		boolean firmaCorrecte;
		List<FirmaTascaDto> firmesEsborrar = new ArrayList<FirmaTascaDto>();
		for (FirmaTascaDto firma : tasca.getFirmes()) {
			// Camp directament relacionat a la definició de procés de la tasca o afegit pel tipus d'expedient
			firmaCorrecte = firma.getExpedientTipusId() == null || firma.getExpedientTipusId().equals(expedientTipusId);
			if (!firmaCorrecte)
				firmesEsborrar.add(firma);
		}
		tasca.getFirmes().removeAll(firmesEsborrar);

	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<TascaDto> tascaFindAll(
			Long definicioProcesId) {
		logger.debug(
				"Consultant totes les tasques de la definicio de procés(" +
				"definicioProcesId=" + definicioProcesId + ")");

		return conversioTipusHelper.convertirList(
				tascaRepository.findByDefinicioProcesIdOrderByNomAsc(
						definicioProcesId),
				TascaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto tascaFindDefinicioProcesDeTasca(Long tascaId) {
		logger.debug(
				"Consultant la definicio de proces d'una tasca (" +
				"tascaId=" + tascaId + ")");

		return conversioTipusHelper.convertir(
				tascaRepository.findById(tascaId).orElse(null).getDefinicioProces(),
				DefinicioProcesDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public TascaDto tascaFindAmbId(Long expedientTipusId, Long tascaId) throws NoTrobatException {
		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);
		if (tasca == null) {
			throw new NoTrobatException(Tasca.class, tascaId);
		}
		TascaDto tascaDto = conversioTipusHelper.convertir(
				tasca,
				TascaDto.class);
		if (tasca.getDefinicioProces() != null)
			tascaDto.setDefinicioProcesId(tasca.getDefinicioProces().getId());

		// Determina si la tasca és heretada
		ExpedientTipus expedientTipus = expedientTipusId != null? expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(expedientTipusId) : null;
		boolean tascaHeretada = definicioProcesHelper.isTascaHeretada(tasca, expedientTipus);
		if (tascaHeretada) {
			tascaDto.setHeretat(true);
		} else {
			// La tasca no està heretada, s'han de llevar els camps, documents i firmes afegides per altres tipus d'expedients
			this.filtrarDadesPerTipusExpedientId(tascaDto, expedientTipusId);
		}
		return tascaDto;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public TascaDto tascaUpdate(TascaDto tasca)
			throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant la tasca de la definició de procés (" +
				"tasca.id=" + tasca.getId() + ", " +
				"tasca =" + tasca + ")");
		Tasca entity = tascaRepository.findById(tasca.getId()).orElse(null);

		entity.setId(tasca.getId());
		entity.setNom(tasca.getNom());

		entity.setMissatgeInfo(tasca.getMissatgeInfo());
		entity.setMissatgeWarn(tasca.getMissatgeWarn());
		entity.setNomScript(tasca.getNomScript());
		entity.setExpressioDelegacio(tasca.getExpressioDelegacio());//""/"on"
		entity.setRecursForm(tasca.getRecursForm());
		entity.setFormExtern(tasca.getFormExtern());
		entity.setTramitacioMassiva(tasca.isTramitacioMassiva());
		entity.setFinalitzacioSegonPla(tasca.isFinalitzacioSegonPla());
		entity.setAmbRepro(tasca.isAmbRepro());
		entity.setMostrarAgrupacions(tasca.isMostrarAgrupacions());

		return conversioTipusHelper.convertir(
				tascaRepository.save(entity),
				TascaDto.class);
	}

	@Override
	@Transactional
	public CampTascaDto tascaCampCreate(
			Long tascaId,
			CampTascaDto tascaCamp) throws PermisDenegatException {

		logger.debug(
				"Creant nou camp per una tasca de la definició de procés (" +
				"tascaId =" + tascaId + ", " +
				"tascaCamp=" + tascaCamp + ")");


		CampTasca entity = new CampTasca();

		entity.setOrder(campTascaRepository.getNextOrdre(tascaId, tascaCamp.getExpedientTipusId()));
		entity.setReadFrom(tascaCamp.isReadFrom());
		entity.setWriteTo(tascaCamp.isWriteTo());
		entity.setRequired(tascaCamp.isRequired());
		entity.setReadOnly(tascaCamp.isReadOnly());
		entity.setAmpleCols(12);
		entity.setBuitCols(0);
		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);
		entity.setTasca(tasca);
		entity.setCamp(campRepository.findById(tascaCamp.getCamp().getId()).orElse(null));
		if (tascaCamp.getExpedientTipusId() != null) {
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(tascaCamp.getExpedientTipusId()).orElse(null);
			// Només relaciona el camp tasca amb el tipus d'expedient si la tasca està heretada
			if (definicioProcesHelper.isTascaHeretada(tasca, expedientTipus))
				entity.setExpedientTipus(expedientTipus);
		}

		return conversioTipusHelper.convertir(
				campTascaRepository.save(entity),
				CampTascaDto.class);
	}



	@Override
	@Transactional
	public void tascaCampDelete(Long tascaCampId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la tascaCamp de la definició de procés (" +
				"tascaCampId=" + tascaCampId +  ")");

		CampTasca tascaCamp = campTascaRepository.findById(tascaCampId).orElse(null);
		Long expedientTipusId = tascaCamp.getExpedientTipus() != null? tascaCamp.getExpedientTipus().getId() : null;
		tascaCamp.getTasca().removeCamp(tascaCamp);
		campTascaRepository.delete(tascaCamp);
		campTascaRepository.flush();
		reordenarCampsTasca(tascaCamp.getTasca().getId(), expedientTipusId);
	}

	/** Funció per reasignar el valor d'ordre dins dels camps d'una tasca de tipus registre. */
	private void reordenarCampsTasca(
			Long tascaId,
			Long expedientTipusId) {
		List<CampTasca> tascaCamps = campTascaRepository.findAmbTascaIdOrdenats(
				tascaId,
				expedientTipusId);
		int i = 0;
		for (CampTasca c : tascaCamps) {
			c.setOrder(i);
			campTascaRepository.saveAndFlush(c);
			i++;
		}
	}

	@Override
	@Transactional
	public boolean tascaCampMourePosicio(
			Long campTascaId,
			Long expedientTipusId,
			int posicio) {

		boolean ret = false;
		CampTasca tascaCamp = campTascaRepository.findById(campTascaId).orElse(null);
		if (tascaCamp != null) {
			List<CampTasca> campsTasca = campTascaRepository.findAmbTascaIdOrdenats(
					tascaCamp.getTasca().getId(),
					expedientTipusId);
			int index = campsTasca.indexOf(tascaCamp);
			if(posicio != index) {
				tascaCamp = campsTasca.get(index);
				campsTasca.remove(tascaCamp);
				campsTasca.add(posicio, tascaCamp);
				int i=-1;
				for (CampTasca c : campsTasca) {
					c.setOrder(i);
					campTascaRepository.saveAndFlush(c);
					i--;
				}
				i = 0;
				for (CampTasca c : campsTasca) {
					c.setOrder(i);
					campTascaRepository.saveAndFlush(c);
					i++;
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<CampTascaDto> tascaCampFindPerDatatable(
			Long tascaId,
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els camps de la tasca d'una definició de proces per datatable (" +
				"tascaId=" + tascaId + ", " +
				"filtre=" + filtre + ")");

		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);

		// Consulta el tipus d'expedient
		ExpedientTipus expedientTipus = null;
		if (expedientTipusId != null)
			expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		else {
			expedientTipus = tasca.getDefinicioProces().getExpedientTipus();
			if (expedientTipus != null)
				expedientTipusId = expedientTipus.getId();
		}

		Page<CampTasca> page = campTascaRepository.findByFiltrePaginat(
				tascaId,
				expedientTipusId,
				filtre == null,
				filtre,
				paginacioHelper.toSpringDataPageable(
						paginacioParams));

		PaginaDto<CampTascaDto> pagina = paginacioHelper.toPaginaDto(
				page,
				CampTascaDto.class);
		// Herencia
		if (HerenciaHelper.ambHerencia(expedientTipus)) {
			// Consulta els sobreescrits
			Map<String, Camp> sobreescrits = new HashMap<String, Camp>();
			for (Camp c : campRepository.findSobreescrits(expedientTipusId))
				sobreescrits.put(c.getCodi(), c);
			// Construeix la llista d'heretats
			Set<Long> heretatsIds = new HashSet<Long>();
			Set<Long> campsHeretatsIds = new HashSet<Long>();
			for (CampTasca ct : page.getContent()) {
				if (definicioProcesHelper.isCampTascaHeretat(ct, expedientTipus))
					heretatsIds.add(ct.getId());
				if (definicioProcesHelper.isCampHeretat(ct.getCamp(), expedientTipus))
					campsHeretatsIds.add(ct.getCamp().getId());
			}
			// Escriu les propietats als dtos
			for (CampTascaDto dto : pagina.getContingut()) {
				// Determina si el campTasca és heretat segons si el tipus d'expedient de la tasca és igual al tipus d'expedient pare del tipus d'expedient passat com a paràmetre
				if (heretatsIds.contains(dto.getId()))
					dto.setHeretat(true);
				// Completa l'informació del camp del campTasca
				// Sobreescriu
				if (sobreescrits.containsKey(dto.getCamp().getCodi())) {
					dto.setCamp(conversioTipusHelper.convertir(sobreescrits.get(dto.getCamp().getCodi()), CampDto.class));
					dto.getCamp().setSobreescriu(true);
				}
				// Heretat
				if (campsHeretatsIds.contains(dto.getCamp().getId()) && ! dto.getCamp().isSobreescriu())
					dto.getCamp().setHeretat(true);
			}
		}
		return pagina;
	}

	@Override
	@Transactional
	public CampTascaDto tascaCampUpdate(CampTascaDto tascaCamp)
						throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant el parametre de la tasca de la definició de procés existent (" +
				"tascaCamp.id=" + tascaCamp.getId() + ", " +
				"tascaCamp =" + tascaCamp + ")");

		CampTasca entity = campTascaRepository.findById(tascaCamp.getId()).orElse(null);

		entity.setReadFrom(tascaCamp.isReadFrom());
		entity.setWriteTo(tascaCamp.isWriteTo());
		entity.setRequired(tascaCamp.isRequired());
		entity.setReadOnly(tascaCamp.isReadOnly());

		definirAmpleBuit(entity, tascaCamp);

		return conversioTipusHelper.convertir(
				campTascaRepository.save(entity),
				CampTascaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public CampTascaDto tascaCampFindById(
			Long expedientTipusId,
			Long campTascaId) {
		logger.debug(
				"Consultant el camp tasca amb id (" +
				"campTascaId = " + campTascaId + ")");
		CampTasca campTasca = campTascaRepository.findById(campTascaId).orElse(null);
		if (campTasca == null) {
			throw new NoTrobatException(CampTasca.class, campTascaId);
		}
		CampTascaDto dto = conversioTipusHelper.convertir(
				campTasca,
				CampTascaDto.class);

		if (expedientTipusId != null) {
			// Consulta el tipus d'expedient
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
			// Herència
			dto.setHeretat(definicioProcesHelper.isCampTascaHeretat(campTasca, expedientTipus));
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<CampTascaDto> tascaCampFindAll(Long expedientTipusId, Long tascaId) {
		logger.debug(
				"Consultant tots els camps de la tasca amb id (" +
				"tascaId = " + tascaId + ")");

		List<CampTasca> campsTasca = campTascaRepository.findAmbTascaIdOrdenats(tascaId, expedientTipusId);

		List<CampTascaDto> dtos = new ArrayList<CampTascaDto>();

		// Consulta la tasca i el tipus d'expedient
		ExpedientTipus expedientTipus = expedientTipusId != null ?
				expedientTipus = expedientTipusRepository.findById(expedientTipusId) .orElse(null)
				: null;

		CampTascaDto dto;
		for (CampTasca campTasca : campsTasca) {
			dto = conversioTipusHelper.convertir(
					campTasca,
					CampTascaDto.class);
			// Herencia
			dto.setHeretat(definicioProcesHelper.isCampTascaHeretat(campTasca, expedientTipus));
			dtos.add(dto);
		}
		return dtos;
	}



	@Override
	@Transactional
	public DocumentTascaDto tascaDocumentCreate(
			Long tascaId,
			DocumentTascaDto tascaDocument) throws PermisDenegatException {

		logger.debug(
				"Creant nou document per una tasca de la definició de procés (" +
				"tascaId =" + tascaId + ", " +
				"tascaDocument=" + tascaDocument + ")");

		DocumentTasca entity = new DocumentTasca();

		entity.setOrder(documentTascaRepository.getNextOrdre(tascaId, tascaDocument.getExpedientTipusId()));
		entity.setRequired(tascaDocument.isRequired());
		entity.setReadOnly(tascaDocument.isReadOnly());
		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);
		entity.setTasca(tasca);
		entity.setDocument(documentRepository.findById(tascaDocument.getDocument().getId()).orElse(null));
		if (tascaDocument.getExpedientTipusId() != null) {
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(tascaDocument.getExpedientTipusId()).orElse(null);
			// Només relaciona el camp tasca amb el tipus d'expedient si la tasca està heretada
			if (definicioProcesHelper.isTascaHeretada(tasca, expedientTipus))
				entity.setExpedientTipus(expedientTipus);
		}

		return conversioTipusHelper.convertir(
				documentTascaRepository.save(entity),
				DocumentTascaDto.class);
	}

	@Override
	@Transactional
	public void tascaDocumentDelete(Long tascaDocumentId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la tascaDocument de la definició de procés (" +
				"tascaDocumentId=" + tascaDocumentId +  ")");

		DocumentTasca tascaDocument = documentTascaRepository.findById(tascaDocumentId).orElse(null);
		Long expedientTipusId = tascaDocument.getExpedientTipus() != null? tascaDocument.getExpedientTipus().getId() : null;
		tascaDocument.getTasca().removeDocument(tascaDocument);
		documentTascaRepository.delete(tascaDocument);
		documentTascaRepository.flush();
		reordenarDocumentsTasca(
				tascaDocument.getTasca().getId(),
				expedientTipusId);
	}

	/** Funció per reasignar el valor d'ordre dins dels documents d'una tasca de tipus registre. */
	private void reordenarDocumentsTasca(
			Long tascaId,
			Long expedientTipusId) {
		List<DocumentTasca> tascaDocuments = documentTascaRepository.findAmbTascaOrdenats(tascaId, expedientTipusId);
		int i = 0;
		for (DocumentTasca c : tascaDocuments) {
			c.setOrder(i);
			documentTascaRepository.saveAndFlush(c);
			i++;
		}
	}

	@Override
	@Transactional
	public boolean tascaDocumentMourePosicio(
			Long id,
			Long expedientTipusId,
			int posicio) {

		boolean ret = false;
		DocumentTasca tascaDocument = documentTascaRepository.findById(id).orElse(null);
		if (tascaDocument != null) {
			if (expedientTipusId == null) {
				Tasca tasca = tascaRepository.findById(tascaDocument.getTasca().getId()).orElse(null);
				if (tasca.getDefinicioProces().getExpedientTipus() != null)
					expedientTipusId = tasca.getDefinicioProces().getExpedientTipus().getId();
			}
			List<DocumentTasca> documentsTasca = documentTascaRepository.findAmbTascaOrdenats(
					tascaDocument.getTasca().getId(),
					expedientTipusId);
			int index = documentsTasca.indexOf(tascaDocument);
			if(posicio != index) {
				tascaDocument = documentsTasca.get(index);
				documentsTasca.remove(tascaDocument);
				documentsTasca.add(posicio, tascaDocument);
				int i=-1;
				for (DocumentTasca c : documentsTasca) {
					c.setOrder(i);
					documentTascaRepository.saveAndFlush(c);
					i--;
				}
				i = 0;
				for (DocumentTasca c : documentsTasca) {
					c.setOrder(i);
					documentTascaRepository.saveAndFlush(c);
					i++;
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<DocumentTascaDto> tascaDocumentFindPerDatatable(
			Long tascaId,
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els documents de la tasca d'una definició de proces per datatable (" +
				"tascaId=" + tascaId + ", " +
				"filtre=" + filtre + ")");

		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);

		// Consulta el tipus d'expedient
		ExpedientTipus expedientTipus = null;
		if (expedientTipusId != null)
			expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		else {
			expedientTipus = tasca.getDefinicioProces().getExpedientTipus();
			if (expedientTipus != null)
				expedientTipusId = expedientTipus.getId();
		}
		Page<DocumentTasca> page = documentTascaRepository.findByFiltrePaginat(
				tascaId,
				expedientTipusId,
				filtre == null,
				filtre,
				paginacioHelper.toSpringDataPageable(
						paginacioParams));
		PaginaDto<DocumentTascaDto> pagina = paginacioHelper.toPaginaDto(
				page,
				DocumentTascaDto.class);
		// Herencia
		if (HerenciaHelper.ambHerencia(expedientTipus)) {
			// Consulta els sobreescrits
			Map<String, Document> sobreescrits = new HashMap<String, Document>();
			for (Document d : documentRepository.findSobreescrits(expedientTipusId))
				sobreescrits.put(d.getCodi(), d);
			// Construeix la llista d'heretats
			Set<Long> heretatsIds = new HashSet<Long>();
			Set<Long> documentsHeretatsIds = new HashSet<Long>();
			for (DocumentTasca ct : page.getContent()) {
				if (definicioProcesHelper.isDocumentTascaHeretat(ct, expedientTipus))
					heretatsIds.add(ct.getId());
				if (definicioProcesHelper.isDocumentHeretat(ct.getDocument(), expedientTipus))
					documentsHeretatsIds.add(ct.getDocument().getId());
			}
			Set<String> documentsSobreescritsCodis = new HashSet<String>();
			for (Document d : documentRepository.findSobreescrits(expedientTipusId)) {
				documentsSobreescritsCodis.add(d.getCodi());
			}
			// Escriu les propietats als dtos
			for (DocumentTascaDto dto : pagina.getContingut()) {
				// Determina si el documentTasca és heretat segons si el tipus d'expedient de la tasca és igual al tipus d'expedient pare del tipus d'expedient passat com a paràmetre
				if (heretatsIds.contains(dto.getId()))
					dto.setHeretat(true);
				// Completa l'informació del document del campTasca
				// Sobreescriu
				if (sobreescrits.containsKey(dto.getDocument().getCodi())) {
					dto.setDocument(conversioTipusHelper.convertir(sobreescrits.get(dto.getDocument().getCodi()), DocumentDto.class));
					dto.getDocument().setSobreescriu(true);
				}
				// Heretat
				if (documentsHeretatsIds.contains(dto.getDocument().getId()) && ! dto.getDocument().isSobreescriu())
					dto.getDocument().setHeretat(true);
			}
		}
		return pagina;
	}

	@Override
	@Transactional
	public DocumentTascaDto tascaDocumentUpdate(DocumentTascaDto tascaDocument)
						throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant el parametre de la tasca de la definició de procés existent (" +
				"tascaDocument.id=" + tascaDocument.getId() + ", " +
				"tascaDocument =" + tascaDocument + ")");

		DocumentTasca entity = documentTascaRepository.findById(tascaDocument.getId()).orElse(null);

		entity.setRequired(tascaDocument.isRequired());
		entity.setReadOnly(tascaDocument.isReadOnly());

		return conversioTipusHelper.convertir(
				documentTascaRepository.save(entity),
				DocumentTascaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DocumentTascaDto tascaDocumentFindById(
			Long expedientTipusId,
			Long documentTascaId) {
		logger.debug(
				"Consultant el document tasca amb id (" +
				"documentTascaId = " + documentTascaId + ")");
		DocumentTasca documentTasca = documentTascaRepository.findById(documentTascaId).orElse(null);
		if (documentTasca == null) {
			throw new NoTrobatException(DocumentTasca.class, documentTascaId);
		}
		DocumentTascaDto dto = conversioTipusHelper.convertir(
				documentTasca,
				DocumentTascaDto.class);

		// Herencia
		if (expedientTipusId != null) {
			// Consulta el tipus d'expedient
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
			// Herència
			dto.setHeretat(definicioProcesHelper.isDocumentTascaHeretat(documentTasca, expedientTipus));
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<DocumentTascaDto> tascaDocumentFindAll(Long expedientTipusId, Long tascaId) {
		logger.debug(
				"Consultant tots els documents de la tasca amb id (" +
				"tascaId = " + tascaId + ")");

		List<DocumentTasca> documentsTasca = documentTascaRepository.findAmbTascaIdOrdenats(tascaId, expedientTipusId);

		List<DocumentTascaDto> dtos = new ArrayList<DocumentTascaDto>();

		// Consulta la tasca i el tipus d'expedient
		ExpedientTipus expedientTipus = expedientTipusId != null ?
				expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null)
				: null;

		DocumentTascaDto dto;
		for (DocumentTasca documentTasca : documentsTasca) {
			dto = conversioTipusHelper.convertir(
					documentTasca,
					DocumentTascaDto.class);
			// Herencia
			dto.setHeretat(definicioProcesHelper.isDocumentTascaHeretat(documentTasca, expedientTipus));
			dtos.add(dto);
		}
		return dtos;
	}

	@Override
	@Transactional
	public FirmaTascaDto tascaFirmaCreate(
			Long tascaId,
			FirmaTascaDto tascaFirma) throws PermisDenegatException {

		logger.debug(
				"Creant nova firma per una tasca de la definició de procés (" +
				"tascaId =" + tascaId + ", " +
				"tascaFirma=" + tascaFirma + ")");

		FirmaTasca entity = new FirmaTasca();

		entity.setOrder(firmaTascaRepository.getNextOrdre(tascaId, tascaFirma.getExpedientTipusId()));
		entity.setRequired(tascaFirma.isRequired());
		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);
		entity.setTasca(tasca);
		entity.setDocument(documentRepository.findById(tascaFirma.getDocument().getId()).orElse(null));
		if (tascaFirma.getExpedientTipusId() != null) {
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(tascaFirma.getExpedientTipusId()).orElse(null);
			// Només relaciona el camp tasca amb el tipus d'expedient si la tasca està heretada
			if (definicioProcesHelper.isTascaHeretada(tasca, expedientTipus))
				entity.setExpedientTipus(expedientTipus);
		}

		return conversioTipusHelper.convertir(
				firmaTascaRepository.save(entity),
				FirmaTascaDto.class);
	}

	@Override
	@Transactional
	public void tascaFirmaDelete(Long tascaFirmaId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la tascaFirma de la definició de procés (" +
				"tascaFirmaId=" + tascaFirmaId +  ")");

		FirmaTasca tascaFirma = firmaTascaRepository.findById(tascaFirmaId).orElse(null);
		Long expedientTipusId = tascaFirma.getExpedientTipus() != null? tascaFirma.getExpedientTipus().getId() : null;
		firmaTascaRepository.delete(tascaFirma);
		firmaTascaRepository.flush();
		reordenarFirmesTasca(
				tascaFirma.getTasca().getId(),
				expedientTipusId);
	}

	/** Funció per reasignar el valor d'ordre dins de les firmes d'una tasca de tipus registre. */
	private void reordenarFirmesTasca(
			Long tascaId,
			Long expedientTipusId) {
		List<FirmaTasca> tascaFirmes = firmaTascaRepository.findAmbTascaIdOrdenats(tascaId, expedientTipusId);
		int i = 0;
		for (FirmaTasca c : tascaFirmes) {
			c.setOrder(i);
			firmaTascaRepository.saveAndFlush(c);
			i++;
		}
	}

	@Override
	@Transactional
	public boolean tascaFirmaMourePosicio(
			Long id,
			Long expedientTipusId,
			int posicio) {

		boolean ret = false;
		FirmaTasca tascaFirma = firmaTascaRepository.findById(id).orElse(null);
		if (tascaFirma != null) {
			if (expedientTipusId == null) {
				Tasca tasca = tascaRepository.findById(tascaFirma.getTasca().getId()).orElse(null);
				if (tasca.getDefinicioProces().getExpedientTipus() != null)
					expedientTipusId = tasca.getDefinicioProces().getExpedientTipus().getId();
			}
			List<FirmaTasca> firmesTasca = firmaTascaRepository.findAmbTascaIdOrdenats(
					tascaFirma.getTasca().getId(),
					expedientTipusId);
			int index = firmesTasca.indexOf(tascaFirma);
			if(posicio != index) {
				tascaFirma = firmesTasca.get(index);
				firmesTasca.remove(tascaFirma);
				firmesTasca.add(posicio, tascaFirma);
				int i=-1;
				for (FirmaTasca c : firmesTasca) {
					c.setOrder(i);
					firmaTascaRepository.saveAndFlush(c);
					i--;
				}
				i = 0;
				for (FirmaTasca c : firmesTasca) {
					c.setOrder(i);
					firmaTascaRepository.saveAndFlush(c);
					i++;
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<FirmaTascaDto> tascaFirmaFindPerDatatable(
			Long tascaId,
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant les firmes de la tasca d'una definició de proces per datatable (" +
				"tascaId=" + tascaId + ", " +
				"filtre=" + filtre + ")");

		Tasca tasca = tascaRepository.findById(tascaId).orElse(null);

		// Consulta el tipus d'expedient
		ExpedientTipus expedientTipus = null;
		if (expedientTipusId != null)
			expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		else {
			expedientTipus = tasca.getDefinicioProces().getExpedientTipus();
			if (expedientTipus != null)
				expedientTipusId = expedientTipus.getId();
		}
		Page<FirmaTasca> page = firmaTascaRepository.findByFiltrePaginat(
				tascaId,
				expedientTipusId,
				filtre == null,
				filtre,
				paginacioHelper.toSpringDataPageable(
						paginacioParams));
		PaginaDto<FirmaTascaDto> pagina = paginacioHelper.toPaginaDto(
				page,
				FirmaTascaDto.class);		// Herencia
		if (HerenciaHelper.ambHerencia(expedientTipus)) {
			// Consulta els sobreescrits
			Map<String, Document> sobreescrits = new HashMap<String, Document>();
			for (Document d : documentRepository.findSobreescrits(expedientTipusId))
				sobreescrits.put(d.getCodi(), d);
			// Construeix la llista d'heretats
			Set<Long> heretatsIds = new HashSet<Long>();
			Set<Long> documentsHeretatsIds = new HashSet<Long>();
			for (FirmaTasca ct : page.getContent()) {
				if (definicioProcesHelper.isFirmaTascaHeretada(ct, expedientTipus))
					heretatsIds.add(ct.getId());
				if (definicioProcesHelper.isDocumentHeretat(ct.getDocument(), expedientTipus))
					documentsHeretatsIds.add(ct.getDocument().getId());
			}
			// Escriu les propietats als dtos
			for (FirmaTascaDto dto : pagina.getContingut()) {
				// Determina si el documentTasca és heretat segons si el tipus d'expedient de la tasca és igual al tipus d'expedient pare del tipus d'expedient passat com a paràmetre
				if (heretatsIds.contains(dto.getId()))
					dto.setHeretat(true);
				// Completa l'informació del document del campTasca
				// Sobreescriu
				if (sobreescrits.containsKey(dto.getDocument().getCodi())) {
					dto.setDocument(conversioTipusHelper.convertir(sobreescrits.get(dto.getDocument().getCodi()), DocumentDto.class));
					dto.getDocument().setSobreescriu(true);
				}
				// Heretat
				if (documentsHeretatsIds.contains(dto.getDocument().getId()) && ! dto.getDocument().isSobreescriu())
					dto.getDocument().setHeretat(true);
			}
		}
		return pagina;
	}

	@Override
	@Transactional(readOnly = true)
	public FirmaTascaDto tascaFirmaFindAmbTascaDocument(
			Long tascaId,
			Long documentId,
			Long expedientTipusId) {
		logger.debug(
				"Consultant la firma per una tasca i document(" +
				"tascaId=" + tascaId +
				", documentId=" + documentId + ")");
		return conversioTipusHelper.convertir(
				firmaTascaRepository.findAmbDocumentTasca(documentId, tascaId, expedientTipusId),
				FirmaTascaDto.class);
	}

	@Override
	@Transactional
	public FirmaTascaDto tascaFirmaUpdate(FirmaTascaDto tascaFirma)
						throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant el parametre de la firma tasca de la definicio de proces (" +
				"tascaFirma.id=" + tascaFirma.getId() + ", " +
				"tascaFirma =" + tascaFirma + ")");

		FirmaTasca entity = firmaTascaRepository.findById(tascaFirma.getId()).orElse(null);

		entity.setRequired(tascaFirma.isRequired());

		return conversioTipusHelper.convertir(
				firmaTascaRepository.save(entity),
				FirmaTascaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public FirmaTascaDto tascaFirmaFindById(
			Long expedientTipusId,
			Long firmaTascaId) {
		logger.debug(
				"Consultant el document tasca amb id (" +
				"firmaTascaId = " + firmaTascaId + ")");
		FirmaTasca firmaTasca = firmaTascaRepository.findById(firmaTascaId).orElse(null);
		if (firmaTasca == null) {
			throw new NoTrobatException(FirmaTasca.class, firmaTascaId);
		}
		FirmaTascaDto dto = conversioTipusHelper.convertir(
				firmaTasca,
				FirmaTascaDto.class);

		// Herencia
		if (expedientTipusId != null) {
			// Consulta el tipus d'expedient
			ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
			// Herència
			dto.setHeretat(definicioProcesHelper.isFirmaTascaHeretada(firmaTasca, expedientTipus));
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<FirmaTascaDto> tascaFirmaFindAll(Long expedientTipusId, Long tascaId) {
		logger.debug(
				"Consultant tots els firmas de la tasca amb id (" +
				"tascaId = " + tascaId + ")");

		List<FirmaTasca> firmesTasca = firmaTascaRepository.findAmbTascaIdOrdenats(tascaId, expedientTipusId);

		List<FirmaTascaDto> dtos = new ArrayList<FirmaTascaDto>();

		// Consulta la tasca i el tipus d'expedient
		ExpedientTipus expedientTipus = expedientTipusId != null ?
				expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null)
				: null;

		FirmaTascaDto dto;
		for (FirmaTasca firmaTasca : firmesTasca) {
			dto = conversioTipusHelper.convertir(
					firmaTasca,
					FirmaTascaDto.class);
			// Herencia
			dto.setHeretat(definicioProcesHelper.isFirmaTascaHeretada(firmaTasca, expedientTipus));
			dtos.add(dto);
		}
		return dtos;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto findAmbIdPermisDissenyar(
			Long entornId,
			Long definicioProcesId) {
		logger.debug(
				"Consultant definicioProces amb id i amb permisos de disseny (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId = " + definicioProcesId + ")");
		// Recupera la definició de procés per id
		DefinicioProces definicioProces = definicioProcesRepository.findById(
				definicioProcesId).orElse(null);
		// Control d'accés
		if (definicioProces.getExpedientTipus() != null)
			expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
					definicioProces.getExpedientTipus().getId());
		else
			entornHelper.getEntornComprovantPermisos(EntornActual.getEntornId(), true, true);

		return conversioTipusHelper.convertir(
				definicioProces,
				DefinicioProcesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto findAmbIdPermisDissenyarDelegat(
			Long entornId,
			Long definicioProcesId) {
		logger.debug(
				"Consultant definicioProces amb id i amb permisos de disseny delegat (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId = " + definicioProcesId + ")");
		// Recupera la definició de procés per id
		DefinicioProces definicioProces = definicioProcesRepository.findById(
				definicioProcesId).orElse(null);
		// Control d'accés
		if (definicioProces.getExpedientTipus() != null)
			expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(
					definicioProces.getExpedientTipus().getId());
		else
			entornHelper.getEntornComprovantPermisos(EntornActual.getEntornId(), true, true);

		return conversioTipusHelper.convertir(
				definicioProces,
				DefinicioProcesDto.class);
	}
	// MANTENIMENT DE CONSULTES

	@Override
	@Transactional(readOnly = true)
	public List<ConsultaDto> consultaFindByEntorn(
			Long entornId) {
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		List<Consulta> consultans = consultaRepository.findByEntorn(entorn);
		return conversioTipusHelper.convertirList(
									consultans,
									ConsultaDto.class);
	}

	@Transactional(readOnly = true)
	public List<CampDto> campFindAllOrdenatsPerCodi(Long definicioProcesId) {
		logger.debug(
				"Consultant tots els camps de la definicio de proces per al desplegable " +
				" de camps del registre (definicioProcesId=" + definicioProcesId + ")");

		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (definicioProces == null)
			throw new NoTrobatException(DefinicioProces.class, definicioProcesId);

		List<Camp> camps = campRepository.findByDefinicioProcesOrderByCodiAsc(definicioProces);

		return conversioTipusHelper.convertirList(
				camps,
				CampDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<TerminiDto> terminiFindAll(
			Long definicioProcesId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Consultant tots els terminis de la definicio de proces per al desplegable " +
				" de documents de la tasca a la definicio de processos (definicioProcesId=" + definicioProcesId + ")");

		List<Termini> terminis = terminiRepository.findByDefinicioProcesId(definicioProcesId);

		return conversioTipusHelper.convertirList(
									terminis,
									TerminiDto.class);
	}

	private void definirAmpleBuit(CampTasca entity, CampTascaDto tascaCamp) {
		int ample = tascaCamp.getAmpleCols();
		int buit = tascaCamp.getBuitCols();

		if (ample > 12)
			ample = 12;
		else if (ample <= 0)
			ample = 1;

		if (buit > 12)
			buit = 12;
		else if (buit < -12)
			buit = -12;

		int absAmple = Math.abs(ample);
		int absBuit = Math.abs(buit);
		int totalCols = absAmple + absBuit;
		if (totalCols > 12) {
			int diff = totalCols - 12;
			if (buit >= 0)
				buit -= diff;
			else
				buit += diff;
		}

		entity.setAmpleCols(ample);
		entity.setBuitCols(buit);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void relacionarDarreresVersions(Long expedientTipusId) {
		logger.debug(
				"Relacionant les darreres versions de les definicions de procés del tipus d'expedient (" +
				"expedientTipusId = " + expedientTipusId + ")");

		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		definicioProcesHelper.relacionarDarreresVersionsDefinicionsProces(expedientTipus.getDefinicionsProces());
	}

	private static final Logger logger = LoggerFactory.getLogger(DefinicioProcesServiceImpl.class);

	@Override
	public DefinicioProcesDto findAmbProcessInstanceId(String processInstanceId) {
		logger.debug(
				"Consultant la definició de procés a partir de la instància de procés (" +
				"processInstanceId = " + processInstanceId + ")");

		WProcessInstance pi = workflowEngineApi.getProcessInstance(processInstanceId);
		DefinicioProces dp = definicioProcesRepository.findByBpmId(pi.getProcessDefinitionId());
		return conversioTipusHelper.convertir(dp, DefinicioProcesDto.class);
	}
	@Override
	@Transactional(readOnly = true)
	public DefinicioProcesDto findByBpmKeyAndVersio(String defprocBpmKey, int versio) {
		logger.debug(
				"Consultant la definició de procés a partir del codi i versió (" +
				"defprocKey = " + defprocBpmKey + ", versio = " + versio + ")");
		DefinicioProces dp = definicioProcesRepository.findByBpmKeyAndVersio(defprocBpmKey, versio);
		return conversioTipusHelper.convertir(dp, DefinicioProcesDto.class);
	}

	@Override
	@Transactional
	public DefinicioProcesDto update(long entornId, long definicioProcesId, String etiqueta, boolean hasStartTask) {
		logger.debug(
				"Modificant definició de procés existent (" +
				"entornId=" + entornId + ", " +
				"definicioProcesId=" + definicioProcesId + ", " +
				"etiqueta=" + etiqueta + ", " +
				"hasStartTask=" + hasStartTask + ")");

		entornHelper.getEntornComprovantPermisos(
				entornId,
				true,
				false);
		DefinicioProces entity = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (entity == null) {
			throw new NoTrobatException(DefinicioProces.class, definicioProcesId);
		}
		entity.setEtiqueta(etiqueta);
		if (hasStartTask) {
			// Recupera la tasca inicial del flux i l'informa, si no en té llença excepció
			String startTaskName = workflowEngineApi.getStartTaskName(entity.getBpmId());
			if (startTaskName == null) {
				throw new RuntimeException("El flux associat a la definició de procés " + entity.getIdPerMostrar() + " no té tasca inicial.");
			}
			entity.setStartTaskName(startTaskName);
		} else {
			// Esborra el codi de la tasca inicial
			entity.setStartTaskName(null);
		}
		entity.setHasStartTask(hasStartTask);

		return conversioTipusHelper.convertir(
				definicioProcesRepository.save(entity),
				DefinicioProcesDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public String checkTascaInicial(long definicioProcesId) {
		logger.debug(
				"Comprovant la tasca inicial del flux d'una definició de procés (" +
				"definicioProcesId=" + definicioProcesId + ")");

		DefinicioProces entity = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (entity == null) {
			throw new NoTrobatException(DefinicioProces.class, definicioProcesId);
		}
		String tartTaskName = workflowEngineApi.getStartTaskName(entity.getBpmId());
		return tartTaskName;
	}

}
