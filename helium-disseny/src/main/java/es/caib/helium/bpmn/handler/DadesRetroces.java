package es.caib.helium.bpmn.handler;

import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dades d'una execució d'un handler que es vol desfer: les que el handler va desar amb
 * {@code HeliumApi.setDadaRetroces} i la clau d'idempotència de l'execució.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public class DadesRetroces {

	private final String clauIdempotencia;
	private final Date dataExecucio;
	private final String processInstanceId;
	private final Map<String, String> dades;

	public DadesRetroces(String clauIdempotencia, Date dataExecucio, String processInstanceId, Map<String, String> dades) {
		this.clauIdempotencia = clauIdempotencia;
		this.dataExecucio = dataExecucio;
		this.processInstanceId = processInstanceId;
		this.dades = dades != null ? new LinkedHashMap<>(dades) : new LinkedHashMap<>();
	}

	/** Única per a cada execució del handler; és la mateixa en tots els reintents del retrocés. */
	public String getClauIdempotencia() {
		return clauIdempotencia;
	}

	/** Quan es va executar el handler. */
	public Date getDataExecucio() {
		return dataExecucio;
	}

	/** Instància de procés on es va executar el handler (null per a les accions dels expedients per estats). */
	public String getProcessInstanceId() {
		return processInstanceId;
	}

	/** Valor desat amb {@code setDadaRetroces}, o null si no se'n va desar cap amb aquesta clau. */
	public String get(String clau) {
		return dades.get(clau);
	}

	public Map<String, String> getDades() {
		return Collections.unmodifiableMap(dades);
	}

}
