package es.caib.helium.persistence.repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.RetrocesOperacio;

/**
 * Informació de retrocés de les operacions dels expedients.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface RetrocesOperacioRepository extends JpaRepository<RetrocesOperacio, Long> {

	RetrocesOperacio findByAccioId(Long accioId);

	List<RetrocesOperacio> findByAccioIdIn(Collection<Long> accioIds);

	/**
	 * Operacions de l'expedient a partir d'una (inclosa), de la més recent a la més antiga. L'ordre és per data: amb
	 * diversos nodes, els ids de la seqüència no són cronològics.
	 */
	@Query("from RetrocesOperacio r where r.expedientId = :expedientId " +
			"and (r.data > :data or (r.data = :data and r.id >= :id)) order by r.data desc, r.id desc")
	List<RetrocesOperacio> findPosteriors(
			@Param("expedientId") Long expedientId,
			@Param("data") Date data,
			@Param("id") Long id);

	/** Totes les operacions de l'expedient amb informació de retrocés, de la més antiga a la més recent. */
	@Query("from RetrocesOperacio r where r.expedientId = :expedientId order by r.data asc, r.id asc")
	List<RetrocesOperacio> findByExpedientIdPerData(@Param("expedientId") Long expedientId);

	/** Operacions de l'expedient posteriors a una data que es poden retrocedir fins a elles (temporals). */
	@Query("select count(r) from RetrocesOperacio r where r.expedientId = :expedientId and r.data > :data " +
			"and r.temporal = true and r.estat in (:estats)")
	long countTemporalsPosteriors(
			@Param("expedientId") Long expedientId,
			@Param("data") Date data,
			@Param("estats") Collection<RetrocesOperacio.Estat> estats);

	/** Operacions de l'expedient fins a una data (inclosa) que tenen documents, per a la purga. */
	@Query("from RetrocesOperacio r where r.expedientId = :expedientId and r.data <= :data and r.teDocuments = true")
	List<RetrocesOperacio> findAmbDocumentsFins(@Param("expedientId") Long expedientId, @Param("data") Date data);

	/**
	 * Fitxers de les operacions que esborra {@link #deleteFins} (l'esborrat massiu no avisa l'entitat): {@code .pack}
	 * i fitxers antics sencers. Un {@code .pack} només s'ha d'esborrar si després ja no el referencia cap operació
	 * ({@link #countByFitxer}).
	 */
	@Query("select distinct r.fitxer from RetrocesOperacio r where r.expedientId = :expedientId and r.data <= :data and r.fitxer is not null")
	List<String> findFitxersFins(@Param("expedientId") Long expedientId, @Param("data") Date data);

	/** Fitxers de les operacions que esborra {@link #deleteByExpedientId} (només hi ha operacions d'aquest expedient). */
	@Query("select distinct r.fitxer from RetrocesOperacio r where r.expedientId = :expedientId and r.fitxer is not null")
	List<String> findFitxersByExpedientId(@Param("expedientId") Long expedientId);

	/** Operacions que referencien el fitxer. */
	long countByFitxer(String fitxer);

	/** [operacions, bytes] de les operacions amb les dades al sistema de fitxers (pantalla d'administració). */
	@Query("select count(r), coalesce(sum(r.mida), 0) from RetrocesOperacio r where r.fitxer is not null")
	List<Object[]> findEstadistiquesFitxers();

	/** Fitxers diferents referenciats (per comprovar que hi són). */
	@Query("select distinct r.fitxer from RetrocesOperacio r where r.fitxer is not null")
	List<String> findFitxers();

	/** [fitxer, posició] de l'operació. */
	@Query("select r.fitxer, r.posicio from RetrocesOperacio r where r.id = :id")
	List<Object[]> findFitxerById(@Param("id") Long id);

	@Modifying
	@Query("delete from RetrocesOperacio r where r.expedientId = :expedientId and r.data <= :data")
	int deleteFins(@Param("expedientId") Long expedientId, @Param("data") Date data);

	@Modifying
	@Query("delete from RetrocesOperacio r where r.expedientId = :expedientId")
	int deleteByExpedientId(@Param("expedientId") Long expedientId);

	@Query("select distinct r.expedientTipusId from RetrocesOperacio r")
	List<Long> findExpedientTipusIds();

	/** [expedientId, data màxima] de les operacions anteriors a la data, per tipus d'expedient. */
	@Query("select r.expedientId, max(r.data) from RetrocesOperacio r " +
			"where r.expedientTipusId = :expedientTipusId and r.data < :data group by r.expedientId")
	List<Object[]> findTallsPerData(@Param("expedientTipusId") Long expedientTipusId, @Param("data") Date data);

	/** [expedientId, data màxima] de les operacions dels expedients finalitzats abans de la data, per tipus. */
	@Query("select r.expedientId, max(r.data) from RetrocesOperacio r, Expedient e " +
			"where e.id = r.expedientId and r.expedientTipusId = :expedientTipusId " +
			"and e.dataFi is not null and e.dataFi < :data group by r.expedientId")
	List<Object[]> findTallsPerFinalitzacio(@Param("expedientTipusId") Long expedientTipusId, @Param("data") Date data);

	/** [expedientId, nombre d'operacions] dels expedients del tipus amb més operacions que el màxim. */
	@Query("select r.expedientId, count(r) from RetrocesOperacio r where r.expedientTipusId = :expedientTipusId " +
			"group by r.expedientId having count(r) > :maxim")
	List<Object[]> findExpedientsPerSobreQuota(@Param("expedientTipusId") Long expedientTipusId, @Param("maxim") long maxim);

	/** Dates de les operacions de l'expedient, de la més recent a la més antiga (quota per expedient). */
	@Query("select r.data from RetrocesOperacio r where r.expedientId = :expedientId order by r.data desc")
	List<Date> findDatesByExpedientIdDesc(@Param("expedientId") Long expedientId);

	/** [tipus d'expedient, operacions, bytes] per a la pantalla d'administració. */
	@Query("select r.expedientTipusId, count(r), sum(r.mida) from RetrocesOperacio r group by r.expedientTipusId")
	List<Object[]> findEstadistiquesPerTipus();
	/** Desa el BLOB i l'estat d'una operació (estat de les compensacions d'un retrocés, en una transacció pròpia). */
	@Modifying
	@Query("update RetrocesOperacio r set r.dadesBd = :dades, r.fitxer = :fitxer, r.posicio = :posicio, "
			+ "r.longitud = :longitud, r.hash = :hash, r.mida = :mida, r.estat = :estat where r.id = :id")
	int actualitzarDades(
			@Param("id") Long id,
			@Param("dades") byte[] dades,
			@Param("fitxer") String fitxer,
			@Param("posicio") Long posicio,
			@Param("longitud") Integer longitud,
			@Param("hash") String hash,
			@Param("mida") int mida,
			@Param("estat") RetrocesOperacio.Estat estat);

}
