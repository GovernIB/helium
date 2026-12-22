package es.caib.helium.integracio.plugins.emmagatzematge;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@link EmmagatzematgePlugin} sobre una carpeta del sistema de fitxers (propietat {@code <prefix>fitxers.arrel}).
 * Les rutes de Helium són rutes relatives dins la carpeta, que una persona pot recórrer; no se'n pot sortir.
 * {@link #desar} escriu un temporal i el mou (atòmic); {@link #afegir} escriu al final amb {@code fsync}, sincronitzat
 * per fitxer dins el node.
 */
public class EmmagatzematgePluginSistemaFitxers implements EmmagatzematgePlugin {

	public static final String PROPIETAT_ARREL = "fitxers.arrel";

	private static final ConcurrentHashMap<String, Object> BLOQUEJOS = new ConcurrentHashMap<>();

	private final Path arrel;

	public EmmagatzematgePluginSistemaFitxers(String prefix, Properties propietats) {
		this(arrel(prefix, propietats));
	}

	public EmmagatzematgePluginSistemaFitxers(Path arrel) {
		if (arrel == null) {
			throw new EmmagatzematgeException("No s'ha indicat la carpeta arrel de l'emmagatzematge");
		}
		try {
			Path absoluta = arrel.toAbsolutePath().normalize();
			Files.createDirectories(absoluta);
			if (!Files.isWritable(absoluta)) {
				throw new EmmagatzematgeException("No es pot escriure a la carpeta " + absoluta);
			}
			this.arrel = absoluta;
		} catch (IOException ex) {
			throw new EmmagatzematgeException("No s'ha pogut preparar la carpeta " + arrel, ex);
		}
	}

	private static Path arrel(String prefix, Properties propietats) {
		String valor = propietats != null ? propietats.getProperty((prefix != null ? prefix : "") + PROPIETAT_ARREL) : null;
		return valor != null && !valor.isBlank() ? Paths.get(valor.trim()) : null;
	}

	public Path getArrel() {
		return arrel;
	}

	@Override
	public void desar(String ruta, byte[] contingut) {
		Path desti = resoldre(ruta);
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
			throw new EmmagatzematgeException("No s'ha pogut desar " + desti, ex);
		}
	}

	@Override
	public long afegir(String ruta, byte[] contingut) {
		Path fitxer = resoldre(ruta);
		synchronized (BLOQUEJOS.computeIfAbsent(fitxer.toString(), k -> new Object())) {
			try {
				Files.createDirectories(fitxer.getParent());
				try (FileChannel canal = FileChannel.open(fitxer, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
					long posicio = canal.size();
					ByteBuffer cos = ByteBuffer.wrap(contingut);
					long p = posicio;
					while (cos.hasRemaining()) {
						p += canal.write(cos, p);
					}
					canal.force(true);
					return posicio;
				}
			} catch (IOException ex) {
				throw new EmmagatzematgeException("No s'ha pogut afegir a " + fitxer, ex);
			}
		}
	}

	@Override
	public byte[] llegir(String ruta) {
		try {
			return Files.readAllBytes(resoldre(ruta));
		} catch (NoSuchFileException ex) {
			throw new ContingutNoTrobatException(ruta);
		} catch (IOException ex) {
			throw new EmmagatzematgeException("No s'ha pogut llegir " + ruta + ": " + ex.getMessage(), ex);
		}
	}

	@Override
	public byte[] llegir(String ruta, long posicio, int longitud) {
		try (FileChannel canal = FileChannel.open(resoldre(ruta), StandardOpenOption.READ)) {
			ByteBuffer buffer = ByteBuffer.allocate(longitud);
			long p = posicio;
			while (buffer.hasRemaining()) {
				int llegits = canal.read(buffer, p);
				if (llegits < 0) {
					throw new EmmagatzematgeException("El contingut de " + ruta + " és incomplet");
				}
				p += llegits;
			}
			return buffer.array();
		} catch (NoSuchFileException ex) {
			throw new ContingutNoTrobatException(ruta);
		} catch (IOException ex) {
			throw new EmmagatzematgeException("No s'ha pogut llegir " + ruta + ": " + ex.getMessage(), ex);
		}
	}

	@Override
	public boolean existeix(String ruta) {
		return Files.isRegularFile(resoldre(ruta));
	}

	@Override
	public void esborrar(String ruta) {
		try {
			Files.deleteIfExists(resoldre(ruta));
		} catch (IOException ex) {
			throw new EmmagatzematgeException("No s'ha pogut esborrar " + ruta + ": " + ex.getMessage(), ex);
		}
	}

	@Override
	public String getDescripcio() {
		return "Sistema de fitxers: " + arrel;
	}

	/** Resol la ruta relativa dins l'arrel, sense permetre sortir-ne. */
	private Path resoldre(String ruta) {
		Path fitxer = arrel.resolve(ruta).normalize();
		if (!fitxer.startsWith(arrel)) {
			throw new EmmagatzematgeException("Ruta fora de la carpeta arrel: " + ruta);
		}
		return fitxer;
	}

}
