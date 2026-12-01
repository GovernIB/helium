package es.caib.helium.logic.retroces;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Efecte extern d'una operació (un handler o l'script d'una acció) i, si es pot desfer, el que cal per fer-ho. Es desa
 * al BLOB de l'operació ({@link RetrocesDades#getCompensacions()}) i, en retrocedir, desa també el seu estat perquè un
 * reintent no repeteixi les compensacions ja fetes.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class RetrocesCompensacio {

	public enum Origen { HANDLER, SCRIPT }

	public enum Mode {
		/** Implementa {@code HeliumBpmnHandlerRetrocedible} (o l'acció té script de retrocés): es desfà. */
		COMPENSABLE,
		/** {@code @HeliumRetroces(NO_RETROCEDIBLE)}: l'operació és bloquejant. */
		NO_RETROCEDIBLE,
		/** Sense declaració: no se sap si té efectes externs (avís a la previsualització). */
		DESCONEGUT
	}

	public enum Estat { PENDENT, EXECUTADA, ERROR, OMESA }

	private Origen origen;
	private Mode mode;
	private Estat estat = Estat.PENDENT;
	/** Única per execució: la rep el handler com a clau d'idempotència. */
	private String clau;
	private Date data;
	/** Classe del handler tal com es va declarar (pot ser una interfície de helium-disseny). */
	private String classe;
	/** Activitat del BPMN (handler) o codi de l'acció. */
	private String nom;
	private String processInstanceId;
	/** Definició de procés de Helium on cercar els handlers propis (la mateixa versió). */
	private Long definicioProcesId;
	/** Acció (script de retrocés). */
	private Long accioId;
	private Map<String, String> parametres = new LinkedHashMap<>();
	private Map<String, String> dades = new LinkedHashMap<>();
	private String error;
	/** Usuari i data de l'última execució (o omissió) de la compensació. */
	private String usuari;
	private Date dataCompensacio;

	/** Text per mostrar: activitat o acció i classe. */
	public String descripcio() {
		String text = origen == Origen.SCRIPT ? "Acció " + nom : "Handler " + (nom != null ? nom + " " : "") + "(" + classe + ")";
		return text;
	}

}
