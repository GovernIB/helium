/**
 *
 */
package es.caib.helium.logic.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.Map.Entry;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.annotation.Resource;

import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.acls.domain.BasePermission;
import org.springframework.security.acls.model.Permission;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.constants.ExpedientCamps;
import es.caib.helium.commons.domini.FilaResultat;
import es.caib.helium.commons.domini.ParellaCodiValor;
import es.caib.helium.commons.dto.AccioTipusEnumDto;
import es.caib.helium.commons.dto.ArxiuDto;
import es.caib.helium.commons.dto.CampTipusDto;
import es.caib.helium.commons.dto.ConsultaCampDto;
import es.caib.helium.commons.dto.ConsultaCampDto.TipusConsultaCamp;
import es.caib.helium.commons.dto.ConsultaDto;
import es.caib.helium.commons.dto.DefinicioProcesDto;
import es.caib.helium.commons.dto.DominiDto;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.EnumeracioDto;
import es.caib.helium.commons.dto.EstatDto;
import es.caib.helium.commons.dto.ExecucioMassivaDto;
import es.caib.helium.commons.dto.ExecucioMassivaDto.ExecucioMassivaTipusDto;
import es.caib.helium.commons.dto.ExpedientDto.EstatTipusDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.ExpedientTipusEstadisticaDto;
import es.caib.helium.commons.dto.ExpedientTipusFiltreDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.MapeigSistraDto;
import es.caib.helium.commons.dto.MapeigSistraDto.TipusMapeig;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PermisDto;
import es.caib.helium.commons.dto.PermisEstatDto;
import es.caib.helium.commons.dto.PersonaDto;
import es.caib.helium.commons.dto.PortafirmesFluxInfoDto;
import es.caib.helium.commons.dto.PrincipalTipusEnumDto;
import es.caib.helium.commons.dto.ReassignacioDto;
import es.caib.helium.commons.dto.RecursDto;
import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.commons.dto.SequenciaAnyDto;
import es.caib.helium.commons.dto.SequenciaDefaultAnyDto;
import es.caib.helium.commons.dto.UnitatOrganitzativaDto;
import es.caib.helium.commons.dto.UnitatOrganitzativaEstatEnumDto;
import es.caib.helium.commons.dto.regles.EstatAccioDto;
import es.caib.helium.commons.dto.regles.EstatReglaDto;
import es.caib.helium.commons.exception.DeploymentException;
import es.caib.helium.commons.exception.ExportException;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.commons.exception.SistemaExternException;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.commons.exportacio.AccioExportacio;
import es.caib.helium.commons.exportacio.AgrupacioExportacio;
import es.caib.helium.commons.exportacio.CampExportacio;
import es.caib.helium.commons.exportacio.ConsultaCampExportacio;
import es.caib.helium.commons.exportacio.ConsultaExportacio;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacio;
import es.caib.helium.commons.exportacio.DocumentExportacio;
import es.caib.helium.commons.exportacio.DominiExportacio;
import es.caib.helium.commons.exportacio.EnumeracioExportacio;
import es.caib.helium.commons.exportacio.EnumeracioValorExportacio;
import es.caib.helium.commons.exportacio.EstatExportacio;
import es.caib.helium.commons.exportacio.ExpedientTipusExportacio;
import es.caib.helium.commons.exportacio.ExpedientTipusExportacioCommandDto;
import es.caib.helium.commons.exportacio.MapeigSistraExportacio;
import es.caib.helium.commons.exportacio.RegistreMembreExportacio;
import es.caib.helium.commons.exportacio.TascaExportacio;
import es.caib.helium.commons.exportacio.TerminiExportacio;
import es.caib.helium.commons.exportacio.ValidacioExportacio;
import es.caib.helium.commons.utils.MessageHelper;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.retroces.RetrocesConfig;
import es.caib.helium.logic.helper.DefinicioProcesHelper;
import es.caib.helium.logic.helper.DominiHelper;
import es.caib.helium.logic.helper.EntornHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.ExpedientTipusHelper;
import es.caib.helium.logic.helper.HerenciaHelper;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.helper.PermisosHelper;
import es.caib.helium.logic.helper.PermisosHelper.ObjectIdentifierExtractor;
import es.caib.helium.logic.helper.PluginHelper;
import es.caib.helium.logic.helper.UnitatOrganitzativaHelper;
import es.caib.helium.logic.helper.UsuariActualHelper;
import es.caib.helium.logic.intf.service.ExecucioMassivaService;
import es.caib.helium.logic.intf.service.ExpedientService;
import es.caib.helium.logic.intf.service.ExpedientTipusService;
import es.caib.helium.logic.security.ExtendedPermission;
import es.caib.helium.persistence.entity.Accio;
import es.caib.helium.persistence.entity.Anotacio;
import es.caib.helium.persistence.entity.Camp;
import es.caib.helium.persistence.entity.CampAgrupacio;
import es.caib.helium.persistence.entity.CampRegistre;
import es.caib.helium.persistence.entity.CampTasca;
import es.caib.helium.persistence.entity.Consulta;
import es.caib.helium.persistence.entity.ConsultaCamp;
import es.caib.helium.persistence.entity.ConsultaCamp.TipusParamConsultaCamp;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.Document;
import es.caib.helium.persistence.entity.DocumentTasca;
import es.caib.helium.persistence.entity.Domini;
import es.caib.helium.persistence.entity.Domini.TipusDomini;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Enumeracio;
import es.caib.helium.persistence.entity.EnumeracioValors;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.EstatAccioEntrada;
import es.caib.helium.persistence.entity.EstatAccioSortida;
import es.caib.helium.persistence.entity.EstatRegla;
import es.caib.helium.persistence.entity.EstatSortida;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.ExpedientTipusUnitatOrganitzativa;
import es.caib.helium.persistence.entity.FirmaTasca;
import es.caib.helium.persistence.entity.MapeigSistra;
import es.caib.helium.persistence.entity.Reassignacio;
import es.caib.helium.persistence.entity.Recurs;
import es.caib.helium.persistence.entity.SequenciaAny;
import es.caib.helium.persistence.entity.SequenciaDefaultAny;
import es.caib.helium.persistence.entity.Tasca;
import es.caib.helium.persistence.entity.Termini;
import es.caib.helium.persistence.entity.UnitatOrganitzativa;
import es.caib.helium.persistence.entity.Validacio;
import es.caib.helium.persistence.repository.AccioRepository;
import es.caib.helium.persistence.repository.AnotacioRepository;
import es.caib.helium.persistence.repository.CampAgrupacioRepository;
import es.caib.helium.persistence.repository.CampRegistreRepository;
import es.caib.helium.persistence.repository.CampRepository;
import es.caib.helium.persistence.repository.CampTascaRepository;
import es.caib.helium.persistence.repository.CampValidacioRepository;
import es.caib.helium.persistence.repository.ConsultaCampRepository;
import es.caib.helium.persistence.repository.ConsultaRepository;
import es.caib.helium.persistence.repository.DefinicioProcesRepository;
import es.caib.helium.persistence.repository.DocumentRepository;
import es.caib.helium.persistence.repository.DocumentTascaRepository;
import es.caib.helium.persistence.repository.DominiRepository;
import es.caib.helium.persistence.repository.EnumeracioRepository;
import es.caib.helium.persistence.repository.EnumeracioValorsRepository;
import es.caib.helium.persistence.repository.EstatAccioEntradaRepository;
import es.caib.helium.persistence.repository.EstatAccioSortidaRepository;
import es.caib.helium.persistence.repository.EstatReglaRepository;
import es.caib.helium.persistence.repository.EstatRepository;
import es.caib.helium.persistence.repository.EstatSortidaRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.ExpedientTipusUnitatOrganitzativaRepository;
import es.caib.helium.persistence.repository.FirmaTascaRepository;
import es.caib.helium.persistence.repository.MapeigSistraRepository;
import es.caib.helium.persistence.repository.ReassignacioRepository;
import es.caib.helium.persistence.repository.RecursRepository;
import es.caib.helium.persistence.repository.SequenciaAnyRepository;
import es.caib.helium.persistence.repository.TerminiRepository;
import es.caib.helium.persistence.repository.UnitatOrganitzativaRepository;

