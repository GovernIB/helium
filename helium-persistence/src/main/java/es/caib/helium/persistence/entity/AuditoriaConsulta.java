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

import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import lombok.Getter;
import lombok.Setter;

/**
 * Registre de consultes: qui ha vist quina informació d'un expedient (només dels tipus que ho tenen activat). No té
 * clau forana a l'expedient: si s'esborra, la fila es desvincula i es conserva amb el número desnormalitzat.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_auditoria_consulta")
public class AuditoriaConsulta implements Serializable {

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_auditoria_consulta_seq")
	@SequenceGenerator(name = "hel_auditoria_consulta_seq", sequenceName = "hel_auditoria_consulta_seq", allocationSize = 50)
	@Column(name = "id")
	private Long id;

	@Column(name = "data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date data;

	@Column(name = "usuari", length = 255, nullable = false)
	private String usuari;

	@Column(name = "expedient_id")
	private Long expedientId;

	@Column(name = "expedient_tipus_id")
	private Long expedientTipusId;

	@Column(name = "entorn_id")
	private Long entornId;

	@Column(name = "expedient_numero", length = 255)
	private String expedientNumero;

	@Column(name = "element", length = 32, nullable = false)
	@Enumerated(EnumType.STRING)
	private AuditoriaConsultaElementEnumDto element;

	/** Identificador de l'element consultat (document, tasca...), si n'hi ha. */
	@Column(name = "element_id", length = 255)
	private String elementId;

	@Column(name = "descripcio", length = 1024)
	private String descripcio;

	@Column(name = "origen", length = 32)
	@Enumerated(EnumType.STRING)
	private OrigenOperacioEnumDto origen;

	/** Nombre de consultes que resumeix una fila {@code RESUM_DIA} (null: una consulta). */
	@Column(name = "consultes")
	private Integer consultes;

	private static final long serialVersionUID = 1L;
}
