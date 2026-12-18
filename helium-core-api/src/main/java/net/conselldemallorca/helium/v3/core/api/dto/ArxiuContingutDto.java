/**
 * 
 */
package net.conselldemallorca.helium.v3.core.api.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Informació d'un contingut emmagatzemada a l'arxiu.
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public class ArxiuContingutDto implements Serializable {

	protected String identificador;
	protected String nom;
	protected ArxiuContingutTipusEnumDto tipus;
	protected List<ArxiuContingutDto> fills;

	public String getIdentificador() {
		return identificador;
	}
	public void setIdentificador(String identificador) {
		this.identificador = identificador;
	}
	public String getNom() {
		return nom;
	}
	public void setNom(String nom) {
		this.nom = nom;
	}
	public ArxiuContingutTipusEnumDto getTipus() {
		return tipus;
	}
	public void setTipus(ArxiuContingutTipusEnumDto tipus) {
		this.tipus = tipus;
	}
	public List<ArxiuContingutDto> getFills() {
		if (fills == null) {
			fills = new ArrayList<ArxiuContingutDto>();
		}
		return fills;
	}
	public void setFills(List<ArxiuContingutDto> fills) {
		this.fills = fills;
	}

	private static final long serialVersionUID = -2124829280908976623L;
}
