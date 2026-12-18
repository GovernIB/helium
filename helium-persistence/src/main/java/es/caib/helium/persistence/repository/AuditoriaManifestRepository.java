package es.caib.helium.persistence.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import es.caib.helium.persistence.entity.AuditoriaManifest;

public interface AuditoriaManifestRepository extends JpaRepository<AuditoriaManifest, Long> {

	AuditoriaManifest findTopByOrderByIdDesc();

	List<AuditoriaManifest> findAllByOrderByIdAsc();

	/** Manifests sense signatura (es reintenta). */
	List<AuditoriaManifest> findBySignaturaTipusIsNullOrderByIdAsc();

	long countBySignaturaTipusIsNull();
}
