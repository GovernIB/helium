package es.caib.helium.persistence.repository;

import java.util.Collection;
import java.util.Date;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.AuditoriaResum;

/**
 * Índex resum de l'auditoria arxivada.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface AuditoriaResumRepository extends JpaRepository<AuditoriaResum, Long> {

	@Modifying
	@Query("delete from AuditoriaResum r where r.expedientId = :expedientId")
	int deleteByExpedientId(@Param("expedientId") Long expedientId);

	/** Cerca transversal sobre els expedients arxivats (mateixos criteris que la consulta d'auditoria). */
	@Query("from AuditoriaResum r where " +
			"r.entornId = :entornId " +
			"and (:totsTipus = true or r.expedientTipusId in (:tipusIds)) " +
			"and (:usuari is null or lower(r.usuari) like lower(:usuari)) " +
			"and (:numero is null or lower(r.expedientNumero) like lower(:numero)) " +
			"and (:dataInici is null or r.darreraData >= :dataInici) " +
			"and (:dataFi is null or r.primeraData < :dataFi)")
	Page<AuditoriaResum> findPerFiltre(
			@Param("entornId") Long entornId,
			@Param("totsTipus") boolean totsTipus,
			@Param("tipusIds") Collection<Long> tipusIds,
			@Param("usuari") String usuari,
			@Param("numero") String numero,
			@Param("dataInici") Date dataInici,
			@Param("dataFi") Date dataFi,
			Pageable pageable);

}
