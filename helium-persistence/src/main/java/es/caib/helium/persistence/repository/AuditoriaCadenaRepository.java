package es.caib.helium.persistence.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.AuditoriaCadena;

/**
 * Estat de les cadenes de segells de l'auditoria.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface AuditoriaCadenaRepository extends JpaRepository<AuditoriaCadena, String> {

	/**
	 * Cadenes per verificar: primer les que tenen files segellades després de la darrera verificació (o no s'han
	 * verificat mai) i després les verificades abans de la data (reverificació periòdica de tota l'auditoria).
	 */
	@Query("select c.cadena from AuditoriaCadena c where c.verificatData is null or c.verificatData < c.dataSegell " +
			"or c.verificatData < :reverificar order by c.verificatData asc nulls first, c.cadena asc")
	List<String> findPerVerificar(@Param("reverificar") Date reverificar, Pageable pageable);

	/** Totes les cadenes, per ordre (verificació a demanda de totes). */
	@Query("select c.cadena from AuditoriaCadena c where c.cadena > :darrera order by c.cadena")
	List<String> findCadenesDesDe(@Param("darrera") String darrera, Pageable pageable);

	@Query("select count(c) from AuditoriaCadena c where c.verificatOk = false")
	long countAmbErrors();

	@Query("from AuditoriaCadena c where c.verificatOk = false order by c.verificatData desc")
	List<AuditoriaCadena> findAmbErrors(Pageable pageable);

	@Query("select count(c) from AuditoriaCadena c")
	long countCadenes();

	@Query("select count(c) from AuditoriaCadena c where c.verificatData is null or c.verificatData < c.dataSegell")
	long countPendentsVerificar();

	/**
	 * Abans de la retenció final: anota a cada cadena l'ordre més alt de les files que s'esborraran, perquè la
	 * verificació accepti que hi falten.
	 */
	@Modifying
	@Query("update AuditoriaCadena c set c.ordrePurgat = (select max(l.segellOrdre) from AuditoriaAccio l " +
			"    where l.cadena = c.cadena and l.data < :data and l.segellOrdre > c.ordrePurgat " +
			"    and ((:senseTipus = true and l.expedientTipusId is null) or l.expedientTipusId = :expedientTipusId)) " +
			"where exists (select l2.id from AuditoriaAccio l2 where l2.cadena = c.cadena and l2.data < :data " +
			"    and l2.segellOrdre > c.ordrePurgat " +
			"    and ((:senseTipus = true and l2.expedientTipusId is null) or l2.expedientTipusId = :expedientTipusId))")
	int marcarPurgat(
			@Param("data") Date data,
			@Param("senseTipus") boolean senseTipus,
			@Param("expedientTipusId") Long expedientTipusId);
}
