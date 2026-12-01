/**
 * 
 */
package es.caib.helium.persistence.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.ExpedientLog;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a un estat que està emmagatzemat a dins la base de
 * dades.
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface ExpedientLoggerRepository extends JpaRepository<ExpedientLog, Long> {
	@Query("select r from ExpedientLog r where r.expedient.id=:expedientId order by r.data")
	List<ExpedientLog> findAmbExpedientIdOrdenatsPerData(@Param("expedientId") Long expedientId);

	/** Accions incloses en una operació (files que hi pengen). */
	List<ExpedientLog> findByOperacioPareIdOrderByIdAsc(Long operacioPareId);

	@Query("select r from ExpedientLog r where r.iniciadorRetroces=:iniciadorId order by r.data")
	List<ExpedientLog> findAmbExpedientRetroceditIdOrdenatsPerData(@Param("iniciadorId") Long iniciadorId);
	
	@Query("select l from " +
			"    ExpedientLog l " +
			"where " +
			"    l.targetId=:targetId " +
			"order by data")
	List<ExpedientLog> findLogsTascaByIdOrdenatsPerData(@Param("targetId") String targetId);

	Optional<ExpedientLog> 	findById(Long expedientLogId);


	@Query(	"select l.id, l.estat, l.targetId " +
			" from " +
			" ExpedientLog l " +
			" where " +
			" l.targetId in (:tasquesIds) " +
			" and l.id = " +
			" (select min(id) "+
			" from ExpedientLog "+
			" where targetId = l.targetId) " +
			" order by l.targetId")
	List<Object> findLogIdTasquesById(@Param("tasquesIds") Collection<String> tasquesIds);

	/**
	 * Desvincula l'auditoria d'un expedient que s'esborra: les files es conserven amb el número i el tipus
	 * desnormalitzats.
	 */
	@Modifying
	@Query("update ExpedientLog l set l.expedient = null where l.expedient.id = :expedientId")
	int desvincularExpedient(@Param("expedientId") Long expedientId);

	/** Desnormalitza el número i el tipus a les files antigues de l'expedient que encara no els tenen. */
	@Modifying
	@Query("update ExpedientLog l set l.expedientNumero = :numero, l.expedientTipusId = :expedientTipusId, " +
			"l.entornId = :entornId where l.expedient.id = :expedientId and l.expedientNumero is null")
	int desnormalitzarExpedient(
			@Param("expedientId") Long expedientId,
			@Param("numero") String numero,
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("entornId") Long entornId);
}
