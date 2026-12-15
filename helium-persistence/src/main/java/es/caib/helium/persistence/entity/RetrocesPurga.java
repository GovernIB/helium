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
 * Execució de la purga de la informació de retrocés. La fila fa de bloqueig entre els nodes del clúster (només un
 * node purga alhora) i guarda les dades de la darrera execució per a la pantalla d'administració.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_retroces_purga")
public class RetrocesPurga implements Serializable {

	public static final String CODI = "RETROCES";

	@Id
	@Column(name = "codi", length = 32)
	private String codi;

	/** Node que l'executa o l'ha executada. */
	@Column(name = "node", length = 255)
	private String node;

	@Column(name = "data_inici")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataInici;

	/** Null mentre s'executa. */
	@Column(name = "data_fi")
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataFi;

	@Column(name = "expedients")
	private Long expedients;

	@Column(name = "operacions")
	private Long operacions;

	@Column(name = "documents")
	private Long documents;

	/** Expedients amb l'auditoria arxivada (AuditoriaArxiuHelper). */
	@Column(name = "arxivats")
	private Long arxivats;

	@Column(name = "error", length = 1024)
	private String error;

	private static final long serialVersionUID = 1L;
}
