/**
 * 
 */
package es.caib.helium.commons.dto;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import es.caib.helium.commons.utils.ResumCanvis;


/**
 * DTO per als logs de l'expedient
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public class ExpedientLogDto {

	private Long id;
	private Date data;
	private String usuari;
	private String accioTipus;
	private String accioParams;
	private String estat;
	private String targetId;
	private String tokenName;
	
	private boolean targetTasca;
	private boolean targetProces;
	private boolean targetExpedient;

	// Auditoria
	private String categoria;
	private String origen;
	private String resultat;
	private String error;
	private String descripcio;
	private String resumCanvis;
	private Long operacioPareId;
	private Long execucioMassivaId;
	private String expedientNumero;
	/** Pantalla d'auditoria transversal: expedient i tipus de la fila. */
	private Long expedientId;
	private String expedientTipusNom;
	/** Pantalla d'auditoria transversal: el tipus de la fila és per estats (els noms d'acció no diuen "del procés"). */
	private boolean expedientPerEstats;
	/** Text de l'acció (per a les taules que es pinten al navegador). */
	private String accioText;
	private String processInstanceId;
	/** Operacions niades (p. ex. una acció executada dins una tasca). */
	private List<ExpedientLogDto> fills = new ArrayList<ExpedientLogDto>();

	// Retrocés
	/** Estat de la informació de retrocés (DISPONIBLE, RETROCEDIT, REFET, PARCIAL) o null si no en té. */
	private String retrocesEstat;
	/** Té foto del motor: es pot retrocedir fins aquí (mode temporal). */
	private boolean retrocesTemporal;
	/** Té efectes que no es poden desfer. */
	private boolean retrocesBloquejant;
	/** Operació de retrocés que l'ha desfet (si està retrocedida). */
	private Long retrocesLogId;



	public Long getId() {
		return id;
	}
	public void setId(Long id) {
		this.id = id;
	}
	public Date getData() {
		return data;
	}
	public void setData(Date data) {
		this.data = data;
	}
	public String getUsuari() {
		return usuari;
	}
	public void setUsuari(String usuari) {
		this.usuari = usuari;
	}
	public String getAccioTipus() {
		return accioTipus;
	}
	public void setAccioTipus(String accioTipus) {
		this.accioTipus = accioTipus;
	}
	public String getAccioParams() {
		if (accioParams != null)
			return accioParams.replaceAll(",", ", ");
		return null;
	}
	public void setAccioParams(String accioParams) {
		if(accioParams!=null){
			if(accioParams.length()>2047){
				this.accioParams = accioParams.substring(0, 2047);
			}else{
				this.accioParams = accioParams;
			}
		}
	}
	public String getEstat() {
		return estat;
	}
	public void setEstat(String estat) {
		this.estat = estat;
	}
	public String getTargetId() {
		return targetId;
	}
	public void setTargetId(String targetId) {
		this.targetId = targetId;
	}
	public String getTokenName() {
		return tokenName;
	}
	public void setTokenName(String tokenName) {
		this.tokenName = tokenName;
	}
	public boolean isTargetTasca() {
		return targetTasca;
	}
	public void setTargetTasca(boolean targetTasca) {
		this.targetTasca = targetTasca;
	}
	public boolean isTargetProces() {
		return targetProces;
	}
	public void setTargetProces(boolean targetProces) {
		this.targetProces = targetProces;
	}
	public boolean isTargetExpedient() {
		return targetExpedient;
	}
	public void setTargetExpedient(boolean targetExpedient) {
		this.targetExpedient = targetExpedient;
	}


	public String getCategoria() { return categoria; }
	public void setCategoria(String categoria) { this.categoria = categoria; }
	public String getOrigen() { return origen; }
	public void setOrigen(String origen) { this.origen = origen; }
	public String getResultat() { return resultat; }
	public void setResultat(String resultat) { this.resultat = resultat; }
	public String getError() { return error; }
	public void setError(String error) { this.error = error; }
	public String getDescripcio() { return descripcio; }
	public void setDescripcio(String descripcio) { this.descripcio = descripcio; }
	public String getResumCanvis() { return resumCanvis; }
	public void setResumCanvis(String resumCanvis) { this.resumCanvis = resumCanvis; }
	public Long getOperacioPareId() { return operacioPareId; }
	public void setOperacioPareId(Long operacioPareId) { this.operacioPareId = operacioPareId; }
	public Long getExecucioMassivaId() { return execucioMassivaId; }
	public void setExecucioMassivaId(Long execucioMassivaId) { this.execucioMassivaId = execucioMassivaId; }
	public String getExpedientNumero() { return expedientNumero; }
	public void setExpedientNumero(String expedientNumero) { this.expedientNumero = expedientNumero; }
	public String getProcessInstanceId() { return processInstanceId; }
	public void setProcessInstanceId(String processInstanceId) { this.processInstanceId = processInstanceId; }
	public List<ExpedientLogDto> getFills() { return fills; }
	public void setFills(List<ExpedientLogDto> fills) { this.fills = fills; }
	public String getRetrocesEstat() { return retrocesEstat; }
	public void setRetrocesEstat(String retrocesEstat) { this.retrocesEstat = retrocesEstat; }
	public boolean isRetrocesTemporal() { return retrocesTemporal; }
	public void setRetrocesTemporal(boolean retrocesTemporal) { this.retrocesTemporal = retrocesTemporal; }
	public boolean isRetrocesBloquejant() { return retrocesBloquejant; }
	public void setRetrocesBloquejant(boolean retrocesBloquejant) { this.retrocesBloquejant = retrocesBloquejant; }
	/**
	 * Nom de la tasca inicial de la definició de procés, si l'operació d'iniciar l'expedient l'ha completada (acció
	 * inclosa {@code TASCA_COMPLETAR}).
	 */
	public String getTascaInicial() {
		if (!"EXPEDIENT_INICIAR".equals(accioTipus)) {
			return null;
		}
		for (ExpedientLogDto fill : fills) {
			if ("TASCA_COMPLETAR".equals(fill.getAccioTipus())) {
				return fill.getDescripcio() != null ? fill.getDescripcio() : fill.getTargetId();
			}
		}
		return null;
	}

	public Long getRetrocesLogId() { return retrocesLogId; }
	public void setRetrocesLogId(Long retrocesLogId) { this.retrocesLogId = retrocesLogId; }
	public boolean isResultatError() { return "ERROR".equals(resultat); }
	public Long getExpedientId() { return expedientId; }
	public void setExpedientId(Long expedientId) { this.expedientId = expedientId; }
	public String getExpedientTipusNom() { return expedientTipusNom; }
	public String getAccioText() { return accioText; }
	public void setAccioText(String accioText) { this.accioText = accioText; }
	public void setExpedientTipusNom(String expedientTipusNom) { this.expedientTipusNom = expedientTipusNom; }
	public boolean isExpedientPerEstats() { return expedientPerEstats; }
	public void setExpedientPerEstats(boolean expedientPerEstats) { this.expedientPerEstats = expedientPerEstats; }
	/** Elements del resum de canvis (variables, documents i camps de l'expedient), per mostrar-los per separat. */
	public List<ResumCanvis.Element> getElementsCanvis() { return ResumCanvis.llegir(resumCanvis); }

}
