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
 * Punt de retrocés amb nom ("abans d'enviar a signar"): un moment de negoci de l'expedient al qual es pot tornar
 * (retrocés temporal) o amb el qual es pot comparar l'estat. Està ancorat a una operació (fila arrel de
 * {@code hel_auditoria_accio}): just abans d'aquesta ({@code abans}, punts dels handlers, que s'executen dins
 * l'operació) o just després (punts que marca un usuari: l'estat actual).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_retroces_punt")
public class RetrocesPunt implements Serializable {

	public enum Origen { USUARI, HANDLER }

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_retroces_punt_seq")
	@SequenceGenerator(name = "hel_retroces_punt_seq", sequenceName = "hel_retroces_punt_seq", allocationSize = 50)
	private Long id;

	@Column(name = "expedient_id", nullable = false)
	private Long expedientId;

	/** Operació (fila arrel de l'auditoria) on s'ancora el punt. */
	@Column(name = "accio_id", nullable = false)
	private Long accioId;

	/** Cert: l'estat d'abans de l'operació; fals: el de just després. */
	@Column(name = "abans", nullable = false)
	private boolean abans;

	@Column(name = "nom", length = 255, nullable = false)
	private String nom;

	@Column(name = "usuari", length = 255)
	private String usuari;

	@Column(name = "data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date data;

	@Enumerated(EnumType.STRING)
	@Column(name = "origen", length = 16, nullable = false)
	private Origen origen;
}
