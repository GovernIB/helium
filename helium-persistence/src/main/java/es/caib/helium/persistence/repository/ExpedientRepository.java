/**
 *
 */
package es.caib.helium.persistence.repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Estat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a un expedient que està emmagatzemat a dins la base
 * de dades.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface ExpedientRepository extends JpaRepository<Expedient, Long> {

	List<Expedient> findByIdIn(Collection<Long> id);

	Expedient findByEntornIdAndTipusIdAndNumero(
			Long entornId,
			Long tipusId,
			String numero);

	@Query(	"select e " +
			"from Expedient e " +
			"where " +
			"   e.entorn.id = :entornId " +
			"   and e.tipus.id = :tipusId " +
			"	and (:esNullTitol = true or lower(e.titol) like lower(:titol)) ")
	List<Expedient> findByEntornIdAndTipusIdAndTitol(
			@Param("entornId") Long entornId,
			@Param("tipusId") Long tipusId,
			@Param("esNullTitol") boolean esNullTitol,
			@Param("titol") String titol);

	/** Mètode per buscar els expedients d'un tipus d'expedient el número o el títol dels quals continguin el text de cerca. Serveix
	 * pel suggest d'expedients.
	 *
	 * @return
	 */
	@Query(	"select e " +
			"from Expedient e " +
			"where " +
			"   e.tipus.id = :expedientTipusId " +
			"	and ((lower(e.titol) like lower('%'||:text||'%')) " +
			"		 or (e.numero like '%'||:text||'%')) ")
	List<Expedient> findByTipusAndNumeroOrTitol(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("text") String text);

	Expedient findByEntornAndTipusAndNumero(
			Entorn entorn,
			ExpedientTipus tipus,
			String numero);

	Expedient findByEntornAndTipusAndNumeroDefault(
			Entorn entorn,
			ExpedientTipus tipus,
			String numeroDefault);

	Expedient findByEntornIdAndId(
			Long entornId,
			Long id);

	@Query(	"from Expedient e " +
			"where " +
			"    e.entorn = :entorn " +
			"and e.tipus in (:tipusPermesos) " +
			"and (:esNullExpedientTipus = true or e.tipus = :expedientTipus) " +
			"and (:esNullTitol = true or lower(e.titol) like lower('%'||:titol||'%')) " +
			"and (:esNullNumero = true or e.numero = :numero) " +
			"and (:esNullDataInici1 = true or e.dataInici >= :dataInici1) " +
			"and (:esNullDataInici2 = true or e.dataInici <= :dataInici2) " +
			"and (:nomesIniciats = false or e.dataFi is null) " +
			"and (:nomesFinalitzats = false or e.dataFi is not null) " +
			"and (:esNullEstat = true or e.estat = :estat) " +
			"and (:esNullGeoPosX = true or e.geoPosX = :geoPosX) " +
			"and (:esNullGeoPosY = true or e.geoPosY = :geoPosY) " +
			"and (:esNullGeoReferencia = true or e.geoReferencia = :geoReferencia) " +
			"and (:nomesAmbTasquesActives = false " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives1) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives2) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives3) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives4) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives5)) " +
			"and (:mostrarAnulats = true or e.anulat = false) " +
			"and (:nomesAlertes = false or e.errorDesc is not null)")
	List<Expedient> findByFiltreGeneral(
			@Param("entorn") Entorn entorn,
			@Param("tipusPermesos") Collection<ExpedientTipus> tipusPermesos,
			@Param("esNullExpedientTipus") boolean esNullExpedientTipus,
			@Param("expedientTipus") ExpedientTipus expedientTipus,
			@Param("esNullTitol") boolean esNullTitol,
			@Param("titol") String titol,
			@Param("esNullNumero") boolean esNullNumero,
			@Param("numero") String numero,
			@Param("esNullDataInici1") boolean esNullDataInici1,
			@Param("dataInici1") Date dataInici1,
			@Param("esNullDataInici2") boolean esNullDataInici2,
			@Param("dataInici2") Date dataInici2,
			@Param("nomesIniciats") boolean nomesIniciats,
			@Param("nomesFinalitzats") boolean nomesFinalitzats,
			@Param("esNullEstat") boolean esNullEstat,
			@Param("estat") Estat estat,
			@Param("esNullGeoPosX") boolean esNullGeoPosX,
			@Param("geoPosX") Double geoPosX,
			@Param("esNullGeoPosY") boolean esNullGeoPosY,
			@Param("geoPosY") Double geoPosY,
			@Param("esNullGeoReferencia") boolean esNullGeoReferencia,
			@Param("geoReferencia") String geoReferencia,
			@Param("nomesAmbTasquesActives") boolean nomesAmbTasquesActives,
			@Param("rootProcessInstanceIdsAmbTasquesActives1") Collection<String> rootProcessInstanceIdsAmbTasquesActives1,
			@Param("rootProcessInstanceIdsAmbTasquesActives2") Collection<String> rootProcessInstanceIdsAmbTasquesActives2,
			@Param("rootProcessInstanceIdsAmbTasquesActives3") Collection<String> rootProcessInstanceIdsAmbTasquesActives3,
			@Param("rootProcessInstanceIdsAmbTasquesActives4") Collection<String> rootProcessInstanceIdsAmbTasquesActives4,
			@Param("rootProcessInstanceIdsAmbTasquesActives5") Collection<String> rootProcessInstanceIdsAmbTasquesActives5,
			@Param("mostrarAnulats") boolean mostrarAnulats,
			@Param("nomesAlertes") boolean nomesAlertes);

	@Query(	"from Expedient e " +
			"where " +
			"    e.entorn = :entorn " +
			"and e.tipus in (:tipusPermesos) " +
			"and (:esNullExpedientTipus = true or e.tipus = :expedientTipus) " +
			"and (:esNullTitol = true or lower(e.titol) like lower('%'||:titol||'%')) " +
			"and (:esNullNumero = true or lower(e.numero) like lower('%'||:numero||'%')) " +
			"and (:esNullDataInici1 = true or e.dataInici >= :dataInici1) " +
			"and (:esNullDataInici2 = true or e.dataInici <= :dataInici2) " +
			"and (:nomesIniciats = false or e.dataFi is null) " +
			"and (:nomesFinalitzats = false or e.dataFi is not null) " +
			"and (:esNullEstat = true or e.estat = :estat) " +
			"and (:esNullGeoPosX = true or e.geoPosX = :geoPosX) " +
			"and (:esNullGeoPosY = true or e.geoPosY = :geoPosY) " +
			"and (:esNullGeoReferencia = true or e.geoReferencia = :geoReferencia) " +
			"and (:nomesAmbTasquesActives = false " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives1) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives2) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives3) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives4) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives5)) " +
			"and (:idsSeleccionatsEmpty = true or e.id in (:idsSeleccionats)) " +
			"and (((:mostrarAnulats = true or e.anulat = false) and :mostrarNomesAnulats = false) or (:mostrarNomesAnulats = true and e.anulat = true))" +
			"and (:nomesAlertes = false or e.errorDesc is not null) " +
			"and (:mostrarTasquesPersonals = false or 0 < (select count(et.id) from ExpedientTasca et where et.expedient = e and et.open = true and et.assignee is not null)) " +
			"and (:mostrarTasquesGrup = false or 0 < (select count(et.id) from ExpedientTasca et where et.expedient = e and et.open = true and et.assignee is null and et.groupId is not null)) " +
			"and (:nomesErrors = false or e.errorDesc is not null) " +
			"and (:nomesErrorsArxiu = false or e.errorArxiu is not null) " )
	Page<Expedient> findByFiltreGeneralPaginat(
			@Param("entorn") Entorn entorn,
			@Param("tipusPermesos") Collection<ExpedientTipus> tipusPermesos,
			@Param("esNullExpedientTipus") boolean esNullExpedientTipus,
			@Param("expedientTipus") ExpedientTipus expedientTipus,
			@Param("esNullTitol") boolean esNullTitol,
			@Param("titol") String titol,
			@Param("esNullNumero") boolean esNullNumero,
			@Param("numero") String numero,
			@Param("esNullDataInici1") boolean esNullDataInici1,
			@Param("dataInici1") Date dataInici1,
			@Param("esNullDataInici2") boolean esNullDataInici2,
			@Param("dataInici2") Date dataInici2,
			@Param("nomesIniciats") boolean nomesIniciats,
			@Param("nomesFinalitzats") boolean nomesFinalitzats,
			@Param("esNullEstat") boolean esNullEstat,
			@Param("estat") Estat estat,
			@Param("esNullGeoPosX") boolean esNullGeoPosX,
			@Param("geoPosX") Double geoPosX,
			@Param("esNullGeoPosY") boolean esNullGeoPosY,
			@Param("geoPosY") Double geoPosY,
			@Param("esNullGeoReferencia") boolean esNullGeoReferencia,
			@Param("geoReferencia") String geoReferencia,
			@Param("nomesAmbTasquesActives") boolean nomesAmbTasquesActives,
			@Param("rootProcessInstanceIdsAmbTasquesActives1") Collection<String> rootProcessInstanceIdsAmbTasquesActives1,
			@Param("rootProcessInstanceIdsAmbTasquesActives2") Collection<String> rootProcessInstanceIdsAmbTasquesActives2,
			@Param("rootProcessInstanceIdsAmbTasquesActives3") Collection<String> rootProcessInstanceIdsAmbTasquesActives3,
			@Param("rootProcessInstanceIdsAmbTasquesActives4") Collection<String> rootProcessInstanceIdsAmbTasquesActives4,
			@Param("rootProcessInstanceIdsAmbTasquesActives5") Collection<String> rootProcessInstanceIdsAmbTasquesActives5,
			@Param("mostrarAnulats") boolean mostrarAnulats,
			@Param("mostrarNomesAnulats") boolean mostrarNomesAnulats,
			@Param("mostrarTasquesPersonals") boolean mostrarTasquesPersonals,
			@Param("mostrarTasquesGrup") boolean mostrarTasquesGrup,
			@Param("nomesErrors") boolean nomesErrors,
			@Param("nomesErrorsArxiu") boolean nomesErrorsArxiu,
			@Param("nomesAlertes") boolean nomesAlertes,
			@Param("idsSeleccionatsEmpty") boolean idsSeleccionatsEmpty,
			@Param("idsSeleccionats") Set<Long> idsSeleccionats,
			Pageable pageable);

	@Query(	"SELECT e.id from Expedient e " +
			"where " +
			"    e.entorn = :entorn " +
			"and e.tipus in (:tipusPermesos) " +
			"and (:esNullExpedientTipus = true or e.tipus = :expedientTipus) " +
			"and (:esNullTitol = true or lower(e.titol) like lower('%'||:titol||'%')) " +
			"and (:esNullNumero = true or lower(e.numero) like lower('%'||:numero||'%')) " +
			"and (:esNullDataInici1 = true or e.dataInici >= :dataInici1) " +
			"and (:esNullDataInici2 = true or e.dataInici <= :dataInici2) " +
			"and (:nomesIniciats = false or e.dataFi is null) " +
			"and (:nomesFinalitzats = false or e.dataFi is not null) " +
			"and (:esNullEstat = true or e.estat = :estat) " +
			"and (:esNullGeoPosX = true or e.geoPosX = :geoPosX) " +
			"and (:esNullGeoPosY = true or e.geoPosY = :geoPosY) " +
			"and (:esNullGeoReferencia = true or e.geoReferencia = :geoReferencia) " +
			"and (:nomesAmbTasquesActives = false " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives1) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives2) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives3) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives4) " +
			"        or e.processInstanceId in (:rootProcessInstanceIdsAmbTasquesActives5)) " +
			"and (((:mostrarAnulats = true or e.anulat = false) and :mostrarNomesAnulats = false) or (:mostrarNomesAnulats = true and e.anulat = true)) ")
	List<Long> findIdsByFiltreGeneral(
			@Param("entorn") Entorn entorn,
			@Param("tipusPermesos") Collection<ExpedientTipus> tipusPermesos,
			@Param("esNullExpedientTipus") boolean esNullExpedientTipus,
			@Param("expedientTipus") ExpedientTipus expedientTipus,
			@Param("esNullTitol") boolean esNullTitol,
			@Param("titol") String titol,
			@Param("esNullNumero") boolean esNullNumero,
			@Param("numero") String numero,
			@Param("esNullDataInici1") boolean esNullDataInici1,
			@Param("dataInici1") Date dataInici1,
			@Param("esNullDataInici2") boolean esNullDataInici2,
			@Param("dataInici2") Date dataInici2,
			@Param("nomesIniciats") boolean nomesIniciats,
			@Param("nomesFinalitzats") boolean nomesFinalitzats,
			@Param("esNullEstat") boolean esNullEstat,
			@Param("estat") Estat estat,
			@Param("esNullGeoPosX") boolean esNullGeoPosX,
			@Param("geoPosX") Double geoPosX,
			@Param("esNullGeoPosY") boolean esNullGeoPosY,
			@Param("geoPosY") Double geoPosY,
			@Param("esNullGeoReferencia") boolean esNullGeoReferencia,
			@Param("geoReferencia") String geoReferencia,
			@Param("nomesAmbTasquesActives") boolean nomesAmbTasquesActives,
			@Param("rootProcessInstanceIdsAmbTasquesActives1") Collection<String> rootProcessInstanceIdsAmbTasquesActives1,
			@Param("rootProcessInstanceIdsAmbTasquesActives2") Collection<String> rootProcessInstanceIdsAmbTasquesActives2,
			@Param("rootProcessInstanceIdsAmbTasquesActives3") Collection<String> rootProcessInstanceIdsAmbTasquesActives3,
			@Param("rootProcessInstanceIdsAmbTasquesActives4") Collection<String> rootProcessInstanceIdsAmbTasquesActives4,
			@Param("rootProcessInstanceIdsAmbTasquesActives5") Collection<String> rootProcessInstanceIdsAmbTasquesActives5,
			@Param("mostrarAnulats") boolean mostrarAnulats,
			@Param("mostrarNomesAnulats") boolean mostrarNomesAnulats);

	@Query(	"select e.processInstanceId " +
			"from Expedient e " +
			"where " +
			"    e.entorn = :entorn " +
			"and e.tipus in (:tipusPermesos) " +
			"and (:esNullExpedientTipus = true or e.tipus = :expedientTipus) " +
			"and (:esNullTitol = true or lower(e.titol) like lower('%'||:titol||'%')) " +
			"and (:esNullNumero = true or lower(e.numero) like lower('%'||:numero||'%')) " +
			"and (:esNullDataInici1 = true or e.dataInici >= :dataInici1) " +
			"and (:esNullDataInici2 = true or e.dataInici <= :dataInici2) " +
			"and (:nomesIniciats = false or e.dataFi is null) " +
			"and (:nomesFinalitzats = false or e.dataFi is not null) " +
			"and (:esNullEstat = true or e.estat = :estat) " +
			"and (:esNullGeoPosX = true or e.geoPosX = :geoPosX) " +
			"and (:esNullGeoPosY = true or e.geoPosY = :geoPosY) " +
			"and (:esNullGeoReferencia = true or e.geoReferencia = :geoReferencia) " +
			"and (((:mostrarAnulats = true or e.anulat = false) and :mostrarNomesAnulats = false) or (:mostrarNomesAnulats = true and e.anulat = true)) " +
			"and (:nomesAlertes = false or e.errorDesc is not null)")
	List<String> findProcessInstanceIdsByFiltreGeneral(
			@Param("entorn") Entorn entorn,
			@Param("tipusPermesos") Collection<ExpedientTipus> tipusPermesos,
			@Param("esNullExpedientTipus") boolean esNullExpedientTipus,
			@Param("expedientTipus") ExpedientTipus expedientTipus,
			@Param("esNullTitol") boolean esNullTitol,
			@Param("titol") String titol,
			@Param("esNullNumero") boolean esNullNumero,
			@Param("numero") String numero,
			@Param("esNullDataInici1") boolean esNullDataInici1,
			@Param("dataInici1") Date dataInici1,
			@Param("esNullDataInici2") boolean esNullDataInici2,
			@Param("dataInici2") Date dataInici2,
			@Param("nomesIniciats") boolean nomesIniciats,
			@Param("nomesFinalitzats") boolean nomesFinalitzats,
			@Param("esNullEstat") boolean esNullEstat,
			@Param("estat") Estat estat,
			@Param("esNullGeoPosX") boolean esNullGeoPosX,
			@Param("geoPosX") Double geoPosX,
			@Param("esNullGeoPosY") boolean esNullGeoPosY,
			@Param("geoPosY") Double geoPosY,
			@Param("esNullGeoReferencia") boolean esNullGeoReferencia,
			@Param("geoReferencia") String geoReferencia,
			@Param("mostrarAnulats") boolean mostrarAnulats,
			@Param("mostrarNomesAnulats") boolean mostrarNomesAnulats,
			@Param("nomesAlertes") boolean nomesAlertes);

	@Query(	"select " +
			"    e " +
			"from " +
			"    Expedient e " +
			"where " +
			"    entorn.id = :entornId " +
			"and (lower(titol) like lower('%'||:text||'%') or lower(numero) like lower('%'||:text||'%')) " +
			"order by " +
			"    numero, " +
			"    titol")
	List<Expedient> findAmbEntornLikeIdentificador(
			@Param("entornId") Long entornId,
			@Param("text") String text);

	/** Consulta els tipus d'expedient per id. El conjunt ids no pot tenir
	 * més de 1000 registres per evitar l'error de BBDD de la clàusula in(...).
	 * @param ids
	 * @return
	 */
	@Query("select e from Expedient e where " +
			"        e.id in (:ids) ")
	List<Expedient> findAmbIds(
			@Param("ids") Collection<Long> ids);


	/** Consulta els diferents tipus per id. El conjunt ids no pot tenir
	 * més de 1000 registres per evitar l'error de BBDD de la clàusula in(...).
	 * @param ids
	 * @return
	 */
	@Query("select distinct e.tipus.id from Expedient e where " +
			"        e.id in (:ids) ")
	List<Long> getIdsDiferentsTipusExpedients(
			@Param("ids") Collection<Long> ids);

	@Query(	"select e.id " +
			"from Expedient e " +
			"where e.processInstanceId = :processInstanceId")
	Long findIdByProcessInstanceId(@Param("processInstanceId") String processInstanceId);

	Expedient findByProcessInstanceId(String processInstanceId);

	@Query(	"select e.tipus.id " +
			"from Expedient e " +
			"where e.processInstanceId = :processInstanceId")
	Long findExpedientTipusIdByProcessInstanceId(String processInstanceId);

	/** Mètode per buscar un expedient per a un tipus d'expedient i un número d'expedient per veure si coincideix amb cap anotació de registre.
	 *
	 * @param tipus
	 * @param numero
	 * @return
	 */
	Expedient findByTipusAndNumero(ExpedientTipus tipus, String numero);

	/** Consulta els expedients inicats a partir del codi de l'iniciador. Serveix
	 * per comprovar si s'ha iniciat algun expedient per Sistra amb el mateix número d'entrada
	 * i clau d'accés.
	 * @param iniciadorCodi En el cas de sistra és la combinació entre el número d'entrada i la clau
	 * d'accés.
	 * @return
	 */
	List<Expedient> findByIniciadorCodi(String iniciadorCodi);

	/** Mètode per comptar el número d'expedients assignats amb aquest estat. */
	@Query("select count(e) from Expedient e where e.estat = :estat")
	public long countByEstat(@Param("estat") Estat estat);

	@Query(	"select e.processInstanceId " +
			"from Expedient e " +
			"where e.id = :expedientId ")
	String getExpedientProcessInstanceId(@Param("expedientId") Long expedientId);

	/** Compta els expedients amb un tipus d'expedient concret.
	 *
	 * @param expedientTipusId
	 * @return
	 */
	@Query("select count(e) " +
			"from Expedient e " +
			"where e.tipus.id = :expedientTipusId ")
	public Long countExpedientByTipusExpedient(@Param("expedientTipusId") Long expedientTipusId);

	@Query( "select e.id from Expedient e " +
			"where e.arxiuUuid is null " +
			"and e.tipus.arxiuActiu = true " +
			"and e.tipus.ntiActiu = true " +
			"and (e.syncReintents is null OR " +
			"	  e.syncReintents < :maxReintents) ")
	public List<Long> findPendentsArxiu(@Param("maxReintents") Long maxReintents);


	/** Consulta els identificadors dels expedients per un tipus d'expedient.
	 *
	 * @param expedientTipusId
	 * @return
	 */
	@Query("select e.id " +
			"from Expedient e " +
			"where e.tipus.id = :expedientTipusId ")
	public List<Long> findIdsPerTipus(@Param("expedientTipusId") Long expedientTipusId);

	/**
	 * Expedients del tipus amb auditoria arxivada en document (format anterior als blocs) arxivada abans de la data
	 * (retenció final de l'auditoria, comptada des de l'arxivat).
	 */
	@Query("select e.id from Expedient e where e.tipus.id = :expedientTipusId and e.auditoriaDocumentId is not null " +
			"and e.auditoriaDataArxivat < :data")
	List<Long> findAmbAuditoriaArxivadaFins(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("data") java.util.Date data);

	/**
	 * Expedients del tipus finalitzats abans de la data amb l'historial del motor sense purgar i sense informació de
	 * retrocés (la purga de l'historial impediria el retrocés temporal), els més antics primer.
	 */
	@Query("select e from Expedient e where e.tipus.id = :tipusId and e.dataFi is not null and e.dataFi < :data " +
			"and e.historicPurgat is null and e.processInstanceId is not null " +
			"and not exists (select r.id from RetrocesOperacio r where r.expedientId = e.id) " +
			"order by e.dataFi, e.id")
	List<Expedient> findPendentsPurgarHistoric(
			@Param("tipusId") Long tipusId,
			@Param("data") java.util.Date data,
			org.springframework.data.domain.Pageable pageable);

}
