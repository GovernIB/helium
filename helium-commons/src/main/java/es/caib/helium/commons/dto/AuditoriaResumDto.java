package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.Date;

import lombok.Getter;
import lombok.Setter;

/**
 * Fila de l'índex resum de l'auditoria arxivada: operacions d'un usuari en un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class AuditoriaResumDto implements Serializable {

	private Long id;
	private Long expedientId;
	private Long expedientTipusId;
	private String expedientTipusNom;
	private String expedientNumero;
	private String usuari;
	private Date primeraData;
	private Date darreraData;
	private int operacions;
	private String categories;

	private static final long serialVersionUID = 1L;
}
