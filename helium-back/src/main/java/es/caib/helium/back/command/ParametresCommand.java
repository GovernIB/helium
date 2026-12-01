/**
 * 
 */
package es.caib.helium.back.command;

import java.util.HashMap;
import java.util.Map;

/**
 * Command que representa el formulari d'administració de configuració paràmetres de l'aplicació.
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public class ParametresCommand {

	boolean propagarEsborratExpedients;
	private String nom;
	private String codi;
	private String descripcio;
	private String valor;
	private String fitxerMidaMaxim;
	/** Paràmetres del retrocés i l'auditoria (nom de {@code RetrocesParametreEnumDto} → valor; buit = per defecte). */
	private Map<String, String> valors = new HashMap<String, String>();
	/** Pestanya activa en desar (general, retroces o auditoria). */
	private String pestanya;
	
	
	public String getNom() {
		return nom;
	}
	public void setNom(String nom) {
		this.nom = nom;
	}
	public String getCodi() {
		return codi;
	}
	public void setCodi(String codi) {
		this.codi = codi;
	}
	public String getDescripcio() {
		return descripcio;
	}
	public void setDescripcio(String descripcio) {
		this.descripcio = descripcio;
	}
	public String getValor() {
		return valor;
	}
	public void setValor(String valor) {
		this.valor = valor;
	}
	public boolean isPropagarEsborratExpedients() {
		return propagarEsborratExpedients;
	}
	public void setPropagarEsborratExpedients(boolean propagarEsborratExpedients) {
		this.propagarEsborratExpedients = propagarEsborratExpedients;
	}
	public String getFitxerMidaMaxim() {
		return fitxerMidaMaxim;
	}
	public void setFitxerMidaMaxim(String fitxerMidaMaxim) {
		this.fitxerMidaMaxim = fitxerMidaMaxim;
	}
	public Map<String, String> getValors() {
		return valors;
	}
	public void setValors(Map<String, String> valors) {
		this.valors = valors;
	}
	public String getPestanya() {
		return pestanya;
	}
	public void setPestanya(String pestanya) {
		this.pestanya = pestanya;
	}

}
