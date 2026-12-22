/**
 *
 */
package es.caib.helium.ejb;

import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import es.caib.helium.commons.dto.AuditoriaConsultaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.AuditoriaResumDto;
import es.caib.helium.commons.dto.AuditoriaFiltreDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedSet;

import javax.annotation.security.RolesAllowed;
import javax.ejb.Stateless;

import es.caib.helium.ejb.base.AbstractServiceEjb;
import lombok.experimental.Delegate;

import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.ExpedientTascaDto;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.logic.intf.service.ExpedientRegistreService;

/**
 * EJB que implementa la interfície del servei ExpedientRegistreService.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Stateless
public class ExpedientRegistreServiceBean extends AbstractServiceEjb<ExpedientRegistreService> implements ExpedientRegistreService {

	@Delegate
	ExpedientRegistreService delegateService;

	protected void setDelegateService(ExpedientRegistreService delegateService) {
		this.delegateService = delegateService;
	}


	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<AuditoriaAccioDto> registreFindExpedientCanvisEstat(
			Long expedientId,
			boolean detall) throws NoTrobatException {
		return delegateService.registreFindExpedientCanvisEstat(expedientId, detall);
	}




	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreBuidarLog(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		delegateService.registreBuidarLog(expedientId);
	}



	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public AuditoriaAccioDto registreFindAccioById(
			Long accioId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindAccioById(accioId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<AuditoriaAccioDto> registreFindOperacions(
			Long expedientId,
			RegistreFiltreDto filtre) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindOperacions(expedientId, filtre);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public RegistreCanvisDto registreDetallCanvis(
			Long expedientId,
			Long accioId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreDetallCanvis(expedientId, accioId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<es.caib.helium.commons.dto.RetrocesPuntDto> registrePuntsFind(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePuntsFind(expedientId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public es.caib.helium.commons.dto.RetrocesPuntDto registrePuntCrear(
			Long expedientId,
			String nom) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePuntCrear(expedientId, nom);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registrePuntEsborrar(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException {
		delegateService.registrePuntEsborrar(expedientId, puntId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public Long registrePuntOperacioRetroces(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePuntOperacioRetroces(expedientId, puntId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public es.caib.helium.commons.dto.RegistreComparacioDto registreComparar(
			Long expedientId,
			String des,
			String fins) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreComparar(expedientId, des, fins);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public RetrocesPrevisualitzacioDto registrePrevisualitzarTornarFlux(
			Long expedientId,
			String taskId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePrevisualitzarTornarFlux(expedientId, taskId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreTornarFlux(
			Long expedientId,
			String taskId,
			boolean forcar) throws NoTrobatException, PermisDenegatException {
		delegateService.registreTornarFlux(expedientId, taskId, forcar);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public RetrocesPrevisualitzacioDto registrePrevisualitzarRetroces(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePrevisualitzarRetroces(expedientId, accioId, mode);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreRetrocedir(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar) throws NoTrobatException, PermisDenegatException {
		delegateService.registreRetrocedir(expedientId, accioId, mode, forcar);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreRetrocedir(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar,
			java.util.Map<Long, String> versionsDocuments) throws NoTrobatException, PermisDenegatException {
		delegateService.registreRetrocedir(expedientId, accioId, mode, forcar, versionsDocuments);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<ExpedientTipusDto> auditoriaFindTipusPermesos(Long entornId) {
		return delegateService.auditoriaFindTipusPermesos(entornId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public PaginaDto<AuditoriaAccioDto> auditoriaFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		return delegateService.auditoriaFind(entornId, filtre, paginacioParams);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public PaginaDto<AuditoriaResumDto> auditoriaResumFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		return delegateService.auditoriaResumFind(entornId, filtre, paginacioParams);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public PaginaDto<AuditoriaConsultaDto> auditoriaConsultesFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException {
		return delegateService.auditoriaConsultesFind(entornId, filtre, paginacioParams);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public PaginaDto<AuditoriaConsultaDto> registreConsultesFind(
			Long expedientId,
			PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreConsultesFind(expedientId, paginacioParams);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public es.caib.helium.commons.dto.FluxExpedientDto registreFlux(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFlux(expedientId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public AuditoriaVerificacioDto registreVerificarIntegritat(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreVerificarIntegritat(expedientId);
	}


	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public java.util.List<AuditoriaConsultaDto> registreConsultesArxivades(Long expedientId, Long consultaId) {
		return delegateService.registreConsultesArxivades(expedientId, consultaId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public java.util.List<AuditoriaConsultaDto> auditoriaConsultesArxivades(Long entornId, Long consultaId) {
		return delegateService.auditoriaConsultesArxivades(entornId, consultaId);
	}

}
