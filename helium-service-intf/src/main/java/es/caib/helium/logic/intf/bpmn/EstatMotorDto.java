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

	/**
	 * Versió de la foto: 2 = amb l'estat de les multiinstàncies de tasques; 3 = també el de les de subprocessos
	 * (fluxos interns i instància de procés de cada instància). 0 a les anteriors.
	 */
	public static final int VERSIO_ACTUAL = 3;
	public static final int VERSIO_MULTIINSTANCIA_TASQUES = 2;

	private int versio;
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
		/**
		 * Activitats multiinstància en curs: a {@link #activitats} hi compten com un sol flux (l'execució arrel), i aquí
		 * es desa l'estat de les seves instàncies.
		 */
		private List<MultiInstancia> multiinstancies = new ArrayList<>();
		private List<Tasca> tasques = new ArrayList<>();
		private static final long serialVersionUID = 1L;
	}

	/** Estat d'una activitat multiinstància: quantes instàncies té i quines estan acabades. */
	@Getter
	@Setter
	public static class MultiInstancia implements Serializable {
		private String activitatId;
		/** Execució arrel de la multiinstància. */
		private String execucioId;
		private boolean sequencial;
		/** Subprocés incrustat o activitat de crida (cada instància té un recorregut propi). */
		private boolean ambit;
		private Integer nrInstancies;
		/** Instàncies acabades (només les seqüencials: en les paral·leles es compten a {@link #instancies}). */
		private Integer nrCompletades;
		private List<InstanciaMultiinstancia> instancies = new ArrayList<>();
		private static final long serialVersionUID = 1L;
	}

	/** Una instància d'una multiinstància. */
	@Getter
	@Setter
	public static class InstanciaMultiinstancia implements Serializable {
		private int index;
		private boolean activa;
		private String execucioId;
		/** Element de la col·lecció (variable d'element), si és un valor simple (text, número o booleà). */
		private Object element;
		/** Fals si l'element no és un valor simple i no s'ha pogut desar. */
		private boolean elementDesat = true;
		/** Subprocés incrustat: activitats on esperen els fluxos de dins la instància (ordenades; buida si és acabada). */
		private List<String> fluxos = new ArrayList<>();
		/** Activitat de crida: instància de procés del subprocés (si és en curs). */
		private String subprocesId;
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
		/** Índex de la instància, si la tasca és d'una activitat multiinstància. */
		private Integer index;
		private List<String> candidatsUsuaris = new ArrayList<>();
		private List<String> candidatsGrups = new ArrayList<>();
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
