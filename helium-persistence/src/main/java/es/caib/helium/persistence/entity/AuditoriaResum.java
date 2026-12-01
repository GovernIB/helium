package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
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
 * Índex resum de l'auditoria arxivada d'un expedient: una fila per expedient i usuari. Permet les cerques
 * transversals ("quins expedients ha modificat l'usuari X") sense obrir els documents d'auditoria. No té clau forana
 * a l'expedient: es conserva si l'expedient s'esborra.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_auditoria_resum")
public class AuditoriaResum implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_auditoria_resum_seq")
	@SequenceGenerator(name = "hel_auditoria_resum_seq", sequenceName = "hel_auditoria_resum_seq", allocationSize = 50)
	@Column(name = "id")
	private Long id;

	@Column(name = "expedient_id")
	private Long expedientId;

	@Column(name = "expedient_tipus_id")
	private Long expedientTipusId;

	@Column(name = "entorn_id")
	private Long entornId;

	@Column(name = "expedient_numero", length = 255)
	private String expedientNumero;

	@Column(name = "usuari", length = 255, nullable = false)
	private String usuari;

	@Column(name = "primera_data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date primeraData;

	@Column(name = "darrera_data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date darreraData;

	@Column(name = "operacions", nullable = false)
	private int operacions;

	/** Operacions per categoria, p. ex. {@code DADES=3,TRAMITACIO=2}. */
	@Column(name = "categories", length = 1024)
	private String categories;

	private static final long serialVersionUID = 1L;
}
