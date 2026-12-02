package es.caib.helium.flowable;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.codehaus.groovy.ast.ClassCodeVisitorSupport;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.DynamicVariable;
import org.codehaus.groovy.ast.ImportNode;
import org.codehaus.groovy.ast.ModuleNode;
import org.codehaus.groovy.ast.expr.ArgumentListExpression;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.ConstantExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MapExpression;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.SpreadExpression;
import org.codehaus.groovy.ast.expr.SpreadMapExpression;
import org.codehaus.groovy.ast.expr.VariableExpression;
import org.codehaus.groovy.classgen.VariableScopeVisitor;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.MultipleCompilationErrorsException;
import org.codehaus.groovy.control.Phases;
import org.codehaus.groovy.control.SourceUnit;
import org.codehaus.groovy.control.messages.Message;
import org.codehaus.groovy.control.messages.SyntaxErrorMessage;
import org.codehaus.groovy.runtime.DefaultGroovyMethods;
import org.codehaus.groovy.syntax.SyntaxException;

import es.caib.helium.commons.dto.ScriptErrorDto;

/**
 * Validació dels scripts Groovy de l'editor (sense executar-los):
 * <ul>
 * <li>sintaxi (anàlisi fins a {@link Phases#CONVERSION}, on el parser de Groovy 4 construeix l'AST);</li>
 * <li>variables no definides: ni declarades a l'script, ni assignades (variables del binding), ni rebudes
 * ({@code heliumApi}...), ni classes;</li>
 * <li>crides a mètodes inexistents, o amb un nombre de paràmetres incorrecte, de les variables rebudes.</li>
 * </ul>
 * Seguretat: no s'executa res de l'script. No s'arriba a l'anàlisi semàntica de Groovy ni a les transformacions locals,
 * que podrien executar codi (p. ex. {@code @ASTTest}); la de {@code @Grab}, global, es desactiva. L'àmbit de les
 * variables es calcula amb {@link VariableScopeVisitor}, que només recorre l'AST, i les classes es carreguen sense
 * inicialitzar-les.
 *
 * <p>Si hi ha errors de sintaxi, es buiden les línies afectades i es torna a analitzar la resta, perquè també es vegin
 * els errors de les altres línies. Els noms que apareixen a les línies buidades no es marquen com a no definits (la
 * declaració pot ser a la línia buidada).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
class ValidadorScripts {

	private static final int MAX_INTENTS = 5;
	/** Noms que Groovy resol sense declarar-los. */
	private static final Set<String> IMPLICITS = Set.of("this", "super", "it", "delegate", "owner", "binding");
	/** Arrels de noms de classe complets (java.util.Date...), que l'AST representa com a variables fins resoldre'ls. */
	private static final Set<String> ARRELS_PAQUETS = Set.of("java", "javax", "groovy", "org", "com", "es");
	/** Importacions per defecte de Groovy (la resta de classes, com JsonSlurper, s'han d'importar). */
	private static final List<String> PAQUETS_PER_DEFECTE = List.of(
			"java.lang.", "java.util.", "java.io.", "java.net.", "groovy.lang.", "groovy.util.");
	private static final Set<String> CLASSES_PER_DEFECTE = Set.of("BigDecimal", "BigInteger");

	private final Map<String, String> variables;
	private final ClassLoader classLoader = Thread.currentThread().getContextClassLoader();

	ValidadorScripts(Map<String, String> variables) {
		this.variables = variables != null ? variables : Map.of();
	}

	List<ScriptErrorDto> validar(String script) {
		List<ScriptErrorDto> errors = new ArrayList<>();
		String[] linies = (script != null ? script : "").split("\n", -1);
		Set<Integer> liniesBuidades = new TreeSet<>();
		StringBuilder textBuidat = new StringBuilder();
		for (int intent = 0; intent < MAX_INTENTS; intent++) {
			CompilationUnit unitat = unitat(String.join("\n", linies));
			try {
				unitat.compile(Phases.CONVERSION);
			} catch (MultipleCompilationErrorsException ex) {
				boolean nova = false;
				for (Object missatge : ex.getErrorCollector().getErrors()) {
					ScriptErrorDto error = errorSintaxi(missatge);
					if (liniesBuidades.add(error.getLinia())) {
						errors.add(error);
						nova = true;
					}
					if (error.getLinia() - 1 < linies.length) {
						textBuidat.append(linies[error.getLinia() - 1]).append('\n');
						linies[error.getLinia() - 1] = "";
					}
				}
				if (!nova) {
					return errors;
				}
				continue;
			}
			Set<String> nomsBuidats = new HashSet<>(Arrays.asList(textBuidat.toString().split("[^\\w$]+")));
			errors.addAll(errorsSemantics(unitat, nomsBuidats));
			return errors;
		}
		return errors;
	}

	private static CompilationUnit unitat(String script) {
		CompilerConfiguration configuracio = new CompilerConfiguration();
		configuracio.setDisabledGlobalASTTransformations(Set.of("groovy.grape.GrabAnnotationTransformation"));
		configuracio.setTolerance(10);
		CompilationUnit unitat = new CompilationUnit(configuracio);
		unitat.addSource("script", script);
		return unitat;
	}

	private static ScriptErrorDto errorSintaxi(Object missatge) {
		if (missatge instanceof SyntaxErrorMessage) {
			SyntaxException causa = ((SyntaxErrorMessage) missatge).getCause();
			return error(causa.getStartLine(), causa.getStartColumn(), causa.getEndLine(), causa.getEndColumn(),
					causa.getOriginalMessage());
		}
		StringWriter text = new StringWriter();
		((Message) missatge).write(new PrintWriter(text));
		return error(1, 1, 1, 2, text.toString().trim());
	}

	private static ScriptErrorDto error(int linia, int columna, int liniaFi, int columnaFi, String missatge) {
		ScriptErrorDto error = new ScriptErrorDto();
		error.setLinia(Math.max(1, linia));
		error.setColumna(Math.max(1, columna));
		error.setLiniaFi(Math.max(error.getLinia(), liniaFi));
		error.setColumnaFi(Math.max(columnaFi, error.getColumna() + 1));
		error.setMissatge(missatge);
		return error;
	}

	private List<ScriptErrorDto> errorsSemantics(CompilationUnit unitat, Set<String> nomsBuidats) {
		List<ScriptErrorDto> errors = new ArrayList<>();
		for (ModuleNode modul : unitat.getAST().getModules()) {
			SourceUnit font = modul.getContext();
			List<ClassNode> classes = modul.getClasses();
			for (ClassNode classe : classes) {
				new VariableScopeVisitor(font).visitClass(classe);
			}
			// Variables assignades sense declarar (variables del binding de l'script): són vàlides
			Set<String> assignades = new HashSet<>();
			ClassCodeVisitorSupport assignacions = new ClassCodeVisitorSupport() {
				@Override
				protected SourceUnit getSourceUnit() {
					return font;
				}
				@Override
				public void visitBinaryExpression(BinaryExpression expressio) {
					if ("=".equals(expressio.getOperation().getText()) && expressio.getLeftExpression() instanceof VariableExpression) {
						assignades.add(((VariableExpression) expressio.getLeftExpression()).getName());
					}
					super.visitBinaryExpression(expressio);
				}
			};
			for (ClassNode classe : classes) {
				assignacions.visitClass(classe);
			}
			ClassCodeVisitorSupport comprovacions = new ClassCodeVisitorSupport() {
				@Override
				protected SourceUnit getSourceUnit() {
					return font;
				}
				@Override
				public void visitVariableExpression(VariableExpression expressio) {
					String nom = expressio.getName();
					if (expressio.getAccessedVariable() instanceof DynamicVariable
							&& !variables.containsKey(nom)
							&& !assignades.contains(nom)
							&& !nomsBuidats.contains(nom)
							&& !IMPLICITS.contains(nom)
							&& !ARRELS_PAQUETS.contains(nom)
							&& !esClasse(nom, modul)) {
						errors.add(error(expressio.getLineNumber(), expressio.getColumnNumber(),
								expressio.getLastLineNumber(), expressio.getLastColumnNumber(),
								"La variable «" + nom + "» no està definida"));
					}
					super.visitVariableExpression(expressio);
				}
				@Override
				public void visitMethodCallExpression(MethodCallExpression crida) {
					comprovarCrida(crida, errors);
					super.visitMethodCallExpression(crida);
				}
			};
			for (ClassNode classe : classes) {
				comprovacions.visitClass(classe);
			}
		}
		return errors;
	}

	/** Mètode inexistent o nombre de paràmetres incorrecte en una crida sobre una variable rebuda (heliumApi...). */
	private void comprovarCrida(MethodCallExpression crida, List<ScriptErrorDto> errors) {
		if (!(crida.getObjectExpression() instanceof VariableExpression) || !(crida.getMethod() instanceof ConstantExpression)) {
			return;
		}
		String variable = ((VariableExpression) crida.getObjectExpression()).getName();
		Class<?> tipus = carregar(variables.get(variable));
		if (tipus == null) {
			return;
		}
		String nom = crida.getMethodAsString();
		Expression metode = crida.getMethod();
		List<Method> metodes = new ArrayList<>();
		for (Method m : tipus.getMethods()) {
			if (m.getName().equals(nom)) {
				metodes.add(m);
			}
		}
		if (metodes.isEmpty()) {
			boolean groovy = Arrays.stream(DefaultGroovyMethods.class.getMethods()).anyMatch(m -> m.getName().equals(nom));
			if (!groovy) {
				errors.add(error(metode.getLineNumber(), metode.getColumnNumber(), metode.getLastLineNumber(),
						metode.getLastColumnNumber(),
						"El mètode «" + nom + "» no existeix a " + tipus.getSimpleName()));
			}
			return;
		}
		if (!(crida.getArguments() instanceof ArgumentListExpression)) {
			return;
		}
		List<Expression> arguments = ((ArgumentListExpression) crida.getArguments()).getExpressions();
		if (arguments.stream().anyMatch(a -> a instanceof SpreadExpression || a instanceof SpreadMapExpression || a instanceof MapExpression)) {
			return;
		}
		int nombre = arguments.size();
		boolean correcte = metodes.stream().anyMatch(m -> m.getParameterCount() == nombre
				|| (m.isVarArgs() && nombre >= m.getParameterCount() - 1));
		if (!correcte) {
			Set<Integer> esperats = new TreeSet<>();
			metodes.forEach(m -> esperats.add(m.getParameterCount()));
			errors.add(error(metode.getLineNumber(), metode.getColumnNumber(), metode.getLastLineNumber(),
					metode.getLastColumnNumber(),
					"El mètode «" + nom + "» de " + tipus.getSimpleName() + " espera " + textNombres(esperats)
							+ " paràmetres i en rep " + nombre));
		}
	}

	private static String textNombres(Set<Integer> nombres) {
		List<String> textos = new ArrayList<>();
		nombres.forEach(n -> textos.add(String.valueOf(n)));
		if (textos.size() == 1) {
			return textos.get(0);
		}
		return String.join(", ", textos.subList(0, textos.size() - 1)) + " o " + textos.get(textos.size() - 1);
	}

	/** Si el nom és una classe accessible (importada, dels paquets per defecte o amb el nom complet). */
	private boolean esClasse(String nom, ModuleNode modul) {
		List<String> candidats = new ArrayList<>();
		for (ImportNode importacio : modul.getImports()) {
			if (nom.equals(importacio.getAlias())) {
				candidats.add(importacio.getClassName());
			}
		}
		for (ImportNode importacio : modul.getStarImports()) {
			candidats.add(importacio.getPackageName() + nom);
		}
		for (String paquet : PAQUETS_PER_DEFECTE) {
			candidats.add(paquet + nom);
		}
		if (CLASSES_PER_DEFECTE.contains(nom)) {
			candidats.add("java.math." + nom);
		}
		candidats.add(nom);
		return candidats.stream().anyMatch(candidat -> carregar(candidat) != null);
	}

	/** Carrega una classe sense inicialitzar-la (no s'executa cap bloc estàtic). */
	private Class<?> carregar(String nom) {
		if (nom == null) {
			return null;
		}
		try {
			return Class.forName(nom, false, classLoader);
		} catch (ClassNotFoundException | LinkageError ex) {
			return null;
		}
	}

}
