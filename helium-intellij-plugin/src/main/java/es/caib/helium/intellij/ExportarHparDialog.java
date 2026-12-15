package es.caib.helium.intellij;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

import org.jetbrains.annotations.Nullable;

import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.ComboBox;
import com.intellij.openapi.ui.DialogWrapper;
import com.intellij.openapi.ui.ValidationInfo;
import com.intellij.ui.CheckBoxList;
import com.intellij.ui.components.JBCheckBox;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBRadioButton;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.components.JBTextField;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;

import es.caib.helium.intellij.ExportarHparAction.Bpmn;
import es.caib.helium.intellij.PaquetHpar.Assignacio;
import es.caib.helium.intellij.PaquetHpar.Contingut;
import es.caib.helium.intellij.PaquetHpar.Nivell;

/**
 * Opcions de l'exportació a un paquet de Helium ({@code .hpar}): què s'exporta, quines definicions de procés, el tipus
 * d'expedient de destinació i on va cada handler (amb la definició de procés o al tipus d'expedient).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class ExportarHparDialog extends DialogWrapper {

	/** Posició del divisor entre les opcions i la taula (es recorda entre exportacions). */
	private static final String PROP_DIVISIO = "helium.hpar.divisio";
	private static final String TEXT_TIPUS = "Tots els handlers es desaran al tipus d'expedient: els comparteixen "
			+ "totes les definicions de procés i les seves versions.";
	private static final String TEXT_DEFINICIO = "Cada handler es desa amb les definicions de procés marcades a la "
			+ "taula, o al tipus d'expedient. Sense cap casella marcada no s'inclou al paquet.";
	private static final String TEXT_HANDLERS_TIPUS = "Els handlers marcats es desaran al tipus d'expedient en importar "
			+ "el paquet: els comparteixen totes les definicions de procés.";
	private static final String TEXT_HANDLERS_DEFINICIO = "Els handlers marcats es desaran a la definició de procés en "
			+ "importar el paquet (carpeta processos/<codi>/; es versionen amb ella).";
	/** Ordre alfabètic de les llistes: sense distingir majúscules, amb els accents del català. */
	static final Comparator<String> ORDRE_ALFABETIC = ordreAlfabetic();
	private static final String CARTA_PROCESSOS = "processos";
	private static final String CARTA_HANDLERS = "handlers";

	private final JBRadioButton definicio = new JBRadioButton(Contingut.DEFINICIO.descripcio());
	private final JBRadioButton tipus = new JBRadioButton(Contingut.TIPUS_EXPEDIENT.descripcio());
	private final JBRadioButton handlers = new JBRadioButton(Contingut.HANDLERS.descripcio());
	private final CheckBoxList<Bpmn> processos = new CheckBoxList<>();
	private final JBTextField codiTipus = new JBTextField();
	private final JBCheckBox handlersAmbDefinicio = new JBCheckBox(
			"Desar els handlers de cada definició de procés amb la definició (es versionen amb ella)");
	private final JBLabel explicacio = new JBLabel();
	/** "Només handlers": a quin nivell es desen i quins s'exporten. */
	private final JBRadioButton nivellTipus = new JBRadioButton("Tipus d'expedient");
	private final JBRadioButton nivellDefinicio = new JBRadioButton("Definició de procés");
	private final ComboBox<String> definicioHandlers = new ComboBox<>();
	private final CheckBoxList<String> llistaHandlers = new CheckBoxList<>();
	/** La llista de definicions o, en "només handlers", la de handlers. */
	private final JPanel cartes = new JPanel(new CardLayout());
	private final ModelAssignacio model = new ModelAssignacio();
	private final JBTable taula = new JBTable(model);
	private final JPanel panellTaula = new JPanel(new BorderLayout(0, JBUI.scale(4)));
	/** Contingut del diàleg: la part de dalt sola o, amb la taula, el divisor entre totes dues. */
	private final JPanel centre = new JPanel(new BorderLayout());
	/** Divisor entre les opcions i la taula: en fer el diàleg més alt, l'espai nou va a la taula. */
	private final JSplitPane divisio = new JSplitPane(JSplitPane.VERTICAL_SPLIT, true);
	private JComponent superior;
	private boolean taulaVisible;
	private final List<String> handlersProjecte;
	/** El tipus del projecte (helium-tipus.json), si n'hi ha. */
	private final TipusExpedientProjecte tipusProjecte;
	private final Set<String> classesProjecte;
	private boolean inicialitzat;

	/**
	 * @param handlersProjecte handlers propis del projecte (noms binaris).
	 * @param classesProjecte  classes referenciades pels BPMN que són del projecte (handlers o listeners).
	 */
	ExportarHparDialog(
			Project project,
			List<Bpmn> bpmns,
			List<String> handlersProjecte,
			Set<String> classesProjecte,
			Contingut contingut,
			Collection<Bpmn> marcats,
			String codiTipusInicial,
			TipusExpedientProjecte tipusProjecte,
			boolean ambDefinicio) {
		super(project);
		this.tipusProjecte = tipusProjecte;
		this.handlersProjecte = handlersProjecte;
		this.classesProjecte = classesProjecte;
		setTitle("Exportar a Helium (.hpar)");
		setOKButtonText("Exportar...");
		for (Bpmn bpmn : bpmns.stream().sorted(Comparator.comparing(Bpmn::etiqueta, ORDRE_ALFABETIC)).toList()) {
			processos.addItem(bpmn, bpmn.etiqueta(), marcats.contains(bpmn));
		}
		processos.setCheckBoxListListener((index, marcat) -> {
			if (marcat && definicio.isSelected()) {
				desmarcarExcepte(processos.getItemAt(index));
			}
			recalcularAssignacio();
		});
		ButtonGroup grup = new ButtonGroup();
		for (JBRadioButton boto : List.of(definicio, tipus, handlers)) {
			grup.add(boto);
			boto.addActionListener(e -> actualitzar());
		}
		(switch (contingut) {
			case DEFINICIO -> definicio;
			case TIPUS_EXPEDIENT -> tipus;
			case HANDLERS -> handlers;
		}).setSelected(true);
		codiTipus.setText(codiTipusInicial);
		codiTipus.getEmptyText().setText("Opcional, p. ex. LIC");
		ButtonGroup grupNivell = new ButtonGroup();
		for (JBRadioButton boto : List.of(nivellTipus, nivellDefinicio)) {
			grupNivell.add(boto);
			boto.addActionListener(e -> actualitzar());
		}
		nivellTipus.setSelected(true);
		definicioHandlers.setEditable(true);
		bpmns.stream().map(b -> b.proces().clau()).distinct().sorted(ORDRE_ALFABETIC)
				.forEach(definicioHandlers::addItem);
		definicioHandlers.setSelectedItem(marcats.stream().findFirst().map(b -> b.proces().clau()).orElse(""));
		for (String handler : handlersProjecte.stream().sorted(ORDRE_ALFABETIC).toList()) {
			if (!PaquetHpar.esDeHelium(handler)) {
				llistaHandlers.addItem(handler, handler, true);
			}
		}
		handlersAmbDefinicio.setSelected(ambDefinicio);
		handlersAmbDefinicio.addActionListener(e -> actualitzar());
		explicacio.setForeground(UIUtil.getContextHelpForeground());
		explicacio.setAllowAutoWrapping(true);
		taula.setShowGrid(false);
		taula.getTableHeader().setReorderingAllowed(false);
		taula.setStriped(true);
		JBScrollPane scrollTaula = new JBScrollPane(taula);
		scrollTaula.setPreferredSize(JBUI.size(600, 200));
		scrollTaula.setMinimumSize(JBUI.size(200, 70));
		panellTaula.setBorder(JBUI.Borders.emptyTop(6));
		panellTaula.add(new JBLabel("On es desa cada handler:"), BorderLayout.NORTH);
		panellTaula.add(scrollTaula, BorderLayout.CENTER);
		divisio.setResizeWeight(0);
		divisio.setBorder(JBUI.Borders.empty());
		divisio.setDividerSize(JBUI.scale(7));
		actualitzar();
		init();
		inicialitzat = true;
	}

	@Override
	protected @Nullable JComponent createCenterPanel() {
		JPanel contingut = new JPanel();
		contingut.setLayout(new BoxLayout(contingut, BoxLayout.Y_AXIS));
		for (JBRadioButton boto : List.of(definicio, tipus, handlers)) {
			boto.setAlignmentX(0);
			contingut.add(boto);
		}
		JBScrollPane llista = new JBScrollPane(processos);
		llista.setPreferredSize(JBUI.size(600, 130));
		llista.setMinimumSize(JBUI.size(200, 60));
		JPanel cartaProcessos = new JPanel(new BorderLayout(0, JBUI.scale(4)));
		cartaProcessos.add(new JBLabel("Definicions de procés:"), BorderLayout.NORTH);
		cartaProcessos.add(llista, BorderLayout.CENTER);

		JPanel nivell = new JPanel();
		nivell.setLayout(new BoxLayout(nivell, BoxLayout.Y_AXIS));
		nivellTipus.setAlignmentX(0);
		nivellDefinicio.setAlignmentX(0);
		nivell.add(nivellTipus);
		nivell.add(nivellDefinicio);
		JBScrollPane scrollHandlers = new JBScrollPane(llistaHandlers);
		scrollHandlers.setPreferredSize(JBUI.size(600, 130));
		scrollHandlers.setMinimumSize(JBUI.size(200, 60));
		JPanel cartaHandlers = new JPanel(new BorderLayout(0, JBUI.scale(4)));
		cartaHandlers.add(FormBuilder.createFormBuilder()
				.addLabeledComponent("Es desen a:", nivell, true)
				.addLabeledComponent("Codi de la definició:", definicioHandlers)
				.addComponent(new JBLabel("Handlers que s'exporten:"))
				.getPanel(), BorderLayout.NORTH);
		cartaHandlers.add(scrollHandlers, BorderLayout.CENTER);
		cartes.add(cartaProcessos, CARTA_PROCESSOS);
		cartes.add(cartaHandlers, CARTA_HANDLERS);
		mostrarCarta();
		String textTipus = "Només informatiu: el paquet s'importa des del tipus d'expedient de Helium.";
		if (tipusProjecte != null) {
			textTipus = "Del projecte (" + TipusExpedientProjecte.FITXER + ")"
					+ (tipusProjecte.nom() != null ? ": " + tipusProjecte.nom() : "") + ". " + textTipus;
		}
		JBLabel infoTipus = new JBLabel(textTipus);
		infoTipus.setAllowAutoWrapping(true);
		infoTipus.setForeground(UIUtil.getContextHelpForeground());

		// La llista de definicions només creix quan no hi ha la taula (la part de dalt ocupa tot el diàleg)
		JPanel dalt = new JPanel(new BorderLayout(0, JBUI.scale(4)));
		dalt.add(FormBuilder.createFormBuilder()
				.addLabeledComponent("Contingut:", contingut, true)
				.getPanel(), BorderLayout.NORTH);
		dalt.add(cartes, BorderLayout.CENTER);
		dalt.add(FormBuilder.createFormBuilder()
				.addLabeledComponent("Codi del tipus d'expedient:", codiTipus)
				.addComponentToRightColumn(infoTipus)
				.addComponent(handlersAmbDefinicio, JBUI.scale(8))
				.addComponent(explicacio)
				.getPanel(), BorderLayout.SOUTH);
		superior = dalt;
		mostrarTaula(taulaVisible);
		int posicio = PropertiesComponent.getInstance().getInt(PROP_DIVISIO, -1);
		if (posicio > 0) {
			SwingUtilities.invokeLater(() -> divisio.setDividerLocation(posicio));
		}
		return centre;
	}

	@Override
	protected @Nullable String getDimensionServiceKey() {
		return "HeliumBpmn.ExportarHpar";
	}

	@Override
	protected void dispose() {
		if (taulaVisible) {
			PropertiesComponent.getInstance().setValue(PROP_DIVISIO, divisio.getDividerLocation(), -1);
		}
		super.dispose();
	}

	/** Posa la taula sota el divisor o la treu (la part de dalt ocupa llavors tot l'espai). */
	private void mostrarTaula(boolean visible) {
		centre.removeAll();
		if (visible) {
			divisio.setTopComponent(superior);
			divisio.setBottomComponent(panellTaula);
			centre.add(divisio, BorderLayout.CENTER);
		} else {
			divisio.setTopComponent(null);
			divisio.setBottomComponent(null);
			centre.add(superior, BorderLayout.CENTER);
		}
		centre.revalidate();
		centre.repaint();
	}

	private static Comparator<String> ordreAlfabetic() {
		Collator collator = Collator.getInstance(Locale.forLanguageTag("ca"));
		collator.setStrength(Collator.SECONDARY);
		return Comparator.<String, String>comparing(t -> t, collator::compare).thenComparing(Comparator.naturalOrder());
	}

	private void mostrarCarta() {
		((CardLayout) cartes.getLayout()).show(cartes, handlers.isSelected() ? CARTA_HANDLERS : CARTA_PROCESSOS);
	}

	@Override
	public JComponent getPreferredFocusedComponent() {
		return handlers.isSelected() ? llistaHandlers : processos;
	}

	@Override
	protected @Nullable ValidationInfo doValidate() {
		int marcats = seleccionats().size();
		if (definicio.isSelected() && marcats != 1) {
			return new ValidationInfo("Marca la definició de procés que vols exportar", processos);
		}
		if (tipus.isSelected() && marcats == 0) {
			return new ValidationInfo("Marca com a mínim una definició de procés", processos);
		}
		Map<String, Bpmn> perClau = new HashMap<>();
		for (Bpmn bpmn : seleccionats()) {
			Bpmn altre = perClau.put(bpmn.proces().clau(), bpmn);
			if (altre != null) {
				return new ValidationInfo("Els fitxers " + altre.ruta() + " i " + bpmn.ruta()
						+ " tenen la mateixa clau de procés (" + bpmn.proces().clau() + "): marca'n només un", processos);
			}
		}
		if (handlers.isSelected() && llistaHandlers.getItemsCount() == 0) {
			return new ValidationInfo("El projecte no té cap handler propi (classes que implementin HeliumBpmnHandler). "
					+ "Comprova que el mòdul dels handlers té helium-disseny com a dependència i que està importat");
		}
		if (handlers.isSelected() && handlersSeleccionats().isEmpty()) {
			return new ValidationInfo("Marca com a mínim un handler", llistaHandlers);
		}
		if (handlers.isSelected() && nivellDefinicio.isSelected() && definicioHandlers() == null) {
			return new ValidationInfo("Indica el codi de la definició de procés", definicioHandlers);
		}
		return null;
	}

	Contingut contingut() {
		if (definicio.isSelected()) {
			return Contingut.DEFINICIO;
		}
		return tipus.isSelected() ? Contingut.TIPUS_EXPEDIENT : Contingut.HANDLERS;
	}

	List<Bpmn> seleccionats() {
		return handlers.isSelected() ? List.of() : processos.getCheckedItems();
	}

	String codiTipus() {
		return codiTipus.getText().trim();
	}

	/** En "només handlers": els handlers marcats. */
	List<String> handlersSeleccionats() {
		return llistaHandlers.getCheckedItems();
	}

	/** En "només handlers": a quin nivell es desen. */
	Nivell nivellHandlers() {
		return nivellDefinicio.isSelected() ? Nivell.DEFINICIO : Nivell.TIPUS_EXPEDIENT;
	}

	/** En "només handlers" a nivell de definició: el codi indicat (null si no n'hi ha). */
	String definicioHandlers() {
		Object clau = definicioHandlers.isEditable()
				? definicioHandlers.getEditor().getItem()
				: definicioHandlers.getSelectedItem();
		String text = clau != null ? clau.toString().trim() : "";
		return nivellDefinicio.isSelected() && !text.isEmpty() ? text : null;
	}

	boolean handlersAmbDefinicio() {
		return handlersAmbDefinicio.isSelected();
	}

	/** On va cada handler: la de la taula si l'opció està marcada; si no, null (tots al tipus d'expedient). */
	Assignacio assignacio() {
		return mostrarTaula() ? model.assignacio() : null;
	}

	private boolean mostrarTaula() {
		return !handlers.isSelected() && handlersAmbDefinicio.isSelected();
	}

	private void actualitzar() {
		boolean ambProcessos = !handlers.isSelected();
		handlersAmbDefinicio.setVisible(ambProcessos);
		definicioHandlers.setEnabled(nivellDefinicio.isSelected());
		mostrarCarta();
		if (definicio.isSelected()) {
			List<Bpmn> marcats = processos.getCheckedItems();
			if (marcats.size() > 1) {
				desmarcarExcepte(marcats.get(0));
			}
		}
		explicacio.setText(!ambProcessos
				? nivellDefinicio.isSelected() ? TEXT_HANDLERS_DEFINICIO : TEXT_HANDLERS_TIPUS
				: handlersAmbDefinicio.isSelected() ? TEXT_DEFINICIO : TEXT_TIPUS);
		recalcularAssignacio();
		boolean visible = mostrarTaula();
		if (taulaVisible != visible) {
			taulaVisible = visible;
			if (superior != null) {
				mostrarTaula(visible);
			}
			if (inicialitzat) {
				pack();
			}
		}
	}

	/** Torna a proposar on va cada handler (quan canvien el contingut o les definicions marcades). */
	private void recalcularAssignacio() {
		List<PaquetHpar.Proces> marcats = seleccionats().stream().map(Bpmn::perPaquet).toList();
		model.carregar(
				marcats.stream().map(PaquetHpar.Proces::clau).toList(),
				PaquetHpar.assignacioPerDefecte(contingut(), marcats, handlersProjecte, true, classesProjecte::contains),
				files(marcats));
		// La columna del handler, més ampla que les de les caselles
		for (int i = 0; i < taula.getColumnCount(); i++) {
			taula.getColumnModel().getColumn(i).setPreferredWidth(JBUI.scale(i == 0 ? 320 : 110));
		}
	}

	/** Files de la taula: els handlers del projecte i les classes del projecte que fan servir els BPMN marcats. */
	private List<String> files(List<PaquetHpar.Proces> marcats) {
		Set<String> files = new TreeSet<>(ORDRE_ALFABETIC);
		handlersProjecte.stream().filter(h -> !PaquetHpar.esDeHelium(h)).forEach(files::add);
		for (PaquetHpar.Proces proces : marcats) {
			proces.classes().stream()
					.filter(c -> !PaquetHpar.esDeHelium(c) && classesProjecte.contains(c))
					.forEach(files::add);
		}
		return new ArrayList<>(files);
	}

	private void desmarcarExcepte(Bpmn conservar) {
		for (Bpmn bpmn : processos.getCheckedItems()) {
			if (bpmn != conservar) {
				processos.setItemSelected(bpmn, false);
			}
		}
		processos.repaint();
	}

	/**
	 * Taula handler × destinació: una columna per al tipus d'expedient i una per cada definició de procés marcada. El
	 * tipus d'expedient i les definicions s'exclouen: marcar-ne un desmarca l'altre.
	 */
	static final class ModelAssignacio extends AbstractTableModel {

		private List<String> claus = List.of();
		private List<String> classes = List.of();
		private final Map<String, Set<String>> definicions = new TreeMap<>();
		private final Set<String> tipus = new TreeSet<>();

		void carregar(List<String> claus, Assignacio assignacio, List<String> classes) {
			this.claus = List.copyOf(claus);
			this.classes = List.copyOf(classes);
			definicions.clear();
			assignacio.definicions().forEach((classe, desti) -> definicions.put(classe, new TreeSet<>(desti)));
			tipus.clear();
			tipus.addAll(assignacio.tipus());
			fireTableStructureChanged();
		}

		Assignacio assignacio() {
			return new Assignacio(definicions, tipus);
		}

		@Override
		public int getRowCount() {
			return classes.size();
		}

		@Override
		public int getColumnCount() {
			return 2 + claus.size();
		}

		@Override
		public String getColumnName(int columna) {
			return switch (columna) {
				case 0 -> "Handler";
				case 1 -> "Tipus d'expedient";
				default -> claus.get(columna - 2);
			};
		}

		@Override
		public Class<?> getColumnClass(int columna) {
			return columna == 0 ? String.class : Boolean.class;
		}

		@Override
		public boolean isCellEditable(int fila, int columna) {
			return columna > 0;
		}

		@Override
		public Object getValueAt(int fila, int columna) {
			String classe = classes.get(fila);
			return switch (columna) {
				case 0 -> classe;
				case 1 -> tipus.contains(classe);
				default -> definicions.getOrDefault(classe, Set.of()).contains(claus.get(columna - 2));
			};
		}

		@Override
		public void setValueAt(Object valor, int fila, int columna) {
			String classe = classes.get(fila);
			boolean marcat = Boolean.TRUE.equals(valor);
			if (columna == 1) {
				if (marcat) {
					tipus.add(classe);
					definicions.remove(classe);
				} else {
					tipus.remove(classe);
				}
			} else if (columna > 1) {
				Set<String> desti = definicions.computeIfAbsent(classe, c -> new TreeSet<>());
				if (marcat) {
					desti.add(claus.get(columna - 2));
					tipus.remove(classe);
				} else {
					desti.remove(claus.get(columna - 2));
				}
			}
			fireTableRowsUpdated(fila, fila);
		}

	}

}
