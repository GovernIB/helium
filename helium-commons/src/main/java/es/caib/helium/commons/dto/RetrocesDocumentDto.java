package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Un document que un retrocés pot tornar a una versió anterior: les versions que es poden triar i la que hi ha
 * seleccionada per defecte (la que hi havia en el punt de destí).
 */
@Getter
@Setter
public class RetrocesDocumentDto implements Serializable {

	/** Valor de l'opció "deixar la versió actual". */
	public static final String ACTUAL = "ACTUAL";

	private Long documentStoreId;
	private String codi;
	/** Versió actual (nom i data). */
	private String actual;
	/** Valor de l'opció seleccionada per defecte. */
	private String seleccionada;
	/** Motiu pel qual no es pot canviar de versió (signat, registrat, notificat), o null. */
	private String motiu;
	/** Avís (p. ex. el document s'ha modificat a l'Arxiu fora de Helium). */
	private String avis;
	private List<Opcio> opcions = new ArrayList<>();

	/** Una versió que es pot triar: {@link #ACTUAL} o l'id de l'operació (estat d'abans d'aquella operació). */
	@Getter
	@Setter
	@NoArgsConstructor
	@AllArgsConstructor
	public static class Opcio implements Serializable {
		private String valor;
		private String descripcio;
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
