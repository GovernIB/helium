package es.caib.helium.persistence.fitxers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Properties;
import java.util.UUID;

import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.helium.integracio.plugins.emmagatzematge.ContingutNoTrobatException;
import es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgeException;
import es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePlugin;
import lombok.extern.slf4j.Slf4j;

/**
 * Emmagatzematge fora de la base de dades del contingut dels documents de Helium ({@code DocumentStore}), de les
 * dades de retrocés de cada operació ({@code RetrocesOperacio}) i de l'auditoria arxivada, a través del plugin
 * {@link EmmagatzematgePlugin}.
 *
 * <p>Actiu si hi ha plugin: la propietat {@value #PROPIETAT_PLUGIN_CLASSE} o, si no n'hi ha, la carpeta arrel
 * ({@code <prefix>fitxers.arrel} o l'antiga {@value #PROPIETAT_ARREL}), que fa servir la implementació per defecte
 * sobre el sistema de fitxers ({@value #CLASSE_SISTEMA_FITXERS}). El plugin rep les propietats amb el prefix
 * {@value #PREFIX_PLUGIN}. La propietat {@value #PROPIETAT_ABAST} diu què hi va: {@link Abast#RETROCES_AUDITORIA} (per
 * defecte) només les dades de retrocés i l'auditoria arxivada (els documents dels expedients continuen a la base de
 * dades), {@link Abast#TOTS} també els documents. Rutes (relatives; amb el sistema de fitxers, pensades perquè una
 * persona les pugui recórrer):</p>
 * <ul>
 * <li>{@code documents/<codi tipus>/<número expedient>/<nom>_<id curt>.<ext>} per als documents d'expedient;</li>
 * <li>{@code auditoria/<codi tipus>/<yyyy>/<MM>-<node>.jsonl.gz} i {@code auditoria/manifests/...} per a l'auditoria
 * arxivada (vegeu {@link SegmentsAuditoria});</li>
 * <li>{@code retroces/<codi entorn>/<codi tipus>/<número expedient>/<yyyyMM>-<node>.pack} per a les dades de
 * retrocés, només amb el paràmetre global {@code RETROCES_FITXERS} (que en recarregar-lo fixa {@link #setRetroces}; a
 * l'arrencada, la propietat {@value #PROPIETAT_RETROCES}) (vegeu {@link PaquetsRetroces}; les rutes antigues, una per
 * operació, es continuen llegint);</li>
 * <li>{@code <carpeta>/_altres/<any>/<mes>/...} si no se'n troba l'expedient.</li>
 * </ul>
 * <p>La carpeta de l'expedient la dona el {@link ResolutorCarpeta} registrat per la capa de serveis. La base de dades
 * només en guarda la ruta ({@code hel_document_store.fitxer}), així que canviar el número de l'expedient no mou res.
 * El contingut que ja és a la base de dades s'hi continua llegint; sense plugin, tot va a la base de dades.</p>
 *
 * <p>Les rutes desades no es modifiquen mai: un contingut nou és una ruta nova. Lligat a la transacció: si es desfà,
 * s'esborra el que s'ha escrit; el contingut substituït o dels documents esborrats s'esborra en confirmar-la.</p>
 *
 * <p>Estat estàtic perquè les entitats el puguin fer servir; el configura aquest component en arrencar.</p>
 */
@Slf4j
@Component
public class MagatzemFitxers {

