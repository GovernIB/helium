package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import lombok.Getter;
import lombok.Setter;

/**
 * Resultat de verificar la integritat d'una cadena de segells de l'auditoria (la d'un expedient, d'un tipus
 * d'expedient, d'un entorn o la global).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class AuditoriaVerificacioDto implements Serializable {

	private String cadena;
	/** Expedient de la cadena, si n'és una d'expedient i encara existeix. */
	private Long expedientId;
	private String expedientNumero;
	private Date data;
	private boolean ok;
	private int filesVerificades;
	/** Files encara no segellades (es segellen cada minut): no es poden verificar però no són un error. */
	private long filesPendents;
	/** Files esborrades per la retenció final (no són un error). */
	private long filesPurgades;
	private Set<String> algorismes = new TreeSet<>();
	private List<String> errors = new ArrayList<>();

	private static final long serialVersionUID = 1L;
}
