package es.caib.helium.persistence.fitxers;

/**
 * Unes dades que són al sistema de fitxers no es poden llegir: el fitxer no hi és, la propietat de l'arrel no està
 * configurada o el contingut no correspon al hash desat.
 */
public class FitxerNoDisponibleException extends RuntimeException {

	private final String fitxer;

	public FitxerNoDisponibleException(String fitxer, String motiu) {
		super("No es pot llegir el fitxer " + fitxer + ": " + motiu);
		this.fitxer = fitxer;
	}

	public String getFitxer() {
		return fitxer;
	}

	private static final long serialVersionUID = 1L;
}
