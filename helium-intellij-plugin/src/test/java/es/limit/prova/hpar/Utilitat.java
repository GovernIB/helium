package es.limit.prova.hpar;

/** Fixture de PaquetHparTest: dependència de ProvaHandler amb una classe interna. */
public class Utilitat {

	String text() {
		return new Intern().toString();
	}

	static class Intern {
	}

}
