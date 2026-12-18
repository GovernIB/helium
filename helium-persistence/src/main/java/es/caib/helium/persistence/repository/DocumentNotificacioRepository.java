/**
 * 
 */
package es.caib.helium.persistence.repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.commons.dto.EnviamentTipusEnumDto;
import es.caib.helium.commons.dto.NotificacioEnviamentEstatEnumDto;
import es.caib.helium.commons.dto.NotificacioEstatEnumDto;
import es.caib.helium.persistence.entity.DocumentNotificacio;
import es.caib.helium.persistence.entity.Expedient;

/**
 * Especifica els mètodes que s'han d'emprar per obtenir i modificar la
 * informació relativa a una notificació electrònica.
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface DocumentNotificacioRepository extends JpaRepository<DocumentNotificacio, Long> {

	Optional<DocumentNotificacio> findById(Long id);
	
	DocumentNotificacio findByEnviamentIdentificadorAndEnviamentReferencia(
			String identificador,
			String referenciaEnviament);
	
	List<DocumentNotificacio> findByExpedientOrderByEnviatDataDesc(Expedient expedient);
	
	List<DocumentNotificacio> findByExpedientAndDocumentId(Expedient expedient, Long documentStoreId);

	/** Notificacions del document (també les ja processades). */
	long countByDocumentId(Long documentStoreId);
	
	@Query("select dn from DocumentNotificacio dn "
			+ " left join dn.document.continguts as contingut "
			+ " where "
			+ " contingut.id = :documentStoreId "
			+ " and "
			+ " dn.expedient = :expedient ")
	List<DocumentNotificacio> findByExpedientAndDocumentIdInZIP(
			@Param("expedient") Expedient expedient, 
			@Param("documentStoreId") Long documentStoreId);
	
	/** Consulta la llista d'identificadors de documents notificats a l'expedient.
	 * 
	 * @param expedient Expedient on es busquen les notificacions.
	 * @return Llista de documents notificats.
	 */
	@Query ("select distinct dn.document.id " +
			"from DocumentNotificacio dn " +
			"where dn.expedient = :expedient" )
	public List<Long> getDocumentsNotificatsIdsPerExpedient(
			@Param("expedient") Expedient expedient);

	/** Mètode per consultar les notificacions amb filtre paginat des del llistat de notificacions enviades a NOTIB.
	 * @param esNullTipus
	 * @param tipus
	 * @param esNullConcepte
	 * @param concepte
	 * @param esNullEstat
	 * @param estat
	 * @param esNullDataInicial
	 * @param dataInicial
	 * @param esNullDataFinal
	 * @param dataFinal
	 * @param esNullExpedientId
	 * @param expedientId 
	 * @param esNullUnitatOrganitzativaCodi
	 * @param unitatOrganitzativaCodi
	 * @param esNullExpedientTipusId
	 * @param expedientTipusId
	 * @param esNullExpedientTipusIdsPermesosProcedimetComu
	 * @param expedientTipusIdsPermesosProcedimetComu
	 * @param esNullFiltre
	 * @param filtre
	 * @param pageable
	 * @return
	 */
	@Query(	"from DocumentNotificacio n " +
			"where " +
			" 	 (:esNullTipus = true or n.tipus = :tipus) " + 
			"and (:esNullEnviamentDatatEstat = true or n.enviamentDatatEstat = :enviamentDatatEstat) " + 
			"and (:esNullEntornId = true or expedient.entorn.id = :entornId) " +
			"and (:esNullTipusPermesos = true or n.expedient.tipus.id IN (:tipusPermesosIds)) " +
			"and (:esNullExpedientTipusId = true or n.expedient.tipus.id = :expedientTipusId) " +
			"and (:esNullConcepte = true or lower(n.concepte) like lower('%'||:concepte||'%')) " +
			"and (:esNullEstat = true or n.estat = :estat) " + 
			"and (:esNullDataInicial = true or n.enviamentDatatData >= :dataInicial) " +
			"and (:esNullDataFinal = true or n.enviamentDatatData <= :dataFinal) " +
			"and (:esNullInteressat = true "
				+ " or lower(n.titularNom) like lower('%'||:interessat||'%')   "
				+ " or lower(n.titularLlinatge1) like lower('%'||:interessat||'%')  "
				+ " or lower(n.titularLlinatge2) like lower('%'||:interessat||'%') "
				+ " or lower(n.titularNif) like lower('%'||:interessat||'%') ) " +
			"and (:esNullExpedientId = true or n.expedient.id = :expedientId) " +
			"and (:esNullExpedienNumero = true or lower(n.expedient.numero) like lower('%'||:expedientNumero||'%') or lower(n.expedient.titol) like lower('%'||:expedientNumero||'%')) " +

			"and (:esNullNomDocument = true or lower(n.document.arxiuNom) like lower('%'||:nomDocument||'%')) " +
			"and (:esNullUnitatOrganitzativaCodi = true or lower(n.emisorDir3Codi) like lower('%'||:unitatOrganitzativaCodi||'%')) " +
			"and (:esNullFiltre = true or (n.errorDescripcio) like lower('%'||:filtre||'%') ) ")
	Page<DocumentNotificacio> findAmbFiltrePaginat(
			@Param("esNullEntornId") boolean esNullEntornId,
			@Param("entornId") Long entornId,
			@Param("esNullTipusPermesos") boolean esNullTipusPermesos,
			@Param("tipusPermesosIds") List<Long> tipusPermesosIds,
			@Param("esNullExpedientTipusId") boolean esNullExpedientTipusId,
			@Param("expedientTipusId") Long expedientTipusId,
			@Param("esNullTipus") boolean esNullTipus,
			@Param("tipus") EnviamentTipusEnumDto  tipus,
			@Param("esNullEnviamentDatatEstat") boolean esNullEnviamentDatatEstat,
			@Param("enviamentDatatEstat") NotificacioEnviamentEstatEnumDto enviamentDatatEstat,
			@Param("esNullConcepte") boolean esNullConcepte,
			@Param("concepte") String concepte,
			@Param("esNullEstat") boolean esNullEstat,
			@Param("estat") NotificacioEstatEnumDto estat,
			@Param("esNullDataInicial") boolean esNullDataInicial,
			@Param("dataInicial") Date dataInicial,
			@Param("esNullDataFinal") boolean esNullDataFinal,
			@Param("dataFinal") Date dataFinal,
			@Param("esNullInteressat") boolean esNullInteressat,
			@Param("interessat") String interessat,
			@Param("esNullExpedientId") boolean esNullExpedientId,
			@Param("expedientId") Long expedientId,
			@Param("esNullExpedienNumero") boolean esNullExpedienNumero,
			@Param("expedientNumero") String expedientNumero, 
			@Param("esNullNomDocument") boolean esNullNomDocument,
			@Param("nomDocument") String nomDocument,	
			@Param("esNullUnitatOrganitzativaCodi") boolean esNullUnitatOrganitzativaCodi,
			@Param("unitatOrganitzativaCodi") String unitatOrganitzativaCodi,
			@Param("esNullFiltre") boolean esNullFiltre,
			@Param("filtre") String filtre, 
			Pageable pageable);
}
