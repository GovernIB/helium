package es.caib.helium.persistence.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.ComandaPendent;

public interface ComandaPendentRepository extends JpaRepository<ComandaPendent, Long> {

	/** Canvis que toca enviar, per ordre d'arribada. */
	@Query("select c from ComandaPendent c where c.properIntent <= :ara order by c.id")
	List<ComandaPendent> findPendents(@Param("ara") Date ara, Pageable pageable);

	/** Esborra la fila enviada si no ha canviat mentre s'enviava. */
	@Modifying
	@Query("delete from ComandaPendent c where c.id = :id and c.versio = :versio")
	int deleteEnviat(@Param("id") Long id, @Param("versio") int versio);

	/** Anota un error d'enviament (si la fila no ha canviat mentre s'enviava). */
	@Modifying
	@Query("update ComandaPendent c set c.intents = c.intents + 1, c.properIntent = :properIntent, c.error = :error " +
			"where c.id = :id and c.versio = :versio")
	int marcarError(
			@Param("id") Long id,
			@Param("versio") int versio,
			@Param("properIntent") Date properIntent,
			@Param("error") String error);

	@Query("select count(c) from ComandaPendent c where c.intents > 0")
	long countAmbError();

}
