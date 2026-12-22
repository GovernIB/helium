package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.DadesRetroces;
import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;

/**
 * Implementació del handler per a eliminar interessats d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
public class InteressatEliminarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.InteressatEliminarHandler,
		HeliumBpmnHandlerRetrocedible {

	private String codi;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		InteressatRetroces.desarEstat(heliumApi, codi);
		heliumApi.interessatEliminar(
			codi
		);
	}

	/** En retrocedir, torna a crear l'interessat eliminat amb els valors que tenia. */
	@Override
	public void retrocedir(HeliumApi heliumApi, DadesRetroces dades) throws HeliumHandlerException {
		InteressatRetroces.recrear(heliumApi, codi, dades);
	}

}
