package es.caib.helium.flowable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
import org.flowable.bpmn.model.MultiInstanceLoopCharacteristics;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;
import org.flowable.engine.impl.persistence.entity.ExecutionEntityManager;
import org.flowable.engine.impl.util.CommandContextUtil;
import org.flowable.engine.impl.util.ProcessDefinitionUtil;
import org.flowable.engine.impl.util.TaskHelper;
import org.flowable.engine.runtime.Execution;
import org.flowable.task.api.Task;
import org.flowable.task.service.impl.persistence.entity.TaskEntity;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Foto i restauració de l'estat de les activitats multiinstància per al retrocés ({@link EstatMotorFlowable}).
 *
 * <p>A Flowable, una multiinstància és una execució arrel amb una execució filla per instància (amb l'índex i
 * l'element de la col·lecció com a variables locals). En les paral·leles, les instàncies acabades queden com a filles
 * inactives fins que s'acaba tota l'activitat, i els comptadors es calculen a partir de les filles; en les
 * seqüencials hi ha una sola filla i els comptadors són variables de l'arrel.</p>
 *
 * <p>Per al moviment entre activitats, la multiinstància compta com un sol flux (l'arrel). Després del moviment,
 * {@link #restaurar} deixa les instàncies com eren a la foto: elimina les que sobren, marca com a acabades les que ho
 * estaven (sense executar-les) i torna a iniciar les que estaven en curs amb el seu índex i el seu element, sense
 * tornar a avaluar la col·lecció ({@code planContinueMultiInstanceOperation}).</p>
 *
 * <p>Només es recrea l'estat de les multiinstàncies de tasques (sense àmbit propi). Les de subprocessos incrustats o
 * activitats de crida només s'admeten si les seves instàncies no han canviat.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class MultiInstanciaFlowable {

	static final String NR_INSTANCIES = "nrOfInstances";
	static final String NR_COMPLETADES = "nrOfCompletedInstances";
	static final String NR_ACTIVES = "nrOfActiveInstances";
	private static final String INDEX_PER_DEFECTE = "loopCounter";
	private static final String MOTIU = "Retrocés de l'expedient";

	private final ProcessEngine processEngine;

	MultiInstanciaFlowable(ProcessEngine processEngine) {
		this.processEngine = processEngine;
	}

	static boolean esMultiinstancia(BpmnModel model, String activitatId) {
		return caracteristiques(model, activitatId) != null;
	}

	static boolean esArrel(Execution execucio) {
		return execucio instanceof ExecutionEntity && ((ExecutionEntity) execucio).isMultiInstanceRoot();
	}

	/** Índex de la instància de la tasca, si és d'una activitat multiinstància (si no, null). */
	Integer index(Task tasca, BpmnModel model) {
		MultiInstanceLoopCharacteristics caracteristiques = caracteristiques(model, tasca.getTaskDefinitionKey());
		if (caracteristiques == null || tasca.getExecutionId() == null) {
			return null;
		}
		return enter(processEngine.getRuntimeService().getVariableLocal(tasca.getExecutionId(), variableIndex(caracteristiques)));
	}

	/** Foto d'una multiinstància en curs a partir de la seva execució arrel. */
	EstatMotorDto.MultiInstancia foto(Execution arrel, List<Execution> totes, BpmnModel model) {
		Activity activitat = (Activity) model.getFlowElement(arrel.getActivityId());
		MultiInstanceLoopCharacteristics caracteristiques = activitat.getLoopCharacteristics();
		EstatMotorDto.MultiInstancia mi = new EstatMotorDto.MultiInstancia();
		mi.setActivitatId(arrel.getActivityId());
		mi.setExecucioId(arrel.getId());
		mi.setSequencial(caracteristiques.isSequential());
		mi.setAmbit(teAmbit(activitat));
		mi.setNrInstancies(enter(processEngine.getRuntimeService().getVariableLocal(arrel.getId(), NR_INSTANCIES)));
		if (mi.isSequencial()) {
			mi.setNrCompletades(enter(processEngine.getRuntimeService().getVariableLocal(arrel.getId(), NR_COMPLETADES)));
		}
		String variableIndex = variableIndex(caracteristiques);
		String variableElement = caracteristiques.getElementVariable();
		for (Execution fill : totes) {
			if (!arrel.getId().equals(fill.getParentId())) {
				continue;
			}
			EstatMotorDto.InstanciaMultiinstancia instancia = new EstatMotorDto.InstanciaMultiinstancia();
			Integer index = enter(processEngine.getRuntimeService().getVariableLocal(fill.getId(), variableIndex));
			instancia.setIndex(index != null ? index : -1);
			instancia.setActiva(((ExecutionEntity) fill).isActive());
			instancia.setExecucioId(fill.getId());
			if (variableElement != null && !variableElement.isEmpty()) {
				Object element = processEngine.getRuntimeService().getVariableLocal(fill.getId(), variableElement);
				if (element == null || esSimple(element)) {
					instancia.setElement(element);
				} else {
					instancia.setElementDesat(false);
				}
			}
			mi.getInstancies().add(instancia);
		}
		mi.getInstancies().sort(Comparator.comparingInt(EstatMotorDto.InstanciaMultiinstancia::getIndex));
		if (mi.isAmbit()) {
			mi.setFluxosInterns(fluxosInterns(arrel, totes, model));
		}
		return mi;
	}

	/**
	 * Comprova si es pot tornar a l'estat de les multiinstàncies de la foto.
	 *
	 * @param versio versió de la foto ({@link EstatMotorDto#getVersio()})
	 * @param desti activitats de la foto on ara no hi ha cap flux (el moviment hi crearà la multiinstància de nou)
	 * @param totes execucions actuals de la instància
	 * @return el motiu pel qual no es pot, o null
	 */
	String comprovar(
			int versio,
			EstatMotorDto.Instancia foto,
			List<String> desti,
			List<Execution> totes,
			BpmnModel model,
			String proces) {
		String prefix = "El procés " + proces + " no es pot tornar a l'estat de l'operació: ";
		if (versio < EstatMotorDto.VERSIO_ACTUAL) {
			for (String activitat : foto.getActivitats()) {
				if (esMultiinstancia(model, activitat)) {
					return prefix + "la foto és anterior al retrocés de les multiinstàncies i no té l'estat de les "
							+ "instàncies de l'activitat " + activitat + ".";
				}
			}
			return null;
		}
		for (EstatMotorDto.MultiInstancia mi : foto.getMultiinstancies()) {
			Execution arrel = desti.contains(mi.getActivitatId()) ? null : arrelActual(totes, mi);
			if (mi.isAmbit()) {
				if (arrel == null || !fluxosInterns(arrel, totes, model).equals(mi.getFluxosInterns())) {
					return prefix + "l'activitat " + mi.getActivitatId() + " és un subprocés multiinstància i no se'n "
							+ "pot recrear l'estat de les instàncies.";
				}
				continue;
			}
			for (EstatMotorDto.InstanciaMultiinstancia instancia : mi.getInstancies()) {
				if (!instancia.isActiva() || instancia.isElementDesat()) {
					continue;
				}
				Execution fill = arrel != null ? fill(arrel, totes, instancia.getIndex(), model) : null;
				if (fill == null || !((ExecutionEntity) fill).isActive()) {
					return prefix + "l'element de la instància " + instancia.getIndex() + " de l'activitat "
							+ mi.getActivitatId() + " no és un valor simple i no es pot tornar a iniciar.";
				}
			}
		}
		return null;
	}

	/** Deixa les instàncies de la multiinstància (de tasques) com eren a la foto. Es crida després del moviment. */
	void restaurar(String processInstanceId, EstatMotorDto.MultiInstancia mi) {
		if (mi.isAmbit()) {
			return;
		}
		processEngine.getManagementService().executeCommand(commandContext -> {
			ExecutionEntityManager execucions = CommandContextUtil.getExecutionEntityManager(commandContext);
			List<ExecutionEntity> arrels = execucions.findChildExecutionsByProcessInstanceId(processInstanceId)
				.stream()
				.filter(e -> mi.getActivitatId().equals(e.getActivityId()) && e.isMultiInstanceRoot())
				.collect(Collectors.toList());
			ExecutionEntity arrel = arrels.stream()
				.filter(e -> e.getId().equals(mi.getExecucioId()))
				.findFirst()
				.orElse(arrels.size() == 1 ? arrels.get(0) : null);
			if (arrel == null) {
				throw new IllegalStateException("No s'ha pogut tornar a l'estat de la multiinstància "
						+ mi.getActivitatId() + ": " + (arrels.isEmpty()
							? "el motor no l'ha creada (la col·lecció és buida?)."
							: "n'hi ha més d'una en curs."));
			}
			BpmnModel model = ProcessDefinitionUtil.getBpmnModel(arrel.getProcessDefinitionId());
			Activity activitat = (Activity) model.getFlowElement(mi.getActivitatId());
			MultiInstanceLoopCharacteristics caracteristiques = activitat.getLoopCharacteristics();
			Context context = new Context(commandContext, arrel, activitat, variableIndex(caracteristiques),
					caracteristiques.getElementVariable());
			if (caracteristiques.isSequential()) {
				restaurarSequencial(context, mi);
			} else {
				restaurarParallela(context, mi);
			}
			return null;
		});
	}

	private void restaurarParallela(Context context, EstatMotorDto.MultiInstancia mi) {
		Map<Integer, ExecutionEntity> perIndex = new HashMap<>();
		for (ExecutionEntity fill : context.execucions().findChildExecutionsByParentExecutionId(context.arrel.getId())) {
			Integer index = enter(fill.getVariableLocal(context.variableIndex));
			if (index == null || perIndex.containsKey(index)) {
				eliminar(context, fill);
			} else {
				perIndex.put(index, fill);
			}
		}
		for (EstatMotorDto.InstanciaMultiinstancia instancia : mi.getInstancies()) {
			ExecutionEntity fill = perIndex.remove(instancia.getIndex());
			if (instancia.isActiva()) {
				if (fill != null && fill.isActive()) {
					continue;
				}
				if (fill != null) {
					eliminar(context, fill);
				}
				iniciar(context, instancia);
			} else if (fill == null) {
				crearAcabada(context, instancia);
			} else if (fill.isActive()) {
				acabarSenseExecutar(context, fill);
			}
		}
		perIndex.values().forEach(fill -> eliminar(context, fill));
		context.arrel.setVariableLocal(NR_INSTANCIES, mi.getNrInstancies());
		context.arrel.setActive(false);
	}

	private void restaurarSequencial(Context context, EstatMotorDto.MultiInstancia mi) {
		EstatMotorDto.InstanciaMultiinstancia activa = mi.getInstancies().stream()
			.filter(EstatMotorDto.InstanciaMultiinstancia::isActiva)
			.findFirst()
			.orElseThrow(() -> new IllegalStateException(
					"La foto de la multiinstància " + mi.getActivitatId() + " no té cap instància en curs."));
		List<ExecutionEntity> fills = context.execucions().findChildExecutionsByParentExecutionId(context.arrel.getId());
		boolean igual = fills.size() == 1
				&& fills.get(0).isActive()
				&& Objects.equals(enter(fills.get(0).getVariableLocal(context.variableIndex)), activa.getIndex())
				&& Objects.equals(enter(context.arrel.getVariableLocal(NR_COMPLETADES)), mi.getNrCompletades())
				&& Objects.equals(enter(context.arrel.getVariableLocal(NR_INSTANCIES)), mi.getNrInstancies());
		if (igual) {
			return;
		}
		fills.forEach(fill -> eliminar(context, fill));
		context.arrel.setVariableLocal(NR_INSTANCIES, mi.getNrInstancies());
		context.arrel.setVariableLocal(NR_COMPLETADES, mi.getNrCompletades());
		context.arrel.setVariableLocal(NR_ACTIVES, 1);
		iniciar(context, activa);
	}

	/** Torna a iniciar la instància amb el seu índex i el seu element (no torna a avaluar la col·lecció). */
	private void iniciar(Context context, EstatMotorDto.InstanciaMultiinstancia instancia) {
		ExecutionEntity fill = context.execucions().createChildExecution(context.arrel);
		fill.setCurrentFlowElement(context.activitat);
		fill.setActive(true);
		fill.setScope(false);
		if (context.variableElement != null && !context.variableElement.isEmpty()) {
			fill.setVariableLocal(context.variableElement, instancia.getElement());
		}
		CommandContextUtil.getAgenda(context.commandContext)
			.planContinueMultiInstanceOperation(fill, context.arrel, instancia.getIndex());
	}

	/** Instància paral·lela acabada que ara no hi és: filla inactiva, com les que deixa Flowable. */
	private void crearAcabada(Context context, EstatMotorDto.InstanciaMultiinstancia instancia) {
		ExecutionEntity fill = context.execucions().createChildExecution(context.arrel);
		fill.setCurrentFlowElement(context.activitat);
		fill.setScope(false);
		fill.setVariableLocal(context.variableIndex, instancia.getIndex());
		if (context.variableElement != null && !context.variableElement.isEmpty() && instancia.getElement() != null) {
			fill.setVariableLocal(context.variableElement, instancia.getElement());
		}
		fill.setActive(false);
	}

	/** Marca com a acabada una instància paral·lela en curs sense executar-ne la sortida (en cancel·la la tasca). */
	private void acabarSenseExecutar(Context context, ExecutionEntity fill) {
		for (TaskEntity tasca : CommandContextUtil.getTaskService(context.commandContext).findTasksByExecutionId(fill.getId())) {
			TaskHelper.deleteTask(tasca, MOTIU, false, true, true);
		}
		// Els events de frontera (i els seus timers) pengen de la filla
		context.execucions().deleteChildExecutions(fill, MOTIU, false);
		CommandContextUtil.getActivityInstanceEntityManager(context.commandContext).recordActivityEnd(fill, MOTIU);
		fill.setActive(false);
	}

	private void eliminar(Context context, ExecutionEntity fill) {
		context.execucions().deleteChildExecutions(fill, MOTIU, false);
		context.execucions().deleteExecutionAndRelatedData(fill, MOTIU, false);
	}

	private Execution arrelActual(List<Execution> totes, EstatMotorDto.MultiInstancia mi) {
		List<Execution> arrels = totes.stream()
			.filter(e -> mi.getActivitatId().equals(e.getActivityId()) && esArrel(e))
			.collect(Collectors.toList());
		return arrels.stream()
			.filter(e -> e.getId().equals(mi.getExecucioId()))
			.findFirst()
			.orElse(arrels.size() == 1 ? arrels.get(0) : null);
	}

	private Execution fill(Execution arrel, List<Execution> totes, int index, BpmnModel model) {
		String variableIndex = variableIndex(caracteristiques(model, arrel.getActivityId()));
		return totes.stream()
			.filter(e -> arrel.getId().equals(e.getParentId()))
			.filter(e -> Objects.equals(enter(processEngine.getRuntimeService().getVariableLocal(e.getId(), variableIndex)), index))
			.findFirst()
			.orElse(null);
	}

	/**
	 * Activitats on esperen els fluxos de dins una multiinstància amb àmbit (ordenades; les acabades, marcades), per
	 * saber si l'estat de les instàncies ha canviat.
	 */
	private static List<String> fluxosInterns(Execution arrel, List<Execution> totes, BpmnModel model) {
		Map<String, Execution> perId = new HashMap<>();
		totes.forEach(e -> perId.put(e.getId(), e));
		List<Execution> descendents = totes.stream()
			.filter(e -> !e.getId().equals(arrel.getId()) && descendeix(e, arrel.getId(), perId))
			.filter(e -> {
				FlowElement element = e.getActivityId() != null ? model.getFlowElement(e.getActivityId()) : null;
				return !(element instanceof BoundaryEvent) && !(element instanceof StartEvent);
			})
			.collect(Collectors.toList());
		Set<String> pares = new HashSet<>();
		descendents.forEach(e -> pares.add(e.getParentId()));
		List<String> fluxos = new ArrayList<>();
		for (Execution e : descendents) {
			if (!pares.contains(e.getId()) && e.getActivityId() != null) {
				fluxos.add(e.getActivityId() + (((ExecutionEntity) e).isActive() ? "" : " (acabada)"));
			}
		}
		fluxos.sort(null);
		return fluxos;
	}

	static boolean descendeix(Execution execucio, String avantpassatId, Map<String, Execution> perId) {
		String pare = execucio.getParentId();
		while (pare != null) {
			if (pare.equals(avantpassatId)) {
				return true;
			}
			Execution seguent = perId.get(pare);
			pare = seguent != null ? seguent.getParentId() : null;
		}
		return false;
	}

	private static MultiInstanceLoopCharacteristics caracteristiques(BpmnModel model, String activitatId) {
		FlowElement element = activitatId != null ? model.getFlowElement(activitatId) : null;
		return element instanceof Activity ? ((Activity) element).getLoopCharacteristics() : null;
	}

	private static boolean teAmbit(Activity activitat) {
		return activitat instanceof SubProcess || activitat instanceof CallActivity;
	}

	private static String variableIndex(MultiInstanceLoopCharacteristics caracteristiques) {
		String variable = caracteristiques.getElementIndexVariable();
		return variable != null && !variable.isEmpty() ? variable : INDEX_PER_DEFECTE;
	}

	/** Valors que es poden desar a la foto (JSON) i recuperar amb el mateix tipus. */
	private static boolean esSimple(Object valor) {
		return valor instanceof String || valor instanceof Integer || valor instanceof Long
				|| valor instanceof Double || valor instanceof Boolean;
	}

	private static Integer enter(Object valor) {
		return valor instanceof Number ? ((Number) valor).intValue() : null;
	}

	private static class Context {
		private final CommandContext commandContext;
		private final ExecutionEntity arrel;
		private final Activity activitat;
		private final String variableIndex;
		private final String variableElement;

		private Context(
				CommandContext commandContext,
				ExecutionEntity arrel,
				Activity activitat,
				String variableIndex,
				String variableElement) {
			this.commandContext = commandContext;
			this.arrel = arrel;
			this.activitat = activitat;
			this.variableIndex = variableIndex;
			this.variableElement = variableElement;
		}

		private ExecutionEntityManager execucions() {
			return CommandContextUtil.getExecutionEntityManager(commandContext);
		}
	}

}
