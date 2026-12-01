package es.caib.helium.commons.dto;

/**
 * Des d'on s'ha fet una operació sobre un expedient (auditoria).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public enum OrigenOperacioEnumDto {
	/** Pantalles del backoffice (helium-back). */
	UI,
	/** API REST interna (helium-api-interna). */
	API_INTERNA,
	/** Serveis web externs. */
	WS,
	/** Execució massiva. */
	MASSIU,
	/** El sistema: timers, jobs asíncrons del motor i tasques programades. */
	SISTEMA,
	/** Processament d'anotacions de registre (Distribució). */
	DISTRIBUCIO
}
