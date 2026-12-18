package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import lombok.Getter;
import lombok.Setter;

/**
 * Manifest diari de l'auditoria arxivada: llista (JSON) els blocs arxivats aquell dia amb el seu hash, i el hash del
 * manifest anterior (cadena global). Es pot signar amb el plugin de signatura en servidor (segell d'òrgan); la
 * signatura es reintenta mentre falti. Contingut i signatura són al sistema de fitxers ({@code fitxer}, la signatura
 * a {@code fitxer + ".sig"}) o a la base de dades.
 */
@Getter
@Setter
@Entity
@Table(name = "hel_auditoria_manifest")
public class AuditoriaManifest implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_auditoria_manifest_seq")
	@SequenceGenerator(name = "hel_auditoria_manifest_seq", sequenceName = "hel_auditoria_manifest_seq", allocationSize = 1)
	@Column(name = "id")
	private Long id;

	/** Dia dels blocs (inici del dia). */
	@Column(name = "dia", nullable = false)
	@Temporal(TemporalType.DATE)
	private Date dia;

	@Column(name = "blocs", nullable = false)
	private int blocs;

	@Column(name = "hash", length = 64, nullable = false)
	private String hash;

	@Column(name = "hash_anterior", length = 64)
	private String hashAnterior;

	@Column(name = "fitxer", length = 1024)
	private String fitxer;

	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "contingut")
	private byte[] contingut;

	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "signatura")
	private byte[] signatura;

	/** Tipus de signatura (ENI) o null si no està signat. */
	@Column(name = "signatura_tipus", length = 64)
	private String signaturaTipus;

	@Column(name = "data_signatura")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataSignatura;

	@Column(name = "error", length = 1024)
	private String error;

	@Column(name = "data_creacio", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataCreacio;

	private static final long serialVersionUID = 1L;
}
