package es.caib.helium.integracio.plugins.emmagatzematge;

/** Error de l'emmagatzematge extern ({@link EmmagatzematgePlugin}). */
public class EmmagatzematgeException extends RuntimeException {

	public EmmagatzematgeException(String missatge) {
		super(missatge);
	}

	public EmmagatzematgeException(String missatge, Throwable causa) {
		super(missatge, causa);
	}

	private static final long serialVersionUID = 1L;
}
