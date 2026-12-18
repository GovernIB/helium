package es.caib.helium.logic.retroces;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import javax.annotation.Resource;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.Parametre;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.ParametreRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Configuració del retrocés i de l'auditoria ({@link RetrocesParametreEnumDto}). Els valors globals són a
 * {@code hel_parametre} (Administració &gt; Paràmetres aplicació) i cada tipus d'expedient en pot sobreescriure els
 * marcats "per tipus" ({@code hel_expedient_tipus_param}, pipella "Retrocés i auditoria"). Sense valor, s'aplica el
 * valor per defecte de l'enum. El retrocés només és actiu als tipus que el tenen marcat ("Amb retroacció").
 *
 * <p>Els valors es llegeixen d'una còpia en memòria que es recarrega en desar (en aquest node, en confirmar la
 * transacció) i cada {@link #REFRESC_MS} (la resta de nodes). Si en recarregar canvia la programació de la purga, es
 * publica {@link PurgaCronCanviat} i la tasca en segon pla es torna a programar.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class RetrocesConfig {

	static final long REFRESC_MS = 60_000L;

	public enum ModeArxivat { NO, DOCUMENT }

	/** Esdeveniment: ha canviat la programació (cron) de la purga. */
	public static class PurgaCronCanviat {
		private final String cron;
		public PurgaCronCanviat(String cron) {
			this.cron = cron;
		}
		public String getCron() {
			return cron;
		}
	}

	@Resource
	private ParametreRepository parametreRepository;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private ApplicationEventPublisher applicationEventPublisher;

	private volatile Valors valors;
	@Resource
	private org.springframework.core.env.Environment environment;

	/**
	 * Si l'Arxiu conserva les versions dels documents no definitius (paràmetre global {@code ARXIU_VERSIONAT}, per
	 * defecte no). Amb versions, el retrocés només en desa l'identificador i les metadades; sense, en copia el contingut.
	 */
	public boolean isArxiuVersionat() {
		return getBoolean(RetrocesParametreEnumDto.ARXIU_VERSIONAT, null);
	}

	/** Si els manifests de l'auditoria arxivada se signen (paràmetre global {@code AUDITORIA_MANIFEST_SIGNAR}). */
	public boolean isManifestSignar() {
		return getBoolean(RetrocesParametreEnumDto.AUDITORIA_MANIFEST_SIGNAR, null);
	}

	/** Retrocés actiu per al tipus d'expedient (paràmetre global i marques del tipus; necessita l'auditoria). */
	public boolean isActiu(ExpedientTipus tipus) {
		return tipus != null
				&& tipus.isAmbRetroaccio()
				&& tipus.isAmbAuditoria()
				&& getBoolean(RetrocesParametreEnumDto.ACTIU, tipus);
	}

	/** Per què el retrocés no és actiu per al tipus (per als missatges; vegeu {@link #isActiu}). */
	public String motiuInactiu(ExpedientTipus tipus) {
		if (tipus == null) {
			return "L'expedient no té tipus.";
		}
		if (!tipus.isAmbAuditoria()) {
			return "El tipus d'expedient no té l'auditoria activa, i el retrocés la necessita.";
		}
		if (!tipus.isAmbRetroaccio()) {
			return "El tipus d'expedient no té el retrocés actiu.";
		}
		return "El retrocés està desactivat a la configuració de l'aplicació (paràmetre «Retrocés actiu»).";
	}

	/**
	 * Es desa l'auditoria dels expedients del tipus (marca del tipus). Sense tipus (files d'administració), sí.
	 */
	public boolean isAuditoriaActiva(ExpedientTipus tipus) {
		return tipus == null || tipus.isAmbAuditoria();
	}

	public int getPurgaDies(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.PURGA_DIES, tipus);
	}

	public int getPurgaDiesFinalitzat(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.PURGA_DIES_FINALITZAT, tipus);
	}

	public int getHistoricPurgaDies(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.HISTORIC_PURGA_DIES, tipus);
	}

	public int getPurgaMaxOperacions(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.PURGA_MAX_OPERACIONS, tipus);
	}

	/** Mida màxima d'un valor capturat; sense límit amb el retrocés al sistema de fitxers. */
	public int getValorMaxBytes(ExpedientTipus tipus) {
		return es.caib.helium.persistence.fitxers.MagatzemFitxers.isActiuRetroces()
				? Integer.MAX_VALUE
				: getInt(RetrocesParametreEnumDto.VALOR_MAX_BYTES, tipus);
	}

	/** Mida màxima d'un document capturat; sense límit amb el retrocés al sistema de fitxers. */
	public int getDocumentMaxBytes(ExpedientTipus tipus) {
		return es.caib.helium.persistence.fitxers.MagatzemFitxers.isActiuRetroces()
				? Integer.MAX_VALUE
				: getInt(RetrocesParametreEnumDto.DOCUMENT_MAX_BYTES, tipus);
	}

	/** Usuaris sense permís d'administració: només poden retrocedir les darreres N operacions (0 = sense límit). */
	public int getLimitOperacions(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.LIMIT_OPERACIONS, tipus);
	}

	/** Usuaris sense permís d'administració: només poden retrocedir operacions dels darrers N dies (0 = sense límit). */
	public int getLimitDies(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.LIMIT_DIES, tipus);
	}

	/** Desar valor vell i nou (resumits) a l'auditoria, no només els codis afectats. */
	public boolean isAuditoriaValors(ExpedientTipus tipus) {
		return getBoolean(RetrocesParametreEnumDto.AUDITORIA_VALORS, tipus);
	}

	/** Arxivat de l'auditoria dels expedients finalitzats: NO (tot a la base de dades) o DOCUMENT. */
	public ModeArxivat getAuditoriaArxivarMode(ExpedientTipus tipus) {
		try {
			return ModeArxivat.valueOf(getValor(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_MODE, tipus).toUpperCase());
		} catch (IllegalArgumentException ex) {
			return ModeArxivat.NO;
		}
	}

	/** Dies des de la finalització de l'expedient abans d'arxivar-ne l'auditoria. */
	public int getAuditoriaArxivarDiesFinalitzat(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_DIES_FINALITZAT, tipus);
	}

	/**
	 * Dies d'antiguitat a partir dels quals s'arxiven les operacions d'expedients oberts sense informació de retrocés
	 * (0 = no s'arxiven fins que l'expedient finalitza).
	 */
	/** Dies a partir dels quals les consultes es resumeixen per usuari i dia i el detall s'arxiva (0 = mai). */
	public int getAuditoriaConsultesArxivarDies(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_CONSULTES_ARXIVAR_DIES, tipus);
	}

	public int getAuditoriaArxivarDiesAntiguitat(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_DIES_ANTIGUITAT, tipus);
	}

	/** Desar l'índex resum (expedient i usuari) en arxivar, per a les cerques transversals. */
	public boolean isAuditoriaArxivarResum(ExpedientTipus tipus) {
		return getBoolean(RetrocesParametreEnumDto.AUDITORIA_ARXIVAR_RESUM, tipus);
	}

	/** Anys després dels quals s'esborra el resum de canvis de l'auditoria (0 = mai). */
	public int getAuditoriaDegradarAnys(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_DEGRADAR_ANYS, tipus);
	}

	/** Anys després dels quals s'esborra definitivament l'auditoria (0 = mai). */
	public int getAuditoriaPurgaAnys(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_PURGA_ANYS, tipus);
	}

	/** Dies després dels quals es torna a verificar una cadena de segells sense canvis (0 = no es reverifica). */
	public int getAuditoriaReverificarDies() {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_REVERIFICAR_DIES, null);
	}

	/** Registrar les consultes dels expedients del tipus. */
	public boolean isAuditoriaConsultes(ExpedientTipus tipus) {
		return isAuditoriaActiva(tipus) && getBoolean(RetrocesParametreEnumDto.AUDITORIA_CONSULTES, tipus);
	}

	/** Dies després dels quals s'esborra el registre de consultes (0 = mai). */
	public int getAuditoriaConsultesPurgaDies(ExpedientTipus tipus) {
		return getInt(RetrocesParametreEnumDto.AUDITORIA_CONSULTES_PURGA_DIES, tipus);
	}

	public int getPurgaLot() {
		return getInt(RetrocesParametreEnumDto.PURGA_LOT, null);
	}

	public int getPurgaDuradaMaxMinuts() {
		return getInt(RetrocesParametreEnumDto.PURGA_DURADA_MAX_MINUTS, null);
	}

	/** Programació (cron de Spring, 6 camps) de la purga; si el valor desat no és vàlid, la per defecte. */
	public String getPurgaCron() {
		return cron(valors());
	}

	// -----------------------------------------------------------------------------------------------------------------
	// Consulta i modificació dels valors desats (pantalles de paràmetres i del tipus d'expedient)
	// -----------------------------------------------------------------------------------------------------------------

	/** Valors globals desats (nom del paràmetre → valor); els que no hi són prenen el valor per defecte. */
	public Map<String, String> getValorsGlobals() {
		return perNom(valors().globals);
	}

	/**
	 * Valors per defecte que no surten de l'enum (nom del paràmetre → valor): els dels paràmetres que abans eren
	 * propietats del sistema i encara hi tenen valor ({@link RetrocesParametreEnumDto#isPropietatInicial()}).
	 */
	public Map<String, String> getValorsDefecte() {
		return perNom(valors().propietats);
	}

	/** Valors de les propietats del sistema dels paràmetres que abans ho eren (codi → valor). */
	private Map<String, String> propietats() {
		Map<String, String> resultat = new HashMap<>();
		if (environment == null) {
			return resultat;
		}
		for (RetrocesParametreEnumDto parametre : RetrocesParametreEnumDto.values()) {
			if (parametre.isPropietatInicial()) {
				String propietat = buit(environment.getProperty(parametre.getCodi()));
				if (propietat != null) {
					resultat.put(parametre.getCodi(), propietat.trim().toLowerCase());
				}
			}
		}
		return resultat;
	}

	/** Valors desats al tipus d'expedient (nom del paràmetre → valor); els que no hi són prenen el global. */
	public Map<String, String> getValorsTipus(Long expedientTipusId) {
		Map<String, String> perCodi = valors().perTipus.get(expedientTipusId);
		return perNom(perCodi != null ? perCodi : Collections.<String, String>emptyMap());
	}

	/**
	 * Valida i desa els valors globals (nom del paràmetre → valor; buit = valor per defecte) dins la transacció en curs.
	 *
	 * @return els errors (nom del paràmetre → tipus del paràmetre); si n'hi ha, no es desa res.
	 */
	public Map<String, String> desarGlobals(Map<String, String> valorsPerNom) {
		Map<RetrocesParametreEnumDto, String> normalitzats = new EnumMap<>(RetrocesParametreEnumDto.class);
		Map<String, String> errors = validar(valorsPerNom, false, normalitzats);
		if (!errors.isEmpty()) {
			return errors;
		}
		for (RetrocesParametreEnumDto parametre : RetrocesParametreEnumDto.values()) {
			if (!valorsPerNom.containsKey(parametre.name())) {
				continue;
			}
			String valor = normalitzats.get(parametre);
			Parametre entitat = parametreRepository.findByCodi(parametre.getCodi());
			if (valor == null) {
				if (entitat != null) {
					parametreRepository.delete(entitat);
				}
			} else if (entitat == null) {
				parametreRepository.save(Parametre.getBuilder(
						parametre.getCodi(),
						"Retrocés i auditoria: " + parametre.name(),
						null,
						valor).build());
			} else {
				entitat.setValor(valor);
			}
		}
		recarregarEnConfirmar();
		return errors;
	}

	/**
	 * Valida i desa els valors que el tipus d'expedient sobreescriu (buit = el global) dins la transacció en curs.
	 *
	 * @return els errors (nom del paràmetre → tipus del paràmetre); si n'hi ha, no es desa res.
	 */
	public Map<String, String> desarTipus(ExpedientTipus tipus, Map<String, String> valorsPerNom) {
		Map<RetrocesParametreEnumDto, String> normalitzats = new EnumMap<>(RetrocesParametreEnumDto.class);
		Map<String, String> errors = validar(valorsPerNom, true, normalitzats);
		if (!errors.isEmpty()) {
			return errors;
		}
		Map<String, String> parametres = tipus.getParametresRetroces();
		for (RetrocesParametreEnumDto parametre : RetrocesParametreEnumDto.values()) {
			if (!parametre.isPerTipus()) {
				parametres.remove(parametre.getCodi());
			} else if (valorsPerNom.containsKey(parametre.name())) {
				String valor = normalitzats.get(parametre);
				if (valor == null) {
					parametres.remove(parametre.getCodi());
				} else {
					parametres.put(parametre.getCodi(), valor);
				}
			}
		}
		recarregarEnConfirmar();
		return errors;
	}

	/** Torna a llegir els valors de la base de dades i, si ha canviat la programació de la purga, ho notifica. */
	public void recarregar() {
		Valors anteriors = valors;
		String cronAnterior = anteriors != null ? cron(anteriors) : null;
		Valors nous;
		try {
			nous = llegir();
		} catch (Exception ex) {
			log.warn("No s'han pogut llegir els paràmetres del retrocés i l'auditoria: " + ex.getMessage());
			if (valors == null) {
				valors = new Valors(Collections.<String, String>emptyMap(), Collections.<Long, Map<String, String>>emptyMap(), propietats(), System.currentTimeMillis());
			}
			return;
		}
		valors = nous;
		// El magatzem (helium-persistence) no llegeix els paràmetres: se li passa el mode en cada recàrrega
		es.caib.helium.persistence.fitxers.MagatzemFitxers.setRetroces(
				Boolean.parseBoolean(getValor(nous, RetrocesParametreEnumDto.RETROCES_FITXERS, null)));
		String cron = cron(nous);
		if (cronAnterior != null && !Objects.equals(cronAnterior, cron)) {
			log.info("Nova programació de la purga del retrocés i l'auditoria: " + cron);
			applicationEventPublisher.publishEvent(new PurgaCronCanviat(cron));
		}
	}

	/** Altres nodes: recull els canvis desats des d'un altre node (i reprograma la purga si cal). */
	@Scheduled(fixedDelay = REFRESC_MS, initialDelay = REFRESC_MS)
	public void refrescar() {
		recarregar();
	}

	// -----------------------------------------------------------------------------------------------------------------

	static Map<String, String> validar(
			Map<String, String> valorsPerNom,
			boolean perTipus,
			Map<RetrocesParametreEnumDto, String> normalitzats) {
		Map<String, String> errors = new LinkedHashMap<>();
		for (Map.Entry<String, String> entrada : valorsPerNom.entrySet()) {
			RetrocesParametreEnumDto parametre;
			try {
				parametre = RetrocesParametreEnumDto.valueOf(entrada.getKey());
			} catch (IllegalArgumentException ex) {
				continue;
			}
			if (perTipus && !parametre.isPerTipus()) {
				continue;
			}
			try {
				String valor = parametre.normalitzar(entrada.getValue());
				if (parametre == RetrocesParametreEnumDto.RETROCES_FITXERS && "true".equals(valor)
						&& !es.caib.helium.persistence.fitxers.MagatzemFitxers.isActiuRetrocesAuditoria()) {
					errors.put(parametre.name(), "SENSE_ARREL");
					continue;
				}
				if (valor != null && parametre.getTipus() == RetrocesParametreEnumDto.Tipus.CRON
						&& !CronExpression.isValidExpression(valor)) {
					throw new IllegalArgumentException(valor);
				}
				normalitzats.put(parametre, valor);
			} catch (IllegalArgumentException ex) {
				errors.put(parametre.name(), parametre.getTipus().name());
			}
		}
		return errors;
	}

	private void recarregarEnConfirmar() {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					recarregar();
				}
			});
		} else {
			recarregar();
		}
	}

	private Valors llegir() {
		Map<String, String> globals = new HashMap<>();
		for (Parametre entitat : parametreRepository.findAll()) {
			if (RetrocesParametreEnumDto.esParametreRetroces(entitat.getCodi()) && buit(entitat.getValor()) != null) {
				globals.put(entitat.getCodi(), entitat.getValor().trim());
			}
		}

		Map<Long, Map<String, String>> perTipus = new HashMap<>();
		for (Object[] fila : expedientTipusRepository.findParametresRetroces()) {
			String valor = buit((String) fila[2]);
			if (valor != null) {
				perTipus.computeIfAbsent((Long) fila[0], id -> new HashMap<>()).put((String) fila[1], valor.trim());
			}
		}
		return new Valors(globals, perTipus, propietats(), System.currentTimeMillis());
	}

	private Valors valors() {
		Valors actuals = valors;
		if (actuals == null || System.currentTimeMillis() - actuals.carregat > REFRESC_MS) {
			synchronized (this) {
				if (valors == actuals) {
					recarregar();
				}
			}
			actuals = valors;
		}
		return actuals;
	}

	/** Valor efectiu: el del tipus (si el paràmetre és per tipus), el global o el per defecte. */
	private String getValor(RetrocesParametreEnumDto parametre, ExpedientTipus tipus) {
		return getValor(valors(), parametre, tipus);
	}

	private static String cron(Valors actuals) {
		String cron = getValor(actuals, RetrocesParametreEnumDto.PURGA_CRON, null);
		return CronExpression.isValidExpression(cron) ? cron : RetrocesParametreEnumDto.PURGA_CRON.getDefecte();
	}

	private static String getValor(Valors actuals, RetrocesParametreEnumDto parametre, ExpedientTipus tipus) {
		String valor = null;
		if (tipus != null && tipus.getId() != null && parametre.isPerTipus()) {
			Map<String, String> delTipus = actuals.perTipus.get(tipus.getId());
			valor = delTipus != null ? delTipus.get(parametre.getCodi()) : null;
		}
		if (valor == null) {
			valor = actuals.globals.get(parametre.getCodi());
		}
		if (valor == null) {
			valor = actuals.propietats.get(parametre.getCodi());
		}
		return valor != null ? valor : parametre.getDefecte();
	}

	private int getInt(RetrocesParametreEnumDto parametre, ExpedientTipus tipus) {
		try {
			return Integer.parseInt(getValor(parametre, tipus));
		} catch (NumberFormatException ex) {
			return Integer.parseInt(parametre.getDefecte());
		}
	}

	private boolean getBoolean(RetrocesParametreEnumDto parametre, ExpedientTipus tipus) {
		return Boolean.parseBoolean(getValor(parametre, tipus));
	}

	private static Map<String, String> perNom(Map<String, String> perCodi) {
		Map<String, String> resultat = new LinkedHashMap<>();
		for (RetrocesParametreEnumDto parametre : RetrocesParametreEnumDto.values()) {
			String valor = perCodi.get(parametre.getCodi());
			if (valor != null) {
				resultat.put(parametre.name(), valor);
			}
		}
		return resultat;
	}

	private static String buit(String valor) {
		return valor == null || valor.isBlank() ? null : valor;
	}

	private static class Valors {
		final Map<String, String> globals;
		final Map<Long, Map<String, String>> perTipus;
		/** Valors de les propietats dels paràmetres que abans ho eren (codi → valor), entre el global i el defecte. */
		final Map<String, String> propietats;
		final long carregat;
		Valors(Map<String, String> globals, Map<Long, Map<String, String>> perTipus, Map<String, String> propietats, long carregat) {
			this.globals = globals;
			this.perTipus = perTipus;
			this.propietats = propietats;
			this.carregat = carregat;
		}
	}

}
