package es.caib.helium.commons.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * El que farà un retrocés abans de confirmar-lo: canvis, conflictes, dades que es mantenen, moviment del procés i
 * motius que l'impedeixen.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RetrocesPrevisualitzacioDto {

	private Long expedientId;
	private Long accioId;
	/** Tornar el flux a una tasca (modal Flux): la tasca tramitada de destí; el formulari s'envia per tasca. */
	private String taskId;
	private RetrocesModeEnumDto mode;
	/** Operacions que es desfaran (la triada i, en mode temporal, les posteriors). */
	private List<AuditoriaAccioDto> operacions = new ArrayList<>();
	private List<RetrocesCanviDto> canvis = new ArrayList<>();
	/** Documents dels quals l'usuari tria la versió (per defecte, la del punt de destí). */
	private List<RetrocesDocumentDto> documents = new ArrayList<>();
	/** Motius que impedeixen el retrocés. */
	private List<String> errors = new ArrayList<>();
	/** Operacions bloquejants que només es poden travessar forçant-ho (permís d'administració). */
	private List<String> bloquejos = new ArrayList<>();
	private List<String> avisos = new ArrayList<>();
	/** Efectes externs que es desfaran (compensacions dels handlers i scripts), amb el seu estat. */
	private List<String> compensacions = new ArrayList<>();
	/** Alguna compensació va fallar en un intent anterior (un administrador la pot ometre forçant). */
	private boolean compensacionsAmbError;
	/** Activitats on és el procés ara i on quedarà (només si el retrocés mou el procés). */
	private List<String> motorActual = new ArrayList<>();
	private List<String> motorDesti = new ArrayList<>();
	/** L'usuari pot forçar els conflictes i els bloquejos. */
	private boolean potForcar;

	public boolean isPossible() {
		return errors.isEmpty();
	}
	public long getNumConflictes() {
		return canvis.stream().filter(c -> c.getEstat() == RetrocesCanviDto.Estat.CONFLICTE).count();
	}
	public boolean isMouMotor() {
		return !motorDesti.isEmpty();
	}

}
