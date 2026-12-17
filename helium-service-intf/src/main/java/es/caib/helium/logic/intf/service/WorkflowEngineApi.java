package es.caib.helium.logic.intf.service;

import es.caib.helium.commons.dto.FluxExpedientDto;
import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.TascaOutcomeDto;
import es.caib.helium.bpmn.engine.WDeployment;
import es.caib.helium.bpmn.engine.WExpedientDto;
import es.caib.helium.bpmn.engine.WProcessDefinition;
import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.bpmn.engine.WToken;
import es.caib.helium.bpmn.engine.WUserTask;


/**
 * Interfície comú dels motors de workflow amb els mètodes necessaris per desplegar, consultar,
 * executar i mantenir els workflows de processos.
 *
 * @author Limit Tecnologies <limit@limit.es>
 *
 */
public interface WorkflowEngineApi {

	public enum MostrarTasquesDto {
		MOSTRAR_TASQUES_TOTS,
		MOSTRAR_TASQUES_NOMES_GROUPS,
		MOSTRAR_TASQUES_NOMES_PERSONALS
	}

	// DEFINICIÓ DE PROCÉS
	////////////////////////////////////////////////////////////////////////////////
	////////////////////////////////////////////////////////////////////////////////

	// Desplegaments
	////////////////////////////////////////////////////////////////////////////////

	/*
	 * Deployment:
	 *
	 * getId()
	 * 		Activiti: deploymentId
	 * 		Jpmb: processDefinitionId
	 * getKey()
	 * getVersion()
	 * getProcessDefinitions()
	 * 		A Activiti un desplegament pot incloure diferents definicions de procés,
	 * 		així que hem substituit la cridada getProcessDefinition() utilitzada per a
	 * 		obtenir les tasques de la definició de procés desplegada, per aquesta,
	 * 		que retora una llista
	 *
	 * 		S'han modificat els mètodes de deploy, ja que ara poden generar vàries
	 * 		definicions de procés.
	 */

	/**
	 * Desplega un model BPMN2.0
	 *
	 * @param nomArxiu
	 * @param contingut
	 * @param isJar
	 * @return
	 */
	public WProcessDefinition desplegar(
            String nomArxiu,
            byte[] contingut,
            boolean isJar);

	/**
	 * Retorna el flux en format BPMN del desplegament.
	 *
	 * @param deploymentId
	 *
	 * @return el flux en format BPMN.
	 */
	String getXml(String deploymentId) throws IOException;

	// Afegim el següent mètode per a compatibilitat amb Activiti, on un desplegament pot
	// incloure diverses definicions de procés.
	/**
	 * Obté les dades d'un desplegament concret
	 *
	 * @param deploymentId
	 * @return
	 */
	public WDeployment getDesplegament(String deploymentId);

	/**
	 * Elimina un desplegament concret
	 *
	 * @param deploymentId
	 */
	public void esborrarDesplegament(String deploymentId);


	/**
	 * Obté els noms dels recursos desplegats en un desplegament concret
	 *
	 * @param deploymentId
	 * @return
	 */
	public Set<String> getResourceNames(String deploymentId);

	/**
	 * Obté el contingut d'un recurs d'un desplegament concret. El recurs s'identifica amb el nom
	 *
	 * @param deploymentId
	 * @param resourceName
	 * @return
	 */
	public byte[] getResourceBytes(
            String deploymentId,
            String resourceName) throws IOException;

	/**
	 * Actualitza els recursos de tipus acció, sense canviar la versió d'un desplagament
	 *
	 * @param deploymentId
	 */
	public void updateDeploymentActions(
            String deploymentId,
//            Map<String, byte[]> handlers,
			String deploymentFileName,
			byte[] deploymentFileContent);

	/**
	 * Actualitza els recursos de tipus acció, sense canviar la versió d'un desplagament
	 *
	 * @param deploymentOrigenId
	 * @param deploymentDestiId
	 */
	public void propagateDeploymentActions(
			String deploymentOrigenId,
			String deploymentDestiId);

	// Consulta de Definicions de Procés
	////////////////////////////////////////////////////////////////////////////////

