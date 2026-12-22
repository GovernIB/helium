package es.caib.helium.commons.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Detall dels canvis d'una operació del registre de l'expedient: valor anterior i posterior de cada variable,
 * document o camp de l'expedient que va modificar.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RegistreCanvisDto {

	/** Operació (amb les accions incloses a {@code fills}). */
	private AuditoriaAccioDto operacio;
	private List<Canvi> canvis = new ArrayList<>();
	/** Efectes externs (handlers i scripts) de l'operació i què se'n fa en retrocedir. */
	private List<String> efectesExterns = new ArrayList<>();
	/** Avís general sobre els valors (p. ex. no s'han desat perquè el retrocés no és actiu o ja s'han purgat). */
	private String avis;

	@Getter
	@Setter
	public static class Canvi {
		private RetrocesCanviDto.Tipus tipus;
		/** Procés o tasca on és l'element (text per mostrar). */
		private String ambit;
		private String codi;
		/** Nom de la variable o del document, si es coneix. */
		private String nom;
		private String valorAnterior;
		private String valorNou;
		/** Observació sobre els valors (no desats, massa grans, canviats per un altre camí...). */
		private String nota;
	}

}