/**
 * Implementació del servei per a gestionar tipus d'expedients.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class ExpedientTipusServiceImpl implements ExpedientTipusService {

	@Resource
	private EntornHelper entornHelper;
	@Resource
	private DefinicioProcesHelper definicioProcesHelper;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private SequenciaAnyRepository sequenciaRepository;
	@Resource
	private CampRepository campRepository;
	@Resource
	private CampAgrupacioRepository campAgrupacioRepository;
	@Resource
	private CampValidacioRepository campValidacioRepository;
	@Resource
	private CampRegistreRepository campRegistreRepository;
	@Resource
	private EnumeracioRepository enumeracioRepository;
	@Resource
	private EnumeracioValorsRepository enumeracioValorsRepository;
	@Resource
	private DominiRepository dominiRepository;
	@Resource
	private ReassignacioRepository reassignacioRepository;
	@Resource
	private RecursRepository recursRepository;
	@Resource
	private DocumentRepository documentRepository;
	@Resource
	private ConsultaRepository consultaRepository;
	@Resource
	private ConsultaCampRepository consultaCampRepository;
	@Resource
	private AccioRepository accioRepository;
	@Resource
	private DefinicioProcesRepository definicioProcesRepository;
	@Resource
	private TerminiRepository terminiRepository;
	@Resource
	private EstatRepository estatRepository;
	@Resource
	private EstatSortidaRepository estatSortidaRepository;
	@Resource
	private MapeigSistraRepository mapeigSistraRepository;
	@Resource
	private CampTascaRepository campTascaRepository;
	@Resource
	private DocumentTascaRepository documentTascaRepository;
	@Resource
	private FirmaTascaRepository firmaTascaRepository;
	@Resource
	private AnotacioRepository anotacioRepository;
	@Resource
	private EstatReglaRepository estatReglaRepository;
	@Resource
	private EstatAccioEntradaRepository estatAccioEntradaRepository;
	@Resource
	private EstatAccioSortidaRepository estatAccioSortidaRepository;
	@Resource
	private ExpedientTipusUnitatOrganitzativaRepository expedientTipusUnitatOrganitzativaRepository;
	@Resource
	private UnitatOrganitzativaRepository unitatOrganitzativaRepository;

	@Resource
	private ExpedientHelper expedientHelper;
	@Resource
	private ExpedientTipusHelper expedientTipusHelper;
	@Resource
	private RetrocesConfig retrocesConfig;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource(name = "permisosHelperV3")
	private PermisosHelper permisosHelper;
	@Resource
	private PaginacioHelper paginacioHelper;
	@Resource
	private MessageHelper messageHelper;
	@Resource
	private DominiHelper dominiHelper;
	@Resource
	private PluginHelper pluginHelper;
	@Resource
	private UnitatOrganitzativaHelper unitatOrganitzativaHelper;
	@Autowired
	private ExecucioMassivaService execucioMassivaService;
	@Autowired
	private ExpedientService expedientService;

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto create(
			Long entornId,
			ExpedientTipusDto expedientTipus,
			List<Integer> sequenciesAny,
			List<Long> sequenciesValor) {
		logger.debug(
				"Creant nou tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipus=" + expedientTipus + ", " +
				"sequenciesAny=" + sequenciesAny + ", " +
				"sequenciesValor=" + sequenciesValor + ")");
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true,
				true);
		ExpedientTipus entity = new ExpedientTipus();
		entity.setEntorn(entorn);
		entity.setCodi(expedientTipus.getCodi());
		entity.setNom(expedientTipus.getNom());
		entity.setTipus(expedientTipus.getTipus());
		entity.setAmbInfoPropia(expedientTipus.isAmbInfoPropia());
		entity.setHeretable(expedientTipus.isHeretable());
		if (expedientTipus.getExpedientTipusPareId() != null)
			entity.setExpedientTipusPare(expedientTipusRepository.findById(expedientTipus.getExpedientTipusPareId()).orElse(null));
		else
			entity.setExpedientTipusPare(null);
		entity.setTeTitol(expedientTipus.isTeTitol());
		entity.setDemanaTitol(expedientTipus.isDemanaTitol());
		entity.setTeNumero(expedientTipus.isTeNumero());
		entity.setDemanaNumero(expedientTipus.isDemanaNumero());
		entity.setExpressioNumero(expedientTipus.getExpressioNumero());
		entity.setReiniciarCadaAny(expedientTipus.isReiniciarCadaAny());
		entity.setSequencia(expedientTipus.getSequencia());
		entity.setResponsableDefecteCodi(expedientTipus.getResponsableDefecteCodi());
		entity.setRestringirPerGrup(expedientTipus.isRestringirPerGrup());
		entity.setSeleccionarAny(expedientTipus.isSeleccionarAny());
		entity.setAmbAuditoria(expedientTipus.isAmbAuditoria());
		// La retroacció necessita l'auditoria: les operacions de retrocés pengen de les seves files
		entity.setAmbRetroaccio(expedientTipus.isAmbRetroaccio() && expedientTipus.isAmbAuditoria());
		entity.setDiesNoLaborables(expedientTipus.getDiesNoLaborables());
		entity.setNotificacionsActivades(expedientTipus.isNotificacionsActivades());
		entity.setNotificacioOrganCodi(expedientTipus.getNotificacioOrganCodi());
		entity.setNotificacioOficinaCodi(expedientTipus.getNotificacioOficinaCodi());
		entity.setNotificacioUnitatAdministrativa(expedientTipus.getNotificacioUnitatAdministrativa());
		entity.setNotificacioCodiProcediment(expedientTipus.getNotificacioCodiProcediment());
		entity.setNotificacioAvisTitol(expedientTipus.getNotificacioAvisTitol());
		entity.setNotificacioAvisText(expedientTipus.getNotificacioAvisText());
		entity.setNotificacioAvisTextSms(expedientTipus.getNotificacioAvisTextSms());
		entity.setNotificacioOficiTitol(expedientTipus.getNotificacioOficiTitol());
		entity.setNotificacioOficiText(expedientTipus.getNotificacioOficiText());

		if (expedientTipus.isReiniciarCadaAny()) {
			for (int i = 0; i < sequenciesAny.size(); i++) {
				SequenciaAny anyEntity = new SequenciaAny(
						entity,
						sequenciesAny.get(i),
						sequenciesValor.get(i));
				entity.getSequenciaAny().put(anyEntity.getAny(), anyEntity);
			}
		}

		if (ExpedientTipusTipusEnumDto.ESTAT.equals(entity.getTipus())) {
			// Associa el tipus al flux senzill
			expedientTipusRepository.saveAndFlush(entity);

			// Crea un estata per defecte
			Estat estat = new Estat();
			estat.setExpedientTipus(entity);
			estat.setCodi("inici");
			estat.setNom("Estat inicial");
			estat.setOrdre(1);
			estat = estatRepository.save(estat);
		}

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto update(
			Long entornId,
			ExpedientTipusDto expedientTipus,
			List<Integer> sequenciesAny,
			List<Long> sequenciesValor,
			boolean actualitzarContingutManual) {

		logger.debug(
				"Modificant tipus d'expedient existent (" +
				"entornId=" + entornId + ", " +
				"expedientTipus=" + expedientTipus + ", " +
				"sequenciesAny=" + sequenciesAny + ", " +
				"sequenciesValor=" + sequenciesValor + ", " +
				"actualitzarContingutManual" + actualitzarContingutManual + ")");

		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true,
				false);

		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipus.getId());
		entity.setNom(expedientTipus.getNom());
		entity.setAmbInfoPropia(expedientTipus.isAmbInfoPropia());
		entity.setHeretable(expedientTipus.isHeretable());
		if (expedientTipus.getExpedientTipusPareId() != null)
			entity.setExpedientTipusPare(expedientTipusRepository.findById(expedientTipus.getExpedientTipusPareId()).orElse(null));
		else
			entity.setExpedientTipusPare(null);
		entity.setTeTitol(expedientTipus.isTeTitol());
		entity.setDemanaTitol(expedientTipus.isDemanaTitol());
		entity.setTeNumero(expedientTipus.isTeNumero());
		entity.setDemanaNumero(expedientTipus.isDemanaNumero());
		entity.setExpressioNumero(expedientTipus.getExpressioNumero());
		entity.setReiniciarCadaAny(expedientTipus.isReiniciarCadaAny());
		entity.setSequencia(expedientTipus.getSequencia());
		entity.setResponsableDefecteCodi(expedientTipus.getResponsableDefecteCodi());
		entity.setRestringirPerGrup(expedientTipus.isRestringirPerGrup());
		entity.setSeleccionarAny(expedientTipus.isSeleccionarAny());
		entity.setDiesNoLaborables(expedientTipus.getDiesNoLaborables());
		entity.setNotificacionsActivades(expedientTipus.isNotificacionsActivades());
		entity.setNotificacioOrganCodi(expedientTipus.getNotificacioOrganCodi());
		entity.setNotificacioOficinaCodi(expedientTipus.getNotificacioOficinaCodi());
		entity.setNotificacioUnitatAdministrativa(expedientTipus.getNotificacioUnitatAdministrativa());
		entity.setNotificacioCodiProcediment(expedientTipus.getNotificacioCodiProcediment());
		entity.setNotificacioAvisTitol(expedientTipus.getNotificacioAvisTitol());
		entity.setNotificacioAvisText(expedientTipus.getNotificacioAvisText());
		entity.setNotificacioAvisTextSms(expedientTipus.getNotificacioAvisTextSms());
		entity.setNotificacioOficiTitol(expedientTipus.getNotificacioOficiTitol());
		entity.setNotificacioOficiText(expedientTipus.getNotificacioOficiText());
		while (entity.getSequenciaAny().size() > 0) {
			SequenciaAny s = entity.getSequenciaAny().get(entity.getSequenciaAny().firstKey());
			entity.getSequenciaAny().remove(s.getAny());
			sequenciaRepository.delete(s);
		}
		if (expedientTipus.isReiniciarCadaAny()) {
			for (int i = 0; i < sequenciesAny.size(); i++) {
				SequenciaAny sequenciaEntity = new SequenciaAny(
						entity,
						sequenciesAny.get(i),
						sequenciesValor.get(i));
				entity.getSequenciaAny().put(sequenciaEntity.getAny(), sequenciaEntity);
				sequenciaRepository.save(sequenciaEntity);
			}
		}
		entity.setManualAjudaNom(expedientTipus.getManualAjudaNom());
		if (actualitzarContingutManual) {
			entity.setManualAjudaContent(expedientTipus.getManualAjudaContent());
		}
		// Només poden configurar la retroacció els dissenyadors de l'entorn
		if (entornHelper.potDissenyarEntorn(entornId)) {
			entity.setAmbAuditoria(expedientTipus.isAmbAuditoria());
			// La retroacció necessita l'auditoria: les operacions de retrocés pengen de les seves files
			entity.setAmbRetroaccio(expedientTipus.isAmbRetroaccio() && expedientTipus.isAmbAuditoria());
		}

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto updateIntegracioForms(
			Long entornId,
			Long expedientTipusId,
			String url,
			String usuari,
			String contrasenya) {
		logger.debug(
				"Modificant tipus d'expedient amb dades d'integracio amb formularis externs (" +
				"entornId=" + entornId + ", " +
				"expedientTipus=" + expedientTipusId + ", " +
				"url=" + url + ", " +
				"usuari=" + usuari + ", " +
				"contrasenya=" + contrasenya + ")");

		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);

		entity.setFormextUrl(url);
		entity.setFormextUsuari(usuari);
		entity.setFormextContrasenya(contrasenya);

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto updateIntegracioDistribucio(
			Long entornId,
			Long expedientTipusId,
			boolean actiu,
			String codiProcediment,
			String codiAssumpte,
			boolean procesAuto,
			boolean sistra,
			Boolean presencial,
			boolean enviarCorreuAnotacions) {
		logger.debug(
				"Modificant tipus d'expedient amb dades d'integracio amb distribucio externs (" +
				"entornId=" + entornId + ", " +
				"expedientTipus=" + expedientTipusId + ", " +
				"actiu=" + actiu + ", " +
				"codiProcediment=" + codiProcediment + ", " +
				"codiAssumpte=" + codiAssumpte + ", " +
				"presencial=" + presencial + ", " +
				"procesAuto=" + procesAuto + ", " +
				"sistra=" + sistra + ")");

		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);

		entity.setDistribucioActiu(actiu);
		entity.setDistribucioCodiProcediment(codiProcediment);
		entity.setDistribucioCodiAssumpte(codiAssumpte);
		entity.setDistribucioProcesAuto(procesAuto);
		entity.setDistribucioSistra(sistra);
		entity.setDistribucioPresencial(presencial);
		entity.setEnviarCorreuAnotacions(enviarCorreuAnotacions);
		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto updateIntegracioTramits(
			boolean isActiu,
			Long entornId,
			Long expedientTipusId,
			String tramitCodi,
			boolean notificacionsActivades,
			String notificacioOrganCodi,
			String notificacioOficinaCodi,
			String notificacioUnitatAdministrativa,
			String notificacioCodiProcediment,
			String notificacioAvisTitol,
			String notificacioAvisText,
			String notificacioAvisTextSms,
			String notificacioOficiTitol,
			String notificacioOficiText) {
		logger.debug(
				"Modificant tipus d'expedient amb dades d'integracio amb tramits de Sistra (" +
				"entornId=" + entornId + ", " +
				"expedientTipus=" + expedientTipusId + ", " +
				"tramitCodi=" + tramitCodi + ")");

		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		entity.setSistraActiu(isActiu);
		entity.setSistraTramitCodi(tramitCodi);
		entity.setNotificacionsActivades(notificacionsActivades);
		entity.setNotificacioOrganCodi(notificacioOrganCodi);
		entity.setNotificacioOficinaCodi(notificacioOficinaCodi);
		entity.setNotificacioUnitatAdministrativa(notificacioUnitatAdministrativa);
		entity.setNotificacioCodiProcediment(notificacioCodiProcediment);
		entity.setNotificacioAvisTitol(notificacioAvisTitol);
    	entity.setNotificacioAvisText(notificacioAvisText);
    	entity.setNotificacioAvisTextSms(notificacioAvisTextSms);
    	entity.setNotificacioOficiTitol(notificacioOficiTitol);
    	entity.setNotificacioOficiText(notificacioOficiText);

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void delete(
			Long entornId,
			Long expedientTipusId) {
		logger.debug(
				"Esborrant el tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ")");
		entornHelper.getEntornComprovantPermisos(
				entornId,
				true,
				true);
		ExpedientTipus entity = expedientTipusRepository.findById(expedientTipusId).orElse(null);

		// Lleva la possible relació amb les anotacions
		for (Anotacio anotacio : anotacioRepository.findByExpedientTipusId(expedientTipusId)) {
			anotacio.setExpedientTipus(null);
		}

		// Esborra les regles i les accions dels estats
		for (Estat estat : entity.getEstats()) {
			estatReglaRepository.deleteAll(estatReglaRepository.findByEstat(estat));
			estatAccioEntradaRepository.deleteAll(estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat));
			estatAccioSortidaRepository.deleteAll(estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat));
			estatSortidaRepository.deleteAll(estatSortidaRepository.findByEstat(estat));
		}

		//En el cas que sigui procediment Comú o hi hagi relacions de permisos amb uos i expedienttipusId esborra aquestes relacions
		List<ExpedientTipusUnitatOrganitzativa> expTipUoList = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusId(expedientTipusId);
		if(entity.isProcedimentComu() || expTipUoList!=null && !expTipUoList.isEmpty()) {
			expedientTipusUnitatOrganitzativaRepository.deleteAll(expTipUoList);
		}

		expedientTipusRepository.delete(entity);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusExportacio exportar(
			Long entornId,
			Long expedientTipusId,
			ExpedientTipusExportacioCommandDto command) {
		logger.debug(
				"Exportant el tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + command.getId() + ", " +
				"command = " + command + ")");
		// Control d'accés
		ExpedientTipus tipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
					command.getId());

		// Construeix l'objecte
		ExpedientTipusExportacio exportacio = new ExpedientTipusExportacio();
		// Dades del tipus d'expedient
		exportacio.setAnyActual(tipus.getAnyActual());
		exportacio.setCodi(tipus.getCodi());
		exportacio.setDemanaNumero(tipus.getDemanaNumero());
		exportacio.setDemanaTitol(tipus.getDemanaTitol());
		exportacio.setExpressioNumero(tipus.getExpressioNumero());
		exportacio.setBpmProcessDefinitionKey(tipus.getBpmProcessDefinitionKey());
		exportacio.setNom(tipus.getNom());
		exportacio.setReiniciarCadaAny(tipus.isReiniciarCadaAny());
		exportacio.setResponsableDefecteCodi(tipus.getResponsableDefecteCodi());
		exportacio.setRestringirPerGrup(tipus.isRestringirPerGrup());
		exportacio.setSeleccionarAny(tipus.isSeleccionarAny());
		exportacio.setAmbRetroaccio(tipus.isAmbRetroaccio());
		exportacio.setAmbAuditoria(tipus.isAmbAuditoria());
		exportacio.setParametresRetroces(new java.util.TreeMap<String, String>(tipus.getParametresRetroces()));
		exportacio.setTipus(tipus.getTipus());
		exportacio.setAmbInfoPropia(tipus.isAmbInfoPropia());
		exportacio.setSequencia(tipus.getSequencia());
		exportacio.setSequenciaDefault(tipus.getSequenciaDef());
		exportacio.setTeNumero(tipus.getTeNumero());
		exportacio.setTeTitol(tipus.getTeTitol());
		exportacio.setTramitacioMassiva(tipus.isTramitacioMassiva());
		exportacio.setHeretable(tipus.isHeretable());
		exportacio.setExpedientTipusPareCodi(tipus.getExpedientTipusPare() != null?
				tipus.getExpedientTipusPare().getCodi()
				: null);
		exportacio.setManualAjudaNom(tipus.getManualAjudaNom());
		exportacio.setManualAjudaContent(tipus.getManualAjudaContent());

		Map<Integer,SequenciaAnyDto> sequenciaAnyMap = new HashMap<Integer, SequenciaAnyDto>();
		for (Entry<Integer, SequenciaAny> entry : tipus.getSequenciaAny().entrySet()) {
			SequenciaAny value = entry.getValue();
			SequenciaAnyDto valueDto = new SequenciaAnyDto();
			valueDto.setAny(value.getAny());
			valueDto.setId(value.getId());
			valueDto.setSequencia(value.getSequencia());
			sequenciaAnyMap.put(entry.getKey(), valueDto);
		}
		exportacio.setSequenciaAny(sequenciaAnyMap);
		Map<Integer,SequenciaDefaultAnyDto> sequenciaAnyDefaultMap = new HashMap<Integer, SequenciaDefaultAnyDto>();
		for (Entry<Integer, SequenciaDefaultAny> entry : tipus.getSequenciaDefaultAny().entrySet()) {
			SequenciaDefaultAny value = entry.getValue();
			SequenciaDefaultAnyDto valueDto = new SequenciaDefaultAnyDto();
			valueDto.setAny(value.getAny());
			valueDto.setId(value.getId());
			valueDto.setSequenciaDefault(value.getSequenciadefault());
			sequenciaAnyDefaultMap.put(entry.getKey(), valueDto);
		}
		exportacio.setSequenciaDefaultAny(sequenciaAnyDefaultMap);
		// Metadades NTI i Arxiu
		exportacio.setNtiActiu(tipus.isNtiActiu());
		exportacio.setNtiOrgano(tipus.getNtiOrgano());
		exportacio.setNtiClasificacion(tipus.getNtiClasificacion());
		exportacio.setNtiSerieDocumental(tipus.getNtiSerieDocumental());
		exportacio.setArxiuActiu(tipus.isArxiuActiu());
		exportacio.setProcedimentComu(tipus.isProcedimentComu());
		//Integracio amb PINBAL
		exportacio.setPinbalActiu(tipus.isPinbalActiu());
		exportacio.setPinbalNifCif(tipus.getPinbalNifCif());

		// Integracio amb DISTRIBUCIO
		exportacio.setDistribucioActiu(tipus.isDistribucioActiu());
		exportacio.setDistribucioCodiAssumpte(tipus.getDistribucioCodiAssumpte());
		exportacio.setDistribucioCodiProcediment(tipus.getDistribucioCodiProcediment());
		exportacio.setDistribucioPresencial(tipus.getDistribucioPresencial());
		exportacio.setDistribucioProcesAuto(tipus.isDistribucioProcesAuto());
		exportacio.setDistribucioSistra(tipus.isDistribucioSistra());
		exportacio.setSistraActiu(tipus.isSistraActiu());
		// Integració amb NOTIB
		exportacio.setNotibActiu(tipus.getNotibActiu());
		exportacio.setNotibEmisor(tipus.getNotibEmisor());
		exportacio.setNotibCodiProcediment(tipus.getNotibCodiProcediment());
		// Integració amb forms
		if (command.isIntegracioForms()) {
			exportacio.setFormextUrl(tipus.getFormextUrl());
			exportacio.setFormextUsuari(tipus.getFormextUsuari());
			exportacio.setFormextContrasenya(tipus.getFormextContrasenya());
		}
		// Integració amb Sistra
		if (command.isIntegracioSistra()) {
			exportacio.setSistraTramitCodi(tipus.getSistraTramitCodi());
			for (MapeigSistra mapeig : tipus.getMapeigSistras())
				exportacio.getSistraMapejos().add(
						new MapeigSistraExportacio(
								mapeig.getCodiHelium(),
								mapeig.getCodiSistra(),
								MapeigSistraDto.TipusMapeig.valueOf(mapeig.getTipus().toString()),
								mapeig.isEvitarSobreescriptura()));
		}
		// Estats
		if (command.getEstats().size() > 0)
			for (Estat estat: tipus.getEstats())
				if (command.getEstats().contains(estat.getCodi()))
					exportacio.getEstats().add(getEstatExportacio(estat, true));
		// Variables
		if (command.getVariables().size() > 0)
			for (Camp camp : tipus.getCamps())
				if (command.getVariables().contains(camp.getCodi())) {
					boolean necessitaDadesExternes =
							CampTipusDto.SELECCIO.equals(camp.getTipus())
							|| CampTipusDto.SUGGEST.equals(camp.getTipus());
					boolean necessitaDadesExternesEntorn =
							(camp.getDomini() != null && camp.getDomini().getExpedientTipus() == null)
							|| (camp.getEnumeracio() != null && camp.getEnumeracio().getExpedientTipus() == null);
					CampExportacio campExportacio = new CampExportacio(
		                    camp.getCodi(),
		                    CampTipusDto.valueOf(camp.getTipus().toString()),
		                    camp.getEtiqueta(),
		                    camp.getObservacions(),
		                    (necessitaDadesExternes) ? camp.getDominiId() : null,
		                    (necessitaDadesExternes) ? camp.getDominiParams() : null,
		                    (necessitaDadesExternes) ? camp.getDominiCampText() : null,
		                    (necessitaDadesExternes) ? camp.getDominiCampValor() : null,
		                    (necessitaDadesExternes) ? camp.getConsultaParams() : null,
		                    (necessitaDadesExternes) ? camp.getConsultaCampText() : null,
		                    (necessitaDadesExternes) ? camp.getConsultaCampValor() : null,
		                    camp.isMultiple(),
		                    camp.isOcult(),
		                    camp.getDominiIntern(),
		                    camp.isDominiCacheText(),
							camp.isTerminiNomesDies(),
		                    (necessitaDadesExternes && camp.getEnumeracio() != null) ? camp.getEnumeracio().getCodi() : null,
		                    (necessitaDadesExternes && camp.getDomini() != null) ? camp.getDomini().getCodi() : null,
		                    (necessitaDadesExternes && camp.getConsulta() != null) ? camp.getConsulta().getCodi() : null,
		                    (camp.getAgrupacio() != null) ? camp.getAgrupacio().getCodi() : null,
		                    camp.getDefprocBpmKey(),
		                    camp.getBpmAction(),
		                    camp.getOrdre(),
		                    camp.isIgnored(),
		                    necessitaDadesExternesEntorn);
					exportacio.getCamps().add(campExportacio);
					// Afegeix les validacions del camp
					for (Validacio validacio: camp.getValidacions()) {
						campExportacio.addValidacio(new ValidacioExportacio(
								validacio.getNom(),
								validacio.getExpressio(),
								validacio.getMissatge(),
								validacio.getOrdre()));
					}
					// Afegeix els membres dels camps de tipus registre
					for (CampRegistre membre: camp.getRegistreMembres()) {
						campExportacio.addRegistreMembre(new RegistreMembreExportacio(
								membre.getMembre().getCodi(),
								membre.isObligatori(),
								membre.isLlistar(),
								membre.getOrdre()));
					}
				}
		// Agrupacions
		if (command.getAgrupacions().size() > 0)
			for (CampAgrupacio agrupacio: tipus.getAgrupacions())
				if (command.getAgrupacions().contains(agrupacio.getCodi()))
					exportacio.getAgrupacions().add(new AgrupacioExportacio(
							agrupacio.getCodi(),
							agrupacio.getNom(),
							agrupacio.getDescripcio(),
							agrupacio.getOrdre()));

		// Definicions de procés
		if (command.getDefinicionsProces().size() > 0)
			for (DefinicioProces definicio: tipus.getDefinicionsProces())
				if (command.getDefinicionsProces().contains(definicio.getBpmKey())
						&& command.getDefinicionsVersions().get(definicio.getBpmKey()).equals(definicio.getVersio()))
					exportacio.getDefinicions().add(
								definicioProcesHelper.getExportacio(
									definicio.getId(),
									null /* no especifica el filtre per a la exportació. */)
							);
		// Enumeracions
		if (command.getEnumeracions().size() > 0) {
			EnumeracioExportacio enumeracioExportacio;
			for (Enumeracio enumeracio : tipus.getEnumeracions())
				if (command.getEnumeracions().contains(enumeracio.getCodi())) {
					enumeracioExportacio = new EnumeracioExportacio(
							enumeracio.getCodi(),
							enumeracio.getNom());
					for (EnumeracioValors enumeracioValor : enumeracio.getEnumeracioValors())
						enumeracioExportacio.getValors().add(
								new EnumeracioValorExportacio(
										enumeracioValor.getCodi(),
										enumeracioValor.getNom(),
										enumeracioValor.getOrdre()));
					exportacio.getEnumeracions().add(enumeracioExportacio);
				}
		}
		// Documents
		if (command.getDocuments().size() > 0) {
			DocumentExportacio documentExportacio;
			for (Document document : tipus.getDocuments())
				if (command.getDocuments().contains(document.getCodi())) {
					documentExportacio = new DocumentExportacio(
							document.getCodi(),
							document.getNom(),
							document.getDescripcio(),
							document.getArxiuContingut(),
							document.getArxiuNom(),
							document.isPlantilla());
					documentExportacio.setContentType(document.getContentType());
					documentExportacio.setTipusDocPortasignatures(document.getTipusDocPortasignatures());
					documentExportacio.setAdjuntarAuto(document.isAdjuntarAuto());
					documentExportacio.setGenerarNomesTasca(document.isGenerarNomesTasca());
					if (document.getCampData() != null)
						documentExportacio.setCodiCampData(document.getCampData().getCodi());
					documentExportacio.setConvertirExtensio(document.getConvertirExtensio());
					documentExportacio.setExtensionsPermeses(document.getExtensionsPermeses());
					documentExportacio.setIgnored(document.isIgnored());

					documentExportacio.setPortafirmesActiu(document.isPortafirmesActiu());
					documentExportacio.setPortafirmesFluxId(document.getPortafirmesFluxId());
					if (document.getPortafirmesFluxId() != null) {
						if (document.getPortafirmesFluxNom() == null) {
							// Consulta el flux per tenir el nom
							try {
								PortafirmesFluxInfoDto fluxInfo = pluginHelper.portafirmesRecuperarInfoFluxDeFirma(
										document.getPortafirmesFluxId(),
										LocaleContextHolder.getLocale().getLanguage());
								documentExportacio.setPortafirmesFluxNom(fluxInfo.getNom());
								document.setPortafirmesFluxNom(fluxInfo.getNom());
							} catch(Exception e) {
								logger.error("Error consultant la informació del flux de firma " + document.getPortafirmesFluxId() + ": " + e.getMessage());
							}
						} else {
							documentExportacio.setPortafirmesFluxNom(document.getPortafirmesFluxNom());
						}
					}
					documentExportacio.setPortafirmesFluxTipus(document.getPortafirmesFluxTipus());
					documentExportacio.setPortafirmesSequenciaTipus(document.getPortafirmesSequenciaTipus());
					documentExportacio.setPortafirmesResponsables(document.getPortafirmesResponsables()!=null? document.getPortafirmesResponsables().split(",") : null );

					//Metadades NTI per defecte
					documentExportacio.setNtiTipoDocumental(document.getNtiTipoDocumental());
					documentExportacio.setNtiOrigen(document.getNtiOrigen());
					documentExportacio.setNtiEstadoElaboracion(document.getNtiEstadoElaboracion());

					//Configuració integracio PINBAL
					documentExportacio.setPinbalActiu(document.isPinbalActiu());
					documentExportacio.setPinbalFinalitat(document.getPinbalFinalitat());
					documentExportacio.setPinbalServeiId(document.getPinbalServei());
					documentExportacio.setPinbalActiu(document.isPinbalActiu());

					exportacio.getDocuments().add(documentExportacio);
				}
		}
		// Terminis
		if (command.getTerminis().size() > 0) {
			TerminiExportacio terminiExportacio;
			for (Termini termini : tipus.getTerminis())
				if (command.getTerminis().contains(termini.getCodi())) {
					terminiExportacio = new TerminiExportacio(
							termini.getCodi(),
							termini.getNom(),
							termini.getDescripcio(),
							termini.isDuradaPredefinida(),
							termini.getAnys(),
							termini.getMesos(),
							termini.getDies(),
							termini.isLaborable(),
							termini.getDiesPrevisAvis(),
							termini.isAlertaPrevia(),
							termini.isAlertaFinal(),
							termini.isAlertaCompletat(),
							termini.isManual());
					exportacio.getTerminis().add(terminiExportacio);
				}
		}
		// Accions
		if (command.getAccions().size() > 0) {
			AccioExportacio accioExportacio;
			for (Accio accio : tipus.getAccions())
				if (command.getAccions().contains(accio.getCodi())) {
					accioExportacio = new AccioExportacio(
							accio.getCodi(),
							accio.getNom(),
							accio.getDescripcio(),
							accio.getTipus(),
							accio.getDefprocBpmKey(),
							accio.getBpmAction(),
							accio.getHandlerClasse(),
							accio.getHandlerDades(),
							accio.getScript(),
							accio.isPublica(),
							accio.isOculta(),
							accio.getRols());
					accioExportacio.setScriptRetroces(accio.getScriptRetroces());
					exportacio.getAccions().add(accioExportacio);
				}
		}
		// Dominis
		if (command.getDominis().size() > 0) {
			DominiExportacio dominiExportacio;
			for (Domini domini : tipus.getDominis())
				if (command.getDominis().contains(domini.getCodi())) {
					dominiExportacio = new DominiExportacio(
							domini.getCodi(),
							domini.getNom(),
							domini.getTipus().toString());
					dominiExportacio.setDescripcio(domini.getDescripcio());
					dominiExportacio.setUrl(domini.getUrl());
					if (domini.getTipusAuth() != null)
						dominiExportacio.setTipusAuth(DominiDto.TipusAuthDomini.valueOf(domini.getTipusAuth().toString()));
					if (domini.getOrigenCredencials() != null)
						dominiExportacio.setOrigenCredencials(DominiDto.OrigenCredencials.valueOf(domini.getOrigenCredencials().toString()));
					dominiExportacio.setUsuari(domini.getUsuari());
					dominiExportacio.setContrasenya(domini.getContrasenya());
					dominiExportacio.setJndiDatasource(domini.getJndiDatasource());
					dominiExportacio.setSql(domini.getSql());
					dominiExportacio.setCacheSegons(domini.getCacheSegons());
					if (domini.getTimeout() != null)
						dominiExportacio.setTimeout(domini.getTimeout().intValue());
					exportacio.getDominis().add(dominiExportacio);
				}
		}
		// Consultes
		if (command.getConsultes().size() > 0) {
			ConsultaExportacio consultaExportacio;
			for (Consulta consulta : tipus.getConsultes())
				if (command.getConsultes().contains(consulta.getCodi())) {
					consultaExportacio = new ConsultaExportacio(
							consulta.getCodi(),
							consulta.getNom());
					consultaExportacio.setDescripcio(consulta.getDescripcio());
					consultaExportacio.setValorsPredefinits(consulta.getValorsPredefinits());
					consultaExportacio.setExportarActiu(consulta.isExportarActiu());
					consultaExportacio.setOcultarActiu(consulta.isOcultarActiu());
					consultaExportacio.setOrdre(consulta.getOrdre());
					if (consulta.getInformeContingut() != null && consulta.getInformeContingut().length > 0) {
						consultaExportacio.setInformeNom(consulta.getInformeNom());
						consultaExportacio.setInformeContingut(consulta.getInformeContingut());
						consultaExportacio.setFormatExport(consulta.getFormatExport());
					}
					exportacio.getConsultes().add(consultaExportacio);
					// Camps de la consulta
					for (ConsultaCamp consultaCamp: consulta.getCamps()) {
						ConsultaCampExportacio consultaCampExp = new ConsultaCampExportacio(
								consultaCamp.getCampCodi(),
								consultaCamp.getDefprocBpmKey(),
								ConsultaCampDto.TipusConsultaCamp.valueOf(consultaCamp.getTipus().toString()),
								consultaCamp.getParamTipus() != null?
										ConsultaCampDto.TipusParamConsultaCamp.valueOf(consultaCamp.getParamTipus().toString())
										: null,
								consultaCamp.getCampDescripcio(),
								consultaCamp.getOrdre(),
								consultaCamp.getAmpleCols(),
								consultaCamp.getBuitCols());
						consultaExportacio.getCamps().add(consultaCampExp);
					}
				}
		}

		// Herència
		if (command.isTasquesHerencia())
			// Exporta la informació de les dades d'herència
			exportacio.setHerenciaTasques(definicioProcesHelper.getHerenciaTasques(tipus));

		return exportacio;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto importar(
			Long entornId,
			Long expedientTipusId,
			ExpedientTipusExportacioCommandDto command,
			ExpedientTipusExportacio importacio) {
		logger.debug(
				"Important un tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + command.getId() + ", " +
				"command = " + command + ", " +
				"importacio = " + importacio + ")");
		// Control d'accés
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		// Dades del tipus d'expedient
		boolean expedientTipusExisteix = expedientTipusId != null;
		ExpedientTipus expedientTipus;
		ExpedientTipus expedientTipusPare = null;
		if (!expedientTipusExisteix) {
			// Nou tipus d'expedient
			expedientTipus = new ExpedientTipus();
			expedientTipus.setEntorn(entorn);
			expedientTipus.setCodi(command.getCodi());
			expedientTipus.setNom(importacio.getNom());
			expedientTipus.setTipus(importacio.getTipus() != null ? importacio.getTipus() : ExpedientTipusTipusEnumDto.FLOW);
			expedientTipus = expedientTipusRepository.saveAndFlush(expedientTipus);
		} else {
			// Recupera el tipus d'expedient existent
			if (entornHelper.potDissenyarEntorn(entornId)) {
				// Si te permisos de disseny a damunt l'entorn pot veure tots els tipus
				expedientTipus = expedientTipusRepository.findByEntornAndId(
						entorn,
						command.getId());
			} else {
				// Si no te permisos de disseny a damunt l'entorn només es poden veure
				// els tipus amb permisos de disseny
				expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
						command.getId());
			}
		}
		if (!expedientTipusExisteix || command.isDadesBasiques()) {
			expedientTipus.setNom(importacio.getNom());
			expedientTipus.setTipus(importacio.getTipus() != null ? importacio.getTipus() : ExpedientTipusTipusEnumDto.FLOW);
			expedientTipus.setAmbInfoPropia(importacio.isAmbInfoPropia());
			expedientTipus.setTeTitol(importacio.isTeTitol());
			expedientTipus.setDemanaTitol(importacio.isDemanaTitol());
			expedientTipus.setTeNumero(importacio.isTeNumero());
			expedientTipus.setDemanaNumero(importacio.isDemanaNumero());
			expedientTipus.setExpressioNumero(importacio.getExpressioNumero());
			if (ExpedientTipusTipusEnumDto.FLOW.equals(expedientTipus.getTipus())) {
				// Si és de tipus flow posa la definició per defecte igual que la importaicó, si no queda amb el codi igual que l'expedient tipus on s'importa
				expedientTipus.setBpmProcessDefinitionKey(importacio.getBpmProcessDefinitionKey());
			}
			expedientTipus.setReiniciarCadaAny(importacio.isReiniciarCadaAny());
			expedientTipus.setSequencia(importacio.getSequencia());
			expedientTipus.setResponsableDefecteCodi(importacio.getResponsableDefecteCodi());
			expedientTipus.setRestringirPerGrup(importacio.isRestringirPerGrup());
			expedientTipus.setSeleccionarAny(importacio.isSeleccionarAny());
			expedientTipus.setAmbAuditoria(importacio.getAmbAuditoria() == null || importacio.getAmbAuditoria());
			expedientTipus.setAmbRetroaccio(importacio.isAmbRetroaccio() && expedientTipus.isAmbAuditoria());
			importarParametresRetroces(expedientTipus, importacio.getParametresRetroces());
			expedientTipus.setTramitacioMassiva(importacio.isTramitacioMassiva());
			expedientTipus.setHeretable(importacio.isHeretable());
			if (importacio.getExpedientTipusPareCodi() !=  null) {
				expedientTipusPare = expedientTipusRepository.findByEntornAndCodi(entorn, importacio.getExpedientTipusPareCodi());
				expedientTipus.setExpedientTipusPare(expedientTipusPare);
			}
			expedientTipus.setManualAjudaNom(importacio.getManualAjudaNom());
			expedientTipus.setManualAjudaContent(importacio.getManualAjudaContent());

			if (importacio.isReiniciarCadaAny()) {
				Collection<SequenciaAnyDto> sequencies = importacio.getSequenciaAny().values();
				for (SequenciaAnyDto sequencia : sequencies) {
					SequenciaAny anyexpedientTipus = new SequenciaAny(
							expedientTipus,
							sequencia.getAny(),
							sequencia.getSequencia());
					expedientTipus.getSequenciaAny().put(anyexpedientTipus.getAny(), anyexpedientTipus);
				}
			}
		}

		if(command.getNtiSerieDocumental() != null &&
			!command.getNtiSerieDocumental().equals(importacio.getNtiSerieDocumental())) {
			importacio.setNtiSerieDocumental(command.getNtiSerieDocumental());
		}

		// Metadades NTI i Arxiu
		expedientTipus.setNtiActiu(importacio.isNtiActiu());
		expedientTipus.setNtiOrgano(importacio.getNtiOrgano());
		expedientTipus.setNtiClasificacion(importacio.getNtiClasificacion());
		expedientTipus.setNtiSerieDocumental(importacio.getNtiSerieDocumental());
		expedientTipus.setArxiuActiu(importacio.isArxiuActiu());
		expedientTipus.setProcedimentComu(importacio.isProcedimentComu());
		// Integracio amb DISTRIBUCIO
		expedientTipus.setDistribucioActiu(importacio.isDistribucioActiu());
		// Si la integració amb Distribucio està activa i canvia el codi de procediment o d'assumpte
		if (importacio.isDistribucioActiu()
				&& (!StringUtils.equals(importacio.getDistribucioCodiProcediment(), expedientTipus.getDistribucioCodiProcediment())
						|| !StringUtils.equals(importacio.getDistribucioCodiAssumpte(), expedientTipus.getDistribucioCodiAssumpte()))) {
			// Comprova si hi ha cap altre tipus d'expedient configurat pel nou codi i assumpte
			List<ExpedientTipus> expedientsTipusPerDistribucio = expedientTipusRepository.findPerDistribuir(
					importacio.getDistribucioCodiProcediment() == null ? "" : importacio.getDistribucioCodiProcediment(),
							importacio.getDistribucioCodiAssumpte() == null ? "" : importacio.getDistribucioCodiAssumpte());
			boolean expedientTipusPerDistribuirDiferent = false;
			if (expedientsTipusPerDistribucio != null && !expedientsTipusPerDistribucio.isEmpty()) {
				for (ExpedientTipus expedientTipusPerDistribucio: expedientsTipusPerDistribucio) {
					if (!expedientTipusPerDistribucio.getId().equals(expedientTipus.getId())) {
						expedientTipusPerDistribuirDiferent = true;
						break;
					}
				}
			}
			// Si s'ha trobat un tipus diferent llavors posa un codi de procediment aleatori.
			if (expedientTipusPerDistribuirDiferent) {
				importacio.setDistribucioCodiProcediment(importacio.getDistribucioCodiProcediment() + "_" + new Date().getTime());
			}
		}
		expedientTipus.setDistribucioCodiProcediment(importacio.getDistribucioCodiProcediment());
		expedientTipus.setDistribucioCodiAssumpte(importacio.getDistribucioCodiAssumpte());
		expedientTipus.setDistribucioPresencial(importacio.getDistribucioPresencial());
		expedientTipus.setDistribucioProcesAuto(importacio.isDistribucioProcesAuto());
		expedientTipus.setDistribucioSistra(importacio.isDistribucioSistra());
		expedientTipus.setSistraActiu(importacio.isSistraActiu());
		// Integració amb NOTIB
		expedientTipus.setNotibActiu(importacio.getNotibActiu());
		expedientTipus.setNotibEmisor(importacio.getNotibEmisor());
		expedientTipus.setNotibCodiProcediment(importacio.getNotibCodiProcediment());
		// Integració amb formularis externs
		if (command.isIntegracioForms()) {
			expedientTipus.setFormextUrl(importacio.getFormextUrl());
			expedientTipus.setFormextUsuari(importacio.getFormextUsuari());
			expedientTipus.setFormextContrasenya(importacio.getFormextContrasenya());
		}
		// Integració amb Sistra
		if (command.isIntegracioSistra()) {
			expedientTipus.setSistraActiu(importacio.isSistraActiu());
			expedientTipus.setSistraTramitCodi(importacio.getSistraTramitCodi());
			if (expedientTipusExisteix) {
				// esborra els mapegos existents
				for (MapeigSistra mapeig : expedientTipus.getMapeigSistras())
					mapeigSistraRepository.delete(mapeig);
				expedientTipus.getMapeigSistras().clear();
				mapeigSistraRepository.flush();
			}
			for (MapeigSistraExportacio mapeig : importacio.getSistraMapejos())
				expedientTipus.getMapeigSistras().add(
						new MapeigSistra(
								expedientTipus,
								mapeig.getCodiHelium(),
								mapeig.getCodiSistra(),
								MapeigSistra.TipusMapeig.valueOf(mapeig.getTipus().toString()),
								mapeig.isEvitarSobreescriure()));
		}

		//Integració amb Pinbal
		expedientTipus.setPinbalActiu(importacio.isPinbalActiu());
		expedientTipus.setPinbalNifCif(importacio.getPinbalNifCif());

		boolean sobreEscriure = command.isSobreEscriure();

		// Accions
		Accio accio;
		Map<String, Accio> accions = new HashMap<String, Accio>();
		if (command.getAccions().size() > 0) {
			for(AccioExportacio accioExportat : importacio.getAccions() ) {
				if (command.getAccions().contains(accioExportat.getCodi())){
					accio = null;
					if (expedientTipusExisteix) {
						accio = accioRepository.findByExpedientTipusIdAndCodi(expedientTipus.getId(), accioExportat.getCodi());
					}
					if (accio == null || sobreEscriure) {
						if (accio == null) {
							accio = new Accio(
									expedientTipus,
									accioExportat.getCodi(),
									accioExportat.getNom(),
									accioExportat.getTipus() != null? accioExportat.getTipus() : AccioTipusEnumDto.ACCIO);
							expedientTipus.getAccions().add(accio);
							accioRepository.saveAndFlush(accio);
						} else {
							accio.setNom(accioExportat.getNom());
							accio.setTipus(accioExportat.getTipus());
						}
						accio.setDescripcio(accioExportat.getDescripcio());
						accio.setBpmAction(accioExportat.getBpmAction());
						accio.setDefprocBpmKey(accioExportat.getDefprocBpmKey());
						accio.setScript(accioExportat.getScript());
						accio.setScriptRetroces(accioExportat.getScriptRetroces());
						accio.setHandlerClasse(accioExportat.getHandlerClasse());
						accio.setHandlerDades(accioExportat.getHandlerDades());
						accio.setPublica(accioExportat.isPublica());
						accio.setOculta(accioExportat.isOculta());
						accio.setRols(accioExportat.getRols());

						accions.put(accio.getCodi(), accio);
					}
				}
			}
		}

		// Estats
		Estat estat;
		if (command.getEstats().size() > 0)
		{
			Map<String, Estat> estatsImportatsMap = new HashMap<String, Estat>();
			for(EstatExportacio estatExportat : importacio.getEstats() )
			{
				if (command.getEstats().contains(estatExportat.getCodi())){
					estat = null;
					if (expedientTipusExisteix) {
						estat = estatRepository.findByExpedientTipusIdAndCodi(expedientTipus.getId(), estatExportat.getCodi());
					}
					if (estat == null || sobreEscriure) {
						if (estat == null) {
							estat = new Estat(
									expedientTipus,
									estatExportat.getCodi(),
									estatExportat.getNom());
							expedientTipus.getEstats().add(estat);
							estatRepository.save(estat);
						} else {
							estat.setNom(estatExportat.getNom());
							// Esborra
							// Permisos
							List<PermisDto> permisos = permisosHelper.findPermisos(
									estat.getId(),
									Estat.class);
							for(PermisDto permis: permisos)
								permisosHelper.deletePermis(estat.getId(), Estat.class, permis.getId());
							// Regles
							estatReglaRepository.deleteAll(estatReglaRepository.findByEstat(estat));
							estatReglaRepository.flush();
							// Accions
							estatAccioEntradaRepository.deleteAll(estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat));
							estatAccioEntradaRepository.flush();
							estatAccioSortidaRepository.deleteAll(estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat));
							estatAccioSortidaRepository.flush();
						}
						estat.setOrdre(estatExportat.getOrdre());

						// Afegerix
						// Regles
						if (estatExportat.getRegles() != null) {
							for (EstatReglaDto r : estatExportat.getRegles()) {
								EstatRegla regla = EstatRegla.builder()
										.nom(r.getNom())
										.ordre(r.getOrdre())
										.qui(r.getQui())
										.quiValor(r.getQuiValor())
										.que(r.getQue())
										.queValor(r.getQueValor())
										.accio(r.getAccio())
										.estat(estat)
										.expedientTipus(expedientTipus)
										.entorn(expedientTipus.getEntorn())
										.build();
								estatReglaRepository.save(regla);
							}
						}
						// Permisos
						if (estatExportat.getPermisos() != null) {
							for (PermisEstatDto p : estatExportat.getPermisos()) {
								permisosHelper.updatePermis(
										estat.getId(),
										Estat.class,
										p.toPermisDto());
							}
						}
						// Accions d'entrada
						if (estatExportat.getAccionsEntrada() != null) {
							for (EstatAccioDto a : estatExportat.getAccionsEntrada()) {
								accio = accions.get(a.getAccio().getCodi());
								if (accio == null) {
									accio = accioRepository.findByExpedientTipusIdAndCodi(expedientTipusId, a.getAccio().getCodi());
								}
								if (accio == null) {
									throw new DeploymentException(
											messageHelper.getMessage(
												"exportar.validacio.estat.accio.entrada",
												new Object[]{
														estat.getCodi(),
														estat.getNom(),
														a.getAccio().getCodi()}));
								}
								EstatAccioEntrada estatAccioEntrada = EstatAccioEntrada.builder()
										.estat(estat)
										.accio(accio)
										.ordre(a.getOrdre())
										.build();
								estatAccioEntradaRepository.save(estatAccioEntrada);
							}
						}
						// Accions de sortida
						if (estatExportat.getAccionsSortida() != null) {
							for (EstatAccioDto a : estatExportat.getAccionsSortida()) {
								accio = accions.get(a.getAccio().getCodi());
								if (accio == null) {
									accio = accioRepository.findByExpedientTipusIdAndCodi(expedientTipusId, a.getAccio().getCodi());
								}
								if (accio == null) {
									throw new DeploymentException(
											messageHelper.getMessage(
												"exportar.validacio.estat.accio.sortida",
												new Object[]{
														estat.getCodi(),
														estat.getNom(),
														a.getAccio().getCodi()}));
								}
								EstatAccioSortida estatAccioSortida = EstatAccioSortida.builder()
										.estat(estat)
										.accio(accio)
										.ordre(a.getOrdre())
										.build();
								estatAccioSortidaRepository.save(estatAccioSortida);
							}
						}
					}
					estatsImportatsMap.put(estatExportat.getCodi(), estat);
				}
			}

			// Afegim els estats de sortida
			for(EstatExportacio estatExportat : importacio.getEstats()) {
				Estat estatEntity = estatsImportatsMap.get(estatExportat.getCodi());
				if(estatEntity == null)
					continue;
				if (estatExportat.getEstatsSortida() != null) {
					for(EstatDto estatSeguent : estatExportat.getEstatsSortida()) {
						Estat estatSeguentEntity = estatsImportatsMap.get(estatSeguent.getCodi());
						// L'estat de sortida pot no estar importat, per tant s'ignora
						if(estatSeguentEntity == null)
							continue;
						EstatSortida estatSortida = new EstatSortida(estatEntity, estatSeguentEntity);
						estatSortidaRepository.save(estatSortida);
					}
				}
			}
		}
		// Per expedients per estats com a mínim han de tenir 1 estat inicial
		if (ExpedientTipusTipusEnumDto.ESTAT.equals(expedientTipus.getTipus())
				&& expedientTipus.getEstats().isEmpty()) {
			estat = new Estat();
			estat.setExpedientTipus(expedientTipus);
			estat.setCodi("inici");
			estat.setNom("Estat inicial");
			estat.setOrdre(1);
			estat = estatRepository.save(estat);
		}

		// Agrupacions
		Map<String, CampAgrupacio> agrupacions = new HashMap<String, CampAgrupacio>();
		CampAgrupacio agrupacio;
		if (command.getAgrupacions().size() > 0)
			for(AgrupacioExportacio agrupacioExportat : importacio.getAgrupacions() )
				if (command.getAgrupacions().contains(agrupacioExportat.getCodi())){
					agrupacio = null;
					if (expedientTipusExisteix) {
						agrupacio = campAgrupacioRepository.findByExpedientTipusIdAndCodi(expedientTipus.getId(), agrupacioExportat.getCodi());
					}
					if (agrupacio == null || sobreEscriure) {
						if (agrupacio == null) {
							agrupacio = new CampAgrupacio(
									expedientTipus,
									agrupacioExportat.getCodi(),
									agrupacioExportat.getNom(),
									agrupacioExportat.getOrdre());
							expedientTipus.getAgrupacions().add(agrupacio);
							campAgrupacioRepository.save(agrupacio);
						} else {
							agrupacio.setNom(agrupacioExportat.getNom());
							agrupacio.setOrdre(agrupacioExportat.getOrdre());
						}
						agrupacio.setDescripcio(agrupacioExportat.getDescripcio());
					}
					agrupacions.put(agrupacio.getCodi(), agrupacio);
				}

		// Enumeracions
		Map<String, Enumeracio> enumeracions = new HashMap<String, Enumeracio>();
		// Inicialitza amb les enumeracions a nivell de tipus d'expedient
		if (expedientTipusExisteix)
			for (Enumeracio e : enumeracioRepository.findAmbExpedientTipus(expedientTipusId))
				enumeracions.put(e.getCodi(), e);
		// Inicialitza amb les enumeracions a nivell d'entorn
		Map<String, Enumeracio> enumeracionsEntorn = new HashMap<String, Enumeracio>();
		for (Enumeracio e : enumeracioRepository.findGlobals(entorn.getId()))
			enumeracionsEntorn.put(e.getCodi(), e);
		Enumeracio enumeracio;
		if (command.getEnumeracions().size() > 0)
			for(EnumeracioExportacio enumeracioExportat : importacio.getEnumeracions() )
				if (command.getEnumeracions().contains(enumeracioExportat.getCodi())){
					enumeracio = enumeracions.get(enumeracioExportat.getCodi());
					if (enumeracio == null || sobreEscriure) {
						if (enumeracio == null) {
							enumeracio = new Enumeracio(
									entorn,
									enumeracioExportat.getCodi(),
									enumeracioExportat.getNom());
							enumeracio.setExpedientTipus(expedientTipus);
							expedientTipus.getEnumeracions().add(enumeracio);
							enumeracioRepository.save(enumeracio);
							enumeracions.put(enumeracio.getCodi(), enumeracio);
						} else {
							enumeracio.setNom(enumeracioExportat.getNom());
							// Esborra tots els valors existents
							for (EnumeracioValors valor : enumeracio.getEnumeracioValors())
								enumeracioValorsRepository.delete(valor);
							enumeracio.getEnumeracioValors().clear();
							enumeracioValorsRepository.flush();
						}
						// Afegeix tots els valors
						for (EnumeracioValorExportacio valorExportat : enumeracioExportat.getValors()) {
							EnumeracioValors valor = new EnumeracioValors(enumeracio, valorExportat.getCodi(), valorExportat.getNom());
							valor.setOrdre(valorExportat.getOrdre());
							enumeracio.getEnumeracioValors().add(valor);
							enumeracioValorsRepository.save(valor);
						}
					}
				}

		// Dominis
		Map<String, Domini> dominis = new HashMap<String, Domini>();
		// Inicialitza amb els dominis a nivell de tipus d'expedient
		if (expedientTipusExisteix)
			for (Domini d : dominiRepository.findAmbExpedientTipus(expedientTipusId))
				dominis.put(d.getCodi(), d);
		// Inicialitza amb els dominis a nivell d'entorn
		Map<String, Domini> dominisEntorn = new HashMap<String, Domini>();
		for (Domini d : dominiRepository.findGlobals(entorn.getId()))
			dominisEntorn.put(d.getCodi(), d);
		Domini domini;
		if (command.getDominis().size() > 0)
			for(DominiExportacio dominiExportat : importacio.getDominis() )
				if (command.getDominis().contains(dominiExportat.getCodi())){
					domini = dominis.get(dominiExportat.getCodi());
					if (domini == null || sobreEscriure) {
						if (domini == null) {
							domini = new Domini(
									dominiExportat.getCodi(),
									dominiExportat.getNom(),
									entorn);
							domini.setExpedientTipus(expedientTipus);
							expedientTipus.getDominis().add(domini);
							domini.setTipus(TipusDomini.valueOf(dominiExportat.getTipus().toString()));
							dominiRepository.save(domini);
							dominis.put(domini.getCodi(), domini);
						} else {
							domini.setNom(dominiExportat.getNom());
							domini.setTipus(TipusDomini.valueOf(dominiExportat.getTipus().toString()));
						}
						domini.setDescripcio(dominiExportat.getDescripcio());
						domini.setCacheSegons(dominiExportat.getCacheSegons());
						domini.setTimeout(dominiExportat.getTimeout());
						// SQL
						domini.setJndiDatasource(dominiExportat.getJndiDatasource());
						domini.setSql(dominiExportat.getSql());
						// WS
						domini.setUrl(dominiExportat.getUrl());
						domini.setTipusAuth(dominiExportat.getTipusAuth() != null?
											 Domini.TipusAuthDomini.valueOf(dominiExportat.getTipusAuth().toString())
											 : null);
						domini.setOrigenCredencials(dominiExportat.getOrigenCredencials() != null?
											Domini.OrigenCredencials.valueOf(dominiExportat.getOrigenCredencials().toString())
											: null);
						domini.setUsuari(dominiExportat.getUsuari());
						domini.setContrasenya(dominiExportat.getContrasenya());
					}
				}

		// Camps
		Map<String, Camp> camps = new HashMap<String, Camp>();
		Map<Camp, CampExportacio> registres = new HashMap<Camp, CampExportacio>();
		Map<Camp, CampExportacio> campsTipusConsulta = new HashMap<Camp, CampExportacio>();
		Camp camp;
		if (command.getVariables().size() > 0) {
			for(CampExportacio campExportat : importacio.getCamps() )
				if (command.getVariables().contains(campExportat.getCodi())){
					camp = null;
					if (expedientTipusExisteix) {
						camp = campRepository.findByExpedientTipusAndCodi(expedientTipus.getId(), campExportat.getCodi(), false);
					}
					if (camp == null || sobreEscriure) {
						if (camp == null) {
							camp = new Camp(
									expedientTipus,
									campExportat.getCodi(),
									CampTipusDto.valueOf(campExportat.getTipus().toString()),
									campExportat.getEtiqueta());
							expedientTipus.getCamps().add(camp);
							camp = campRepository.save(camp);
						} else {
							camp.setTipus(CampTipusDto.valueOf(campExportat.getTipus().toString()));
							camp.setEtiqueta(campExportat.getEtiqueta());
						}
						camp.setIgnored(campExportat.isIgnored());
						camp.setObservacions(campExportat.getObservacions());
						camp.setDominiId(campExportat.getDominiId());
						camp.setDominiParams(campExportat.getDominiParams());
						camp.setDominiCampText(campExportat.getDominiCampText());
						camp.setDominiCampValor(campExportat.getDominiCampValor());
						camp.setDominiCacheText(campExportat.isDominiCacheText());
						camp.setConsultaParams(campExportat.getConsultaParams());
						camp.setConsultaCampText(campExportat.getConsultaCampText());
						camp.setConsultaCampValor(campExportat.getConsultaCampValor());
						camp.setTerminiNomesDies(campExportat.isTerminiNomesDies());
						camp.setMultiple(campExportat.isMultiple());
						camp.setOcult(campExportat.isOcult());
						camp.setDominiIntern(campExportat.isDominiIntern());
						camp.setDefprocBpmKey(campExportat.getDefprocBpmKey());
						camp.setBpmAction(campExportat.getBpmAction());
						camp.setOrdre(campExportat.getOrdre());

						// Esborra les validacions existents
						for (Validacio validacio : camp.getValidacions())
							campValidacioRepository.delete(validacio);
						camp.getValidacions().clear();
						campValidacioRepository.flush();
						// Afegeix les noves validacions
						for (ValidacioExportacio validacioExportat : campExportat.getValidacions()) {
							Validacio validacio = new Validacio(
									camp,
									validacioExportat.getExpressio(),
									validacioExportat.getMissatge());
							validacio.setNom(validacioExportat.getNom());
							validacio.setOrdre(validacioExportat.getOrdre());
							campValidacioRepository.save(validacio);
							camp.getValidacions().add(validacio);
						}
						// Agrupació del camp
						if (campExportat.getAgrupacioCodi() != null && agrupacions.containsKey(campExportat.getAgrupacioCodi()))
							camp.setAgrupacio(agrupacions.get(campExportat.getAgrupacioCodi()));
						// Enumeració del camp
						if (campExportat.getCodiEnumeracio() != null) {
							enumeracio = null;
							if (campExportat.isDependenciaEntorn()) {
								// Enumeració de l'entorn
								enumeracio = enumeracionsEntorn.get(campExportat.getCodiEnumeracio());
							} else {
								// Enumeració TE o importades
								enumeracio = enumeracions.get(campExportat.getCodiEnumeracio());
							}
							if (enumeracio == null)
								throw new DeploymentException(
										messageHelper.getMessage(
											"exportar.validacio.variable.seleccio.enumeracio." + (campExportat.isDependenciaEntorn() ? "entorn" : "tipexp"),
											new Object[]{
													camp.getCodi(),
													campExportat.getCodiEnumeracio()}));
							camp.setEnumeracio(enumeracio);
						}
						// Domini del camp
						if (campExportat.getCodiDomini() != null) {
							domini = null;
							if (campExportat.isDependenciaEntorn()) {
								// Domini de l'entorn
								domini = dominisEntorn.get(campExportat.getCodiDomini());
							} else {
								// Domini TE o importats
								domini = dominis.get(campExportat.getCodiDomini());
							}
							if (domini == null)
								throw new DeploymentException(
										messageHelper.getMessage(
											"exportar.validacio.variable.seleccio.domini." + (campExportat.isDependenciaEntorn() ? "entorn" : "tipexp"),
											new Object[]{
													camp.getCodi(),
													campExportat.getCodiDomini()}));
							camp.setDomini(domini);
						}
						// Guarda els camps de tipus consulta per processar-los després de les consultes
						if (campExportat.getCodiConsulta() != null)
							campsTipusConsulta.put(camp, campExportat);
						// Guarda els registres per processar-los després de tots els camps
						if (camp.getTipus() == CampTipusDto.REGISTRE) {
							registres.put(camp, campExportat);
						}
					}
					expedientTipus.getCamps().add(camp);
					camps.put(camp.getCodi(), camp);
					campRepository.saveAndFlush(camp);
				}
			// Tracta els registres
			CampExportacio campExportat;
			for (Camp registre : registres.keySet()) {
				// Esborra la relació amb els membres existents
				if (!registre.getRegistreMembres().isEmpty()) {
					for (CampRegistre campRegistre : registre.getRegistreMembres()) {
						campRegistre.getMembre().getRegistrePares().remove(campRegistre);
						campRegistre.setMembre(null);
						campRegistre.setRegistre(null);
						campRegistreRepository.delete(campRegistre);
					}
					registre.getRegistreMembres().clear();
					campRegistreRepository.flush();
				}
				// afegeix la informació dels registres
				campExportat = registres.get(registre);
				for (RegistreMembreExportacio registreMembre : campExportat.getRegistreMembres()) {
					CampRegistre campRegistre = new CampRegistre(
							camps.get(registre.getCodi()),
							camps.get(registreMembre.getCodi()),
							registreMembre.getOrdre());
					campRegistre.setLlistar(registreMembre.isLlistar());
					campRegistre.setObligatori(registreMembre.isObligatori());
					registre.getRegistreMembres().add(campRegistre);
					campRegistreRepository.save(campRegistre);
				}
			}
		}

		// Documents
		Map<String, Document> documents = new HashMap<String, Document>();
		Document document;
		if (command.getDocuments().size() > 0)
			for(DocumentExportacio documentExportat : importacio.getDocuments() )
				if (command.getDocuments().contains(documentExportat.getCodi())){
					document = null;
					if (expedientTipusExisteix) {
						document = documentRepository.findByExpedientTipusAndCodi(expedientTipus.getId(), documentExportat.getCodi(), false);
					}
					if (document == null || sobreEscriure) {
						if (document == null) {
							document = new Document(
									expedientTipus,
									documentExportat.getCodi(),
									documentExportat.getNom());
							expedientTipus.getDocuments().add(document);
							documentRepository.save(document);
						} else {
							document.setNom(documentExportat.getNom());
						}
						document.setDescripcio(documentExportat.getDescripcio());
						document.setArxiuNom(documentExportat.getArxiuNom());
						document.setArxiuContingut(documentExportat.getArxiuContingut());
						document.setPlantilla(documentExportat.isPlantilla());
						document.setContentType(documentExportat.getContentType());
						document.setTipusDocPortasignatures(documentExportat.getTipusDocPortasignatures());
						document.setAdjuntarAuto(documentExportat.isAdjuntarAuto());
						document.setGenerarNomesTasca(documentExportat.isGenerarNomesTasca());
						if (documentExportat.getCodiCampData() != null)
							document.setCampData(camps.get(documentExportat.getCodiCampData()));
						document.setConvertirExtensio(documentExportat.getConvertirExtensio());
						document.setExtensionsPermeses(documentExportat.getExtensionsPermeses());
						document.setIgnored(documentExportat.isIgnored());

						document.setPortafirmesActiu(documentExportat.isPortafirmesActiu());
						if(document.getPortafirmesFluxId() == null) {
							document.setPortafirmesFluxId(documentExportat.getPortafirmesFluxId());
							if (documentExportat.getPortafirmesFluxId() != null) {
								if (documentExportat.getPortafirmesFluxNom() == null) {
									// Consulta el flux per tenir el nom
									try {
										PortafirmesFluxInfoDto fluxInfo = pluginHelper.portafirmesRecuperarInfoFluxDeFirma(
												document.getPortafirmesFluxId(),
												LocaleContextHolder.getLocale().getLanguage());
										document.setPortafirmesFluxNom(fluxInfo.getNom());
									} catch(Exception e) {
										logger.error("Error consultant la informació del flux de firma " + document.getPortafirmesFluxId() + ": " + e.getMessage());
									}
								} else {
									document.setPortafirmesFluxNom(documentExportat.getPortafirmesFluxNom());
								}
							}
						}
						document.setPortafirmesFluxTipus(documentExportat.getPortafirmesFluxTipus());
						document.setPortafirmesSequenciaTipus(documentExportat.getPortafirmesSequenciaTipus());
						document.setPortafirmesResponsables(documentExportat.getPortafirmesResponsables());

						//Metadades NTI per defecte
						document.setNtiTipoDocumental(documentExportat.getNtiTipoDocumental());
						document.setNtiOrigen(documentExportat.getNtiOrigen());
						document.setNtiEstadoElaboracion(documentExportat.getNtiEstadoElaboracion());

						//Configuració integracio PINBAL
						document.setPinbalActiu(documentExportat.isPinbalActiu());
						document.setPinbalFinalitat(documentExportat.getPinbalFinalitat());
						document.setPinbalServei(documentExportat.getPinbalServeiId());
						document.setPinbalCifOrgan(documentExportat.isPinbalCifOrgan());
					}
					expedientTipus.getDocuments().add(document);
					documents.put(documentExportat.getCodi(), document);
				}

		// Terminis
		Termini termini;
		if (command.getTerminis().size() > 0)
			for(TerminiExportacio terminiExportat : importacio.getTerminis() )
				if (command.getTerminis().contains(terminiExportat.getCodi())){
					termini = null;
					if (expedientTipusExisteix) {
						termini = terminiRepository.findByExpedientTipusAndCodi(expedientTipus, terminiExportat.getCodi());
					}
					if (termini == null || sobreEscriure) {
						if (termini == null) {
							termini = new Termini(
									expedientTipus,
									terminiExportat.getCodi(),
									terminiExportat.getNom(),
									terminiExportat.getAnys(),
									terminiExportat.getMesos(),
									terminiExportat.getDies(),
									terminiExportat.isLaborable());
							expedientTipus.getTerminis().add(termini);
							terminiRepository.save(termini);
						} else {
							termini.setNom(terminiExportat.getNom());
							termini.setNom(terminiExportat.getNom());
							termini.setAnys(terminiExportat.getAnys());
							termini.setMesos(terminiExportat.getMesos());
							termini.setDies(terminiExportat.getDies());
							termini.setLaborable(terminiExportat.isLaborable());
						}
						termini.setDuradaPredefinida(terminiExportat.isDuradaPredefinida());
						termini.setDescripcio(terminiExportat.getDescripcio());
						termini.setDiesPrevisAvis(terminiExportat.getDiesPrevisAvis());
						termini.setAlertaPrevia(terminiExportat.isAlertaPrevia());
						termini.setAlertaFinal(terminiExportat.isAlertaFinal());
						termini.setAlertaCompletat(terminiExportat.isAlertaCompletat());
						termini.setManual(terminiExportat.isManual());
					}
				}

		// Definicions
		DefinicioProces definicioProces;
		if (!command.getDefinicionsProces().isEmpty()) {
			for(DefinicioProcesExportacio definicioExportat : importacio.getDefinicions() )
				if (command.getDefinicionsProces().contains(definicioExportat.getDefinicioProcesDto().getBpmKey())){
					if (ExpedientTipusTipusEnumDto.FLOW.equals(expedientTipus.getTipus())) {
						// En el cas dels flow es poden importar i desplegar sobre el nou tipus
						// Id de la definició de procés sobre la qual s'importa la informacó
						Long definicioProcesId = null;
						if (!command.isDesplegarDefinicions()) {
							// Busca la darrera versió de la definició de procés pel tipus d'expedient
							if (expedientTipusId != null) {
								DefinicioProces darreraVersio =
											definicioProcesRepository.findDarreraVersioAmbTipusExpedientIBpmKey(expedientTipusId,
													definicioExportat.getDefinicioProcesDto().getBpmKey());
								if (darreraVersio != null) {
									definicioProcesId = darreraVersio.getId();
								}
							}
						}
						definicioProces = definicioProcesHelper.importar(
								entornId,
								expedientTipus.getId(),
								definicioProcesId,
								definicioExportat,
								null,
								command.isSobreEscriure());
						expedientTipus.addDefinicioProces(definicioProces);
					} else {
						// En el cas dels expedients per estats s'actualitzen els handlers sobre la definició existent.ç
						DefinicioProces definicioProcesEstat =
								definicioProcesRepository.findDarreraVersioAmbTipusExpedientIBpmKey(
										expedientTipus.getId(),
										expedientTipus.getBpmProcessDefinitionKey());
						this.updateHandlers(
								definicioProcesEstat,
								definicioExportat.getContingutDeploy());
					}
				}
		}

		// Consultes
		Map<String, Consulta> consultes = new HashMap<String, Consulta>();
		Consulta consulta;
		if (!command.getConsultes().isEmpty()) {
			// Map<jbpmKey, versio> de les definicions de procés
			Map<String, Integer> definicionsProcesVersio = new HashMap<String, Integer>();
			// Consulta la darrera versió de totes les definicions de procés incloent les heretades i les de l'entorn
			for (DefinicioProces definicio : definicioProcesHelper.findAllDarreraVersio(entornId, expedientTipus))
				definicionsProcesVersio.put(definicio.getBpmKey(), definicio.getVersio());
			// Importa la informació de les consultes
			for(ConsultaExportacio consultaExportat : importacio.getConsultes() )
				if (command.getConsultes().contains(consultaExportat.getCodi())) {
					consulta = null;
					if (expedientTipusExisteix) {
						consulta = consultaRepository.findByExpedientTipusAndCodi(expedientTipus, consultaExportat.getCodi());
					}
					if (consulta == null || sobreEscriure) {
						if (consulta == null) {
							consulta = new Consulta(
									consultaExportat.getCodi(),
									consultaExportat.getNom());
							consulta.setEntorn(entorn);
							consulta.setExpedientTipus(expedientTipus);
							expedientTipus.getConsultes().add(consulta);
							consultaRepository.save(consulta);
						} else {
							consulta.setNom(consultaExportat.getNom());
							// Esborra els paràmetres existents
							for (ConsultaCamp consultaCamp : consulta.getCamps())
								consultaCampRepository.delete(consultaCamp);
							consulta.getCamps().clear();
							consultaCampRepository.flush();
						}
						consulta.setDescripcio(consultaExportat.getDescripcio());
						consulta.setValorsPredefinits(consultaExportat.getValorsPredefinits());
						consulta.setExportarActiu(consultaExportat.isExportarActiu());
						consulta.setOcultarActiu(consultaExportat.isOcultarActiu());
						consulta.setOrdre(consultaExportat.getOrdre());
						if (consultaExportat.getInformeContingut() != null) {
							consulta.setInformeNom(consultaExportat.getInformeNom());
							consulta.setInformeContingut(consultaExportat.getInformeContingut());
							consulta.setFormatExport(consultaExportat.getFormatExport());
						} else {
							consulta.setInformeNom(null);
							consulta.setInformeContingut(null);
							consulta.setFormatExport(null);
						}
						// Variables i paràmetres de la consulta
						int versio;
						for (ConsultaCampExportacio consultaCampExportacio : consultaExportat.getCamps()) {
							ConsultaCamp consultaCamp = new ConsultaCamp(
									consultaCampExportacio.getCampCodi(),
									ConsultaCamp.TipusConsultaCamp.valueOf(
											consultaCampExportacio.getTipusConsultaCamp().toString()));
							consultaCamp.setConsulta(consulta);
							consultaCamp.setDefprocBpmKey(consultaCampExportacio.getBpmKey());
							if (definicionsProcesVersio.containsKey(consultaCampExportacio.getBpmKey()))
								versio = definicionsProcesVersio.get(consultaCampExportacio.getBpmKey());
							else
								versio = -1;
							consultaCamp.setDefprocVersio(versio);
							consultaCamp.setCampDescripcio(consultaCampExportacio.getCampDescripcio());
							consultaCamp.setParamTipus(
									consultaCampExportacio.getTipusParamConsultaCamp() != null?
									TipusParamConsultaCamp.valueOf(consultaCampExportacio.getTipusParamConsultaCamp().toString())
									: null);
							consultaCamp.setOrdre(consultaCampExportacio.getOrdre());
							consultaCamp.setAmpleCols(consultaCampExportacio.getAmpleCols());
							consultaCamp.setBuitCols(consultaCampExportacio.getBuitCols());
							consultaCampRepository.save(consultaCamp);
							consulta.getCamps().add(consultaCamp);
						}
					}
					consultes.put(consulta.getCodi(), consulta);
				}
		}
		// Tracta camps de tipus consulta completant la referència a la consulta
		CampExportacio campExportat;
		for (Camp campConsulta : campsTipusConsulta.keySet()) {
			// afegeix la informació dels registres
			campExportat = campsTipusConsulta.get(campConsulta);
			if (consultes.containsKey(campExportat.getCodiConsulta()))
				campConsulta.setConsulta(consultes.get(campExportat.getCodiConsulta()));
		}

		// Herència
		if (command.isTasquesHerencia() && expedientTipusPare != null) {
			// Herencia
			List<TascaExportacio> tasquesExportacio;
			// Informacó de les tasques
			for ( String definicioProcesBpmkey : importacio.getHerenciaTasques().keySet()) {
				// S'han de relacionar els camps, documents i firmes indicats amb la informació inclosa
				tasquesExportacio = importacio.getHerenciaTasques().get(definicioProcesBpmkey);
				definicioProcesHelper.importarTascaHerencia(
						expedientTipus,
						expedientTipusPare,
						definicioProcesBpmkey,
						tasquesExportacio);
			}
		}

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(expedientTipus),
				ExpedientTipusDto.class);
	}

	/** Publica els recursos del .par en la definició de procés per estats. */
	private void updateHandlers(
			DefinicioProces definicioProcesEstat,
			byte[] contingut)
	{
		ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(contingut));
		try {
			//processDefinition = ProcessDefinition.parseParZipInputStream(zipInputStream);
		} catch (Exception e) {
			throw new DeploymentException(
					messageHelper.getMessage("definicio.proces.actualitzar.error.parse"));
		}
		//TODO HELIUM2 : resoldre l'actualització de handlers
