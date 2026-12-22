package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import lombok.Getter;
import lombok.Setter;

/**
 * Versió d'un document conservada per la informació de retrocés: el document tal com era just abans d'una operació
 * que en va modificar les metadades o el contingut. Les metadades i el contingut (o la versió de l'Arxiu) són al
 * delta {@code DOCUMENT_CONTINGUT} de l'operació ({@link RetrocesOperacio}, a la base de dades o al sistema de
 * fitxers); aquesta fila és l'índex per llistar les versions d'un document sense llegir-les. Es purga amb
 * l'operació.
 */
@Getter
@Setter
@Entity
@Table(name = "hel_retroces_document")
public class RetrocesDocument implements Serializable {

	/** On és el contingut de la versió. */
	public enum Origen {
		/** Versió de l'Arxiu (només se'n desen l'identificador i les metadades). */
		ARXIU,
		/** Contingut desat per Helium amb la informació de retrocés. */
		HELIUM
	}

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_retroces_document_seq")
	@SequenceGenerator(name = "hel_retroces_document_seq", sequenceName = "hel_retroces_document_seq", allocationSize = 50)
	private Long id;

	@Column(name = "expedient_id", nullable = false)
	private Long expedientId;

	@Column(name = "document_store_id", nullable = false)
	private Long documentStoreId;

	/** Operació (fila arrel de l'auditoria) que va modificar el document. */
	@Column(name = "accio_id", nullable = false)
	private Long accioId;

	/** Data de l'operació (la purga talla per aquesta data, com les operacions). */
	@Column(name = "data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date data;

	@Enumerated(EnumType.STRING)
	@Column(name = "origen", length = 16, nullable = false)
	private Origen origen;

	/** Versió de l'Arxiu (origen ARXIU). */
	@Column(name = "arxiu_versio", length = 64)
	private String arxiuVersio;

	/** Nom del fitxer de la versió (l'extensió en diu el format). */
	@Column(name = "arxiu_nom", length = 255)
	private String arxiuNom;

	private static final long serialVersionUID = 1L;
}
