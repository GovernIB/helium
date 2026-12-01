package es.caib.helium.flowable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.handler.HeliumBpmnHandler;

/**
 * Handler de prova que no depèn de cap motor de workflow. Guarda el que ha rebut a cada execució.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public class HandlerProva implements HeliumBpmnHandler {

	static final List<HandlerProva> EXECUCIONS = Collections.synchronizedList(new ArrayList<>());

	String text;
	String valorVariable;
	Integer numero;
	HeliumApi heliumApi;

	@Override
	public void execute(HeliumApi heliumApi) {
		this.heliumApi = heliumApi;
		EXECUCIONS.add(this);
		// El que desaria heliumApi.setDadaRetroces (la HeliumApi dels tests és un mock)
		es.caib.helium.logic.intf.bpmn.ExecucioHandler.actual().setDadaRetroces("execucio", String.valueOf(EXECUCIONS.size()));
	}

	public void setText(String text) {
		this.text = text;
	}

	public void setValorVariable(String valorVariable) {
		this.valorVariable = valorVariable;
	}

	public void setNumero(Integer numero) {
		this.numero = numero;
	}

}
