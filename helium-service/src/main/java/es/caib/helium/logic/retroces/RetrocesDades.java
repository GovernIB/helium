package es.caib.helium.logic.retroces;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Contingut (JSON comprimit) del BLOB d'una operació a {@code hel_retroces_operacio}.
 *
 * <p>Format compacte: noms curts (els llargs s'accepten en llegir, {@link JsonAlias}) i sense els valors per
 * defecte; la foto del motor, a {@link EstatMotorJson}. No canviar mai un nom curt ja publicat.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class RetrocesDades {

	/** Valors anteriors, en l'ordre en què s'han modificat. */
	@JsonProperty("d") @JsonAlias("deltes")
	private List<RetrocesDelta> deltes = new ArrayList<>();
	/** Foto del motor d'abans de l'operació (només les que poden moure el procés). */
	@JsonProperty("m") @JsonAlias("motor")
	private EstatMotorDto motor;
	/** Efectes externs (handlers i scripts d'accions) i les seves compensacions. */
	@JsonProperty("c") @JsonAlias("compensacions")
	private List<RetrocesCompensacio> compensacions = new ArrayList<>();

	// Operacions de retrocés i de refer
	/** Operacions que ha retrocedit (o refet) aquesta, amb l'estat que tenien. */
	@JsonProperty("o") @JsonAlias("operacions")
	private List<OperacioAfectada> operacions = new ArrayList<>();
	/** Ha mogut el motor (retrocés temporal): refer-lo el torna a la foto. */
	@JsonProperty("mm") @JsonAlias("mouMotor")
	private boolean mouMotor;
	/** Tasques recreades en moure el motor: id de la foto → id nou. */
	@JsonProperty("tn") @JsonAlias("tasquesNoves")
	private Map<String, String> tasquesNoves = new LinkedHashMap<>();

	@Getter
	@Setter
	@NoArgsConstructor
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public static class OperacioAfectada {
		/** Id de hel_retroces_operacio. */
		private Long id;
		@JsonProperty("e") @JsonAlias("estatAnterior")
		private RetrocesOperacio.Estat estatAnterior;
		/** Abans es deia retrocesLogIdAnterior (s'accepta en llegir). */
		@JsonProperty("r") @JsonAlias({"retrocesAccioIdAnterior", "retrocesLogIdAnterior"})
		private Long retrocesAccioIdAnterior;

		public OperacioAfectada(Long id, RetrocesOperacio.Estat estatAnterior, Long retrocesAccioIdAnterior) {
			this.id = id;
			this.estatAnterior = estatAnterior;
			this.retrocesAccioIdAnterior = retrocesAccioIdAnterior;
		}
	}

}
