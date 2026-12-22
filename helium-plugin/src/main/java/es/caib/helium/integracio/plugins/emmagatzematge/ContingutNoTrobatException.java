package es.caib.helium.integracio.plugins.emmagatzematge;

/** La ruta demanada no existeix a l'emmagatzematge extern. */
public class ContingutNoTrobatException extends EmmagatzematgeException {

	public ContingutNoTrobatException(String ruta) {
		super("No existeix " + ruta);
	}

	private static final long serialVersionUID = 1L;
}
