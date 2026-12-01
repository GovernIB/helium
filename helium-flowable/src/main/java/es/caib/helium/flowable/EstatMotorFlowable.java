package es.caib.helium.flowable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.flowable.bpmn.model.Activity;
import org.flowable.bpmn.model.BoundaryEvent;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.runtime.ChangeActivityStateBuilder;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.identitylink.api.IdentityLink;
import org.flowable.identitylink.api.IdentityLinkType;
import org.flowable.task.api.Task;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Foto i restauració de l'estat del motor d'un expedient per al retrocés ({@link EstatMotorDto}).
 *
 * <p>La restauració fa servir {@code ChangeActivityStateBuilder}: mou els fluxos sense tornar a executar les
 * activitats del mig. Quan un flux surt d'una activitat de crida, Flowable elimina el subprocés; quan entra a una
 * tasca, en crea una de nova (amb un id nou), que s'enllaça amb la de la foto pel seu {@code taskDefinitionKey}.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class EstatMotorFlowable {

	private final ProcessEngine processEngine;

	EstatMotorFlowable(ProcessEngine processEngine) {
		this.processEngine = processEngine;
	}

	EstatMotorDto foto(String rootProcessInstanceId) {
		ProcessInstance arrel = instanciaEnCurs(rootProcessInstanceId);
		if (arrel == null) {
			return null;
		}
		EstatMotorDto estat = new EstatMotorDto();
		afegirInstancia(estat, arrel, null, null, new HashMap<>());
		return estat;
	}

	List<String> comprovar(String rootProcessInstanceId, EstatMotorDto estat) {
		List<String> errors = new ArrayList<>();
		if (estat == null || estat.getInstancies().isEmpty()) {
			errors.add("No hi ha foto del procés per a aquesta operació.");
			return errors;
		}
		if (instanciaEnCurs(rootProcessInstanceId) == null) {
			errors.add("El procés de l'expedient ha finalitzat: el motor no permet reactivar-lo.");
			return errors;
		}
		Map<String, BpmnModel> models = new HashMap<>();
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			ProcessInstance actual = instanciaEnCurs(instancia.getProcessInstanceId());
			if (actual == null) {
				errors.add("El subprocés " + instancia.getProcessInstanceId() + " ha finalitzat: no es pot tornar a "
						+ "l'estat que tenia.");
				continue;
			}
			Moviment moviment = calcularMoviment(actual, instancia, models);
			if (moviment.error != null) {
				errors.add(moviment.error);
			}
		}
		return errors;
	}

	Map<String, String> restaurar(String rootProcessInstanceId, EstatMotorDto estat) {
		List<String> errors = comprovar(rootProcessInstanceId, estat);
		if (!errors.isEmpty()) {
			throw new IllegalStateException(String.join(" ", errors));
		}
		Map<String, BpmnModel> models = new HashMap<>();
		// L'arrel primer: si surt d'una activitat de crida, el subprocés desapareix
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			ProcessInstance actual = instanciaEnCurs(instancia.getProcessInstanceId());
			if (actual == null) {
				continue;
			}
			Moviment moviment = calcularMoviment(actual, instancia, models);
			if (moviment.error != null) {
				throw new IllegalStateException(moviment.error);
			}
			moviment.aplicar(processEngine, actual.getId());
			ProcessInstance despres = instanciaEnCurs(instancia.getProcessInstanceId());
			if (despres != null && despres.isSuspended() != instancia.isSuspesa()) {
				if (instancia.isSuspesa()) {
					processEngine.getRuntimeService().suspendProcessInstanceById(despres.getId());
				} else {
					processEngine.getRuntimeService().activateProcessInstanceById(despres.getId());
				}
			}
		}
		return restaurarTasques(estat);
	}

	/** Enllaça les tasques de la foto amb les actuals i en restaura l'assignació. */
	private Map<String, String> restaurarTasques(EstatMotorDto estat) {
		Map<String, String> tasquesNoves = new LinkedHashMap<>();
		Set<String> ids = new HashSet<>();
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			instancia.getTasques().forEach(t -> ids.add(t.getTaskId()));
		}
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			if (instanciaEnCurs(instancia.getProcessInstanceId()) == null) {
				continue;
			}
			List<Task> actuals = processEngine.getTaskService()
				.createTaskQuery()
				.processInstanceId(instancia.getProcessInstanceId())
				.list();
			Set<String> usades = new HashSet<>();
			for (EstatMotorDto.Tasca tasca : instancia.getTasques()) {
				Task actual = actuals.stream()
					.filter(t -> t.getId().equals(tasca.getTaskId()))
					.findFirst()
					.orElse(null);
				if (actual == null) {
					actual = actuals.stream()
						.filter(t -> Objects.equals(t.getTaskDefinitionKey(), tasca.getTaskDefinitionKey()))
						.filter(t -> !ids.contains(t.getId()) && !usades.contains(t.getId()))
						.findFirst()
						.orElse(null);
					if (actual == null) {
						continue;
					}
					tasquesNoves.put(tasca.getTaskId(), actual.getId());
				}
				usades.add(actual.getId());
				restaurarAssignacio(actual, tasca);
			}
		}
		return tasquesNoves;
	}

	private void restaurarAssignacio(Task actual, EstatMotorDto.Tasca tasca) {
		if (!Objects.equals(actual.getAssignee(), tasca.getAssignee())) {
			processEngine.getTaskService().setAssignee(actual.getId(), tasca.getAssignee());
		}
		Set<String> usuaris = new HashSet<>();
		Set<String> grups = new HashSet<>();
		for (IdentityLink link : processEngine.getTaskService().getIdentityLinksForTask(actual.getId())) {
			if (!IdentityLinkType.CANDIDATE.equals(link.getType())) {
				continue;
			}
			if (link.getUserId() != null) {
				usuaris.add(link.getUserId());
				if (!tasca.getCandidatsUsuaris().contains(link.getUserId())) {
					processEngine.getTaskService().deleteCandidateUser(actual.getId(), link.getUserId());
				}
			}
			if (link.getGroupId() != null) {
				grups.add(link.getGroupId());
				if (!tasca.getCandidatsGrups().contains(link.getGroupId())) {
					processEngine.getTaskService().deleteCandidateGroup(actual.getId(), link.getGroupId());
				}
			}
		}
		for (String usuari : tasca.getCandidatsUsuaris()) {
			if (!usuaris.contains(usuari)) {
				processEngine.getTaskService().addCandidateUser(actual.getId(), usuari);
			}
		}
		for (String grup : tasca.getCandidatsGrups()) {
			if (!grups.contains(grup)) {
				processEngine.getTaskService().addCandidateGroup(actual.getId(), grup);
			}
		}
	}

	private void afegirInstancia(
			EstatMotorDto estat,
			ProcessInstance processInstance,
			String pareProcessInstanceId,
			String pareActivitatId,
			Map<String, BpmnModel> models) {
		EstatMotorDto.Instancia instancia = new EstatMotorDto.Instancia();
		instancia.setProcessInstanceId(processInstance.getId());
		instancia.setProcessDefinitionId(processInstance.getProcessDefinitionId());
		instancia.setPareProcessInstanceId(pareProcessInstanceId);
		instancia.setPareActivitatId(pareActivitatId);
		instancia.setSuspesa(processInstance.isSuspended());
		fluxosEnEspera(processInstance, models).forEach(e -> instancia.getActivitats().add(e.getActivityId()));
		List<Task> tasques = processEngine.getTaskService()
			.createTaskQuery()
			.processInstanceId(processInstance.getId())
			.list();
		for (Task task : tasques) {
			EstatMotorDto.Tasca tasca = new EstatMotorDto.Tasca();
			tasca.setTaskId(task.getId());
			tasca.setTaskDefinitionKey(task.getTaskDefinitionKey());
			tasca.setNom(task.getName());
			tasca.setAssignee(task.getAssignee());
			for (IdentityLink link : processEngine.getTaskService().getIdentityLinksForTask(task.getId())) {
				if (IdentityLinkType.CANDIDATE.equals(link.getType())) {
					if (link.getUserId() != null) {
						tasca.getCandidatsUsuaris().add(link.getUserId());
					}
					if (link.getGroupId() != null) {
						tasca.getCandidatsGrups().add(link.getGroupId());
					}
				}
			}
			instancia.getTasques().add(tasca);
		}
		estat.getInstancies().add(instancia);
		List<ProcessInstance> subprocessos = processEngine.getRuntimeService()
			.createProcessInstanceQuery()
			.superProcessInstanceId(processInstance.getId())
			.list();
		for (ProcessInstance subprocess : subprocessos) {
			String activitat = null;
			if (subprocess.getSuperExecutionId() != null) {
				Execution superExecution = processEngine.getRuntimeService()
					.createExecutionQuery()
					.executionId(subprocess.getSuperExecutionId())
					.singleResult();
				activitat = superExecution != null ? superExecution.getActivityId() : null;
			}
			afegirInstancia(estat, subprocess, processInstance.getId(), activitat, models);
		}
	}

	/**
	 * Execucions on espera el procés: les fulles de l'arbre d'execucions que són en una activitat. No compten les
	 * dels events de frontera ni les d'inici dels subprocessos d'event (Flowable les torna a crear en entrar a
	 * l'activitat). Les d'una passarel·la paral·lela que espera les altres branques sí que hi són.
	 */
	private List<Execution> fluxosEnEspera(ProcessInstance processInstance, Map<String, BpmnModel> models) {
		BpmnModel model = model(processInstance.getProcessDefinitionId(), models);
		// Les execucions dels events de frontera pengen de la de l'activitat: no compten per saber si és una fulla
		List<Execution> execucions = processEngine.getRuntimeService()
			.createExecutionQuery()
			.processInstanceId(processInstance.getId())
			.list()
			.stream()
			.filter(e -> {
				FlowElement element = e.getActivityId() != null ? model.getFlowElement(e.getActivityId()) : null;
				return !(element instanceof BoundaryEvent) && !(element instanceof StartEvent);
			})
			.collect(Collectors.toList());
		Set<String> pares = execucions.stream()
			.map(Execution::getParentId)
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		return execucions.stream()
			.filter(e -> !e.getId().equals(e.getProcessInstanceId()))
			.filter(e -> e.getActivityId() != null)
			.filter(e -> !pares.contains(e.getId()))
			.sorted((e1, e2) -> e1.getActivityId().compareTo(e2.getActivityId()))
			.collect(Collectors.toList());
	}

	private Moviment calcularMoviment(
			ProcessInstance actual,
			EstatMotorDto.Instancia instancia,
			Map<String, BpmnModel> models) {
		Moviment moviment = new Moviment();
		List<Execution> fluxos = fluxosEnEspera(actual, models);
		List<String> desti = new ArrayList<>(instancia.getActivitats());
		// Diferència de multiconjunts: els fluxos que ja són on han de ser no es toquen
		List<Execution> sobrants = new ArrayList<>();
		for (Execution flux : fluxos) {
			if (!desti.remove(flux.getActivityId())) {
				sobrants.add(flux);
			}
		}
		moviment.execucions = sobrants.stream().map(Execution::getId).collect(Collectors.toList());
		moviment.activitats = desti;
		if (sobrants.isEmpty() && desti.isEmpty()) {
			return moviment;
		}
		String proces = actual.getProcessDefinitionKey() != null ? actual.getProcessDefinitionKey() : actual.getId();
		if (sobrants.isEmpty() || desti.isEmpty()) {
			moviment.error = "El procés " + proces + " no es pot tornar a l'estat de l'operació: caldria "
					+ (sobrants.isEmpty() ? "crear fluxos nous" : "eliminar fluxos") + " (" + descripcio(fluxos)
					+ " → " + instancia.getActivitats() + ").";
			return moviment;
		}
		if (sobrants.size() > 1 && desti.size() > 1) {
			moviment.error = "El procés " + proces + " no es pot tornar a l'estat de l'operació: el motor no permet "
					+ "moure diversos fluxos a diverses activitats alhora (" + descripcio(sobrants) + " → " + desti
					+ ").";
			return moviment;
		}
		BpmnModel model = model(actual.getProcessDefinitionId(), models);
		for (String activitat : concatenar(sobrants.stream().map(Execution::getActivityId).collect(Collectors.toList()), desti)) {
			FlowElement element = model.getFlowElement(activitat);
			if (element instanceof Activity && ((Activity) element).getLoopCharacteristics() != null) {
				moviment.error = "El procés " + proces + " no es pot tornar a l'estat de l'operació: l'activitat "
						+ activitat + " és multiinstància.";
				return moviment;
			}
		}
		return moviment;
	}

	private static List<String> concatenar(List<String> a, List<String> b) {
		List<String> resultat = new ArrayList<>(a);
		resultat.addAll(b);
		return resultat;
	}

	private static String descripcio(List<Execution> fluxos) {
		return fluxos.stream().map(Execution::getActivityId).collect(Collectors.toList()).toString();
	}

	private BpmnModel model(String processDefinitionId, Map<String, BpmnModel> models) {
		return models.computeIfAbsent(
			processDefinitionId,
			id -> processEngine.getRepositoryService().getBpmnModel(id));
	}

	private ProcessInstance instanciaEnCurs(String processInstanceId) {
		return processEngine.getRuntimeService()
			.createProcessInstanceQuery()
			.processInstanceId(processInstanceId)
			.singleResult();
	}

	/** Fluxos que s'han de moure i activitats on han d'anar. */
	private static class Moviment {
		private List<String> execucions = new ArrayList<>();
		private List<String> activitats = new ArrayList<>();
		private String error;

		private void aplicar(ProcessEngine processEngine, String processInstanceId) {
			if (execucions.isEmpty() && activitats.isEmpty()) {
				return;
			}
			ChangeActivityStateBuilder builder = processEngine.getRuntimeService()
				.createChangeActivityStateBuilder()
				.processInstanceId(processInstanceId);
			if (execucions.size() == 1 && activitats.size() == 1) {
				builder.moveExecutionToActivityId(execucions.get(0), activitats.get(0));
			} else if (execucions.size() == 1) {
				builder.moveSingleExecutionToActivityIds(execucions.get(0), activitats);
			} else {
				builder.moveExecutionsToSingleActivityId(execucions, activitats.get(0));
			}
			builder.changeState();
		}
	}

}