	/*
	 * getProcessDefinition().getName() == getName()
	 * getVersion()
	 * getKey()
	 * getName()
	 */

	/**
	 * Obté una definició de procés donat el codi de desplegament i de la definició de procés
	 * @param processDefinitionId
	 * @return
	 */
	public WProcessDefinition getProcessDefinition(
            String processDefinitionId);

	/**
	 * Obté les definicions de procés dels subprocessos donat el codi de desplegament i de la definició de procés pare
	 *
	 * @param processDefinitionId
	 * @return
	 */
	public List<WProcessDefinition> getSubProcessDefinitions(
            String processDefinitionId);

	/**
	 * Obté els noms de les tasques d'una definició de procés donat el desplegament i el codi de definició de procés
	 *
	 * @param processKey
	 * @param version
	 * @return
	 */
	public List<WUserTask> getUserTasksFromDeployedProcessDefinition(
            String processKey,
            Integer version);

	/**
	 * Obté el nom de la tasca inicial d'una definició de procés
	 *
	 * @param processDefinitionId
	 * @return
	 */
	public String getStartTaskName(String processDefinitionId);

	/**
	 * Obté la definició de procés d'una instància de procés
	 * @param processInstanceId
	 * @return
	 */
	public WProcessDefinition findProcessDefinitionWithProcessInstanceId(String processInstanceId);

	public void updateSubprocessDefinition(WProcessDefinition pd1, WProcessDefinition pd2);

	// DEFINICIÓ DE TASQUES
	////////////////////////////////////////////////////////////////////////////////
	////////////////////////////////////////////////////////////////////////////////


	// INSTÀNCIA DE PROCÉS
	////////////////////////////////////////////////////////////////////////////////
	////////////////////////////////////////////////////////////////////////////////

	/*
	 * getId()
	 * getProcessDefinitionId()
	 * getProcessInstance().getProcessDefinition().getName() ==> Activiti::ProcessInstance.getProcessDefinitionName()
	 * getParentProcessInstanceId()
	 * getProcessInstance().getId()
	 * getEnd() ==> Activiti::HistoricProcessInstance.getEndTime()
	 * getProcessInstance().getTaskMgmtInstance().getUnfinishedTasks(currentToken) ==> Retroces!!!
	 */

	// Consulta de instància de procés
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Compta el número de processos per una definició de procés.
	 *
	 * @param processDefinitionId
	 * @return
	 */
	public long countProcessInstancesWithProcessDefinitionId(String processDefinitionId);

	/**
	 * Obté totes les instàncies de procés d'una definició de procés, donat el seu nom
	 *
	 * @param processName
	 * @return
	 */
	public List<WProcessInstance> findProcessInstancesWithProcessDefinitionName(
            String processName);

	/**
	 * Obté totes les instàncies de procés d'una definició de procés, donat el seu ID
	 *
	 */
	public List<WProcessInstance> findProcessInstancesWithProcessDefinitionId(
		String processDefinictionId);

	/**
	 * Obté les instàncies de procés del procés principal, i dels subprocessos donat l'identificador del procés principal
	 *
	 * @param rootProcessInstanceId
	 * @return
	 */
	public List<WProcessInstance> getProcessInstanceTree(String rootProcessInstanceId);

	/**
	 * Obté la instància de procés donat el seu codi
	 *
	 * @param processInstanceId
	 * @return
	 */
	public WProcessInstance getProcessInstance(String processInstanceId);

	/**
	 * Obté la instància de procés principal donat el codi de la instància de procés principal, o d'un dels seus subprocessos
	 *
	 * @param processInstanceId
	 * @return
	 */
	public WProcessInstance getRootProcessInstance(String processInstanceId);

	/** Modifica el títol de la instància de procés (el que es mostra a l'arbre de processos de l'expedient). */
	public void setProcessInstanceTitol(String processInstanceId, String titol);

	/**
	 * Obté les instàncies de procés principals filtrades
	 *
	 * @param actorId
	 * @param processInstanceIds
	 * @param nomesMeves
	 * @param nomesTasquesPersonals
	 * @param nomesTasquesGrup
	 * @return
	 */
	public List<String> findRootProcessInstances(
            String actorId,
            List<String> processInstanceIds,
            boolean nomesMeves,
            boolean nomesTasquesPersonals,
            boolean nomesTasquesGrup);

