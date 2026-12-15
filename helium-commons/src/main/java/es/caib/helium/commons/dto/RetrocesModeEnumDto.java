package es.caib.helium.commons.dto;

/**
 * Maneres de retrocedir una operació d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public enum RetrocesModeEnumDto {
	/** Desfà només els canvis de l'operació, si el valor actual encara és el que va deixar. */
	SELECTIU,
	/** Desfà l'operació i totes les posteriors i torna el procés al punt d'abans de l'operació. */
	TEMPORAL,
	/** Desfà un retrocés (torna a aplicar el que s'havia retrocedit). */
	REFER,
	/**
	 * Torna a un punt de retrocés: com {@link #TEMPORAL}, però des de qualsevol operació. El procés torna a la foto
	 * del motor de la primera operació desfeta que en té (tramitar una tasca, retrocedir-ne o refer); si cap no en
	 * té, no es mou.
	 */
	PUNT
}
