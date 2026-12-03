package es.caib.helium.intellij;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.VirtualFile;

/**
 * Projecte d'un tipus d'expedient de Helium: el fitxer {@value #FITXER} de l'arrel del projecte (codi i nom del tipus)
 * i els fitxers d'un projecte nou (New → Project → Tipus d'expedient de Helium).
 *
 * <p>Estructura d'un projecte nou:</p>
 * <pre>
 * helium-tipus.json                codi i nom del tipus (l'exportació a .hpar el fa servir)
 * pom.xml                          helium-disseny (provided), Java 11 com Helium
 * processos/&lt;codi&gt;.bpmn          primera definició de procés (fitxer en minúscules)
 * src/main/java/&lt;paquet&gt;/         handlers propis (dos d'exemple: un sense retrocés i un de retrocedible)
 * </pre>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
record TipusExpedientProjecte(String codi, String nom) {

	static final String FITXER = "helium-tipus.json";
	static final String DIRECTORI_PROCESSOS = "processos";
	/** Ordre de versions per números (4.0.10 &gt; 4.0.9); s'ha d'inicialitzar abans de VERSIO_DISSENY. */
	private static final Comparator<String> COMPARADOR_VERSIONS = (a, b) -> {
		String[] partsA = a.split("[.-]");
		String[] partsB = b.split("[.-]");
		for (int i = 0; i < Math.max(partsA.length, partsB.length); i++) {
			String pa = i < partsA.length ? partsA[i] : "";
			String pb = i < partsB.length ? partsB[i] : "";
			int resultat = pa.matches("\\d+") && pb.matches("\\d+")
					? Long.compare(Long.parseLong(pa), Long.parseLong(pb))
					: pa.compareTo(pb);
			if (resultat != 0) {
				return resultat;
			}
		}
		return 0;
	};

	/** Versions de helium-disseny que es poden triar als projectes nous. */
	static final List<String> VERSIONS_DISSENY = List.of("4.0.0");
	/** Versió de helium-disseny per defecte als projectes nous: la més alta. */
	static final String VERSIO_DISSENY = versioMesAlta(VERSIONS_DISSENY);
	static final String HANDLER_EXEMPLE = "ExempleHandler";
	static final String HANDLER_EXEMPLE_RETROCEDIBLE = "ExempleRetrocedibleHandler";
	static final int MAX_CODI = 64;
	static final int MAX_NOM = 255;

	private static final Pattern CODI = Pattern.compile("[A-Za-z0-9_-]+");
	private static final Pattern PAQUET = Pattern.compile(
			"\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*(\\.\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*)*");
	private static final Pattern VERSIO = Pattern.compile("[A-Za-z0-9._-]+");

	/** @return el tipus del fitxer {@value #FITXER} del directori, o null si no n'hi ha o no és vàlid. */
	static TipusExpedientProjecte llegir(VirtualFile directori) {
		VirtualFile fitxer = directori != null ? directori.findChild(FITXER) : null;
		if (fitxer == null) {
			return null;
		}
		try {
			return llegir(new String(fitxer.contentsToByteArray(), StandardCharsets.UTF_8));
		} catch (IOException ex) {
			return null;
		}
	}

	static TipusExpedientProjecte llegir(String json) {
		try {
			JsonObject objecte = JsonParser.parseString(json).getAsJsonObject();
			String codi = text(objecte.get("codi"));
			return codi != null ? new TipusExpedientProjecte(codi, text(objecte.get("nom"))) : null;
		} catch (JsonParseException | IllegalStateException ex) {
			return null;
		}
	}

	String json() {
		JsonObject objecte = new JsonObject();
		objecte.addProperty("codi", codi);
		objecte.addProperty("nom", nom);
		return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(objecte) + "\n";
	}

	/** @return el missatge d'error, o null si el codi és vàlid. */
	static String validarCodi(String codi) {
		if (codi == null || codi.isBlank()) {
			return "Indica el codi del tipus d'expedient";
		}
		if (codi.trim().length() > MAX_CODI) {
			return "El codi no pot tenir més de " + MAX_CODI + " caràcters";
		}
		if (!CODI.matcher(codi.trim()).matches()) {
			return "El codi només pot tenir lletres sense accents, xifres, '_' i '-'";
		}
		return null;
	}

	static String validarNom(String nom) {
		if (nom == null || nom.isBlank()) {
			return "Indica el nom del tipus d'expedient";
		}
		return nom.trim().length() > MAX_NOM ? "El nom no pot tenir més de " + MAX_NOM + " caràcters" : null;
	}

	static String validarPaquet(String paquet) {
		if (paquet == null || !PAQUET.matcher(paquet.trim()).matches()) {
			return "El paquet no és un nom de paquet de Java vàlid";
		}
		String net = paquet.trim();
		if (net.equals("es.caib.helium") || net.startsWith("es.caib.helium.")) {
			// RecursClassLoader carrega es.caib.helium.* de l'aplicació: els handlers no es trobarien
			return "El paquet no pot ser es.caib.helium: Helium carrega aquestes classes de l'aplicació, no dels recursos";
		}
		return null;
	}

	static String validarVersio(String versio) {
		return versio != null && VERSIO.matcher(versio.trim()).matches()
				? null
				: "Indica la versió de helium-disseny (p. ex. " + VERSIO_DISSENY + ")";
	}

	/** Les versions ordenades de la més alta a la més baixa (per números: 4.0.10 &gt; 4.0.9). */
	static List<String> ordenarVersions(Collection<String> versions) {
		return versions.stream().sorted(COMPARADOR_VERSIONS.reversed()).toList();
	}

	static String versioMesAlta(Collection<String> versions) {
		return versions.stream().max(COMPARADOR_VERSIONS).orElse(null);
	}

	/** Paquet dels handlers proposat a partir del codi: {@code LIC} → {@code es.caib.lic}. */
	static String paquetPerDefecte(String codi) {
		String part = Normalizer.normalize(codi == null ? "" : codi.trim(), Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.toLowerCase(Locale.ROOT)
				.replaceAll("[^a-z0-9_]+", "_")
				.replaceAll("^_+|_+$", "");
		if (part.isEmpty()) {
			return "es.caib.tipus";
		}
		return "es.caib." + (Character.isDigit(part.charAt(0)) ? "tipus_" + part : part);
	}

	/** {@code artifactId} de Maven a partir del codi: {@code LIC_OBRES} → {@code lic-obres}. */
	static String artifactId(String codi) {
		String id = codi.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.-]+", "-").replaceAll("^-+|-+$", "");
		return id.isEmpty() ? "tipus-expedient" : id;
	}

	/** Directori del paquet ({@code es.caib.lic} → {@code src/main/java/es/caib/lic}). */
	static String directoriPaquet(String paquet) {
		return "src/main/java/" + paquet.trim().replace('.', '/');
	}

	/** Ruta del primer BPMN dins el projecte: el nom del fitxer, en minúscules ({@code LIC} → {@code lic.bpmn}). */
	String rutaBpmn() {
		return DIRECTORI_PROCESSOS + "/" + codi.toLowerCase(Locale.ROOT) + ".bpmn";
	}

	/**
	 * Fitxers d'un projecte nou (ruta relativa → contingut).
	 *
	 * @param bpmn contingut del primer BPMN (el de la plantilla de diagrama nou).
	 */
	Map<String, String> fitxersProjecte(String paquet, String versioDisseny, String bpmn) {
		Map<String, String> fitxers = new LinkedHashMap<>();
		fitxers.put(FITXER, json());
		fitxers.put("pom.xml", pom(paquet.trim(), versioDisseny.trim()));
		fitxers.put(".gitignore", String.join("\n", List.of("target/", "*.hpar", "")));
		fitxers.put(rutaBpmn(), bpmn);
		fitxers.put(directoriPaquet(paquet) + "/package-info.java",
				"/**\n * Handlers propis del tipus d'expedient " + codi + " (" + nom + ").\n"
						+ " * <p>Un handler implementa {@code es.caib.helium.bpmn.handler.HeliumBpmnHandler}; els seus"
						+ " camps\n * (amb setter) són els paràmetres que es configuren a l'editor del diagrama.\n"
						+ " */\npackage " + paquet.trim() + ";\n");
		fitxers.put(directoriPaquet(paquet) + "/" + HANDLER_EXEMPLE + ".java", handlerExemple(paquet.trim()));
		fitxers.put(directoriPaquet(paquet) + "/" + HANDLER_EXEMPLE_RETROCEDIBLE + ".java",
				handlerExempleRetrocedible(paquet.trim()));
		return fitxers;
	}

	/** Handler d'exemple sense efectes externs: només escriu una dada de l'expedient, que el retrocés ja restaura. */
	private static String handlerExemple(String paquet) {
		return """
				package PAQUET;

				import es.caib.helium.bpmn.api.HeliumApi;
				import es.caib.helium.bpmn.exception.HeliumHandlerException;
				import es.caib.helium.bpmn.handler.HeliumBpmnHandler;
				import es.caib.helium.bpmn.handler.HeliumRetroces;

				/**
				 * Handler d'exemple sense efectes externs: escriu un valor en una dada de l'expedient.
				 *
				 * <p>Els paràmetres són els camps amb setter (de tipus String): l'editor del diagrama els mostra a la service
				 * task, amb un valor literal o una expressió ({@code ${codiDada}}). Helium crea una instància nova a cada
				 * execució.</p>
				 *
				 * <p>Com que només modifica dades de Helium, que el retrocés de l'expedient ja restaura, es declara
				 * {@link HeliumRetroces.Tipus#SENSE_EFECTES_EXTERNS}. Un handler amb efectes externs que no es poden desfer
				 * (p. ex. enviar una notificació) es declararia {@link HeliumRetroces.Tipus#NO_RETROCEDIBLE}; si es poden
				 * desfer, ha d'implementar {@code HeliumBpmnHandlerRetrocedible} (vegeu {@link ExempleRetrocedibleHandler}).</p>
				 */
				@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)
				public class ExempleHandler implements HeliumBpmnHandler {

				    /** Codi de la dada de l'expedient on s'escriu el valor. */
				    private String variable;
				    /** Valor que s'hi escriu. */
				    private String valor;

				    @Override
				    public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
				        if (variable == null || variable.isBlank()) {
				            throw new HeliumHandlerException("Falta el paràmetre 'variable'");
				        }
				        heliumApi.setVariable(variable, valor);
				    }

				    public void setVariable(String variable) {
				        this.variable = variable;
				    }

				    public void setValor(String valor) {
				        this.valor = valor;
				    }

				}
				""".replace("PAQUET", paquet);
	}

	/**
	 * Handler d'exemple retrocedible: crea una petició en un servei extern i, en retrocedir l'expedient, l'anul·la. Fa
	 * servir {@code HeliumApi.setDadaRetroces}, de helium-disseny amb retrocés.
	 */
	private static String handlerExempleRetrocedible(String paquet) {
		return """
				package PAQUET;

				import java.util.UUID;

				import es.caib.helium.bpmn.api.HeliumApi;
				import es.caib.helium.bpmn.exception.HeliumHandlerException;
				import es.caib.helium.bpmn.handler.DadesRetroces;
				import es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible;

				/**
				 * Handler d'exemple amb un efecte extern que es pot desfer: crea una petició en un servei extern i, si es
				 * retrocedeix l'expedient per sobre d'aquesta execució, l'anul·la.
				 *
				 * <p>Dins {@link #execute(HeliumApi)} desa amb {@code setDadaRetroces} el que necessitarà per desfer-ho
				 * (l'identificador de la petició). En retrocedir, Helium crea una instància nova, li injecta els mateixos
				 * paràmetres i crida {@link #retrocedir(HeliumApi, DadesRetroces)} abans de restaurar les dades de
				 * l'expedient: aquí només s'han de desfer els efectes externs. La {@link HeliumApi} que rep és de només
				 * lectura.</p>
				 */
				public class ExempleRetrocedibleHandler implements HeliumBpmnHandlerRetrocedible {

				    /** Clau amb què es desa l'identificador de la petició per poder-la anul·lar. */
				    private static final String DADA_PETICIO = "peticio";

				    /** Descripció de la petició (p. ex. ${titol}). */
				    private String descripcio;
				    /** Codi de la dada de l'expedient on es desa l'identificador de la petició (opcional). */
				    private String varIdentificador;

				    @Override
				    public void execute(HeliumApi heliumApi) throws HeliumHandlerException {
				        String identificador = crearPeticio(descripcio);
				        // El que caldrà per desfer-ho: es recupera amb DadesRetroces.get(DADA_PETICIO)
				        heliumApi.setDadaRetroces(DADA_PETICIO, identificador);
				        if (varIdentificador != null && !varIdentificador.isBlank()) {
				            heliumApi.setVariable(varIdentificador, identificador);
				        }
				    }

				    @Override
				    public void retrocedir(HeliumApi heliumApi, DadesRetroces dades) throws HeliumHandlerException {
				        String identificador = dades.get(DADA_PETICIO);
				        if (identificador == null) {
				            // L'execució va fallar abans de crear la petició: no hi ha res a desfer
				            return;
				        }
				        // Ha de ser idempotent: si es reintenta, la petició pot estar ja anul·lada
				        anularPeticio(identificador, dades.getClauIdempotencia());
				    }

				    /** Aquí aniria la crida al servei extern; retorna l'identificador de la petició creada. */
				    private String crearPeticio(String descripcio) throws HeliumHandlerException {
				        return UUID.randomUUID().toString();
				    }

				    /** Aquí aniria la crida que anul·la la petició (sense error si ja estava anul·lada). */
				    private void anularPeticio(String identificador, String clauIdempotencia) throws HeliumHandlerException {
				    }

				    public void setDescripcio(String descripcio) {
				        this.descripcio = descripcio;
				    }

				    public void setVarIdentificador(String varIdentificador) {
				        this.varIdentificador = varIdentificador;
				    }

				}
				""".replace("PAQUET", paquet);
	}

	private String pom(String paquet, String versioDisseny) {
		return """
				<?xml version="1.0" encoding="UTF-8"?>
				<project xmlns="http://maven.apache.org/POM/4.0.0"
				         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
				         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
				    <modelVersion>4.0.0</modelVersion>

				    <!-- Tipus d'expedient de Helium: definicions de procés (processos/) i handlers propis (src/main/java).
				         Per desplegar-lo: botó dret → Exportar a Helium (.hpar) i importar el fitxer a Helium. -->
				    <groupId>%s</groupId>
				    <artifactId>%s</artifactId>
				    <version>1.0.0-SNAPSHOT</version>
				    <name>%s</name>

				    <properties>
				        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
				        <!-- Helium s'executa amb Java 11: els handlers s'han de compilar per a Java 11 -->
				        <maven.compiler.release>11</maven.compiler.release>
				        <helium-disseny.version>%s</helium-disseny.version>
				    </properties>

				    <dependencies>
				        <!-- API dels handlers (HeliumBpmnHandler, HeliumApi...): la proporciona Helium -->
				        <dependency>
				            <groupId>es.caib.helium</groupId>
				            <artifactId>helium-disseny</artifactId>
				            <version>${helium-disseny.version}</version>
				            <scope>provided</scope>
				        </dependency>
				    </dependencies>

				    <repositories>
				        <repository>
				            <id>github-governib-maven-repos</id>
				            <name>GitHub GovernIB Maven Repository</name>
				            <url>https://governib.github.io/maven/maven/</url>
				        </repository>
				    </repositories>
				</project>
				""".formatted(
				StringUtil.escapeXmlEntities(paquet),
				StringUtil.escapeXmlEntities(artifactId(codi)),
				StringUtil.escapeXmlEntities(codi + " - " + nom),
				StringUtil.escapeXmlEntities(versioDisseny));
	}

	private static String text(JsonElement element) {
		if (element == null || !element.isJsonPrimitive()) {
			return null;
		}
		String text = element.getAsString().trim();
		return text.isEmpty() ? null : text;
	}

}