	/**
	 * Obté les instàncies de procés principals filtrades
	 */
	public WProcessInstance findRootProcessInstance(String processInstanceId);

	public Long findExpedientIdByProcessInstanceId(String processInstanceId) throws Exception;

	// Tramitació
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Inicia una nova instància de procés
	 *
	 * @param actorId
	 * @param processDefinitionId
	 * @return
	 */
	public WProcessInstance startProcessInstanceById(
            String actorId,
            String processDefinitionId);

	/**
	 * Inicia una nova instància de procés amb un identificador ja assignat.
	 *
	 * <p>Permet que l'expedient conegui l'identificador de la instància de procés abans d'iniciar-la, de
	 * manera que els handlers que s'executen durant l'inici (abans del primer estat d'espera) poden trobar
	 * l'expedient.</p>
	 *
	 * @param actorId
	 * @param processDefinitionId
	 * @param processInstanceId l'identificador de la nova instància de procés.
	 * @return
	 */
	public WProcessInstance startProcessInstanceById(
            String actorId,
            String processDefinitionId,
            String processInstanceId);

	/**
	 * Envia un disparador extern a una instància de procés
	 *
	 * @param processInstanceId
	 * @param transitionName
	 */
	public void signalProcessInstance(
            String processInstanceId,
            String transitionName);

	/**
	 * Elimina una instància de procés existent
	 *
	 * @param processInstanceId
	 */
	public void deleteProcessInstance(String processInstanceId);

	/**
	 * Suspen les instàncies de procés indicades
	 *
	 * @param processInstanceIds
	 */
	public void suspendProcessInstances(String[] processInstanceIds);

	/**
	 * Activa les instàncies de procés indicades
	 *
	 * @param processInstanceIds
	 */
	public void resumeProcessInstances(String[] processInstanceIds);

	/**
	 * Canvia la versió de la instància de procés indicada
	 *
	 * @param processInstanceId
	 * @param newVersion
	 */
	public void changeProcessInstanceVersion(
            String processInstanceId,
            int newVersion);


	// VARIABLES DE PROCÉS
	////////////////////////////////////////////////////////////////////////////////
	////////////////////////////////////////////////////////////////////////////////

	// Consulta de variables
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Obté les variables d'una instància de procés concreta
	 *
	 * @param processInstanceId
	 * @return
	 */
	public Map<String, Object> getProcessInstanceVariables(String processInstanceId);

	/**
	 * Obté una variable d'una instància de procés concreta
	 *
	 * @param processInstanceId
	 * @param varName
	 * @return
	 */
	public Object getProcessInstanceVariable(
            String processInstanceId,
            String varName);


	// Actualització de variables
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Assigna el valor indicat a una variable de la instància de procés
	 *
	 * @param processInstanceId
	 * @param varName
	 * @param value
	 */
	public void setProcessInstanceVariable(
            String processInstanceId,
            String varName,
            Object value);

	/**
	 * Assigna les variables indicades a la instància de procés
	 * @param processInstanceId
	 * @param variables
	 */
	void setProcessInstanceVariables(
		String processInstanceId,
		Map<String, Object> variables);

	/**
	 * Elimina una variable d'una instància de procés
	 *
	 * @param processInstanceId
	 * @param varName
	 */
	public void deleteProcessInstanceVariable(
            String processInstanceId,
            String varName);


	// INSTÀNCIA DE TASQUES
	////////////////////////////////////////////////////////////////////////////////
	////////////////////////////////////////////////////////////////////////////////

	/*
	 * getProcessInstanceId()
	 * getId()
	 * getTaskInstance().getActorId() ==> Activiti::getAssignee()
	 * getTaskInstance().getProcessInstance().getExpedient().getId()
	 * getTaskInstance().getSelectedOutcome()
	 * getTaskInstance().getId()
	 * getProcessDefinitionId()
	 * getTaskInstance().getPooledActors() ==> Activiti::TaskService.getIdentityLinksForTask(String taskId)
	 *
	 */

