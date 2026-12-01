package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.Date;

import lombok.Getter;
import lombok.Setter;

/**
 * Filtre de la consulta del registre (auditoria) d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RegistreFiltreDto implements Serializable {

	private String usuari;
	private ExpedientLogCategoriaEnumDto categoria;
	private OrigenOperacioEnumDto origen;
	/** OK o ERROR. */
	private String resultat;
	private Date dataInici;
	private Date dataFi;

	private static final long serialVersionUID = 1L;
}
