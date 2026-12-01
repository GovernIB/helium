/**
 *
 */
package es.caib.helium.back.command;

import java.util.Map;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;

import es.caib.helium.back.command.ExpedientTipusAccioCommand.Creacio;
import es.caib.helium.back.command.ExpedientTipusAccioCommand.Modificacio;
import es.caib.helium.back.validator.Codi;
import es.caib.helium.back.validator.ExpedientTipusAccio;
import es.caib.helium.commons.dto.AccioDto;
import es.caib.helium.commons.dto.AccioTipusEnumDto;
import lombok.extern.slf4j.Slf4j;

/**
 * Command per editar la informació de les accions dels tipus d'expedient
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@ExpedientTipusAccio(groups = {Creacio.class, Modificacio.class})
public class ExpedientTipusAccioCommand {


	private Long expedientTipusId;
	private Long definicioProcesId;
	private Long id;
	@NotEmpty(groups = {Creacio.class, Modificacio.class})
	@Size(max = 64, groups = {Creacio.class, Modificacio.class})
	@Codi(groups = {Creacio.class, Modificacio.class})
	private String codi;
	@NotEmpty(groups = {Creacio.class, Modificacio.class})
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String nom;
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String descripcio;

	@NotNull
	private AccioTipusEnumDto tipus;

	// Tipus handler del flux
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String defprocBpmKey;
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String bpmAction;

	// Tipus handler propi
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String handlerPropi;

	// Tipus handler predefinit Helium
	@Size(max = 255, groups = {Creacio.class, Modificacio.class})
	private String handlerPredefinit;

	// Dades del handler propi o predefinit
	private Map<String, String> handlerDades;

	// Tipus script
	@Size(max = 1024, groups = {Creacio.class, Modificacio.class})
	private String script;
	private String scriptRetroces;

	private boolean publica;
	private boolean oculta;
	@Size(max = 512, groups = {Creacio.class, Modificacio.class})
	private String rols;

	private boolean perEstats;

	public Long getExpedientTipusId() {
		return expedientTipusId;
	}
	public void setExpedientTipusId(Long expedientTipusId) {
		this.expedientTipusId = expedientTipusId;
	}
	public Long getDefinicioProcesId() {
		return definicioProcesId;
	}
	public void setDefinicioProcesId(Long definicioProcesId) {
		this.definicioProcesId = definicioProcesId;
	}
	public Long getId() {
		return id;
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
	public String getDescripcio() {
		return descripcio;
	}
	public void setDescripcio(String descripcio) {
		this.descripcio = descripcio;
	}
	public AccioTipusEnumDto getTipus() {
		return tipus;
	}
	public void setTipus(AccioTipusEnumDto tipus) {
		this.tipus = tipus;
	}
	public String getDefprocBpmKey() {
		return defprocBpmKey;
	}
	public void setDefprocBpmKey(String defprocBpmKey) {
		this.defprocBpmKey = defprocBpmKey;
	}
	public String getBpmAction() {
		return bpmAction;
	}
	public void setBpmAction(String bpmAction) {
		this.bpmAction = bpmAction;
	}
	public String getHandlerPropi() {
		return handlerPropi;
	}
	public void setHandlerPropi(String handlerPropi) {
		this.handlerPropi = handlerPropi;
	}
	public String getHandlerPredefinit() {
		return handlerPredefinit;
	}
	public void setHandlerPredefinit(String handlerPredefinit) {
		this.handlerPredefinit = handlerPredefinit;
	}
	public Map<String, String> getHandlerDades() {
		return handlerDades;
	}
	public void setHandlerDades(Map<String, String> handlerDades) {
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
	public String getRols() {
		return rols;
	}
	public void setRols(String rols) {
		this.rols = rols;
	}
	public boolean isPerEstats() {
		return perEstats;
	}
	public void setPerEstats(boolean perEstats) {
		this.perEstats = perEstats;
	}

	public static AccioDto asAccioDto(ExpedientTipusAccioCommand command) {
		AccioDto dto = new AccioDto();

		dto.setId(command.getId());
		dto.setCodi(command.getCodi());
		dto.setNom(command.getNom());
		dto.setTipus(command.getTipus());
		dto.setDefprocBpmKey(command.getDefprocBpmKey());
		dto.setBpmAction(command.getBpmAction());
		dto.setDescripcio(command.getDescripcio());
		switch(command.getTipus()) {
			case HANDLER_PROPI:
				dto.setHandlerClasse(command.getHandlerPropi());
				break;
			case HANDLER_PREDEFINIT:
				dto.setHandlerClasse(command.getHandlerPredefinit());
				break;
			default:
				break;
		}
		try {
			ObjectWriter ow = new ObjectMapper().writer().withDefaultPrettyPrinter();
			dto.setHandlerDades(
					ow.writeValueAsString(command.getHandlerDades()));
		} catch(Exception e) {
			/* L'error de conversió s'hauria d'haver detectat a la validació */
			dto.setHandlerDades("[{'error': 'Error convertint les dades a JSON'}]");
		}

		dto.setScript(command.getScript());
		dto.setScriptRetroces(command.getScriptRetroces() != null && !command.getScriptRetroces().trim().isEmpty()
				? command.getScriptRetroces()
				: null);
		dto.setPublica(command.isPublica());
		dto.setOculta(command.isOculta());
		dto.setRols(command.getRols());

		return dto;
	}

	public String getHandlerDadesJson() {
		String json = "[]";
    	if(handlerDades == null)
			return json;

		ObjectWriter ow = new ObjectMapper().writer().withDefaultPrettyPrinter();
		try {
			json = ow.writeValueAsString(handlerDades);
		} catch (JsonProcessingException e) {
			log.warn(e.getMessage());
		}
		return json;
	}

	public interface Creacio {}
	public interface Modificacio {}
}
