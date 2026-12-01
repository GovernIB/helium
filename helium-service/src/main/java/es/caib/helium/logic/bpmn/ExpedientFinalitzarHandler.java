package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;

/**
 * Implementació del handler per a finalitzar un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class ExpedientFinalitzarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.ExpedientFinalitzarHandler {

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		heliumApi.expedientFinalitzar();
	}

}