	// Consulta de tasques
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Obté la llista de instàncies de tasca d'una instància de procés
	 *
	 * @param processInstanceId
	 * @return
	 */
	public List<WTaskInstance> findTaskInstanceByProcessInstanceId(String processInstanceId);

	/**
	 *  Obté la instància de tasca per nom d'una instància de procés
	 */
	public WTaskInstance findTaskInstanceByProcessInstanceIdAndName(String processInstanceId, String taskName);

	/**
	 * Obté la instància d0una tasca donat el seu codi
	 *
	 * @param taskId
	 * @return
	 */
	public WTaskInstance getTaskById(String taskId); // Instancia de tasca

	/**
	 * Obté l'identificador de la instància de tasca activa donat el seu token d'execució
	 *
	 * @param executionTokenId
	 * @return
	 */
	public String getTaskInstanceIdByExecutionTokenId(String executionTokenId);

	// Tramitació de tasques
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Agafa una tasca per a ser tramitada per un usuari
	 *
	 * @param taskId
	 * @param actorId
	 */
	public WTaskInstance takeTaskInstance(
            String taskId,
            String actorId);

	/**
	 * Allibera una tasca per a que pugui ser tramitada per altres usuaris
	 *
	 * @param taskId
	 */
	public WTaskInstance releaseTaskInstance(String taskId);

	/**
	 * Inicia la tramitació d'una tasca
	 *
	 * @param taskId
	 * @return
	 */
	public WTaskInstance startTaskInstance(String taskId);

	/**
	 * Completa la tramitació d'una tasca
	 *
	 * @param taskId
	 * @param outcome Transició de sortida triada (id retornat per {@link #findTaskInstanceOutcomes}). Si és
	 *                null, el procés continua pels fluxos de sortida que determini el motor.
	 * @param variables
	 */
	public void endTaskInstance(String taskId, String outcome, Map<String, Object> variables);
//	public ResultatCompleteTask completeTaskInstance(
//            WTaskInstance task,
//            String outcome);

	/**
	 * Cancel·la una tasca sense continuar l'execució de la instància de procés: l'execució es queda aturada a
	 * l'activitat de la tasca.
	 *
	 * @param taskId
	 * @return
	 */
	public WTaskInstance cancelTaskInstance(String taskId);

	/**
	 * Suspén una tasca
	 *
	 * @param taskId
	 * @return
	 */
	public WTaskInstance suspendTaskInstance(String taskId);

	/**
	 * Activa una tasca suspesa
	 *
	 * @param taskId
	 * @return
	 */
	public WTaskInstance resumeTaskInstance(String taskId);

	// Reassignació / Delegació

	/**
	 * Reassigna una instància de tasca segons la expressió donada
	 *
	 * @param taskId
	 * @param expression
	 * @param entornId
	 * @return
	 */
	public WTaskInstance reassignTaskInstance(
            String taskId,
            String expression,
            Long entornId);

	public void setTaskInstanceActorId(String taskInstanceId, String actorId);

	public void setTaskInstancePooledActors(String taskInstanceId, String[] pooledActors);

//	/**
//	 * Delega una tasca a un altre usuari
//	 *
//	 * @param task
//	 * @param actorId
//	 * @param comentari
//	 * @param supervisada
//	 */
//	public void delegateTaskInstance(
//            WTaskInstance task,
//            String actorId,
//            String comentari,
//            boolean supervisada);
//
//	/**
//	 * Obté la informació d'una delegació realitzada
//	 *
//	 * @param taskId
//	 * @param includeActors
//	 * @return
//	 */
//	public DelegationInfo getDelegationTaskInstanceInfo(
//            String taskId,
//            boolean includeActors);
//
//	/**
//	 * Cancel·la una delegació realitzada, i retorna la tasca a l'usuari original
//	 * @param task
//	 */
//	public void cancelDelegationTaskInstance(WTaskInstance task);

	// Caché

	/**
	 * Desa la informació de caché de la tasca
	 *
	 * @param taskId
	 * @param titol
	 * @param infoCache
	 */
	public void updateTaskInstanceInfoCache(
            String taskId,
            String titol,
            String infoCache);

