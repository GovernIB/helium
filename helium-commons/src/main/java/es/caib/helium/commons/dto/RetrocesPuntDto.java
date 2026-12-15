package es.caib.helium.commons.dto;

import java.util.Date;

import lombok.Getter;
import lombok.Setter;

/**
 * Punt de retrocés amb nom d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RetrocesPuntDto {

	private Long id;
	private String nom;
	private Date data;
	private String usuari;
	/** USUARI o HANDLER. */
	private String origen;
	/** Cert: l'estat d'abans de l'operació; fals: el de just després. */
	private boolean abans;
	/** Operació on s'ancora (fila arrel de l'auditoria). */
	private Long logId;
	private String operacioDescripcio;
	private Date operacioData;
	/** Operació des de la qual es fa el retrocés temporal per tornar al punt; null si no s'hi pot tornar. */
	private Long retrocesLogId;
	/** Per què no s'hi pot tornar (si {@code retrocesLogId} és null). */
	private String motiu;
}
