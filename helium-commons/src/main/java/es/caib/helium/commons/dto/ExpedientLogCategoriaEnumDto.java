package es.caib.helium.commons.dto;

/**
 * Tipologia agrupada de les operacions del registre d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public enum ExpedientLogCategoriaEnumDto {
	TRAMITACIO,
	DADES,
	DOCUMENTS,
	EXPEDIENT,
	INTEGRACIO,
	EXECUCIO,
	TERMINIS,
	RETROCES,
	ADMINISTRACIO,
	INTERESSATS,
	/** Canvis al disseny dels tipus d'expedient i definicions de procés (sense expedient). */
	DISSENY,
	/** Canvis de permisos (sense expedient). */
	PERMISOS
}
