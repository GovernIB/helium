package es.caib.helium.logic.retroces;

import org.springframework.stereotype.Component;

import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.persistence.entity.ExpedientTipus;

/**
 * Configuració del retrocés i de l'auditoria. Les propietats són globals ({@code es.caib.helium.retroces.*}) i cada
 * tipus d'expedient les pot sobreescriure afegint {@code .tipus.<codi del tipus>} al nom (p. ex.
 * {@code es.caib.helium.retroces.purga.dies.tipus.LIC=15}). El retrocés només és actiu als tipus que el tenen marcat
 * ("Amb retroacció").
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class RetrocesConfig {

	private static final String PREFIX = "es.caib.helium.retroces.";

	public static final String ACTIU = PREFIX + "actiu";
	public static final String PURGA_DIES = PREFIX + "purga.dies";
	public static final String PURGA_DIES_FINALITZAT = PREFIX + "purga.dies.finalitzat";
	public static final String PURGA_MAX_OPERACIONS = PREFIX + "purga.max.operacions";
	public static final String PURGA_CRON = PREFIX + "purga.cron";
	public static final String PURGA_LOT = PREFIX + "purga.lot";
	public static final String PURGA_DURADA_MAX_MINUTS = PREFIX + "purga.durada.max.minuts";
	public static final String VALOR_MAX_BYTES = PREFIX + "valor.max.bytes";
	public static final String DOCUMENT_MAX_BYTES = PREFIX + "document.max.bytes";
	/** Usuaris sense permís d'administració: només poden retrocedir les darreres N operacions (0 = sense límit). */
	public static final String LIMIT_OPERACIONS = PREFIX + "limit.operacions";
	/** Usuaris sense permís d'administració: només poden retrocedir operacions dels darrers N dies (0 = sense límit). */
	public static final String LIMIT_DIES = PREFIX + "limit.dies";
	/** Desar valor vell i nou (resumits) a l'auditoria, no només els codis afectats. */
	public static final String AUDITORIA_VALORS = "es.caib.helium.auditoria.valors";

	private static final String PREFIX_AUDITORIA = "es.caib.helium.auditoria.";
	/** Arxivat de l'auditoria dels expedients finalitzats: NO (tot a la base de dades) o DOCUMENT. */
	public static final String AUDITORIA_ARXIVAR_MODE = PREFIX_AUDITORIA + "arxivar.mode";
	/** Dies des de la finalització de l'expedient abans d'arxivar-ne l'auditoria. */
	public static final String AUDITORIA_ARXIVAR_DIES_FINALITZAT = PREFIX_AUDITORIA + "arxivar.dies.finalitzat";
	/** Desar l'índex resum (expedient i usuari) en arxivar, per a les cerques transversals. */
	public static final String AUDITORIA_ARXIVAR_RESUM = PREFIX_AUDITORIA + "arxivar.resum";
	/** Anys després dels quals s'esborra el resum de canvis de l'auditoria (0 = mai). */
	public static final String AUDITORIA_DEGRADAR_ANYS = PREFIX_AUDITORIA + "degradar.anys";
	/** Anys després dels quals s'esborra definitivament l'auditoria (0 = mai). */
	public static final String AUDITORIA_PURGA_ANYS = PREFIX_AUDITORIA + "purga.anys";

	public static final String PURGA_CRON_DEFECTE = "0 0 2 * * *";

	public enum ModeArxivat { NO, DOCUMENT }

	/** Retrocés actiu per al tipus d'expedient (global i marca del tipus). */
	public boolean isActiu(ExpedientTipus tipus) {
		return tipus != null
				&& tipus.isAmbRetroaccio()
				&& getBoolean(ACTIU, tipus, true);
	}

	public int getPurgaDies(ExpedientTipus tipus) {
		return getInt(PURGA_DIES, tipus, 90);
	}

	public int getPurgaDiesFinalitzat(ExpedientTipus tipus) {
		return getInt(PURGA_DIES_FINALITZAT, tipus, 15);
	}

	public int getPurgaMaxOperacions(ExpedientTipus tipus) {
		return getInt(PURGA_MAX_OPERACIONS, tipus, 200);
	}

	public int getValorMaxBytes(ExpedientTipus tipus) {
		return getInt(VALOR_MAX_BYTES, tipus, 256 * 1024);
	}

	public int getDocumentMaxBytes(ExpedientTipus tipus) {
		return getInt(DOCUMENT_MAX_BYTES, tipus, 5 * 1024 * 1024);
	}

	public int getLimitOperacions(ExpedientTipus tipus) {
		return getInt(LIMIT_OPERACIONS, tipus, 0);
	}

	public int getLimitDies(ExpedientTipus tipus) {
		return getInt(LIMIT_DIES, tipus, 0);
	}

	public boolean isAuditoriaValors(ExpedientTipus tipus) {
		return getBoolean(AUDITORIA_VALORS, tipus, false);
	}

	public ModeArxivat getAuditoriaArxivarMode(ExpedientTipus tipus) {
		String valor = getProperty(AUDITORIA_ARXIVAR_MODE, tipus);
		try {
			return valor != null ? ModeArxivat.valueOf(valor.trim().toUpperCase()) : ModeArxivat.NO;
		} catch (IllegalArgumentException ex) {
			return ModeArxivat.NO;
		}
	}

	public int getAuditoriaArxivarDiesFinalitzat(ExpedientTipus tipus) {
		return getInt(AUDITORIA_ARXIVAR_DIES_FINALITZAT, tipus, 30);
	}

	public boolean isAuditoriaArxivarResum(ExpedientTipus tipus) {
		return getBoolean(AUDITORIA_ARXIVAR_RESUM, tipus, true);
	}

	public int getAuditoriaDegradarAnys(ExpedientTipus tipus) {
		return getInt(AUDITORIA_DEGRADAR_ANYS, tipus, 0);
	}

	public int getAuditoriaPurgaAnys(ExpedientTipus tipus) {
		return getInt(AUDITORIA_PURGA_ANYS, tipus, 0);
	}

	public int getPurgaLot() {
		return getInt(PURGA_LOT, null, 1000);
	}

	public int getPurgaDuradaMaxMinuts() {
		return getInt(PURGA_DURADA_MAX_MINUTS, null, 60);
	}

	public String getPurgaCron() {
		String valor = getProperty(PURGA_CRON, null);
		return valor != null ? valor : PURGA_CRON_DEFECTE;
	}

	private int getInt(String propietat, ExpedientTipus tipus, int defecte) {
		String valor = getProperty(propietat, tipus);
		if (valor != null) {
			try {
				return Integer.parseInt(valor.trim());
			} catch (NumberFormatException ex) {
				// valor per defecte
			}
		}
		return defecte;
	}

	private boolean getBoolean(String propietat, ExpedientTipus tipus, boolean defecte) {
		String valor = getProperty(propietat, tipus);
		return valor != null ? Boolean.parseBoolean(valor.trim()) : defecte;
	}

	private String getProperty(String propietat, ExpedientTipus tipus) {
		GlobalProperties properties;
		try {
			properties = GlobalProperties.getInstance();
		} catch (Exception ex) {
			return null;
		}
		if (properties == null) {
			return null;
		}
		String valor = null;
		if (tipus != null && tipus.getCodi() != null) {
			valor = buit(properties.getProperty(propietat + ".tipus." + tipus.getCodi()));
		}
		return valor != null ? valor : buit(properties.getProperty(propietat));
	}

	private static String buit(String valor) {
		return valor == null || valor.isBlank() ? null : valor;
	}

}
