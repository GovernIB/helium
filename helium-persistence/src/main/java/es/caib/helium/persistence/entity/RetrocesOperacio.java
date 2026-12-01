package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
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
 * Informació per retrocedir una operació d'un expedient: una sola fila per operació, amb els valors anteriors
 * (deltes) i la foto del motor comprimits en un BLOB. Està separada de l'auditoria (hel_expedient_log): la purga
 * l'esborra i el llistat del registre no la llegeix.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_retroces_operacio")
public class RetrocesOperacio implements Serializable, GenericEntity<Long> {

	public enum Estat {
		/** Es pot retrocedir. */
		DISPONIBLE,
		/** Ja s'ha retrocedit. */
		RETROCEDIT,
		/** S'ha refet després d'un retrocés. */
		REFET,
		/** Un retrocés s'ha aturat a mitges. */
		PARCIAL
	}

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "gen_retroces_operacio")
	@SequenceGenerator(name = "gen_retroces_operacio", sequenceName = "hel_retroces_operacio_seq", allocationSize = 50)
	@Column(name = "id")
	private Long id;

	@Column(name = "expedient_id", nullable = false)
	private Long expedientId;

	@Column(name = "expedient_tipus_id", nullable = false)
	private Long expedientTipusId;

	/** Operació (fila arrel de hel_expedient_log). */
	@Column(name = "log_id", nullable = false)
	private Long logId;

	@Column(name = "data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date data;

	@Column(name = "estat", length = 16, nullable = false)
	@Enumerated(EnumType.STRING)
	private Estat estat = Estat.DISPONIBLE;

	/** Té un efecte que no es pot desfer: no es pot travessar sense forçar-ho. */
	@Column(name = "bloquejant", nullable = false)
	private boolean bloquejant;

	/** Té foto del motor: es pot retrocedir fins aquí (mode temporal). */
	@Column(name = "temporal", nullable = false)
	private boolean temporal;

	/** Té deltes de documents (la purga els ha de revisar per esborrar els documents que han quedat orfes). */
	@Column(name = "te_documents", nullable = false)
	private boolean teDocuments;

	/** Operació de retrocés que l'ha desfet (log), si està retrocedida. */
	@Column(name = "retroces_log_id")
	private Long retrocesLogId;

	/** Mida en bytes del BLOB comprimit. */
	@Column(name = "mida", nullable = false)
	private int mida;

	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "dades", nullable = false)
	private byte[] dades;

	private static final long serialVersionUID = 1L;
}
