package es.caib.helium.persistence.repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.persistence.entity.AuditoriaConsulta;

/**
 * Registre de consultes dels expedients.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface AuditoriaConsultaRepository extends JpaRepository<AuditoriaConsulta, Long> {

	/** Consultes d'un expedient (pestanya Registre). */
	@Query("from AuditoriaConsulta c where c.expedientId = :expedientId " +
			"and (:usuari is null or lower(c.usuari) like lower(:usuari)) " +
			"and (:element is null or c.element = :element) " +
			"and (:dataInici is null or c.data >= :dataInici) " +
			"and (:dataFi is null or c.data < :dataFi)")
	Page<AuditoriaConsulta> findPerExpedient(
			@Param("expedientId") Long expedientId,
			@Param("usuari") String usuari,
			@Param("element") AuditoriaConsultaElementEnumDto element,
			@Param("dataInici") Date dataInici,
			@Param("dataFi") Date dataFi,
			Pageable pageable);

	/** Consulta transversal (pantalla d'auditoria). */
	@Query("from AuditoriaConsulta c where c.entornId = :entornId " +
			"and (:totsTipus = true or c.expedientTipusId in (:tipusIds)) " +
			"and (:usuari is null or lower(c.usuari) like lower(:usuari)) " +
			"and (:numero is null or lower(c.expedientNumero) like lower(:numero)) " +
			"and (:dataInici is null or c.data >= :dataInici) " +
			"and (:dataFi is null or c.data < :dataFi)")
	Page<AuditoriaConsulta> findPerFiltre(
			@Param("entornId") Long entornId,
			@Param("totsTipus") boolean totsTipus,
			@Param("tipusIds") Collection<Long> tipusIds,
			@Param("usuari") String usuari,
			@Param("numero") String numero,
			@Param("dataInici") Date dataInici,
			@Param("dataFi") Date dataFi,
			Pageable pageable);

	/** L'expedient s'esborra: les consultes es conserven desvinculades. */
	@Modifying
	@Query("update AuditoriaConsulta c set c.expedientId = null where c.expedientId = :expedientId")
	int desvincularExpedient(@Param("expedientId") Long expedientId);

	/** Expedients del tipus amb consultes de detall anteriors a la data (per resumir-les). */
	@Query("select distinct c.expedientId from AuditoriaConsulta c where c.expedientTipusId = :expedientTipusId "
			+ "and c.expedientId is not null and c.data < :data and c.consultes is null")
	List<Long> findExpedientsAmbDetallFins(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("data") Date data,
			Pageable pageable);

	/** Consultes de detall de l'expedient anteriors a la data, per data. */
	@Query("from AuditoriaConsulta c where c.expedientId = :expedientId and c.data < :data and c.consultes is null "
			+ "order by c.data, c.id")
	List<AuditoriaConsulta> findDetallFins(@Param("expedientId") Long expedientId, @Param("data") Date data);

	/** Retenció: esborra les consultes del tipus (o sense tipus) anteriors a la data. */
	@Modifying
	@Query("delete from AuditoriaConsulta c where c.data < :data " +
			"and ((:senseTipus = true and c.expedientTipusId is null) or c.expedientTipusId = :expedientTipusId)")
	int purgarFins(
			@Param("data") Date data,
			@Param("senseTipus") boolean senseTipus,
			@Param("expedientTipusId") Long expedientTipusId);
}
