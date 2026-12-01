/**
 *
 */
package es.caib.helium.ejb;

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

import es.caib.helium.commons.dto.ExpedientLogDto;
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
	public SortedSet<Entry<InstanciaProcesDto, List<ExpedientLogDto>>> registreFindLogsOrdenatsPerData(
			Long expedientId,
			boolean detall) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindLogsOrdenatsPerData(
				expedientId,
				detall);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<ExpedientLogDto> registreFindExpedientCanvisEstat(
			Long expedientId,
			boolean detall) throws NoTrobatException {
		return delegateService.registreFindExpedientCanvisEstat(expedientId, detall);
	}


	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public Map<String, ExpedientTascaDto> registreFindTasquesPerLogExpedient(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindTasquesPerLogExpedient(
				expedientId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreRetrocedir(
			Long expedientId,
			Long logId,
			boolean retrocedirPerTasques) throws NoTrobatException, PermisDenegatException {
		delegateService.registreRetrocedir(
				expedientId,
				logId,
				retrocedirPerTasques);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreBuidarLog(
			Long expedientId) throws NoTrobatException, PermisDenegatException {
		delegateService.registreBuidarLog(expedientId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<ExpedientLogDto> registreFindLogsTascaOrdenatsPerData(
			Long expedientId,
			String targetId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindLogsTascaOrdenatsPerData(
				expedientId,
				targetId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<ExpedientLogDto> registreFindLogsRetroceditsOrdenatsPerData(
			Long expedientId,
			Long logId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindLogsRetroceditsOrdenatsPerData(
				expedientId,
				logId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public ExpedientLogDto registreFindLogById(
			Long logId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindLogById(logId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public List<ExpedientLogDto> registreFindOperacions(
			Long expedientId,
			RegistreFiltreDto filtre) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreFindOperacions(expedientId, filtre);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public RegistreCanvisDto registreDetallCanvis(
			Long expedientId,
			Long logId) throws NoTrobatException, PermisDenegatException {
		return delegateService.registreDetallCanvis(expedientId, logId);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public RetrocesPrevisualitzacioDto registrePrevisualitzarRetroces(
			Long expedientId,
			Long logId,
			RetrocesModeEnumDto mode) throws NoTrobatException, PermisDenegatException {
		return delegateService.registrePrevisualitzarRetroces(expedientId, logId, mode);
	}

	@Override
	@RolesAllowed({"HEL_ADMIN", "HEL_USER", "TOTHOM", "tothom"})
	public void registreRetrocedir(
			Long expedientId,
			Long logId,
			RetrocesModeEnumDto mode,
			boolean forcar) throws NoTrobatException, PermisDenegatException {
		delegateService.registreRetrocedir(expedientId, logId, mode, forcar);
	}

}
