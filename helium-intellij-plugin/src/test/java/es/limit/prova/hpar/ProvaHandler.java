package es.limit.prova.hpar;

import java.util.List;

/** Fixture de PaquetHparTest: handler que depèn d'altres classes del projecte. */
public class ProvaHandler {

	private final Utilitat utilitat = new Utilitat();
	private List<Model> models;

	public String executar() {
		return utilitat.text() + models;
	}

}
