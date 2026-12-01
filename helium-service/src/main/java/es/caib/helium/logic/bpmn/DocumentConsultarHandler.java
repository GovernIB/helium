package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;

/**
 * Implementació del handler per a consultar la informació d'un document i desar-la a dins variables.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class DocumentConsultarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.DocumentConsultarHandler {

	private String document;
	private String varCsv;
	private String varUrl;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		heliumApi.documentConsultar(
			document,
            varCsv,
			varUrl);
	}

}