	/** Prefix de les propietats del plugin d'emmagatzematge. */
	public static final String PREFIX_PLUGIN = "es.caib.helium.plugin.emmagatzematge.";
	/** Classe del plugin d'emmagatzematge ({@link EmmagatzematgePlugin}). */
	public static final String PROPIETAT_PLUGIN_CLASSE = PREFIX_PLUGIN + "class";
	/** Implementació per defecte, sobre una carpeta del sistema de fitxers (a helium-plugin-impl). */
	public static final String CLASSE_SISTEMA_FITXERS =
			"es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers";
	/** Carpeta arrel de la implementació per defecte. */
	public static final String PROPIETAT_PLUGIN_ARREL = PREFIX_PLUGIN + "fitxers.arrel";
	/** Nom antic de {@link #PROPIETAT_PLUGIN_ARREL} (es continua acceptant). */
	public static final String PROPIETAT_ARREL = "es.caib.helium.fitxers.arrel";
	public static final String CARPETA_DOCUMENTS = "documents";
	public static final String CARPETA_AUDITORIA = "auditoria";
	public static final String CARPETA_RETROCES = "retroces";
	public static final String PROPIETAT_ABAST = "es.caib.helium.fitxers.abast";
	/** Si la informació de retrocés va a l'emmagatzematge extern (cal també el plugin). */
	public static final String PROPIETAT_RETROCES = "es.caib.helium.retroces.fitxers";
	/** Nom del node per a les rutes on s'afegeix (per defecte, el nom de la màquina). */
	public static final String PROPIETAT_NODE = "es.caib.helium.node";

	/** Què es desa a l'emmagatzematge extern. */
	public enum Abast {
		/** Només les dades de retrocés i l'auditoria arxivada; els documents dels expedients, a la base de dades. */
		RETROCES_AUDITORIA,
		/** També els documents dels expedients. */
		TOTS
	}

	public static final String CARPETA_ALTRES = "_altres";

	/** Dona la carpeta d'expedient ({@code <codi tipus>/<número>}) d'un document, o {@code null} si no en té. */
	public interface ResolutorCarpeta {
		String carpetaExpedient(String processInstanceId);

		/** Carpeta per l'id de l'expedient. */
		default String carpetaExpedient(Long expedientId) {
			return null;
		}

		/** Carpeta de les dades de retrocés de l'expedient ({@code <codi entorn>/<codi tipus>/<número>}). */
		default String carpetaRetroces(Long expedientId) {
			return carpetaExpedient(expedientId);
		}
	}

	private static volatile EmmagatzematgePlugin plugin;
	private static volatile ResolutorCarpeta resolutor;
	private static volatile Abast abast = Abast.RETROCES_AUDITORIA;
	private static volatile boolean retroces;

	public static void setResolutor(ResolutorCarpeta nouResolutor) {
		resolutor = nouResolutor;
	}

	public MagatzemFitxers(Environment environment) {
		String valorAbast = environment.getProperty(PROPIETAT_ABAST);
		setAbast(valorAbast != null && !valorAbast.isBlank() ? Abast.valueOf(valorAbast.trim().toUpperCase()) : Abast.RETROCES_AUDITORIA);
		setPlugin(crearPlugin(environment));
		setRetroces(Boolean.parseBoolean(environment.getProperty(PROPIETAT_RETROCES, "false").trim()));
		PaquetsRetroces.setNode(environment.getProperty(PROPIETAT_NODE, System.getProperty("jboss.node.name")));
		if (retroces && plugin == null) {
			log.warn("La propietat {} és activa però no hi ha plugin d'emmagatzematge ({} o {}): la informació de retrocés anirà a la base de dades",
					PROPIETAT_RETROCES, PROPIETAT_PLUGIN_CLASSE, PROPIETAT_PLUGIN_ARREL);
		}
	}

	/** Instancia el plugin configurat, o {@code null} si no n'hi ha. */
	static EmmagatzematgePlugin crearPlugin(Environment environment) {
		Properties propietats = propietats(environment, PREFIX_PLUGIN);
		String arrel = propietats.getProperty(PROPIETAT_PLUGIN_ARREL);
		if (arrel == null || arrel.isBlank()) {
			String antiga = environment.getProperty(PROPIETAT_ARREL);
			if (antiga != null && !antiga.isBlank()) {
				propietats.setProperty(PROPIETAT_PLUGIN_ARREL, antiga.trim());
				arrel = antiga;
			}
		}
		String classe = propietats.getProperty(PROPIETAT_PLUGIN_CLASSE);
		if (classe == null || classe.isBlank()) {
			if (arrel == null || arrel.isBlank()) {
				return null;
			}
			classe = CLASSE_SISTEMA_FITXERS;
		}
		try {
			return (EmmagatzematgePlugin) Class.forName(classe.trim())
					.getDeclaredConstructor(String.class, Properties.class)
					.newInstance(PREFIX_PLUGIN, propietats);
		} catch (java.lang.reflect.InvocationTargetException ex) {
			throw new IllegalStateException("No s'ha pogut crear el plugin d'emmagatzematge " + classe + ": "
					+ ex.getCause().getMessage(), ex.getCause());
		} catch (ReflectiveOperationException | ClassCastException ex) {
			throw new IllegalStateException("No s'ha pogut crear el plugin d'emmagatzematge " + classe
					+ " (ha d'implementar " + EmmagatzematgePlugin.class.getName() + " i tenir el constructor (String, Properties))", ex);
		}
	}

