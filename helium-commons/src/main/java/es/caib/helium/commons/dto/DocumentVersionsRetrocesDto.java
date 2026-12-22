package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Versions anteriors d'un document conservades per la informació de retrocés (pestanya Documents): es poden
 * descarregar i restaurar mentre no es purgui la informació de retrocés.
 */
@Getter
@Setter
public class DocumentVersionsRetrocesDto implements Serializable {

	private Long documentStoreId;
	private String codi;
	/** Versió actual (nom i data). */
	private String actual;
	/** Per què no es pot restaurar cap versió (signat, registrat, notificat, retrocés inactiu...), o null. */
	private String motiu;
	private List<Versio> versions = new ArrayList<>();

	/** Estat del document d'abans d'una operació. */
	@Getter
	@Setter
	public static class Versio implements Serializable {
		/** Operació (log) d'abans de la qual és la versió. */
		private Long accioId;
		private Date data;
		private String usuari;
		/** Operació que la va substituir. */
		private String operacio;
		private String arxiuNom;
		/** Versió de l'Arxiu, si n'és una. */
		private String arxiuVersio;
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