	public List<TascaOutcomeDto> findStartTaskOutcomes(String bpmId, String taskName);

	public List<TascaOutcomeDto> findTaskInstanceOutcomes(String taskInstanceId);

	// VARIABLES DE TASQUES
	////////////////////////////////////////////////////////////////////////////////

	/**
	 * Obté les variables de la instància de procés.
	 * @param taskId
	 * @return Retorna un Map de codi i valor de les variables de la instància de procés.
	 */
	public Map<String, Object> getTaskInstanceVariables(String taskId);

	/**
	 * Obé el valor d'una variable d'una instàcia de procés.
	 * @param taskId
	 * @param varName
	 * @return
	 */
	public Object getTaskInstanceVariable(String taskId, String varName);

	/**
	 * Fixa el valor de la variable de la instància de procés.
	 * @param taskId
	 * @param varName
	 * @param valor
	 */
	public void setTaskInstanceVariable(String taskId, String varName, Object valor);

	/**
	 * Fixa el valor de vàries variables a la vegada de la instància de la tasca.
	 * Es pot especificar si esborrar abans les variables.
	 * @param taskId
	 * @param variables
	 * @param deleteFirst
	 */
	public void setTaskInstanceVariables(String taskId, Map<String, Object> variables, boolean deleteFirst);

	/** Esborra una variable de la instància de la tasca
	 *
	 * @param taskId
	 * @param varName
	 */
	public void deleteTaskInstanceVariable(String taskId, String varName);

	//TODO: Comprovar si s'ha d'implementr el mètode per finalitzar expedients demanat en la versió 3.2.45
	// finalitzarExpedient(, boolean cancel·larTasquesActives)

	// FILS D'EXECUCIÓ (Token / Execution path)
	////////////////////////////////////////////////////////////////////////////////

	/** Obté la informació del token per identificador.
	 *
	 * @param tokenId
	 * @return
	 */
	public WToken getTokenById(String tokenId);

	/** Consulta la llista de tokens actius per una instància de procés.
	 *
	 * @param processInstanceId
	 * @return
	 */
	public Map<String, WToken> getActiveTokens(String processInstanceId);

	/** Retorna una llista de tots els tokens d'una instància de procés.
	 *
	 * @param processInstanceId
	 * @return
	 */
	public Map<String, WToken> getAllTokens(String processInstanceId);

	/** Mètode per redirigir la execució cap a un altre token
	 *
	 * @param tokenId
	 * @param nodeName
	 * @param cancelTasks
	 * @param enterNodeIfTask
	 * @param executeNode
	 */
	public void tokenRedirect(String tokenId, String nodeName, boolean cancelTasks, boolean enterNodeIfTask, boolean executeNode);

	/** Mètode per activar o desactivar un token.
	 *
	 * @param tokenId
	 * @param activar
	 * @return
	 */
	public boolean tokenActivar(String tokenId, boolean activar);

	/** Mètode per enviar un senyal a un token per a que avanci per una transició.
	 *
	 * @param tokenId
	 * @param transitionName
	 */
	public void signalToken(String tokenId, String transitionName);

	/**
	 * Envia un senyal BPMN als events de captura (intermedis, de frontera, d'una passarel·la basada en events) que
	 * l'esperen dins la instància de procés i els seus subprocessos. El senyal s'indica pel seu id
	 * ({@code bpmn:signal id}) o pel seu nom.
	 *
	 * @return true si algun event l'esperava i s'ha disparat.
	 */
	public boolean enviarSenyal(String processInstanceId, String senyal);

	// ACCIONS
	////////////////////////////////////////////////////////////////////////////////
	public void evaluateScript(
			HeliumApi api,
			String script);
	/** Avalua un script amb {@code heliumApi} i les variables indicades (p. ex. {@code dadesRetroces}). */
	public void evaluateScript(
			HeliumApi api,
			String script,
			Map<String, Object> variables);
	/**
	 * Comprova un script Groovy sense executar-lo: sintaxi, variables no definides i crides a mètodes inexistents de
	 * les variables de l'script. No s'executen les transformacions de compilació que podrien executar codi.
	 *
	 * @param variables variables que rep l'script (nom → nom complet de la classe), p. ex. heliumApi.
	 * @return els errors; buida si és correcte.
	 */
	public List<es.caib.helium.commons.dto.ScriptErrorDto> validarScript(String script, Map<String, String> variables);
	public Object evaluateExpression(
			String taskInstanceInstanceId,
			String processInstanceId,
			String expression,
			Map<String, Object> valors);

