package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Flux d'un expedient per flux (modal "Flux" de la pestanya Registre): les instàncies de procés de l'expedient (la
 * principal i els subprocessos, en curs o acabats) amb el diagrama BPMN de la seva definició i el recorregut que hi
 * ha fet el motor (activitats, també les transicions), per ordre.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class FluxExpedientDto implements Serializable {

	private Long expedientId;
	private String processInstanceId;
	/** S'ha purgat el detall de l'historial del motor: no hi ha recorregut. */
	private boolean historicPurgat;
	/** La instància principal primer i després els subprocessos, per data d'inici. */
	private List<Proces> processos = new ArrayList<Proces>();

	/** Instància de procés amb el seu recorregut. */
	@Getter
	@Setter
	public static class Proces implements Serializable {
		private String processInstanceId;
		/** Instància que l'ha cridada (activitat de crida); null per a la principal. */
		private String superProcessInstanceId;
		private String processDefinitionId;
		private String processDefinitionKey;
		private Integer processDefinitionVersion;
		private String nom;
		private Date inici;
		private Date fi;
		/** Diagrama BPMN de la definició (l'omple el servei; el motor no). */
		private String xml;
		/** Activitats del recorregut, per data d'inici i ordre dins la transacció. */
		private List<Activitat> activitats = new ArrayList<Activitat>();
	}

	/** Pas del motor per una activitat (tasca, esdeveniment, passarel·la, transició...). */
	@Getter
	@Setter
	public static class Activitat implements Serializable {
		private String id;
		/** Id de l'element del diagrama. */
		private String activityId;
		/** Tipus BPMN de Flowable: startEvent, userTask, serviceTask, exclusiveGateway, sequenceFlow, callActivity... */
		private String activityType;
		private String nom;
		private String executionId;
		private String taskId;
		private String assignee;
		/** Subprocés que ha iniciat (activitats de crida). */
		private String calledProcessInstanceId;
		private Date inici;
		/** Null mentre l'activitat està en curs. */
		private Date fi;
		/** Ordre dins la transacció (desempata les activitats amb la mateixa data d'inici). */
		private Integer ordre;
		/** S'ha tancat sense completar-se (p. ex. tasca cancel·lada en un retrocés o en moure el token). */
		private boolean cancelada;
		/**
		 * Tasca tramitada on es pot tornar: operació que la va tramitar amb la foto del motor («Retrocedir fins aquí» i
		 * «Tornar el flux aquí»). L'omple el servei, segons els permisos de retrocés.
		 */
		private Long retrocesAccioId;
		/** Sense foto del motor, però el flux és simple: només «Tornar el flux aquí» (per tasca). */
		private boolean tornarFlux;
	}

}
