package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.Date;

import lombok.Getter;
import lombok.Setter;

/**
 * Filtre de la consulta d'auditoria transversal (tots els expedients dels tipus que l'usuari administra).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class AuditoriaFiltreDto implements Serializable {

	private Long expedientTipusId;
	private String usuari;
	private String expedientNumero;
	private ExpedientLogCategoriaEnumDto categoria;
	private OrigenOperacioEnumDto origen;
	/** OK o ERROR. */
	private String resultat;
	private Date dataInici;
	/** Inclosa (fins al final del dia). */
	private Date dataFi;
	/** Només les operacions (no les accions incloses en una operació). */
	private boolean nomesOperacions = true;

	private static final long serialVersionUID = 1L;
}
