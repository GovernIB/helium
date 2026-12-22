package es.caib.helium.persistence.fitxers;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.YearMonth;

import es.caib.helium.integracio.plugins.emmagatzematge.ContingutNoTrobatException;
import es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgeException;
import es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePlugin;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Fitxers contenidors ({@code .pack}) de la informació de retrocés al sistema de fitxers: un per expedient, mes i node,
 * a {@code <arrel>/retroces/<codi entorn>/<codi tipus>/<número expedient>/<yyyyMM>-<node>.pack}. Cada operació hi
 * afegeix una entrada al final; la base de dades en guarda el fitxer, la posició, la longitud i el hash
 * ({@link Referencia}).
 *
 * <p>Entrada: capçalera de {@value #CAPCALERA} bytes (màgic {@code HRP1}, id del log de l'operació, id de l'expedient,
 * longitud del contingut i SHA-256) seguida del contingut (les dades comprimides de l'operació). Així un fitxer es pot
 * verificar i recórrer sense la base de dades.</p>
 *
 * <p>Només s'hi afegeix: una entrada que ja no es fa servir (transacció desfeta, dades actualitzades) queda com a
 * espai mort fins que la purga esborra el fitxer sencer, quan cap operació no el referencia. La purga sempre talla
 * per expedient i per data, per això un fitxer per mes s'esborra sencer. Cada node escriu els seus fitxers (nom del
 * node al nom del fitxer) i, dins el node, l'escriptura de cada fitxer és exclusiva. Es fa {@code fsync} abans de
 * tornar, perquè la referència només es confirma a la base de dades amb les dades ja al disc.</p>
 */
public final class PaquetsRetroces {

	static final byte[] MAGIC = {'H', 'R', 'P', '1'};
	/** Màgic (4) + acció (8) + expedient (8) + longitud (4) + SHA-256 (32). */
	public static final int CAPCALERA = 4 + 8 + 8 + 4 + 32;
	public static final String EXTENSIO = ".pack";
	private static volatile String node;

	private PaquetsRetroces() {}

	/** On és una entrada: ruta, posició de la capçalera, longitud del contingut i SHA-256. */
	@Getter
	@AllArgsConstructor
	public static class Referencia {
		private final String fitxer;
		private final long posicio;
		private final int longitud;
		private final String hash;
	}

	/** Nom del node per al nom dels fitxers (propietat {@code es.caib.helium.node} o nom de la màquina). */
	public static void setNode(String nouNode) {
		node = nouNode != null && !nouNode.isBlank() ? MagatzemFitxers.netejar(nouNode) : null;
	}

	static String node() {
		String actual = node;
		if (actual == null) {
			String nom;
			try {
				nom = InetAddress.getLocalHost().getHostName();
			} catch (IOException ex) {
				nom = "node";
			}
			actual = MagatzemFitxers.netejar(nom);
			node = actual;
		}
		return actual;
	}

	/** Ruta relativa del fitxer del mes en curs d'aquest node per a la carpeta d'expedient indicada. */
	static String rutaFitxer(String carpetaExpedient, YearMonth mes) {
		return MagatzemFitxers.CARPETA_RETROCES + "/" + carpetaExpedient + "/"
				+ String.format("%04d%02d", mes.getYear(), mes.getMonthValue()) + "-" + node() + EXTENSIO;
	}

	/**
	 * Afegeix una entrada (capçalera i contingut, en una sola escriptura) al final de la ruta i en retorna la
	 * referència.
	 */
	static Referencia afegir(EmmagatzematgePlugin plugin, String ruta, long accioId, long expedientId, byte[] contingut) {
		byte[] hash = sha256(contingut);
		ByteBuffer entrada = ByteBuffer.allocate(CAPCALERA + contingut.length);
		entrada.put(MAGIC).putLong(accioId).putLong(expedientId).putInt(contingut.length).put(hash).put(contingut);
		long posicio;
		try {
			posicio = plugin.afegir(ruta, entrada.array());
		} catch (EmmagatzematgeException ex) {
			throw new java.io.UncheckedIOException(new java.io.IOException(
					"No s'ha pogut desar la informació de retrocés a " + ruta + ": " + ex.getMessage(), ex));
		}
		return new Referencia(ruta, posicio, contingut.length, hex(hash));
	}

	/**
	 * Llegeix l'entrada que comença a {@code posicio} i en comprova la capçalera i el hash.
	 *
	 * @throws FitxerNoDisponibleException si no es pot llegir o no és correcta.
	 */
	static byte[] llegir(EmmagatzematgePlugin plugin, String ruta, long posicio, int longitud, String hash) {
		byte[] dades;
		try {
			dades = plugin.llegir(ruta, posicio, CAPCALERA + longitud);
		} catch (ContingutNoTrobatException ex) {
			throw new FitxerNoDisponibleException(ruta, "el fitxer no existeix");
		} catch (RuntimeException ex) {
			throw new FitxerNoDisponibleException(ruta, ex.getMessage());
		}
		if (dades == null || dades.length != CAPCALERA + longitud) {
			throw new FitxerNoDisponibleException(ruta, "l'entrada és incompleta");
		}
		ByteBuffer buffer = ByteBuffer.wrap(dades);
		byte[] magic = new byte[4];
		buffer.get(magic);
		buffer.getLong();
		buffer.getLong();
		int longitudCapcalera = buffer.getInt();
		byte[] hashCapcalera = new byte[32];
		buffer.get(hashCapcalera);
		if (!java.util.Arrays.equals(magic, MAGIC) || longitudCapcalera != longitud) {
			throw new FitxerNoDisponibleException(ruta, "la capçalera de l'entrada no és correcta");
		}
		byte[] contingut = new byte[longitud];
		buffer.get(contingut);
		String calculat = hex(sha256(contingut));
		if (!calculat.equals(hex(hashCapcalera)) || (hash != null && !calculat.equalsIgnoreCase(hash))) {
			throw new FitxerNoDisponibleException(ruta, "el hash del contingut no coincideix");
		}
		return contingut;
	}

	private static String hex(byte[] bytes) {
		StringBuilder text = new StringBuilder(bytes.length * 2);
		for (byte b : bytes) {
			text.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
		}
		return text.toString();
	}

	private static byte[] sha256(byte[] contingut) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(contingut);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
