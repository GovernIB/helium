/**
 *
 */
package es.caib.helium.logic.service;

import es.caib.helium.logic.retroces.AuditoriaSegellHelper;
import es.caib.helium.persistence.repository.AuditoriaConsultaRepository;
import es.caib.helium.persistence.entity.AuditoriaConsulta;
import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import es.caib.helium.commons.dto.AuditoriaConsultaDto;
import es.caib.helium.logic.retroces.AuditoriaConsultaHelper;
import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import java.util.Date;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.helper.ExpedientTipusHelper;
import es.caib.helium.logic.helper.EntornHelper;
import es.caib.helium.persistence.repository.AuditoriaResumRepository;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.AuditoriaResum;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.AuditoriaResumDto;
import es.caib.helium.commons.dto.AuditoriaFiltreDto;
import es.caib.helium.logic.retroces.AuditoriaArxiuHelper;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedSet;
import java.util.TreeSet;

import javax.annotation.Resource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.acls.model.Permission;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.dto.ExpedientTascaDto;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.bpmn.engine.WToken;
import es.caib.helium.logic.intf.service.ExpedientRegistreService;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.logic.retroces.RetrocesExecucioHelper;
import es.caib.helium.logic.retroces.RetrocesPurgaHelper;
import es.caib.helium.logic.retroces.RetrocesHelper;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.AuditoriaAccioHelper;
import es.caib.helium.logic.helper.TascaHelper;
import es.caib.helium.logic.helpers.MesuresTemporalsHelper;
import es.caib.helium.logic.security.ExtendedPermission;


