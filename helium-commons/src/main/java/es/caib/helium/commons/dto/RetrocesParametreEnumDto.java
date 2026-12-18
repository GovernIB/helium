package es.caib.helium.commons.dto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Paràmetres del retrocés i de l'auditoria. Els valors globals es desen a {@code hel_parametre} (amb el {@link #getCodi()
 * codi}) i s'editen a Administració &gt; Paràmetres aplicació; els marcats {@link #isPerTipus() per tipus} es poden
 * sobreescriure a cada tipus d'expedient (pipella "Retrocés i auditoria", taula {@code hel_expedient_tipus_param}). Un
 * valor buit vol dir "el valor global" (per tipus) o "el valor per defecte" (global).
 *
 * <p>Per afegir un paràmetre n'hi ha prou amb una entrada aquí i els missatges {@code retroces.parametre.<NOM>} i
 * {@code retroces.parametre.<NOM>.info}: la UI i la validació són genèriques.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public enum RetrocesParametreEnumDto {

	// Retrocés
	ACTIU(Grup.RETROCES, "general", "es.caib.helium.retroces.actiu", Tipus.BOOLEA, "true", false, 0),
	VALOR_MAX_BYTES(Grup.RETROCES, "general", "es.caib.helium.retroces.valor.max.bytes", Tipus.ENTER, String.valueOf(256 * 1024), true, 0),
	DOCUMENT_MAX_BYTES(Grup.RETROCES, "general", "es.caib.helium.retroces.document.max.bytes", Tipus.ENTER, String.valueOf(1024 * 1024), true, 0),
	RETROCES_FITXERS(Grup.RETROCES, "emmagatzematge", "es.caib.helium.retroces.fitxers", Tipus.BOOLEA, "false", false, 0),
	ARXIU_VERSIONAT(Grup.RETROCES, "emmagatzematge", "es.caib.helium.arxiu.versionat", Tipus.BOOLEA, "false", false, 0),
	LIMIT_OPERACIONS(Grup.RETROCES, "limits", "es.caib.helium.retroces.limit.operacions", Tipus.ENTER, "0", true, 0),
	LIMIT_DIES(Grup.RETROCES, "limits", "es.caib.helium.retroces.limit.dies", Tipus.ENTER, "0", true, 0),
	PURGA_DIES(Grup.RETROCES, "purga", "es.caib.helium.retroces.purga.dies", Tipus.ENTER, "90", true, 0),
	PURGA_DIES_FINALITZAT(Grup.RETROCES, "purga", "es.caib.helium.retroces.purga.dies.finalitzat", Tipus.ENTER, "15", true, -1),
	PURGA_MAX_OPERACIONS(Grup.RETROCES, "purga", "es.caib.helium.retroces.purga.max.operacions", Tipus.ENTER, "200", true, 0),
	HISTORIC_PURGA_DIES(Grup.RETROCES, "historic", "es.caib.helium.motor.historic.purga.dies", Tipus.ENTER, "15", true, -1),
	PURGA_CRON(Grup.RETROCES, "programacio", "es.caib.helium.retroces.purga.cron", Tipus.CRON, "0 0 2 * * *", false, 0),
	PURGA_LOT(Grup.RETROCES, "programacio", "es.caib.helium.retroces.purga.lot", Tipus.ENTER, "1000", false, 1),
	PURGA_DURADA_MAX_MINUTS(Grup.RETROCES, "programacio", "es.caib.helium.retroces.purga.durada.max.minuts", Tipus.ENTER, "60", false, 1),

	// Auditoria
	AUDITORIA_VALORS(Grup.AUDITORIA, "registre", "es.caib.helium.auditoria.valors", Tipus.BOOLEA, "false", true, 0),
	AUDITORIA_ARXIVAR_MODE(Grup.AUDITORIA, "arxivat", "es.caib.helium.auditoria.arxivar.mode", Tipus.OPCIONS, "NO", true, 0, "NO", "DOCUMENT"),
	AUDITORIA_ARXIVAR_DIES_FINALITZAT(Grup.AUDITORIA, "arxivat", "es.caib.helium.auditoria.arxivar.dies.finalitzat", Tipus.ENTER, "30", true, 0),
	AUDITORIA_ARXIVAR_DIES_ANTIGUITAT(Grup.AUDITORIA, "arxivat", "es.caib.helium.auditoria.arxivar.dies.antiguitat", Tipus.ENTER, "0", true, 0),
	AUDITORIA_ARXIVAR_RESUM(Grup.AUDITORIA, "arxivat", "es.caib.helium.auditoria.arxivar.resum", Tipus.BOOLEA, "true", true, 0),
	AUDITORIA_DEGRADAR_ANYS(Grup.AUDITORIA, "retencio", "es.caib.helium.auditoria.degradar.anys", Tipus.ENTER, "0", true, 0),
	AUDITORIA_PURGA_ANYS(Grup.AUDITORIA, "retencio", "es.caib.helium.auditoria.purga.anys", Tipus.ENTER, "0", true, 0),
	AUDITORIA_REVERIFICAR_DIES(Grup.AUDITORIA, "integritat", "es.caib.helium.auditoria.reverificar.dies", Tipus.ENTER, "30", false, 0),
	AUDITORIA_MANIFEST_SIGNAR(Grup.AUDITORIA, "integritat", "es.caib.helium.auditoria.manifest.signar", Tipus.BOOLEA, "false", false, 0),
	AUDITORIA_CONSULTES(Grup.AUDITORIA, "consultes", "es.caib.helium.auditoria.consultes", Tipus.BOOLEA, "false", true, 0),
	AUDITORIA_CONSULTES_ARXIVAR_DIES(Grup.AUDITORIA, "consultes", "es.caib.helium.auditoria.consultes.arxivar.dies", Tipus.ENTER, "0", true, 0),
	AUDITORIA_CONSULTES_PURGA_DIES(Grup.AUDITORIA, "consultes", "es.caib.helium.auditoria.consultes.purga.dies", Tipus.ENTER, "0", true, 0);

	/** Pestanya de la pantalla de paràmetres. */
	public enum Grup { RETROCES, AUDITORIA }

	public enum Tipus { ENTER, BOOLEA, OPCIONS, CRON }

	private final Grup grup;
	private final String seccio;
	private final String codi;
	private final Tipus tipus;
	private final String defecte;
	private final boolean perTipus;
	private final int minim;
	private final List<String> opcions;

	RetrocesParametreEnumDto(Grup grup, String seccio, String codi, Tipus tipus, String defecte, boolean perTipus, int minim, String... opcions) {
		this.grup = grup;
		this.seccio = seccio;
		this.codi = codi;
		this.tipus = tipus;
		this.defecte = defecte;
		this.perTipus = perTipus;
		this.minim = minim;
		this.opcions = Collections.unmodifiableList(Arrays.asList(opcions));
	}

	public String getNom() { return name(); }
	public Grup getGrup() { return grup; }
	public String getSeccio() { return seccio; }
	/** Codi a {@code hel_parametre} i {@code hel_expedient_tipus_param}. */
	public String getCodi() { return codi; }
	public Tipus getTipus() { return tipus; }
	public String getDefecte() { return defecte; }
	public boolean isPerTipus() { return perTipus; }
	public int getMinim() { return minim; }
	public List<String> getOpcions() { return opcions; }

	public static RetrocesParametreEnumDto perCodi(String codi) {
		for (RetrocesParametreEnumDto parametre : values()) {
			if (parametre.codi.equals(codi)) {
				return parametre;
			}
		}
		return null;
	}

	public static List<RetrocesParametreEnumDto> perGrup(Grup grup, boolean nomesPerTipus) {
		List<RetrocesParametreEnumDto> resultat = new ArrayList<>();
		for (RetrocesParametreEnumDto parametre : values()) {
			if (parametre.grup == grup && (!nomesPerTipus || parametre.perTipus)) {
				resultat.add(parametre);
			}
		}
		return resultat;
	}

	/**
	 * Com {@link #perGrup(Grup, boolean)}; amb la informació de retrocés al sistema de fitxers
	 * (paràmetre {@link #RETROCES_FITXERS}) sense els llindars de captura, que no s'hi apliquen.
	 */
	public static List<RetrocesParametreEnumDto> perGrup(Grup grup, boolean nomesPerTipus, boolean retrocesFitxers) {
		List<RetrocesParametreEnumDto> resultat = perGrup(grup, nomesPerTipus);
		if (retrocesFitxers) {
			resultat.removeIf(RetrocesParametreEnumDto::isLlindarCaptura);
		}
		return resultat;
	}

	/**
	 * Paràmetres que abans eren propietats del sistema: sense valor global desat, s'agafa el de la propietat amb el
	 * mateix codi (si n'hi ha) en lloc del per defecte, perquè les instal·lacions que ja la tenen no canviïn.
	 */
	public boolean isPropietatInicial() {
		return this == RETROCES_FITXERS || this == ARXIU_VERSIONAT || this == AUDITORIA_MANIFEST_SIGNAR;
	}

	/** Llindar de mida per capturar un valor o un document: només s'aplica amb el retrocés a la base de dades. */
	public boolean isLlindarCaptura() {
		return this == VALOR_MAX_BYTES || this == DOCUMENT_MAX_BYTES;
	}

	/** Si el codi és d'un paràmetre del retrocés o de l'auditoria (no es mostra a la pestanya general). */
	public static boolean esParametreRetroces(String codi) {
		return perCodi(codi) != null;
	}

	/**
	 * Normalitza i valida un valor (sense el CRON, que es valida al servei).
	 *
	 * @return el valor normalitzat, o null si és buit.
	 * @throws IllegalArgumentException si no és vàlid.
	 */
	public String normalitzar(String valor) {
		if (valor == null || valor.trim().isEmpty()) {
			return null;
		}
		String text = valor.trim();
		switch (tipus) {
		case ENTER:
			int enter;
			try {
				enter = Integer.parseInt(text);
			} catch (NumberFormatException ex) {
				throw new IllegalArgumentException(text);
			}
			if (enter < minim) {
				throw new IllegalArgumentException(text);
			}
			return String.valueOf(enter);
		case BOOLEA:
			if (!"true".equalsIgnoreCase(text) && !"false".equalsIgnoreCase(text)) {
				throw new IllegalArgumentException(text);
			}
			return text.toLowerCase();
		case OPCIONS:
			String opcio = text.toUpperCase();
			if (!opcions.contains(opcio)) {
				throw new IllegalArgumentException(text);
			}
			return opcio;
		default:
			return text;
		}
	}

}
