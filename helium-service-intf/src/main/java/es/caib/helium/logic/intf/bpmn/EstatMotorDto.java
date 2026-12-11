package es.caib.helium.logic.intf.bpmn;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Foto de l'estat del motor d'un expedient (la instància de procés arrel i els seus subprocessos): on espera cada
 * flux i les tasques obertes amb la seva assignació. És neutra respecte del motor: el retrocés la desa abans d'una
 * operació i la fa servir per tornar el procés a aquell punt ({@code WorkflowEngineApi.restaurarEstatMotor}).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class EstatMotorDto implements Serializable {

	private List<Instancia> instancies = new ArrayList<>();

	public Instancia getInstancia(String processInstanceId) {
		return instancies.stream()
			.filter(i -> i.getProcessInstanceId().equals(processInstanceId))
			.findFirst()
			.orElse(null);
	}

	/** Una instància de procés en curs. */
	@Getter
	@Setter
	public static class Instancia implements Serializable {
		private String processInstanceId;
		private String processDefinitionId;
		/** Instància i activitat de crida del pare, si és un subprocés. */
		private String pareProcessInstanceId;
		private String pareActivitatId;
		private boolean suspesa;
		/** Activitats on esperen els fluxos (amb repeticions si n'hi ha més d'un a la mateixa activitat). */
		private List<String> activitats = new ArrayList<>();
		/**
		 * Execució (flux) de cada activitat, en el mateix ordre que {@link #activitats}. Serveix per aparellar fluxos i
		 * activitats en restaurar (moviments N→M). Buida a les fotos anteriors.
		 */
		private List<String> execucions = new ArrayList<>();
		private List<Tasca> tasques = new ArrayList<>();
		private static final long serialVersionUID = 1L;
	}

	/** Una tasca oberta i la seva assignació. */
	@Getter
	@Setter
	public static class Tasca implements Serializable {
		private String taskId;
		private String taskDefinitionKey;
		private String nom;
		private String assignee;
		private List<String> candidatsUsuaris = new ArrayList<>();
		private List<String> candidatsGrups = new ArrayList<>();
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