	/** Propietats amb el prefix; les fonts de més prioritat guanyen. */
	private static Properties propietats(Environment environment, String prefix) {
		Properties propietats = new Properties();
		if (environment instanceof ConfigurableEnvironment) {
			for (PropertySource<?> font : ((ConfigurableEnvironment) environment).getPropertySources()) {
				if (font instanceof EnumerablePropertySource<?>) {
					for (String nom : ((EnumerablePropertySource<?>) font).getPropertyNames()) {
						if (nom.startsWith(prefix) && !propietats.containsKey(nom)) {
							String valor = environment.getProperty(nom);
							if (valor != null) {
								propietats.setProperty(nom, valor);
							}
						}
					}
				}
			}
		}
		return propietats;
	}

	/** Activa o desactiva el mode extern del retrocés. Públic per a les proves. */
	public static void setRetroces(boolean actiu) {
		retroces = actiu;
	}

	public static void setAbast(Abast nouAbast) {
		abast = nouAbast != null ? nouAbast : Abast.RETROCES_AUDITORIA;
	}

	/** Fixa el plugin ({@code null} desactiva l'emmagatzematge extern). Públic per a les proves. */
	public static void setPlugin(EmmagatzematgePlugin nouPlugin) {
		plugin = nouPlugin;
		if (nouPlugin != null) {
			log.info("Emmagatzematge extern: {} (abast {})", nouPlugin.getDescripcio(), abast);
		}
	}

	/** Descripció del plugin, o {@code null} si no n'hi ha. */
	public static String getDescripcio() {
		EmmagatzematgePlugin actual = plugin;
		return actual != null ? actual.getDescripcio() : null;
	}

	/** Si els documents dels expedients van a l'emmagatzematge extern (abast {@link Abast#TOTS}). */
	public static boolean isActiuDocuments() {
		return plugin != null && abast == Abast.TOTS;
	}

	/** Si hi ha emmagatzematge extern (l'auditoria arxivada hi va). */
	public static boolean isActiuRetrocesAuditoria() {
		return plugin != null;
	}

	/**
	 * Si la informació de retrocés de les operacions noves va a l'emmagatzematge extern (plugin i
	 * {@value #PROPIETAT_RETROCES} / paràmetre {@code RETROCES_FITXERS}). Les operacions ja desades es llegeixen d'on
	 * són, sigui quin sigui el mode.
	 */
	public static boolean isActiuRetroces() {
		return plugin != null && retroces;
	}

	/**
	 * Desa el contingut en una ruta nova i la retorna.
	 *
	 * @param carpeta {@link #CARPETA_DOCUMENTS} o {@link #CARPETA_AUDITORIA}
	 * @param processInstanceId per trobar la carpeta de l'expedient
	 * @param arxiuNom nom original, per al nom del fitxer (pot ser null)
	 */
	public static String desar(String carpeta, String processInstanceId, String arxiuNom, byte[] contingut) {
		return escriure(carpeta + "/" + carpetaExpedient(processInstanceId, null) + "/" + nomFitxer(arxiuNom), contingut);
	}

