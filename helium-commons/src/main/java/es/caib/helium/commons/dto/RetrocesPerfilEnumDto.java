package es.caib.helium.commons.dto;

import static es.caib.helium.commons.dto.RetrocesParametreEnumDto.*;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Perfils de configuració recomanats del retrocés i l'auditoria. A la pantalla de paràmetres omplen els valors globals
 * del formulari (cal desar-los, i es poden retocar abans). No toquen l'activació global, la programació de la purga
 * ni la retenció final de l'auditoria ({@code AUDITORIA_PURGA_ANYS}), que és una decisió de l'organització.
 */
public enum RetrocesPerfilEnumDto {

	/** Mínim espai: retrocés curt, sense valors a l'auditoria, arxivat i purga de l'historial immediats. */
	MINIM(
		VALOR_MAX_BYTES, "65536",
		DOCUMENT_MAX_BYTES, "262144",
		PURGA_DIES, "30",
		PURGA_DIES_FINALITZAT, "0",
		PURGA_MAX_OPERACIONS, "50",
		HISTORIC_PURGA_DIES, "0",
		AUDITORIA_VALORS, "false",
		AUDITORIA_ARXIVAR_MODE, "DOCUMENT",
		AUDITORIA_ARXIVAR_DIES_FINALITZAT, "7",
		AUDITORIA_ARXIVAR_RESUM, "true",
		AUDITORIA_DEGRADAR_ANYS, "2",
		AUDITORIA_CONSULTES, "false"),

	/** Recomanat: els valors per defecte més l'arxivat de l'auditoria i la degradació. */
	EQUILIBRAT(
		VALOR_MAX_BYTES, "262144",
		DOCUMENT_MAX_BYTES, "1048576",
		PURGA_DIES, "90",
		PURGA_DIES_FINALITZAT, "15",
		PURGA_MAX_OPERACIONS, "200",
		HISTORIC_PURGA_DIES, "15",
		AUDITORIA_VALORS, "false",
		AUDITORIA_ARXIVAR_MODE, "DOCUMENT",
		AUDITORIA_ARXIVAR_DIES_FINALITZAT, "30",
		AUDITORIA_ARXIVAR_RESUM, "true",
		AUDITORIA_DEGRADAR_ANYS, "5",
		AUDITORIA_CONSULTES, "false"),

	/** Màxima traçabilitat: retrocés llarg, valors a l'auditoria i registre de consultes. */
	COMPLET(
		VALOR_MAX_BYTES, "1048576",
		DOCUMENT_MAX_BYTES, "5242880",
		PURGA_DIES, "365",
		PURGA_DIES_FINALITZAT, "90",
		PURGA_MAX_OPERACIONS, "1000",
		HISTORIC_PURGA_DIES, "180",
		AUDITORIA_VALORS, "true",
		AUDITORIA_ARXIVAR_MODE, "DOCUMENT",
		AUDITORIA_ARXIVAR_DIES_FINALITZAT, "90",
		AUDITORIA_ARXIVAR_RESUM, "true",
		AUDITORIA_DEGRADAR_ANYS, "0",
		AUDITORIA_CONSULTES, "true",
		AUDITORIA_CONSULTES_PURGA_DIES, "365");

	private final Map<RetrocesParametreEnumDto, String> valors;

	RetrocesPerfilEnumDto(Object... parelles) {
		Map<RetrocesParametreEnumDto, String> mapa = new LinkedHashMap<>();
		for (int i = 0; i < parelles.length; i += 2) {
			mapa.put((RetrocesParametreEnumDto) parelles[i], (String) parelles[i + 1]);
		}
		this.valors = Collections.unmodifiableMap(mapa);
	}

	public String getNom() { return name(); }

	public Map<RetrocesParametreEnumDto, String> getValors() { return valors; }

}
