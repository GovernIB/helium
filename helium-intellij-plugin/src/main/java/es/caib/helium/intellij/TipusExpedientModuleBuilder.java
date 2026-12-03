package es.caib.helium.intellij;

import java.awt.BorderLayout;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.event.DocumentEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.idea.maven.project.MavenProjectsManager;

import com.intellij.ide.fileTemplates.FileTemplateManager;
import com.intellij.ide.util.projectWizard.ModuleBuilder;
import com.intellij.ide.util.projectWizard.ModuleWizardStep;
import com.intellij.ide.util.projectWizard.SettingsStep;
import com.intellij.ide.util.projectWizard.WizardContext;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.module.JavaModuleType;
import com.intellij.openapi.module.ModuleType;
import com.intellij.openapi.options.ConfigurationException;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.projectRoots.JavaSdk;
import com.intellij.openapi.projectRoots.JavaSdkType;
import com.intellij.openapi.projectRoots.ProjectJdkTable;
import com.intellij.openapi.projectRoots.Sdk;
import com.intellij.openapi.roots.ContentEntry;
import com.intellij.openapi.roots.ModifiableRootModel;
import com.intellij.openapi.roots.ProjectRootManager;
import com.intellij.openapi.roots.ui.configuration.JdkComboBox;
import com.intellij.openapi.roots.ui.configuration.projectRoot.ProjectSdksModel;
import com.intellij.openapi.startup.StartupManager;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.panel.ComponentPanelBuilder;
import com.intellij.openapi.ui.panel.PanelGridBuilder;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.util.text.StringUtil;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.DocumentAdapter;
import com.intellij.ui.components.JBTextField;
import com.intellij.util.ui.JBUI;

