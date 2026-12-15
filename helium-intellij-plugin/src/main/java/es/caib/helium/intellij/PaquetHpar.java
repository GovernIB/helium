package es.caib.helium.intellij;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Paquet de desplegament de Helium ({@code .hpar}): definicions de procés i handlers propis del projecte, per importar-los
 * a Helium.
 *
 * <p>És un zip amb el mateix format per a tots els casos (definició de procés, tipus d'expedient o només handlers);
 * el que hi ha dins ho diu el manifest {@value #MANIFEST}:</p>
 *
 * <pre>
 * helium.json                        manifest
 * processos/&lt;codi&gt;.bpmn             definicions de procés
 * processos/&lt;codi&gt;/paquet/X.class    classes de la definició (es versionen amb ella)
 * recursos/paquet/Y.class            classes del tipus d'expedient (compartides)
 * </pre>
 *
 * <p>Al manifest, cada definició ({@code processos[]}: {@code codi}, {@code nom}, {@code fitxer}) i el tipus
 * d'expedient (arrel) tenen {@code recursos: {carpeta, llista}}: la carpeta de les seves classes i els handlers
 * (arrels) que s'hi han posat. En "només handlers" a nivell de definició, la definició no porta {@code fitxer}.</p>
 *
 * <p>Amb cada handler s'hi posen les classes del projecte que necessita (dependències del bytecode). Les classes de
 * {@code es.caib.helium.*} no s'hi posen mai: Helium les carrega sempre de l'aplicació.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class PaquetHpar {

	static final String EXTENSIO = "hpar";
	static final String MANIFEST = "helium.json";
	static final int FORMAT = 1;
	static final String DIRECTORI_PROCESSOS = "processos/";
	static final String DIRECTORI_RECURSOS = "recursos/";
	/** Paquet que Helium carrega sempre de l'aplicació ({@code RecursClassLoader.isClasseAplicacio}). */
	private static final String PAQUET_HELIUM = "es/caib/helium/";
	/** Versió de les classes que pot carregar Helium (Java 11). */
	static final int VERSIO_CLASSE_HELIUM = 55;

	enum Contingut {
		DEFINICIO("Definició de procés"),
		TIPUS_EXPEDIENT("Tipus d'expedient"),
		HANDLERS("Només handlers");

		private final String descripcio;

		Contingut(String descripcio) {
			this.descripcio = descripcio;
		}

		String descripcio() {
			return descripcio;
		}
	}

	/** En un paquet de "només handlers", on s'han de desar quan s'importi. */
	enum Nivell {
		TIPUS_EXPEDIENT,
		DEFINICIO
	}

	/** Una definició de procés: el BPMN i les classes que referencia (noms binaris, {@code paquet.Classe$Interna}). */
	record Proces(String clau, String nom, String fitxerOrigen, byte[] bpmn, Set<String> classes) {
	}

	/** Què s'ha generat, per informar l'usuari. */
	record Resultat(int processos, int classes, List<String> entrades, List<String> avisos) {
	}

	/**
	 * On va cada classe (handler o listener del projecte, nom binari): amb les definicions de procés indicades (per clau)
	 * o amb el tipus d'expedient. Una classe que no és enlloc no s'inclou al paquet.
	 */
	record Assignacio(Map<String, Set<String>> definicions, Set<String> tipus) {

		Assignacio {
			Map<String, Set<String>> copia = new TreeMap<>();
			definicions.forEach((classe, claus) -> {
				if (!claus.isEmpty()) {
					copia.put(classe, Set.copyOf(claus));
				}
			});
			definicions = Collections.unmodifiableMap(copia);
			tipus = Collections.unmodifiableSet(new TreeSet<>(tipus));
		}

		/** Classes que van amb la definició de procés. */
		Set<String> deDefinicio(String clau) {
			Set<String> classes = new TreeSet<>();
			definicions.forEach((classe, claus) -> {
				if (claus.contains(clau)) {
					classes.add(classe);
				}
			});
			return classes;
		}

	}

	private final Contingut contingut;
	private final List<Proces> processos;
	/** Handlers propis del projecte (noms binaris). */
	private final Collection<String> handlersProjecte;
	/** Bytecode d'una classe del projecte a partir del nom intern ({@code paquet/Classe}); null si no hi és. */
	private final Function<String, byte[]> classesCompilades;
	private String expedientTipus;
	private boolean handlersAmbDefinicio = true;
	private Assignacio assignacio;
	private Nivell nivellHandlers = Nivell.TIPUS_EXPEDIENT;
	private String definicioHandlers;
	private String versioPlugin;
	private String versioHeliumDisseny;
	private Instant generat = Instant.now();

	PaquetHpar(
			Contingut contingut,
			List<Proces> processos,
			Collection<String> handlersProjecte,
			Function<String, byte[]> classesCompilades) {
		this.contingut = contingut;
		this.processos = contingut == Contingut.HANDLERS ? List.of() : List.copyOf(processos);
		this.handlersProjecte = handlersProjecte;
		this.classesCompilades = classesCompilades;
	}

	/** Codi del tipus d'expedient al qual va destinat (opcional, informatiu). */
	PaquetHpar expedientTipus(String codi) {
		this.expedientTipus = codi == null || codi.isBlank() ? null : codi.trim();
		return this;
	}

	/**
	 * Sense {@link #assignacio(Assignacio) assignació} explícita: si les classes que referencia cada definició de procés
	 * van amb la definició (per defecte) o totes al tipus d'expedient ({@link #assignacioPerDefecte}).
	 */
	PaquetHpar handlersAmbDefinicio(boolean ambDefinicio) {
		this.handlersAmbDefinicio = ambDefinicio;
		return this;
	}

	/** On va cada classe (la que ha revisat l'usuari). Null: la per defecte. */
	PaquetHpar assignacio(Assignacio assignacio) {
		this.assignacio = assignacio;
		return this;
	}

	/**
	 * En un paquet de "només handlers": si van al tipus d'expedient ({@code recursos/}) o a la definició de procés amb
	 * aquest codi ({@code processos/<codi>/}, obligatori).
	 */
	PaquetHpar nivellHandlers(Nivell nivell, String clauDefinicio) {
		this.nivellHandlers = nivell != null ? nivell : Nivell.TIPUS_EXPEDIENT;
		this.definicioHandlers = this.nivellHandlers == Nivell.DEFINICIO && clauDefinicio != null
				&& !clauDefinicio.isBlank() ? clauDefinicio.trim() : null;
		return this;
	}

	PaquetHpar versions(String plugin, String heliumDisseny) {
		this.versioPlugin = plugin;
		this.versioHeliumDisseny = heliumDisseny;
		return this;
	}

	PaquetHpar generat(Instant instant) {
		this.generat = instant;
		return this;
	}

	/**
	 * Assignació proposada:
	 * <ul>
	 *   <li>amb {@code ambDefinicio}, cada classe del projecte que referencia un BPMN va amb la seva definició (a totes,
	 *   si en són diverses); sense, al tipus d'expedient;</li>
	 *   <li>en un tipus d'expedient, els handlers que no fa servir cap BPMN (p. ex. els d'accions) van al tipus; en una
	 *   definició no s'hi inclouen; en "només handlers" van tots al tipus.</li>
	 * </ul>
	 * Les classes de {@code es.caib.helium.*} no s'assignen mai.
	 *
	 * @param delProjecte si una classe referenciada per un BPMN és del projecte.
	 */
	static Assignacio assignacioPerDefecte(Contingut contingut, List<Proces> processos,
			Collection<String> handlersProjecte, boolean ambDefinicio, Predicate<String> delProjecte) {
		Map<String, Set<String>> definicions = new TreeMap<>();
		Set<String> tipus = new TreeSet<>();
		if (contingut != Contingut.HANDLERS) {
			for (Proces proces : processos) {
				for (String classe : proces.classes()) {
					if (esDeHelium(classe) || !(handlersProjecte.contains(classe) || delProjecte.test(classe))) {
						continue;
					}
					if (ambDefinicio) {
						definicions.computeIfAbsent(classe, c -> new TreeSet<>()).add(proces.clau());
					} else {
						tipus.add(classe);
					}
				}
			}
		}
		if (contingut != Contingut.DEFINICIO) {
			for (String handler : handlersProjecte) {
				if (!esDeHelium(handler) && !definicions.containsKey(handler)) {
					tipus.add(handler);
				}
			}
		}
		return new Assignacio(definicions, tipus);
	}

	/**
	 * Escriu el paquet.
	 *
	 * @throws IllegalArgumentException si el contingut no és coherent (p. ex. dues definicions amb la mateixa clau).
	 */
	Resultat escriure(OutputStream sortida) throws IOException {
		validar();
		Assignacio desti = assignacio != null
				? assignacio
				: assignacioPerDefecte(contingut, processos, handlersProjecte, handlersAmbDefinicio,
						classe -> classesCompilades.apply(nomIntern(classe)) != null);
		// Definicions de procés del paquet (codi → BPMN); en "només handlers" a nivell de definició, una sense BPMN
		Map<String, Proces> definicions = new LinkedHashMap<>();
		processos.forEach(proces -> definicions.put(proces.clau(), proces));
		if (contingut == Contingut.HANDLERS && nivellHandlers == Nivell.DEFINICIO) {
			definicions.put(definicioHandlers, null);
			Map<String, Set<String>> perDefinicio = new TreeMap<>();
			desti.tipus().forEach(classe -> perDefinicio.put(classe, Set.of(definicioHandlers)));
			desti.definicions().forEach((classe, claus) -> perDefinicio.put(classe, Set.of(definicioHandlers)));
			desti = new Assignacio(perDefinicio, Set.of());
		}
		List<String> avisos = new ArrayList<>();
		Set<String> exclosesHelium = new TreeSet<>();
		Set<String> noCompilades = new TreeSet<>();
		Map<String, byte[]> entrades = new LinkedHashMap<>();
		JsonObject manifest = manifest();
		JsonArray processosManifest = new JsonArray();
		int classes = 0;
		for (Map.Entry<String, Proces> definicio : definicions.entrySet()) {
			String codi = definicio.getKey();
			Proces proces = definicio.getValue();
			Set<String> handlers = compilades(desti.deDefinicio(codi), noCompilades);
			JsonObject json = new JsonObject();
			json.addProperty("codi", codi);
			if (proces != null) {
				String fitxer = DIRECTORI_PROCESSOS + codi + ".bpmn";
				entrades.put(fitxer, proces.bpmn());
				if (proces.nom() != null) {
					json.addProperty("nom", proces.nom());
				}
				json.addProperty("fitxer", fitxer);
			}
			for (String classe : proces != null ? proces.classes() : Set.<String>of()) {
				if (esDeHelium(classe)) {
					// Handlers predefinits i classes de Helium: ja hi són
					continue;
				}
				boolean assignada = desti.tipus().contains(classe) || desti.definicions().containsKey(classe);
				if (classesCompilades.apply(nomIntern(classe)) == null) {
					if (assignada) {
						// Ja surt a l'avís de les no compilades
						continue;
					}
					avisos.add("La classe " + classe + " que fa servir " + proces.fitxerOrigen()
							+ " no és al projecte (o no està compilada): no s'inclou al paquet.");
				} else if (!handlers.contains(classe) && !desti.tipus().contains(classe)) {
					avisos.add("La classe " + classe + " que fa servir " + proces.fitxerOrigen()
							+ " no s'inclou ni a la definició ni al tipus d'expedient.");
				}
			}
			if (!handlers.isEmpty()) {
				String directori = DIRECTORI_PROCESSOS + codi + "/";
				Map<String, byte[]> tancament = tancament(handlers, exclosesHelium);
				tancament.forEach((intern, bytes) -> entrades.put(directori + intern + ".class", bytes));
				classes += tancament.size();
				json.add("recursos", recursos(directori, handlers, tancament.keySet()));
			}
			processosManifest.add(json);
		}
		Set<String> arrelsTipus = compilades(desti.tipus(), noCompilades);
		if (contingut != Contingut.DEFINICIO) {
			handlersProjecte.stream().filter(PaquetHpar::esDeHelium).forEach(exclosesHelium::add);
		}
		manifest.add("processos", processosManifest);
		if (!arrelsTipus.isEmpty()) {
			Map<String, byte[]> tancament = tancament(arrelsTipus, exclosesHelium);
			tancament.forEach((intern, bytes) -> entrades.put(DIRECTORI_RECURSOS + intern + ".class", bytes));
			classes += tancament.size();
			manifest.add("recursos", recursos(DIRECTORI_RECURSOS, arrelsTipus, tancament.keySet()));
		}
		if (!noCompilades.isEmpty()) {
			avisos.add("No estan compilades i no s'inclouen al paquet: " + String.join(", ", noCompilades) + ".");
		}
		long javaNou = entrades.entrySet().stream()
				.filter(e -> e.getKey().endsWith(".class"))
				.filter(e -> DependenciesClasse.versioMajor(e.getValue()) > VERSIO_CLASSE_HELIUM)
				.count();
		if (javaNou > 0) {
			avisos.add(javaNou + " classe(s) compilades per a una versió de Java posterior a la 11, que és la de "
					+ "Helium: no es podran carregar. Compila el projecte per a Java 11 (maven.compiler.release=11).");
		}
		if (!exclosesHelium.isEmpty()) {
			avisos.add(exclosesHelium.size() + " classe(s) del paquet es.caib.helium no s'inclouen: Helium les carrega "
					+ "sempre de l'aplicació (" + String.join(", ", exclosesHelium) + ").");
		}
		if (processos.isEmpty() && classes == 0) {
			avisos.add("El paquet no té cap definició de procés ni cap handler.");
		}

		List<String> noms = new ArrayList<>();
		try (ZipOutputStream zip = new ZipOutputStream(sortida, StandardCharsets.UTF_8)) {
			escriureEntrada(zip, MANIFEST,
					new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(manifest)
							.getBytes(StandardCharsets.UTF_8));
			noms.add(MANIFEST);
			for (Map.Entry<String, byte[]> entrada : entrades.entrySet()) {
				escriureEntrada(zip, entrada.getKey(), entrada.getValue());
				noms.add(entrada.getKey());
			}
		}
		return new Resultat(processos.size(), classes, noms, avisos);
	}

	/** Les classes que estan compilades (sense les de Helium); les altres s'afegeixen a {@code noCompilades}. */
	private Set<String> compilades(Collection<String> classes, Set<String> noCompilades) {
		Set<String> resultat = new TreeSet<>();
		for (String classe : classes) {
			if (esDeHelium(classe)) {
				continue;
			}
			if (classesCompilades.apply(nomIntern(classe)) != null) {
				resultat.add(classe);
			} else {
				noCompilades.add(classe);
			}
		}
		return resultat;
	}

	static boolean esDeHelium(String nomBinari) {
		return nomIntern(nomBinari).startsWith(PAQUET_HELIUM);
	}

	/** Nom de fitxer proposat: {@code [TIPUS_]clau_20261203.hpar}, {@code TIPUS_20261203.hpar}... */
	static String nomFitxer(Contingut contingut, String expedientTipus, String clauProces, String nomProjecte,
			LocalDate data) {
		String prefix = expedientTipus == null || expedientTipus.isBlank() ? "" : expedientTipus.trim() + "_";
		String nom = switch (contingut) {
			case DEFINICIO -> prefix + clauProces;
			case TIPUS_EXPEDIENT -> prefix.isEmpty() ? nomProjecte : expedientTipus.trim();
			case HANDLERS -> prefix + (clauProces != null && !clauProces.isBlank() ? clauProces + "_" : "") + "handlers";
		};
		nom = nom.replaceAll("[^\\p{L}\\p{N}_.-]+", "_");
		return nom + "_" + data.format(DateTimeFormatter.BASIC_ISO_DATE) + "." + EXTENSIO;
	}

	private void validar() {
		switch (contingut) {
			case DEFINICIO -> {
				if (processos.size() != 1) {
					throw new IllegalArgumentException("Una definició de procés ha de tenir un sol BPMN");
				}
			}
			case TIPUS_EXPEDIENT -> {
				if (processos.isEmpty()) {
					throw new IllegalArgumentException("Un tipus d'expedient ha de tenir com a mínim un BPMN");
				}
			}
			case HANDLERS -> {
				if (nivellHandlers == Nivell.DEFINICIO && definicioHandlers == null) {
					throw new IllegalArgumentException("Indica el codi de la definició de procés dels handlers");
				}
			}
		}
		Map<String, String> claus = new TreeMap<>();
		for (Proces proces : processos) {
			String anterior = claus.put(proces.clau(), proces.fitxerOrigen());
			if (anterior != null) {
				throw new IllegalArgumentException("Els fitxers " + anterior + " i " + proces.fitxerOrigen()
						+ " tenen la mateixa clau de procés (" + proces.clau() + ")");
			}
		}
	}

	private JsonObject manifest() {
		JsonObject manifest = new JsonObject();
		manifest.addProperty("format", FORMAT);
		manifest.addProperty("contingut", contingut.name());
		if (expedientTipus != null) {
			manifest.addProperty("expedientTipus", expedientTipus);
		}
		manifest.addProperty("generat", generat.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString());
		if (versioPlugin != null) {
			manifest.addProperty("plugin", versioPlugin);
		}
		if (versioHeliumDisseny != null) {
			manifest.addProperty("heliumDisseny", versioHeliumDisseny);
		}
		return manifest;
	}

	/**
	 * Les classes indicades i totes les del projecte de què depenen (recorrent el bytecode), ordenades pel nom intern.
	 */
	private Map<String, byte[]> tancament(Collection<String> arrels, Set<String> exclosesHelium) {
		Map<String, byte[]> resultat = new TreeMap<>();
		Deque<String> pendents = new ArrayDeque<>();
		arrels.forEach(arrel -> pendents.add(nomIntern(arrel)));
		while (!pendents.isEmpty()) {
			String intern = pendents.poll();
			if (resultat.containsKey(intern)) {
				continue;
			}
			if (intern.startsWith(PAQUET_HELIUM)) {
				if (classesCompilades.apply(intern) != null) {
					exclosesHelium.add(intern.replace('/', '.'));
				}
				continue;
			}
			byte[] bytes = classesCompilades.apply(intern);
			if (bytes == null) {
				// JDK, llibreries o Helium: no són del projecte
				continue;
			}
			resultat.put(intern, bytes);
			for (String dependencia : DependenciesClasse.referenciades(bytes)) {
				if (!resultat.containsKey(dependencia)) {
					pendents.add(dependencia);
				}
			}
		}
		return resultat;
	}

	/** {@code paquet.Classe$Interna} → {@code paquet/Classe$Interna}. */
	static String nomIntern(String nomBinari) {
		return nomBinari.replace('.', '/');
	}

	/**
	 * {@code {carpeta, llista, classes}}: la carpeta de les classes, els handlers (arrels) que s'hi han posat i totes
	 * les classes de la carpeta (els handlers i les que fan servir: classes abstractes, models, utilitats...), amb el
	 * nom binari.
	 */
	private static JsonObject recursos(String carpeta, Collection<String> llista, Collection<String> interns) {
		JsonObject recursos = new JsonObject();
		recursos.addProperty("carpeta", carpeta);
		recursos.add("llista", array(llista));
		recursos.add("classes", array(interns.stream().map(intern -> intern.replace('/', '.')).sorted().toList()));
		return recursos;
	}

	private static JsonArray array(Collection<String> valors) {
		JsonArray array = new JsonArray();
		valors.forEach(array::add);
		return array;
	}

	private void escriureEntrada(ZipOutputStream zip, String nom, byte[] contingut) throws IOException {
		ZipEntry entrada = new ZipEntry(nom);
		entrada.setTime(generat.toEpochMilli());
		zip.putNextEntry(entrada);
		zip.write(contingut);
		zip.closeEntry();
	}

}
