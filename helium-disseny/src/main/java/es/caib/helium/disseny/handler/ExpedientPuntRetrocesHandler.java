package es.caib.helium.disseny.handler;

/**
 * Handler que marca un punt de retrocés amb nom: l'estat de l'expedient just abans de l'operació on s'executa (per
 * exemple, posat just abans d'enviar a signar, "abans d'enviar a signar").
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface ExpedientPuntRetrocesHandler {
	void setNom(String nom);
}