/**
 * New → Project → Tipus d'expedient de Helium: projecte Maven per a un tipus d'expedient amb el codi i el nom del tipus
 * ({@link TipusExpedientProjecte}), {@code helium-disseny} com a dependència, el directori dels handlers i una primera
 * definició de procés. En obrir-se, el {@code pom.xml} s'importa amb Maven i s'obre el diagrama.
 *
 * <p>Només es registra si l'IDE té el plugin de Maven ({@code helium-maven.xml}).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public final class TipusExpedientModuleBuilder extends ModuleBuilder {

	private static final Logger LOG = Logger.getInstance(TipusExpedientModuleBuilder.class);

	private String codi = "";
	private String nom = "";
	private String paquet = "";
	private String versioDisseny = TipusExpedientProjecte.VERSIO_DISSENY;

	@Override
	public ModuleType<?> getModuleType() {
		return JavaModuleType.getModuleType();
	}

	@Override
	public String getBuilderId() {
		return "helium-tipus-expedient";
	}

	@Override
	public String getPresentableName() {
		return "Tipus d'expedient de Helium";
	}

	@Override
	public String getDescription() {
		return "Projecte per a un tipus d'expedient de Helium: definicions de procés BPMN i handlers propis, "
				+ "per exportar-los a Helium en un paquet .hpar.";
	}

	@Override
	public Icon getNodeIcon() {
		return NouFitxerBpmnAction.ICONA;
	}

	@Override
	public ModuleWizardStep getCustomOptionsStep(WizardContext context, Disposable parentDisposable) {
		return new PasTipusExpedient(parentDisposable);
	}

	/**
	 * Sense la fila "Project SDK" de l'assistent (la de {@code JavaModuleType}): el JDK es tria al nostre pas, amb els
	 * mateixos marges que la resta de camps.
	 */
	@Override
	public ModuleWizardStep modifyProjectTypeStep(@NotNull SettingsStep settingsStep) {
		return null;
	}

	@Override
	public void setupRootModel(@NotNull ModifiableRootModel model) throws ConfigurationException {
		String rutaArrel = getContentEntryPath();
		if (rutaArrel == null) {
			throw new ConfigurationException("No s'ha indicat el directori del projecte");
		}
		Path arrel = Path.of(rutaArrel);
		TipusExpedientProjecte tipus = new TipusExpedientProjecte(codi.trim(), nom.trim());
		try {
			for (Map.Entry<String, String> fitxer : tipus.fitxersProjecte(paquet, versioDisseny, bpmn(tipus)).entrySet()) {
				Path desti = arrel.resolve(fitxer.getKey());
				if (Files.exists(desti)) {
					// No es trepitja res del que ja hi hagi al directori
					continue;
				}
				Files.createDirectories(desti.getParent());
				Files.writeString(desti, fitxer.getValue(), StandardCharsets.UTF_8);
			}
		} catch (IOException ex) {
			throw new ConfigurationException("No s'han pogut crear els fitxers del projecte: " + ex.getMessage());
		}
		VirtualFile arrelVfs = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(arrel);
		if (arrelVfs != null) {
			VfsUtil.markDirtyAndRefresh(false, true, true, arrelVfs);
		}
		ContentEntry contingut = doAddContentEntry(model);
		if (contingut != null) {
			contingut.addSourceFolder(VfsUtilCore.pathToUrl(arrel.resolve("src/main/java").toString()), false);
			contingut.addExcludeFolder(VfsUtilCore.pathToUrl(arrel.resolve("target").toString()));
		}
		Project project = model.getProject();
		Sdk jdk = getModuleJdk() != null ? getModuleJdk() : jdkMesNou();
		ProjectRootManager arrels = ProjectRootManager.getInstance(project);
		if (jdk != null && arrels.getProjectSdk() == null) {
			ApplicationManager.getApplication().runWriteAction(() -> arrels.setProjectSdk(jdk));
		}
		model.inheritSdk();

		StartupManager.getInstance(project).runAfterOpened(() -> ApplicationManager.getApplication().invokeLater(() -> {
			VirtualFile pom = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(arrel.resolve("pom.xml"));
			if (pom != null) {
				MavenProjectsManager.getInstance(project).addManagedFilesOrUnignore(List.of(pom));
			}
			VirtualFile diagrama = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(arrel.resolve(tipus.rutaBpmn()));
			if (diagrama != null) {
				FileEditorManager.getInstance(project).openFile(diagrama, true);
			}
		}, project.getDisposed()));
	}

	/** Primer diagrama: la plantilla de diagrama nou amb el codi com a clau i el nom del tipus com a nom del procés. */
	private static String bpmn(TipusExpedientProjecte tipus) {
		Properties propietats = new Properties();
		propietats.setProperty("PROCESS_ID", FitxersBpmn.idProces(tipus.codi()));
		propietats.setProperty("PROCESS_NAME", StringUtil.escapeXmlEntities(tipus.nom()));
		try {
			return FileTemplateManager.getDefaultInstance()
					.getInternalTemplate(NouFitxerBpmnAction.PLANTILLA)
					.getText(propietats);
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	/** El JDK més nou dels configurats a l'IDE (el pom compila per a Java 11 amb qualsevol JDK 11 o posterior). */
	private static Sdk jdkMesNou() {
		JavaSdk tipusJdk = JavaSdk.getInstance();
		return ProjectJdkTable.getInstance().getSdksOfType(tipusJdk).stream()
				.max(Comparator.comparing(s -> tipusJdk.getVersion(s) != null ? tipusJdk.getVersion(s).ordinal() : -1))
				.orElse(null);
	}

	/** JDK, codi i nom del tipus d'expedient, paquet dels handlers i versió de helium-disseny. */
	private final class PasTipusExpedient extends ModuleWizardStep {

		private final ProjectSdksModel jdks = new ProjectSdksModel();
		private final JdkComboBox camJdk;
		private final JBTextField camCodi = new JBTextField(codi);
		private final JBTextField camNom = new JBTextField(nom);
		private final JBTextField camPaquet = new JBTextField(paquet);
		private final ComboBox<String> camVersio =
				new ComboBox<>(TipusExpedientProjecte.ordenarVersions(TipusExpedientProjecte.VERSIONS_DISSENY)
						.toArray(String[]::new));
		/** Mentre l'usuari no l'escrigui, el paquet segueix el codi. */
		private boolean paquetManual;
		private boolean actualitzantPaquet;
		private JComponent panell;

		PasTipusExpedient(Disposable pare) {
			jdks.reset(null);
			camJdk = new JdkComboBox(null, jdks, tipus -> tipus instanceof JavaSdkType, null, null, null);
			Sdk jdk = getModuleJdk() != null ? getModuleJdk() : jdkMesNou();
			if (jdk != null) {
				camJdk.setSelectedJdk(jdk);
			}
			if (pare != null) {
				Disposer.register(pare, jdks::disposeUIResources);
			}
			camCodi.getEmptyText().setText("p. ex. LIC");
			camNom.getEmptyText().setText("p. ex. Llicències d'obres");
			camPaquet.getEmptyText().setText("p. ex. es.caib.lic");
			camCodi.getDocument().addDocumentListener(new DocumentAdapter() {
				@Override
				protected void textChanged(@NotNull DocumentEvent e) {
					if (!paquetManual) {
						actualitzantPaquet = true;
						camPaquet.setText(TipusExpedientProjecte.paquetPerDefecte(camCodi.getText()));
						actualitzantPaquet = false;
					}
				}
			});
			camPaquet.getDocument().addDocumentListener(new DocumentAdapter() {
				@Override
				protected void textChanged(@NotNull DocumentEvent e) {
					if (!actualitzantPaquet) {
						paquetManual = true;
					}
				}
			});
		}

		@Override
		public JComponent getComponent() {
			if (panell == null) {
				camVersio.setSelectedItem(versioDisseny);
				for (JComponent camp : List.of(camJdk, camCodi, camNom, camPaquet, camVersio)) {
					// Que els camps es puguin estrènyer amb l'assistent: si no, queden tallats per la dreta
					camp.setMinimumSize(JBUI.size(80, camp.getPreferredSize().height));
				}
				for (JBTextField camp : List.of(camCodi, camNom, camPaquet)) {
					camp.setColumns(25);
				}
				JComponent graella = new PanelGridBuilder()
						.resize()
						.add(new ComponentPanelBuilder(camJdk).withLabel("JDK:")
								.withComment("El pom compila per a Java 11, la de Helium, amb qualsevol JDK 11 o posterior."))
						.add(new ComponentPanelBuilder(camCodi).withLabel("Codi del tipus d'expedient:"))
						.add(new ComponentPanelBuilder(camNom).withLabel("Nom del tipus d'expedient:"))
						.add(new ComponentPanelBuilder(camPaquet).withLabel("Paquet dels handlers:")
								.withComment("No pot ser es.caib.helium."))
						.add(new ComponentPanelBuilder(camVersio).withLabel("Versió de helium-disseny:")
								.withComment("Del repositori Maven de GovernIB o del local (~/.m2)."))
						.createPanel();
				JPanel contenidor = new JPanel(new BorderLayout());
				contenidor.setBorder(JBUI.Borders.empty(16, 20));
				contenidor.add(graella, BorderLayout.NORTH);
				panell = contenidor;
			}
			return panell;
		}

		@Override
		public JComponent getPreferredFocusedComponent() {
			return camCodi;
		}

		@Override
		public boolean validate() throws ConfigurationException {
			for (String error : new String[] {
					TipusExpedientProjecte.validarCodi(camCodi.getText()),
					TipusExpedientProjecte.validarNom(camNom.getText()),
					TipusExpedientProjecte.validarPaquet(camPaquet.getText()),
					TipusExpedientProjecte.validarVersio((String) camVersio.getSelectedItem())}) {
				if (error != null) {
					throw new ConfigurationException(error, "Tipus d'expedient de Helium");
				}
			}
			return true;
		}

		@Override
		public void updateDataModel() {
			codi = camCodi.getText().trim();
			nom = camNom.getText().trim();
			paquet = camPaquet.getText().trim();
			versioDisseny = ((String) camVersio.getSelectedItem()).trim();
			Sdk jdk = camJdk.getSelectedJdk();
			if (jdks.isModified()) {
				// Un JDK afegit o descarregat des del desplegable: es desa a l'IDE
				try {
					jdks.apply();
				} catch (ConfigurationException ex) {
					LOG.warn("No s'han pogut desar els JDK de l'IDE", ex);
				}
			}
			setModuleJdk(jdk != null ? ProjectJdkTable.getInstance().findJdk(jdk.getName()) : null);
		}

	}

}
