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
	/** Activació del tipus d'expedient (els mateixos camps que el formulari del tipus); no s'usa per als globals. */
	private boolean ambRetroaccio;
	private boolean ambAuditoria = true;

	public Map<String, String> getValors() {
		return valors;
	}
	public void setValors(Map<String, String> valors) {
		this.valors = valors;
	}
	public boolean isAmbRetroaccio() {
		return ambRetroaccio;
	}
	public void setAmbRetroaccio(boolean ambRetroaccio) {
		this.ambRetroaccio = ambRetroaccio;
	}
	public boolean isAmbAuditoria() {
		return ambAuditoria;
	}
	public void setAmbAuditoria(boolean ambAuditoria) {
		this.ambAuditoria = ambAuditoria;
	}

}
