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
import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowElementsContainer;
import org.flowable.bpmn.model.FlowNode;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.impl.util.CommandContextUtil;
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
 * <p>Un subprocés de la foto que ja ha arribat al seu event de fi es reactiva amb el mateix identificador quan el flux
 * del procés pare torna a l'activitat de crida ({@link ReactivacioProcessosFlowable}).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class EstatMotorFlowable {

	private final ProcessEngine processEngine;
	private final MultiInstanciaFlowable multiinstancia;
	private final ReactivacioProcessosFlowable reactivacio;

	EstatMotorFlowable(ProcessEngine processEngine) {
		this.processEngine = processEngine;
		this.reactivacio = new ReactivacioProcessosFlowable(processEngine);
		this.multiinstancia = new MultiInstanciaFlowable(processEngine, reactivacio);
	}

	EstatMotorDto foto(String rootProcessInstanceId) {
		ProcessInstance arrel = instanciaEnCurs(rootProcessInstanceId);
		if (arrel == null) {
			return null;
		}
		EstatMotorDto estat = new EstatMotorDto();
		estat.setVersio(EstatMotorDto.VERSIO_ACTUAL);
		afegirInstancia(estat, arrel, null, null, new HashMap<>());
		return estat;
	}

	List<String> comprovar(String rootProcessInstanceId, EstatMotorDto estat) {
		List<String> errors = new ArrayList<>();
		if (estat == null || estat.getInstancies().isEmpty()) {
			errors.add("No hi ha foto del procés per a aquesta operació.");
			return errors;
		}
		if (!rootProcessInstanceId.equals(estat.getInstancies().get(0).getProcessInstanceId())) {
			errors.add("La foto del motor no és d'aquest procés.");
			return errors;
		}
		Map<String, BpmnModel> models = new HashMap<>();
		// Instàncies de la foto que són en curs o que es reactivaran (la llista va de pares a fills; el procés principal,
		// si ha arribat al seu event de fi, també es reactiva)
		Set<String> disponibles = new HashSet<>();
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			ProcessInstance actual = instanciaEnCurs(instancia.getProcessInstanceId());
			if (actual == null) {
				EstatMotorDto.Instancia pare = instanciaFoto(estat, instancia.getPareProcessInstanceId());
				String motiu = reactivacio.comprovar(
						estat,
						instancia,
						disponibles,
						pare != null ? model(pare.getProcessDefinitionId(), models) : null);
				if (motiu == null) {
					// Es reactiva directament a les activitats de la foto: només cal comprovar-ne les multiinstàncies
					BpmnModel model = model(instancia.getProcessDefinitionId(), models);
					motiu = multiinstancia.comprovar(estat.getVersio(), instancia, instancia.getActivitats(), List.of(),
							model, instancia.getProcessInstanceId(), estat);
				}
				if (motiu != null) {
					errors.add(motiu);
				} else {
					disponibles.add(instancia.getProcessInstanceId());
				}
				continue;
			}
			disponibles.add(instancia.getProcessInstanceId());
			Moviment moviment = calcularMoviment(actual, instancia, estat, models);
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
		// El procés principal acabat es reactiva primer, directament a les activitats de la foto (i, si hi esperava cap
		// activitat de crida, també el subprocés)
		if (instanciaEnCurs(rootProcessInstanceId) == null) {
			EstatMotorDto.Instancia principal = estat.getInstancies().get(0);
			processEngine.getManagementService().executeCommand(commandContext -> {
				reactivacio.reactivar(commandContext, null, principal, estat);
				return null;
			});
		}
		// L'arrel primer: si surt d'una activitat de crida, el subprocés desapareix
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			// Un procés acabat ja s'ha reactivat en restaurar el seu pare (va abans a la llista)
			ProcessInstance actual = instanciaEnCurs(instancia.getProcessInstanceId());
			if (actual == null) {
				throw new IllegalStateException("No s'ha pogut reactivar el procés " + instancia.getProcessInstanceId() + ".");
			}
			Moviment moviment = calcularMoviment(actual, instancia, estat, models);
			if (moviment.error != null) {
				throw new IllegalStateException(moviment.error);
			}
			moviment.aplicar(processEngine, actual.getId(), model(actual.getProcessDefinitionId(), models), reactivacio, estat);
			// Les instàncies de les multiinstàncies, com eren a la foto (també si el flux no s'ha mogut)
			for (EstatMotorDto.MultiInstancia mi : instancia.getMultiinstancies()) {
				multiinstancia.restaurar(actual.getId(), mi, estat);
			}
			ProcessInstance despres = instanciaEnCurs(instancia.getProcessInstanceId());
			if (despres != null && despres.isSuspended() != instancia.isSuspesa()) {
				if (instancia.isSuspesa()) {
					processEngine.getRuntimeService().suspendProcessInstanceById(despres.getId());
				} else {
					processEngine.getRuntimeService().activateProcessInstanceById(despres.getId());
				}
			}
		}
		return restaurarTasques(estat, models);
	}

	/**
	 * Enllaça les tasques de la foto amb les actuals (pel {@code taskDefinitionKey} i, en les multiinstàncies, per
	 * l'índex de la instància) i en restaura l'assignació.
	 */
	private Map<String, String> restaurarTasques(EstatMotorDto estat, Map<String, BpmnModel> models) {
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
			BpmnModel model = model(instancia.getProcessDefinitionId(), models);
			List<Execution> totes = execucions(instanciaEnCurs(instancia.getProcessInstanceId()));
			Map<String, Integer> indexos = new HashMap<>();
			actuals.forEach(t -> indexos.put(t.getId(), multiinstancia.index(t, totes, model)));
			Set<String> usades = new HashSet<>();
			for (EstatMotorDto.Tasca tasca : instancia.getTasques()) {
				Task actual = actuals.stream()
					.filter(t -> t.getId().equals(tasca.getTaskId()))
					.findFirst()
					.orElse(null);
				if (actual == null) {
					actual = actuals.stream()
						.filter(t -> Objects.equals(t.getTaskDefinitionKey(), tasca.getTaskDefinitionKey()))
						.filter(t -> Objects.equals(indexos.get(t.getId()), tasca.getIndex()))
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
		BpmnModel model = model(processInstance.getProcessDefinitionId(), models);
		List<Execution> totes = execucions(processInstance);
		for (Execution flux : fluxosEnEspera(processInstance, totes, model)) {
			instancia.getActivitats().add(flux.getActivityId());
			instancia.getExecucions().add(flux.getId());
			if (MultiInstanciaFlowable.esArrel(flux)) {
				instancia.getMultiinstancies().add(multiinstancia.foto(flux, totes, model));
			}
		}
		List<Task> tasques = processEngine.getTaskService()
			.createTaskQuery()
			.processInstanceId(processInstance.getId())
			.list();
		for (Task task : tasques) {
			EstatMotorDto.Tasca tasca = new EstatMotorDto.Tasca();
			tasca.setTaskId(task.getId());
			tasca.setTaskDefinitionKey(task.getTaskDefinitionKey());
			tasca.setIndex(multiinstancia.index(task, totes, model));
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

	private List<Execution> execucions(ProcessInstance processInstance) {
		return processEngine.getRuntimeService()
			.createExecutionQuery()
			.processInstanceId(processInstance.getId())
			.list();
	}

	/**
	 * Execucions on espera el procés: les fulles de l'arbre d'execucions que són en una activitat. No compten les
	 * dels events de frontera ni les d'inici dels subprocessos d'event (Flowable les torna a crear en entrar a
	 * l'activitat). Les d'una passarel·la paral·lela que espera les altres branques sí que hi són. Una multiinstància
	 * compta com un sol flux, la seva execució arrel (l'estat de les instàncies va a part: {@link MultiInstanciaFlowable}).
	 */
	private List<Execution> fluxosEnEspera(ProcessInstance processInstance, List<Execution> totes, BpmnModel model) {
		Map<String, Execution> perId = new HashMap<>();
		totes.forEach(e -> perId.put(e.getId(), e));
		Set<String> arrelsMultiinstancia = totes.stream()
			.filter(MultiInstanciaFlowable::esArrel)
			.map(Execution::getId)
			.collect(Collectors.toSet());
		// Les execucions dels events de frontera pengen de la de l'activitat: no compten per saber si és una fulla
		List<Execution> execucions = totes
			.stream()
			.filter(e -> arrelsMultiinstancia.stream().noneMatch(arrel -> MultiInstanciaFlowable.descendeix(e, arrel, perId)))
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
			.filter(e -> !pares.contains(e.getId()) || arrelsMultiinstancia.contains(e.getId()))
			.sorted((e1, e2) -> e1.getActivityId().compareTo(e2.getActivityId()))
			.collect(Collectors.toList());
	}

	private Moviment calcularMoviment(
			ProcessInstance actual,
			EstatMotorDto.Instancia instancia,
			EstatMotorDto estat,
			Map<String, BpmnModel> models) {
		int versio = estat.getVersio();
		Moviment moviment = new Moviment();
		BpmnModel model = model(actual.getProcessDefinitionId(), models);
		List<Execution> totes = execucions(actual);
		List<Execution> fluxos = fluxosEnEspera(actual, totes, model);
		// Subprocessos de la foto (d'activitats de crida no multiinstància) que ja no són en curs: s'hi ha de tornar a
		// entrar per reactivar-los. Els fluxos que ara hi ha a l'activitat amb un altre subprocés no hi compten.
		Set<String> idsFoto = estat.getInstancies().stream()
			.map(EstatMotorDto.Instancia::getProcessInstanceId)
			.collect(Collectors.toSet());
		for (EstatMotorDto.Instancia fill : estat.getInstancies()) {
			if (actual.getId().equals(fill.getPareProcessInstanceId())
					&& model.getFlowElement(fill.getPareActivitatId()) instanceof CallActivity
					&& !ExecucionsFlowable.esMultiinstancia(model.getFlowElement(fill.getPareActivitatId()))
					&& instanciaEnCurs(fill.getProcessInstanceId()) == null) {
				moviment.reactivacions.computeIfAbsent(fill.getPareActivitatId(), a -> new ArrayList<>()).add(fill);
			}
		}
		Map<String, String> subprocessos = new HashMap<>();
		if (!moviment.reactivacions.isEmpty()) {
			for (ProcessInstance subproces : processEngine.getRuntimeService()
					.createProcessInstanceQuery()
					.superProcessInstanceId(actual.getId())
					.list()) {
				subprocessos.put(subproces.getSuperExecutionId(), subproces.getId());
			}
		}
		List<String> desti = new ArrayList<>(instancia.getActivitats());
		// Execució de cada activitat de destí a la foto (null a les fotos anteriors, que no la desaven)
		List<String> execucionsFoto = instancia.getExecucions() != null ? instancia.getExecucions() : List.of();
		List<String> execucionsDesti = new ArrayList<>();
		for (int i = 0; i < desti.size(); i++) {
			execucionsDesti.add(i < execucionsFoto.size() ? execucionsFoto.get(i) : null);
		}
		// Diferència de multiconjunts: els fluxos que ja són on han de ser no es toquen
		List<Execution> sobrants = new ArrayList<>();
		for (Execution flux : fluxos) {
			int index = desti.indexOf(flux.getActivityId());
			boolean ambAltreSubproces = moviment.reactivacions.containsKey(flux.getActivityId())
					&& !idsFoto.contains(subprocessos.get(flux.getId()));
			if (index >= 0 && !ambAltreSubproces) {
				desti.remove(index);
				execucionsDesti.remove(index);
			} else {
				sobrants.add(flux);
			}
		}
		String proces = actual.getProcessDefinitionKey() != null ? actual.getProcessDefinitionKey() : actual.getId();
		// Multiinstàncies: es comprova encara que no s'hagi de moure cap flux (pot haver canviat l'estat de les instàncies)
		moviment.error = multiinstancia.comprovar(versio, instancia, desti, totes, model, proces, estat);
		if (moviment.error != null || (sobrants.isEmpty() && desti.isEmpty())) {
			return moviment;
		}
		for (Map.Entry<String, List<EstatMotorDto.Instancia>> reactivacio : moviment.reactivacions.entrySet()) {
			long entrades = desti.stream().filter(reactivacio.getKey()::equals).count();
			if (entrades != reactivacio.getValue().size()) {
				moviment.error = "El procés " + proces + " no es pot tornar a l'estat de l'operació: no es pot saber "
						+ "quin subprocés s'ha de reactivar a l'activitat de crida " + reactivacio.getKey() + ".";
				return moviment;
			}
		}
		if (sobrants.isEmpty() || desti.isEmpty()) {
			moviment.error = "El procés " + proces + " no es pot tornar a l'estat de l'operació: caldria "
					+ (sobrants.isEmpty() ? "crear fluxos nous" : "eliminar fluxos") + " (" + descripcio(fluxos)
					+ " → " + instancia.getActivitats() + ").";
			return moviment;
		}
		if (sobrants.size() == 1 || desti.size() == 1) {
			moviment.grups.add(new Grup(
					sobrants.stream().map(Execution::getId).collect(Collectors.toList()),
					desti));
		} else {
			moviment.grups.addAll(aparellar(sobrants, desti, execucionsDesti, model));
		}
		return moviment;
	}

	/**
	 * Moviment N→M (N > 1 fluxos cap a M > 1 activitats): Flowable no el fa en un sol pas, es descompon en grups 1→1,
	 * 1→k i k→1 que s'apliquen junts. Cada flux s'aparella amb l'activitat de destí que li correspon, per ordre de
	 * preferència:
	 * <ol>
	 * <li>la mateixa execució que hi havia a la foto (és el mateix flux);</li>
	 * <li>l'historial del motor: l'execució del flux ha passat per l'activitat de destí;</li>
	 * <li>el graf: són al mateix àmbit (procés o subprocés incrustat) i una activitat porta a l'altra;</li>
	 * <li>el mateix àmbit;</li>
	 * <li>qualsevol (dins un mateix àmbit, els fluxos són intercanviables: l'estat final és el mateix).</li>
	 * </ol>
	 * Aparellar dins el mateix àmbit evita que Flowable tanqui i torni a obrir un subprocés incrustat. Els que sobren
	 * (si N ≠ M) s'afegeixen al grup amb què tenen més relació: k fluxos → 1 activitat o 1 flux → k activitats.
	 */
	private List<Grup> aparellar(
			List<Execution> sobrants,
			List<String> desti,
			List<String> execucionsDesti,
			BpmnModel model) {
		int n = sobrants.size();
		int m = desti.size();
		int[][] puntuacio = new int[n][m];
		Map<String, Set<String>> abast = new HashMap<>();
		for (int i = 0; i < n; i++) {
			Execution flux = sobrants.get(i);
			Set<String> historial = activitatsExecutades(flux);
			for (int j = 0; j < m; j++) {
				String activitat = desti.get(j);
				int p = 0;
				if (ambit(model, flux.getActivityId()).equals(ambit(model, activitat))) {
					p = 1;
					if (abast(model, activitat, abast).contains(flux.getActivityId())
							|| abast(model, flux.getActivityId(), abast).contains(activitat)) {
						p = 2;
					}
				}
				if (historial.contains(activitat)) {
					p = Math.max(p, 3);
				}
				if (flux.getId().equals(execucionsDesti.get(j))) {
					p = 4;
				}
				puntuacio[i][j] = p;
			}
		}
		// Aparellament voraç per nivells: primer les relacions més fortes
		int[] parellaFlux = new int[n];
		int[] parellaDesti = new int[m];
		java.util.Arrays.fill(parellaFlux, -1);
		java.util.Arrays.fill(parellaDesti, -1);
		for (int nivell = 4; nivell >= 0; nivell--) {
			for (int i = 0; i < n; i++) {
				if (parellaFlux[i] >= 0) {
					continue;
				}
				for (int j = 0; j < m; j++) {
					if (parellaDesti[j] < 0 && puntuacio[i][j] >= nivell) {
						parellaFlux[i] = j;
						parellaDesti[j] = i;
						break;
					}
				}
			}
		}
		List<Grup> grups = new ArrayList<>();
		if (n >= m) {
			// Un grup per activitat de destí; els fluxos que sobren s'hi ajunten (k→1)
			Map<Integer, Grup> perDesti = new LinkedHashMap<>();
			for (int j = 0; j < m; j++) {
				Grup grup = new Grup(new ArrayList<>(), new ArrayList<>(List.of(desti.get(j))));
				grup.execucions.add(sobrants.get(parellaDesti[j]).getId());
				perDesti.put(j, grup);
			}
			for (int i = 0; i < n; i++) {
				if (parellaFlux[i] < 0) {
					perDesti.get(millor(puntuacio[i])).execucions.add(sobrants.get(i).getId());
				}
			}
			grups.addAll(perDesti.values());
		} else {
			// Un grup per flux; les activitats que sobren s'hi afegeixen (1→k)
			Map<Integer, Grup> perFlux = new LinkedHashMap<>();
			for (int i = 0; i < n; i++) {
				Grup grup = new Grup(new ArrayList<>(List.of(sobrants.get(i).getId())), new ArrayList<>());
				grup.activitats.add(desti.get(parellaFlux[i]));
				perFlux.put(i, grup);
			}
			for (int j = 0; j < m; j++) {
				if (parellaDesti[j] < 0) {
					int[] columna = new int[n];
					for (int i = 0; i < n; i++) {
						columna[i] = puntuacio[i][j];
					}
					perFlux.get(millor(columna)).activitats.add(desti.get(j));
				}
			}
			grups.addAll(perFlux.values());
		}
		return grups;
	}

	private static int millor(int[] puntuacions) {
		int millor = 0;
		for (int k = 1; k < puntuacions.length; k++) {
			if (puntuacions[k] > puntuacions[millor]) {
				millor = k;
			}
		}
		return millor;
	}

	/** Activitats per on ha passat l'execució (historial del motor). */
	private Set<String> activitatsExecutades(Execution execucio) {
		return processEngine.getHistoryService()
			.createHistoricActivityInstanceQuery()
			.executionId(execucio.getId())
			.list()
			.stream()
			.map(HistoricActivityInstance::getActivityId)
			.collect(Collectors.toSet());
	}

	/** Àmbit de l'activitat: el subprocés incrustat que la conté o, si és al nivell del procés, cadena buida. */
	private static String ambit(BpmnModel model, String activitat) {
		FlowElement element = model.getFlowElement(activitat);
		FlowElementsContainer contenidor = element != null ? element.getParentContainer() : null;
		return contenidor instanceof SubProcess ? ((SubProcess) contenidor).getId() : "";
	}

	/** Elements als quals es pot arribar des de l'activitat seguint el graf (fluxos, events de frontera, subprocessos). */
	private static Set<String> abast(BpmnModel model, String activitat, Map<String, Set<String>> cache) {
		return cache.computeIfAbsent(activitat, id -> {
			Set<String> visitats = new HashSet<>();
			java.util.Deque<String> pendents = new java.util.ArrayDeque<>();
			pendents.add(id);
			while (!pendents.isEmpty()) {
				FlowElement element = model.getFlowElement(pendents.poll());
				if (!(element instanceof FlowNode)) {
					continue;
				}
				List<String> seguents = new ArrayList<>();
				FlowNode node = (FlowNode) element;
				node.getOutgoingFlows().forEach(f -> seguents.add(f.getTargetRef()));
				if (node instanceof Activity) {
					((Activity) node).getBoundaryEvents().forEach(b -> seguents.add(b.getId()));
				}
				if (node instanceof SubProcess) {
					((SubProcess) node).getFlowElements().stream()
						.filter(e -> e instanceof StartEvent)
						.forEach(e -> seguents.add(e.getId()));
				}
				if (node.getOutgoingFlows().isEmpty() && node.getParentContainer() instanceof SubProcess) {
					// Final d'un subprocés incrustat: continua per les sortides del subprocés
					((SubProcess) node.getParentContainer()).getOutgoingFlows().forEach(f -> seguents.add(f.getTargetRef()));
				}
				for (String seguent : seguents) {
					if (visitats.add(seguent)) {
						pendents.add(seguent);
					}
				}
			}
			return visitats;
		});
	}

	private static String descripcio(List<Execution> fluxos) {
		return fluxos.stream().map(Execution::getActivityId).collect(Collectors.toList()).toString();
	}

	private BpmnModel model(String processDefinitionId, Map<String, BpmnModel> models) {
		return models.computeIfAbsent(
			processDefinitionId,
			id -> processEngine.getRepositoryService().getBpmnModel(id));
	}

	private static EstatMotorDto.Instancia instanciaFoto(EstatMotorDto estat, String processInstanceId) {
		return processInstanceId == null
				? null
				: estat.getInstancies().stream()
					.filter(i -> processInstanceId.equals(i.getProcessInstanceId()))
					.findFirst()
					.orElse(null);
	}

	private ProcessInstance instanciaEnCurs(String processInstanceId) {
		return processEngine.getRuntimeService()
			.createProcessInstanceQuery()
			.processInstanceId(processInstanceId)
			.singleResult();
	}

	/** Grup d'un moviment: un flux cap a una o més activitats, o diversos fluxos cap a una activitat. */
	private static class Grup {
		private final List<String> execucions;
		private final List<String> activitats;

		private Grup(List<String> execucions, List<String> activitats) {
			this.execucions = execucions;
			this.activitats = activitats;
		}
	}

	/** Fluxos que s'han de moure i activitats on han d'anar, en grups que s'apliquen en un sol canvi d'estat. */
	private static class Moviment {
		private final List<Grup> grups = new ArrayList<>();
		/** Subprocessos acabats de la foto per activitat de crida, que es reactiven quan el flux hi entra. */
		private final Map<String, List<EstatMotorDto.Instancia>> reactivacions = new HashMap<>();
		private String error;

		private void aplicar(
				ProcessEngine processEngine,
				String processInstanceId,
				BpmnModel model,
				ReactivacioProcessosFlowable reactivacio,
				EstatMotorDto estat) {
			if (grups.isEmpty()) {
				return;
			}
			// De les multiinstàncies on s'entra només se'n crea l'arrel: les instàncies les crea MultiInstanciaFlowable
			List<String> multiinstancies = grups.stream()
				.flatMap(g -> g.activitats.stream())
				.filter(a -> MultiInstanciaFlowable.esMultiinstancia(model, a))
				.collect(Collectors.toList());
			ChangeActivityStateBuilder builder = processEngine.getRuntimeService()
				.createChangeActivityStateBuilder()
				.processInstanceId(processInstanceId);
			for (Grup grup : grups) {
				if (grup.execucions.size() == 1 && grup.activitats.size() == 1) {
					builder.moveExecutionToActivityId(grup.execucions.get(0), grup.activitats.get(0));
				} else if (grup.execucions.size() == 1) {
					builder.moveSingleExecutionToActivityIds(grup.execucions.get(0), grup.activitats);
				} else {
					builder.moveExecutionsToSingleActivityId(grup.execucions, grup.activitats.get(0));
				}
			}
			processEngine.getManagementService().executeCommand(commandContext -> {
				HeliumFlowableEngineAgenda.crearNomesArrelMultiinstancia(commandContext, multiinstancies);
				reactivacions.forEach((activitat, subprocessos) -> subprocessos.forEach(subproces ->
					HeliumFlowableEngineAgenda.substituirEntradaCrida(commandContext, activitat, execucio ->
						reactivacio.reactivar(CommandContextUtil.getCommandContext(), execucio, subproces, estat))));
				builder.changeState();
				return null;
			});
		}
	}

}
