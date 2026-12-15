package es.caib.helium.back.controller;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.handler.DadesRetroces;
import es.caib.helium.commons.dto.ScriptErrorDto;
import es.caib.helium.logic.intf.service.DissenyService;
import lombok.Getter;
import lombok.Setter;

/**
 * Catàleg per a l'autocompletat dels editors d'scripts Groovy (js/helium.scriptEditor.js): les variables que rep
 * l'script en cada context i els mètodes dels seus tipus i dels tipus de Helium que aquests retornen, obtinguts per
 * reflexió (els noms dels paràmetres requereixen compilar amb {@code -parameters}).
 *
 * <p>Contextos: {@code script} (Executar script, accions de tipus script i execució massiva: {@code heliumApi}) i
 * {@code retroces} (script de retrocés d'una acció: {@code heliumApi}, de només lectura, i {@code dadesRetroces}).</p>
 *
 * <p>També hi ha les classes d'ús habitual als scripts ({@link #CLASSES}: col·leccions, dates, JSON, XML i HTTP per a
 * peticions REST i SOAP), amb els mètodes estàtics, les classes internes i els mètodes que Groovy afegeix a les
 * classes de Java (GDK: {@code each}, {@code collect}, {@code findAll}...). Les que no són del classpath (p. ex.
 * groovy-json en un desplegament sense Groovy a la WAR) s'ometen.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/scriptEditor")
public class ScriptEditorController {

	private static final String PAQUET_HELIUM = "es.caib.helium.";

	/** Classes que s'ofereixen a l'autocompletat (i, per tant, com a tipus de les variables locals). */
	private static final List<String> CLASSES = List.of(
			"java.lang.Object", "java.lang.String", "java.lang.Integer", "java.lang.Long", "java.math.BigDecimal",
			"java.lang.Boolean", "java.lang.Math", "java.lang.Exception", "java.lang.RuntimeException",
			"java.util.Collection", "java.util.List", "java.util.ArrayList", "java.util.Map", "java.util.HashMap",
			"java.util.LinkedHashMap", "java.util.Set", "java.util.HashSet", "java.util.Arrays", "java.util.Collections",
			"java.util.Date", "java.util.Calendar", "java.text.SimpleDateFormat", "java.time.LocalDate",
			"java.time.LocalDateTime", "java.time.format.DateTimeFormatter", "java.time.Duration",
			"java.util.Base64", "java.util.UUID", "java.io.StringWriter",
			"java.net.URL", "java.net.URI", "java.net.URLEncoder", "java.net.HttpURLConnection",
			"java.net.http.HttpClient", "java.net.http.HttpRequest", "java.net.http.HttpResponse",
			"java.net.http.HttpHeaders",
			"groovy.json.JsonSlurper", "groovy.json.JsonOutput", "groovy.json.JsonBuilder",
			"groovy.xml.XmlSlurper", "groovy.xml.XmlParser", "groovy.xml.MarkupBuilder", "groovy.xml.XmlUtil",
			"groovy.xml.slurpersupport.GPathResult", "groovy.util.Node");
	/** Paquets que Groovy importa per defecte (la resta de classes cal importar-les). */
	private static final List<String> PAQUETS_IMPORTATS = List.of(
			"java.lang.", "java.util.", "java.io.", "java.net.", "groovy.lang.", "groovy.util.");
	/** Classes amb mètodes GDK (DefaultGroovyMethods...): el primer paràmetre és l'objecte sobre el qual es criden. */
	private static final List<String> CLASSES_GDK = List.of(
			"org.codehaus.groovy.runtime.DefaultGroovyMethods", "org.codehaus.groovy.runtime.StringGroovyMethods",
			"org.codehaus.groovy.runtime.IOGroovyMethods", "org.codehaus.groovy.runtime.EncodingGroovyMethods");
	/** Mètodes GDK d'Object que s'ofereixen a tots els tipus (la resta d'Object no aporten res als scripts). */
	private static final Set<String> GDK_OBJECT = Set.of(
			"each", "eachWithIndex", "find", "findAll", "collect", "any", "every", "with", "asType", "inspect",
			"getProperties", "is", "split", "grep");

	@Autowired
	private DissenyService dissenyService;

	/**
	 * Errors de l'script: sintaxi, variables no definides i mètodes inexistents de les variables del context (no
	 * s'executa: vegeu WorkflowEngineApi#validarScript).
	 */
	@RequestMapping(value = "/validar", method = RequestMethod.POST)
	@ResponseBody
	public List<ScriptErrorDto> validar(
			@RequestParam(defaultValue = "") String script,
			@RequestParam(defaultValue = "script") String context) {
		Map<String, String> variables = new LinkedHashMap<>();
		variablesContext(context).forEach((nom, tipus) -> variables.put(nom, tipus.getName()));
		List<ScriptErrorDto> errors = dissenyService.validarScript(script, variables);
		if (CONTEXT_TASCA.equals(context)) {
			// A les tasques de script (bpmn:scriptTask) les dades de l'expedient es llegeixen pel codi: una variable no
			// declarada pot ser-ne una, no es pot saber aquí
			errors.stream().filter(e -> e.getMissatge() != null && e.getMissatge().startsWith("La variable «")).forEach(e -> {
				e.setAvis(true);
				e.setMissatge(e.getMissatge() + ": si no és una dada de l'expedient, l'script fallarà");
			});
		}
		return errors;
	}

	/** Tasques de script dels diagrames BPMN: {@code heliumApi} i les dades de l'expedient pel codi. */
	private static final String CONTEXT_TASCA = "tasca";

	/** Variables que rep l'script en cada context (les mateixes que li passa WorkflowEngineApi#evaluateScript). */
	private static Map<String, Class<?>> variablesContext(String context) {
		Map<String, Class<?>> variables = new LinkedHashMap<>();
		variables.put("heliumApi", HeliumApi.class);
		if ("retroces".equals(context)) {
			variables.put("dadesRetroces", DadesRetroces.class);
		}
		return variables;
	}

	@RequestMapping(value = "/cataleg", method = RequestMethod.GET)
	@ResponseBody
	public Cataleg cataleg(
			@RequestParam(defaultValue = "script") String context,
			javax.servlet.http.HttpServletResponse response) {
		// Només depèn del context i de les classes de l'aplicació: el navegador el pot reutilitzar entre modals
		response.setHeader("Cache-Control", "private, max-age=3600");
		Cataleg cataleg = new Cataleg();
		Set<String> classes = new HashSet<>();
		List<Class<?>> carregades = new ArrayList<>();
		for (String nom : CLASSES) {
			Class<?> classe = carregar(nom);
			if (classe != null) {
				classes.add(classe.getName());
				carregades.add(classe);
				for (Class<?> interna : classe.getClasses()) {
					if (Modifier.isStatic(interna.getModifiers()) && !interna.isEnum()) {
						classes.add(interna.getName());
					}
				}
			}
		}
		cataleg.classesConegudes = classes;
		for (Class<?> classe : carregades) {
			Classe dto = new Classe();
			dto.setNom(classe.getSimpleName());
			dto.setTipus(classe.getName());
			dto.setImportar(!importadaPerDefecte(classe));
			cataleg.getClasses().add(dto);
		}
		variablesContext(context).forEach((nom, tipus) -> afegirVariable(cataleg, nom, tipus));
		for (Class<?> classe : carregades) {
			afegirTipus(cataleg, classe);
		}
		return cataleg;
	}

	private void afegirVariable(Cataleg cataleg, String nom, Class<?> tipus) {
		Variable variable = new Variable();
		variable.setNom(nom);
		variable.setTipus(tipus.getName());
		cataleg.getVariables().add(variable);
		afegirTipus(cataleg, tipus);
	}

	/**
	 * Afegeix el tipus i, recursivament, els tipus de Helium i les classes conegudes (p. ex. les internes, com
	 * HttpRequest.Builder) que retornen els seus mètodes.
	 */
	private void afegirTipus(Cataleg cataleg, Class<?> tipus) {
		if (cataleg.getTipus().containsKey(tipus.getName())) {
			return;
		}
		Tipus dto = new Tipus();
		dto.setNom(tipus.getSimpleName());
		cataleg.getTipus().put(tipus.getName(), dto);
		List<Method> metodes = new ArrayList<>(Arrays.asList(tipus.getMethods()));
		metodes.sort(Comparator.comparing(Method::getName).thenComparing(Method::getParameterCount));
		Map<String, Membre> signatures = new LinkedHashMap<>();
		for (Method metode : metodes) {
			boolean estatic = Modifier.isStatic(metode.getModifiers());
			if ((metode.getDeclaringClass() == Object.class && tipus != Object.class) || metode.isSynthetic()
					|| metode.isBridge() || (estatic && esTipusHelium(tipus))) {
				continue;
			}
			Membre membre = membre(cataleg, metode, Arrays.asList(metode.getParameters()));
			membre.setEstatic(estatic);
			if (afegirOFusionar(signatures, metode.getName() + "/" + metode.getParameterCount() + "/" + estatic, membre)) {
				dto.getMembres().add(membre);
			}
		}
		if (!esTipusHelium(tipus)) {
			afegirGdk(cataleg, tipus, dto, signatures);
			for (Class<?> interna : tipus.getClasses()) {
				if (cataleg.classesConegudes.contains(interna.getName())) {
					dto.getClassesInternes().put(interna.getSimpleName(), interna.getName());
				}
			}
		}
		for (Method metode : metodes) {
			if (retornTipus(cataleg, metode.getReturnType()) != null) {
				afegirTipus(cataleg, metode.getReturnType());
			}
		}
		for (String interna : dto.getClassesInternes().values()) {
			afegirTipus(cataleg, carregar(interna));
		}
	}

	/** Mètodes GDK aplicables al tipus (el primer paràmetre del mètode estàtic és l'objecte). */
	/**
	 * Una sola entrada per nom i nombre de paràmetres: les variants (p. ex. JsonOutput.toJson(Map), toJson(List)...)
	 * es fusionen i els paràmetres de tipus diferents passen a {@code Object valor}.
	 *
	 * @return true si és una entrada nova.
	 */
	private static boolean afegirOFusionar(Map<String, Membre> signatures, String clau, Membre membre) {
		Membre existent = signatures.get(clau);
		if (existent == null) {
			signatures.put(clau, membre);
			return true;
		}
		for (int i = 0; i < existent.getParametres().size(); i++) {
			Parametre anterior = existent.getParametres().get(i);
			Parametre nou = membre.getParametres().get(i);
			if (!anterior.getTipus().equals(nou.getTipus())) {
				anterior.setTipus("Object");
				anterior.setNom(anterior.getNom().equals(nou.getNom()) ? anterior.getNom() : "valor" + (i > 0 ? i + 1 : ""));
			}
		}
		if (existent.getRetornTipus() != null && !existent.getRetornTipus().equals(membre.getRetornTipus())) {
			existent.setRetornTipus(null);
			existent.setRetorn("Object");
		}
		return false;
	}

	private void afegirGdk(Cataleg cataleg, Class<?> tipus, Tipus dto, Map<String, Membre> signatures) {
		boolean nomesEstatics = !tipus.isInterface() && tipus.getConstructors().length == 0
				&& Arrays.stream(tipus.getMethods()).allMatch(m -> Modifier.isStatic(m.getModifiers()) || m.getDeclaringClass() == Object.class);
		if (nomesEstatics) {
			// Classes només amb mètodes estàtics (Math, Arrays...): no tenen instàncies
			return;
		}
		List<Method> gdk = new ArrayList<>();
		for (String nom : CLASSES_GDK) {
			Class<?> classe = carregar(nom);
			if (classe == null) {
				continue;
			}
			for (Method metode : classe.getMethods()) {
				if (!Modifier.isStatic(metode.getModifiers()) || metode.getParameterCount() == 0
						|| metode.isAnnotationPresent(Deprecated.class)) {
					continue;
				}
				Class<?> objecte = metode.getParameterTypes()[0];
				if (!objecte.isAssignableFrom(tipus) || (objecte == Object.class && !GDK_OBJECT.contains(metode.getName()))) {
					continue;
				}
				gdk.add(metode);
			}
		}
		// Primer els més específics (p. ex. each de Map abans que el d'Object)
		gdk.sort(Comparator.comparing(Method::getName).thenComparing(Method::getParameterCount)
				.thenComparing(m -> m.getParameterTypes()[0] == Object.class));
		for (Method metode : gdk) {
			List<Parameter> parametres = Arrays.asList(metode.getParameters()).subList(1, metode.getParameterCount());
			Membre membre = membre(cataleg, metode, parametres);
			membre.setGdk(true);
			String clau = metode.getName() + "/" + parametres.size() + "/false";
			// Un mètode de la classe té preferència sobre el GDK amb la mateixa signatura
			if (signatures.containsKey(clau) && !signatures.get(clau).isGdk()) {
				continue;
			}
			if (afegirOFusionar(signatures, clau, membre)) {
				dto.getMembres().add(membre);
			}
		}
		dto.getMembres().sort(Comparator.comparing(Membre::getNom).thenComparing(m -> m.getParametres().size()));
	}

	private Membre membre(Cataleg cataleg, Method metode, List<Parameter> parametres) {
		Membre membre = new Membre();
		membre.setNom(metode.getName());
		membre.setRetorn(nomTipus(metode.getGenericReturnType().getTypeName()));
		membre.setRetornTipus(retornTipus(cataleg, metode.getReturnType()));
		Set<String> noms = new HashSet<>();
		for (Parameter parametre : parametres) {
			Parametre param = new Parametre();
			param.setTipus(nomTipus(parametre.getParameterizedType().getTypeName()));
			// Sense -parameters (JDK, Groovy) els noms són arg0, arg1...: es fa servir el tipus (numerat si es repeteix)
			String nom = parametre.isNamePresent() ? parametre.getName() : nomPerTipus(parametre.getType());
			for (int i = 2; !noms.add(nom); i++) {
				nom = nom.replaceAll("\\d+$", "") + i;
			}
			param.setNom(nom);
			membre.getParametres().add(param);
		}
		return membre;
	}

	/** Tipus de retorn per continuar l'autocompletat (Helium o classe coneguda), o null. */
	private static String retornTipus(Cataleg cataleg, Class<?> tipus) {
		if (esTipusHelium(tipus) || cataleg.classesConegudes.contains(tipus.getName())) {
			return tipus.getName();
		}
		return null;
	}

	private static String nomPerTipus(Class<?> tipus) {
		if (tipus.isArray()) {
			return nomPerTipus(tipus.getComponentType()) + "s";
		}
		if (tipus == boolean.class) {
			return "condicio";
		}
		if (tipus == char.class) {
			return "caracter";
		}
		if (tipus.isPrimitive()) {
			return "n";
		}
		String nom = tipus.getSimpleName();
		return Character.toLowerCase(nom.charAt(0)) + nom.substring(1);
	}

	private static boolean importadaPerDefecte(Class<?> classe) {
		String nom = classe.getName();
		if (nom.equals("java.math.BigDecimal") || nom.equals("java.math.BigInteger")) {
			return true;
		}
		String paquet = nom.substring(0, nom.lastIndexOf('.') + 1);
		return PAQUETS_IMPORTATS.contains(paquet);
	}

	private static Class<?> carregar(String nom) {
		try {
			return Class.forName(nom, false, ScriptEditorController.class.getClassLoader());
		} catch (ClassNotFoundException | LinkageError ex) {
			return null;
		}
	}

	private static boolean esTipusHelium(Class<?> tipus) {
		return !tipus.isPrimitive() && !tipus.isArray() && !tipus.isEnum() && tipus.getName().startsWith(PAQUET_HELIUM);
	}

	/** Nom curt d'un tipus (també dins dels genèrics): java.util.List&lt;es.caib...FilaResultat&gt; → List&lt;FilaResultat&gt;. */
	private static String nomTipus(String nom) {
		return nom.replaceAll("[a-z][a-z0-9_]*\\.", "").replace('$', '.');
	}

	@Getter @Setter
	public static class Cataleg {
		private List<Variable> variables = new ArrayList<>();
		private List<Classe> classes = new ArrayList<>();
		private Map<String, Tipus> tipus = new LinkedHashMap<>();
		/** Noms complets de les classes conegudes (incloses les internes), per resoldre els tipus de retorn. */
		@com.fasterxml.jackson.annotation.JsonIgnore
		private transient Set<String> classesConegudes = new HashSet<>();
	}

	@Getter @Setter
	public static class Classe {
		private String nom;
		private String tipus;
		/** Si cal importar-la (no és d'un paquet que Groovy importa per defecte). */
		private boolean importar;
	}

	@Getter @Setter
	public static class Variable {
		private String nom;
		private String tipus;
	}

	@Getter @Setter
	public static class Tipus {
		private String nom;
		private List<Membre> membres = new ArrayList<>();
		/** Classes internes accessibles des del tipus (HttpResponse.BodyHandlers): nom → nom complet. */
		private Map<String, String> classesInternes = new LinkedHashMap<>();
	}

	@Getter @Setter
	@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_DEFAULT)
	public static class Membre {
		private String nom;
		private List<Parametre> parametres = new ArrayList<>();
		private String retorn;
		/** Nom complet del tipus de retorn si és conegut (per continuar l'autocompletat després d'un punt). */
		private String retornTipus;
		private boolean estatic;
		/** Mètode que Groovy afegeix a la classe (GDK). */
		private boolean gdk;
	}

	@Getter @Setter
	public static class Parametre {
		private String nom;
		private String tipus;
	}

}
