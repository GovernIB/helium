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
 * Un bloc d'auditoria arxivada: les files d'auditoria d'un expedient passades fora de {@code HEL_AUDITORIA_ACCIO} en un
 * arxivat (JSON per línia, gzip). Un expedient en pot tenir diversos (arxivat per antiguitat mentre és obert, en
 * finalitzar...), que no es reescriuen mai. El contingut és en un segment del sistema de fitxers
 * ({@code fitxer}/{@code posicio}/{@code longitud}, vegeu {@code SegmentsAuditoria}) o, sense sistema de fitxers, a
 * {@code contingut}. {@code hash} és el SHA-256 del bloc i el manifest diari ({@link AuditoriaManifest}) el fixa. Sense
 * clau forana a l'expedient.
 */
@Getter
@Setter
@Entity
@Table(name = "hel_auditoria_bloc")
public class AuditoriaBloc implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_auditoria_bloc_seq")
	@SequenceGenerator(name = "hel_auditoria_bloc_seq", sequenceName = "hel_auditoria_bloc_seq", allocationSize = 50)
	@Column(name = "id")
	private Long id;

	public static final String OPERACIONS = "OPERACIONS";
	public static final String CONSULTES = "CONSULTES";

	/** {@link #OPERACIONS} (files de {@code HEL_AUDITORIA_ACCIO}) o {@link #CONSULTES} (de {@code HEL_AUDITORIA_CONSULTA}). */
	@Column(name = "contingut_tipus", length = 16, nullable = false)
	private String contingutTipus = OPERACIONS;

	@Column(name = "expedient_id")
	private Long expedientId;

	@Column(name = "expedient_tipus_id")
	private Long expedientTipusId;

	@Column(name = "entorn_id")
	private Long entornId;

	@Column(name = "expedient_numero", length = 255)
	private String expedientNumero;

	/** Segment (ruta relativa a l'arrel), o null si el contingut és a la base de dades. */
	@Column(name = "fitxer", length = 1024)
	private String fitxer;

	@Column(name = "posicio")
	private Long posicio;

	@Column(name = "longitud", nullable = false)
	private Integer longitud;

	@Column(name = "hash", length = 64, nullable = false)
	private String hash;

	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "contingut")
	private byte[] contingut;

	@Column(name = "data_arxivat", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataArxivat;

	/** Data de la fila més antiga i de la més recent del bloc. */
	@Column(name = "data_inici")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataInici;

	@Column(name = "data_fi")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataFi;

	@Column(name = "files", nullable = false)
	private int files;

	/** Operacions (files arrel). */
	@Column(name = "operacions", nullable = false)
	private int operacions;

	/** Ordre de segell més alt de les files del bloc (per anotar-lo com a purgat a la cadena). */
	@Column(name = "segell_ordre_maxim")
	private Long segellOrdreMaxim;

	/** Manifest diari que el fixa (null: pendent). */
	@Column(name = "manifest_id")
	private Long manifestId;

	private static final long serialVersionUID = 1L;
}