	/**
	 * Afegeix les dades de retrocés d'una operació a la ruta del mes en curs de l'expedient (d'aquest node) i en
	 * retorna la referència.
	 */
	public static PaquetsRetroces.Referencia desarRetroces(Long expedientId, Long accioId, byte[] dades) {
		String ruta = PaquetsRetroces.rutaFitxer(carpetaNeta(carpetaRetroces(expedientId)), java.time.YearMonth.now());
		return PaquetsRetroces.afegir(pluginActiu(), ruta, accioId != null ? accioId : 0L, expedientId != null ? expedientId : 0L, dades);
	}

	/**
	 * Dades de retrocés d'una operació: una entrada d'un {@code .pack} o, si {@code posicio} és null, una ruta antiga
	 * sencera (una per operació).
	 *
	 * @throws FitxerNoDisponibleException si no es poden llegir.
	 */
	public static byte[] llegirRetroces(String ruta, Long posicio, Integer longitud, String hash) {
		EmmagatzematgePlugin actual = pluginPerLlegir(ruta);
		if (posicio == null) {
			try {
				return actual.llegir(ruta);
			} catch (ContingutNoTrobatException ex) {
				throw new FitxerNoDisponibleException(ruta, "el fitxer no existeix");
			} catch (RuntimeException ex) {
				throw new FitxerNoDisponibleException(ruta, ex.getMessage());
			}
		}
		return PaquetsRetroces.llegir(actual, ruta, posicio, longitud != null ? longitud : 0, hash);
	}

	/**
	 * Afegeix un bloc d'auditoria arxivada (membre gzip) al segment del mes en curs del tipus (d'aquest node) i en
	 * retorna la referència. Cal el plugin ({@link #isActiuRetrocesAuditoria()}).
	 */
	public static PaquetsRetroces.Referencia desarBlocAuditoria(String tipusCodi, boolean consultes, byte[] bloc) {
		return SegmentsAuditoria.afegir(pluginActiu(), SegmentsAuditoria.rutaSegment(tipusCodi, consultes, LocalDate.now()), bloc);
	}

	/**
	 * Bloc d'auditoria arxivada d'un segment, amb el hash comprovat.
	 *
	 * @throws FitxerNoDisponibleException si no es pot llegir.
	 */
	public static byte[] llegirBlocAuditoria(String ruta, long posicio, int longitud, String hash) {
		return SegmentsAuditoria.llegir(pluginPerLlegir(ruta), ruta, posicio, longitud, hash);
	}

	/** Desa un manifest d'auditoria i en retorna la ruta. */
	public static String desarManifest(LocalDate dia, long id, byte[] contingut) {
		return escriure(SegmentsAuditoria.rutaManifest(dia, id), contingut);
	}

	/** Desa la signatura d'un manifest ({@code <manifest>.sig}). */
	public static String desarSignaturaManifest(String rutaManifest, byte[] signatura) {
		return escriure(rutaManifest + ".sig", signatura);
	}

	/** Si la ruta existeix (per comprovar les referències de la informació de retrocés). */
	public static boolean existeix(String ruta) {
		EmmagatzematgePlugin actual = plugin;
		return actual != null && actual.existeix(ruta);
	}

	private static String escriure(String ruta, byte[] contingut) {
		try {
			pluginActiu().desar(ruta, contingut);
		} catch (EmmagatzematgeException ex) {
			throw new UncheckedIOException(new IOException("No s'ha pogut desar " + ruta + ": " + ex.getMessage(), ex));
		}
		return ruta;
	}

	public static byte[] llegir(String ruta) {
		try {
			return pluginActiu().llegir(ruta);
		} catch (EmmagatzematgeException ex) {
			throw new UncheckedIOException(new IOException("No s'ha pogut llegir el document " + ruta + ": " + ex.getMessage(), ex));
		}
	}

	/** Esborra la ruta ara. Un error només s'anota: un contingut orfe no fa mal. */
	public static void esborrar(String ruta) {
		EmmagatzematgePlugin actual = plugin;
		if (actual == null) {
			log.warn("No s'ha esborrat {}: no hi ha plugin d'emmagatzematge", ruta);
			return;
		}
		try {
			actual.esborrar(ruta);
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut esborrar {}: {}", ruta, ex.getMessage());
		}
	}

