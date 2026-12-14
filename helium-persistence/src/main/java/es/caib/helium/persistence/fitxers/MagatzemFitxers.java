package es.caib.helium.persistence.fitxers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.extern.slf4j.Slf4j;

/**
 * Magatzem al sistema de fitxers del contingut dels documents de Helium ({@code DocumentStore}) i de les dades de
 * retrocés de cada operació ({@code RetrocesOperacio}).
 *
 * <p>Actiu si la propietat {@value #PROPIETAT_ARREL} indica una carpeta. La propietat {@value #PROPIETAT_ABAST} diu què
 * hi va: {@link Abast#RETROCES_AUDITORIA} (per defecte) només les dades de retrocés i l'auditoria arxivada (els
 * documents dels expedients continuen a la base de dades), {@link Abast#TOTS} també els documents. Estructura, pensada
 * perquè una persona la pugui recórrer:</p>
 * <ul>
 * <li>{@code <arrel>/documents/<codi tipus>/<número expedient>/<nom>_<id curt>.<ext>} per als documents d'expedient;</li>
 * <li>{@code <arrel>/auditoria/<codi tipus>/<número expedient>/...} per a l'auditoria arxivada;</li>
 * <li>{@code <arrel>/retroces/<codi tipus>/<número expedient>/<data>_<id curt>.gz} per a les dades de retrocés;</li>
 * <li>{@code <arrel>/<carpeta>/_altres/<any>/<mes>/...} si no se'n troba l'expedient.</li>
 * </ul>
 * <p>La carpeta de l'expedient la dona el {@link ResolutorCarpeta} registrat per la capa de serveis. La base de dades
 * només en guarda la ruta relativa ({@code hel_document_store.fitxer}), així que canviar el número de l'expedient no
 * mou els fitxers ja desats. Els
 * documents que ja tenen el contingut a la base de dades s'hi continuen llegint; sense la propietat, tot va a la base
 * de dades com abans.</p>
 *
 * <p>Els fitxers no es modifiquen mai: un contingut nou és un fitxer nou. Lligat a la transacció: si es desfà,
 * s'esborren els fitxers escrits; els fitxers substituïts o dels documents esborrats s'esborren en confirmar-la.</p>
 *
 * <p>Estat estàtic perquè l'entitat {@code DocumentStore} el pugui fer servir; el configura aquest component en
 * arrencar.</p>
 */
@Slf4j
@Component
public class MagatzemFitxers {

	public static final String PROPIETAT_ARREL = "es.caib.helium.fitxers.arrel";
	public static final String CARPETA_DOCUMENTS = "documents";
	public static final String CARPETA_AUDITORIA = "auditoria";
	public static final String CARPETA_RETROCES = "retroces";
	public static final String PROPIETAT_ABAST = "es.caib.helium.fitxers.abast";

	/** Què es desa al sistema de fitxers. */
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

