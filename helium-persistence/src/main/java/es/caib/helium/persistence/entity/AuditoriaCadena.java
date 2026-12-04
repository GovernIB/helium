package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import lombok.Getter;
import lombok.Setter;

/**
 * Estat d'una cadena de segells de l'auditoria (una per expedient, tipus d'expedient, entorn o global): el darrer
 * segell, fins on s'ha purgat i el resultat de la darrera verificació. El darrer segell permet detectar que s'han
 * esborrat les darreres files de la cadena.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_auditoria_cadena")
public class AuditoriaCadena implements Serializable {

	@Id
	@Column(name = "cadena", length = 64)
	private String cadena;

	/** Ordre de la darrera fila segellada. */
	@Column(name = "ordre", nullable = false)
	private long ordre;

	/** Segell de la darrera fila segellada. */
	@Column(name = "hash", length = 64)
	private String hash;

	@Column(name = "data_segell")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataSegell;

	/** Les files amb un ordre igual o inferior s'han pogut esborrar per la retenció final. */
	@Column(name = "ordre_purgat", nullable = false)
	private long ordrePurgat;

	@Column(name = "verificat_data")
	@Temporal(TemporalType.TIMESTAMP)
	private Date verificatData;

	/** Null si no s'ha verificat mai. */
	@Column(name = "verificat_ok")
	private Boolean verificatOk;

	@Column(name = "verificat_error", length = 1024)
	private String verificatError;

	private static final long serialVersionUID = 1L;
}