//		// Construeix la llista de handlers a partir del contingut del fitxer .par que acabin amb .class
//		@SuppressWarnings("unchecked")
//		Map<String, byte[]> bytesMap = jbpmProcessDefinition.getProcessDefinition().getFileDefinition().getBytesMap();
//		Map<String, byte[]> handlers = new HashMap<String, byte[]>();
//		for (String nom : bytesMap.keySet())
//			if (nom.endsWith(".class")) {
//				handlers.put(nom, bytesMap.get(nom));
//			}
//		// Actualitza els handlers de la darrera versió de la definició de procés
//		jbpmHelper.updateHandlers(
//				Long.parseLong(definicioProcesEstat.getJbpmId()),
//				handlers);
	}

	@Override
	@Transactional
	public int refrescaProcessExpedients(
			Long entornId,
			ExpedientTipusExportacioCommandDto command,
			ExpedientTipusExportacio importacio) {
		int numExpRefrescar = 0;
		for(DefinicioProcesExportacio definicioExportat : importacio.getDefinicions() ) {
			if (command.getDefinicionsProces().contains(definicioExportat.getDefinicioProcesDto().getBpmKey())){
				DefinicioProces darreraVersio =
							definicioProcesRepository.findDarreraVersioAmbTipusExpedientIBpmKey(command.getId(),
									definicioExportat.getDefinicioProcesDto().getBpmKey());
				try {
				// Programació de la tasca d'actualització d'expedients actius
				ExecucioMassivaDto dto = new ExecucioMassivaDto();
				dto.setDataInici(new Date());
				dto.setEnviarCorreu(false);
				dto.setParam1(definicioExportat.getDefinicioProcesDto().getBpmKey());
				dto.setParam2(execucioMassivaService.serialize(Integer.valueOf(darreraVersio.getVersio())));
				dto.setTipus(ExecucioMassivaTipusDto.ACTUALITZAR_VERSIO_DEFPROC);
				dto.setProcInstIds(
						expedientService.findProcesInstanceIdsAmbEntornTipusAndProcessDefinitionName(
											entornId,
											command.getId(),
											definicioExportat.getDefinicioProcesDto().getBpmKey()));
					execucioMassivaService.crearExecucioMassiva(dto);
					numExpRefrescar += dto.getProcInstIds().size();
				} catch(Exception e) {
					logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage());
					throw new DeploymentException(e.getMessage());
				}
			}
		}
		return numExpRefrescar;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ExpedientTipusDto findAmbId(Long expedientTipusId) throws NoTrobatException {
		logger.debug(
				"Consultant tipus d'expedient amb id (" +
				"expedientTipusId=" + expedientTipusId + ")");

		ExpedientTipus tipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);

		if (tipus == null)
			throw new NoTrobatException(ExpedientTipus.class, expedientTipusId);

		return conversioTipusHelper.convertir(
				tipus,
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisConsultar(
			Long entornId) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permisos de consulta (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {
								ExtendedPermission.READ,
								ExtendedPermission.ADMINISTRATION},
						false),
				ExpedientTipusDto.class);
	}

	@Override
	@Transactional(readOnly=true)
	public List<ExpedientTipusDto> findAmbEntornPermisAdmin(Long entornId) throws NoTrobatException {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permisos de administració (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {ExtendedPermission.ADMINISTRATION},
						false),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findAmbIdPermisConsultar(
			Long entornId,
			Long expedientTipusId) {
		logger.debug(
				"Consultant tipus d'expedient amb id i amb permisos de consulta (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + expedientTipusId + ")");
		ExpedientTipus tipus = expedientTipusHelper.getExpedientTipusComprovantPermisLectura(
				expedientTipusId);
		return conversioTipusHelper.convertir(
				tipus,
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisDissenyar(
			Long entornId) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permisos de disseny (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {
								ExtendedPermission.DESIGN, // permís antic
								ExtendedPermission.DESIGN_ADMIN,
								ExtendedPermission.DESIGN_DELEG,
								ExtendedPermission.ADMINISTRATION},
						false),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisAnotacio(
			Long entornId) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permisos sobre antotacions (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {
								BasePermission.ADMINISTRATION,
								ExtendedPermission.RELATE},
						true),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisExecucioScript(
			Long entornId) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permisos d'execució d'scripts (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {
								BasePermission.ADMINISTRATION,
								ExtendedPermission.SCRIPT_EXE},
						true),
				ExpedientTipusDto.class);
	}

	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisAltaCsv(
		Long entornId) throws NoTrobatException {
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
			entornId,
			true);
		List<ExpedientTipus> tipuss = expedientTipusRepository.findByEntornOrderByCodiAsc(entorn);
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (!UsuariActualHelper.isAdministrador(auth)) {
			permisosHelper.filterGrantedAllOr(
				tipuss,
				new ObjectIdentifierExtractor<ExpedientTipus>() {
					@Override
					public Long getObjectIdentifier(ExpedientTipus expedientTipus) {
						return expedientTipus.getId();
					}
				},
				ExpedientTipus.class,
				new Permission[] {
					BasePermission.CREATE,
					ExtendedPermission.RELATE},
				new Permission[] {BasePermission.ADMINISTRATION},
				auth);
		}
		//Afegim els expedientTipus amb procediment comú permesos depenent de permisos amb UOs
		List<ExpedientTipusUnitatOrganitzativa> expTipUnitOrgList = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusEntornId(entorn.getId());
		if(expTipUnitOrgList!=null && !expTipUnitOrgList.isEmpty()){
			permisosHelper.filterGrantedAllOr(
				expTipUnitOrgList,
				new ObjectIdentifierExtractor<ExpedientTipusUnitatOrganitzativa>() {
					@Override
					public Long getObjectIdentifier(ExpedientTipusUnitatOrganitzativa expedientTipusUnitatOrganitzativa) {
						return expedientTipusUnitatOrganitzativa.getId();
					}
				},
				ExpedientTipusUnitatOrganitzativa.class,
				new Permission[] {
					BasePermission.CREATE,
					ExtendedPermission.RELATE},
				new Permission[] {BasePermission.ADMINISTRATION},
				auth);
			List<ExpedientTipus> expedientTipusIdsPermesosProcedimetComu = expedientTipusHelper.expedientsTipusComunsPermesos(expTipUnitOrgList);
			//Convinem les llistes sense que hi hagi duplicats
			if(expedientTipusIdsPermesosProcedimetComu!=null && !expedientTipusIdsPermesosProcedimetComu.isEmpty()) {
				Set<ExpedientTipus> set = new LinkedHashSet<ExpedientTipus>(tipuss);
				set.addAll(expedientTipusIdsPermesosProcedimetComu);
				tipuss=new ArrayList<ExpedientTipus>(set);
				Collections.sort(tipuss, new ComparadorExpedientTipusCodi());
			}
		}
		return conversioTipusHelper.convertirList(tipuss, ExpedientTipusDto.class);
	}

	private List<ExpedientTipus> findTotsExpTipusAmbPermisos(Long entornId, Permission[] permissions, boolean orderByCodiAsc){
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		List<ExpedientTipus> tipuss = new ArrayList<ExpedientTipus>();

		if(orderByCodiAsc) {
			tipuss = expedientTipusRepository.findByEntornOrderByCodiAsc(entorn);
		} else {
			tipuss = expedientTipusRepository.findByEntornOrderByNomAsc(entorn);
		}
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (!UsuariActualHelper.isAdministrador(auth)) {
			permisosHelper.filterGrantedAny(
					tipuss,
					new ObjectIdentifierExtractor<ExpedientTipus>() {
						@Override
						public Long getObjectIdentifier(ExpedientTipus expedientTipus) {
							return expedientTipus.getId();
						}
					},
					ExpedientTipus.class,
					permissions,
					auth);
		}
		//Afegim els expedientTipus amb procediment comú permesos depenent de permisos amb UOs
		List<ExpedientTipusUnitatOrganitzativa> expTipUnitOrgList = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusEntornId(entorn.getId());
		if(expTipUnitOrgList!=null && !expTipUnitOrgList.isEmpty()){
			permisosHelper.filterGrantedAny(
					expTipUnitOrgList,
					new ObjectIdentifierExtractor<ExpedientTipusUnitatOrganitzativa>() {
						@Override
						public Long getObjectIdentifier(ExpedientTipusUnitatOrganitzativa expedientTipusUnitatOrganitzativa) {
							return expedientTipusUnitatOrganitzativa.getId();
						}
					},
					ExpedientTipusUnitatOrganitzativa.class,
					permissions,
					auth);
			List<ExpedientTipus> expedientTipusIdsPermesosProcedimetComu = expedientTipusHelper.expedientsTipusComunsPermesos(expTipUnitOrgList);
			//Convinem les llistes sense que hi hagi duplicats
			if(expedientTipusIdsPermesosProcedimetComu!=null && !expedientTipusIdsPermesosProcedimetComu.isEmpty()) {
				Set<ExpedientTipus> set = new LinkedHashSet<ExpedientTipus>(tipuss);
				set.addAll(expedientTipusIdsPermesosProcedimetComu);
				tipuss=new ArrayList<ExpedientTipus>(set);
				if(orderByCodiAsc) {
					Collections.sort(tipuss, new ComparadorExpedientTipusCodi());
				} else {
					Collections.sort(tipuss, new ComparadorExpedientTipusNom());
				}
			}
		}
		return tipuss;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findAmbIdPermisDissenyar(
			Long entornId,
			Long expedientTipusId) {
		logger.debug(
				"Consultant tipus d'expedient amb id i amb permisos de disseny (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + expedientTipusId + ")");
		ExpedientTipus tipus;
		if (entornHelper.potDissenyarEntorn(entornId))
			tipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		else
			tipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
				expedientTipusId);

		ExpedientTipusDto tipusDto = conversioTipusHelper.convertir(
				tipus,
				ExpedientTipusDto.class);
		tipusDto.setManualAjudaContent(tipus.getManualAjudaContent());

		// Omple els permisos del tipus d'expedient
		expedientHelper.omplirPermisosExpedientTipus(tipusDto);

		return tipusDto;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findAmbIdPermisDissenyarDelegat(
			Long entornId,
			Long expedientTipusId) {
		logger.debug(
				"Consultant tipus d'expedient amb id i amb permisos de disseny delegat (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId = " + expedientTipusId + ")");
		ExpedientTipus tipus;
		if (entornHelper.potDissenyarEntorn(entornId))
			tipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		else
			tipus = expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(
				expedientTipusId);

		ExpedientTipusDto tipusDto = conversioTipusHelper.convertir(
				tipus,
				ExpedientTipusDto.class);

		// Omple els permisos del tipus d'expedient
		expedientHelper.omplirPermisosExpedientTipus(tipusDto);

		return tipusDto;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntornPermisCrear(
			Long entornId) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn i amb permis de creació (" +
				"entornId=" + entornId + ")");
		return conversioTipusHelper.convertirList(
				findTotsExpTipusAmbPermisos(
						entornId,
						new Permission[] {
								ExtendedPermission.CREATE,
								ExtendedPermission.ADMINISTRATION},
						true),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public List<ExpedientTipusDto> findAmbEntorn(
			Long entornId,
			boolean comprovarPermisos) {
		logger.debug(
				"Consultant tipus d'expedient per un entorn (" +
				"entornId=" + entornId + ")");
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				comprovarPermisos);
		List<ExpedientTipus> tipuss = expedientTipusRepository.findByEntornOrderByCodiAsc(entorn);
		return conversioTipusHelper.convertirList(
				tipuss,
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findAmbCodiPerValidarRepeticio(
			Long entornId,
			String codi) {
		logger.debug(
				"Consultant tipus d'expedient amb codi (" +
				"entornId=" + entornId + ", " +
				"codi = " + codi + ")");
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		return conversioTipusHelper.convertir(
				expedientTipusRepository.findByEntornAndCodi(entorn, codi),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<ExpedientTipusDto> findAmbCodiPerValidarRepeticioTotsEntorns(
			String codi) {
		logger.debug(
				"Consultant tipus d'expedient a tots els entorns amb codi (" +
				"codi = " + codi + ")");
		return conversioTipusHelper.convertirList(
				expedientTipusRepository.findByCodi(codi),
				ExpedientTipusDto.class);
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findAmbCodi(
			Long entornId,
			String codi) throws NoTrobatException {
		logger.debug(
				"Consultant tipus d'expedient amb codi (" +
				"entornId=" + entornId + ", " +
				"codi = " + codi + ")");
		Entorn entorn = entornHelper.getEntorn( entornId);
		return conversioTipusHelper.convertir(
				expedientTipusRepository.findByEntornAndCodi(entorn, codi),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<ExpedientTipusDto> findPerDatatable(
			Long entornId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant tipus d'expedient per datatable (" +
				"entornId=" + entornId + ", " +
				"filtre=" + filtre + ")");
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		List<Long> tipusPermesosIds = expedientTipusHelper.findIdsAmbEntorn(entorn);
		// Filtra els expedients deixant només els permesos
		if (!entornHelper.potDissenyarEntorn(entornId)) {
			Authentication auth = SecurityContextHolder.getContext().getAuthentication();
			Iterator<Long> it = tipusPermesosIds.iterator();
			while (it.hasNext()) {
				Long id = it.next();
				if (!permisosHelper.isGrantedAny(
						id,
						ExpedientTipus.class,
						new Permission[] {
								ExtendedPermission.DESIGN, // permís antic
								ExtendedPermission.DESIGN_ADMIN,
								ExtendedPermission.DESIGN_DELEG,
								ExtendedPermission.ADMINISTRATION},
						auth)) {
					it.remove();
				}
			}
		}
		PaginaDto<ExpedientTipusDto> pagina = paginacioHelper.toPaginaDto(
				tipusPermesosIds.size() > 0 ?
					expedientTipusRepository.findByFiltreGeneralPaginat(
							entorn,
							tipusPermesosIds,
							filtre == null || "".equals(filtre),
							filtre,
							paginacioHelper.toSpringDataPageable(
									paginacioParams))
						// pàgina buida si no hi ha tipus permesos
					:	new PageImpl<ExpedientTipus>(new ArrayList<ExpedientTipus>()),
				ExpedientTipusDto.class);
		// Afegeix el contador de permisos
		List<Long> idsTipusExpedient = new ArrayList<Long>();
		List<Long> idsTipusExpedientUnitatOrganitzativa = new ArrayList<Long>();
		List<ExpedientTipusUnitatOrganitzativa> expTipUOs = null;
		for (ExpedientTipusDto dto: pagina.getContingut()) {
			idsTipusExpedient.add(dto.getId());
			if(expTipUOs ==null)
				expTipUOs = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusId(dto.getId());
			else
				expTipUOs.addAll(expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusId(dto.getId()));

			if(expTipUOs!=null) {
				for(ExpedientTipusUnitatOrganitzativa expTipUO: expTipUOs) {
					if(!idsTipusExpedientUnitatOrganitzativa.contains(expTipUO.getId()))
						idsTipusExpedientUnitatOrganitzativa.add(expTipUO.getId());
				}
			}
		}
		Map<Long, List<PermisDto>> permisos = permisosHelper.findPermisos(
				idsTipusExpedient,
				ExpedientTipus.class);
		Map<Long, List<PermisDto>> permisosUo = permisosHelper.findPermisos(
				idsTipusExpedientUnitatOrganitzativa,
				ExpedientTipusUnitatOrganitzativa.class);
		for (ExpedientTipusDto dto: pagina.getContingut()) {
			if (permisos.get(dto.getId()) != null) {
					dto.setPermisCount(permisos.get(dto.getId()).size());
			}
			if(expTipUOs!=null && !expTipUOs.isEmpty()) {
				int permisosUOCount=0;
				for(ExpedientTipusUnitatOrganitzativa expTipusUO: expTipUOs) {
					if(dto.getId()==expTipusUO.getExpedientTipus().getId()) {
						permisosUOCount = permisosUOCount + permisosUo.get(expTipusUO.getId()).size();
					}
				}
				dto.setPermisUOCount(permisosUOCount);
			}
		}
		// Informa els permisos
		expedientHelper.omplirPermisosExpedientsTipus(pagina.getContingut());

		return pagina;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<ExpedientTipusDto> findHeretables(Long entornId) {
		logger.debug(
				"Consultant la llista de tipus d'expedients heretables per entorn (" +
				"entornId=" + entornId + ")");
		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				true);
		List<ExpedientTipus> tipuss = expedientTipusRepository.findHeretablesByEntorn(entorn);
		return conversioTipusHelper.convertirList(
				tipuss,
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<ExpedientTipusDto> findHeretats(Long expedientTipusId) {
		logger.debug("Consultant els tipus heretats (expedientTipusId=" + expedientTipusId + ")");
		List<ExpedientTipus> heretats = expedientTipusRepository.findByExpedientTipusPareIdOrderByCodiAsc(expedientTipusId);
		return conversioTipusHelper.convertirList(
				heretats,
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void permisUpdate(
			Long entornId,
			Long expedientTipusId,
			Long unitatOrganitzativaId,
			PermisDto permis,
			boolean entornAdmin) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Creant permis per al tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"unitatOrganitzativaId=" + unitatOrganitzativaId + ", " +
				"permis=" + permis + ")");

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		UnitatOrganitzativa unitatOrganitzativa =null;
		Authentication authOrignal = this.permisComprovarPermisAdmin(expedientTipus, entornAdmin);
		try {
			if(unitatOrganitzativaId!=null) {
				ExpedientTipusUnitatOrganitzativa expTipusUnitOrg = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusIdAndUnitatOrganitzativaId(expedientTipusId, unitatOrganitzativaId);
				if (expTipusUnitOrg == null) {
					unitatOrganitzativa = unitatOrganitzativaRepository.findByCodi(permis.getUnitatOrganitzativaCodiNom());
					if (unitatOrganitzativa == null) {
						throw new NoTrobatException(UnitatOrganitzativaDto.class, permis.getUnitatOrganitzativaCodiNom());
					}
					expTipusUnitOrg = expedientTipusUnitatOrganitzativaRepository.save(ExpedientTipusUnitatOrganitzativa.getBuilder(expedientTipus, unitatOrganitzativa).build());
				}
				permisosHelper.updatePermis(
						expTipusUnitOrg.getId(),
						ExpedientTipusUnitatOrganitzativa.class,
						permis);
			} else {
				permisosHelper.updatePermis(
	    				expedientTipusId,
	    				ExpedientTipus.class,
	    				permis);
			}
		} finally {
			if (authOrignal != null)
				SecurityContextHolder.getContext().setAuthentication(authOrignal);
    	}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void permisDelete(
			Long entornId,
			Long expedientTipusId,
			Long permisId,
			boolean entornAdmin,
			String unitatOrganitzativaCodi) {
		logger.debug(
				"Esborrant permis per al tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"permisId=" + permisId + ")");

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		Authentication authOrignal = this.permisComprovarPermisAdmin(expedientTipus, entornAdmin);
    	try {
    		ExpedientTipusDto expedientTipusDto =  this.findAmbIdPermisDissenyar(
    				entornId,
    				expedientTipusId);
    		if (expedientTipusDto.isProcedimentComu() && unitatOrganitzativaCodi!=null && !" ".equals(unitatOrganitzativaCodi)) {

    			ExpedientTipusUnitatOrganitzativa expTipusUnitOrg = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusIdAndUnitatOrganitzativaCodi(
    					expedientTipusId,
    					unitatOrganitzativaCodi);

    			if(expTipusUnitOrg==null)
    				throw new NoTrobatException(PermisDto.class, permisId);

    			//S'eliminen els permisos seleccionats (que són d'un usuari concret), sobre la classe ExpedientTipusUnitatOrganitzativa
    			permisosHelper.deletePermis(
    					expTipusUnitOrg.getId(),
    					ExpedientTipusUnitatOrganitzativa.class,
    					permisId);

    			List<PermisDto> permisosExpedientTipusUnitatOrganitzativa = permisosHelper.findPermisos(
    					expTipusUnitOrg.getId(),
    					ExpedientTipusUnitatOrganitzativa.class);

    			//Només borram la entitat, si no hi ha altres permisos (altres usuaris) configurats per aquesta instancia de la classe
    			if (permisosExpedientTipusUnitatOrganitzativa==null || permisosExpedientTipusUnitatOrganitzativa.size()==0) {
    				expedientTipusUnitatOrganitzativaRepository.delete(expTipusUnitOrg);
    			}

    		} else {
    			permisosHelper.deletePermis(
					expedientTipusId,
					ExpedientTipus.class,
					permisId);
    		}
    	} finally {
			if (authOrignal != null)
				SecurityContextHolder.getContext().setAuthentication(authOrignal);
    	}
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public boolean tePermisLecturaSobreUnitatOrganitzativaOrParents(Long expedientTipusId, String unitatOrganitzativaCodi) {
		return expedientTipusHelper.tePermisosSobreUnitatOrganitzativaOrParents(
				expedientTipusId,
				unitatOrganitzativaCodi,
				new Permission[] {
						ExtendedPermission.READ,
						ExtendedPermission.ADMINISTRATION});
	}

	/** Mètode per afegir el rol d'administrador al context en el cas que l'usuari sigui administrador de
	 * l'entorn i no sigui administrador del tipus d'expedient per a poder editar els permisos del tipus
	 * d'expedient.
	 * @param expedientTipus
	 * @param entornAdmin
	 * @return
	 */
	private Authentication permisComprovarPermisAdmin(ExpedientTipus expedientTipus, boolean entornAdmin) {
		Authentication authOrignal = null;
		// Si és administrador de l'entorn però no és administrador del TE se li afegirà el rol admin
		if (entornAdmin
				&& !expedientTipusHelper.comprovarPermisos(
						expedientTipus,
						null,
						new Permission[] {ExtendedPermission.ADMINISTRATION})) {
			authOrignal = SecurityContextHolder.getContext().getAuthentication();
			// Afegeix el rol ROLE_ADMIN a la llista de rols
			@SuppressWarnings("unchecked")
			Collection<SimpleGrantedAuthority> nowAuthorities =
				(Collection<SimpleGrantedAuthority>)SecurityContextHolder.getContext().getAuthentication().getAuthorities();
			Set<SimpleGrantedAuthority> newAuthorities = new HashSet<SimpleGrantedAuthority>(nowAuthorities);
			newAuthorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
			// Substitueix temporalent l'autenticació per poder modificar la llista tot i no ser ni propietari, ni administrador ni tenir permís d'administració
			UsernamePasswordAuthenticationToken authentication =
					new UsernamePasswordAuthenticationToken(
							authOrignal.getPrincipal(),
							authOrignal.getCredentials(),
							newAuthorities);
			SecurityContextHolder.getContext().setAuthentication(authentication);
		}
		return authOrignal;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<PermisDto> permisFindAll(
			Long entornId,
			Long expedientTipusId) {
		logger.debug(
				"Consultant permisos del tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ")");


		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);

		return permisosHelper.findPermisos(
				expedientTipusId,
				ExpedientTipus.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<PermisDto> permisFindAllByExpedientTipusProcedimentComu(
			Long expedientTipusId) {
		logger.debug(
				"Consultant permisos del tipus d'expedient amb procediment comú (" +
				"expedientTipusId=" + expedientTipusId +
				")");
		List<PermisDto> permisos = new ArrayList<PermisDto>();
		List<ExpedientTipusUnitatOrganitzativa> expedientTipusUOList = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusId(expedientTipusId);//1
		if(expedientTipusUOList!=null && !expedientTipusUOList.isEmpty()) {
			for(ExpedientTipusUnitatOrganitzativa expTipusUnitOrg : expedientTipusUOList) {
			List<PermisDto> permisosExpedientTipusUnitatOrganitzativa = permisosHelper.findPermisos(
					expTipusUnitOrg.getId(),
					ExpedientTipusUnitatOrganitzativa.class);
				if(permisosExpedientTipusUnitatOrganitzativa!=null && !permisosExpedientTipusUnitatOrganitzativa.isEmpty()) {
					String unitatOrganitzativaCodi = expTipusUnitOrg.getUnitatOrganitzativa().getCodi();
					String unitatOrganitzativaNom = expTipusUnitOrg.getUnitatOrganitzativa().getDenominacio();
					String unitatOrganitzativaCodiNom = expTipusUnitOrg.getUnitatOrganitzativa().getCodiAndNom();
					UnitatOrganitzativaEstatEnumDto unitatOrganitzativaEstat = unitatOrganitzativaHelper.convertUnitatOrganitzativaEstatToEnum(expTipusUnitOrg.getUnitatOrganitzativa().getEstat());
					for (PermisDto permis : permisosExpedientTipusUnitatOrganitzativa) {
							permis.setUnitatOrganitzativaCodi(unitatOrganitzativaCodi);
							permis.setUnitatOrganitzativaNom(unitatOrganitzativaNom);
							permis.setUnitatOrganitzativaCodiNom(unitatOrganitzativaCodiNom);
							permis.setUnitatOrganitzativaEstat(unitatOrganitzativaEstat);
					}
					permisos.addAll(permisosExpedientTipusUnitatOrganitzativa);
				}
			}
		}
		return permisos;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PermisDto permisFindById(
			Long entornId,
			Long expedientTipusId,
			Long permisId,
			String unitatOrganitzativaCodi) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Consultant un permis donat el seu id (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"permisId=" + permisId + ")");

		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		List<PermisDto> permisos = new ArrayList<PermisDto>();
		ExpedientTipusDto expedientTipusDto =  this.findAmbIdPermisDissenyar(
				entornId,
				expedientTipusId);
		if (expedientTipusDto.isProcedimentComu() && unitatOrganitzativaCodi!=null && !" ".equals(unitatOrganitzativaCodi)) {
			ExpedientTipusUnitatOrganitzativa expTipusUnitOrg = expedientTipusUnitatOrganitzativaRepository.findByExpedientTipusIdAndUnitatOrganitzativaCodi(
					expedientTipusId,
					unitatOrganitzativaCodi);
			permisos = permisosHelper.findPermisos(
					expTipusUnitOrg.getId(),
					ExpedientTipusUnitatOrganitzativa.class);
		} else {
			permisos = permisosHelper.findPermisos(
					expedientTipusId,
					ExpedientTipus.class);
		}
		for (PermisDto permis: permisos) {
			if (permis.getId().equals(permisId)) {
				return permis;
			}
		}
		throw new NoTrobatException(PermisDto.class, permisId);
	}

	// MANTENIMENT D'ENUMERACIONS

	@Override
	@Transactional(readOnly = true)
	public List<EnumeracioDto> enumeracioFindAll(
			Long expedientTipusId,
			boolean incloureGlobals) throws NoTrobatException, PermisDenegatException {
		List<Enumeracio> enumeracions;
		if (!incloureGlobals)
			enumeracions = enumeracioRepository.findAmbExpedientTipus(expedientTipusId);
		else
			enumeracions = enumeracioRepository.findAmbExpedientTipusIGlobals(expedientTipusId);

		return conversioTipusHelper.convertirList(
									enumeracions,
									EnumeracioDto.class);
	}

	// MANTENIMENT DE DOMINIS

	@Override
	@Transactional(readOnly = true)
	public List<DominiDto> dominiFindAll(
			Long expedientTipusId,
			boolean incloureGlobals) throws NoTrobatException, PermisDenegatException {
		List<Domini> dominis;
		if (!incloureGlobals)
			dominis = dominiRepository.findAmbExpedientTipus(expedientTipusId);
		else
			dominis = dominiRepository.findAmbExpedientTipusIGlobals(expedientTipusId);

		return conversioTipusHelper.convertirList(
									dominis,
									DominiDto.class);
	}

	// MANTENIMENT DE CONSULTES

	@Override
	@Transactional(readOnly = true)
	public List<ConsultaDto> consultaFindAll(
			Long expedientTipusId) throws NoTrobatException, PermisDenegatException {
		List<Consulta> consultans = consultaRepository.findAmbExpedientTipus(expedientTipusId);
		return conversioTipusHelper.convertirList(
									consultans,
									ConsultaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void definicioProcesDelete(Long id) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la definicioProces del tipus d'expedient (" +
				"definicioProcesId=" + id +  ")");
		DefinicioProces entity = definicioProcesRepository.findById(id).orElse(null);

		if (entity.getExpedientTipus() != null)
			expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(entity.getExpedientTipus().getId());
		else
			entornHelper.getEntornComprovantPermisos(entity.getEntorn().getId(), true, true);

		definicioProcesRepository.delete(entity);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<DefinicioProcesDto> definicioFindAll(
			Long expedientTipusId) throws NoTrobatException, PermisDenegatException {

		List<DefinicioProces> definicions = definicioProcesRepository.findAmbExpedientTipus(expedientTipusId);
		return conversioTipusHelper.convertirList(
									definicions,
									DefinicioProcesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<DefinicioProcesDto> definicioFindDefinicionsProcDarreraVersio(
			ExpedientTipusDto expedientTipus, EntornDto entornActual) throws NoTrobatException, PermisDenegatException {

		List<DefinicioProces> definicions = new ArrayList<DefinicioProces>();
		List<Long> defProcIds = definicioProcesRepository.findIdsDarreraVersioAmbEntornIdIExpedientTipusId(
				entornActual.getId(),
				expedientTipus.getId());
		if(defProcIds!=null && !defProcIds.isEmpty()) {
			for(Long idDefProc : defProcIds) {
				DefinicioProces defProces = definicioProcesRepository.findById(idDefProc).orElse(null);
				if(!definicions.contains(defProces)) {
					definicions.add(defProces);
				}
			}
		}
		return conversioTipusHelper.convertirList(
									definicions,
									DefinicioProcesDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<String> definicioProcesFindJbjmKey(
			Long entornId,
			Long expedientTipusId,
			boolean ambHerencia,
			boolean incloureGlobals) {
		logger.debug(
				"Consultant les bpmKey de les definicions de processos per al tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"ambHerencia=" + ambHerencia + ", " +
				"incloureGlobals=" + incloureGlobals + ")");
		return definicioProcesRepository.findBpmKeys(
				entornId,
				expedientTipusId == null,
				expedientTipusId,
				incloureGlobals,
				ambHerencia);
	}

	@Override
	@Transactional
	public boolean definicioProcesSetInicial(
			Long expedientTipusId,
			Long id) {
		logger.debug(
				"Modificant la clau de la definicio de proces inicial d'un tipus d'expedient(" +
				"expedientTipusId=" + expedientTipusId +  ", definicioProcesId=" + id + ")");
		boolean ret = false;
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		DefinicioProces definicioProces = definicioProcesRepository.findById(id).orElse(null);
		if (expedientTipus != null
				&& definicioProces != null
				&& expedientTipus.getEntorn().getId().equals(definicioProces.getEntorn().getId())) {
			expedientTipus.setBpmProcessDefinitionKey(definicioProces.getBpmKey());
			ret = true;
		}
		return ret;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ReassignacioDto reassignacioCreate(
			Long expedientTipusId,
			ReassignacioDto reassignacio) throws PermisDenegatException {

		logger.debug(
				"Creant nova reassignacio per un tipus d'expedient (" +
				"expedientTipusId =" + expedientTipusId + ", " +
				"reassignacio=" + reassignacio + ")");

		Reassignacio entity = new Reassignacio();

		entity.setTipusExpedientId(reassignacio.getTipusExpedientId());
		entity.setId(reassignacio.getId());
		entity.setUsuariOrigen(reassignacio.getUsuariOrigen());
		entity.setUsuariDesti(reassignacio.getUsuariDesti());
		entity.setDataInici(reassignacio.getDataInici());
		entity.setDataFi(reassignacio.getDataFi());
		entity.setDataCancelacio(reassignacio.getDataCancelacio());

		return conversioTipusHelper.convertir(
				reassignacioRepository.save(entity),
				ReassignacioDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ReassignacioDto reassignacioUpdate(ReassignacioDto reassignacio) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant la reassignacio del tipus d'expedient existent (" +
				"reassignacio.id=" + reassignacio.getId() + ", " +
				"reassignacio =" + reassignacio + ")");
		Reassignacio entity = reassignacioRepository.findById(reassignacio.getId()).orElse(null);

		entity.setTipusExpedientId(reassignacio.getTipusExpedientId());
		entity.setId(reassignacio.getId());
		entity.setUsuariOrigen(reassignacio.getUsuariOrigen());
		entity.setUsuariDesti(reassignacio.getUsuariDesti());
		entity.setDataInici(reassignacio.getDataInici());
		entity.setDataFi(reassignacio.getDataFi());
		entity.setDataCancelacio(reassignacio.getDataCancelacio());

		return conversioTipusHelper.convertir(
				reassignacioRepository.save(entity),
				ReassignacioDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void reassignacioDelete(Long reassignacioReassignacioId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la reassignacio del tipus d'expedient (" +
				"reassignacioId=" + reassignacioReassignacioId +  ")");
		Reassignacio entity = reassignacioRepository.findById(reassignacioReassignacioId).orElse(null);
		reassignacioRepository.delete(entity);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ReassignacioDto reassignacioFindAmbId(Long id) throws NoTrobatException {
		logger.debug(
				"Consultant la reassignacio del tipus d'expedient amb id (" +
				"reassignacioId=" + id +  ")");
		Reassignacio reassignacio = reassignacioRepository.findById(id).orElse(null);
		if (reassignacio == null) {
			throw new NoTrobatException(Reassignacio.class, id);
		}
		return conversioTipusHelper.convertir(
				reassignacio,
				ReassignacioDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<ReassignacioDto> reassignacioFindPerDatatable(
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant les reassignacions per al tipus d'expedient per datatable (" +
				"entornId=" + expedientTipusId + ", " +
				"filtre=" + filtre + ")");


		PaginaDto<ReassignacioDto> pagina = paginacioHelper.toPaginaDto(
				reassignacioRepository.findByFiltrePaginat(
						expedientTipusId,
						filtre == null || "".equals(filtre),
						filtre,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				ReassignacioDto.class);
		return pagina;
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<RecursDto> recursFindPerDatatable(
		Long expedientTipusId,
		String filtre,
		PaginacioParamsDto paginacioParams) {
		logger.debug(
			"Consultant els recursos pel tipus d'expedient per datatable (" +
				"entornId=" + expedientTipusId + ", " +
				"filtre=" + filtre + ")");
		PaginaDto<RecursDto> pagina = paginacioHelper.toPaginaDto(
			recursRepository.findByFiltrePaginat(
				expedientTipusId,
				filtre == null || "".equals(filtre),
				filtre,
				paginacioHelper.toSpringDataPageable(
					paginacioParams)),
			RecursDto.class);
		return pagina;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void recursDelete(
		Long expedientTipusId,
		Long id) throws NoTrobatException {
		logger.debug(
			"Esborrant el recurs del tipus d'expedient (" +
				"expedientTipusId=" + expedientTipusId + ", " +
				"recursId=" + id + ")");
		Recurs recurs = recursRepository.findById(id).orElse(null);
		if (recurs == null
				|| recurs.getExpedientTipus() == null
				|| !expedientTipusId.equals(recurs.getExpedientTipus().getId())) {
			throw new NoTrobatException(Recurs.class, id);
		}
		recursRepository.delete(recurs);
	}

	@Override
	@Transactional(readOnly = true)
	public RecursDto getRecursContingut(
		Long expedientTipusId,
		Long id) throws NoTrobatException {
		Optional<Recurs> recurs = recursRepository
									.findContingutByExpedientTipusIdAndDefinicioProcesIdAndId(
										expedientTipusId,
										null,
										id);
		if(recurs.isEmpty())
			throw new NoTrobatException(Recurs.class, id);

		return conversioTipusHelper.convertir(recurs.get(), RecursDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public byte[] getParContingut(Long expedientTipusId) {
		Set<String> recursosNoms = recursRepository.findNomByExpedientTipus(expedientTipusId);
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		ZipOutputStream out = new ZipOutputStream(baos);
		byte[] recursContingut;
		ZipEntry ze;
		try {
			for (String recursNom : recursosNoms) {
				recursContingut = recursRepository.findContingutByExpedientTipusIdAndDefinicioProcesIdAndName(
										expedientTipusId,
										null,
										recursNom
									).orElse(null);
				if (recursContingut != null) {
					ze = new ZipEntry(recursNom);
					out.putNextEntry(ze);
					out.write(recursContingut);
					out.closeEntry();
				}
			}
			out.close();
		} catch (Exception e) {
			String errMsg = "Error construint el .par del tipus d'expedient " + expedientTipusId + ": " + e.getMessage();
			logger.error(errMsg, e);
			throw new RuntimeException(errMsg, e);
		}
		return baos.toByteArray();
	}

	/***********************************************/
	/*******************ESTATS**********************/
	/***********************************************/


	@Override
	@Transactional(readOnly = true)
	public List<EstatDto> estatFindAll(Long expedientTipusId,
			boolean ambHerencia ) throws NoTrobatException, PermisDenegatException {
		// Recupera el tipus d'expedient
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(
				expedientTipusId).orElse(null);
		if (expedientTipus == null)
			throw new NoTrobatException(
					ExpedientTipus.class,
					expedientTipusId);

		// Determina si hi ha herència
		ambHerencia = ambHerencia && HerenciaHelper.ambHerencia(expedientTipus);

		// Consulta els estats
		List<Estat> estats;
		if (ambHerencia)
			estats = estatRepository.findAllAmbHerencia(expedientTipusId);
		else
			estats = estatRepository.findAll(expedientTipusId);

		List<EstatDto> dtos = conversioTipusHelper.convertirList(
				estats,
				EstatDto.class);

		if (ambHerencia) {
			// Llista d'heretats
			Set<Long> heretatsIds = new HashSet<Long>();
			for (Estat e : estats)
				if ( !expedientTipusId.equals(e.getExpedientTipus().getId()))
					heretatsIds.add(e.getId());
			// Completa l'informació del dto
			for (EstatDto dto : dtos) {
				// Heretat
				if (heretatsIds.contains(dto.getId()) && ! dto.isSobreescriu())
					dto.setHeretat(true);
			}
		}
		return dtos;
	}

	@Override
	@Transactional(readOnly = true)
	public EstatDto estatFindAmbId(
			Long expedientTipusId,
			Long estatId) {
		logger.debug(
				"Consultant el l'estat amb id (" +
				"expedientTipusId=" + expedientTipusId + "," +
				"estatId=" + estatId +  ")");
		ExpedientTipus tipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}
		EstatDto dto = conversioTipusHelper.convertir(
				estat,
				EstatDto.class);
		if (ExpedientTipusTipusEnumDto.ESTAT.equals(tipus.getTipus())) {
			dto.setEstatsSortida(this.estatSortidaFindAll(estatId));
		}
		// Herencia
		if (tipus.getExpedientTipusPare() != null) {
			if (tipus.getExpedientTipusPare().getId().equals(estat.getExpedientTipus().getId()))
				dto.setHeretat(true);
			else
				dto.setSobreescriu(estatRepository.findByExpedientTipusIdAndCodi(tipus.getExpedientTipusPare().getId(), estat.getCodi()) != null);
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public EstatDto estatFindAmbCodi(
			Long expedientTipusId,
			String codi) {
		logger.debug(
				"Consultant l'estat amb codi(" +
				"expedientTipusId=" + expedientTipusId +
				",codi=" + codi + ")");
		Estat estat = estatRepository.findByExpedientTipusIdAndCodi(
				expedientTipusId,
				codi);
		EstatDto dto = null;
		if (estat != null) {
			dto = conversioTipusHelper.convertir(
					estat,
					EstatDto.class);
		}
		return dto;
	}

	@Override
	@Transactional
	public EstatDto estatCreate(Long expedientTipusId, EstatDto dto) {
		Estat estat = new Estat();
		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		estat.setExpedientTipus(expedientTipus);
		estat.setCodi(dto.getCodi());
		estat.setNom(dto.getNom());

			Integer seguentOrdre = estatRepository.getSeguentOrdre(expedientTipusId);
			estat.setOrdre(seguentOrdre == null ? 0 : seguentOrdre + 1);
		return conversioTipusHelper.convertir(
				estatRepository.save(estat),
				EstatDto.class);
	}

	@Override
	@Transactional
	public EstatDto estatUpdate(EstatDto dto) {
		Estat estat = estatRepository.findById(dto.getId()).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, dto.getId());
		}

		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());

		estat.setCodi(dto.getCodi());
		estat.setNom(dto.getNom());

		if (ExpedientTipusTipusEnumDto.ESTAT.equals(estat.getExpedientTipus().getTipus())) {
			estat.setOrdre(dto.getOrdre());
		}

		return conversioTipusHelper.convertir(
				estatRepository.save(estat),
				EstatDto.class);
	}

	@Override
	@Transactional
	public void estatDelete(Long estatId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(estat.getExpedientTipus().getId()).orElse(null);
		if (ExpedientTipusTipusEnumDto.ESTAT.equals(expedientTipus.getTipus())) {
			// Comrpova que no s'estigui esborrant l'únic estat
			List<Estat> expedientTipusEstats = estatRepository.findAllAmbHerencia(estat.getExpedientTipus().getId());
			if (expedientTipusEstats.size() == 1) {
				throw new  ValidacioException("No es pot esborrar l'únic estat d'un tipus d'expedient basat en estats.");
			}
		}
		// Comprova que no hi hagi expedients associats
		long expedientsPerEstat = expedientRepository.countByEstat(estat);
		if (expedientsPerEstat > 0) {
			throw new ValidacioException("No es pot esborrar l'estat perquè hi ha " + expedientsPerEstat + " expedients amb aquest estat.");
		}

		int ordre = estat.getOrdre();
		expedientTipus.getEstats().remove(estat);
		if (ExpedientTipusTipusEnumDto.FLOW.equals(expedientTipus.getTipus())) {
			// Esborra
			estatRepository.delete(estat);
			estatRepository.flush();
			// Reordena els estats
			List<Estat> estats = estatRepository.findByExpedientTipusOrderByOrdreAsc(expedientTipus);
			int i = 0;
			for (Estat e : estats)
				e.setOrdre(i++);
		} else {
			// Esborra
			// Permisos
			List<PermisDto> permisos = permisosHelper.findPermisos(
					estatId,
					Estat.class);
			for(PermisDto permis: permisos)
				permisosHelper.deletePermis(estatId, Estat.class, permis.getId());
			// Regles
			estatReglaRepository.deleteAll(estatReglaRepository.findByEstat(estat));
			// Accions
			estatAccioEntradaRepository.deleteAll(estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat));
			estatAccioSortidaRepository.deleteAll(estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat));
			// Estat
			estatRepository.delete(estat);
			estatRepository.flush();
			// Reordena els estats
			Long estatAmbMateixOrdre = estatRepository.countByExpedientTipusAndOrdre(expedientTipus, ordre);
			if (estatAmbMateixOrdre.intValue() == 0) {
				estatRepository.decreseEstatsWithBiggerOrder(expedientTipus, ordre);
			}
		}
	}

		/**
         * {@inheritDoc}
         */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<EstatDto> estatFindPerDatatable(
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els estats per al tipus d'expedient per datatable (" +
				"entornId=" + expedientTipusId + ", " +
				"filtre=" + filtre + ")");

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDissenyDelegat(expedientTipusId);

		// Determina si hi ha herència
		boolean ambHerencia = HerenciaHelper.ambHerencia(expedientTipus);

		Page<Estat> page = estatRepository.findByFiltrePaginat(
				expedientTipusId,
				filtre == null || "".equals(filtre),
				filtre,
				ambHerencia,
				paginacioHelper.toSpringDataPageable(
						paginacioParams));

		PaginaDto<EstatDto> pagina = paginacioHelper.toPaginaDto(
				page,
				EstatDto.class);

		List<Long> ids = new ArrayList<Long>();
		for (EstatDto dto: pagina.getContingut()) {
			ids.add(dto.getId());
			// Consulta els estats de sortida
			List<Estat> estatsSortida = estatSortidaRepository.findEstatsSortidaByEstatId(dto.getId());
			dto.setEstatsSortida(conversioTipusHelper.convertirList(estatsSortida, EstatDto.class));
		}
		Map<Long, List<PermisDto>> permisos = permisosHelper.findPermisos(
				ids,
				Estat.class);

		for (EstatDto dto: pagina.getContingut()) {
			List<PermisDto> permisosEstat = permisos.get(dto.getId());
			dto.setPermisCount(permisosEstat != null ? permisosEstat.size() : 0);
			dto.setReglesCount(estatReglaRepository.countByEstatId(dto.getId()).intValue());
			dto.setAccionsEntradaCount(estatAccioEntradaRepository.countByEstatId(dto.getId()).intValue());
			dto.setAccionsSortidaCount(estatAccioSortidaRepository.countByEstatId(dto.getId()).intValue());
		}

		if (ambHerencia) {
			// Llista d'heretats
			Set<Long> heretatsIds = new HashSet<Long>();
			for (Estat e : page.getContent())
				if ( !expedientTipusId.equals(e.getExpedientTipus().getId()))
					heretatsIds.add(e.getId());
			// Llistat d'elements sobreescrits
			Set<String> sobreescritsCodis = new HashSet<String>();
			for (Estat e : estatRepository.findSobreescrits(
					expedientTipus.getId()
				)) {
				sobreescritsCodis.add(e.getCodi());
			}
			// Completa l'informació del dto
			for (EstatDto dto: pagina.getContingut()) {
				// Sobreescriu
				if (sobreescritsCodis.contains(dto.getCodi()))
					dto.setSobreescriu(true);
				// Heretat
				if (heretatsIds.contains(dto.getId()) && ! dto.isSobreescriu())
					dto.setHeretat(true);
			}
		}
		return pagina;
	}

	@Override
	@Transactional
	public boolean estatMoure(Long estatId, int posicio) throws NoTrobatException {
		logger.debug(
				"Moguent l'estat (" +
				"estatId=" + estatId + ", " +
				"posicio=" + posicio + ")");
		boolean ret = false;
		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}

		findAmbIdPermisDissenyar(
				estat.getExpedientTipus().getEntorn().getId(),
				estat.getExpedientTipus().getId());

		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());

		List<Estat> estats = estatRepository.findByExpedientTipusOrderByOrdreAsc(
				expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
						estat.getExpedientTipus().getId()));
		if(posicio != estats.indexOf(estat)) {
			estats.remove(estat);
			estats.add(posicio, estat);
			int i = 0;
			for (Estat e : estats) {
				e.setOrdre(i++);
				estatRepository.save(e);
			}
		}
		return ret;
	}

	@Override
	@Transactional
	public boolean estatMoureOrdre(Long estatId, int posicio, String tipusOrdre) throws NoTrobatException {
		// Possibles ordres:
		//  - auto  --> No hi ha ambiguitat, i per tant es calcularà de forma automàtica. (Es mou entre dos estats que tenen el mateix ordre)
		//  - 1-1   --> Es mou a l'inici, i agafa el mateix valor del que hi havia abans al inici
		//  - 1-2   --> Es mou a l'inici, agafa el valor 1 i es desplaça la resta d'estats
		//  - 8-9   --> Es mou al final, i agafa el valor del que estava abans al final + 1
		//  - 9-9   --> Es mou al final, i agafa el mateix valor del que hi havia abans al final
		//  - 1-1-2 --> Es moun entre dos estats que tenen ordres consecutius, i agafa el mateix valor que el primer d'ells
		//  - 1-2-2 --> Es moun entre dos estats que tenen ordres consecutius, i agafa el mateix valor que el segon d'ells
		//  - 1-2-3 --> Es moun entre dos estats que tenen ordres consecutius, agafa el mateix valor que el segon d'ells, i desplaça la resta d'estats

		logger.debug(
				"Moguent l'estat (" +
						"estatId=" + estatId + ", " +
						"posicio=" + posicio + ")");
		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}

		findAmbIdPermisDissenyar(
				estat.getExpedientTipus().getEntorn().getId(),
				estat.getExpedientTipus().getId());

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		List<Estat> estats = estatRepository.findByExpedientTipusOrderByOrdreAsc(expedientTipus);

		int posicioActual = estats.indexOf(estat);
		int ordreActual = estat.getOrdre();
		Long estatAmbMateixOrdre = estatRepository.countByExpedientTipusAndOrdre(expedientTipus, estat.getOrdre());

		if ("auto".equals(tipusOrdre)) { 			// Agafa el mateix valor que l'estat que hi havia on es mou
			estat.setOrdre(estats.get(posicio).getOrdre());
		} else if ("1-1".equals(tipusOrdre)) {		// Posicio == 0. Ordre = 1
			estat.setOrdre(1);
		} else if ("1-2".equals(tipusOrdre)) {		// Posicio == 0. Ordre = 1. Tots els estats augmenten en 1
			estatRepository.increseEstatsWithBiggerOrder(expedientTipus, 0);
			estat.setOrdre(1);
		} else if ("8-9".equals(tipusOrdre)) {		// Posicio == final. Ordre = mateix que l'estat final + 1
			estat.setOrdre(estats.get(posicio).getOrdre() + 1);
		} else if ("9-9".equals(tipusOrdre)) {		// Posicio == final. Ordre = mateix que l'estat final
			estat.setOrdre(estats.get(posicio).getOrdre());
		} else if ("1-1-2".equals(tipusOrdre)) { 	// Ordre = mateix que l'estat anterior
			int ordre = posicioActual < posicio ? estats.get(posicio).getOrdre() : estats.get(posicio - 1).getOrdre();
			estat.setOrdre(ordre);
		} else if ("1-2-2".equals(tipusOrdre)) {	// Ordre = mateix que l'estat posterior
			int ordre = posicioActual < posicio ? estats.get(posicio + 1).getOrdre() : estats.get(posicio).getOrdre();
			estat.setOrdre(ordre);
		} else if ("1-2-3".equals(tipusOrdre)) {	// Ordre = mateix que l'estat posterior. Tots els estats posteriors augmenten en 1
			int ordre = posicioActual < posicio ? estats.get(posicio + 1).getOrdre() : estats.get(posicio).getOrdre();
			estatRepository.increseEstatsWithBiggerOrder(expedientTipus, ordre - 1);
			estat.setOrdre(ordre);
		} else {
			throw new RuntimeException("Tipus d'ordre invàlid");
		}

		// Reordenam els estats que hi havia darrera el que movem
		if (estatAmbMateixOrdre.intValue() == 1)
			estatRepository.decreseEstatsWithBiggerOrder(expedientTipus, ordreActual);
		return true;
	}

	@Override
	@Transactional(readOnly = true)
	public int getEstatSeguentOrdre(Long expedientTipusId) throws NoTrobatException {
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		Integer seguentOrdre = estatRepository.getSeguentOrdre(expedientTipusId);
		return seguentOrdre == null ? 1 : seguentOrdre + 1;
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatExportacio> estatExportacio(Long expedientTipusId, boolean ambPermisos) throws NoTrobatException {
		List<EstatExportacio> estatsExportacio = new ArrayList<EstatExportacio>();

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		HerenciaHelper.ambHerencia(expedientTipus);

		// Consulta els estats
		List<Estat> estats;
		if (HerenciaHelper.ambHerencia(expedientTipus))
			estats = estatRepository.findAllAmbHerencia(expedientTipusId);
		else
			estats = estatRepository.findAll(expedientTipusId);

		for (Estat estat: estats) {
			estatsExportacio.add(getEstatExportacio(estat, ambPermisos));
		}

		return estatsExportacio;
	}


	@Override
	@Transactional(readOnly = true)
	public List<EstatDto> estatGetAvancar(long expedientId) {
		logger.debug(
				"Consultant els possibles estats per avançar l'expedient (" +
				"expedientId=" + expedientId+ ")");
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		if(expedient.getEstat() == null)
			return null;
		return this.estatSortidaFindAll(expedient.getEstat().getId());
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatDto> estatGetRetrocedir(long expedientId) {
		logger.debug(
				"Consultant els possibles estats per retrocedir l'expedient (" +
				"expedientId=" + expedientId+ ")");
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		// S'espera un string amb el següent format: 1,2,3,4,5,6
		// representant els estats anteriors
		String estatsPrevis = expedient.getEstatsPrevis();
		if(estatsPrevis == null || estatsPrevis.trim().length() == 0)
			return Collections.emptyList();

		int lastComma = estatsPrevis.lastIndexOf(",");
		String darrerEstat = estatsPrevis.substring(lastComma + 1, estatsPrevis.length());
		Long darrerEstatId = Long.parseLong(darrerEstat.trim());

		return conversioTipusHelper.convertirList(Arrays.asList(estatRepository.getReferenceById(darrerEstatId)), EstatDto.class);
	}

	private EstatExportacio getEstatExportacio(Estat estat, boolean ambPermisos) {

		// Regles
		List<EstatReglaDto> reglesDto = null;
		List<EstatRegla> regles = estatReglaRepository.findByEstatOrderByOrdreAsc(estat);
		if (regles != null && !regles.isEmpty()) {
			reglesDto = conversioTipusHelper.convertirList(regles, EstatReglaDto.class);
		}
		// Permisos
		List<PermisEstatDto> permisosDto = null;
		if (ambPermisos) {
			List<PermisDto> permisos = permisosHelper.findPermisos(estat.getId(), Estat.class);
			if (permisos != null && !permisos.isEmpty()) {
				permisosDto = conversioTipusHelper.convertirList(permisos, PermisEstatDto.class);
			}
		}

		// Accions entrada
		List<EstatAccioDto> estatAccionsEntradaDto = new ArrayList<EstatAccioDto>();
		List<EstatAccioEntrada> estatAccioEntrada = estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat);
		if (estatAccioEntrada != null && !estatAccioEntrada.isEmpty()) {
			estatAccionsEntradaDto = conversioTipusHelper.convertirList(estatAccioEntrada, EstatAccioDto.class);
		}

		// Accions sortida
		List<EstatAccioDto> estatAccionsSortidaDto = new ArrayList<EstatAccioDto>();
		List<EstatAccioSortida> estatAccioSortida = estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat);
		if (estatAccioSortida != null && !estatAccioSortida.isEmpty()) {
			estatAccionsSortidaDto = conversioTipusHelper.convertirList(estatAccioSortida, EstatAccioDto.class);
		}

		// Estats sortida
		List<EstatDto> estatsSortidaDto = new ArrayList<EstatDto>();
		List<Estat> estatsSortida = estatSortidaRepository.findEstatsSortidaByEstatId(estat.getId());
		if (estatsSortida != null && !estatsSortida.isEmpty()) {
			estatsSortidaDto = conversioTipusHelper.convertirList(estatsSortida, EstatDto.class);
		}

		return EstatExportacio.builder()
				.codi(estat.getCodi())
				.nom(estat.getNom())
				.ordre(estat.getOrdre())
				.regles(reglesDto)
				.permisos(permisosDto)
				.accionsEntrada(estatAccionsEntradaDto)
				.accionsSortida(estatAccionsSortidaDto)
				.estatsSortida(estatsSortidaDto)
				.build();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PermisDto> estatPermisFindAll(Long estatId) {
		logger.debug("Consultant permisos de l'estat (estat=" + estatId + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());

		return permisosHelper.findPermisos(
				estatId,
				Estat.class);
	}

	@Override
	@Transactional(readOnly = true)
	public PermisDto estatPermisFindById(Long estatId, Long permisId) {
		logger.debug(
				"Consultant un permis donat el seu id (" +
						"estatId=" + estatId + ", " +
						"permisId=" + permisId + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());

		List<PermisDto> permisos = permisosHelper.findPermisos(
				estatId,
				Estat.class);
		for (PermisDto permis: permisos) {
			if (permis.getId().equals(permisId)) {
				return permis;
			}
		}
		throw new NoTrobatException(PermisDto.class, permisId);
	}

	@Override
	@Transactional
	public void estatPermisUpdate(Long estatId, PermisDto permis) throws NoTrobatException, PermisDenegatException {
		logger.debug("Actualitzant permis per a l'estat (" +
						"estatId=" + estatId + ", " +
						"permis=" + permis + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		permisosHelper.updatePermis(
				estatId,
				Estat.class,
				permis);
	}

	@Override
	@Transactional
	public void estatPermisDelete(Long estatId, Long permisId) throws NoTrobatException, PermisDenegatException {
		logger.debug("Esborrant permis per a l'estat (" +
				"estatId=" + estatId + ", " +
				"permisId=" + permisId + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		permisosHelper.deletePermis(
				estatId,
				Estat.class,
				permisId);
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatReglaDto> estatReglaFindAll(Long estatId) {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		List<EstatRegla> regles = estatReglaRepository.findByEstatOrderByOrdreAsc(estat);
		return conversioTipusHelper.convertirList(regles, EstatReglaDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatReglaDto> estatReglaFindAllByExpedientTipus(Long expedientTipusId) {
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		List<EstatReglaDto> regles = new ArrayList<EstatReglaDto>();
		if (expedientTipus.getExpedientTipusPare() != null) {
			regles.addAll(conversioTipusHelper.convertirList(estatReglaRepository.findByExpedientTipusAndEstatIsNullOrderByOrdreAsc(expedientTipus.getExpedientTipusPare()), EstatReglaDto.class));
			for (EstatReglaDto regla : regles) {
				regla.setHeretat(true);
			}
		}
		regles.addAll(conversioTipusHelper.convertirList(estatReglaRepository.findByExpedientTipusAndEstatIsNullOrderByOrdreAsc(expedientTipus), EstatReglaDto.class));
		return regles;
	}



	@Override
	@Transactional(readOnly = true)
	public EstatReglaDto estatReglaFindById(Long expedientTipusId, Long reglaId) {
		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		EstatRegla regla = estatReglaRepository.findById(reglaId).orElse(null);
		if (regla == null)
			throw new NoTrobatException(EstatRegla.class, reglaId);
		EstatReglaDto estatReglaDto = conversioTipusHelper.convertir(regla, EstatReglaDto.class);
		// Revisem si la regla és heretada a partir del tipus d'expedient de la regla
		if (expedientTipus.getExpedientTipusPare() != null
				&& expedientTipus.getExpedientTipusPare() == regla.getExpedientTipus()) {
			estatReglaDto.setHeretat(true);
		}
		return estatReglaDto;
	}

	@Override
	@Transactional(readOnly = true)
	public EstatReglaDto estatReglaFindByNom(Long expedientTipusId, Long estatId, String nom) {
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		if(estatId == null) {
			EstatRegla regla = estatReglaRepository.findByTipusExpedientNomAndEstatIsNull(expedientTipusId, nom);
			return conversioTipusHelper.convertir(regla, EstatReglaDto.class);
		}
		Estat estat = estatRepository.findById(estatId).orElse(null);

		EstatRegla regla = estatReglaRepository.findByNom(estatId, nom);
		return conversioTipusHelper.convertir(regla, EstatReglaDto.class);
	}

	@Override
	@Transactional
	public EstatReglaDto estatReglaCreate(Long expedientTipusId, Long estatId, EstatReglaDto reglaDto) throws NoTrobatException, PermisDenegatException {
		Estat estat = null;
		if (estatId != null) {
			estat = estatRepository.findById(estatId).orElse(null);
		}
		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		Integer seguentOrdre = estatReglaRepository.getSeguentOrdre(estatId);
		seguentOrdre = seguentOrdre == null ? 0 : seguentOrdre + 1;
		EstatRegla regla = EstatRegla.builder()
				.nom(reglaDto.getNom())
				.ordre(seguentOrdre)
				.qui(reglaDto.getQui())
				.quiValor(reglaDto.getQuiValor())
				.que(reglaDto.getQue())
				.queValor(reglaDto.getQueValor())
				.accio(reglaDto.getAccio())
				.estat(estat)
				.expedientTipus(expedientTipus)
				.entorn(expedientTipus.getEntorn())
				.build();
		return conversioTipusHelper.convertir(estatReglaRepository.save(regla), EstatReglaDto.class);
	}

	@Override
	@Transactional
	public EstatReglaDto estatReglaUpdate(Long expedientTipusId, Long estatId, EstatReglaDto reglaDto) throws NoTrobatException, PermisDenegatException {
		Estat estat = null;
		if (estatId != null) {
			estat = estatRepository.findById(estatId).orElse(null);
		}
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		EstatRegla regla = estatReglaRepository.findById(reglaDto.getId()).orElse(null);
		if (regla == null)
			throw new NoTrobatException(EstatRegla.class, reglaDto.getId());

		regla.setNom(reglaDto.getNom());
		regla.setQui(reglaDto.getQui());
		regla.setQuiValor(reglaDto.getQuiValor());
		regla.setQue(reglaDto.getQue());
		regla.setQueValor(reglaDto.getQueValor());
		regla.setAccio(reglaDto.getAccio());
		return conversioTipusHelper.convertir(estatReglaRepository.save(regla), EstatReglaDto.class);
	}

	@Override
	@Transactional
	public void estatReglaDelete(Long expedientTipusId, Long estatId, Long reglaId) throws NoTrobatException, PermisDenegatException {
		Estat estat = null;
		if (estatId != null) {
			estat = estatRepository.findById(estatId).orElse(null);
		}
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		EstatRegla regla = estatReglaRepository.findById(reglaId).orElse(null);
		if (regla == null)
			throw new NoTrobatException(EstatRegla.class, reglaId);

		estatReglaRepository.delete(regla);
	}

	@Override
	@Transactional
	public boolean estatReglaMoure(Long reglaId, int posicio) {
		logger.debug(
				"Moguent la regla (" +
						"reglaId=" + reglaId + ", " +
						"posicio=" + posicio + ")");
		boolean ret = false;
		EstatRegla regla = estatReglaRepository.findById(reglaId).orElse(null);
		if (regla == null) {
			throw new NoTrobatException(EstatRegla.class, reglaId);
		}
		findAmbIdPermisDissenyar(
				regla.getExpedientTipus().getEntorn().getId(),
				regla.getExpedientTipus().getId());
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(regla.getExpedientTipus().getId());

		List<EstatRegla> regles;
		if (regla.getEstat() != null) {
			Estat estat = estatRepository.findById(regla.getEstat().getId()).orElse(null);
			if (estat == null) {
				throw new NoTrobatException(Estat.class, regla.getEstat().getId());
			}
			regles = estatReglaRepository.findByEstatOrderByOrdreAsc(estat);
		} else {
			regles = estatReglaRepository.findByExpedientTipusAndEstatIsNullOrderByOrdreAsc(regla.getExpedientTipus());
		}
		if(posicio != regles.indexOf(regla)) {
			regles.remove(regla);
			regles.add(posicio, regla);
			int i = 0;
			for (EstatRegla r : regles) {
				r.setOrdre(i++);
				estatReglaRepository.save(r);
			}
		}
		return ret;
	}


	@Override
	@Transactional(readOnly = true)
	public PaginaDto<EstatAccioDto> estatAccioEntradaFindPerDatatable(Long estatId, String filtre,
			PaginacioParamsDto paginacioParams) throws NoTrobatException {
		logger.debug(
				"Consultant les accions per l'estat per datatable (" +
				"estatId=" + estatId + ", " +
				"filtre=" + filtre + ")");


		return paginacioHelper.toPaginaDto(
				estatAccioEntradaRepository.findByFiltrePaginat(
						estatId,
						filtre == null || "".equals(filtre),
						filtre,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				EstatAccioDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatAccioDto> estatAccioEntradaFindAll(Long estatId) throws NoTrobatException {
		logger.debug(
				"Consultant les accions d'entrada per l'estat  (" +
				"estatId=" + estatId + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}
		return conversioTipusHelper.convertirList(
				estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat),
				EstatAccioDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public List<EstatAccioDto> estatAccioSortidaFindAll(Long estatId) throws NoTrobatException {
		logger.debug(
				"Consultant les accions de sortida per l'estat  (" +
				"estatId=" + estatId + ")");

		Estat estat = estatRepository.findById(estatId).orElse(null);
		if (estat == null) {
			throw new NoTrobatException(Estat.class, estatId);
		}
		return conversioTipusHelper.convertirList(
				estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat),
				EstatAccioDto.class);
	}


	@Override
	@Transactional
	public void estatAccionsDeleteAll(Long estatId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant totes les accions d'entrada i sortida de l'estat  (" +
				"estatId=" + estatId + ")");
		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		// Accions d'entrada
		for (EstatAccioEntrada estatAccio : estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat)) {
			estatAccioEntradaRepository.delete(estatAccio);
		}
		// Accions de sortida
		for (EstatAccioSortida estatAccio : estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat)) {
			estatAccioSortidaRepository.delete(estatAccio);
		}
	}

	@Override
	@Transactional
	public EstatAccioDto estatAccioEntradaAfegir(Long estatId, Long accioId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		Accio accio = accioRepository.findById(accioId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		Integer seguentOrdre = estatAccioEntradaRepository.getSeguentOrdre(estatId);
		seguentOrdre = seguentOrdre == null ? 0 : seguentOrdre + 1;
		EstatAccioEntrada estatAccioEntrada = EstatAccioEntrada.builder()
				.estat(estat)
				.accio(accio)
				.ordre(seguentOrdre)
				.build();
		return conversioTipusHelper.convertir(
				estatAccioEntradaRepository.save(estatAccioEntrada),
				EstatAccioDto.class);
	}

	@Override
	@Transactional
	public void estatAccioEntradaDelete(Long estatId, Long estatAccioId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		EstatAccioEntrada estatAccioEntrada = estatAccioEntradaRepository.findById(estatAccioId).orElse(null);
		if (estatAccioEntrada == null)
			throw new NoTrobatException(EstatAccioEntrada.class, estatAccioId);

		estatAccioEntradaRepository.delete(estatAccioEntrada);
		estatAccioEntradaRepository.flush();
		// Reordena els estats
		List<EstatAccioEntrada> estatAccions = estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estat);
		int i = 0;
		for (EstatAccioEntrada ea : estatAccions)
			ea.setOrdre(i++);
	}

	@Override
	@Transactional
	public boolean estatAccioEntradaMoure(
			Long estatAccioId,
			int posicio) {
		boolean ret = false;
		EstatAccioEntrada estatAccio = estatAccioEntradaRepository.findById(estatAccioId).orElse(null);
		if (estatAccio != null) {
			List<EstatAccioEntrada> estatAccions = estatAccioEntradaRepository.findByEstatOrderByOrdreAsc(estatAccio.getEstat());
			if(posicio != estatAccions.indexOf(estatAccio)) {
				estatAccions.remove(estatAccio);
				estatAccions.add(posicio, estatAccio);
				int i = 0;
				for (EstatAccioEntrada c : estatAccions) {
					c.setOrdre(i++);
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<EstatAccioDto> estatAccioSortidaFindPerDatatable(Long estatId, String filtre,
			PaginacioParamsDto paginacioParams) throws NoTrobatException {
		logger.debug(
				"Consultant les accions per l'estat per datatable (" +
				"estatId=" + estatId + ", " +
				"filtre=" + filtre + ")");


		return paginacioHelper.toPaginaDto(
				estatAccioSortidaRepository.findByFiltrePaginat(
						estatId,
						filtre == null || "".equals(filtre),
						filtre,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				EstatAccioDto.class);
	}

	@Override
	@Transactional
	public EstatAccioDto estatAccioSortidaAfegir(Long estatId, Long accioId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		Accio accio = accioRepository.findById(accioId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		Integer seguentOrdre = estatAccioSortidaRepository.getSeguentOrdre(estatId);
		seguentOrdre = seguentOrdre == null ? 0 : seguentOrdre + 1;
		EstatAccioSortida estatAccioSortida = EstatAccioSortida.builder()
				.estat(estat)
				.accio(accio)
				.ordre(seguentOrdre)
				.build();
		return conversioTipusHelper.convertir(
				estatAccioSortidaRepository.save(estatAccioSortida),
				EstatAccioDto.class);
	}

	@Override
	@Transactional
	public void estatAccioSortidaDelete(Long estatId, Long estatAccioId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(estat.getExpedientTipus().getId());
		EstatAccioSortida estatAccioSortida = estatAccioSortidaRepository.findById(estatAccioId).orElse(null);
		if (estatAccioSortida == null)
			throw new NoTrobatException(EstatAccioSortida.class, estatAccioId);

		estatAccioSortidaRepository.delete(estatAccioSortida);
		estatAccioSortidaRepository.flush();
		// Reordena els estats
		List<EstatAccioSortida> estatAccions = estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estat);
		int i = 0;
		for (EstatAccioSortida ea : estatAccions)
			ea.setOrdre(i++);
	}

	@Override
	@Transactional
	public boolean estatAccioSortidaMoure(
			Long estatAccioId,
			int posicio) {
		boolean ret = false;
		EstatAccioSortida estatAccio = estatAccioSortidaRepository.findById(estatAccioId).orElse(null);
		if (estatAccio != null) {
			List<EstatAccioSortida> estatAccions = estatAccioSortidaRepository.findByEstatOrderByOrdreAsc(estatAccio.getEstat());
			if(posicio != estatAccions.indexOf(estatAccio)) {
				estatAccions.remove(estatAccio);
				estatAccions.add(posicio, estatAccio);
				int i = 0;
				for (EstatAccioSortida c : estatAccions) {
					c.setOrdre(i++);
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional
	public void definicioProcesIncorporar(
			Long expedientTipusId,
			Long definicioProcesId,
			boolean sobreescriure,
			boolean tasques) throws ExportException {
		logger.debug(
				"Importació la informació de la definicio de proces al tipus d'expedient(" +
				"expedientTipusId=" + expedientTipusId +  ", " +
				"definicioProcesId=" + definicioProcesId +  ", " +
				"sobreescriure=" + sobreescriure +  ", " +
				"tasques=" + tasques + ")");
		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		Entorn entorn = expedientTipus.getEntorn();
		DefinicioProces definicioProces = definicioProcesRepository.findById(definicioProcesId).orElse(null);
		if (expedientTipus != null
				&& definicioProces != null) {
			// Propaga les agrupacions
			Map<String, CampAgrupacio> agrupacions = new HashMap<String, CampAgrupacio>();
			for (CampAgrupacio agrupacio : definicioProces.getAgrupacions()) {
				CampAgrupacio nova = campAgrupacioRepository.findByExpedientTipusIdAndCodi(
						expedientTipus.getId(),
						agrupacio.getCodi());
				if (nova == null || sobreescriure) {
					if (nova == null) {
						nova = new CampAgrupacio(
								expedientTipus,
								agrupacio.getCodi(),
								agrupacio.getNom(),
								agrupacio.getOrdre());
						expedientTipus.getAgrupacions().add(nova);
					} else if (sobreescriure) {
						nova.setNom(agrupacio.getNom());
						nova.setOrdre(agrupacio.getOrdre());
					}
					nova.setDescripcio(agrupacio.getDescripcio());
				}
				agrupacions.put(agrupacio.getCodi(), nova);
			}
			// Propaga les accions
			for (Accio accio: definicioProces.getAccions()) {
				Accio nova = accioRepository.findByExpedientTipusIdAndCodi(
						expedientTipus.getId(),
						accio.getCodi());
				if (nova == null || sobreescriure) {
					if (nova == null) {
						nova = new Accio(
								expedientTipus,
								accio.getCodi(),
								accio.getNom(),
								accio.getTipus());
						expedientTipus.getAccions().add(nova);
					} else if (sobreescriure) {
						nova.setNom(accio.getNom());
						nova.setTipus(accio.getTipus());
					}
					nova.setDescripcio(accio.getDescripcio());
					nova.setBpmAction(accio.getBpmAction());
					nova.setScript(accio.getScript());
					nova.setScriptRetroces(accio.getScriptRetroces());
					nova.setDefprocBpmKey(accio.getDefprocBpmKey());
					nova.setHandlerClasse(accio.getHandlerClasse());
					nova.setHandlerDades(accio.getHandlerDades());
					nova.setPublica(accio.isPublica());
					nova.setOculta(accio.isOculta());
					nova.setRols(accio.getRols());
				}
			}
			// Propaga els camps
			Map<String, Camp> camps = new HashMap<String, Camp>();
			Map<String, Camp> registres = new HashMap<String, Camp>();
			for (Camp camp: definicioProces.getCamps()) {
				Camp nou = campRepository.findByExpedientTipusAndCodi(
						expedientTipus.getId(),
						camp.getCodi(),
						false);
				if (nou == null || sobreescriure) {
					if (nou == null) {
						nou = new Camp(
								expedientTipus,
								camp.getCodi(),
								camp.getTipus(),
								camp.getEtiqueta());
						expedientTipus.getCamps().add(nou);
					} else {
						nou.setTipus(camp.getTipus());
						nou.setEtiqueta(camp.getEtiqueta());
					}
					nou.setIgnored(camp.isIgnored());
					nou.setObservacions(camp.getObservacions());
					nou.setDominiId(camp.getDominiId());
					nou.setDominiParams(camp.getDominiParams());
					nou.setDominiCampText(camp.getDominiCampText());
					nou.setDominiCampValor(camp.getDominiCampValor());
					nou.setDominiCacheText(camp.isDominiCacheText());
					nou.setMultiple(camp.isMultiple());
					nou.setOcult(camp.isOcult());
					nou.setDominiIntern(camp.getDominiIntern());
					nou.setBpmAction(camp.getBpmAction());
					if (camp.getTipus() == CampTipusDto.ACCIO && camp.getDefinicioProces() != null)
						nou.setDefprocBpmKey(camp.getDefinicioProces().getBpmKey());
					nou.setOrdre(camp.getOrdre());

					if (camp.getEnumeracio() != null && camp.getEnumeracio().getCodi() != null) {
						// Propaga la enumeració referenciada pel camp
						Enumeracio enumeracioEntorn = enumeracioRepository.findByEntornAndCodi(
								entorn,
								camp.getEnumeracio().getCodi());
						if (enumeracioEntorn != null){
							nou.setEnumeracio(enumeracioEntorn);
						} else {
							Enumeracio enumeracio = enumeracioRepository.findByEntornAndExpedientTipusAndCodi(
									entorn,
									expedientTipus,
									camp.getEnumeracio().getCodi());
							if (enumeracio != null) {
								nou.setEnumeracio(enumeracio);
							} else {
								throw new ExportException(
										messageHelper.getMessage(
												"expedient.tipus.definicioProces.llistat.definicioProces.incorporar.error.enumeracio",
												new Object[] {camp.getEnumeracio().getCodi(), camp.getCodi(), camp.getEtiqueta()}
										));
							}
						}
					}
					// Propaga les validacions del camp
					for (Validacio validacio: nou.getValidacions())
						campValidacioRepository.delete(validacio);
					nou.getValidacions().clear();
					for (Validacio validacio: camp.getValidacions()) {
						Validacio nova = new Validacio(
								nou,
								validacio.getExpressio(),
								validacio.getMissatge());
						nova.setOrdre(validacio.getOrdre());
						nou.addValidacio(nova);
					}
					if (nou.getTipus() == CampTipusDto.REGISTRE) {
						registres.put(nou.getCodi(), nou);
					}
				}
				camps.put(nou.getCodi(), nou);
				if (camp.getDomini() != null &&  !camp.getDominiIntern()) {
					// Propaga el domini referenciat pel camp
					Domini dominiEntorn = dominiRepository.findByEntornAndCodi(
							entorn,
							camp.getDomini().getCodi());
					if (dominiEntorn != null) {
						nou.setDomini(dominiEntorn);
					} else {
						Domini domini = dominiRepository.findByExpedientTipusAndCodi(
								expedientTipus,
								camp.getDomini().getCodi());
						if (domini != null) {
							nou.setDomini(domini);
						} else {
							throw new ExportException(
									messageHelper.getMessage(
											"expedient.tipus.definicioProces.llistat.definicioProces.incorporar.error.domini",
											new Object[] {camp.getDomini().getCodi(), camp.getCodi(), camp.getEtiqueta()}
									));
						}
					}
				}
				if (camp.getAgrupacio() != null)
					nou.setAgrupacio(agrupacions.get(camp.getAgrupacio().getCodi()));
				campRepository.save(nou);
			} // Fi propagació camps
			// Propaga els membres dels camps de tipus registre
			for (Camp camp: registres.values()) {
				for (CampRegistre campRegistre: camp.getRegistreMembres()) {
					campRegistre.getMembre().getRegistrePares().remove(campRegistre);
					campRegistre.setMembre(null);
					campRegistre.setRegistre(null);
					campRegistreRepository.delete(campRegistre);
				}
				camp.getRegistreMembres().clear();
			}
			campRegistreRepository.flush();
			for (Camp camp: definicioProces.getCamps()) {
				if (camp.getTipus() == CampTipusDto.REGISTRE && registres.containsKey(camp.getCodi())) {
					for (CampRegistre membre: camp.getRegistreMembres()) {
						CampRegistre campRegistre = new CampRegistre(
								camps.get(camp.getCodi()),
								camps.get(membre.getMembre().getCodi()),
								membre.getOrdre());
						campRegistre.setLlistar(membre.isLlistar());
						campRegistre.setObligatori(membre.isObligatori());
						registres.get(camp.getCodi()).getRegistreMembres().add(campRegistre);
					}
				}
			}
			// Propaga els documents
			Map<String, Document> documents = new HashMap<String, Document>();
			for (Document document: definicioProces.getDocuments()) {
				Document nou = documentRepository.findByExpedientTipusAndCodi(
						expedientTipus.getId(),
						document.getCodi(),
						false);
				if (nou == null || sobreescriure) {
					if (nou == null) {
						nou = new Document(
								expedientTipus,
								document.getCodi(),
								document.getNom());
						expedientTipus.getDocuments().add(nou);
					} else if (sobreescriure) {
						nou.setNom(document.getNom());
					}
					nou.setDescripcio(document.getDescripcio());
					nou.setArxiuNom(document.getArxiuNom());
					nou.setArxiuContingut(document.getArxiuContingut());
					nou.setPlantilla(document.isPlantilla());
					nou.setContentType(document.getContentType());
					nou.setTipusDocPortasignatures(document.getTipusDocPortasignatures());
					nou.setAdjuntarAuto(document.isAdjuntarAuto());
					nou.setGenerarNomesTasca(document.isGenerarNomesTasca());
					if (document.getCampData() != null && document.getCampData().getCodi() != null)
						nou.setCampData(camps.get(document.getCampData().getCodi()));
					nou.setConvertirExtensio(document.getConvertirExtensio());
					nou.setExtensionsPermeses(document.getExtensionsPermeses());
					nou.setIgnored(document.isIgnored());
					documents.put(nou.getCodi(), nou);
				}
			}
			// Propaga els terminis
			for (Termini termini: definicioProces.getTerminis()) {
				Termini nou = terminiRepository.findByExpedientTipusAndCodi(
						expedientTipus,
						termini.getCodi());
				if (nou == null || sobreescriure) {
					if (nou == null) {
						nou = new Termini(
								expedientTipus,
								termini.getCodi(),
								termini.getNom(),
								termini.getAnys(),
								termini.getMesos(),
								termini.getDies(),
								termini.isLaborable());
						expedientTipus.getTerminis().add(nou);
					} else if (sobreescriure) {
						nou.setNom(termini.getNom());
						nou.setAnys(termini.getAnys());
						nou.setMesos(termini.getMesos());
						nou.setDies(termini.getDies());
						nou.setLaborable(termini.isLaborable());
					}
					nou.setDescripcio(termini.getDescripcio());
					nou.setDiesPrevisAvis(termini.getDiesPrevisAvis());
					nou.setAlertaPrevia(termini.isAlertaPrevia());
					nou.setAlertaFinal(termini.isAlertaFinal());
					nou.setAlertaCompletat(termini.isAlertaCompletat());
					nou.setManual(termini.isManual());
				}
			}

			if (tasques
					&& definicioProces.getExpedientTipus() != null
					&& definicioProces.getExpedientTipus().equals(expedientTipus)) {

				// Canvia variables, documents i signatures per a que apuntin a les dades del tipus d'expedient

				for (Tasca tasca : definicioProces.getTasques() ) {
					// Relaciona les variables
					for (CampTasca campTasca : tasca.getCamps())  {
						if (campTasca.getCamp().getExpedientTipus() == null) {
							definicioProcesHelper.relacionarCampTasca(
									campTasca,
									campTasca.getCamp().getCodi(),
									true,
									expedientTipus,
									definicioProces);
						}
					}
					// Relaciona els documents
					for (DocumentTasca documentTasca : tasca.getDocuments())  {
						if (documentTasca.getDocument().getExpedientTipus() == null) {
							definicioProcesHelper.relacionarDocumentTasca(
									documentTasca,
									documentTasca.getDocument().getCodi(),
									true,
									expedientTipus,
									definicioProces);
						}
					}
					// Relaciona les firmes
					for (FirmaTasca firmaTasca : tasca.getFirmes())  {
						if (firmaTasca.getDocument().getExpedientTipus() == null) {
							definicioProcesHelper.relacionarFirmaTasca(
									firmaTasca,
									firmaTasca.getDocument().getCodi(),
									true,
									expedientTipus,
									definicioProces);
						}
					}
				}

			}
		}
	}


	@Override
	@Transactional
	public EstatDto estatSortidaAfegir(Long estatId, Long sortidaId) throws NoTrobatException, PermisDenegatException {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		Estat sortida = estatRepository.findById(sortidaId).orElse(null);
		EstatSortida estatSortida = estatSortidaRepository.findByEstatAndEstatSeguent(estat, sortida);
		if (estatSortida == null) {
			estatSortida = new EstatSortida(estat, sortida);
			estatSortidaRepository.save(estatSortida);
		}
		return conversioTipusHelper.convertir(
				sortida,
				EstatDto.class);
	}

	@Override
	@Transactional
	public void estatSortidaDelete(Long estatId, Long sortidaId) {
		Estat estat = estatRepository.findById(estatId).orElse(null);
		Estat sortida = estatRepository.findById(sortidaId).orElse(null);
		EstatSortida estatSortida = estatSortidaRepository.findByEstatAndEstatSeguent(estat, sortida);
		if (estatSortida != null) {
			estatSortidaRepository.deleteAll(Arrays.asList(estatSortida));
		}
	}

	@Override
	@Transactional (readOnly = true)
	public List<EstatDto> estatSortidaFindAll(Long estatId) {
		return conversioTipusHelper.convertirList(
				estatSortidaRepository.findEstatsSortidaByEstatId(estatId),
				EstatDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ConsultaDto consultaCreate(
			Long expedientTipusId,
			ConsultaDto consulta) throws PermisDenegatException {

		logger.debug(
				"Creant nova consulta per un tipus d'expedient (" +
				"expedientTipusId =" + expedientTipusId + ", " +
				"consulta=" + consulta + ")");
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);

		Consulta entity = new Consulta();

		entity.setCodi(consulta.getCodi());
		entity.setNom(consulta.getNom());
		entity.setDescripcio(consulta.getDescripcio());
		entity.setFormatExport(consulta.getFormatExport());
		entity.setValorsPredefinits(consulta.getValorsPredefinits());
		entity.setExportarActiu(consulta.isExportarActiu());
		entity.setOcultarActiu(consulta.isOcultarActiu());
		entity.setInformeNom(consulta.getInformeNom());
		entity.setInformeContingut(consulta.getInformeContingut());
		entity.setOrdre(consultaRepository.getNextOrdre(expedientTipusId));

		entity.setExpedientTipus(expedientTipus);
		entity.setEntorn(expedientTipus.getEntorn());

		return conversioTipusHelper.convertir(
				consultaRepository.save(entity),
				ConsultaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public ConsultaDto consultaUpdate(
			ConsultaDto consulta,
			boolean actualitzarContingut) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant la consulta del tipus d'expedient existent (" +
				"consulta.id=" + consulta.getId() + ", " +
				"consulta =" + consulta + ")");
		Consulta entity = consultaRepository.findById(consulta.getId()).orElse(null);

		entity.setCodi(consulta.getCodi());
		entity.setNom(consulta.getNom());
		entity.setDescripcio(consulta.getDescripcio());
		entity.setFormatExport(consulta.getFormatExport());
		entity.setValorsPredefinits(consulta.getValorsPredefinits());
		entity.setExportarActiu(consulta.isExportarActiu());
		entity.setOcultarActiu(consulta.isOcultarActiu());
		entity.setInformeNom(consulta.getInformeNom());
		if (actualitzarContingut)
			entity.setInformeContingut(consulta.getInformeContingut());

		return conversioTipusHelper.convertir(
				consultaRepository.save(entity),
				ConsultaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void consultaDelete(Long consultaConsultaId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la consulta del tipus d'expedient (" +
				"consultaId=" + consultaConsultaId +  ")");
		Consulta entity = consultaRepository.findById(consultaConsultaId).orElse(null);
		entity.getExpedientTipus().getConsultes().remove(entity);
		consultaRepository.delete(entity);
		consultaRepository.flush();
		reordenarConsultes(entity.getExpedientTipus().getId());
	}

	/** Funció per reasignar el valor d'ordre per a les agrupacions d'un tipus d'expedient */
	private int reordenarConsultes(Long expedientTipusId) {
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		Set<Consulta> consultes = expedientTipus.getConsultes();
		int i = 0;
		for (Consulta consulta: consultes)
			consulta.setOrdre(i++);
		return consultes.size();
	}
	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ConsultaDto consultaFindAmbId(Long id) throws NoTrobatException {
		logger.debug(
				"Consultant la consulta del tipus d'expedient amb id (" +
				"consultaId=" + id +  ")");
		Consulta consulta = consultaRepository.findById(id).orElse(null);
		if (consulta == null) {
			throw new NoTrobatException(Consulta.class, id);
		}
		return conversioTipusHelper.convertir(
				consulta,
				ConsultaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ConsultaDto consultaFindAmbCodiPerValidarRepeticio(Long expedientTipusId, String codi) throws NoTrobatException {
		logger.debug(
				"Consultant la consulta del tipus d'expedient per codi per validar repetició (" +
				"expedientTipusId=" + expedientTipusId + ", " +
				"codi = " + codi + ")");
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		return conversioTipusHelper.convertir(
				consultaRepository.findByExpedientTipusAndCodi(expedientTipus, codi),
				ConsultaDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public PaginaDto<ConsultaDto> consultaFindPerDatatable(
			Long entornId,
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant les consultes per al tipus d'expedient per datatable (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"filtre=" + filtre + ")");

		PaginaDto<ConsultaDto> pagina = paginacioHelper.toPaginaDto(
				consultaRepository.findByFiltrePaginat(
						entornId,
						expedientTipusId == null,
						expedientTipusId,
						filtre == null || "".equals(filtre),
						filtre,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				ConsultaDto.class);
		// Consulta els valors pels comptadors
		// List< Object[Long consultaId, TipusConsultaCamp tipus, Long count]>
		List<Long> paginaIds = new ArrayList<Long>();
		for (ConsultaDto c : pagina.getContingut()) {
			paginaIds.add(c.getId());
		}
		if (paginaIds.size() > 0) {
			List<Object[]> countCamps = consultaRepository.countCamps(paginaIds);
			List<Object[]> processats = new ArrayList<Object[]>();	// per esborrar la informació processada i reduir la cerca
			// Omple els comptadors de tipus de camps
			for (ConsultaDto consulta: pagina.getContingut()) {
				for (Object[] countCamp: countCamps) {
					Long campId = (Long) countCamp[0];
					if (campId.equals(consulta.getId())) {
						Long count = (Long)countCamp[2];
						ConsultaCamp.TipusConsultaCamp tipus = (ConsultaCamp.TipusConsultaCamp) countCamp[1];
						switch(tipus) {
						case FILTRE:
							consulta.setVarsFiltreCount(count.intValue());
							break;
						case INFORME:
							consulta.setVarsInformeCount(count.intValue());
							break;
						case PARAM:
							consulta.setParametresCount(count.intValue());
							break;
						default:
							break;
						}
						processats.add(countCamp);
					}
				}
				countCamps.removeAll(processats);
				processats.clear();
			}
		}
		return pagina;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ConsultaDto> consultaFindRelacionadesAmbDefinicioProces(
			Long entornId,
			Long expedientTipusId,
			String bpmKey,
			int versio) {

		return conversioTipusHelper.convertirList(
				consultaRepository.findRelacionadesAmbDefinicioProces(
						entornId,
						expedientTipusId,
					bpmKey,
						versio),
				ConsultaDto.class);
	}

	@Override
	@Transactional
	public boolean consultaMourePosicio(
			Long id,
			int posicio) {
		boolean ret = false;
		Consulta consulta = consultaRepository.findById(id).orElse(null);
		if (consulta != null) {
			List<Consulta> consultes = consultaRepository.findConsultesAmbEntornIExpedientTipusOrdenat(
					consulta.getEntorn().getId(),
					consulta.getExpedientTipus().getId());
			if(posicio != consultes.indexOf(consulta)) {
				consultes.remove(consulta);
				consultes.add(posicio, consulta);
				int i = 0;
				for (Consulta c : consultes) {
					c.setOrdre(i++);
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional
	public ConsultaCampDto consultaCampCreate(
			Long consultaId,
			ConsultaCampDto consultaCamp) throws PermisDenegatException {

		logger.debug(
				"Creant nou camp per una consulta del tipus d'expedient (" +
				"consultaId =" + consultaId + ", " +
				"consultaCamp=" + consultaCamp + ")");

		ConsultaCamp entity = new ConsultaCamp();

		entity.setCampCodi(consultaCamp.getCampCodi());
		entity.setCampDescripcio(consultaCamp.getCampDescripcio());
		entity.setConsulta(consultaRepository.findById(consultaId).orElse(null));
		entity.setTipus(ConsultaCamp.TipusConsultaCamp.valueOf(consultaCamp.getTipus().toString()));

		entity.setDefprocBpmKey(consultaCamp.getDefprocBpmKey());
		entity.setDefprocVersio(consultaCamp.getDefprocVersio());

		entity.setOrdre(consultaCampRepository.getNextOrdre(
				consultaId,
				entity.getTipus()));
		if (consultaCamp.getParamTipus() != null )
			entity.setParamTipus(ConsultaCamp.TipusParamConsultaCamp.valueOf(consultaCamp.getParamTipus().toString()));

		return conversioTipusHelper.convertir(
				consultaCampRepository.save(entity),
				ConsultaCampDto.class);
	}

	@Override
	@Transactional
	public void consultaCampDelete(Long consultaCampId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant la consultaCamp del tipus d'expedient (" +
				"consultaCampId=" + consultaCampId +  ")");

		ConsultaCamp consultaCamp = consultaCampRepository.findById(consultaCampId).orElse(null);
		consultaCampRepository.delete(consultaCamp);
		consultaCampRepository.flush();
		reordenarCampsConsulta(consultaCamp.getConsulta().getId(), consultaCamp.getTipus());
	}

	@Override
	@Transactional
	public void consultaCampCols(Long consultaCampId, String propietat, int valor) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Canviant ample de columnes de filtre de la consultaCamp del tipus d'expedient (" +
				"consultaCampId=" + consultaCampId +  ")");

		ConsultaCamp consultaCamp = consultaCampRepository.findById(consultaCampId).orElse(null);
		if ("ampleCols".equals(propietat)) {
			consultaCamp.setAmpleCols(valor);
		} else if ("buitCols".equals(propietat)) {
			consultaCamp.setBuitCols(valor);
		}

		definirAmpleBuit(consultaCamp);

		consultaCampRepository.saveAndFlush(consultaCamp);
	}

	/** Funció per reasignar el valor d'ordre dins dels camps d'una consulta de tipus registre. */
	private void reordenarCampsConsulta(
			Long consultaId,
			ConsultaCamp.TipusConsultaCamp tipus) {
		List<ConsultaCamp> consultaCamps = consultaCampRepository.findAmbConsultaIdOrdenats(
				consultaId,
				tipus);
		int i = 0;
		for (ConsultaCamp c : consultaCamps) {
			c.setOrdre(i);
			consultaCampRepository.saveAndFlush(c);
			i++;
		}
	}

	@Override
	@Transactional
	public boolean consultaCampMourePosicio(
			Long id,
			int posicio) {

		boolean ret = false;
		ConsultaCamp consultaCamp = consultaCampRepository.findById(id).orElse(null);
		if (consultaCamp != null) {
			List<ConsultaCamp> campsRegistre = consultaCampRepository.findAmbConsultaIdOrdenats(
					consultaCamp.getConsulta().getId(),
					consultaCamp.getTipus());
			int index = campsRegistre.indexOf(consultaCamp);
			if(posicio != index) {
				consultaCamp = campsRegistre.get(index);
				campsRegistre.remove(consultaCamp);
				campsRegistre.add(posicio, consultaCamp);
				int i = 0;
				for (ConsultaCamp c : campsRegistre) {
					c.setOrdre(i);
					consultaCampRepository.saveAndFlush(c);
					i++;
				}
			}
		}
		return ret;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<ConsultaCampDto> consultaCampFindPerDatatable(
			Long consultaId,
			TipusConsultaCamp tipus,
			String filtre,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els consultaCamps per un camp registre del tipus d'expedient per datatable (" +
				"entornId=" + consultaId + ", " +
				"filtre=" + filtre + ")");

		Map<String, String> mapeigPropietatsOrdenacio = new HashMap<String, String>();
		mapeigPropietatsOrdenacio.put("campTipus", "camp.tipus");
		mapeigPropietatsOrdenacio.put("campEtiqueta", "camp.etiqueta");

		PaginaDto<ConsultaCampDto> paginaConsultaCamps = paginacioHelper.toPaginaDto(
				consultaCampRepository.findByFiltrePaginat(
						consultaId,
						ConsultaCamp.TipusConsultaCamp.valueOf(tipus.toString()),
						paginacioHelper.toSpringDataPageable(
								paginacioParams,
								mapeigPropietatsOrdenacio)),
				ConsultaCampDto.class);

		// Completa el contingut de les etiquetes i els tipus
		for (ConsultaCampDto consultaCamp : paginaConsultaCamps.getContingut()) {
			if (consultaCamp.getCampCodi().startsWith(ExpedientCamps.EXPEDIENT_PREFIX)) {
				// camp de l'expedient
				consultaCamp.setCampTipus(CampTipusDto.STRING);
				consultaCamp.setCampEtiqueta(this.getEtiquetaCampExpedient(consultaCamp.getCampCodi()));
			} else {
				Consulta consulta = consultaRepository.findById(consultaId).orElse(null);
				Long expedientTipusId = consulta.getExpedientTipus() != null? consulta.getExpedientTipus().getId() : null;
				if (consultaCamp.getDefprocBpmKey() != null) {
					// camp de la definició de procés
					DefinicioProces definicioProces = definicioProcesRepository.findByBpmKeyAndVersio(
							consultaCamp.getDefprocBpmKey(),
							consultaCamp.getDefprocVersio());
					if (definicioProces != null) {
						Camp camp = campRepository.findByDefinicioProcesAndCodi(
								definicioProces,
								consultaCamp.getCampCodi());
						if (camp != null) {
							consultaCamp.setCampTipus(CampTipusDto.valueOf(camp.getTipus().toString()));
							consultaCamp.setCampEtiqueta(camp.getEtiqueta());
						}
					}
				} else {
					// camp de l'expedient
					Camp camp = campRepository.findByExpedientTipusAndCodi(
							expedientTipusId,
							consultaCamp.getCampCodi(),
							false);
					if (camp != null) {
						consultaCamp.setCampTipus(CampTipusDto.valueOf(camp.getTipus().toString()));
						consultaCamp.setCampEtiqueta(camp.getEtiqueta());
					}
				}

			}
		}
		return paginaConsultaCamps;
	}

	/** Transforma el codi del camp de l'expedient pel seu literal corresponent. */
	private String getEtiquetaCampExpedient(String campCodi) {
		String etiqueta;
		if (ExpedientCamps.EXPEDIENT_CAMP_ID.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.id");
		else if (ExpedientCamps.EXPEDIENT_CAMP_NUMERO.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.numero");
		else if (ExpedientCamps.EXPEDIENT_CAMP_TITOL.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.titol");
		else if (ExpedientCamps.EXPEDIENT_CAMP_COMENTARI.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.comentari");
		else if (ExpedientCamps.EXPEDIENT_CAMP_INICIADOR.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.indicador");
		else if (ExpedientCamps.EXPEDIENT_CAMP_RESPONSABLE.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.responsable");
		else if (ExpedientCamps.EXPEDIENT_CAMP_DATA_INICI.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.data_ini");
		else if (ExpedientCamps.EXPEDIENT_CAMP_DATA_FI.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.data_fi");
		else if (ExpedientCamps.EXPEDIENT_CAMP_NIF.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.nif");
		else if (ExpedientCamps.EXPEDIENT_CAMP_ESTAT.equals(campCodi))
			etiqueta = messageHelper.getMessage("etiqueta.exp.estat");
		else if (ExpedientCamps.EXPEDIENT_CAMP_GEOREF.equals(campCodi))
			etiqueta = messageHelper.getMessage("comuns.georeferencia.codi");
		else if (ExpedientCamps.EXPEDIENT_CAMP_GEOX.equals(campCodi))
			etiqueta = messageHelper.getMessage("comuns.georeferencia.coordenadaX");
		else if (ExpedientCamps.EXPEDIENT_CAMP_GEOY.equals(campCodi))
			etiqueta = messageHelper.getMessage("comuns.georeferencia.coordenadaY");
		else
			etiqueta = campCodi;
		return etiqueta;
	}

	@Override
	@Transactional(readOnly = true)
	public List<ConsultaCampDto> consultaCampFindCampAmbConsultaIdAndTipus(
			Long consultaId,
			TipusConsultaCamp tipus) {
		logger.debug(
				"Consultant els camps per una consulta i tipus (" +
				"consultaId=" + consultaId + ", " +
				"tipus=" + tipus + ")");
		return conversioTipusHelper.convertirList(
				consultaCampRepository.findCampsConsulta(
						consultaId,
						ConsultaCamp.TipusConsultaCamp.valueOf(tipus.toString())),
				ConsultaCampDto.class);
	}

	@Override
	@Transactional
	public ConsultaCampDto consultaCampUpdate(ConsultaCampDto consultaCamp)
						throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant el parametre de la consulta del tipus d'expedient existent (" +
				"consultaCamp.id=" + consultaCamp.getId() + ", " +
				"consultaCamp =" + consultaCamp + ")");

		ConsultaCamp entity = consultaCampRepository.findById(consultaCamp.getId()).orElse(null);

		entity.setCampCodi(consultaCamp.getCampCodi());
		entity.setCampDescripcio(consultaCamp.getCampDescripcio());
		entity.setTipus(ConsultaCamp.TipusConsultaCamp.valueOf(consultaCamp.getTipus().toString()));
		entity.setParamTipus(entity.getParamTipus());

		return conversioTipusHelper.convertir(
				consultaCampRepository.save(entity),
				ConsultaCampDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ConsultaCampDto consultaCampFindAmbTipusICodiPerValidarRepeticio(
			Long consultaId,
			TipusConsultaCamp tipus,
			String campCodi) throws NoTrobatException {
		logger.debug(
				"Consultant el camp de la consulta del tipus d'expedient per codi per validar repetició (" +
				"consultaId=" + consultaId + ", " +
				"tipus=" + tipus + ", " +
				"campCodi = " + campCodi + ")");

		return conversioTipusHelper.convertir(
				consultaCampRepository.findByConsultaAndTipusAndCampCodi(
						consultaRepository.findById(consultaId).orElse(null),
						ConsultaCamp.TipusConsultaCamp.valueOf(tipus.toString()),
						campCodi),
				ConsultaCampDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<String> mapeigFindCodiHeliumAmbTipus(
			Long expedientTipusId,
			TipusMapeig tipus) {
		logger.debug(
				"Consultant els codis helium dels mapegos segons un tipus de filtre");

		ExpedientTipus expedientTipus =
				expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
						expedientTipusId);
		List<String> codisHelium = mapeigSistraRepository.findCodiHeliumByExpedientTipusAndTipus(
				expedientTipus,
				MapeigSistra.TipusMapeig.valueOf(tipus.toString()));

		return codisHelium;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public Map<TipusMapeig, Long> mapeigCountsByTipus(Long expedientTipusId) {
		logger.debug(
				"Consultant els codis helium dels mapegos segons un tipus de filtre");

		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		List<Object[]> mapejosCount = mapeigSistraRepository.countTipus(
				expedientTipus);
		Map<TipusMapeig, Long> recomptes = new HashMap<TipusMapeig, Long>();
		MapeigSistra.TipusMapeig tipus;
		Long count;
		for (Object[] mc : mapejosCount) {
			tipus = (MapeigSistra.TipusMapeig) mc[0];
			count = (Long) mc[1];
			recomptes.put(TipusMapeig.valueOf(tipus.toString()), count);
		}
		// Assegura que el valor hi sigui en el resultat del recompte
		for (TipusMapeig t : TipusMapeig.values())
			if (! recomptes.containsKey(t))
				recomptes.put(t, 0L);

		return recomptes;
	}

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<MapeigSistraDto> mapeigFindPerDatatable(
			Long expedientTipusId,
			TipusMapeig tipus,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els mapejos per un tipus d'expedient per datatable (" +
				"expedientTipusId=" + expedientTipusId + ", " +
				"tipus=" + tipus + ")");

		return paginacioHelper.toPaginaDto(
				mapeigSistraRepository.findByFiltrePaginat(
						expedientTipusId,
						MapeigSistra.TipusMapeig.valueOf(tipus.toString()),
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				MapeigSistraDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public MapeigSistraDto mapeigCreate(
			Long expedientTipusId,
			MapeigSistraDto mapeig) throws PermisDenegatException {

		logger.debug(
				"Creant un nou mapeig per un tipus d'expedient (" +
				"expedientTipusId =" + expedientTipusId + ", " +
				"mapeig=" + mapeig + ")");

		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);

		MapeigSistra entity = new MapeigSistra();

		entity.setCodiSistra(mapeig.getCodiSistra());
		if (mapeig.getTipus() == TipusMapeig.Adjunt)
			entity.setCodiHelium(mapeig.getCodiSistra());
		else{
			entity.setCodiHelium(mapeig.getCodiHelium());
			entity.setEvitarSobreescriptura(mapeig.isEvitarSobreescriptura());
		}
		entity.setTipus(MapeigSistra.TipusMapeig.valueOf(mapeig.getTipus().toString()));
		// MapeigSistra associat a l'expedient
		entity.setExpedientTipus(expedientTipus);

		return conversioTipusHelper.convertir(
				mapeigSistraRepository.save(entity),
				MapeigSistraDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public MapeigSistraDto mapeigUpdate(MapeigSistraDto mapeig) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Modificant el mapeig del tipus d'expedient existent (" +
				"mapeig.id=" + mapeig.getId() + ", " +
				"mapeig =" + mapeig + ")");
		MapeigSistra entity = mapeigSistraRepository.findById(mapeig.getId()).orElse(null);

		entity.setCodiSistra(mapeig.getCodiSistra());
		entity.setEvitarSobreescriptura(mapeig.isEvitarSobreescriptura());
		if (mapeig.getTipus() == TipusMapeig.Adjunt)
			entity.setCodiHelium(mapeig.getCodiSistra());
		else {
			entity.setCodiHelium(mapeig.getCodiHelium());
			entity.setEvitarSobreescriptura(mapeig.isEvitarSobreescriptura());
		}

		return conversioTipusHelper.convertir(
				mapeigSistraRepository.save(entity),
				MapeigSistraDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional
	public void mapeigDelete(Long mapeigMapeigSistraId) throws NoTrobatException, PermisDenegatException {
		logger.debug(
				"Esborrant el mapeig del tipus d'expedient (" +
				"mapeigId=" + mapeigMapeigSistraId +  ")");
		MapeigSistra entity = mapeigSistraRepository.findById(mapeigMapeigSistraId).orElse(null);
		mapeigSistraRepository.delete(entity);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public MapeigSistraDto mapeigFindAmbCodiHeliumPerValidarRepeticio(
			Long expedientTipusId,
			String codiHelium) {
		logger.debug(
				"Consultant el mapeig del tipus d'expedient per codi helium per validar repetició (" +
				"expedientTipusId=" + expedientTipusId + ", " +
				"codiHelium = " + codiHelium + ")");
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		return conversioTipusHelper.convertir(
				mapeigSistraRepository.findByExpedientTipusAndCodiHelium(expedientTipus, codiHelium),
				MapeigSistraDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public MapeigSistraDto mapeigFindAmbCodiSistraPerValidarRepeticio(
			Long expedientTipusId,
			TipusMapeig tipusMapeig,
			String codiSistra) {
		logger.debug(
				"Consultant el mapeig del tipus d'expedient per codi sistra per validar repetició (" +
				"expedientTipusId=" + expedientTipusId + ", " +
				"tipusMapeig=" + tipusMapeig + ", " +
				"codiSistra = " + codiSistra + ")");
		ExpedientTipus expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		MapeigSistra.TipusMapeig tipus = tipusMapeig != null ?
				MapeigSistra.TipusMapeig.valueOf(tipusMapeig.toString())
				: null;
		return conversioTipusHelper.convertir(
				mapeigSistraRepository.findByExpedientTipusAndTipusAndCodiSistra(expedientTipus, tipus, codiSistra),
				MapeigSistraDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public List<MapeigSistraDto> mapeigFindAll(
			Long expedientTipusId) throws NoTrobatException, PermisDenegatException {
		List<MapeigSistra> mapejosSistra = mapeigSistraRepository.findAmbExpedientTipus(expedientTipusId);
		return conversioTipusHelper.convertirList(
				mapejosSistra,
				MapeigSistraDto.class);
	}

	private void definirAmpleBuit(ConsultaCamp consultaCamp) {
		int ample = consultaCamp.getAmpleCols();
		int buit = consultaCamp.getBuitCols();

		if (ample > 12)
			ample = 12;
		else if (ample <= 0)
			ample = 0;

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

		consultaCamp.setAmpleCols(ample);
		consultaCamp.setBuitCols(buit);
	}

	/**
	 * {@inheritDoc}
	 * @throws Exception
	 */
	@Override
	@Transactional(readOnly = true)
	public List<PersonaDto> personaFindAll(
			Long entornId,
			Long expedientTipusId) throws Exception {
		logger.debug(
				"Consultant persones amb permis del tipus d'expedient (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ")");

		expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
				expedientTipusId);

		// Recupera tots els codis d'usuaris a partir dels permisos
		List<PermisDto> permisos = permisosHelper.findPermisos(
				expedientTipusId,
				ExpedientTipus.class);
		Set<String> codis = new TreeSet<String>();
		String codi;
		List<ParellaCodiValor> parametres;
		for (PermisDto permis : permisos) {
			if (permis.getPrincipalTipus() == PrincipalTipusEnumDto.USUARI) {
				// usuari
				codi = permis.getPrincipalNom();
				if (!codis.contains(codi))
					codis.add(codi);
			} else {
				// rol
				parametres = new ArrayList<ParellaCodiValor>();
				parametres.add(new ParellaCodiValor("rol", permis.getPrincipalNom()));
				List<FilaResultat> files;

				files = dominiHelper.consultaDominiIntern(
						"USUARIS_PER_ROL",
						parametres);
				for (FilaResultat fila : files) {
					codi = fila.getColumnes().get(0).getValor().toString();
					if (!codis.contains(codi))
						codis.add(codi);
				}
			}
		}

		// Consulta les dades de les persones a partir dels codis d'usuari
		List<PersonaDto> persones = new ArrayList<PersonaDto>();
		for (String c : codis)
			persones.add(pluginHelper.personaFindAmbCodi(c));

		return persones;
	}

	@Override
	@Transactional
	public ExpedientTipusDto updateMetadadesNti(
			Long entornId,
			Long expedientTipusId,
			boolean actiu,
			String organo,
			String clasificacion,
			String serieDocumental,
			boolean arxiuActiu,
			boolean procedimentComu) {
		logger.debug(
				"Modificant tipus d'expedient amb les metadades (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"actiu=" + actiu + ", " +
				"organo=" + organo + ", " +
				"clasificacion=" + clasificacion + ", " +
				"serieDocumental=" + serieDocumental + ", " +
				"arxiuActiu=" + arxiuActiu + ")");
		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
				expedientTipusId);
		entity.setNtiActiu(actiu);
		entity.setNtiOrgano(!procedimentComu  ? organo : null);
		entity.setNtiClasificacion(clasificacion);
		entity.setNtiSerieDocumental(serieDocumental);
		entity.setArxiuActiu(arxiuActiu);
		entity.setProcedimentComu(procedimentComu);
		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}


	@Override
	@Transactional
	public ExpedientTipusDto updateIntegracioPinbal(
			Long entornId,
			Long expedientTipusId,
			boolean pinbalActiu,
			String pinbalNifCif) {
		logger.debug(
				"Modificant tipus d'expedient amb les dades d'integració amb Pinbal (" +
				"entornId=" + entornId + ", " +
				"expedientTipusId=" + expedientTipusId + ", " +
				"pinbalActiu=" + pinbalActiu + ", " +
				"pinbalNifCif=" + pinbalNifCif +")");
		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(
				expedientTipusId);
		entity.setPinbalActiu(pinbalActiu);
		entity.setPinbalNifCif(pinbalNifCif);
		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(entity),
				ExpedientTipusDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public Map<String, String> retrocesParametresFind(Long expedientTipusId) {
		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		return retrocesConfig.getValorsTipus(entity.getId());
	}

	@Override
	@Transactional
	public Map<String, String> retrocesParametresUpdate(
			Long expedientTipusId,
			boolean ambRetroaccio,
			boolean ambAuditoria,
			Map<String, String> valors) {
		logger.debug("Modificant els paràmetres del retrocés i l'auditoria del tipus d'expedient (" +
				"expedientTipusId=" + expedientTipusId + ", ambRetroaccio=" + ambRetroaccio +
				", ambAuditoria=" + ambAuditoria + ", valors=" + valors + ")");
		ExpedientTipus entity = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);
		if (ambRetroaccio && !ambAuditoria) {
			Map<String, String> errors = new java.util.LinkedHashMap<String, String>();
			errors.put(PARAMETRE_AMB_RETROACCIO, "auditoria");
			return errors;
		}
		Map<String, String> errors = retrocesConfig.desarTipus(entity, valors);
		if (errors.isEmpty()) {
			entity.setAmbAuditoria(ambAuditoria);
			entity.setAmbRetroaccio(ambRetroaccio);
		}
		return errors;
	}

	/**
	 * Paràmetres del retrocés i l'auditoria del tipus importat: substitueixen els del tipus de destí. Els que no són
	 * vàlids en aquesta versió (codi desconegut o valor incorrecte) s'ometen. Sense paràmetres a l'exportació
	 * (exportacions anteriors) no es toquen.
	 */
	private void importarParametresRetroces(ExpedientTipus expedientTipus, Map<String, String> perCodi) {
		if (perCodi == null) {
			return;
		}
		Map<String, String> perNom = new java.util.LinkedHashMap<String, String>();
		for (RetrocesParametreEnumDto parametre : RetrocesParametreEnumDto.values()) {
			if (parametre.isPerTipus()) {
				perNom.put(parametre.name(), perCodi.get(parametre.getCodi()));
			}
		}
		Map<String, String> errors = retrocesConfig.desarTipus(expedientTipus, perNom);
		if (!errors.isEmpty()) {
			logger.warn("Paràmetres del retrocés i l'auditoria no vàlids en importar el tipus " + expedientTipus.getCodi()
					+ ": s'ometen " + errors);
			errors.keySet().forEach(nom -> perNom.put(nom, null));
			retrocesConfig.desarTipus(expedientTipus, perNom);
		}
	}

	/** Clau de l'error de {@link #retrocesParametresUpdate} si s'activa la retroacció sense auditoria. */
	public static final String PARAMETRE_AMB_RETROACCIO = "ambRetroaccio";

	@Override
	@Transactional
	public ExpedientTipusDto updateIntegracioNotib(
			Long expedientTipusId,
			String notibEmisor,
			String notibCodiProcediment,
			boolean notibActiu) {

		logger.debug("Modificant tipus d'expedient amb dades d'integracio amb Notib (expedientTipus=" + expedientTipusId + ")");

		ExpedientTipus expedientTipus = expedientTipusHelper.getExpedientTipusComprovantPermisDisseny(expedientTipusId);

		expedientTipus.setNotibActiu(notibActiu);
		if (notibActiu) {
			expedientTipus.setNotibEmisor(notibEmisor);
			expedientTipus.setNotibCodiProcediment(notibCodiProcediment);
		}

		return conversioTipusHelper.convertir(
				expedientTipusRepository.save(expedientTipus),
				ExpedientTipusDto.class);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findPerDistribucio(String codiProcediment, String codiAssumpte) {
		logger.debug(
				"Consultant el tipus d'expedient actiu per a un codi de procediment de Distribucio (" +
				"codiProcediment = " + codiProcediment + ", " +
				"codiAssumpte = " + codiAssumpte + ")");
		ExpedientTipus expedientTipus = null;

		// Consulta els diferents tipus d'expedients aplicables el codi procediment i el codi assumpte
		List<ExpedientTipus> expedientsTipus = expedientTipusRepository.findPerDistribuir(
					codiProcediment == null ? "" : codiProcediment,
					codiAssumpte == null ? "" : codiAssumpte);

		// Si hi ha més d'un resultat retorna el primer
		if (!expedientsTipus.isEmpty())
			expedientTipus = expedientsTipus.get(0);

		return conversioTipusHelper.convertir(
				expedientTipus,
				ExpedientTipusDto.class);
	}


	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ExpedientTipusDto findPerDistribucioValidacio(String codiProcediment, String codiAssumpte) {
		logger.debug(
				"Consultant el tipus d'expedient actiu per a un codi de procediment de Distribucio per validar que no es repeteixin (" +
				"codiProcediment = " + codiProcediment + ", " +
				"codiAssumpte = " + codiAssumpte + ")");
		ExpedientTipus expedientTipus = null;

		// Consulta els diferents tipus d'expedients aplicables el codi procediment i el codi assumpte
		List<ExpedientTipus> expedientsTipus = expedientTipusRepository.findPerDistribuirValidacio(
					codiProcediment == null || codiProcediment.isEmpty(),
					codiProcediment,
					codiAssumpte == null || codiAssumpte.isEmpty(),
					codiAssumpte);

		// Revisa el llistat per veure si n'hi ha cap que coincideixi exactament amb els valors nulls o valors informats
		for (ExpedientTipus et : expedientsTipus) {
			if (et.isDistribucioActiu()
					&& StringUtils.equals(codiProcediment, et.getDistribucioCodiProcediment())
					&& StringUtils.equals(codiAssumpte, et.getDistribucioCodiAssumpte())) {
				expedientTipus = et;
				break;
			}
		}
		return conversioTipusHelper.convertir(
				expedientTipus,
				ExpedientTipusDto.class);
	}

	@Override
	@Transactional(readOnly = true)
	public List<ExpedientTipusEstadisticaDto> findEstadisticaByFiltre(
			Integer anyInicial,
			Integer anyFinal,
			Long entornId,
			Long expedientTipusId,
			Boolean anulats,
			String numero,
			String titol,
			EstatTipusDto estatTipus,
			Long estatId,
			Boolean aturat,
			Boolean comprovarPermisos) {


		Entorn entorn = entornHelper.getEntornComprovantPermisos(
				entornId,
				comprovarPermisos);
		ExpedientTipus expedientTipus = null;
		if(expedientTipusId != null) {
			expedientTipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		}
		// Comprova l'accés a l'estat
		Estat estat = null;
		if (estatId != null) {
			if (estatId > 0) {
				estat = estatRepository.findByExpedientTipusAndIdAmbHerencia(
						expedientTipus.getId(),
						estatId);
				if (estat == null) {
					logger.debug("No s'ha trobat l'estat (expedientTipusId=" + expedientTipusId + ", estatId=" + estatId + ")");
					throw new NoTrobatException(Estat.class,estatId);
				}
			} else {
				// Estat iniciat o finaltizat
				estatId = null;
			}
		}
		List<ExpedientTipusEstadisticaDto> result = expedientTipusRepository.findEstadisticaByFiltre(
											anyInicial == null,
											anyInicial,
											anyFinal == null,
											anyFinal,
											entorn,
											expedientTipus == null,
											expedientTipus,
											anulats == null,
											anulats,
											numero == null || numero.isEmpty(),
											numero,
											titol == null || titol.isEmpty(),
											titol,
											EstatTipusDto.INICIAT.equals(estatTipus),
											EstatTipusDto.FINALITZAT.equals(estatTipus),
											estatId == null,
											estatId,
											aturat == null,
											aturat);
		// Afeim els tipus d'expedients sense expedients
		result.addAll(expedientTipusRepository.findEstadisticaBySenseExpedients(entorn));
		return result;
	}

	private static final Logger logger = LoggerFactory.getLogger(ExpedientServiceImpl.class);

	@Override
	@Transactional(readOnly = true)
	public PaginaDto<ExpedientTipusDto> findTipologiesByFiltrePaginat(
			Long entornId,
			ExpedientTipusFiltreDto filtreDto,
			PaginacioParamsDto paginacioParams) {
		logger.debug(
				"Consultant els tipus d'expedient per datatable (" +
				"expedientTipusFiltreDto=" + filtreDto + ")");

		String codiTipologia = filtreDto.getCodiTipologia();
		String nomTipologia = filtreDto.getNomTipologia();
		String codiSIA = filtreDto.getCodiSIA();
		String numRegistre = filtreDto.getNumRegistre();
		String principal = filtreDto.getPrincipal();


		List<Long> expedientsTipusIds;
		if (numRegistre == null || "".equals(numRegistre)) {
			expedientsTipusIds = new ArrayList<Long>();
		} else {
			expedientsTipusIds = expedientTipusRepository.findIdsByNumeroRegistre(numRegistre);
		}
		if (expedientsTipusIds.isEmpty()) {
			expedientsTipusIds.add(0L);
		} else if (expedientsTipusIds.size() > 1000) {
			throw new ValidacioException("La cerca per número de registre ha retornat " + expedientsTipusIds.size() + ". Concreti el número de registre.");
		}
		return paginacioHelper.toPaginaDto(
				expedientTipusRepository.findByTipologia(
						entornId == null,
						entornId == null? 0L : entornId,
						codiTipologia == null || codiTipologia.isEmpty(),
						codiTipologia == null || codiTipologia.isEmpty() ? "" : codiTipologia,
						nomTipologia == null || nomTipologia.isEmpty(),
						nomTipologia == null || nomTipologia.isEmpty()? "" : nomTipologia,
						codiSIA == null || codiSIA.isEmpty(),
						codiSIA == null || codiSIA.isEmpty() ? "" : codiSIA,
						numRegistre == null || numRegistre.isEmpty(),
						principal == null || principal.isEmpty(),
						principal,
								expedientsTipusIds,
						paginacioHelper.toSpringDataPageable(
								paginacioParams)),
				ExpedientTipusDto.class);
		}

	/**
	 * {@inheritDoc}
	 */
	@Override
	@Transactional(readOnly = true)
	public ArxiuDto getManualAjuda(Long expedientTipusId) {
		logger.debug(
				"Obtenint el manual d'ajuda (" +
				"expedientTipusId=" + expedientTipusId + ")");

		ExpedientTipus expedientTipus = expedientTipusHelper
				.getExpedientTipusComprovantPermisLectura(expedientTipusId);
		ArxiuDto arxiu = null;
		if (expedientTipus.getManualAjudaNom() != null
				&&  expedientTipus.getManualAjudaContent() != null) {
			arxiu = new ArxiuDto(expedientTipus.getManualAjudaNom(), expedientTipus.getManualAjudaContent());
		}
		return arxiu;
	}

	public class ComparadorExpedientTipusNom implements Comparator<ExpedientTipus> {
	    public int compare(ExpedientTipus e1, ExpedientTipus e2) {
	        return e1.getNom().compareToIgnoreCase(e2.getNom());
	    }
	}

	public class ComparadorExpedientTipusCodi implements Comparator<ExpedientTipus> {
	    public int compare(ExpedientTipus e1, ExpedientTipus e2) {
	        return e1.getCodi().compareToIgnoreCase(e2.getCodi());
	    }
	}

	@Override
	@Transactional(readOnly = true)
	public boolean arxiuCheckSerieDocumental(
			String serieDocumental,
			String organ,
			String clasificacio) throws SistemaExternException {
		return pluginHelper.arxiuCheckSerieDocumental(serieDocumental, clasificacio, organ);
	}
}