	public List<String> listActions(String bpmId);
	public void executeActionInstanciaProces(
			String processInstanceId,
			String actionName,
			String processDefinitionPareId);
	public void executeActionInstanciaTasca(
			String taskInstanceId,
			String actionName,
			String processDefinitionPareId);


	// TIMERS
	////////////////////////////////////////////////////////////////////////////////
	//public List<Timer> findTimersWithProcessInstanceId(String processInstanceId);

	public void suspendTimer(String timerId, Date dueDate);
	public void resumeTimer(String timerId, Date dueDate);


	// AREES I CARRECS
	////////////////////////////////////////////////////////////////////////////////
	public List<String> findAreesByFiltre(String filtre);
	public List<String> findAreesByPersona(String personaCodi);
	public List<String> findRolsByPersona(String persona);
	public List<String[]> findCarrecsByFiltre(String filtre);
	public List<String> findPersonesByGrupAndCarrec(String areaCodi, String carrecCodi);
	public List<String> findCarrecsByPersonaAndGrup(String codiPersona, String codiArea);
	public List<String> findPersonesByCarrec(String codi);
	public List<String> findPersonesByGrup(String rol);


	// A ELIMINAR
	////////////////////////////////////////////////////////////////////////////////
//	public List<WTaskInstance> findTasks(List<Long> ids); // 2.6

	// A MOURE FORA DE LA FUNCIONALITAT DEL MOTOR DE WORKFLOW
	////////////////////////////////////////////////////////////////////////////////
	// Transicions (Sequence flow)

	public List<String> findArrivingNodeNames(String tokenId); // Retrocedir??

	// Expedients

	/** Mètode per finalitzar l'expedient. */
	public void finalitzarExpedient(String[] processInstanceIds, Date dataFinalitzacio);
	public void desfinalitzarExpedient(String processInstanceId);

	/**
	 * Purga el detall de l'historial del motor (activitats, variables, registre de tasques) d'un procés acabat i dels
	 * seus subprocessos. Conserva les instàncies i les tasques. Després, la pantalla Flux no en pot mostrar el
	 * recorregut ni s'hi pot fer un retrocés temporal.
	 *
	 * @return files esborrades, o -1 si el procés no ha acabat (no es toca).
	 */
	public int purgarHistoric(String processInstanceId);


	/** Eliminació de definicions de procés */
	public List<String> findDefinicionsProcesIdNoUtilitzadesByEntorn(Long entornId);
	public List<String> findDefinicionsProcesIdNoUtilitzadesByExpedientTipusId(Long expedientTipusId);
	public List<WExpedientDto> findExpedientsAfectatsPerDefinicionsProcesNoUtilitzada(
            Long expedientTipusId,
            Long processDefinitionId);

	// Retroacció
//	public Map<Token, List<ProcessLog>> getProcessInstanceLogs(String processInstanceId);
//	public long addProcessInstanceMessageLog(String processInstanceId, String message);
//	public long addTaskInstanceMessageLog(String taskInstanceId, String message);
//	public Long getVariableIdFromVariableLog(long variableLogId);
//	public Long getTaskIdFromVariableLog(long variableLogId);
//	public void cancelProcessInstance(long id);
//	public void revertProcessInstanceEnd(long id);
//	public void cancelToken(long id);
//	public void revertTokenEnd(long id);
//	public WTaskInstance findEquivalentTaskInstance(long tokenId, long taskInstanceId);
//	public boolean isProcessStateNodeJoinOrFork(long processInstanceId, String nodeName);
//	public boolean isJoinNode(long processInstanceId, String nodeName);
//	public ProcessLog getProcessLogById(Long id);
//	public Node getNodeByName(long processInstanceId, String nodeName);
//	public boolean hasStartBetweenLogs(long begin, long end, long taskInstanceId);
//	public void deleteProcessInstanceTreeLogs(String rootProcessInstanceId);

