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
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.repository.ExpedientRepository;

/**
 * Escriu les files d'auditoria dels expedients ({@code hel_auditoria_accio}). Totes passen per
 * {@link RetrocesHelper#desarAccio}, que les enllaça a l'operació en curs i hi afegeix categoria, origen i dades
 * desnormalitzades (vegeu {@code logic.retroces}).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class AuditoriaAccioHelper {

	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private ExpedientHelper expedientHelper;
	@Resource
	private RetrocesHelper retrocesHelper;

	public AuditoriaAccio registrarAccioExpedient(
			Long expedientId,
			AuditoriaAccioTipus tipus,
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

	public AuditoriaAccio registrarAccioTasca(
			WTaskInstance task,
			AuditoriaAccioTipus tipus,
			String accioParams,
			String user) {
		return registrarAccioTasca(task.getId(), null, tipus, accioParams, user);
	}

	public AuditoriaAccio registrarAccioTasca(
			String taskInstanceId,
			AuditoriaAccioTipus tipus,
			String accioParams) {
		return registrarAccioTasca(taskInstanceId, null, tipus, accioParams, null);
	}

	public AuditoriaAccio registrarAccioTasca(
			String taskInstanceId,
			Long expedientId,
			AuditoriaAccioTipus tipus,
			String accioParams,
			String user) {
		WTaskInstance task = workflowEngineApi.getTaskById(taskInstanceId);
		Expedient expedient;
		if (expedientId == null) {
			expedient = expedientHelper.findExpedientByProcessInstanceId(task.getProcessInstanceId());
		} else {
			expedient = expedientRepository.getReferenceById(expedientId);
		}
		AuditoriaAccio accioAuditoria = novaAccio(expedient, taskInstanceId, task.getProcessInstanceId(), tipus, accioParams, user);
		// La descripció d'una acció sobre una tasca és el nom de la tasca
		accioAuditoria.setDescripcio(task.getTaskName() != null ? task.getTaskName() : task.getName());
		return retrocesHelper.desarAccio(accioAuditoria);
	}

	public AuditoriaAccio registrarAccioProces(
			Long expedientId,
			String processInstanceId,
			AuditoriaAccioTipus tipus,
			String accioParams) {
		Expedient expedient = expedientHelper.findById(expedientId);
		return desar(expedient, processInstanceId, processInstanceId, tipus, accioParams, null);
	}

	public AuditoriaAccio registrarAccio(
			Long expedientId,
			AuditoriaAccioTipus tipus,
			String accioParams) {
		Expedient expedient = expedientHelper.findById(expedientId);
		return desar(expedient, expedient.getProcessInstanceId(), expedient.getProcessInstanceId(), tipus, accioParams, null);
	}

	private AuditoriaAccio desar(
			Expedient expedient,
			String targetId,
			String processInstanceId,
			AuditoriaAccioTipus tipus,
			String accioParams,
			String user) {
		return retrocesHelper.desarAccio(novaAccio(expedient, targetId, processInstanceId, tipus, accioParams, user));
	}

	private static AuditoriaAccio novaAccio(
			Expedient expedient,
			String targetId,
			String processInstanceId,
			AuditoriaAccioTipus tipus,
			String accioParams,
			String user) {
		AuditoriaAccio accioAuditoria = new AuditoriaAccio(expedient, user != null ? user : usuariActual(), targetId, tipus);
		accioAuditoria.setProcessInstanceId(processInstanceId);
		if (accioParams != null) {
			accioAuditoria.setAccioParams(accioParams);
		}
		return accioAuditoria;
	}

	private static String usuariActual() {
		try {
			return SecurityContextHolder.getContext().getAuthentication().getName();
		} catch (Exception e) {
			return "Timer";
		}
	}

}
