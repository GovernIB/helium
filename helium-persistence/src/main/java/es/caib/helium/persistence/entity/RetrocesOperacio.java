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
import javax.persistence.Transient;

import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.fitxers.PaquetsRetroces;
import lombok.AccessLevel;

import lombok.Getter;
import lombok.Setter;

/**
 * Informació per retrocedir una operació d'un expedient: una sola fila per operació, amb els valors anteriors
 * (deltes) i la foto del motor comprimits en un BLOB. Està separada de l'auditoria (hel_auditoria_accio): la purga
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

	/** Operació (fila arrel de hel_auditoria_accio). */
	@Column(name = "accio_id", nullable = false)
	private Long accioId;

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
	@Column(name = "retroces_accio_id")
	private Long retrocesAccioId;

	/** Mida en bytes del BLOB comprimit. */
	@Column(name = "mida", nullable = false)
	private int mida;

	/**
	 * BLOB a la base de dades (buit si les dades són al sistema de fitxers). Es llegeix amb {@link #getDades()}. Cada
	 * operació diu on són les seves dades, segons el mode actiu quan es van desar: canviar el mode no mou les ja desades.
	 */
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "dades")
	private byte[] dadesBd;

	/**
	 * Fitxer de les dades, relatiu a l'arrel del {@link MagatzemFitxers}: un {@code .pack} (amb {@link #posicio}) o, en
	 * operacions antigues, un fitxer sencer per operació. {@code null} si són a la base de dades.
	 */
	@Setter(AccessLevel.NONE)
	@Column(name = "fitxer", length = 512)
	private String fitxer;

	/** Posició de l'entrada dins el {@code .pack} (null: fitxer sencer o base de dades). */
	@Setter(AccessLevel.NONE)
	@Column(name = "posicio")
	private Long posicio;

	/** Longitud del contingut de l'entrada dins el {@code .pack}. */
	@Setter(AccessLevel.NONE)
	@Column(name = "longitud")
	private Integer longitud;

	/** SHA-256 (hexadecimal) del contingut de l'entrada dins el {@code .pack}. */
	@Setter(AccessLevel.NONE)
	@Column(name = "hash", length = 64)
	private String hash;

	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	@Transient
	private transient byte[] dadesFitxer;

	/**
	 * Dades comprimides de l'operació, de la base de dades o del sistema de fitxers.
	 *
	 * @throws FitxerNoDisponibleException si són al sistema de fitxers i no es poden llegir.
	 */
	public byte[] getDades() {
		if (fitxer != null) {
			if (dadesFitxer == null) {
				dadesFitxer = MagatzemFitxers.llegirRetroces(fitxer, posicio, longitud, hash);
			}
			return dadesFitxer;
		}
		return dadesBd;
	}

	/** Si les dades són al sistema de fitxers. */
	public boolean isAlSistemaFitxers() {
		return fitxer != null;
	}

	/**
	 * Desa les dades: amb el mode sistema de fitxers actiu ({@link MagatzemFitxers#isActiuRetroces()}), com una entrada
	 * nova al {@code .pack} del mes de l'expedient (l'anterior queda com a espai mort); si no, a la base de dades. Cal
	 * haver fixat abans {@code expedientId} i {@code accioId}. Un fitxer antic sencer s'esborra en confirmar.
	 */
	public void setDades(byte[] dades) {
		String anteriorSencer = fitxer != null && posicio == null ? fitxer : null;
		if (dades != null && MagatzemFitxers.isActiuRetroces()) {
			sincronitzar(MagatzemFitxers.desarRetroces(expedientId, accioId, dades), dades);
		} else {
			sincronitzar(null, dades);
		}
		if (anteriorSencer != null) {
			MagatzemFitxers.esborrarEnConfirmar(anteriorSencer);
		}
	}

	/** Valor de la columna {@code dades} que correspon a aquestes dades i aquesta referència (null si hi ha fitxer). */
	public static byte[] dadesBd(PaquetsRetroces.Referencia referencia, byte[] dades) {
		return referencia != null ? null : dades;
	}

	/** Deixa l'entitat igual que el que ja s'ha desat en una altra transacció, sense escriure cap fitxer. */
	public void sincronitzar(PaquetsRetroces.Referencia referencia, byte[] dades) {
		this.fitxer = referencia != null ? referencia.getFitxer() : null;
		this.posicio = referencia != null ? referencia.getPosicio() : null;
		this.longitud = referencia != null ? referencia.getLongitud() : null;
		this.hash = referencia != null ? referencia.getHash() : null;
		this.dadesFitxer = referencia != null ? dades : null;
		this.dadesBd = dadesBd(referencia, dades);
	}

	/** Per a les proves i per llegir un fitxer antic (sencer). */
	public void sincronitzarFitxerSencer(String fitxerSencer) {
		this.fitxer = fitxerSencer;
		this.posicio = null;
		this.longitud = null;
		this.hash = null;
		this.dadesFitxer = null;
		this.dadesBd = null;
	}

	private static final long serialVersionUID = 1L;
}
