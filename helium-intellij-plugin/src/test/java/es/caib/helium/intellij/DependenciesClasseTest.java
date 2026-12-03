package es.caib.helium.intellij;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Set;

import org.junit.Test;

public class DependenciesClasseTest {

	@Test
	public void trobaLesClassesDelPoolIDelsGenerics() {
		Set<String> referenciades = DependenciesClasse.referenciades(classe("es/limit/prova/hpar/ProvaHandler"));

		assertTrue(referenciades.contains("es/limit/prova/hpar/Utilitat"));
		// Només apareix a la signatura del camp List<Model>
		assertTrue(referenciades.contains("es/limit/prova/hpar/Model"));
		assertTrue(referenciades.contains("java/util/List"));
		assertTrue(referenciades.contains("java/lang/Object"));
		assertFalse(referenciades.contains("es/limit/prova/hpar/ProvaHandler"));
		assertFalse(referenciades.contains("es/limit/prova/hpar/NoUsada"));
	}

	@Test
	public void lesClassesInternesSonDependencies() {
		assertTrue(DependenciesClasse.referenciades(classe("es/limit/prova/hpar/Utilitat"))
				.contains("es/limit/prova/hpar/Utilitat$Intern"));
	}

	@Test
	public void versioDelFormatDeClasse() {
		assertTrue(DependenciesClasse.versioMajor(classe("es/limit/prova/hpar/Model")) >= 55);
		assertEquals(-1, DependenciesClasse.versioMajor(new byte[] {1, 2, 3}));
	}

	@Test
	public void rebutjaElQueNoEsUnaClasse() {
		assertThrows(IllegalArgumentException.class, () -> DependenciesClasse.referenciades(new byte[] {1, 2, 3, 4, 5}));
		byte[] tallada = classe("es/limit/prova/hpar/ProvaHandler");
		assertThrows(IllegalArgumentException.class,
				() -> DependenciesClasse.referenciades(Arrays.copyOf(tallada, 40)));
	}

	static byte[] classe(String intern) {
		try (InputStream in = DependenciesClasseTest.class.getClassLoader().getResourceAsStream(intern + ".class")) {
			return in != null ? in.readAllBytes() : null;
		} catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
