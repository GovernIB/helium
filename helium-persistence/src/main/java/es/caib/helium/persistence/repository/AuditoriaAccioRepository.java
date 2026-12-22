/**
 * 
 */
package es.caib.helium.persistence.repository;

import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.util.Date;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.AuditoriaAccio;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a un estat que està emmagatzemat a dins la base de
 * dades.
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface AuditoriaAccioRepository extends JpaRepository<AuditoriaAccio, Long> {
	@Query("select r from AuditoriaAccio r where r.expedient.id=:expedientId order by r.data")
	List<AuditoriaAccio> findAmbExpedientIdOrdenatsPerData(@Param("expedientId") Long expedientId);

	/** Operacions (files arrel) de l'expedient per ordre de data. */
	@Query("select r from AuditoriaAccio r where r.expedient.id = :expedientId and r.operacioPareId is null " +
			"order by r.data asc, r.id asc")
	List<AuditoriaAccio> findOperacionsPerData(@Param("expedientId") Long expedientId);

	/** Accions incloses en una operació (files que hi pengen). */
	List<AuditoriaAccio> findByOperacioPareIdOrderByIdAsc(Long operacioPareId);

	
	@Query("select l from " +
			"    AuditoriaAccio l " +
			"where " +
			"    l.targetId=:targetId " +
			"order by data")
	List<AuditoriaAccio> findLogsTascaByIdOrdenatsPerData(@Param("targetId") String targetId);

	Optional<AuditoriaAccio> 	findById(Long expedientLogId);



	/**
	 * Desvincula l'auditoria d'un expedient que s'esborra: les files es conserven amb el número i el tipus
	 * desnormalitzats.
	 */
	@Modifying
	@Query("update AuditoriaAccio l set l.expedient = null where l.expedient.id = :expedientId")
	int desvincularExpedient(@Param("expedientId") Long expedientId);

	/** Desnormalitza el número i el tipus a les files antigues de l'expedient que encara no els tenen. */
	@Modifying
	@Query("update AuditoriaAccio l set l.expedientNumero = :numero, l.expedientTipusId = :expedientTipusId, " +
			"l.entornId = :entornId where l.expedient.id = :expedientId and l.expedientNumero is null")
	int desnormalitzarExpedient(
			@Param("expedientId") Long expedientId,
			@Param("numero") String numero,
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("entornId") Long entornId);

	// ---------------------------------------------------------------------------------------------------------------
	// Arxivat, degradació i retenció de l'auditoria

	/** Expedients del tipus finalitzats abans de la data que encara tenen auditoria a la taula. */
	@Query("select distinct l.expedient.id from AuditoriaAccio l where l.expedient.tipus.id = :expedientTipusId " +
			"and l.expedient.dataFi < :data")
	List<Long> findExpedientsFinalitzatsAmbAuditoria(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("data") Date data,
			Pageable pageable);

	@Modifying
	@Query("delete from AuditoriaAccio l where l.expedient.id = :expedientId")
	int deleteByExpedientId(@Param("expedientId") Long expedientId);

	/**
	 * Condició d'una operació (fila arrel) que es pot arxivar mentre l'expedient és obert: no té informació de
	 * retrocés, no n'és el retrocés d'una que en té (per refer-la) i no hi ha cap punt de retrocés ancorat.
	 */
	String ARXIVABLE = "l.operacioPareId is null and l.data < :data "
			+ "and not exists (select r.id from RetrocesOperacio r where r.accioId = l.id or r.retrocesAccioId = l.id) "
			+ "and not exists (select p.id from RetrocesPunt p where p.accioId = l.id)";

	/** Expedients oberts del tipus amb operacions anteriors a la data que es poden arxivar (arxivat per antiguitat). */
	@Query("select distinct l.expedient.id from AuditoriaAccio l where l.expedient.tipus.id = :expedientTipusId "
			+ "and l.expedient.dataFi is null and " + ARXIVABLE)
	List<Long> findExpedientsObertsAmbAuditoriaArxivable(
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("data") Date data,
			Pageable pageable);

	/** Operacions (files arrel) de l'expedient anteriors a la data que es poden arxivar. */
	@Query("select l from AuditoriaAccio l where l.expedient.id = :expedientId and " + ARXIVABLE + " order by l.data, l.id")
	List<AuditoriaAccio> findOperacionsArxivables(
			@Param("expedientId") Long expedientId,
			@Param("data") Date data);

	@Query("select l from AuditoriaAccio l where l.operacioPareId in (:ids) order by l.data, l.id")
	List<AuditoriaAccio> findByOperacioPareIdIn(@Param("ids") java.util.Collection<Long> ids);

	@Modifying
	@Query("delete from AuditoriaAccio l where l.id in (:ids)")
	int deleteByIdIn(@Param("ids") java.util.Collection<Long> ids);

	/**
	 * Degradació: esborra el resum de canvis (la part que ocupa més) de les files del tipus (o de les que no en tenen,
	 * amb {@code senseTipus}) anteriors a la data.
	 */
	@Modifying
	@Query("update AuditoriaAccio l set l.resumCanvis = null where l.data < :data and l.resumCanvis is not null " +
			"and ((:senseTipus = true and l.expedientTipusId is null) or l.expedientTipusId = :expedientTipusId)")
	int degradar(
			@Param("data") Date data,
			@Param("senseTipus") boolean senseTipus,
			@Param("expedientTipusId") Long expedientTipusId);

	/** Retenció final: esborra les files del tipus (o sense tipus) anteriors a la data. */
	@Modifying
	@Query("delete from AuditoriaAccio l where l.data < :data " +
			"and ((:senseTipus = true and l.expedientTipusId is null) or l.expedientTipusId = :expedientTipusId)")
	int purgarFins(
			@Param("data") Date data,
			@Param("senseTipus") boolean senseTipus,
			@Param("expedientTipusId") Long expedientTipusId);

	/** Consulta transversal de l'auditoria (pantalla d'auditoria i API). */
	@Query("from AuditoriaAccio l where " +
			"l.entornId = :entornId " +
			"and (:totsTipus = true or l.expedientTipusId in (:tipusIds)) " +
			"and (:usuari is null or lower(l.usuari) like lower(:usuari)) " +
			"and (:numero is null or lower(l.expedientNumero) like lower(:numero)) " +
			"and (:categoria is null or l.categoria = :categoria) " +
			"and (:origen is null or l.origen = :origen) " +
			"and (:resultat is null or l.resultat = :resultat) " +
			"and (:nomesOperacions = false or l.operacioPareId is null) " +
			"and (:dataInici is null or l.data >= :dataInici) " +
			"and (:dataFi is null or l.data < :dataFi)")
	Page<AuditoriaAccio> findPerFiltre(
			@Param("entornId") Long entornId,
			@Param("totsTipus") boolean totsTipus,
			@Param("tipusIds") Collection<Long> tipusIds,
			@Param("usuari") String usuari,
			@Param("numero") String numero,
			@Param("categoria") AuditoriaCategoriaEnumDto categoria,
			@Param("origen") OrigenOperacioEnumDto origen,
			@Param("resultat") AuditoriaAccio.AuditoriaAccioResultat resultat,
			@Param("nomesOperacions") boolean nomesOperacions,
			@Param("dataInici") Date dataInici,
			@Param("dataFi") Date dataFi,
			Pageable pageable);

	// ---------------------------------------------------------------------------------------------------------------
	// Integritat (segellat encadenat)

	/**
	 * Files pendents de segellar, per ordre d'identificador. L'expressió ha de ser la de l'índex
	 * HEL_AUDACC_PENDENT_I, que només conté les files pendents (les segellades hi donen null i Oracle no les indexa).
	 */
	@Query("select l.id from AuditoriaAccio l"
			+ " where (case when l.segellOrdre is null then l.id end) is not null"
			+ " order by (case when l.segellOrdre is null then l.id end)")
	List<Long> findPendentsSegellar(Pageable pageable);

	/** Nombre de files pendents de segellar (amb l'índex HEL_AUDACC_PENDENT_I, vegeu {@link #findPendentsSegellar}). */
	@Query("select count(l) from AuditoriaAccio l where (case when l.segellOrdre is null then l.id end) is not null")
	long countPendentsSegellar();

	@Query("select count(l) from AuditoriaAccio l where l.cadena = :cadena and l.segellOrdre is null")
	long countPendentsSegellarCadena(@Param("cadena") String cadena);

	@Query("select l.segellOrdre from AuditoriaAccio l where l.id = :id")
	Long findSegellOrdre(@Param("id") Long id);

	/** Files segellades d'una cadena, per ordre. */
	@Query("from AuditoriaAccio l where l.cadena = :cadena and l.segellOrdre is not null order by l.segellOrdre")
	List<AuditoriaAccio> findSegelladesPerCadena(@Param("cadena") String cadena);

	/**
	 * Segella una fila. Només toca les columnes del segell (i les desnormalitzades que encara siguin buides), i només
	 * si la fila no està segellada.
	 */
	@Modifying
	@Query("update AuditoriaAccio l set l.cadena = :cadena, l.segellOrdre = :ordre, l.segellPare = :pare, " +
			"l.segellAnterior = :anterior, l.segellHash = :hash, l.segellAlgorisme = :algorisme, l.resumHash = :resumHash, " +
			"l.expedientNumero = :numero, l.expedientTipusId = :expedientTipusId, l.entornId = :entornId " +
			"where l.id = :id and l.segellOrdre is null")
	int segellar(
			@Param("id") Long id,
			@Param("cadena") String cadena,
			@Param("ordre") Long ordre,
			@Param("pare") Long pare,
			@Param("anterior") String anterior,
			@Param("hash") String hash,
			@Param("algorisme") String algorisme,
			@Param("resumHash") String resumHash,
			@Param("numero") String numero,
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("entornId") Long entornId);
}