	/** Esborra la ruta si la transacció actual es desfà (un contingut que s'acaba d'escriure). */
	public static void esborrarSiEsDesfa(String ruta) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					if (status != STATUS_COMMITTED) {
						esborrar(ruta);
					}
				}
			});
		}
	}

	/** Esborra la ruta quan es confirmi la transacció actual (ara, si no n'hi ha). */
	public static void esborrarEnConfirmar(String ruta) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					if (status == STATUS_COMMITTED) {
						esborrar(ruta);
					}
				}
			});
		} else {
			esborrar(ruta);
		}
	}

	private static String carpetaRetroces(Long expedientId) {
		ResolutorCarpeta actual = resolutor;
		if (actual != null && expedientId != null) {
			try {
				return actual.carpetaRetroces(expedientId);
			} catch (RuntimeException ex) {
				log.debug("No s'ha trobat l'expedient {}: {}", expedientId, ex.getMessage());
			}
		}
		return null;
	}

	/** Carpeta neta ({@link #netejar} per segment) o, si no n'hi ha, {@code _altres/<any>/<mes>}. */
	private static String carpetaNeta(String carpeta) {
		if (carpeta != null) {
			StringBuilder neta = new StringBuilder();
			for (String part : carpeta.split("/")) {
				String segment = netejar(part);
				if (!segment.isEmpty()) {
					neta.append(neta.length() > 0 ? "/" : "").append(segment);
				}
			}
			if (neta.length() > 0) {
				return neta.toString();
			}
		}
		LocalDate avui = LocalDate.now();
		return String.format("%s/%04d/%02d", CARPETA_ALTRES, avui.getYear(), avui.getMonthValue());
	}

	private static String carpetaExpedient(String processInstanceId, Long expedientId) {
		String carpeta = null;
		ResolutorCarpeta actual = resolutor;
		if (actual != null && (processInstanceId != null || expedientId != null)) {
			try {
				carpeta = processInstanceId != null
						? actual.carpetaExpedient(processInstanceId)
						: actual.carpetaExpedient(expedientId);
			} catch (RuntimeException ex) {
				log.debug("No s'ha trobat l'expedient (processInstanceId={}, expedientId={}): {}", processInstanceId, expedientId, ex.getMessage());
			}
		}
		return carpetaNeta(carpeta);
	}

	/** {@code <nom>_<8 caràcters aleatoris>.<extensió>}: llegible i sense col·lisions. */
	static String nomFitxer(String arxiuNom) {
		String unic = UUID.randomUUID().toString().substring(0, 8);
		String nom = arxiuNom != null ? netejar(arxiuNom) : "";
		if (nom.isEmpty()) {
			return unic;
		}
		int punt = nom.lastIndexOf('.');
		String base = punt > 0 ? nom.substring(0, punt) : nom;
		String extensio = punt > 0 ? nom.substring(punt) : "";
		if (base.length() > 100) {
			base = base.substring(0, 100);
		}
		if (extensio.length() > 20) {
			extensio = "";
		}
		return base + "_" + unic + extensio;
	}

	/** Només lletres, xifres, '.', '-' i '_' (la resta, '_'); sense '.' al principi. */
	static String netejar(String text) {
		String net = java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.replaceAll("[^A-Za-z0-9._-]", "_")
				.replaceAll("_{2,}", "_");
		while (net.startsWith(".")) {
			net = net.substring(1);
		}
		return net;
	}

	private static EmmagatzematgePlugin pluginActiu() {
		EmmagatzematgePlugin actual = plugin;
		if (actual == null) {
			throw new IllegalStateException("El contingut és a l'emmagatzematge extern i no hi ha plugin d'emmagatzematge ("
					+ PROPIETAT_PLUGIN_CLASSE + " o " + PROPIETAT_PLUGIN_ARREL + ")");
		}
		return actual;
	}

	private static EmmagatzematgePlugin pluginPerLlegir(String ruta) {
		EmmagatzematgePlugin actual = plugin;
		if (actual == null) {
			throw new FitxerNoDisponibleException(ruta, "no hi ha plugin d'emmagatzematge configurat");
		}
		return actual;
	}

}
