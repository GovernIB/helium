package es.caib.helium.intellij;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Classes que referencia un fitxer {@code .class}, llegides del pool de constants: les entrades {@code CONSTANT_Class}
 * (superclasse, interfícies, {@code new}, crides, classes internes...) i els tipus dels descriptors i signatures
 * ({@code Lpaquet/Classe;}: camps, paràmetres, genèrics, anotacions).
 *
 * <p>Serveix per saber quines classes del projecte necessita un handler per incloure-les al paquet.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class DependenciesClasse {

	private static final int MAGIC = 0xCAFEBABE;
	private static final Pattern TIPUS_DESCRIPTOR = Pattern.compile("L([\\p{javaJavaIdentifierPart}/$]+)[;<]");

	private DependenciesClasse() {
	}

	/**
	 * @return els noms interns ({@code paquet/Classe$Interna}) de les classes referenciades, sense arrays ni la classe
	 *         mateixa.
	 * @throws IllegalArgumentException si no és un fitxer de classe.
	 */
	static Set<String> referenciades(byte[] classe) {
		try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(classe))) {
			if (in.readInt() != MAGIC) {
				throw new IllegalArgumentException("No és un fitxer .class");
			}
			in.readUnsignedShort(); // minor
			in.readUnsignedShort(); // major
			int mida = in.readUnsignedShort();
			String[] utf8 = new String[mida];
			// Per a cada entrada CONSTANT_Class, l'índex de l'entrada UTF-8 amb el nom (0 si no és una classe)
			int[] nomClasse = new int[mida];
			for (int i = 1; i < mida; i++) {
				int tag = in.readUnsignedByte();
				switch (tag) {
					case 1 -> utf8[i] = in.readUTF();
					case 7 -> nomClasse[i] = in.readUnsignedShort();
					case 8, 16, 19, 20 -> in.readUnsignedShort(); // String, MethodType, Module, Package
					case 15 -> { // MethodHandle
						in.readUnsignedByte();
						in.readUnsignedShort();
					}
					case 3, 4, 9, 10, 11, 12, 17, 18 -> in.readInt();
					case 5, 6 -> { // Long, Double: ocupen dues posicions
						in.readLong();
						i++;
					}
					default -> throw new IllegalArgumentException("Entrada desconeguda al pool de constants: " + tag);
				}
			}
			in.readUnsignedShort(); // access_flags
			String propia = utf8[nomClasse[in.readUnsignedShort()]];
			Set<String> referenciades = new TreeSet<>();
			for (int i = 1; i < mida; i++) {
				if (nomClasse[i] != 0) {
					afegir(referenciades, utf8[nomClasse[i]]);
				}
			}
			for (String text : utf8) {
				if (text != null && text.indexOf('L') >= 0) {
					Matcher matcher = TIPUS_DESCRIPTOR.matcher(text);
					while (matcher.find()) {
						referenciades.add(matcher.group(1));
					}
				}
			}
			referenciades.remove(propia);
			return referenciades;
		} catch (IOException | ArrayIndexOutOfBoundsException ex) {
			throw new IllegalArgumentException("Fitxer .class malmès", ex);
		}
	}

	/** Versió del format de classe ({@code major_version}: 55 = Java 11), o -1 si no és un fitxer de classe. */
	static int versioMajor(byte[] classe) {
		if (classe == null || classe.length < 8 || ((classe[0] & 0xFF) << 24 | (classe[1] & 0xFF) << 16
				| (classe[2] & 0xFF) << 8 | (classe[3] & 0xFF)) != MAGIC) {
			return -1;
		}
		return (classe[6] & 0xFF) << 8 | (classe[7] & 0xFF);
	}

	private static void afegir(Set<String> referenciades, String nom) {
		if (nom == null) {
			return;
		}
		if (nom.startsWith("[")) {
			// Array: [Lpaquet/Classe; o [I
			Matcher matcher = TIPUS_DESCRIPTOR.matcher(nom);
			if (matcher.find()) {
				referenciades.add(matcher.group(1));
			}
		} else {
			referenciades.add(nom);
		}
	}

}
