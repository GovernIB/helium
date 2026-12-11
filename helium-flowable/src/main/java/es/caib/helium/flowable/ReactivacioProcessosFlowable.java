package es.caib.helium.flowable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.CallActivity;
import org.flowable.bpmn.model.EventSubProcess;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowElementsContainer;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.SubProcess;
import org.flowable.common.engine.impl.identity.Authentication;
import org.flowable.common.engine.impl.interceptor.CommandContext;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.impl.persistence.CountingExecutionEntity;
import org.flowable.engine.impl.persistence.entity.ActivityInstanceEntity;
import org.flowable.engine.impl.persistence.entity.ExecutionEntity;
import org.flowable.engine.impl.persistence.entity.ExecutionEntityManager;
import org.flowable.engine.impl.persistence.entity.HistoricProcessInstanceEntity;
import org.flowable.engine.impl.util.CommandContextUtil;
import org.flowable.engine.impl.util.ProcessDefinitionUtil;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.flowable.variable.service.HistoricVariableService;
import org.flowable.variable.service.impl.persistence.entity.HistoricVariableInstanceEntity;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;

/**
 * Reactivació, per al retrocés, d'un subprocés (activitat de crida) o del procés principal de l'expedient que ja ha
 * arribat al seu event de fi.
 *
 * <p>Flowable esborra les dades d'execució d'una instància acabada i no té cap API per reobrir-la. Aquí es torna a
 * crear la instància amb el <b>mateix</b> {@code processInstanceId} (Flowable el respecta si ja ve informat en
 * inserir-la), penjada de l'execució de l'activitat de crida (si és un subprocés), i s'hi posen els fluxos directament a
 * les activitats de la foto, sense executar l'inici del procés ni les activitats anteriors. Com que l'identificador és
 * el mateix, les dades de l'expedient, els documents, les fotos i el registre del procés hi continuen lligats (el del
 * procés principal és {@code Expedient.processInstanceId}).</p>
 *
 * <p>Desfer la finalització de l'expedient (data de fi, arxiu) és cosa de Helium ({@code RetrocesExecucioHelper}).</p>
 *
 * <ul>
 * <li>Historial: la instància històrica es torna a obrir (sense data de fi) en lloc de crear-ne una altra, que
 * tindria la mateixa clau.</li>
 * <li>Variables del motor (no les dades de l'expedient): es recuperen de l'historial les del procés, amb el valor
 * que tenien en acabar.</li>
 * <li>Activitats de crida en espera dins el subprocés: els seus subprocessos també es reactiven (recursivament).
 * Multiinstàncies: només se'n crea l'arrel, i {@link MultiInstanciaFlowable} en restaura les instàncies després.</li>
 * </ul>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class ReactivacioProcessosFlowable {

	private final ProcessEngine processEngine;

	ReactivacioProcessosFlowable(ProcessEngine processEngine) {
		this.processEngine = processEngine;
	}

	/**
	 * Comprova si es pot reactivar un procés de la foto que ara no és en curs: el principal (sense pare) o un
	 * subprocés.
	 *
	 * @param disponibles instàncies de la foto que són en curs o que es reactivaran (les anteriors de la llista)
	 * @return el motiu pel qual no es pot, o null
	 */
	String comprovar(EstatMotorDto estat, EstatMotorDto.Instancia foto, Set<String> disponibles, BpmnModel modelPare) {
		boolean principal = foto.getPareProcessInstanceId() == null;
		String prefix = principal
				? "El procés de l'expedient ha finalitzat i no es pot reactivar: "
				: "El subprocés " + foto.getProcessInstanceId() + " ha finalitzat i no es pot reactivar: ";
		HistoricProcessInstance historica = processEngine.getHistoryService()
			.createHistoricProcessInstanceQuery()
			.processInstanceId(foto.getProcessInstanceId())
			.singleResult();
		if (principal) {
			// Només si ha arribat al seu event de fi: si s'ha esborrat (o no n'hi ha historial) no és el mateix cas
			if (historica == null || historica.getEndTime() == null || historica.getDeleteReason() != null) {
				return prefix + "no consta que hagi arribat al seu event de fi.";
			}
		} else {
			if (!disponibles.contains(foto.getPareProcessInstanceId()) || modelPare == null) {
				return prefix + "el procés que el va cridar tampoc no és en curs.";
			}
			FlowElement crida = foto.getPareActivitatId() != null ? modelPare.getFlowElement(foto.getPareActivitatId()) : null;
			if (!(crida instanceof CallActivity)) {
				return prefix + "no se sap des de quina activitat de crida es va iniciar.";
			}
		}
		if (processEngine.getRepositoryService()
				.createProcessDefinitionQuery()
				.processDefinitionId(foto.getProcessDefinitionId())
				.count() == 0) {
			return prefix + "la seva definició de procés ja no existeix.";
		}
		BpmnModel model = processEngine.getRepositoryService().getBpmnModel(foto.getProcessDefinitionId());
		Map<String, Integer> fills = new HashMap<>();
		for (EstatMotorDto.Instancia fill : filles(estat, foto)) {
			fills.merge(fill.getPareActivitatId(), 1, Integer::sum);
		}
		for (String activitat : foto.getActivitats()) {
			FlowElement element = model.getFlowElement(activitat);
			if (element == null) {
				return prefix + "l'activitat " + activitat + " ja no existeix.";
			}
			FlowElementsContainer contenidor = element.getParentContainer();
			while (contenidor instanceof SubProcess) {
				if (contenidor instanceof EventSubProcess) {
					return prefix + "l'activitat " + activitat + " és dins el subprocés d'event "
							+ ((SubProcess) contenidor).getId() + ".";
				}
				contenidor = ((SubProcess) contenidor).getParentContainer();
			}
			if (element instanceof CallActivity && !ExecucionsFlowable.esMultiinstancia(element)) {
				// El subprocés que hi esperava també s'ha de reactivar: ha de ser a la foto
				Integer disponiblesCrida = fills.get(activitat);
				if (disponiblesCrida == null || disponiblesCrida == 0) {
					return prefix + "no hi ha a la foto el subprocés de l'activitat de crida " + activitat + ".";
				}
				fills.put(activitat, disponiblesCrida - 1);
			}
		}
		return null;
	}

	/**
	 * Reactiva el procés de la foto amb els fluxos de la foto: el principal ({@code execucioCrida} null) o un subprocés,
	 * penjat de l'execució de l'activitat de crida. S'ha de cridar dins una comanda de Flowable; les activitats
	 * s'executen en acabar la comanda.
	 */
	void reactivar(CommandContext commandContext, ExecutionEntity execucioCrida, EstatMotorDto.Instancia foto, EstatMotorDto estat) {
		ProcessDefinition definicio = ProcessDefinitionUtil.getProcessDefinition(foto.getProcessDefinitionId());
		Process proces = ProcessDefinitionUtil.getProcess(foto.getProcessDefinitionId());
		BpmnModel model = ProcessDefinitionUtil.getBpmnModel(foto.getProcessDefinitionId());
		HistoricProcessInstanceEntity historica = CommandContextUtil.getHistoricProcessInstanceEntityManager(commandContext)
			.findById(foto.getProcessInstanceId());
		ExecutionEntityManager execucions = CommandContextUtil.getExecutionEntityManager(commandContext);

		ExecutionEntity instancia = execucions.create();
		// Amb l'id ja informat, Flowable no en genera cap de nou en inserir-la
		instancia.setId(foto.getProcessInstanceId());
		if (execucioCrida != null) {
			instancia.setTenantId(execucioCrida.getTenantId());
		} else if (historica != null) {
			instancia.setTenantId(historica.getTenantId());
		}
		boolean comptadors = execucioCrida != null
				? execucioCrida instanceof CountingExecutionEntity && ((CountingExecutionEntity) execucioCrida).isCountEnabled()
				: org.flowable.engine.impl.util.CountingEntityUtil.isExecutionRelatedEntityCountEnabledGlobally();
		if (comptadors) {
			((CountingExecutionEntity) instancia).setCountEnabled(true);
		}
		instancia.setProcessDefinitionId(definicio.getId());
		instancia.setProcessDefinitionKey(definicio.getKey());
		instancia.setProcessDefinitionName(definicio.getName());
		instancia.setProcessDefinitionVersion(definicio.getVersion());
		instancia.setDeploymentId(definicio.getDeploymentId());
		if (execucioCrida != null) {
			instancia.setSuperExecution(execucioCrida);
			instancia.setRootProcessInstanceId(execucioCrida.getRootProcessInstanceId());
		} else {
			instancia.setRootProcessInstanceId(foto.getProcessInstanceId());
		}
		instancia.setScope(true);
		instancia.setStartActivityId(historica != null ? historica.getStartActivityId() : null);
		instancia.setStartUserId(historica != null ? historica.getStartUserId() : Authentication.getAuthenticatedUserId());
		instancia.setStartTime(historica != null ? historica.getStartTime() : new Date());
		instancia.setBusinessKey(historica != null ? historica.getBusinessKey() : null);
		instancia.setName(historica != null ? historica.getName() : null);
		execucions.insert(instancia, false);
		instancia.setProcessInstanceId(instancia.getId());
		if (execucioCrida != null) {
			execucioCrida.setSubProcessInstance(instancia);
		}

		if (historica != null) {
			historica.setEndTime(null);
			historica.setDurationInMillis(null);
			historica.setDeleteReason(null);
			historica.setEndActivityId(null);
		}
		ActivityInstanceEntity activitatCrida = execucioCrida != null
				? CommandContextUtil.getActivityInstanceEntityManager(commandContext).findUnfinishedActivityInstance(execucioCrida)
				: null;
		if (activitatCrida != null) {
			activitatCrida.setCalledProcessInstanceId(instancia.getId());
			CommandContextUtil.getProcessEngineConfiguration(commandContext)
				.getHistoryManager()
				.updateHistoricActivityInstance(activitatCrida);
		}
		restaurarIniciador(commandContext, instancia, proces);
		ExecucionsFlowable.processarEventSubprocessos(commandContext, instancia, proces);

		// Fluxos a les activitats de la foto
		List<String> multiinstancies = foto.getActivitats().stream()
			.filter(a -> ExecucionsFlowable.esMultiinstancia(model.getFlowElement(a)))
			.collect(Collectors.toList());
		HeliumFlowableEngineAgenda.crearNomesArrelMultiinstancia(commandContext, multiinstancies);
		Map<String, Deque<EstatMotorDto.Instancia>> fills = new HashMap<>();
		for (EstatMotorDto.Instancia fill : filles(estat, foto)) {
			fills.computeIfAbsent(fill.getPareActivitatId(), a -> new ArrayDeque<>()).add(fill);
		}
		Map<String, ExecutionEntity> ambits = new HashMap<>();
		ambits.put(proces.getId(), instancia);
		ExecucionsFlowable.crearFluxos(commandContext, model, ambits, foto.getActivitats(), (execucio, crida) -> {
			Deque<EstatMotorDto.Instancia> pendents = fills.get(crida.getId());
			if (pendents == null || pendents.isEmpty()) {
				throw new IllegalStateException("No hi ha a la foto el subprocés de l'activitat de crida " + crida.getId() + ".");
			}
			reactivar(commandContext, execucio, pendents.poll(), estat);
		});
	}

	/**
	 * Subprocessos de la foto cridats des d'activitats de crida no multiinstància de la instància (els de les
	 * multiinstàncies els reactiva {@link MultiInstanciaFlowable} per índex).
	 */
	private List<EstatMotorDto.Instancia> filles(EstatMotorDto estat, EstatMotorDto.Instancia foto) {
		BpmnModel model = processEngine.getRepositoryService().getBpmnModel(foto.getProcessDefinitionId());
		List<EstatMotorDto.Instancia> filles = new ArrayList<>();
		for (EstatMotorDto.Instancia instancia : estat.getInstancies()) {
			if (foto.getProcessInstanceId().equals(instancia.getPareProcessInstanceId())
					&& instancia.getPareActivitatId() != null
					&& model.getFlowElement(instancia.getPareActivitatId()) instanceof CallActivity
					&& !ExecucionsFlowable.esMultiinstancia(model.getFlowElement(instancia.getPareActivitatId()))) {
				filles.add(instancia);
			}
		}
		return filles;
	}

	/**
	 * Recupera de l'historial només la variable de l'iniciador ({@code initiator} dels events d'inici del procés), que
	 * el motor posa en iniciar-lo i que no canvia. Cap altra variable del motor no es recupera: les dades de l'expedient
	 * es llegeixen sempre de Helium ({@code ExpedientDades}, que el retrocés ja ha deixat com eren al punt de retorn), i
	 * una variable del motor amb el valor del final les amagaria en les expressions. Se n'esborra l'entrada històrica
	 * perquè en tornar-la a crear se'n crea una de nova amb un altre id.
	 */
	private void restaurarIniciador(CommandContext commandContext, ExecutionEntity instancia, Process proces) {
		Set<String> noms = proces.findFlowElementsOfType(StartEvent.class, false)
			.stream()
			.map(StartEvent::getInitiator)
			.filter(nom -> nom != null && !nom.isBlank())
			.collect(Collectors.toSet());
		if (noms.isEmpty()) {
			return;
		}
		HistoricVariableService historic = CommandContextUtil.getHistoricVariableService(commandContext);
		for (HistoricVariableInstance variable : processEngine.getHistoryService()
				.createHistoricVariableInstanceQuery()
				.processInstanceId(instancia.getId())
				.list()) {
			boolean delProces = instancia.getId().equals(((HistoricVariableInstanceEntity) variable).getExecutionId())
					&& variable.getTaskId() == null;
			if (delProces && noms.contains(variable.getVariableName())) {
				HistoricVariableInstanceEntity entitat = historic.getHistoricVariableInstance(variable.getId());
				if (entitat != null) {
					historic.deleteHistoricVariableInstance(entitat);
				}
				instancia.setVariableLocal(variable.getVariableName(), variable.getValue());
			}
		}
	}

}
