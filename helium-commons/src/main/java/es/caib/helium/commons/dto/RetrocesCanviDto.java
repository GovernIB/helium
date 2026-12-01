package es.caib.helium.commons.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * Un canvi que farà un retrocés (previsualització).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RetrocesCanviDto {

	public enum Tipus { DADA, DOCUMENT, EXPEDIENT }

	public enum Estat {
		/** Es restaurarà el valor anterior. */
		RESTAURAR,
		/** El valor ha canviat després de l'operació: només es restaura si es força. */
		CONFLICTE,
		/** Variable o document marcat "No retrocedir valor": conserva el valor actual. */
		MANTINGUT,
		/** No es va poder guardar el valor anterior (massa gran, o contingut a l'Arxiu). */
		NO_RESTAURABLE
	}

	private Tipus tipus;
	/** Procés o tasca on és la dada (text per mostrar). */
	private String ambit;
	private String codi;
	private String valorActual;
	private String valorRestaurat;
	private Estat estat;
	private String motiu;

}
