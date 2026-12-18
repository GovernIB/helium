package es.caib.helium.commons.dto;

/**
 * Informació d'un expedient que s'ha consultat (registre de consultes).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public enum AuditoriaConsultaElementEnumDto {
	/** Fitxa de l'expedient. */
	EXPEDIENT,
	/** Dades (variables) de l'expedient. */
	DADES,
	/** Llista de documents. */
	DOCUMENTS,
	/** Contingut d'un document (descàrrega o visualització). */
	DOCUMENT,
	/** Formulari d'una tasca. */
	TASCA,
	INTERESSATS,
	/** Registre (auditoria) de l'expedient. */
	REGISTRE,
	/**
	 * Resum d'un dia (expedient i usuari) de consultes més antigues que {@code AUDITORIA_CONSULTES_ARXIVAR_DIES}: el
	 * detall és en un bloc de l'auditoria arxivada.
	 */
	RESUM_DIA
}
