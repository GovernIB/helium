/**
 *
 */
package es.caib.helium.logic.intf.service;

import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import es.caib.helium.commons.dto.AuditoriaConsultaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.AuditoriaResumDto;
import es.caib.helium.commons.dto.AuditoriaFiltreDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedSet;

import es.caib.helium.commons.dto.AuditoriaAccioDto;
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
	 * Consulta els canvis d'estat d'un expedient ordenats per data.
	 *
	 * @param expedientId
	 *            Atribut id de l'expedient.
	 * @param detall
	 *            Si és cert, tots els logs de l'expedient ordenats per data. Si és fals, les operacions arrel (amb les
	 *            accions incloses i l'estat de retrocés) de la més recent a la més antiga, per calcular-ne les estades
	 *            en cada estat (tenint en compte els retrocessos i els intents fallits).
	 * @return els logs o les operacions de l'expedient.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 */
	public List<AuditoriaAccioDto> registreFindExpedientCanvisEstat(
			Long expedientId,
			boolean detall) throws NoTrobatException;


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
	 * Retorna la informació d'un registre de log de l'expedient.
	 *
	 * @param accioId
	 *            Atribut id del log d'expedient.
	 * @return la informació del log.
	 * @throws NoTrobatException
	 *             Si no s'ha trobat cap expedient amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos adequats.
	 */
	public AuditoriaAccioDto registreFindAccioById(
			Long accioId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Operacions del registre (auditoria) de l'expedient, de la més recent a la més antiga. Cada operació porta les
	 * niades ({@code fills}) i l'estat de la seva informació de retrocés.
	 *
	 * @param filtre
	 *            Filtre per usuari, categoria, origen, resultat i dates (pot ser null).
	 */
	public List<AuditoriaAccioDto> registreFindOperacions(
			Long expedientId,
			RegistreFiltreDto filtre) throws NoTrobatException, PermisDenegatException;

	/**
	 * Detall dels canvis d'una operació del registre: valor anterior i posterior de cada variable, document o camp de
	 * l'expedient que va modificar, i les accions que inclou.
	 */
	public RegistreCanvisDto registreDetallCanvis(
			Long expedientId,
			Long accioId) throws NoTrobatException, PermisDenegatException;

	/** Punts de retrocés amb nom de l'expedient, del més antic al més recent. */
	public List<es.caib.helium.commons.dto.RetrocesPuntDto> registrePuntsFind(
			Long expedientId) throws NoTrobatException, PermisDenegatException;

	/** Marca un punt de retrocés amb l'estat actual de l'expedient. */
	public es.caib.helium.commons.dto.RetrocesPuntDto registrePuntCrear(
			Long expedientId,
			String nom) throws NoTrobatException, PermisDenegatException;

	public void registrePuntEsborrar(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Operació des de la qual s'ha de fer el retrocés temporal per tornar al punt (per previsualitzar-lo i
	 * executar-lo amb els mètodes de retrocés).
	 */
	public Long registrePuntOperacioRetroces(
			Long expedientId,
			Long puntId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Compara l'estat de l'expedient entre dos moments ({@code inici}, {@code op:<accioId>}, {@code punt:<id>},
	 * {@code ara}) a partir dels deltes de les operacions que hi ha entremig.
	 */
	public es.caib.helium.commons.dto.RegistreComparacioDto registreComparar(
			Long expedientId,
			String des,
			String fins) throws NoTrobatException, PermisDenegatException;

	/**
	 * Previsualitza tornar el flux de l'expedient a una tasca ja tramitada sense modificar dades ni documents (modal
	 * Flux de la pestanya Registre). Mateixos permisos que el retrocés.
	 */
	public RetrocesPrevisualitzacioDto registrePrevisualitzarTornarFlux(
			Long expedientId,
			String taskId) throws NoTrobatException, PermisDenegatException;

	/** Torna el flux de l'expedient a una tasca ja tramitada sense modificar dades ni documents. */
	public void registreTornarFlux(
			Long expedientId,
			String taskId,
			boolean forcar) throws NoTrobatException, PermisDenegatException;

	/**
	 * Mostra el que farà un retrocés (canvis, conflictes, dades que es mantenen, moviment del procés i motius que
	 * l'impedeixen) sense fer res.
	 */
	public RetrocesPrevisualitzacioDto registrePrevisualitzarRetroces(
			Long expedientId,
			Long accioId,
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
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar) throws NoTrobatException, PermisDenegatException;

	/**
	 * Com {@link #registreRetrocedir(Long, Long, RetrocesModeEnumDto, boolean)}, amb la versió triada per a cada
	 * document de la previsualització ({@code RetrocesPrevisualitzacioDto.documents}): id del document →
	 * {@code ACTUAL} o el valor d'una de les seves opcions. Els que no hi són, amb la versió seleccionada per defecte.
	 */
	public void registreRetrocedir(
			Long expedientId,
			Long accioId,
			RetrocesModeEnumDto mode,
			boolean forcar,
			java.util.Map<Long, String> versionsDocuments) throws NoTrobatException, PermisDenegatException;

	/**
	 * Tipus d'expedient de l'entorn sobre els quals l'usuari pot consultar l'auditoria transversal: tots si és
	 * administrador de l'entorn, o els que administra.
	 */
	public List<ExpedientTipusDto> auditoriaFindTipusPermesos(Long entornId);

	/**
	 * Consulta transversal de l'auditoria (files de la taula) dels tipus d'expedient que l'usuari pot consultar.
	 *
	 * @throws PermisDenegatException si l'usuari no administra l'entorn ni cap tipus d'expedient.
	 */
	public PaginaDto<AuditoriaAccioDto> auditoriaFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException;

	/** Índex resum de l'auditoria arxivada (expedients finalitzats) amb el mateix filtre. */
	public PaginaDto<AuditoriaResumDto> auditoriaResumFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException;

	/**
	 * Registre de consultes transversal (expedients dels tipus que l'usuari pot consultar), amb el filtre d'usuari,
	 * número i dates.
	 */
	public PaginaDto<AuditoriaConsultaDto> auditoriaConsultesFind(
			Long entornId,
			AuditoriaFiltreDto filtre,
			PaginacioParamsDto paginacioParams) throws PermisDenegatException;

	/**
	 * Detall arxivat d'una fila "Resum del dia" de les consultes d'un expedient (mateix permís que
	 * {@link #registreConsultesFind}).
	 */
	public java.util.List<AuditoriaConsultaDto> registreConsultesArxivades(
			Long expedientId,
			Long consultaId) throws NoTrobatException, PermisDenegatException;

	/** Detall arxivat d'una fila "Resum del dia" de la consulta transversal (tipus que l'usuari pot auditar). */
	public java.util.List<AuditoriaConsultaDto> auditoriaConsultesArxivades(
			Long entornId,
			Long consultaId) throws NoTrobatException, PermisDenegatException;

	/** Consultes registrades d'un expedient (cal permís de consulta del registre o d'administració). */
	public PaginaDto<AuditoriaConsultaDto> registreConsultesFind(
			Long expedientId,
			PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException;

	/**
	 * Flux de l'expedient (modal "Flux" de la pestanya Registre): les instàncies de procés (principal i subprocessos)
	 * amb el diagrama de la seva definició i el recorregut que hi ha fet el motor, inclosos els nodes en curs.
	 * Només per als expedients per flux (els per estats no tenen procés al motor: retorna una llista buida). Cal
	 * permís de consulta del registre o d'administració.
	 */
	public es.caib.helium.commons.dto.FluxExpedientDto registreFlux(
			Long expedientId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Verifica ara la integritat (segells encadenats) de l'auditoria d'un expedient, incloses les files arxivades,
	 * i en desa el resultat. Cal permís d'administració de l'expedient.
	 */
	public AuditoriaVerificacioDto registreVerificarIntegritat(
			Long expedientId) throws NoTrobatException, PermisDenegatException;

}
