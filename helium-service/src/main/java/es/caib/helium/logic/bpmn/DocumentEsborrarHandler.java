package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;

import lombok.Setter;

/**
 * Implementació del handler per a esborrar un document de l'expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class DocumentEsborrarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.DocumentEsborrarHandler {

	private String documentCodi;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		heliumApi.deleteDocument(
			documentCodi
		);
	}

}
