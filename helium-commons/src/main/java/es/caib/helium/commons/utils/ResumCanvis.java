package es.caib.helium.commons.utils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Llegeix el resum de canvis d'una operació de l'auditoria ({@code hel_expedient_log.resum_canvis}), que
 * {@code RetrocesHelper} escriu com a {@code "Dades: a, b (vell → nou). Documents: d. Expedient: comentari"}.
 * Els valors entre parèntesis només hi són si {@code es.caib.helium.auditoria.valors} és actiu.
 */
public class ResumCanvis {

	public enum Seccio {
		DADES("Dades: "),
		DOCUMENTS("Documents: "),
		EXPEDIENT("Expedient: ");

		private final String prefix;

		Seccio(String prefix) {
			this.prefix = prefix;
		}
		public String getPrefix() {
			return prefix;
		}
	}

	/** Un element modificat: una variable, un document o un camp de l'expedient. */
	public static class Element implements Serializable {
		private static final long serialVersionUID = 1L;
		private final Seccio seccio;
		private final String codi;
		/** Valors "vell → nou" (si l'auditoria de valors és activa), o null. */
		private final String valors;

		public Element(Seccio seccio, String codi, String valors) {
			this.seccio = seccio;
			this.codi = codi;
			this.valors = valors;
		}
		public Seccio getSeccio() { return seccio; }
		public String getCodi() { return codi; }
		public String getValors() { return valors; }
	}

	private ResumCanvis() {}

	public static List<Element> llegir(String resum) {
		List<Element> elements = new ArrayList<>();
		if (resum == null || resum.isEmpty()) {
			return elements;
		}
		// Inici de cada secció: al principi o després de ". " (fora de parèntesis)
		List<int[]> inicis = new ArrayList<>();
		List<Seccio> seccions = new ArrayList<>();
		int profunditat = 0;
		for (int i = 0; i < resum.length(); i++) {
			char c = resum.charAt(i);
			if (c == '(') {
				profunditat++;
			} else if (c == ')' && profunditat > 0) {
				profunditat--;
			}
			if (profunditat == 0 && (i == 0 || (i >= 2 && resum.startsWith(". ", i - 2)))) {
				for (Seccio seccio : Seccio.values()) {
					if (resum.startsWith(seccio.prefix, i)) {
						inicis.add(new int[] {i, i + seccio.prefix.length()});
						seccions.add(seccio);
					}
				}
			}
		}
		if (inicis.isEmpty()) {
			elements.add(new Element(null, resum, null));
			return elements;
		}
		for (int s = 0; s < inicis.size(); s++) {
			int fi = s + 1 < inicis.size() ? inicis.get(s + 1)[0] - 2 : resum.length();
			String cos = resum.substring(inicis.get(s)[1], Math.max(inicis.get(s)[1], fi));
			for (String part : separar(cos)) {
				elements.add(element(seccions.get(s), part));
			}
		}
		return elements;
	}

	/** Separa per ", " fora de parèntesis. */
	private static List<String> separar(String cos) {
		List<String> parts = new ArrayList<>();
		int profunditat = 0;
		int inici = 0;
		for (int i = 0; i < cos.length(); i++) {
			char c = cos.charAt(i);
			if (c == '(') {
				profunditat++;
			} else if (c == ')' && profunditat > 0) {
				profunditat--;
			} else if (profunditat == 0 && c == ',' && i + 1 < cos.length() && cos.charAt(i + 1) == ' ') {
				afegir(parts, cos.substring(inici, i));
				inici = i + 2;
			}
		}
		afegir(parts, cos.substring(inici));
		return parts;
	}

	private static void afegir(List<String> parts, String part) {
		String net = part.trim();
		if (!net.isEmpty()) {
			parts.add(net);
		}
	}

	private static Element element(Seccio seccio, String part) {
		int parentesi = part.indexOf(" (");
		if (parentesi > 0 && part.endsWith(")")) {
			return new Element(seccio, part.substring(0, parentesi), part.substring(parentesi + 2, part.length() - 1));
		}
		return new Element(seccio, part, null);
	}

}
