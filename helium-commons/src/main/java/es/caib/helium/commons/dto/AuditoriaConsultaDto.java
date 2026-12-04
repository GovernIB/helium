package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.Date;

import lombok.Getter;
import lombok.Setter;

/**
 * Una consulta registrada d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class AuditoriaConsultaDto implements Serializable {

	private Long id;
	private Date data;
	private String usuari;
	/** Null si l'expedient s'ha esborrat. */
	private Long expedientId;
	private Long expedientTipusId;
	private String expedientTipusNom;
	private String expedientNumero;
	private String element;
	private String elementId;
	private String descripcio;
	private String origen;

	private static final long serialVersionUID = 1L;
}
