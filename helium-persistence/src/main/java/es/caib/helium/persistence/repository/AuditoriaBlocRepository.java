package es.caib.helium.persistence.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.AuditoriaBloc;

public interface AuditoriaBlocRepository extends JpaRepository<AuditoriaBloc, Long> {

	List<AuditoriaBloc> findByExpedientIdAndContingutTipusOrderByIdAsc(Long expedientId, String contingutTipus);

	long countByExpedientIdAndContingutTipus(Long expedientId, String contingutTipus);

	/** Blocs sense manifest arxivats abans de la data (dies tancats), per ordre. */
	@Query("from AuditoriaBloc b where b.manifestId is null and b.dataArxivat < :fins order by b.dataArxivat, b.id")
	List<AuditoriaBloc> findSenseManifestFins(@Param("fins") Date fins, Pageable pageable);

	List<AuditoriaBloc> findByManifestIdOrderByIdAsc(Long manifestId);

	/**
	 * Segments del tipus el bloc més recent dels quals es va arxivar abans de la data (retenció: el segment caduca
	 * sencer).
	 */
	@Query("select b.fitxer from AuditoriaBloc b where b.expedientTipusId = :tipusId and b.contingutTipus = :contingutTipus "
			+ "and b.fitxer is not null group by b.fitxer having max(b.dataArxivat) < :fins")
	List<String> findSegmentsCaducats(@Param("tipusId") Long tipusId, @Param("contingutTipus") String contingutTipus,
			@Param("fins") Date fins);

	List<AuditoriaBloc> findByFitxer(String fitxer);

	/** Blocs a la base de dades (sense segment) del tipus arxivats abans de la data. */
	@Query("from AuditoriaBloc b where b.expedientTipusId = :tipusId and b.contingutTipus = :contingutTipus "
			+ "and b.fitxer is null and b.dataArxivat < :fins")
	List<AuditoriaBloc> findBdCaducats(@Param("tipusId") Long tipusId, @Param("contingutTipus") String contingutTipus,
			@Param("fins") Date fins);

	/** Esborra els blocs d'operacions de l'expedient (desarxivar). */
	@Modifying
	@Query("delete from AuditoriaBloc b where b.expedientId = :expedientId and b.contingutTipus = 'OPERACIONS'")
	int deleteOperacionsByExpedientId(@Param("expedientId") Long expedientId);

	/** L'expedient s'esborra: els blocs de consultes es conserven desvinculats (com les consultes). */
	@Modifying
	@Query("update AuditoriaBloc b set b.expedientId = null where b.expedientId = :expedientId and b.contingutTipus = 'CONSULTES'")
	int desvincularConsultes(@Param("expedientId") Long expedientId);

	@Query("select count(b), coalesce(sum(b.longitud), 0), count(distinct b.fitxer), "
			+ "sum(case when b.manifestId is null then 1 else 0 end) from AuditoriaBloc b")
	List<Object[]> findEstadistiques();
}
