package es.caib.helium.back.command;

import java.util.HashMap;
import java.util.Map;

/**
 * Paràmetres del retrocés i l'auditoria que un tipus d'expedient sobreescriu (nom de {@code RetrocesParametreEnumDto}
 * → valor; buit = el valor global).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public class RetrocesParametresCommand {

	private Map<String, String> valors = new HashMap<String, String>();

	public Map<String, String> getValors() {
		return valors;
	}
	public void setValors(Map<String, String> valors) {
		this.valors = valors;
	}

}
