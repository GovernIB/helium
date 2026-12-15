package es.caib.helium.commons.dto;

import java.io.Serializable;

import lombok.Getter;
import lombok.Setter;

/**
 * Error de sintaxi d'un script Groovy (validació de l'editor d'scripts). Línies i columnes comencen per 1.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class ScriptErrorDto implements Serializable {

	private int linia;
	private int columna;
	private int liniaFi;
	private int columnaFi;
	private String missatge;
	/** Avís en lloc d'error (p. ex. variable que pot ser una dada de l'expedient a les tasques de script). */
	private boolean avis;

	private static final long serialVersionUID = 1L;
}