		/** Carpeta per l'id de l'expedient (dades de retrocés). */
		default String carpetaExpedient(Long expedientId) {
			return null;
		}
	}

	private static volatile Path arrel;
	private static volatile ResolutorCarpeta resolutor;
	private static volatile Abast abast = Abast.RETROCES_AUDITORIA;

	public static void setResolutor(ResolutorCarpeta nouResolutor) {
		resolutor = nouResolutor;
	}

	public MagatzemFitxers(Environment environment) {
		String valor = environment.getProperty(PROPIETAT_ARREL);
		String valorAbast = environment.getProperty(PROPIETAT_ABAST);
		setAbast(valorAbast != null && !valorAbast.isBlank() ? Abast.valueOf(valorAbast.trim().toUpperCase()) : Abast.RETROCES_AUDITORIA);
		configurar(valor != null && !valor.isBlank() ? Paths.get(valor.trim()) : null);
	}

	public static void setAbast(Abast nouAbast) {
		abast = nouAbast != null ? nouAbast : Abast.RETROCES_AUDITORIA;
	}

	/** Fixa la carpeta arrel ({@code null} desactiva el magatzem). Públic per a les proves. */
	public static void configurar(Path novaArrel) {
		if (novaArrel == null) {
			arrel = null;
			return;
		}
		try {
			Path absoluta = novaArrel.toAbsolutePath().normalize();
			Files.createDirectories(absoluta);
			if (!Files.isWritable(absoluta)) {
				throw new IllegalStateException("No es pot escriure a la carpeta " + absoluta);
			}
			arrel = absoluta;
			log.info("Magatzem de fitxers a {} (abast {})", absoluta, abast);
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut preparar la carpeta dels documents (" + PROPIETAT_ARREL + "=" + novaArrel + ")", ex);
		}
	}

	/** Si els documents dels expedients van al sistema de fitxers (abast {@link Abast#TOTS}). */
	public static boolean isActiuDocuments() {
		return arrel != null && abast == Abast.TOTS;
	}

	/** Si les dades de retrocés i l'auditoria arxivada van al sistema de fitxers. */
	public static boolean isActiuRetrocesAuditoria() {
		return arrel != null;
	}

	/**
	 * Desa el contingut en un fitxer nou i en retorna la ruta relativa a l'arrel (amb {@code /}).
	 *
	 * @param carpeta {@link #CARPETA_DOCUMENTS} o {@link #CARPETA_AUDITORIA}
	 * @param processInstanceId per trobar la carpeta de l'expedient
	 * @param arxiuNom nom original, per al nom del fitxer (pot ser null)
	 */
	public static String desar(String carpeta, String processInstanceId, String arxiuNom, byte[] contingut) {
		return escriure(carpeta + "/" + carpetaExpedient(processInstanceId, null) + "/" + nomFitxer(arxiuNom), contingut);
	}

	/** Desa les dades de retrocés d'una operació en un fitxer nou i en retorna la ruta relativa. */
	public static String desarRetroces(Long expedientId, byte[] dades) {
		String data = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date());
		return escriure(CARPETA_RETROCES + "/" + carpetaExpedient(null, expedientId) + "/" + nomFitxer(data + ".gz"), dades);
	}

	private static String escriure(String ruta, byte[] contingut) {
		Path base = arrelActiva();
		Path desti = resoldre(base, ruta);
		try {
			Files.createDirectories(desti.getParent());
			Path temporal = desti.resolveSibling(desti.getFileName() + ".tmp");
			Files.write(temporal, contingut);
			try {
				Files.move(temporal, desti, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException ex) {
				Files.move(temporal, desti);
			}
		} catch (IOException ex) {
			throw new UncheckedIOException("No s'ha pogut desar el document a " + desti, ex);
		}
		return ruta;
	}

	public static byte[] llegir(String ruta) {
		Path fitxer = resoldre(arrelActiva(), ruta);
		try {
			return Files.readAllBytes(fitxer);
		} catch (IOException ex) {
			throw new UncheckedIOException("No s'ha pogut llegir el document " + fitxer, ex);
		}
	}

	/** Esborra el fitxer ara. Un error només s'anota: un fitxer orfe no fa mal. */
	public static void esborrar(String ruta) {
		if (arrel == null) {
			log.warn("No s'ha esborrat el fitxer {}: el magatzem de fitxers no està configurat", ruta);
			return;
		}
		try {
			Files.deleteIfExists(resoldre(arrel, ruta));
		} catch (IOException | RuntimeException ex) {
			log.warn("No s'ha pogut esborrar el fitxer {}: {}", ruta, ex.getMessage());
		}
	}

	/** Esborra el fitxer si la transacció actual es desfà (un fitxer que s'acaba d'escriure). */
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

	/** Esborra el fitxer quan es confirmi la transacció actual (ara, si no n'hi ha). */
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

	private static Path arrelActiva() {
		Path base = arrel;
		if (base == null) {
			throw new IllegalStateException("El document és al sistema de fitxers i la propietat " + PROPIETAT_ARREL + " no està configurada");
		}
		return base;
	}

	/** Resol la ruta relativa dins l'arrel, sense permetre sortir-ne. */
	private static Path resoldre(Path base, String ruta) {
		Path fitxer = base.resolve(ruta).normalize();
		if (!fitxer.startsWith(base)) {
			throw new IllegalArgumentException("Ruta de document fora de la carpeta arrel: " + ruta);
		}
		return fitxer;
	}

}
