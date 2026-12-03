package es.caib.helium.intellij;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.NotNull;

import com.intellij.ide.actions.RevealFileAction;
import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.notification.NotificationAction;
import com.intellij.notification.NotificationGroupManager;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.compiler.CompilerPaths;
import com.intellij.openapi.extensions.PluginId;
import com.intellij.openapi.fileChooser.FileChooserFactory;
import com.intellij.openapi.fileChooser.FileSaverDescriptor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.module.ModuleManager;
import com.intellij.openapi.module.ModuleUtilCore;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.roots.ModuleRootManager;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.ThrowableComputable;
import com.intellij.openapi.vfs.JarFileSystem;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileWrapper;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.PsiClass;
import com.intellij.psi.search.FilenameIndex;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.util.ClassUtil;
import com.intellij.task.ProjectTaskManager;

import es.caib.helium.intellij.PaquetHpar.Contingut;

/**
 * Exportar a Helium (.hpar): genera un paquet de desplegament ({@link PaquetHpar}) amb definicions de procés del
 * projecte i els seus handlers, per importar-lo a Helium.
 *
 * <p>Si s'executa sobre un BPMN proposa exportar aquella definició; sobre diversos BPMN o un directori, un tipus
 * d'expedient amb els BPMN seleccionats; si no, un tipus d'expedient amb tots els del projecte. Abans de generar el
 * paquet compila els mòduls dels handlers i agafa les classes del directori de sortida.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public final class ExportarHparAction extends AnAction {

	static final String ID_PLUGIN = "es.caib.helium.bpmn";
	private static final String PROP_CODI_TIPUS = "helium.hpar.codiTipus";
	private static final String PROP_AMB_DEFINICIO = "helium.hpar.handlersAmbDefinicio";
	private static final String PROP_DIRECTORI = "helium.hpar.directori";
	private static final Pattern JAR_DISSENY = Pattern.compile("helium-disseny-(.+)\\.jar");

	/** Un fitxer BPMN del projecte. */
	record Bpmn(VirtualFile fitxer, String ruta, LectorBpmn.Proces proces, byte[] contingut) {

		PaquetHpar.Proces perPaquet() {
			return new PaquetHpar.Proces(proces.clau(), proces.nom(), ruta, contingut, proces.classes());
		}

		String etiqueta() {
			// Comença pel codi: la llista s'ordena alfabèticament per l'etiqueta
			String etiqueta = proces.clau();
			if (proces.nom() != null && !proces.nom().equals(proces.clau())) {
				etiqueta += " (" + proces.nom() + ")";
			}
			return etiqueta + "  —  " + ruta;
		}

	}

	/** Un handler propi: nom binari i mòdul on és. */
	private record Handler(String classe, Module modul) {
	}

	/**
	 * @param classesProjecte classes que referencien els BPMN i són del projecte (handlers, listeners).
	 */
	private record Dades(List<Bpmn> bpmns, List<String> invalids, List<Handler> handlers, Set<String> classesProjecte,
			String versioDisseny, TipusExpedientProjecte tipus) {

		List<String> nomsHandlers() {
			return handlers.stream().map(Handler::classe).toList();
		}

	}

	public ExportarHparAction() {
		super("Exportar a Helium (.hpar)...",
				"Genera un paquet de Helium amb definicions de procés i handlers per importar-lo a Helium",
				NouFitxerBpmnAction.ICONA);
	}

	@Override
	public @NotNull ActionUpdateThread getActionUpdateThread() {
		return ActionUpdateThread.BGT;
	}

	@Override
	public void update(@NotNull AnActionEvent e) {
		e.getPresentation().setEnabledAndVisible(e.getProject() != null);
	}

	@Override
	public void actionPerformed(@NotNull AnActionEvent e) {
		Project project = e.getProject();
		if (project == null) {
			return;
		}
		VirtualFile[] seleccio = Optional.ofNullable(e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY))
				.orElse(VirtualFile.EMPTY_ARRAY);
		FileDocumentManager.getInstance().saveAllDocuments();
		Dades dades = ProgressManager.getInstance().runProcessWithProgressSynchronously(
				(ThrowableComputable<Dades, RuntimeException>) () -> ReadAction
						.nonBlocking(() -> llegirProjecte(project))
						.inSmartMode(project)
						.executeSynchronously(),
				"Cercant definicions de procés i handlers",
				true,
				project);
		if (dades == null) {
			return;
		}
		if (dades.bpmns().isEmpty() && dades.handlers().isEmpty()) {
			Messages.showInfoMessage(project,
					"El projecte no té cap definició de procés (.bpmn) ni cap handler propi.",
					"Exportar a Helium");
			return;
		}

		// Proposta inicial segons el que s'ha seleccionat
		Contingut contingut = Contingut.TIPUS_EXPEDIENT;
		List<Bpmn> marcats = new ArrayList<>();
		List<VirtualFile> fitxersSeleccionats = Arrays.stream(seleccio).filter(FitxersBpmn::esBpmn).toList();
		if (!fitxersSeleccionats.isEmpty() && fitxersSeleccionats.size() == seleccio.length) {
			dades.bpmns().stream().filter(b -> fitxersSeleccionats.contains(b.fitxer())).forEach(marcats::add);
			if (marcats.size() == 1) {
				contingut = Contingut.DEFINICIO;
			}
		} else {
			List<VirtualFile> directoris = Arrays.stream(seleccio).filter(VirtualFile::isDirectory).toList();
			dades.bpmns().stream()
					.filter(b -> directoris.stream().anyMatch(d -> VfsUtilCore.isAncestor(d, b.fitxer(), false)))
					.forEach(marcats::add);
		}
		if (marcats.isEmpty()) {
			marcats.addAll(dades.bpmns());
		}
		if (dades.bpmns().isEmpty()) {
			contingut = Contingut.HANDLERS;
		}

		PropertiesComponent propietats = PropertiesComponent.getInstance(project);
		String codiTipus = dades.tipus() != null
				? dades.tipus().codi()
				: propietats.getValue(PROP_CODI_TIPUS, "");
		ExportarHparDialog dialeg = new ExportarHparDialog(
				project,
				dades.bpmns(),
				dades.nomsHandlers(),
				dades.classesProjecte(),
				contingut,
				marcats,
				codiTipus,
				dades.tipus(),
				propietats.getBoolean(PROP_AMB_DEFINICIO, true));
		if (!dades.invalids().isEmpty()) {
			notificar(project, NotificationType.WARNING, "Hi ha fitxers BPMN que no s'han pogut llegir",
					String.join("<br>", dades.invalids()), null);
		}
		if (!dialeg.showAndGet()) {
			return;
		}
		propietats.setValue(PROP_CODI_TIPUS, dialeg.codiTipus());
		propietats.setValue(PROP_AMB_DEFINICIO, dialeg.handlersAmbDefinicio(), true);

		List<Bpmn> seleccionats = dialeg.seleccionats();
		String nomProposat = PaquetHpar.nomFitxer(
				dialeg.contingut(),
				dialeg.codiTipus(),
				dialeg.contingut() == Contingut.HANDLERS
						? dialeg.definicioHandlers()
						: seleccionats.isEmpty() ? null : seleccionats.get(0).proces().clau(),
				project.getName(),
				LocalDate.now());
		Path desti = triarDesti(project, nomProposat);
		if (desti == null) {
			return;
		}
		propietats.setValue(PROP_DIRECTORI, desti.getParent().toString());

		Set<Module> moduls = new LinkedHashSet<>();
		// En "només handlers", només els marcats
		List<String> handlers = dialeg.contingut() == Contingut.HANDLERS
				? dialeg.handlersSeleccionats()
				: dades.nomsHandlers();
		dades.handlers().stream()
				.filter(h -> handlers.contains(h.classe()))
				.map(Handler::modul)
				.filter(m -> m != null)
				.forEach(moduls::add);
		ReadAction.run(() -> seleccionats.forEach(b -> {
			Module modul = ModuleUtilCore.findModuleForFile(b.fitxer(), project);
			if (modul != null) {
				moduls.add(modul);
			}
		}));
		PaquetHpar.Assignacio assignacio = dialeg.assignacio();
		PaquetHpar.Nivell nivell = dialeg.nivellHandlers();
		String definicioHandlers = dialeg.definicioHandlers();
		Runnable generar = () -> generar(project, dialeg.contingut(), seleccionats, handlers, dialeg.codiTipus(),
				dialeg.handlersAmbDefinicio(), assignacio, nivell, definicioHandlers, dades, desti);
		if (moduls.isEmpty()) {
			generar.run();
			return;
		}
		// Compila abans d'agafar les classes del directori de sortida
		ProjectTaskManager.getInstance(project).build(moduls.toArray(Module[]::new))
				.onSuccess(resultat -> {
					if (resultat.isAborted()) {
						return;
					}
					if (resultat.hasErrors()) {
						notificar(project, NotificationType.ERROR, "No s'ha generat el paquet de Helium",
								"El projecte té errors de compilació. Corregeix-los i torna-ho a provar.", null);
						return;
					}
					ApplicationManager.getApplication().invokeLater(generar, project.getDisposed());
				})
				.onError(error -> notificar(project, NotificationType.ERROR, "No s'ha generat el paquet de Helium",
						"No s'ha pogut compilar el projecte: " + error.getMessage(), null));
	}

	private static Dades llegirProjecte(Project project) {
		GlobalSearchScope ambit = GlobalSearchScope.projectScope(project);
		Set<VirtualFile> fitxers = new LinkedHashSet<>(FilenameIndex.getAllFilesByExt(project, "bpmn", ambit));
		FilenameIndex.getAllFilesByExt(project, "xml", ambit).stream()
				.filter(FitxersBpmn::esBpmn)
				.forEach(fitxers::add);
		VirtualFile arrel = ProjectUtil.guessProjectDir(project);
		List<Bpmn> bpmns = new ArrayList<>();
		List<String> invalids = new ArrayList<>();
		for (VirtualFile fitxer : fitxers) {
			String ruta = arrel != null && VfsUtilCore.isAncestor(arrel, fitxer, true)
					? VfsUtilCore.getRelativePath(fitxer, arrel)
					: fitxer.getPath();
			try {
				byte[] contingut = fitxer.contentsToByteArray();
				bpmns.add(new Bpmn(fitxer, ruta, LectorBpmn.llegir(contingut), contingut));
			} catch (IOException | IllegalArgumentException ex) {
				invalids.add(ruta + ": " + ex.getMessage());
			}
		}
		bpmns.sort((a, b) -> a.ruta().compareToIgnoreCase(b.ruta()));
		List<Handler> handlers = new ArrayList<>();
		for (PsiClass classe : CatalegHandlers.classesPropies(project)) {
			String nom = ClassUtil.getJVMClassName(classe);
			if (nom != null) {
				handlers.add(new Handler(nom, ModuleUtilCore.findModuleForPsiElement(classe)));
			}
		}
		// Classes dels BPMN que són del projecte (la resta: Helium, llibreries o inexistents)
		Set<String> classesProjecte = new TreeSet<>();
		JavaPsiFacade psi = JavaPsiFacade.getInstance(project);
		bpmns.stream().flatMap(b -> b.proces().classes().stream()).distinct().forEach(classe -> {
			if (psi.findClass(classe.replace('$', '.'), ambit) != null) {
				classesProjecte.add(classe);
			}
		});
		return new Dades(bpmns, invalids, handlers, classesProjecte, versioHeliumDisseny(project),
				TipusExpedientProjecte.llegir(arrel));
	}

	/** Versió del jar de {@code helium-disseny} del projecte ({@code helium-disseny-4.0.3.jar} → {@code 4.0.3}). */
	private static String versioHeliumDisseny(Project project) {
		PsiClass interficie = JavaPsiFacade.getInstance(project)
				.findClass(CatalegHandlers.INTERFICIE_HANDLER, GlobalSearchScope.allScope(project));
		if (interficie == null || interficie.getContainingFile() == null) {
			return null;
		}
		VirtualFile fitxer = interficie.getContainingFile().getVirtualFile();
		VirtualFile jar = fitxer != null ? JarFileSystem.getInstance().getVirtualFileForJar(fitxer) : null;
		if (jar == null) {
			return null;
		}
		Matcher matcher = JAR_DISSENY.matcher(jar.getName());
		return matcher.matches() ? matcher.group(1) : null;
	}

	private static Path triarDesti(Project project, String nomProposat) {
		FileSaverDescriptor descriptor = new FileSaverDescriptor(
				"Desar el paquet de Helium",
				"Paquet de desplegament per importar a Helium",
				PaquetHpar.EXTENSIO);
		String directori = PropertiesComponent.getInstance(project).getValue(PROP_DIRECTORI);
		VirtualFile inicial = directori != null
				? LocalFileSystem.getInstance().findFileByPath(directori)
				: null;
		if (inicial == null) {
			inicial = ProjectUtil.guessProjectDir(project);
		}
		VirtualFileWrapper fitxer = FileChooserFactory.getInstance()
				.createSaveFileDialog(descriptor, project)
				.save(inicial, nomProposat);
		if (fitxer == null) {
			return null;
		}
		Path desti = fitxer.getFile().toPath();
		if (!desti.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("." + PaquetHpar.EXTENSIO)) {
			desti = desti.resolveSibling(desti.getFileName() + "." + PaquetHpar.EXTENSIO);
		}
		return desti;
	}

	private static void generar(Project project, Contingut contingut, List<Bpmn> seleccionats, List<String> handlers,
			String codiTipus, boolean handlersAmbDefinicio, PaquetHpar.Assignacio assignacio, PaquetHpar.Nivell nivell,
			String definicioHandlers, Dades dades, Path desti) {
		new Task.Backgroundable(project, "Generant el paquet de Helium", false) {

			private PaquetHpar.Resultat resultat;

			@Override
			public void run(@NotNull ProgressIndicator indicator) {
				List<Path> sortides = ReadAction.compute(() -> directorisSortida(project));
				Map<String, Optional<byte[]>> cache = new HashMap<>();
				List<PaquetHpar.Proces> processos = seleccionats.stream().map(Bpmn::perPaquet).toList();
				PaquetHpar paquet = new PaquetHpar(
						contingut,
						processos,
						handlers,
						intern -> cache.computeIfAbsent(intern, i -> llegirClasse(sortides, i)).orElse(null))
						.expedientTipus(codiTipus)
						.handlersAmbDefinicio(handlersAmbDefinicio)
						.assignacio(assignacio)
						.nivellHandlers(nivell, definicioHandlers)
						.versions(versioPlugin(), dades.versioDisseny());
				try {
					Files.createDirectories(desti.getParent());
					Path temporal = Files.createTempFile(desti.getParent(), ".", ".hpar.tmp");
					try {
						try (OutputStream sortida = Files.newOutputStream(temporal)) {
							resultat = paquet.escriure(sortida);
						}
						Files.move(temporal, desti, StandardCopyOption.REPLACE_EXISTING);
					} finally {
						Files.deleteIfExists(temporal);
					}
				} catch (IOException ex) {
					throw new UncheckedIOException(ex);
				}
				LocalFileSystem.getInstance().refreshAndFindFileByNioFile(desti);
			}

			@Override
			public void onSuccess() {
				String text = desti.getFileName() + ": " + plural(resultat.processos(), "definició de procés",
						"definicions de procés") + ", " + plural(resultat.classes(), "classe", "classes") + ".";
				if (!resultat.avisos().isEmpty()) {
					text += "<br><br>" + String.join("<br>", resultat.avisos());
				}
				notificar(project,
						resultat.avisos().isEmpty() ? NotificationType.INFORMATION : NotificationType.WARNING,
						"Paquet de Helium generat", text, desti);
			}

			@Override
			public void onThrowable(@NotNull Throwable error) {
				Throwable causa = error instanceof UncheckedIOException ? error.getCause() : error;
				notificar(project, NotificationType.ERROR, "No s'ha generat el paquet de Helium",
						String.valueOf(causa.getMessage()), null);
			}

		}.queue();
	}

	/** Directoris de sortida (classes de producció) dels mòduls del projecte. */
	private static List<Path> directorisSortida(Project project) {
		Set<Path> directoris = new LinkedHashSet<>();
		for (Module modul : ModuleManager.getInstance(project).getModules()) {
			String sortida = CompilerPaths.getModuleOutputPath(modul, false);
			if (sortida != null) {
				directoris.add(Path.of(sortida));
			}
			// Per si el build està delegat a Maven o Gradle i el mòdul no en té la sortida configurada
			for (VirtualFile arrel : ModuleRootManager.getInstance(modul).getContentRoots()) {
				for (String relatiu : List.of("target/classes", "build/classes/java/main")) {
					directoris.add(arrel.toNioPath().resolve(relatiu));
				}
			}
		}
		return directoris.stream().filter(Files::isDirectory).toList();
	}

	private static Optional<byte[]> llegirClasse(Collection<Path> sortides, String intern) {
		for (Path sortida : sortides) {
			Path fitxer = sortida.resolve(intern + ".class");
			if (Files.isRegularFile(fitxer)) {
				try {
					return Optional.of(Files.readAllBytes(fitxer));
				} catch (IOException ex) {
					throw new UncheckedIOException(ex);
				}
			}
		}
		return Optional.empty();
	}

	private static String versioPlugin() {
		IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(PluginId.getId(ID_PLUGIN));
		return plugin != null ? plugin.getVersion() : null;
	}

	private static String plural(int n, String singular, String plural) {
		return n + " " + (n == 1 ? singular : plural);
	}

	private static void notificar(Project project, NotificationType tipus, String titol, String text, Path fitxer) {
		var notificacio = NotificationGroupManager.getInstance()
				.getNotificationGroup("Helium BPMN")
				.createNotification(titol, text, tipus);
		if (fitxer != null && RevealFileAction.isSupported()) {
			notificacio.addAction(NotificationAction.createSimpleExpiring(
					RevealFileAction.getActionName(), () -> RevealFileAction.openFile(fitxer)));
		}
		notificacio.notify(project);
	}

}
