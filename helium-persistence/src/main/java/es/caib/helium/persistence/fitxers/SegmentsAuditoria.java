package es.caib.helium.persistence.fitxers;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Segments de l'auditoria arxivada: un fitxer per tipus d'expedient, mes i node,
 * {@code auditoria/<tipus>/[consultes/]<yyyy>/<MM>-<node>.jsonl.gz}, on cada bloc (les files d'auditoria d'un expedient en un
 * arxivat) és un membre gzip independent afegit al final. Un fitxer gzip amb diversos membres és un gzip vàlid: el
 * segment sencer es pot llegir amb {@code zcat}. No hi ha capçalera pròpia: la base de dades
 * ({@code HEL_AUDITORIA_BLOC}) desa posició, longitud i SHA-256 de cada bloc. Els blocs no es reescriuen mai; el
 * segment caduca sencer (retenció) quan ho fa el seu bloc més recent. Es fa {@code fsync} abans de tornar.
 */
public final class SegmentsAuditoria {

	public static final String EXTENSIO = ".jsonl.gz";
	public static final String CARPETA_MANIFESTS = "manifests";
	/** Subcarpeta dels segments del detall de consultes (retenció pròpia). */
	public static final String CARPETA_CONSULTES = "consultes";

	private static final ConcurrentHashMap<String, Object> BLOQUEJOS = new ConcurrentHashMap<>();

	private SegmentsAuditoria() {}

	/** Ruta relativa del segment d'aquest node per al tipus i el dia indicats. */
	static String rutaSegment(String tipusCodi, boolean consultes, LocalDate dia) {
		String tipus = tipusCodi != null ? MagatzemFitxers.netejar(tipusCodi) : "";
		return MagatzemFitxers.CARPETA_AUDITORIA + "/" + (tipus.isEmpty() ? MagatzemFitxers.CARPETA_ALTRES : tipus) + "/"
				+ (consultes ? CARPETA_CONSULTES + "/" : "")
				+ String.format("%04d/%02d", dia.getYear(), dia.getMonthValue()) + "-" + PaquetsRetroces.node() + EXTENSIO;
	}

	/** Ruta relativa d'un manifest: {@code auditoria/manifests/<yyyy>/<yyyyMMdd>-<id>.json}. */
	static String rutaManifest(LocalDate dia, long id) {
		return MagatzemFitxers.CARPETA_AUDITORIA + "/" + CARPETA_MANIFESTS + "/" + String.format("%04d/%04d%02d%02d",
				dia.getYear(), dia.getYear(), dia.getMonthValue(), dia.getDayOfMonth()) + "-" + id + ".json";
	}

	/** Afegeix un bloc (un membre gzip complet) al segment i en retorna la referència. */
	static PaquetsRetroces.Referencia afegir(Path arrel, String ruta, byte[] bloc) {
		Path fitxer = MagatzemFitxers.resoldre(arrel, ruta);
		synchronized (BLOQUEJOS.computeIfAbsent(fitxer.toString(), k -> new Object())) {
			try {
				Files.createDirectories(fitxer.getParent());
				try (FileChannel canal = FileChannel.open(fitxer, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
					long posicio = canal.size();
					ByteBuffer cos = ByteBuffer.wrap(bloc);
					long p = posicio;
					while (cos.hasRemaining()) {
						p += canal.write(cos, p);
					}
					canal.force(true);
					return new PaquetsRetroces.Referencia(ruta, posicio, bloc.length, hash(bloc));
				}
			} catch (IOException ex) {
				throw new java.io.UncheckedIOException("No s'ha pogut desar l'auditoria a " + fitxer, ex);
			}
		}
	}

	/**
	 * Llegeix un bloc i en comprova el hash.
	 *
	 * @throws FitxerNoDisponibleException si el fitxer no hi és, no es pot llegir o el hash no coincideix.
	 */
	static byte[] llegir(Path arrel, String ruta, long posicio, int longitud, String hash) {
		Path fitxer = MagatzemFitxers.resoldre(arrel, ruta);
		try (FileChannel canal = FileChannel.open(fitxer, StandardOpenOption.READ)) {
			ByteBuffer buffer = ByteBuffer.allocate(longitud);
			long p = posicio;
			while (buffer.hasRemaining()) {
				int llegits = canal.read(buffer, p);
				if (llegits < 0) {
					throw new FitxerNoDisponibleException(ruta, "el bloc és incomplet");
				}
				p += llegits;
			}
			byte[] bloc = buffer.array();
			if (hash != null && !hash.equalsIgnoreCase(hash(bloc))) {
				throw new FitxerNoDisponibleException(ruta, "el hash del bloc no coincideix");
			}
			return bloc;
		} catch (NoSuchFileException ex) {
			throw new FitxerNoDisponibleException(ruta, "el fitxer no existeix");
		} catch (IOException ex) {
			throw new FitxerNoDisponibleException(ruta, ex.getMessage());
		}
	}

	/** SHA-256 en hexadecimal. */
	public static String hash(byte[] contingut) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(contingut);
			StringBuilder text = new StringBuilder(digest.length * 2);
			for (byte b : digest) {
				text.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
			}
			return text.toString();
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
