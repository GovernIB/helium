/**
 *
 */
package es.caib.helium.persistence.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.Document;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a un document que està emmagatzemat a dins la base
 * de dades.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface DocumentRepository extends JpaRepository<Document, Long> {

	@Query(	"select d from " +
			"    Document d " +
			"where " +
			"    d.definicioProces.id = :definicioProcesId " +
			"order by codi asc")
	List<Document> findByDefinicioProcesId(@Param("definicioProcesId") Long definicioProcesId);

	@Query(	"select d from " +
			"    Document d " +
			"where " +
			"    d.expedientTipus.id = :expedientTipusId " +
			"order by codi asc")
	List<Document> findByExpedientTipusId(@Param("expedientTipusId") Long expedientTipusId);


	@Query(	"select d from " +
			"    Document d " +
			"where " +
			"	(d.id not in ( " +
						// Llistat de sobreescrits
			"			select ds.id " +
			"			from Document da " +
			"				join da.expedientTipus et with et.id = :expedientTipusId, " +
			"				Document ds " +
			"			where " +
			"				ds.codi = da.codi " +
			"			 	and ds.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"   and (d.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or (d.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId) )) " +
			"order by codi asc")
	List<Document> findByExpedientTipusAmbHerencia(@Param("expedientTipusId") Long expedientTipus);

	/** Consulta per expedient tipus i el codi. Té en compte l'herència. */
	@Query(	"from Document d " +
			"where " +
			"  	d.id = :id " +
			"  	and d.definicioProces.id = :definicioProcesId ")
	Document findByDefinicioProces(
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("id") Long id);

	/** Consulta per definició process Id i el codi. Té en compte l'herència. */
	@Query(	"from Document d " +
		"where " +
		"  	d.codi = :codi " +
		"  	and d.definicioProces.bpmId = :definicioProcesId ")
	Document findByDefinicioProces(
		@Param("definicioProcesId") String definicioProcesId,
		@Param("codi") String codi);

	Document findByDefinicioProcesAndCodi(DefinicioProces definicioProces, String codi);

	@Query (
			"from Document d " +
			"where (:ambHerencia = false " +
			"		or d.id not in ( " +
						// Llistat de sobreescrits
			"			select ds.id " +
			"			from Document da " +
			"				join da.expedientTipus et with et.id = :expedientTipusId, " +
			"				Document ds " +
			"			where " +
			"				da.codi = :codi " +
			"				and ds.codi = da.codi " +
			"			 	and ds.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"	and	(d.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or ( :ambHerencia = true and d.expedientTipus.id = ( " +
			"					select et.expedientTipusPare.id " +
			"					from ExpedientTipus et " +
			"					where et.id = :expedientTipusId))) " +
			"	and d.codi = :codi"
			)
	Document findByExpedientTipusAndCodi(
			@Param("expedientTipusId") Long expedientTipus,
			@Param("codi") String codi,
			@Param("ambHerencia") boolean ambHerencia);


	@Query(	"select " +
			"    dt.document, " +
			"    dt.required, " +
			"    dt.readOnly, " +
			"    dt.order " +
			"from " +
			"    DocumentTasca dt " +
			"where " +
			"    dt.tasca.definicioProces.id=:definicioProcesId " +
			"and dt.tasca.bpmName=:bpmName " +
			"order by " +
			"    dt.order")
	public List<Object[]> findAmbDefinicioProcesITascaBpmNameOrdenats(
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("bpmName") String bpmName);


	@Query(	"from Document d " +
			"where " +
			"	(:ambHerencia = false " +
			"		or d.id not in ( " +
						// Llistat de sobreescrits
			"			select ds.id " +
			"			from Document da " +
			"				join da.expedientTipus et with et.id = :expedientTipusId, " +
			"				Document ds " +
			"			where " +
			"				ds.codi = da.codi " +
			"			 	and ds.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"   and (d.expedientTipus.id = :expedientTipusId " +
						// Heretats
			"			or (:ambHerencia = true " +
			"					and d.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId) ) " +
			"			or d.expedientTipus.id is null) " +
			"   and (d.definicioProces.id = :definicioProcesId or d.definicioProces.id is null) " +
			"	and (:esNullFiltre = true or lower(d.codi) like lower('%'||:filtre||'%') or lower(d.nom) like lower('%'||:filtre||'%')) ")
	public Page<Document> findByFiltrePaginat(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("definicioProcesId") Long definicioProcesId,
			@Param("esNullFiltre") boolean esNullFiltre,
			@Param("filtre") String filtre,
			@Param("ambHerencia") boolean ambHerencia,
			Pageable pageable);

	@Query( "select d " +
			"from Document d " +
			"	join d.expedientTipus et with et.id = :expedientTipusId, " +
			"	Document ds " +
			"where " +
			"	ds.codi = d.codi " +
			" 	and ds.expedientTipus.id = et.expedientTipusPare.id ")
	public List<Document> findSobreescrits(@Param("expedientTipusId") Long expedientTipusId);



	/** Codis dels documents "No retrocedir valor" del tipus d'expedient (amb herència i sobreescriptures). */
	@Query(	"select d.codi from " +
			"    Document d " +
			"where " +
			"	d.ignored = true " +
			"	and (d.id not in ( " +
			"			select ds.id " +
			"			from Document da " +
			"				join da.expedientTipus et with et.id = :expedientTipusId, " +
			"				Document ds " +
			"			where " +
			"				ds.codi = da.codi " +
			"			 	and ds.expedientTipus.id = et.expedientTipusPare.id " +
			"		) " +
			"	) " +
			"   and (d.expedientTipus.id = :expedientTipusId " +
			"			or (d.expedientTipus.id = (select etp.expedientTipusPare.id from ExpedientTipus etp where etp.id = :expedientTipusId) )) ")
	List<String> findCodisIgnoratsByExpedientTipus(@Param("expedientTipusId") Long expedientTipusId);

	/** Codis dels documents "No retrocedir valor" de la definició de procés. */
	@Query("select d.codi from Document d where d.ignored = true and d.definicioProces.id = :definicioProcesId")
	List<String> findCodisIgnoratsByDefinicioProces(@Param("definicioProcesId") Long definicioProcesId);
}