/**
 * Implementació dels mètodes del servei ExpedientService.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class ExpedientRegistreServiceImpl implements ExpedientRegistreService {

	@Resource
	private AuditoriaConsultaRepository auditoriaConsultaRepository;
	@Resource
	private AuditoriaSegellHelper auditoriaSegellHelper;

	@org.springframework.beans.factory.annotation.Autowired
	private AuditoriaConsultaHelper auditoriaConsultaHelper;

	@Resource
	private AuditoriaAccioRepository auditoriaAccioRepository;

	@Resource
	private ExpedientHelper expedientHelper;
	@Resource
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private TascaHelper tascaHelper;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource
	private AuditoriaAccioHelper auditoriaAccioHelper;
	@Autowired
	private MesuresTemporalsHelper mesuresTemporalsHelper;
	@Resource
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Resource
	private RetrocesExecucioHelper retrocesExecucioHelper;
	@Autowired
	private RetrocesPurgaHelper retrocesPurgaHelper;
	@Autowired
	private es.caib.helium.logic.retroces.RetrocesPuntHelper retrocesPuntHelper;
	@Autowired
	private AuditoriaArxiuHelper auditoriaArxiuHelper;
	@Autowired
	private AuditoriaResumRepository auditoriaResumRepository;
	@Autowired
	private EntornHelper entornHelper;
	@Autowired
	private ExpedientTipusHelper expedientTipusHelper;
	@Autowired
	private PaginacioHelper paginacioHelper;




	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<AuditoriaAccioDto> registreFindExpedientCanvisEstat(
			Long expedientId,
			boolean detall) throws NoTrobatException {

		if (!detall) {
			// Operacions arrel (amb les accions incloses i l'estat de retrocés), de la més recent a la més antiga: el
			// client en calcula les estades en cada estat, que tenen en compte els retrocessos i els intents fallits
			Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
					expedientId,
					new Permission[] {
							ExtendedPermission.READ,
							ExtendedPermission.ADMINISTRATION});
			return operacions(expedient);
		}
		List<AuditoriaAccioDto> logs = new ArrayList<AuditoriaAccioDto>();
		for (AuditoriaAccio log : auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(expedientId)) {
			logs.add(conversioTipusHelper.convertir(log, AuditoriaAccioDto.class));
		}
		return logs;
	}




	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<AuditoriaAccioDto> registreFindOperacions(
			Long expedientId,
			RegistreFiltreDto filtre) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.REGISTRE, null, null);
		List<AuditoriaAccioDto> resposta = new ArrayList<AuditoriaAccioDto>();
		for (AuditoriaAccioDto dto : operacions(expedient)) {
			if (compleixFiltre(dto, filtre)) {
				resposta.add(dto);
			}
		}
		return resposta;
	}

	/**
	 * Operacions arrel de l'expedient (també les de l'auditoria arxivada), amb les accions incloses a {@code fills} i
	 * l'estat de retrocés, de la més recent a la més antiga.
	 */
	private List<AuditoriaAccioDto> operacions(Expedient expedient) {
		List<AuditoriaAccio> logs = new ArrayList<AuditoriaAccio>(auditoriaArxiuHelper.accionsArxivades(expedient));
		logs.addAll(auditoriaAccioRepository.findAmbExpedientIdOrdenatsPerData(expedient.getId()));
		// L'arxivat per antiguitat deixa a la taula operacions anteriors a les arxivades: cal ordenar-les juntes
		logs.sort(Comparator.comparing(AuditoriaAccio::getData, Comparator.nullsFirst(Comparator.naturalOrder()))
				.thenComparing(AuditoriaAccio::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
		Map<Long, AuditoriaAccioDto> arrels = new LinkedHashMap<Long, AuditoriaAccioDto>();
		List<AuditoriaAccio> fills = new ArrayList<AuditoriaAccio>();
		Set<Long> ids = new HashSet<Long>();
		for (AuditoriaAccio log : logs) {
			ids.add(log.getId());
		}
		for (AuditoriaAccio log : logs) {
			if (log.getOperacioPareId() != null && ids.contains(log.getOperacioPareId())) {
				fills.add(log);
			} else {
				arrels.put(log.getId(), RetrocesExecucioHelper.toDto(log, null));
			}
		}
		// Informació de retrocés (per blocs: Oracle limita els IN a 1000 elements)
		List<Long> arrelIds = new ArrayList<Long>(arrels.keySet());
		for (int i = 0; i < arrelIds.size(); i += 1000) {
			for (RetrocesOperacio retroces : retrocesOperacioRepository.findByAccioIdIn(
					arrelIds.subList(i, Math.min(i + 1000, arrelIds.size())))) {
				AuditoriaAccioDto dto = arrels.get(retroces.getAccioId());
				dto.setRetrocesEstat(retroces.getEstat().name());
				dto.setRetrocesTemporal(retroces.isTemporal());
				dto.setRetrocesBloquejant(retroces.isBloquejant());
				dto.setRetrocesAccioId(retroces.getRetrocesAccioId());
			}
		}
		for (AuditoriaAccio fill : fills) {
			arrels.get(fill.getOperacioPareId()).getFills().add(RetrocesExecucioHelper.toDto(fill, null));
		}
		List<AuditoriaAccioDto> resposta = new ArrayList<AuditoriaAccioDto>(arrels.values());
		Collections.reverse(resposta);
		return resposta;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public RegistreCanvisDto registreDetallCanvis(
			Long expedientId,
			Long accioId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		return retrocesExecucioHelper.detallCanvis(expedient, accioId);
	}

	@Override
	@Transactional(readOnly = true)
	public List<es.caib.helium.commons.dto.RetrocesPuntDto> registrePuntsFind(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		return retrocesPuntHelper.llistar(expedient);
	}

	@Override
	@Transactional
	public es.caib.helium.commons.dto.RetrocesPuntDto registrePuntCrear(
			Long expedientId,
			String nom) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_MANAGE,
						ExtendedPermission.SUPERVISION,
						ExtendedPermission.ADMINISTRATION});
		return retrocesPuntHelper.crear(expedient, nom);
	}

	@Override
	@Transactional
	public void registrePuntEsborrar(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_MANAGE,
						ExtendedPermission.SUPERVISION,
						ExtendedPermission.ADMINISTRATION});
		retrocesPuntHelper.esborrar(expedient, puntId);
	}

	@Override
	@Transactional(readOnly = true)
	public Long registrePuntOperacioRetroces(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		return retrocesPuntHelper.operacioRetroces(expedient, puntId);
	}

	@Override
	@Transactional(readOnly = true)
	public es.caib.helium.commons.dto.RegistreComparacioDto registreComparar(
			Long expedientId,
			String des,
			String fins) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		return retrocesPuntHelper.comparar(expedient, des, fins);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public RetrocesPrevisualitzacioDto registrePrevisualitzarRetroces(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_MANAGE,
						ExtendedPermission.SUPERVISION,
						ExtendedPermission.ADMINISTRATION});
		return retrocesExecucioHelper.previsualitzar(
				expedient,
				accioId,
				mode,
				isAdministrador(expedient));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void registreRetrocedir(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar) throws NoTrobatException, PermisDenegatException {
		registreRetrocedir(expedientId, accioId, mode, forcar, null);
	}

	@Override
	@Transactional
	public void registreRetrocedir(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar,
			java.util.Map<Long, String> versionsDocuments) throws NoTrobatException, PermisDenegatException {
		logger.debug("Retrocedint l'expedient (expedientId=" + expedientId + ", accioId=" + accioId + ", mode=" + mode
				+ ", forcar=" + forcar + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_MANAGE,
						ExtendedPermission.SUPERVISION,
						ExtendedPermission.ADMINISTRATION});
		mesuresTemporalsHelper.mesuraIniciar("Retrocedir " + mode, "expedient", expedient.getTipus().getNom());
		try {
			retrocesExecucioHelper.executar(
					expedient,
					accioId,
					mode,
					forcar,
					isAdministrador(expedient),
					versionsDocuments);
		} catch (RuntimeException ex) {
			RetrocesHelper.marcarError(ex);
			throw ex;
		} finally {
			mesuresTemporalsHelper.mesuraCalcular("Retrocedir " + mode, "expedient", expedient.getTipus().getNom());
		}
	}

	@Override
	@Transactional(readOnly = true)
	public RetrocesPrevisualitzacioDto registrePrevisualitzarTornarFlux(
			Long expedientId,
			String taskId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, PERMISOS_RETROCES);
		return retrocesExecucioHelper.previsualitzarFlux(expedient, taskId, isAdministrador(expedient));
	}

	@Override
	@Transactional
	public void registreTornarFlux(
			Long expedientId,
			String taskId,
			boolean forcar) throws NoTrobatException, PermisDenegatException {
		logger.debug("Tornant el flux de l'expedient a una tasca (expedientId=" + expedientId + ", taskId=" + taskId
				+ ", forcar=" + forcar + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(expedientId, PERMISOS_RETROCES);
		try {
			retrocesExecucioHelper.executarFlux(expedient, taskId, forcar, isAdministrador(expedient));
		} catch (RuntimeException ex) {
			RetrocesHelper.marcarError(ex);
			throw ex;
		}
	}

	private static final Permission[] PERMISOS_RETROCES = new Permission[] {
			ExtendedPermission.LOG_MANAGE,
			ExtendedPermission.SUPERVISION,
			ExtendedPermission.ADMINISTRATION};

	private boolean isAdministrador(Expedient expedient) {
		return expedientHelper.isGrantedAny(
				expedient,
				new Permission[] {ExtendedPermission.ADMINISTRATION});
	}

	private static boolean compleixFiltre(AuditoriaAccioDto dto, RegistreFiltreDto filtre) {
		if (filtre == null) {
			return true;
		}
		if (filtre.getUsuari() != null && !filtre.getUsuari().isBlank()
				&& (dto.getUsuari() == null || !dto.getUsuari().toLowerCase().contains(filtre.getUsuari().trim().toLowerCase()))) {
			return false;
		}
		if (filtre.getCategoria() != null) {
			boolean coincideix = filtre.getCategoria().name().equals(dto.getCategoria());
			for (AuditoriaAccioDto fill : dto.getFills()) {
				coincideix |= filtre.getCategoria().name().equals(fill.getCategoria());
			}
			if (!coincideix) {
				return false;
			}
		}
		if (filtre.getOrigen() != null && !filtre.getOrigen().name().equals(dto.getOrigen())) {
			return false;
		}
		if (filtre.getResultat() != null && !filtre.getResultat().isBlank() && !filtre.getResultat().equals(dto.getResultat())) {
			return false;
		}
		if (filtre.getDataInici() != null && dto.getData().before(filtre.getDataInici())) {
			return false;
		}
		if (filtre.getDataFi() != null) {
			Calendar fi = Calendar.getInstance();
			fi.setTime(filtre.getDataFi());
			fi.add(Calendar.DAY_OF_MONTH, 1);
			if (!dto.getData().before(fi.getTime())) {
				return false;
			}
		}
		return true;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void registreBuidarLog(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		logger.debug("Buidant logs de l'expedient("
				+ "expedientId=" + expedientId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_MANAGE,
						ExtendedPermission.SUPERVISION,
						ExtendedPermission.ADMINISTRATION});
		// La informació de retrocés (l'auditoria es conserva)
		retrocesPurgaHelper.buidarExpedient(expedient);
	}



	/**
	 * {@inheritDoc}
	 */
	@Override
	public AuditoriaAccioDto registreFindAccioById(
			Long accioId) throws NoTrobatException, PermisDenegatException {
		logger.debug("Consultant log donat el seu id (" +
				//"expedientId=" + expedientId + ", " +
				"accioId=" + accioId + ")");
		AuditoriaAccio log = auditoriaAccioRepository.findById(accioId)
				.orElseThrow(() -> new NoTrobatException(AuditoriaAccio.class, accioId));
		if (log.getExpedient() != null) {
			expedientHelper.getExpedientComprovantPermisos(
					log.getExpedient().getId(),
					new Permission[] {
							ExtendedPermission.LOG_READ,
							ExtendedPermission.ADMINISTRATION});
		}
		return RetrocesExecucioHelper.toDto(log, null);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<ExpedientTipusDto> auditoriaFindTipusPermesos(Long entornId) {
		return conversioTipusHelper.convertirList(tipusPermesosAuditoria(entornId), ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<AuditoriaAccioDto> auditoriaFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		AmbitAuditoria ambit = ambitAuditoria(entornId, filtre);
		Map<String, String> ordenacio = new HashMap<String, String>();
		ordenacio.put("expedientTipusNom", "expedientTipusId");
		Page<AuditoriaAccio> pagina = auditoriaAccioRepository.findPerFiltre(
				entornId,
				ambit.totsTipus,
				ambit.tipusIds,
				like(filtre.getUsuari()),
				like(filtre.getExpedientNumero()),
				filtre.getCategoria(),
				filtre.getOrigen(),
				filtre.getResultat() != null && !filtre.getResultat().isEmpty()
						? AuditoriaAccio.AuditoriaAccioResultat.valueOf(filtre.getResultat())
						: null,
				filtre.isNomesOperacions(),
				filtre.getDataInici(),
				fiDelDia(filtre.getDataFi()),
				paginacioParams.getPaginaTamany() > 0
						? paginacioHelper.toSpringDataPageable(paginacioParams, ordenacio)
						: PageRequest.of(0, AUDITORIA_MAX_FILES, Sort.by(Sort.Direction.DESC, "data", "id")));
		return paginacioHelper.toPaginaDto(
				pagina.getContent(),
				(int) pagina.getTotalElements(),
				paginacioParams.getPaginaTamany() > 0 ? paginacioParams : paginacioTota(pagina),
				log -> {
					AuditoriaAccioDto dto = RetrocesExecucioHelper.toDto(log, null);
					dto.setExpedientId(log.getExpedient() != null ? log.getExpedient().getId() : null);
					dto.setExpedientTipusNom(ambit.noms.get(log.getExpedientTipusId()));
					dto.setExpedientPerEstats(ambit.perEstats.contains(log.getExpedientTipusId()));
					return dto;
				});
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<AuditoriaResumDto> auditoriaResumFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		AmbitAuditoria ambit = ambitAuditoria(entornId, filtre);
		Map<String, String> ordenacio = new HashMap<String, String>();
		ordenacio.put("expedientTipusNom", "expedientTipusId");
		Page<AuditoriaResum> pagina = auditoriaResumRepository.findPerFiltre(
				entornId,
				ambit.totsTipus,
				ambit.tipusIds,
				like(filtre.getUsuari()),
				like(filtre.getExpedientNumero()),
				filtre.getDataInici(),
				fiDelDia(filtre.getDataFi()),
				paginacioHelper.toSpringDataPageable(paginacioParams, ordenacio));
		return paginacioHelper.toPaginaDto(
				pagina.getContent(),
				(int) pagina.getTotalElements(),
				paginacioParams,
				resum -> {
					AuditoriaResumDto dto = new AuditoriaResumDto();
					dto.setId(resum.getId());
					dto.setExpedientId(resum.getExpedientId());
					dto.setExpedientTipusId(resum.getExpedientTipusId());
					dto.setExpedientTipusNom(ambit.noms.get(resum.getExpedientTipusId()));
					dto.setExpedientNumero(resum.getExpedientNumero());
					dto.setUsuari(resum.getUsuari());
					dto.setPrimeraData(resum.getPrimeraData());
					dto.setDarreraData(resum.getDarreraData());
					dto.setOperacions(resum.getOperacions());
					dto.setCategories(resum.getCategories());
					return dto;
				});
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<AuditoriaConsultaDto> auditoriaConsultesFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		AmbitAuditoria ambit = ambitAuditoria(entornId, filtre);
		Map<String, String> ordenacio = new HashMap<String, String>();
		ordenacio.put("expedientTipusNom", "expedientTipusId");
		Page<AuditoriaConsulta> pagina = auditoriaConsultaRepository.findPerFiltre(
				entornId,
				ambit.totsTipus,
				ambit.tipusIds,
				like(filtre.getUsuari()),
				like(filtre.getExpedientNumero()),
				filtre.getDataInici(),
				fiDelDia(filtre.getDataFi()),
				paginacioParams.getPaginaTamany() > 0
						? paginacioHelper.toSpringDataPageable(paginacioParams, ordenacio)
						: PageRequest.of(0, AUDITORIA_MAX_FILES, Sort.by(Sort.Direction.DESC, "data", "id")));
		return paginacioHelper.toPaginaDto(
				pagina.getContent(),
				(int) pagina.getTotalElements(),
				paginacioParams.getPaginaTamany() > 0 ? paginacioParams : paginacioTota(pagina),
				consulta -> toDto(consulta, ambit.noms.get(consulta.getExpedientTipusId())));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<AuditoriaConsultaDto> registreConsultesFind(
			Long expedientId,
			PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		String nomTipus = expedient.getTipus() != null ? expedient.getTipus().getNom() : null;
		Page<AuditoriaConsulta> pagina = auditoriaConsultaRepository.findPerExpedient(
				expedient.getId(),
				null,
				null,
				null,
				null,
				paginacioParams.getPaginaTamany() > 0
						? paginacioHelper.toSpringDataPageable(paginacioParams)
						: PageRequest.of(0, AUDITORIA_MAX_FILES, Sort.by(Sort.Direction.DESC, "data", "id")));
		return paginacioHelper.toPaginaDto(
				pagina.getContent(),
				(int) pagina.getTotalElements(),
				paginacioParams.getPaginaTamany() > 0 ? paginacioParams : paginacioTota(pagina),
				consulta -> toDto(consulta, nomTipus));
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public es.caib.helium.commons.dto.FluxExpedientDto registreFlux(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		auditoriaConsultaHelper.registrar(expedient, AuditoriaConsultaElementEnumDto.REGISTRE, null, null);
		es.caib.helium.commons.dto.FluxExpedientDto flux = new es.caib.helium.commons.dto.FluxExpedientDto();
		flux.setExpedientId(expedient.getId());
		flux.setProcessInstanceId(expedient.getProcessInstanceId());
		flux.setHistoricPurgat(expedient.getHistoricPurgat() != null);
		if (expedient.getTipus().getTipus() != ExpedientTipusTipusEnumDto.FLOW || expedient.getProcessInstanceId() == null) {
			return flux;
		}
		flux.setProcessos(workflowEngineApi.getRecorregut(expedient.getProcessInstanceId()));
		// Diagrama de cada definició (una sola lectura per definició, encara que n'hi hagi diverses instàncies)
		Map<String, String> xmls = new HashMap<String, String>();
		for (es.caib.helium.commons.dto.FluxExpedientDto.Proces proces : flux.getProcessos()) {
			String definicioId = proces.getProcessDefinitionId();
			if (!xmls.containsKey(definicioId)) {
				String xml = null;
				try {
					xml = workflowEngineApi.getXml(definicioId);
				} catch (Exception ex) {
					logger.warn("No s'ha pogut llegir el diagrama de la definició " + definicioId, ex);
				}
				xmls.put(definicioId, xml);
			}
			proces.setXml(xmls.get(definicioId));
		}
		// Tasques tramitades on es pot tornar (retrocés temporal o només el flux), amb els permisos del retrocés
		if (!flux.isHistoricPurgat() && expedientHelper.isGrantedAny(expedient, PERMISOS_RETROCES)) {
			retrocesExecucioHelper.marcarDestinsFlux(expedient, flux.getProcessos());
		}
		return flux;
	}

	@Override
	@Transactional(readOnly = true)
	public AuditoriaVerificacioDto registreVerificarIntegritat(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {ExtendedPermission.ADMINISTRATION});
		AuditoriaVerificacioDto resultat = auditoriaSegellHelper.verificarExpedient(expedient);
		resultat.setExpedientId(expedient.getId());
		resultat.setExpedientNumero(expedient.getIdentificador());
		return resultat;
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditoriaConsultaDto> registreConsultesArxivades(Long expedientId, Long consultaId) {
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.LOG_READ,
						ExtendedPermission.ADMINISTRATION});
		AuditoriaConsulta resum = resumConsultes(consultaId);
		if (!expedient.getId().equals(resum.getExpedientId())) {
			throw new NoTrobatException(AuditoriaConsulta.class, consultaId);
		}
		String nomTipus = expedient.getTipus() != null ? expedient.getTipus().getNom() : null;
		List<AuditoriaConsultaDto> resposta = new ArrayList<AuditoriaConsultaDto>();
		for (AuditoriaConsulta consulta : auditoriaArxiuHelper.consultesArxivades(resum)) {
			resposta.add(toDto(consulta, nomTipus));
		}
		return resposta;
	}

	@Override
	@Transactional(readOnly = true)
	public List<AuditoriaConsultaDto> auditoriaConsultesArxivades(Long entornId, Long consultaId) {
		AmbitAuditoria ambit = ambitAuditoria(entornId, new AuditoriaFiltreDto());
		AuditoriaConsulta resum = resumConsultes(consultaId);
		boolean permes = entornId.equals(resum.getEntornId())
				&& (ambit.totsTipus || ambit.tipusIds.contains(resum.getExpedientTipusId()));
		if (!permes) {
			throw new PermisDenegatException(consultaId, AuditoriaConsulta.class, new Permission[] {ExtendedPermission.ADMINISTRATION});
		}
		List<AuditoriaConsultaDto> resposta = new ArrayList<AuditoriaConsultaDto>();
		for (AuditoriaConsulta consulta : auditoriaArxiuHelper.consultesArxivades(resum)) {
			resposta.add(toDto(consulta, ambit.noms.get(consulta.getExpedientTipusId())));
		}
		return resposta;
	}

	/** Fila "Resum del dia" de les consultes. */
	private AuditoriaConsulta resumConsultes(Long consultaId) {
		AuditoriaConsulta resum = auditoriaConsultaRepository.findById(consultaId).orElse(null);
		if (resum == null || resum.getElement() != AuditoriaConsultaElementEnumDto.RESUM_DIA) {
			throw new NoTrobatException(AuditoriaConsulta.class, consultaId);
		}
		return resum;
	}

	private static AuditoriaConsultaDto toDto(AuditoriaConsulta consulta, String nomTipus) {
		AuditoriaConsultaDto dto = new AuditoriaConsultaDto();
		dto.setId(consulta.getId());
		dto.setData(consulta.getData());
		dto.setUsuari(consulta.getUsuari());
		dto.setExpedientId(consulta.getExpedientId());
		dto.setExpedientTipusId(consulta.getExpedientTipusId());
		dto.setExpedientTipusNom(nomTipus);
		dto.setExpedientNumero(consulta.getExpedientNumero());
		dto.setElement(consulta.getElement() != null ? consulta.getElement().name() : null);
		dto.setElementId(consulta.getElementId());
		dto.setDescripcio(consulta.getDescripcio());
		dto.setOrigen(consulta.getOrigen() != null ? consulta.getOrigen().name() : null);
		return dto;
	}

	/** Màxim de files de l'exportació (consulta sense paginar). */
	private static final int AUDITORIA_MAX_FILES = 50000;

	private static class AmbitAuditoria {
		private boolean totsTipus;
		private List<Long> tipusIds = new ArrayList<Long>();
		private final Map<Long, String> noms = new HashMap<Long, String>();
		/** Tipus per estats (els noms d'acció de les seves files no diuen "del procés"). */
		private final java.util.Set<Long> perEstats = new java.util.HashSet<Long>();
	}

	/** Tipus d'expedient de la consulta: els que l'usuari pot consultar, restringits al del filtre si n'hi ha. */
	private AmbitAuditoria ambitAuditoria(Long entornId, AuditoriaFiltreDto filtre) {
		List<ExpedientTipus> permesos = tipusPermesosAuditoria(entornId);
		boolean adminEntorn = entornHelper.esAdminEntorn(entornId);
		if (permesos.isEmpty() && !adminEntorn) {
			throw new PermisDenegatException(
					entornId,
					es.caib.helium.persistence.entity.Entorn.class,
					new Permission[] {ExtendedPermission.ADMINISTRATION});
		}
		AmbitAuditoria ambit = new AmbitAuditoria();
		for (ExpedientTipus tipus : permesos) {
			ambit.noms.put(tipus.getId(), tipus.getNom());
			if (ExpedientTipusTipusEnumDto.ESTAT.equals(tipus.getTipus())) {
				ambit.perEstats.add(tipus.getId());
			}
		}
		if (filtre.getExpedientTipusId() != null) {
			if (!ambit.noms.containsKey(filtre.getExpedientTipusId())) {
				throw new PermisDenegatException(
						filtre.getExpedientTipusId(),
						ExpedientTipus.class,
						new Permission[] {ExtendedPermission.ADMINISTRATION});
			}
			ambit.tipusIds.add(filtre.getExpedientTipusId());
		} else if (adminEntorn) {
			// Inclou també les files sense tipus de l'entorn (p. ex. expedients esborrats abans de desnormalitzar)
			ambit.totsTipus = true;
		} else {
			ambit.tipusIds.addAll(ambit.noms.keySet());
		}
		if (ambit.tipusIds.isEmpty()) {
			// Una llista buida a l'"in" no és SQL vàlid
			ambit.tipusIds.add(-1L);
		}
		return ambit;
	}

	private List<ExpedientTipus> tipusPermesosAuditoria(Long entornId) {
		Entorn entorn = entornHelper.getEntornComprovantPermisos(entornId, true);
		if (entornHelper.esAdminEntorn(entornId)) {
			return expedientTipusHelper.findAmbEntorn(entorn);
		}
		return expedientTipusHelper.findAmbPermisos(
				entorn,
				new Permission[] {ExtendedPermission.ADMINISTRATION});
	}

	private static String like(String valor) {
		return valor != null && !valor.trim().isEmpty() ? "%" + valor.trim() + "%" : null;
	}

	private static Date fiDelDia(Date data) {
		if (data == null) {
			return null;
		}
		java.util.Calendar calendar = java.util.Calendar.getInstance();
		calendar.setTime(data);
		calendar.add(java.util.Calendar.DAY_OF_MONTH, 1);
		return calendar.getTime();
	}

	private static PaginacioParamsDto paginacioTota(Page<?> pagina) {
		PaginacioParamsDto params = new PaginacioParamsDto();
		params.setPaginaNum(0);
		params.setPaginaTamany(Math.max(1, pagina.getContent().size()));
		return params;
	}

	private static final Logger logger = LoggerFactory.getLogger(ExpedientRegistreServiceImpl.class);

}
