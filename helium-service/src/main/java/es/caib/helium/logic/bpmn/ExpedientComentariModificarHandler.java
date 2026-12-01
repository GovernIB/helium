package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.HeliumRetroces;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementació del handler per a modificar el comentari de l'expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@Slf4j
@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
public class ExpedientComentariModificarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.ExpedientComentariModificarHandler {

	private String comentari;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		log.debug("Inici execució handler modificació comentari expedient");
		try {
			heliumApi.expedientComentariModificar(
				comentari
			);
		} catch (Exception ex) {
			throw new HeliumHandlerException("Error al modificar l'expedient", ex);
		}
		log.debug("Handler modificació de comentari finalitzat amb èxit");
	}
}
