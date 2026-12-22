package es.caib.helium.logic.retroces;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Format JSON compacte de la foto del motor ({@link EstatMotorDto}) dins la informació de retrocés
 * ({@link RetrocesDades}), amb mix-ins de Jackson perquè el DTO (helium-service-intf) no depengui de Jackson.
 *
 * <p>Cada camp s'escriu amb un nom curt i no s'escriu si té el valor per defecte (buit, {@code false}, null, o
 * {@code elementDesat=true}). Els noms llargs es continuen acceptant en llegir ({@link JsonAlias}), de manera que la
 * informació desada abans es llegeix igual. No canviar mai un nom curt ja publicat: les dades desades el fan servir.</p>
 */
final class EstatMotorJson {

	private EstatMotorJson() {}

	/** Registra els mix-ins al mapper de la informació de retrocés. */
	static ObjectMapper registrar(ObjectMapper mapper) {
		return mapper
			.addMixIn(EstatMotorDto.class, Estat.class)
			.addMixIn(EstatMotorDto.Instancia.class, Instancia.class)
			.addMixIn(EstatMotorDto.MultiInstancia.class, MultiInstancia.class)
			.addMixIn(EstatMotorDto.InstanciaMultiinstancia.class, InstanciaMultiinstancia.class)
			.addMixIn(EstatMotorDto.Tasca.class, Tasca.class);
	}

	@JsonInclude(JsonInclude.Include.NON_DEFAULT)
	abstract static class Estat {
		@JsonProperty("v") @JsonAlias("versio") int versio;
		@JsonProperty("i") @JsonAlias("instancies") List<EstatMotorDto.Instancia> instancies;
	}

	@JsonInclude(JsonInclude.Include.NON_DEFAULT)
	abstract static class Instancia {
		@JsonProperty("p") @JsonAlias("processInstanceId") String processInstanceId;
		@JsonProperty("d") @JsonAlias("processDefinitionId") String processDefinitionId;
		@JsonProperty("pp") @JsonAlias("pareProcessInstanceId") String pareProcessInstanceId;
		@JsonProperty("pa") @JsonAlias("pareActivitatId") String pareActivitatId;
		@JsonProperty("s") @JsonAlias("suspesa") boolean suspesa;
		@JsonProperty("a") @JsonAlias("activitats") List<String> activitats;
		@JsonProperty("e") @JsonAlias("execucions") List<String> execucions;
		@JsonProperty("m") @JsonAlias("multiinstancies") List<EstatMotorDto.MultiInstancia> multiinstancies;
		@JsonProperty("t") @JsonAlias("tasques") List<EstatMotorDto.Tasca> tasques;
	}

	@JsonInclude(JsonInclude.Include.NON_DEFAULT)
	abstract static class MultiInstancia {
		@JsonProperty("a") @JsonAlias("activitatId") String activitatId;
		@JsonProperty("e") @JsonAlias("execucioId") String execucioId;
		@JsonProperty("s") @JsonAlias("sequencial") boolean sequencial;
		@JsonProperty("b") @JsonAlias("ambit") boolean ambit;
		@JsonProperty("n") @JsonAlias("nrInstancies") Integer nrInstancies;
		@JsonProperty("c") @JsonAlias("nrCompletades") Integer nrCompletades;
		@JsonProperty("i") @JsonAlias("instancies") List<EstatMotorDto.InstanciaMultiinstancia> instancies;
	}

	@JsonInclude(JsonInclude.Include.NON_DEFAULT)
	abstract static class InstanciaMultiinstancia {
		@JsonProperty("x") @JsonAlias("index") int index;
		@JsonProperty("a") @JsonAlias("activa") boolean activa;
		@JsonProperty("e") @JsonAlias("execucioId") String execucioId;
		@JsonProperty("el") @JsonAlias("element") Object element;
		@JsonProperty("ed") @JsonAlias("elementDesat") boolean elementDesat;
		@JsonProperty("f") @JsonAlias("fluxos") List<String> fluxos;
		@JsonProperty("sp") @JsonAlias("subprocesId") String subprocesId;
	}

	@JsonInclude(JsonInclude.Include.NON_DEFAULT)
	abstract static class Tasca {
		@JsonProperty("id") @JsonAlias("taskId") String taskId;
		@JsonProperty("k") @JsonAlias("taskDefinitionKey") String taskDefinitionKey;
		@JsonProperty("n") @JsonAlias("nom") String nom;
		@JsonProperty("u") @JsonAlias("assignee") String assignee;
		@JsonProperty("x") @JsonAlias("index") Integer index;
		@JsonProperty("cu") @JsonAlias("candidatsUsuaris") List<String> candidatsUsuaris;
		@JsonProperty("cg") @JsonAlias("candidatsGrups") List<String> candidatsGrups;
	}

}
