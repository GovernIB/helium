package es.caib.helium.persistence.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.RetrocesPunt;

/**
 * Punts de retrocés amb nom.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface RetrocesPuntRepository extends JpaRepository<RetrocesPunt, Long> {

	List<RetrocesPunt> findByExpedientIdOrderByDataAscIdAsc(Long expedientId);

	@Modifying
	@Query("delete from RetrocesPunt p where p.expedientId = :expedientId")
	int deleteByExpedientId(@Param("expedientId") Long expedientId);
}
