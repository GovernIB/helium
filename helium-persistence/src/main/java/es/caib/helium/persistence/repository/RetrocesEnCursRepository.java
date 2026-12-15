package es.caib.helium.persistence.repository;

import java.util.Date;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.RetrocesEnCurs;

/**
 * Marques d'expedient amb un retrocés en curs.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface RetrocesEnCursRepository extends JpaRepository<RetrocesEnCurs, Long> {

	/** Marca vigent (no caducada) de l'expedient, o null. */
	@Query("from RetrocesEnCurs m where m.expedientId = :expedientId and m.dataInici >= :caducitat")
	RetrocesEnCurs findVigent(@Param("expedientId") Long expedientId, @Param("caducitat") Date caducitat);

	/** Esborra la marca de l'expedient si ha caducat (node aturat a mig retrocés). */
	@Modifying
	@Query("delete from RetrocesEnCurs m where m.expedientId = :expedientId and m.dataInici < :caducitat")
	int esborrarCaducada(@Param("expedientId") Long expedientId, @Param("caducitat") Date caducitat);

	@Modifying
	@Query("delete from RetrocesEnCurs m where m.expedientId = :expedientId")
	int esborrar(@Param("expedientId") Long expedientId);
}
