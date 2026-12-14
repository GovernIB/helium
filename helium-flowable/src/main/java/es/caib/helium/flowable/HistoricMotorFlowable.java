package es.caib.helium.flowable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.flowable.common.engine.api.FlowableException;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.impl.util.CommandContextUtil;

/**
 * Purga de l'historial del motor d'un procés acabat (arrel i subprocessos de crida), per estalviar espai.
 *
 * <p>Esborra el detall que només fan servir el recorregut de la pantalla Flux i el retrocés temporal: activitats
 * ({@code ACT_HI_ACTINST}), variables ({@code ACT_HI_VARINST}, {@code ACT_HI_DETAIL} i els seus
 * {@code ACT_GE_BYTEARRAY}) i el registre de tasques ({@code ACT_HI_TSK_LOG}). Conserva les instàncies
 * ({@code ACT_HI_PROCINST}: definició de procés de l'expedient), les tasques ({@code ACT_HI_TASKINST}: pestanya de
 * tasques acabades) i les seves assignacions ({@code ACT_HI_IDENTITYLINK}).</p>
 */
public class HistoricMotorFlowable {

	/** Màxim d'identificadors per sentència (Oracle admet 1000 en un {@code IN}). */
	private static final int LOT = 500;

	private HistoricMotorFlowable() {}

	/**
	 * @return el nombre de files esborrades, o -1 si el procés no ha acabat (no es toca).
	 */
	public static int purgar(ProcessEngine processEngine, String processInstanceId) {
		HistoricProcessInstance arrel = processEngine.getHistoryService().createHistoricProcessInstanceQuery()
				.processInstanceId(processInstanceId)
				.singleResult();
		if (arrel == null) {
			return 0;
		}
		List<String> ids = new ArrayList<>();
		if (!afegirArbre(processEngine, arrel, ids)) {
			return -1;
		}
		String prefix = ((ProcessEngineConfigurationImpl) processEngine.getProcessEngineConfiguration()).getDatabaseTablePrefix();
		return processEngine.getManagementService().executeCommand(commandContext -> {
			Connection connexio = CommandContextUtil.getDbSqlSession(commandContext).getSqlSession().getConnection();
			int total = 0;
			for (int i = 0; i < ids.size(); i += LOT) {
				List<String> lot = ids.subList(i, Math.min(i + LOT, ids.size()));
				// Primer els continguts binaris, que referencien les variables
				total += esborrar(connexio, lot, "delete from " + prefix + "ACT_GE_BYTEARRAY where ID_ in "
						+ "(select BYTEARRAY_ID_ from " + prefix + "ACT_HI_VARINST where PROC_INST_ID_ in (%s) and BYTEARRAY_ID_ is not null)");
				total += esborrar(connexio, lot, "delete from " + prefix + "ACT_GE_BYTEARRAY where ID_ in "
						+ "(select BYTEARRAY_ID_ from " + prefix + "ACT_HI_DETAIL where PROC_INST_ID_ in (%s) and BYTEARRAY_ID_ is not null)");
				for (String taula : new String[] { "ACT_HI_DETAIL", "ACT_HI_VARINST", "ACT_HI_ACTINST", "ACT_HI_TSK_LOG" }) {
					total += esborrar(connexio, lot, "delete from " + prefix + taula + " where PROC_INST_ID_ in (%s)");
				}
			}
			return total;
		});
	}

	/** Afegeix la instància i els seus subprocessos; false si alguna no ha acabat. */
	private static boolean afegirArbre(ProcessEngine processEngine, HistoricProcessInstance instancia, List<String> ids) {
		if (instancia.getEndTime() == null) {
			return false;
		}
		ids.add(instancia.getId());
		for (HistoricProcessInstance fill : processEngine.getHistoryService().createHistoricProcessInstanceQuery()
				.superProcessInstanceId(instancia.getId())
				.list()) {
			if (!afegirArbre(processEngine, fill, ids)) {
				return false;
			}
		}
		return true;
	}

	private static int esborrar(Connection connexio, List<String> ids, String plantilla) {
		String sql = String.format(plantilla, String.join(",", Collections.nCopies(ids.size(), "?")));
		try (PreparedStatement sentencia = connexio.prepareStatement(sql)) {
			for (int i = 0; i < ids.size(); i++) {
				sentencia.setString(i + 1, ids.get(i));
			}
			return sentencia.executeUpdate();
		} catch (SQLException ex) {
			throw new FlowableException("No s'ha pogut purgar l'historial del motor: " + ex.getMessage(), ex);
		}
	}

}
