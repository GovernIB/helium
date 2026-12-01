/**
 *
 */
package es.caib.helium.persistence.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.commons.dto.CampTipusDto;
import es.caib.helium.persistence.entity.Camp;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.ExpedientTipus;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a un camp que està emmagatzemada a dins la base
 * de dades.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface CampRepository extends JpaRepository<Camp, Long> {

	Camp findByDefinicioProcesAndCodi(
			DefinicioProces definicioProces,
			String codi);

	@Query (
			"from Camp c " +
			"where " +
			"	(:ambHerencia = false " +
			"		or c.id not in ( " +
						// Llistat de sobreescrits
			"			select cs.id " +
			"			from Camp ca " +
			"				join ca.expedientTipus et with et.id = :expedientTipusId, " +
			"				Camp cs " +
			"			where " +
			"				ca.codi = :codi " +
			"				and cs.codi = ca.codi " +
			"			 	and cs.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"	and	(c.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or ( :ambHerencia = true and c.expedientTipus.id = ( " +
			"					select et.expedientTipusPare.id " +
			"					from ExpedientTipus et " +
			"					where et.id = :expedientTipusId))) " +
			"	and c.codi = :codi"
			)
	Camp findByExpedientTipusAndCodi(
			@Param("expedientTipusId") Long expedientTipus,
			@Param("codi") String codi,
			@Param("ambHerencia") boolean ambHerencia);


	List<Camp> findByDefinicioProcesOrderByCodiAsc(DefinicioProces definicioProces);

	Optional<Camp> findById(Long registreEsborrarId);

	@Query(	"select c " +
			"from Camp c " +
			"where " +
			"	(:ambHerencia = false " +
			"		or c.id not in ( " +
						// Llistat de sobreescrits
			"			select cs.id " +
			"			from Camp ca " +
			"				join ca.expedientTipus et with et.id = :expedientTipusId, " +
			"				Camp cs " +
			"			where " +
			"				cs.codi = ca.codi " +
			"			 	and cs.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"  	and (	c.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or (:ambHerencia = true " +
			"					and c.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId)) " +
			"			or c.expedientTipus.id is null) " +
			"   and (c.definicioProces.id = :definicioProcesId or c.definicioProces.id is null) " +
			"	and ((:totes = true) or (:esNullAgrupacioId = true and c.agrupacio.id = null) or (:esNullAgrupacioId = false and c.agrupacio.id = :agrupacioId)) " +
			"	and (:esNullFiltre = true or lower(c.codi) like lower('%'||:filtre||'%') or lower(c.etiqueta) like lower('%'||:filtre||'%')) ")
	Page<Camp> findByFiltrePaginat(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("totes") boolean totes,
			@Param("esNullAgrupacioId") boolean esNullAgrupacioId,
			@Param("agrupacioId") Long agrupacioId,
			@Param("esNullFiltre") boolean esNullFiltre,
			@Param("filtre") String filtre,
			@Param("ambHerencia") boolean ambHerencia,
			Pageable pageable);

	/** Consulta el següent valor per a ordre dins d'una agrupació. */
	@Query(	"select coalesce( max( c.ordre), -1) + 1 " +
			"from Camp c " +
			"where " +
			"    c.agrupacio.id = :agrupacioId " )
	Integer getNextOrdre(@Param("agrupacioId") Long agrupacioId);

	List<Camp> findByAgrupacioIdOrderByOrdreAsc(Long campAgrupacioId);

	List<Camp> findByExpedientTipusAndTipus(
			ExpedientTipus expedientTipus,
			CampTipusDto estat);

	List<Camp> findByExpedientTipusOrderByCodiAsc(
			ExpedientTipus expedientTipus);


	@Query(	"select c from " +
			"    Camp c " +
			"where " +
			"	(c.id not in ( " +
						// Llistat de sobreescrits
			"			select cs.id " +
			"			from Camp ca " +
			"				join ca.expedientTipus et with et.id = :expedientTipusId, " +
			"				Camp cs " +
			"			where " +
			"				cs.codi = ca.codi " +
			"			 	and cs.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"   and (c.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or (c.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId) )) " +
			"order by c.codi asc ")
	List<Camp> findByExpedientTipusAmbHerencia(
			@Param("expedientTipusId") Long expedientTipusId);

	List<Camp> findByDefinicioProcesAndTipus(
			DefinicioProces definicioProces,
			CampTipusDto estat);

	/** Compta el número de validacions per a cada camp passat per la llista d'identificadors. */
	@Query(	"select " +
			"    c.id, " +
			"    size(c.validacions) " +
			"from " +
			"   Camp c " +
			"where " +
			"	(c.expedientTipus.id = :expedientTipusId " +
					// Heretats
			"		or (:ambHerencia = true " +
			"					and c.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId)) " +
			"		or c.expedientTipus.id is null) " +
			"   and (c.definicioProces.id = :definicioProcesId or c.definicioProces.id is null) " +
			"	and ((:totes = true) or (:esNullAgrupacioId = true and c.agrupacio.id = null) or (:esNullAgrupacioId = false and c.agrupacio.id = :agrupacioId)) " +
			"group by id ")
	List<Object[]> countValidacions(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("totes") boolean totes,
			@Param("esNullAgrupacioId") boolean esNullAgrupacioId,
			@Param("agrupacioId") Long agrupacioId,
			@Param("ambHerencia") boolean ambHerencia);


	/** Compta el número de registres per a cada camp passat per la llista d'identificadors. */
	@Query(	"select " +
			"    c.id, " +
			"    size(c.registreMembres) " +
			"from " +
			"   Camp c " +
			"where " +
			"	(c.expedientTipus.id = :expedientTipusId " +
					// Heretats
			"		or (:ambHerencia = true " +
			"					and c.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId)) " +
			"		or c.expedientTipus.id is null) " +
			"   and (c.definicioProces.id = :definicioProcesId or c.definicioProces.id is null) " +
			"   and c.tipus = es.caib.helium.commons.dto.CampTipusDto.REGISTRE " +
			"	and ((:totes = true) or (:esNullAgrupacioId = true and c.agrupacio.id = null) or (:esNullAgrupacioId = false and c.agrupacio.id = :agrupacioId)) " +
			"group by id ")
	List<Object[]> countMembres(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("totes") boolean totes,
			@Param("esNullAgrupacioId") boolean esNullAgrupacioId,
			@Param("agrupacioId") Long agrupacioId,
			@Param("ambHerencia") boolean ambHerencia);

	@Query( "select c " +
			"from Camp c " +
			"	join c.expedientTipus et with et.id = :expedientTipusId, " +
			"	Camp cs " +
			"where " +
			"	cs.codi = c.codi " +
			" 	and cs.expedientTipus.id = et.expedientTipusPare.id ")
	List<Camp> findSobreescrits(@Param("expedientTipusId") Long expedientTipusId);

	List<Camp> findByEnumeracioId(Long enumeracioId);

	/** Codis de les variables "No retrocedir valor" del tipus d'expedient (amb herència i sobreescriptures). */
	@Query(	"select c.codi from " +
			"    Camp c " +
			"where " +
			"	c.ignored = true " +
			"	and (c.id not in ( " +
			"			select cs.id " +
			"			from Camp ca " +
			"				join ca.expedientTipus et with et.id = :expedientTipusId, " +
			"				Camp cs " +
			"			where " +
			"				cs.codi = ca.codi " +
			"			 	and cs.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"   and (c.expedientTipus.id = :expedientTipusId " +
			"			or (c.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId) )) ")
	List<String> findCodisIgnoratsByExpedientTipus(@Param("expedientTipusId") Long expedientTipusId);

	/** Codis de les variables "No retrocedir valor" de la definició de procés. */
	@Query("select c.codi from Camp c where c.ignored = true and c.definicioProces.id = :definicioProcesId")
	List<String> findCodisIgnoratsByDefinicioProces(@Param("definicioProcesId") Long definicioProcesId);
}
