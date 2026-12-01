package es.caib.helium.commons.dto;

import java.io.Serializable;

/**
 * Objecte de domini que representa un document de la definició
 * de procés
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public class AccioDto extends HeretableDto implements Serializable {

	private static final long serialVersionUID = 1L;

	private Long id;
	private String codi;
	private String nom;
	private String descripcio;
	private AccioTipusEnumDto tipus;
	private String defprocBpmKey;
	private String bpmAction;
	private String handlerClasse;
	private String handlerDades;
	private String script;
	private String scriptRetroces;
	private boolean publica;
	private boolean oculta;
	private String rols;

	public Long getId() {
		return id;
	}

	public String getRols() {
		return rols;
	}

	public void setRols(String rols) {
		this.rols = rols;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCodi() {
		return codi;
	}

	public void setCodi(String codi) {
		this.codi = codi;
	}

	public String getNom() {
		return nom;
	}

	public void setNom(String nom) {
		this.nom = nom;
	}

	public boolean isPublica() {
		return publica;
	}

	public void setPublica(boolean publica) {
		this.publica = publica;
	}

	public boolean isOculta() {
		return oculta;
	}

	public void setOculta(boolean oculta) {
		this.oculta = oculta;
	}

	public String getBpmAction() {
		return bpmAction;
	}

	public void setBpmAction(String bpmAction) {
		this.bpmAction = bpmAction;
	}

	public String getDefprocBpmKey() {
		return defprocBpmKey;
	}

	public void setDefprocBpmKey(String defprocBpmKey) {
		this.defprocBpmKey = defprocBpmKey;
	}

	public String getDescripcio() {
		return descripcio;
	}

	public AccioTipusEnumDto getTipus() {
		return tipus;
	}
	public void setTipus(AccioTipusEnumDto tipus) {
		this.tipus = tipus;
	}

	public String getHandlerClasse() {
		return handlerClasse;
	}

	public void setHandlerClasse(String handlerClasse) {
		this.handlerClasse = handlerClasse;
	}

	public void setDescripcio(String descripcio) {
		this.descripcio = descripcio;
	}

	public String getHandlerDades() {
		return handlerDades;
	}

	public void setHandlerDades(String handlerDades) {
		this.handlerDades = handlerDades;
	}

	public String getScript() {
		return script;
	}

	public void setScript(String script) {
		this.script = script;
	}

	public String getScriptRetroces() {
		return scriptRetroces;
	}

	public void setScriptRetroces(String scriptRetroces) {
		this.scriptRetroces = scriptRetroces;
	}

	public String getHandler() {
		String handler;
		switch(this.tipus) {
		case ACCIO:
			handler = this.bpmAction;
			break;
		case HANDLER_PROPI:
		case HANDLER_PREDEFINIT:
			handler = this.getHandlerClasse();
			break;
		case SCRIPT:
		default:
			handler = "";
			break;
		}
		return handler;
	}
}