	/** Mètode per obtenir una definició de procés a partir del contingut comprimit del mateix.
	 *
	 * @param nomArxiu
	 * @param contingut
	 * @return
	 * @throws Exception
	 */
	public WProcessDefinition parse(String nomArxiu, byte[] contingut) throws Exception;





	public List<WTaskInstance> findTaskInstancesForProcessInstance(String processInstanceId, boolean completed);


	public void describeTaskInstance(String id, String titol, Object descriptionWithFields);

	public void resumeTimer(long timerId, Date dataFi);

	public void suspendTimer(long timerId, Date dueDate);

	public boolean tokenActivar(Long tokenId, boolean activar);

	public void tokenRedirect(long longValue, String nodeName, boolean cancelTasks, boolean enterNodeIfTask,
			boolean executeNode);

	public List<Long> findListTasks(String responsable, String titol, String tasca, List<Long> idsExpedients,
			Date dataCreacioInici, Date dataCreacioFi, Integer prioritat, Date dataLimitInici, Date dataLimitFi,
			PaginacioParamsDto paginacioParamsDto, boolean nomesTasquesPersonals, boolean nomesTasquesGrup, boolean b);

	public List<WTaskInstance> tascaFindByFiltrePaginat(Long entornId, String responsable, String tasca, String titol,
			Object object, String expedient, Object object2, Long expedientTipusId, Date dataCreacioInici,
			Date dataCreacioFi, Integer prioritat, Date dataLimitInici, Date dataLimitFi,
			boolean mostrarAssignadesUsuari, boolean mostrarAssignadesGrup, boolean b, boolean administrador,
			PaginacioParamsDto paginacioParams);


	public String getTaskInstanceIdByTokenId(String tokenId);

	public void executeHandler(String processInstanceId, String handlerClassPerRecurs, Map<String, String> dades);

	public void executeHandlerPredefinit(String processInstanceId, String handlerClasse, Map<String, String> dades);


	/** Mètode per interpretar, validar i retornar la definició de procés a partir del contingut.
	 *
	 * @param contingut
	 * @return Retorna una llista d'errors identificats.
	 */
	public WProcessDefinition parseProcess(byte[] contingut);

	/** Mètode per cercar la tasca en el procés i completar-la passant una llista de valors per la tasca.
	 *
	 * @param processInstanceId
	 * @param taskName
	 * @param variables
	 * @return identificador de la tasca completada, o null si el procés no hi és.
	 */
	public String completeTask(
			String processInstanceId,
			String taskName,
			Map<String, Object> variables);

	/**
	 * Recorregut de la instància de procés i dels seus subprocessos (en curs o acabats), segons l'historial del motor:
	 * cada instància amb les activitats per on ha passat (també les transicions), per data d'inici i ordre dins la
	 * transacció. La instància arrel primer; sense el diagrama ({@code xml}). Buit si la instància no existeix.
	 */
	public List<FluxExpedientDto.Proces> getRecorregut(String rootProcessInstanceId);

	// Retrocés

	/**
	 * Foto de l'estat del motor de l'expedient: la instància arrel i els seus subprocessos en curs, amb les
	 * activitats on esperen i les tasques obertes amb l'assignació. Null si la instància no està en curs.
	 */
	public EstatMotorDto getEstatMotor(String rootProcessInstanceId);

	/**
	 * Comprova si el motor es pot tornar a la foto. Retorna els motius que ho impedeixen (buit si es pot).
	 */
	public List<String> comprovarRestauracioEstatMotor(String rootProcessInstanceId, EstatMotorDto estat);

	/**
	 * Torna el motor a la foto: mou els fluxos a les activitats d'aleshores (sense tornar a executar les activitats
	 * del mig), elimina els subprocessos iniciats després i restaura l'assignació de les tasques.
	 *
	 * @return correspondència entre l'id de les tasques de la foto que s'han hagut de tornar a crear i el de la tasca
	 *         nova.
	 */
	public Map<String, String> restaurarEstatMotor(String rootProcessInstanceId, EstatMotorDto estat);
}
