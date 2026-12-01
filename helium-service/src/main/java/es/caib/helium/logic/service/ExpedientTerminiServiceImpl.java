package es.caib.helium.logic.service;

import es.caib.helium.logic.helper.ExpedientLoggerHelper;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import es.caib.helium.commons.config.PropertyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.acls.model.Permission;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.dto.FestiuDto;
import es.caib.helium.commons.dto.TerminiDto;
import es.caib.helium.commons.dto.TerminiIniciatDto;
import es.caib.helium.commons.dto.regles.CampFormProperties;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.commons.utils.MessageHelper;
import es.caib.helium.logic.intf.service.ExpedientTerminiService;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.Festiu;
import es.caib.helium.persistence.entity.Registre;
import es.caib.helium.persistence.entity.Termini;
import es.caib.helium.persistence.entity.TerminiIniciat;
import es.caib.helium.persistence.repository.EstatRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.FestiuRepository;
import es.caib.helium.persistence.repository.RegistreRepository;
import es.caib.helium.persistence.repository.TerminiIniciatRepository;
import es.caib.helium.persistence.repository.TerminiRepository;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.TerminiHelper;
import es.caib.helium.logic.regles.ReglaHelper;
import es.caib.helium.logic.security.ExtendedPermission;

/**
 * Servei per gestionar els terminis dels expedients
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class ExpedientTerminiServiceImpl implements ExpedientTerminiService {
	@javax.annotation.Resource
	@org.springframework.context.annotation.Lazy
	private ExpedientLoggerHelper expedientLoggerHelper;


	@Resource
	private TerminiRepository terminiRepository;
	@Resource
	private FestiuRepository festiuRepository;
	@Resource
	private MessageHelper messageHelper;
	@Resource
	private TerminiIniciatRepository terminiIniciatRepository;
	@Resource
	private RegistreRepository registreRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private EstatRepository estatRepository;
	@Resource
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource
	private ExpedientHelper expedientHelper;
	@Resource
	private TerminiHelper terminiHelper;

	@Resource
	private ReglaHelper reglaHelper;


	/**
	 * {@inheritDoc}
	 */
	@Transactional
	@Override
	public TerminiIniciatDto iniciar(
			Long expedientId,
			String processInstanceId,
			Long terminiId,
			Date data,
			boolean esDataFi) {
		logger.debug("Iniciant termini (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiId=" + terminiId + ", " +
				"data=" + data + ", " +
				"esDataFi=" + esDataFi + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		return 	terminiHelper.iniciar(terminiId, processInstanceId, data, esDataFi, true);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void modificar(
			Long expedientId,
			String processInstanceId,
			Long terminiIniciatId,
			Date data,
			int anys,
			int mesos,
			int dies,
			boolean esDataFi) {
		logger.debug("Modificant termini iniciat (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiIniciatId=" + terminiIniciatId + ", " +
				"data=" + data + ", " +
				"anys=" + anys + ", " +
				"mesos=" + mesos + ", " +
				"dies=" + dies + ", " +
				"esDataFi=" + esDataFi + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		cancelar(
				expedientId,
				processInstanceId,
				terminiIniciatId,
				new Date());

		TerminiIniciat terminiIniciat = terminiIniciatRepository.findById(terminiIniciatId).orElse(null);

		terminiHelper.iniciar(
				terminiIniciat.getTermini().getId(),
				processInstanceId,
				data,
				anys,
				mesos,
				dies,
				esDataFi,
				true);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void suspendre(
			Long expedientId,
			String processInstanceId,
			Long terminiIniciatId,
			Date data) {
		logger.debug("Suspenent termini iniciat (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiIniciatId=" + terminiIniciatId + ", " +
				"data=" + data + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		TerminiIniciat terminiIniciat = comprovarTerminiIniciat(
				processInstanceId,
				terminiIniciatId,
				true,
				false);
		terminiIniciat.setDataAturada(data);
		suspendTimers(terminiIniciat);
		registrarTermini(expedient.getId(), processInstanceId, ExpedientLogAccioTipus.TERMINI_PAUSAR, terminiIniciat);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void reprendre(
			Long expedientId,
			String processInstanceId,
			Long terminiIniciatId,
			Date data) {
		logger.debug("Reprenent termini suspès (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiIniciatId=" + terminiIniciatId + ", " +
				"data=" + data + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		TerminiIniciat terminiIniciat = comprovarTerminiIniciat(
				processInstanceId,
				terminiIniciatId,
				false,
				true);
		int diesAturat = terminiIniciat.getNumDiesAturadaActual(data);
		terminiIniciat.setDiesAturat(terminiIniciat.getDiesAturat() + diesAturat);
		terminiIniciat.setDataAturada(null);
		resumeTimers(terminiIniciat);
		registrarTermini(expedient.getId(), processInstanceId, ExpedientLogAccioTipus.TERMINI_CONTINUAR, terminiIniciat);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void cancelar(
			Long expedientId,
			String processInstanceId,
			Long terminiIniciatId,
			Date data) throws IllegalStateException {
		logger.debug("Cancelant termini iniciat (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiIniciatId=" + terminiIniciatId + ", " +
				"data=" + data + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		TerminiIniciat terminiIniciat = comprovarTerminiIniciat(
				processInstanceId,
				terminiIniciatId,
				true,
				false);
		terminiIniciat.setDataCancelacio(data);
		suspendTimers(terminiIniciat);
		registrarTermini(expedient.getId(), processInstanceId, ExpedientLogAccioTipus.TERMINI_CANCELAR, terminiIniciat);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<TerminiDto> findAmbProcessInstanceId(
			Long expedientId,
			String processInstanceId) {
		logger.debug("Consultant terminis per a la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.READ,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		List<Termini> terminis = null;
		if (expedient.getTipus().isAmbInfoPropia()) {
			terminis = terminiHelper.findByExpedientTipusAmbHerencia(expedient.getTipus());
		} else {
			DefinicioProces definicioProces = expedientHelper.findDefinicioProcesByProcessInstanceId(
					processInstanceId);
			terminis = terminiRepository.findByDefinicioProcesId(definicioProces.getId());
		}
		return conversioTipusHelper.convertirList(
				terminis,
				TerminiDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<TerminiIniciatDto> iniciatFindAmbProcessInstanceId(
			Long expedientId,
			String processInstanceId) {
		logger.debug("Consultant terminis iniciats per a la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.READ,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		List<TerminiIniciat> terminiIniciats = terminiIniciatRepository.findByProcessInstanceId(processInstanceId);
		return conversioTipusHelper.convertirList(terminiIniciats, TerminiIniciatDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public TerminiIniciatDto iniciatFindAmbId(
			Long expedientId,
			String processInstanceId,
			Long terminiIniciatId) {
		logger.debug("Consultant terminis iniciats per a la instància de procés (" +
				"expedientId=" + expedientId + ", " +
				"processInstanceId=" + processInstanceId + ", " +
				"terminiIniciatId=" + terminiIniciatId + ")");
		Expedient expedient = expedientHelper.getExpedientComprovantPermisos(
				expedientId,
				new Permission[] {
						ExtendedPermission.TERM_MANAGE,
						ExtendedPermission.ADMINISTRATION});
		expedientHelper.comprovarInstanciaProces(
				expedient,
				processInstanceId);
		TerminiIniciat terminiIniciat = terminiIniciatRepository.findById(terminiIniciatId).orElse(null);
		if (terminiIniciat == null) {
			throw new NoTrobatException(
					TerminiIniciat.class,
					terminiIniciatId);
		}
		return conversioTipusHelper.convertir(
				terminiIniciat,
				TerminiIniciatDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<FestiuDto> festiuFindAmbAny(
			int any) {
		logger.debug("Consultant festius de l'any (" +
				"any=" + any + ")");
		return conversioTipusHelper.convertirList(
				festiuRepository.findByAny(any),
				FestiuDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void festiuCreate(
			String data) throws Exception {
		logger.debug("Creant festiu (" +
				"data=" + data + ")");
		Festiu festiu = new Festiu();
		SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
		festiu.setData(sdf.parse(data));
		festiuRepository.save(festiu);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void festiuDelete(
			String data) throws ValidacioException, Exception {
		logger.debug("Esborrant festiu (" +
				"data=" + data + ")");
		SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
		Festiu festiu = festiuRepository.findByData(sdf.parse(data));
		if (festiu != null) {
			festiuRepository.delete(festiu);
		} else {
			throw new ValidacioException("No s'ha trobat el dia festiu");
		}
	}

    @Override
	@Transactional(readOnly = true)
    public Map<String, CampFormProperties> getTerminisFormProperties(Long expedientTipusId, String estatCodi) {
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		Estat estat = estatCodi != null ?
				estatRepository.findByExpedientTipusAndCodiAmbHerencia(expedientTipusId, estatCodi)
				: null;
        return reglaHelper.getTerminisFormProperties(expedientTipus, estat);
    }


    private Date getDataFiTermini(
			Date inici,
			int anys,
			int mesos,
			int dies,
			boolean laborable,
			String processInstanceId) {
		Calendar dataFi = Calendar.getInstance();
		dataFi.setTime(inici); //inicialitzam la data final amb la data d'inici
		// Afegim els anys i mesos
		if (anys > 0) {
			dataFi.add(Calendar.YEAR, anys);
			dataFi.add(Calendar.DAY_OF_YEAR, -1);
		}
		if (mesos > 0) {
			dataFi.add(Calendar.MONTH, mesos);
			dataFi.add(Calendar.DAY_OF_YEAR, -1);
		}
		if (dies > 0) {
			Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(processInstanceId);
			// Depenent de si el termini és laborable o no s'afegiran més o manco dies
			if (laborable) {
				sumarDies(dataFi, dies, expedient.getTipus());
			} else {
				dataFi.add(Calendar.DATE, dies - 1);
				// Si el darrer dia cau en festiu es passa al dia laborable següent
				sumarDies(dataFi, 1, expedient.getTipus());
			}
			// El termini en realitat acaba a les 23:59 del darrer dia
			dataFi.set(Calendar.HOUR_OF_DAY, 23);
			dataFi.set(Calendar.MINUTE, 59);
			dataFi.set(Calendar.SECOND, 59);
			dataFi.set(Calendar.MILLISECOND, 999);
		}
		return dataFi.getTime();
	}



	private Date getDataIniciTermini(
			Date fi,
			int anys,
			int mesos,
			int dies,
			boolean laborable,
			String processInstanceId) {
		Calendar dataInici = Calendar.getInstance();
		dataInici.setTime(fi); //inicialitzam la data final amb la data d'inici
		// Afegim els anys i mesos
		if (anys > 0) {
			dataInici.add(Calendar.YEAR, -anys);
			dataInici.add(Calendar.DAY_OF_YEAR, -1);
		}
		if (mesos > 0) {
			dataInici.add(Calendar.MONTH, -mesos);
			dataInici.add(Calendar.DAY_OF_YEAR, -1);
		}
		if (dies > 0) {
			Expedient expedient = expedientHelper.findExpedientByProcessInstanceId(processInstanceId);
			// Depenent de si el termini és laborable o no s'afegiran més o manco dies
			if (laborable) {
				sumarDies(dataInici, -dies, expedient.getTipus());
			} else {
				dataInici.add(Calendar.DATE, -dies + 1);
				// Si el darrer dia cau en festiu es passa al dia laborable següent
				sumarDies(dataInici, -1, expedient.getTipus());
			}
			// El termini en realitat s'inicia a les 00:00h
			dataInici.set(Calendar.HOUR_OF_DAY, 0);
			dataInici.set(Calendar.MINUTE, 0);
			dataInici.set(Calendar.SECOND, 0);
			dataInici.set(Calendar.MILLISECOND, 0);
		}
		return dataInici.getTime();
	}

	private boolean esFestiu(
			Calendar cal,
			List<Festiu> festius,
			ExpedientTipus expedientTipus) {
		int diasem = cal.get(Calendar.DAY_OF_WEEK);
		for (int nolab: getDiesNoLaborables(expedientTipus)) {
			if (diasem == nolab)
				return true;
		}
		for (Festiu festiu: festius) {
			if (cal.getTime().compareTo(festiu.getData()) == 0)
				return true;
		}
		return false;
	}

	private void sumarDies(Calendar cal, int numDies, ExpedientTipus expedientTipus) {
		int signe = (numDies < 0) ? -1 : 1;
		int nd = (numDies < 0) ? -numDies : numDies;
		cal.set(Calendar.HOUR_OF_DAY, 0);
		cal.set(Calendar.MINUTE, 0);
		cal.set(Calendar.SECOND, 0);
		cal.set(Calendar.MILLISECOND, 0);
		List<Festiu> festius = festiuRepository.findAll();
		int diesLabs = 0;
		while (diesLabs < nd) {
			if (!esFestiu(cal, festius, expedientTipus))
				diesLabs ++;
			cal.add(Calendar.DATE, signe);
		}
		cal.add(Calendar.DATE, -signe);
	}

	private int[] getDiesNoLaborables(ExpedientTipus expedientTipus) {
		String nolabs = null;
		if (expedientTipus.getDiesNoLaborables() != null && !expedientTipus.getDiesNoLaborables().isEmpty())
			nolabs = expedientTipus.getDiesNoLaborables();
		else
			nolabs = GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CALENDARI_NOLABS);

		if (nolabs != null && !nolabs.isEmpty()) {
			String[] dies = nolabs.split(",");
			int[] resposta = new int[dies.length];
			for (int i = 0; i < dies.length; i++) {
				resposta[i] = (Integer.parseInt(dies[i]) % 7) + 1;
			}
			return resposta;
		}
		return new int[0];
	}

	private void suspendTimers(TerminiIniciat terminiIniciat) {
		for (long timerId : terminiIniciat.getTimerIdsArray())
			workflowEngineApi.suspendTimer(timerId, new Date(Long.MAX_VALUE));

	}
	private void resumeTimers(TerminiIniciat terminiIniciat) {
		for (long timerId : terminiIniciat.getTimerIdsArray())
			workflowEngineApi.resumeTimer(timerId, terminiIniciat.getDataFi());
	}

	/** Auditoria de les operacions sobre terminis (abans només quedaven a hel_registre, que no es consultava). */
	private void registrarTermini(
			Long expedientId,
			String processInstanceId,
			ExpedientLogAccioTipus tipus,
			TerminiIniciat terminiIniciat) {
		expedientLoggerHelper.afegirLogExpedientPerProces(
				expedientId,
				processInstanceId,
				tipus,
				terminiIniciat != null && terminiIniciat.getTermini() != null ? terminiIniciat.getTermini().getNom() : null);
	}

	private TerminiIniciat comprovarTerminiIniciat(
			String processInstanceId,
			Long terminiIniciatId,
			boolean comprovarDataInici,
			boolean comprovarDataAturada) {
		TerminiIniciat terminiIniciat = terminiIniciatRepository.findById(terminiIniciatId).orElse(null);
		if (terminiIniciat == null) {
			throw new NoTrobatException(
					TerminiIniciat.class,
					terminiIniciatId);
		}
		if (comprovarDataInici && terminiIniciat.getDataInici() == null) {
			throw new ValidacioException(
					messageHelper.getMessage("error.terminiService.noIniciat"));
		}
		if (comprovarDataAturada && terminiIniciat.getDataAturada() == null) {
			throw new ValidacioException(
					messageHelper.getMessage("error.terminiService.noPausat"));
		}
		if (!terminiIniciat.getProcessInstanceId().equals(processInstanceId)) {
			throw new ValidacioException(
					"El termini iniciat no pertany a la instància de procés (" +
					"terminiIniciatId=" + terminiIniciatId + ", " +
					"processInstanceId(terminiIniciat)=" + terminiIniciat.getProcessInstanceId() + ", " +
					"processInstanceId(parametre)=" + processInstanceId + ")");
		}
		return terminiIniciat;
	}

	private static final Logger logger = LoggerFactory.getLogger(ExpedientTerminiServiceImpl.class);

}
