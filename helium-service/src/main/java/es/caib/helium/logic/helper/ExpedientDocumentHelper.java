package es.caib.helium.logic.helper;

import es.caib.helium.commons.dades.DocumentTipusEnum;
import es.caib.helium.logic.retroces.RetrocesHelper;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientDocument;
import es.caib.helium.persistence.repository.ExpedientDocumentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ExpedientDocumentHelper {

	@Autowired
	private ExpedientDocumentRepository expedientDocumentRepository;
	/** Captura dels canvis per a l'auditoria i el retrocés (opcional a les proves). */
	@Autowired(required = false)
	@Lazy
	private RetrocesHelper retrocesHelper;
	@Autowired
	private ExpedientHelper expedientHelper;

	public List<DocumentStore> findByExpedient(Long expedientId) {
		return expedientDocumentRepository.findDocumentStoreByExpedientId(expedientId);
	}

	public DocumentStore findDocumentStore(
		Long expedientId,
		String processId,
		String taskId,
		String codi) {
		DocumentStore documentStore = null;
		ExpedientDocument expedientDocument = this.findExpedientDocument(
				expedientId, 
				processId, 
				taskId, 
				codi);
		if (expedientDocument != null)
			documentStore = expedientDocument.getDocumentStore();
		return documentStore;
	}

	public ExpedientDocument findExpedientDocument(
		Long expedientId,
		String processId,
		String taskId,
		String codi) {
		return expedientDocumentRepository.findExpedientDocument(
			codi,
			expedientId,
			expedientId == null,
			processId,
			processId == null,
			taskId,
			taskId == null);
	}

	public List<DocumentStore> findByExpedientAndTask(Long expedientId, String taskId) {
		return expedientDocumentRepository.findDocumentStoreByExpedientIdAndTaskId(expedientId, taskId);
	}

	public List<DocumentStore> findByExpedientAndProcess(Long expedientId, String processId) {
		return expedientDocumentRepository.findDocumentStoreByExpedientIdAndProcessId(expedientId, processId);
	}

	public DocumentStore findByProcessAndCodi(String processId, String codi) {
		return expedientDocumentRepository.findDocumentStoreByProcessIdAndCodi(processId, codi);
	}

	public DocumentStore setDocument(
		Long expedientId,
		String processInstanceId,
		String taskInstanceId,
		DocumentStore  documentStore) {
		Expedient expedient = expedientHelper.findById(expedientId);
		upsert(
			documentStore,
			documentStore.getCodi(),
			expedient,
			processInstanceId,
			taskInstanceId);
		return documentStore;
	}

	public void delete(Long documentStoreId) {
		if (retrocesHelper != null) {
			for (ExpedientDocument enllac : expedientDocumentRepository.findByDocumentStoreId(documentStoreId)) {
				retrocesHelper.documentEnllacModificat(
						enllac.getExpedient(),
						enllac.getProcessInstanceId(),
						enllac.getTaskId(),
						enllac.getCodi(),
						documentStoreId);
			}
		}
		expedientDocumentRepository.deleteByDocumentStoreId(documentStoreId);
	}

	/**
	 * Torna l'enllaç d'un document d'un procés o tasca al document indicat (null l'elimina). El canvi es captura com
	 * qualsevol altre (així es pot refer un retrocés).
	 */
	public void restaurarEnllac(Expedient expedient, String processInstanceId, String taskId, String codi, DocumentStore documentStore) {
		ExpedientDocument actual = expedientDocumentRepository.findByCodi(codi, expedient.getId(), processInstanceId, taskId);
		if (documentStore == null) {
			if (actual != null) {
				if (retrocesHelper != null) {
					retrocesHelper.documentEnllacModificat(expedient, processInstanceId, taskId, codi, actual.getDocumentStore().getId());
				}
				expedientDocumentRepository.delete(actual);
			}
			return;
		}
		upsert(documentStore, codi, expedient, processInstanceId, taskId);
	}

	/** Enllaça a una tasca els documents d'una altra (p. ex. a la tasca que es torna a crear en retrocedir). */
	public void copiarDocumentsTasca(Expedient expedient, String taskIdOrigen, String taskIdDesti) {
		for (ExpedientDocument enllac : expedientDocumentRepository.findByTaskId(taskIdOrigen)) {
			upsert(enllac.getDocumentStore(), enllac.getCodi(), expedient, enllac.getProcessInstanceId(), taskIdDesti);
		}
	}

	public void deleteByExpedient(Long expedientId) {
		expedientDocumentRepository.deleteByExpedientId(expedientId);
	}

	private ExpedientDocument upsert(
		DocumentStore documentStore,
		String codi,
		Expedient expedient,
		String processInstanceId,
		String taskId) {
		Long expedientId = expedient != null? expedient.getId() : null;
		ExpedientDocument entity = expedientDocumentRepository.findByCodi(
										codi,
										expedientId,
										processInstanceId,
										taskId);
		if (retrocesHelper != null && expedient != null) {
			retrocesHelper.documentEnllacModificat(
					expedient,
					processInstanceId,
					taskId,
					codi,
					entity != null ? entity.getDocumentStore().getId() : null);
		}
		if (entity != null) {
			entity.setDocumentStore(documentStore);
		} else {
			entity = ExpedientDocument
				.builder()
				.documentStore(documentStore)
				.codi(codi)
				.expedient(expedient)
				.processInstanceId(processInstanceId)
				.taskId(taskId)
				.tipus(DocumentTipusEnum.DOCUMENT)
				.build();
		}
		return expedientDocumentRepository.save(entity);
	}
}
