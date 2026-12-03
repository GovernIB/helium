package es.caib.helium.intellij;

import java.io.ByteArrayInputStream;
import java.util.Set;
import java.util.TreeSet;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.NodeList;

/**
 * Llegeix d'un BPMN el que cal per exportar-lo: la clau i el nom del procés (el que Helium farà servir com a definició
 * de procés) i les classes que referencia ({@code <helium:handler classe="...">} i els {@code flowable:class} antics,
 * de service tasks o listeners).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class LectorBpmn {

	static final String NAMESPACE_BPMN = "http://www.omg.org/spec/BPMN/20100524/MODEL";
	static final String NAMESPACE_HELIUM = "http://www.caib.es/helium/bpmn";
	static final String NAMESPACE_FLOWABLE = "http://flowable.org/bpmn";

	/** Dades d'un procés BPMN. */
	record Proces(String clau, String nom, Set<String> classes) {
	}

	private LectorBpmn() {
	}

	/**
	 * @return el primer procés executable del fitxer (o el primer procés si cap no ho és) amb les classes de tot el
	 *         fitxer.
	 * @throws IllegalArgumentException si el fitxer no és un BPMN vàlid o no té cap procés.
	 */
	static Proces llegir(byte[] contingut) {
		Document document;
		try {
			document = constructor().parse(new ByteArrayInputStream(contingut));
		} catch (Exception ex) {
			throw new IllegalArgumentException("No és un XML vàlid: " + ex.getMessage(), ex);
		}
		NodeList processos = document.getElementsByTagNameNS(NAMESPACE_BPMN, "process");
		Element proces = null;
		for (int i = 0; i < processos.getLength() && proces == null; i++) {
			Element candidat = (Element) processos.item(i);
			if (!"false".equals(candidat.getAttribute("isExecutable"))) {
				proces = candidat;
			}
		}
		if (proces == null && processos.getLength() > 0) {
			proces = (Element) processos.item(0);
		}
		if (proces == null || proces.getAttribute("id").isBlank()) {
			throw new IllegalArgumentException("No té cap procés BPMN amb identificador");
		}
		String nom = proces.getAttribute("name").trim();
		return new Proces(proces.getAttribute("id").trim(), nom.isEmpty() ? null : nom, classes(document));
	}

	private static Set<String> classes(Document document) {
		Set<String> classes = new TreeSet<>();
		NodeList handlers = document.getElementsByTagNameNS(NAMESPACE_HELIUM, "handler");
		for (int i = 0; i < handlers.getLength(); i++) {
			afegir(classes, ((Element) handlers.item(i)).getAttribute("classe"));
		}
		NodeList elements = document.getElementsByTagName("*");
		for (int i = 0; i < elements.getLength(); i++) {
			NamedNodeMap atributs = elements.item(i).getAttributes();
			for (int j = 0; j < atributs.getLength(); j++) {
				Attr atribut = (Attr) atributs.item(j);
				if (NAMESPACE_FLOWABLE.equals(atribut.getNamespaceURI()) && "class".equals(atribut.getLocalName())) {
					afegir(classes, atribut.getValue());
				}
			}
		}
		return classes;
	}

	private static void afegir(Set<String> classes, String classe) {
		// Una expressió (${...}) no és una classe
		if (classe != null && !classe.isBlank() && !classe.contains("{")) {
			classes.add(classe.trim());
		}
	}

	private static DocumentBuilder constructor() throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(true);
		// Sense DTD ni entitats externes
		factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
		factory.setExpandEntityReferences(false);
		return factory.newDocumentBuilder();
	}

}
