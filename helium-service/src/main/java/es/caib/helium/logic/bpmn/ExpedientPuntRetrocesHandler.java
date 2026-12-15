package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.handler.HeliumRetroces;
import lombok.Setter;

/**
 * Marca un punt de retrocés amb nom amb l'estat de l'expedient just abans de l'operació en curs.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class ExpedientPuntRetrocesHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.ExpedientPuntRetrocesHandler {

	private String nom;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		if (nom == null || nom.trim().isEmpty()) {
			throw new HeliumHandlerException("Cal indicar el nom del punt de retrocés");
		}
		heliumApi.expedientPuntRetroces(nom);
	}

}
