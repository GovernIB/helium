package es.caib.helium.persistence.repository;

import java.util.Date;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.RetrocesPurga;

/**
 * Bloqueig i dades de la darrera purga de la informació de retrocés.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface RetrocesPurgaRepository extends JpaRepository<RetrocesPurga, String> {

	/**
	 * Agafa el bloqueig si no el té ningú (data_fi informada) o si qui el tenia fa massa que va començar (node
	 * aturat). Retorna 1 si l'ha agafat.
	 */
	@Modifying
	@Query("update RetrocesPurga p set p.node = :node, p.dataInici = :ara, p.dataFi = null, p.error = null " +
			"where p.codi = :codi and (p.dataFi is not null or p.dataInici is null or p.dataInici < :caducitat)")
	int agafarBloqueig(
			@Param("codi") String codi,
			@Param("node") String node,
			@Param("ara") Date ara,
			@Param("caducitat") Date caducitat);
}
