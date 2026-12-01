package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;

/**
 * Implementació del handler per a aturar la tramitació d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class ExpedientAturarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.ExpedientAturarHandler {

	private String motiu;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		heliumApi.expedientAturar(
			motiu
		);
	}

}
