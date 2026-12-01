/**
 *
 */
package es.caib.helium.logic.helper;

import javax.annotation.Resource;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.logic.retroces.RetrocesHelper;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.repository.ExpedientRepository;

/**
 * Escriu les files d'auditoria dels expedients ({@code hel_expedient_log}). Totes passen per
 * {@link RetrocesHelper#desarLog}, que les enllaça a l'operació en curs i hi afegeix categoria, origen i dades
 * desnormalitzades (vegeu {@code logic.retroces}).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class ExpedientLoggerHelper {

	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private ExpedientHelper expedientHelper;
	@Resource
	private RetrocesHelper retrocesHelper;

	public ExpedientLog afegirLogExpedientPerExpedient(
			Long expedientId,
			ExpedientLogAccioTipus tipus,
			String accioParams) {
		Expedient expedient = expedientRepository.getReferenceById(expedientId);
		return desar(expedient, expedient.getProcessInstanceId(), expedient.getProcessInstanceId(), tipus, accioParams, null);
	}

	/** Actors (assignat o candidats) d'una tasca, per a l'auditoria de les reassignacions. */
	public String getActorsPerReassignacioTasca(String taskInstanceId) {
		WTaskInstance task = workflowEngineApi.getTaskById(taskInstanceId);
		String actors = "";
		if (task.getActorId() != null) {
			actors = task.getActorId();
		} else {
			if (task.getPooledActors().size() > 0) {
				StringBuilder sb = new StringBuilder();
				for (String actorId: task.getPooledActors()) {
					sb.append(actorId);
					sb.append(",");
				}
				actors = "[" + sb.substring(0, sb.length() -1) + "]";
			}
		}
		return actors;
	}

	public ExpedientLog afegirLogExpedientPerTasca(
			WTaskInstance task,
			ExpedientLogAccioTipus tipus,
			String accioParams,
			String user) {
		return afegirLogExpedientPerTasca(task.getId(), null, tipus, accioParams, user);
	}

	public ExpedientLog afegirLogExpedientPerTasca(
			String taskInstanceId,
			ExpedientLogAccioTipus tipus,
			String accioParams) {
		return afegirLogExpedientPerTasca(taskInstanceId, null, tipus, accioParams, null);
	}

	public ExpedientLog afegirLogExpedientPerTasca(
			String taskInstanceId,
			Long expedientId,
			ExpedientLogAccioTipus tipus,
			String accioParams,
			String user) {
		WTaskInstance task = workflowEngineApi.getTaskById(taskInstanceId);
		Expedient expedient;
		if (expedientId == null) {
			expedient = expedientHelper.findExpedientByProcessInstanceId(task.getProcessInstanceId());
		} else {
			expedient = expedientRepository.getReferenceById(expedientId);
		}
		ExpedientLog expedientLog = nouLog(expedient, taskInstanceId, task.getProcessInstanceId(), tipus, accioParams, user);
		// La descripció d'una acció sobre una tasca és el nom de la tasca
		expedientLog.setDescripcio(task.getTaskName() != null ? task.getTaskName() : task.getName());
		return retrocesHelper.desarLog(expedientLog);
	}

	public ExpedientLog afegirLogExpedientPerProces(
			Long expedientId,
			String processInstanceId,
			ExpedientLogAccioTipus tipus,
			String accioParams) {
		Expedient expedient = expedientHelper.findById(expedientId);
		return desar(expedient, processInstanceId, processInstanceId, tipus, accioParams, null);
	}

	public ExpedientLog afegirLogExpedient(
			Long expedientId,
			ExpedientLogAccioTipus tipus,
			String accioParams) {
		Expedient expedient = expedientHelper.findById(expedientId);
		return desar(expedient, expedient.getProcessInstanceId(), expedient.getProcessInstanceId(), tipus, accioParams, null);
	}

	private ExpedientLog desar(
			Expedient expedient,
			String targetId,
			String processInstanceId,
			ExpedientLogAccioTipus tipus,
			String accioParams,
			String user) {
		return retrocesHelper.desarLog(nouLog(expedient, targetId, processInstanceId, tipus, accioParams, user));
	}

	private static ExpedientLog nouLog(
			Expedient expedient,
			String targetId,
			String processInstanceId,
			ExpedientLogAccioTipus tipus,
			String accioParams,
			String user) {
		ExpedientLog expedientLog = new ExpedientLog(expedient, user != null ? user : usuariActual(), targetId, tipus);
		expedientLog.setProcessInstanceId(processInstanceId);
		if (accioParams != null) {
			expedientLog.setAccioParams(accioParams);
		}
		return expedientLog;
	}

	private static String usuariActual() {
		try {
			return SecurityContextHolder.getContext().getAuthentication().getName();
		} catch (Exception e) {
			return "Timer";
		}
	}

}
