package es.caib.helium.persistence.repository;

import java.util.Date;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import es.caib.helium.persistence.entity.RetrocesDocument;

/** Índex de les versions de documents conservades per la informació de retrocés. */
public interface RetrocesDocumentRepository extends JpaRepository<RetrocesDocument, Long> {

	/** Versions del document, de la més recent a la més antiga. */
	@Query("from RetrocesDocument d where d.documentStoreId = :documentStoreId order by d.data desc, d.id desc")
	List<RetrocesDocument> findByDocumentStoreIdOrderByDataDesc(@Param("documentStoreId") Long documentStoreId);

	/** Documents de l'expedient que tenen versions conservades. */
	@Query("select distinct d.documentStoreId from RetrocesDocument d where d.expedientId = :expedientId")
	List<Long> findDocumentStoreIdsByExpedientId(@Param("expedientId") Long expedientId);

	@Modifying
	@Query("delete from RetrocesDocument d where d.expedientId = :expedientId and d.data <= :data")
	int deleteFins(@Param("expedientId") Long expedientId, @Param("data") Date data);

	@Modifying
	@Query("delete from RetrocesDocument d where d.expedientId = :expedientId")
	int deleteByExpedientId(@Param("expedientId") Long expedientId);
}
