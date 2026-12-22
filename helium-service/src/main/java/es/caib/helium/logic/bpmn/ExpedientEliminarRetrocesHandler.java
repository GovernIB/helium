package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.handler.HeliumRetroces;

/**
 * Elimina la informació de retrocés de l'expedient. L'auditoria es conserva.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class ExpedientEliminarRetrocesHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.ExpedientEliminarRetrocesHandler {

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		heliumApi.expedientBuidarLogs();
	}

}
