package es.caib.helium.logic.bpmn;

import es.caib.helium.bpmn.handler.DadesRetroces;
import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;
import es.caib.helium.bpmn.handler.AbstractHeliumActionHandler;
import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;
import lombok.Setter;

/**
 * Implementació del handler per a modificar interessats d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
public class InteressatModificarHandler extends AbstractHeliumActionHandler implements es.caib.helium.disseny.handler.InteressatModificarHandler,
		HeliumBpmnHandlerRetrocedible {

	private String codi;
	private String nom;
	private String nif;
	private String dir3Codi;
	private String llinatge1;
	private String llinatge2;
	private String tipus;
	private String email;
	private String telefon;
	private String entregaPostal;
	private String entregaTipus;
	private String linia1;
	private String linia2;
	private String entregaDeh;
	private String entregaDehObligat;
	private String tipusDocIdent;
	private String direccio;
	private String pais;
	private String provincia;
	private String municipi;
	private String canalNotif;
	private String codiPostal;

	@Override
	public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
		InteressatRetroces.desarEstat(heliumApi, codi);
		heliumApi.interessatModificar(
			codi,
			nom,
			tipusDocIdent,
			nif,
			dir3Codi,
			llinatge1,
			llinatge2,
			tipus,
			email,
			telefon,
			asBoolean(entregaPostal),
			entregaTipus,
			linia1,
			linia2,
			asBoolean(entregaDeh),
			asBoolean(entregaDehObligat),
			direccio,
			pais,
			provincia,
			municipi,
			canalNotif,
			codiPostal);
	}

	/** En retrocedir, torna l'interessat als valors que tenia abans de modificar-lo. */
	@Override
	public void retrocedir(HeliumApi heliumApi, DadesRetroces dades) throws HeliumHandlerException {
		InteressatRetroces.restaurar(heliumApi, codi, dades);
	}

}
