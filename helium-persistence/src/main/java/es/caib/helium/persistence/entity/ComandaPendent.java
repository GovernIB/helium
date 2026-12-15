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
 * Canvi d'una tasca pendent d'enviar a Comanda (outbox). Es desa dins la transacció que modifica la tasca i
 * l'envia en segon pla {@code ComandaCuaHelper} després de confirmar-la; si falla, es reintenta més tard.
 */
@Getter
@Setter
@Entity
@Table(name = "hel_comanda_pendent")
public class ComandaPendent implements Serializable {

	public enum Operacio { DESAR, ESBORRAR }

	@Id
	@GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hel_comanda_pendent_seq")
	@SequenceGenerator(name = "hel_comanda_pendent_seq", sequenceName = "hel_comanda_pendent_seq", allocationSize = 50)
	@Column(name = "id")
	private Long id;

	@Column(name = "tasca_id", length = 64, nullable = false)
	private String tascaId;

	@Enumerated(EnumType.STRING)
	@Column(name = "operacio", length = 16, nullable = false)
	private Operacio operacio;

	/** La tasca de Comanda en JSON (null si s'ha d'esborrar). */
	@Lob
	@Basic(fetch = FetchType.LAZY)
	@Column(name = "dades")
	private String dades;

	@Column(name = "data", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date data;

	/** S'incrementa a cada canvi: l'enviador només esborra o marca la fila si no ha canviat mentre l'enviava. */
	@Column(name = "versio", nullable = false)
	private int versio;

	@Column(name = "intents", nullable = false)
	private int intents;

	@Column(name = "proper_intent", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date properIntent;

	@Column(name = "error", length = 2000)
	private String error;

	private static final long serialVersionUID = 1L;
}
