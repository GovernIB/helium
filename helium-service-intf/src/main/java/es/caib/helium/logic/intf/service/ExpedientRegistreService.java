/**
 *
 */
package es.caib.helium.logic.intf.service;

import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedSet;

import es.caib.helium.commons.dto.ExpedientLogDto;
import es.caib.helium.commons.dto.ExpedientTascaDto;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;


/**
 * Servei encarregat de gestionar el registre d'accions realitzades
 * a damunt un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface ExpedientRegistreService {

	/**
	 * Consulta els logs d'un expedient ordenats per data.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param detall
	 *            Indica si s'ha de retornar la informació detallada o no.
	 * @return els logs de l'expedient organitzats per instància de procés.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public SortedSet<Entry<InstanciaProcesDto, List<ExpedientLogDto>>> registreFindLogsOrdenatsPerData(
			Long expedientId,
			boolean detall) throws NoTrobatException, PermisDenegatException;

	/**
	 * Consulta els canvis d'estat d'un expedient ordenats per data.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param detall
	 *            Indica si retornar a més dels canvis d'estat el detall dels altres logs.
	 * @return els logs de l'expedient pels canvis d'estat.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 */
	public List<ExpedientLogDto> registreFindExpedientCanvisEstat(
			Long expedientId,
			boolean detall) throws NoTrobatException;
	/**
	 * Obté les tasques associades als logs de l'expedient.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @return el llistat de tasques.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public Map<String, ExpedientTascaDto> registreFindTasquesPerLogExpedient(
			Long expedientId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Fa un retrocés de l'expedient de totes les modificacions fetes a partir
	 * del log especificat.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param logId
	 *            Atribut id del log d'expedient.
	 * @param retrocedirPerTasques
	 *            Indica si el retrocés es per tasques.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public void registreRetrocedir(
			Long expedientId,
			Long logId,
			boolean retrocedirPerTasques) throws NoTrobatException, PermisDenegatException;

	/**
	 * Elimina tots els logs associats a un expedient.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public void registreBuidarLog(
			Long expedientId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retorna els logs associats a una tasca de l'expedient.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param logId
	 *            Atribut id del log d'expedient.
	 * @return la llista de logs.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public List<ExpedientLogDto> registreFindLogsTascaOrdenatsPerData(
			Long expedientId,
			String targetId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Obté els logs associats a una acció de retrocés ordenats per data.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param logId
	 *            Atribut id del log d'expedient.
	 * @return la llista de logs.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public List<ExpedientLogDto> registreFindLogsRetroceditsOrdenatsPerData(
			Long expedientId,
			Long logId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retorna la informació d'un registre de log de l'expedient.
	 *
	 * @param logId
	 *            Atribut id del log d'expedient.
	 * @return la informació del log.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public ExpedientLogDto registreFindLogById(
			Long logId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Operacions del registre (auditoria) de l'expedient, de la més recent a la més antiga. Cada operació porta les
	 * niades ({@code fills}) i l'estat de la seva informació de retrocés.
	 *
	 * @param filtre
	 *            Filtre per usuari, categoria, origen, resultat i dates (pot ser null).
	 */
	public List<ExpedientLogDto> registreFindOperacions(
			Long expedientId,
			RegistreFiltreDto filtre) throws NoTrobatException, PermisDenegatException;

	/**
	 * Detall dels canvis d'una operació del registre: valor anterior i posterior de cada variable, document o camp de
	 * l'expedient que va modificar, i les accions que inclou.
	 */
	public RegistreCanvisDto registreDetallCanvis(
			Long expedientId,
			Long logId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Mostra el que farà un retrocés (canvis, conflictes, dades que es mantenen, moviment del procés i motius que
	 * l'impedeixen) sense fer res.
	 */
	public RetrocesPrevisualitzacioDto registrePrevisualitzarRetroces(
			Long expedientId,
			Long logId,
			RetrocesModeEnumDto mode) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retrocedeix una operació (selectiu), fins a una operació (temporal) o refà un retrocés.
	 *
	 * @param forcar
	 *            Sobreescriu els valors en conflicte i, amb permís d'administració, travessa les operacions
	 *            bloquejants.
	 */
	public void registreRetrocedir(
			Long expedientId,
			Long logId,
			RetrocesModeEnumDto mode,
			boolean forcar) throws NoTrobatException, PermisDenegatException;

}
