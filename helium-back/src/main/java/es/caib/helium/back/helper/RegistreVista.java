package es.caib.helium.back.helper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.utils.ResumCanvis;

/**
 * Organitza les operacions del registre d'un expedient per mostrar-les a la pestanya Registre: en una sola taula o en
 * una per procés, i amb totes les operacions (detallat) o agrupant-les en una fila per tasca (per tasques), per usuari
 * (per usuaris) o, en els expedients per estats, per cada estada de l'expedient en un estat (per estats).
 *
 * Les operacions arriben de la més recent a la més antiga i es manté aquest ordre: una tasca ocupa la posició de la
 * seva operació més recent. {@link #ordenar} les gira després si es volen de la més antiga a la més recent (per
 * defecte a la pantalla).
 */
public class RegistreVista {

	public enum Vista { PROCESSOS, UNICA }
	public enum Agrupacio { DETALL, TASQUES, USUARIS, ESTATS }

	private static final String ESTAT_CANVIAR = "EXPEDIENT_ESTAT_CANVIAR";
	private static final String RETROCEDIR = "EXPEDIENT_RETROCEDIR";
	private static final String REFER = "EXPEDIENT_REFER";
	private static final String CAMP_ESTAT = "estat";
	private static final String RETROCEDIT = "RETROCEDIT";

	private RegistreVista() {}

	/** Ordre de les files per data (columna Data de les pestanyes Registre i Estats). */
	public enum Ordre { ASC, DESC }

	/**
	 * Ordena per data les files de les taules que retorna {@link #agrupar} (que van de la més recent a la més antiga)
	 * i les operacions de cada fila desplegable. Les accions incloses en una operació conserven el seu ordre.
	 */
	public static List<Grup> ordenar(List<Grup> grups, Ordre ordre) {
		for (Grup grup : grups) {
			ordenarFiles(grup.files, ordre);
		}
		return grups;
	}

	/** Com {@link #ordenar}, per a una llista de files de la més recent a la més antiga (p. ex. {@link #perEstats}). */
	public static List<Fila> ordenarFiles(List<Fila> files, Ordre ordre) {
		if (ordre == Ordre.ASC) {
			Collections.reverse(files);
			for (Fila fila : files) {
				if (fila.tasca != null) {
					Collections.reverse(fila.tasca.operacions);
				}
			}
		}
		return files;
	}

	/**
	 * @param operacions operacions arrel (amb les niades a {@code fills}), de la més recent a la més antiga.
	 * Les files resultants també van de la més recent a la més antiga: vegeu {@link #ordenar}.
	 * @param arbre instàncies de procés de l'expedient (la principal primer); pot ser buit (expedients per estats).
	 * @param processInstancePrincipalId instància de procés principal de l'expedient.
	 */
	public static List<Grup> agrupar(
			List<AuditoriaAccioDto> operacions,
			List<InstanciaProcesDto> arbre,
			String processInstancePrincipalId,
			Vista vista,
			Agrupacio agrupacio) {
		Map<String, Grup> grups = new LinkedHashMap<String, Grup>();
		Grup unic = new Grup(null, null, true);
		if (agrupacio == Agrupacio.ESTATS) {
			// Els expedients per estats no tenen processos: una sola taula
			unic.files.addAll(perEstats(operacions));
			List<Grup> resposta = new ArrayList<Grup>();
			resposta.add(unic);
			return resposta;
		}
		if (vista == Vista.PROCESSOS && arbre != null) {
			for (InstanciaProcesDto proces : arbre) {
				boolean principal = proces.getId().equals(processInstancePrincipalId);
				grups.put(proces.getId(), new Grup(proces.getId(), principal ? null : proces.getTitol(), principal));
			}
		}
		Map<String, Tasca> tasques = new LinkedHashMap<String, Tasca>();
		for (AuditoriaAccioDto operacio : operacions) {
			Grup grup = vista == Vista.PROCESSOS && !grups.isEmpty()
					? grupPer(grups, operacio.getProcessInstanceId(), processInstancePrincipalId)
					: unic;
			String clau;
			if (agrupacio == Agrupacio.TASQUES) {
				clau = tascaId(operacio);
			} else if (agrupacio == Agrupacio.USUARIS) {
				clau = operacio.getUsuari() != null ? "u:" + operacio.getUsuari() : null;
			} else {
				clau = null;
			}
			if (clau == null) {
				grup.files.add(new Fila(operacio, null));
				continue;
			}
			// Per usuaris, una fila per usuari a cada taula (procés)
			String clauGrup = agrupacio == Agrupacio.USUARIS ? grup.processInstanceId + "|" + clau : clau;
			Tasca tasca = tasques.get(clauGrup);
			if (tasca == null) {
				tasca = new Tasca(agrupacio == Agrupacio.USUARIS ? clau.substring(2) : clau);
				tasca.perUsuari = agrupacio == Agrupacio.USUARIS;
				tasques.put(clauGrup, tasca);
				grup.files.add(new Fila(null, tasca));
			}
			tasca.afegir(operacio);
		}
		if (vista != Vista.PROCESSOS || grups.isEmpty()) {
			List<Grup> resposta = new ArrayList<Grup>();
			resposta.add(unic);
			return resposta;
		}
		return new ArrayList<Grup>(grups.values());
	}

	/**
	 * Vista per estats: una fila per cada estada de l'expedient en un estat, amb les operacions fetes mentre hi era.
	 * Es recorren les operacions de la més antiga a la més recent. Comença una estada nova:
	 * <ul>
	 * <li>una operació correcta que canvia d'estat ({@code EXPEDIENT_ESTAT_CANVIAR}, a l'arrel o inclosa, p. ex. el
	 * canvi a l'estat inicial dins {@code EXPEDIENT_INICIAR}): l'estat és el seu paràmetre (nom de l'estat nou);</li>
	 * <li>un desfer o refer que ha restaurat el camp {@code estat}: l'expedient torna a l'estat que tenia abans de
	 * l'operació desfeta (o del retrocés que es refà).</li>
	 * </ul>
	 * L'operació que canvia d'estat va a l'estada nova. Les operacions anteriors al primer canvi d'estat queden en
	 * una estada sense estat. Amb un filtre actiu, les estades es calculen amb les operacions filtrades.
	 */
	public static List<Fila> perEstats(List<AuditoriaAccioDto> operacions) {
		List<Tasca> estades = new ArrayList<Tasca>();
		Map<Long, String> estatAbans = new java.util.HashMap<Long, String>();
		String estatActual = null;
		Tasca estada = null;
		for (int i = operacions.size() - 1; i >= 0; i--) {
			AuditoriaAccioDto operacio = operacions.get(i);
			estatAbans.put(operacio.getId(), estatActual);
			boolean canvia = false;
			String estatNou = null;
			if (!operacio.isResultatError()) {
				AuditoriaAccioDto canvi = canviEstat(operacio);
				if (canvi != null) {
					canvia = true;
					estatNou = canvi.getAccioParams();
				} else if ((RETROCEDIR.equals(operacio.getAccioTipus()) || REFER.equals(operacio.getAccioTipus()))
						&& restauraEstat(operacio)) {
					canvia = true;
					estatNou = estatAbans.get(id(operacio.getAccioParams()));
				}
			}
			if (estada == null || canvia) {
				estada = new Tasca("e" + estades.size());
				estada.perEstat = true;
				estada.nom = estatNou;
				estada.obertura = canvia ? operacio : null;
				estades.add(estada);
				estatActual = estatNou;
			}
			// Les operacions de cada estada, de la més recent a la més antiga
			estada.operacions.add(0, operacio);
			estada.acumular(operacio);
		}
		if (!estades.isEmpty()) {
			estades.get(estades.size() - 1).actual = true;
		}
		List<Fila> files = new ArrayList<Fila>();
		for (int i = estades.size() - 1; i >= 0; i--) {
			files.add(new Fila(null, estades.get(i)));
		}
		return files;
	}

	/** Canvi d'estat correcte d'una operació: ella mateixa o la darrera acció inclosa que en sigui un. */
	private static AuditoriaAccioDto canviEstat(AuditoriaAccioDto operacio) {
		if (ESTAT_CANVIAR.equals(operacio.getAccioTipus())) {
			return operacio;
		}
		AuditoriaAccioDto canvi = null;
		for (AuditoriaAccioDto fill : operacio.getFills()) {
			if (ESTAT_CANVIAR.equals(fill.getAccioTipus()) && !fill.isResultatError()) {
				canvi = fill;
			}
		}
		return canvi;
	}

	private static boolean restauraEstat(AuditoriaAccioDto operacio) {
		for (ResumCanvis.Element element : ResumCanvis.llegir(operacio.getResumCanvis())) {
			if (element.getSeccio() == ResumCanvis.Seccio.EXPEDIENT && CAMP_ESTAT.equals(element.getCodi())) {
				return true;
			}
		}
		return false;
	}

	private static Long id(String text) {
		try {
			return text != null ? Long.valueOf(text.trim()) : null;
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	/** Grup de la instància de procés; si ja no és a l'arbre (subprocés esborrat), en crea un al final. */
	private static Grup grupPer(Map<String, Grup> grups, String processInstanceId, String principalId) {
		if (processInstanceId == null) {
			Grup principal = principalId != null ? grups.get(principalId) : null;
			return principal != null ? principal : grups.values().iterator().next();
		}
		Grup grup = grups.get(processInstanceId);
		if (grup == null) {
			grup = new Grup(processInstanceId, processInstanceId, false);
			grup.desconegut = true;
			grups.put(processInstanceId, grup);
		}
		return grup;
	}

	/** Tasca d'una operació: la de l'operació mateixa o, si no, la primera acció niada que en tingui. */
	static String tascaId(AuditoriaAccioDto operacio) {
		if (operacio.isTargetTasca() && operacio.getTargetId() != null) {
			return operacio.getTargetId();
		}
		for (AuditoriaAccioDto fill : operacio.getFills()) {
			if (fill.isTargetTasca() && fill.getTargetId() != null) {
				return fill.getTargetId();
			}
		}
		return null;
	}

	private static boolean esCompletar(AuditoriaAccioDto log) {
		if ("TASCA_COMPLETAR".equals(log.getAccioTipus())) {
			return true;
		}
		for (AuditoriaAccioDto fill : log.getFills()) {
			if ("TASCA_COMPLETAR".equals(fill.getAccioTipus())) {
				return true;
			}
		}
		return false;
	}

	/** Taula de la pestanya: una per procés o una de sola. */
	public static class Grup {
		private final String processInstanceId;
		private final String titol;
		private final boolean principal;
		private boolean desconegut;
		private final List<Fila> files = new ArrayList<Fila>();

		Grup(String processInstanceId, String titol, boolean principal) {
			this.processInstanceId = processInstanceId;
			this.titol = titol;
			this.principal = principal;
		}
		public String getProcessInstanceId() { return processInstanceId; }
		public String getTitol() { return titol; }
		public boolean isPrincipal() { return principal; }
		/** La instància de procés ja no existeix (p. ex. un subprocés eliminat en retrocedir). */
		public boolean isDesconegut() { return desconegut; }
		public List<Fila> getFiles() { return files; }
	}

	/** Fila de primer nivell: una operació o una tasca (vista per tasques). */
	public static class Fila {
		private final AuditoriaAccioDto operacio;
		private final Tasca tasca;
		private Passa passa;

		Fila(AuditoriaAccioDto operacio, Tasca tasca) {
			this.operacio = operacio;
			this.tasca = tasca;
		}
		public AuditoriaAccioDto getOperacio() { return operacio; }
		public Tasca getTasca() { return tasca; }
		public boolean isEsTasca() { return tasca != null; }
		/** Passa del plafó gràfic d'aquesta fila (null a la vista per usuaris). */
		public Passa getPassa() {
			if (passa == null) {
				passa = tasca != null ? Passa.de(tasca) : Passa.de(operacio);
			}
			return passa;
		}
	}

	/**
	 * Node del plafó gràfic de la pestanya Registre (i de la pestanya Estats): les passes que ha seguit l'expedient,
	 * alineades amb les files. En passar per sobre d'una icona de retrocés, el navegador en calcula l'efecte amb
	 * {@link #getOps()} (operacions que representa) i {@link #getObertura()} (operació que la crea, si n'hi ha: el
	 * canvi d'estat que obre una estada, o l'operació mateixa a la vista detallada).
	 */
	public static class Passa {
		public enum Tipus { INICI, TASCA, ESTAT, FI, RETROCES, OPERACIO }

		private final Tipus tipus;
		private final String etiqueta;
		private final Long obertura;
		private final String ops;
		private final boolean actual;
		private final boolean retrocedida;
		private final boolean error;

		Passa(Tipus tipus, String etiqueta, Long obertura, String ops, boolean actual, boolean retrocedida, boolean error) {
			this.tipus = tipus;
			this.etiqueta = etiqueta;
			this.obertura = obertura;
			this.ops = ops;
			this.actual = actual;
			this.retrocedida = retrocedida;
			this.error = error;
		}

		static Passa de(Tasca tasca) {
			if (tasca.perUsuari) {
				return null;
			}
			StringBuilder ops = new StringBuilder();
			for (AuditoriaAccioDto operacio : tasca.operacions) {
				if (ops.length() > 0) {
					ops.append(',');
				}
				ops.append(operacio.getId());
			}
			if (tasca.perEstat) {
				// Una estada desapareix quan es desfà el canvi d'estat que la va obrir, encara que en quedin operacions
				boolean retrocedida = tasca.obertura != null
						? RETROCEDIT.equals(tasca.obertura.getRetrocesEstat())
						: tasca.retrocedida;
				return new Passa(
						Tipus.ESTAT,
						tasca.nom,
						tasca.obertura != null ? tasca.obertura.getId() : null,
						ops.toString(),
						tasca.actual && !retrocedida,
						retrocedida,
						// Un intent fallit dins l'estada (p. ex. un canvi d'estat rebutjat) no fa fallida la passa
						tasca.obertura != null && tasca.obertura.isResultatError());
			}
			return new Passa(
					Tipus.TASCA,
					tasca.getNom(),
					null,
					ops.toString(),
					!tasca.isCompletada() && !tasca.retrocedida,
					tasca.retrocedida,
					false);
		}

		static Passa de(AuditoriaAccioDto operacio) {
			Tipus tipus;
			String etiqueta = null;
			String accio = operacio.getAccioTipus();
			AuditoriaAccioDto canvi = canviEstat(operacio);
			if ("EXPEDIENT_INICIAR".equals(accio)) {
				// L'estat inicial (expedients per estats) o la tasca inicial que s'ha completat en iniciar
				tipus = Tipus.INICI;
				etiqueta = canvi != null ? canvi.getAccioParams() : operacio.getTascaInicial();
			} else if (canvi != null && !operacio.isResultatError()) {
				tipus = Tipus.ESTAT;
				etiqueta = canvi.getAccioParams();
			} else if (esCompletar(operacio)) {
				tipus = Tipus.TASCA;
				etiqueta = nomTascaCompletada(operacio);
			} else if ("EXPEDIENT_FINALITZAR".equals(accio)) {
				tipus = Tipus.FI;
			} else if (RETROCEDIR.equals(accio) || REFER.equals(accio) || "EXPEDIENT_RETROCEDIR_TASQUES".equals(accio)
					|| "EXPEDIENT_RETROCEDIR_FLUX".equals(accio)) {
				tipus = Tipus.RETROCES;
			} else {
				tipus = Tipus.OPERACIO;
			}
			return new Passa(
					tipus,
					etiqueta,
					operacio.getId(),
					String.valueOf(operacio.getId()),
					false,
					RETROCEDIT.equals(operacio.getRetrocesEstat()),
					operacio.isResultatError());
		}

		private static String nomTascaCompletada(AuditoriaAccioDto operacio) {
			if ("TASCA_COMPLETAR".equals(operacio.getAccioTipus()) && operacio.getDescripcio() != null) {
				return operacio.getDescripcio();
			}
			for (AuditoriaAccioDto fill : operacio.getFills()) {
				if ("TASCA_COMPLETAR".equals(fill.getAccioTipus()) && fill.getDescripcio() != null) {
					return fill.getDescripcio();
				}
			}
			return operacio.isTargetTasca() ? operacio.getDescripcio() : null;
		}

		public Tipus getTipus() { return tipus; }
		public String getEtiqueta() { return etiqueta; }
		public Long getObertura() { return obertura; }
		/** Ids de les operacions arrel que representa, separats per comes. */
		public String getOps() { return ops; }
		/** Tasca activa (no completada) o estat actual de l'expedient. */
		public boolean isActual() { return actual; }
		public boolean isRetrocedida() { return retrocedida; }
		public boolean isError() { return error; }
	}

	/**
	 * Operacions d'una mateixa tasca (o, a la vista per usuaris, d'un mateix usuari; a la vista per estats, d'una
	 * estada en un estat), de la més recent a la més antiga.
	 */
	public static class Tasca {
		private final String id;
		/** Agrupa les operacions d'un usuari ({@link #getId()} és l'usuari). */
		private boolean perUsuari;
		/** Agrupa les operacions d'una estada en un estat ({@link #getNomEstat()} és el nom de l'estat). */
		private boolean perEstat;
		/** Estada en l'estat actual (la darrera). */
		private boolean actual;
		/** Operació que obre l'estada (el canvi d'estat o el desfer/refer que hi torna); null abans del primer. */
		private AuditoriaAccioDto obertura;
		private final Map<String, Integer> categories = new java.util.TreeMap<String, Integer>();
		private String nom;
		private Date dataInici;
		private Date dataFi;
		private final Set<String> usuaris = new LinkedHashSet<String>();
		private final List<AuditoriaAccioDto> operacions = new ArrayList<AuditoriaAccioDto>();
		private AuditoriaAccioDto operacioCompletar;
		private boolean error;
		private boolean retrocedida = true;

		Tasca(String id) {
			this.id = id;
		}

		void afegir(AuditoriaAccioDto operacio) {
			operacions.add(operacio);
			if (nom == null) {
				nom = nomTasca(operacio);
			}
			acumular(operacio);
		}

		/** Dates, usuaris, errors, categories i estat de retrocés del grup amb una operació més. */
		void acumular(AuditoriaAccioDto operacio) {
			if (dataFi == null || (operacio.getData() != null && operacio.getData().after(dataFi))) {
				dataFi = operacio.getData();
			}
			if (dataInici == null || (operacio.getData() != null && operacio.getData().before(dataInici))) {
				dataInici = operacio.getData();
			}
			if (operacio.getUsuari() != null) {
				usuaris.add(operacio.getUsuari());
			}
			if (operacioCompletar == null && esCompletar(operacio) && !"RETROCEDIT".equals(operacio.getRetrocesEstat())) {
				operacioCompletar = operacio;
			}
			error |= operacio.isResultatError();
			if (operacio.getCategoria() != null) {
				categories.merge(operacio.getCategoria(), 1, Integer::sum);
			}
			retrocedida &= "RETROCEDIT".equals(operacio.getRetrocesEstat());
		}

		private String nomTasca(AuditoriaAccioDto operacio) {
			if (perUsuari) {
				return id;
			}
			if (operacio.isTargetTasca() && operacio.getDescripcio() != null) {
				return operacio.getDescripcio();
			}
			for (AuditoriaAccioDto fill : operacio.getFills()) {
				if (id.equals(fill.getTargetId()) && fill.getDescripcio() != null) {
					return fill.getDescripcio();
				}
			}
			return null;
		}

		public String getId() { return id; }
		public boolean isPerUsuari() { return perUsuari; }
		public boolean isPerEstat() { return perEstat; }
		public boolean isActual() { return actual; }
		/** Nom de l'estat de l'estada (null si les operacions són d'abans del primer canvi d'estat). */
		public String getNomEstat() { return nom; }
		/** Operació que obre l'estada (vista per estats). */
		public AuditoriaAccioDto getObertura() { return obertura; }
		/** Operacions per categoria (vistes per usuaris i per estats). */
		public Map<String, Integer> getCategories() { return categories; }
		public String getNom() { return nom != null ? nom : id; }
		public Date getDataInici() { return dataInici; }
		public Date getDataFi() { return dataFi; }
		public String getUsuaris() { return String.join(", ", usuaris); }
		public List<AuditoriaAccioDto> getOperacions() { return operacions; }
		/** Operació (no retrocedida) més recent que completa la tasca: és des d'on es pot retrocedir fins aquí. */
		public AuditoriaAccioDto getOperacioCompletar() { return operacioCompletar; }
		public boolean isCompletada() { return operacioCompletar != null; }
		public boolean isError() { return error; }
		/** Totes les operacions de la tasca s'han retrocedit. */
		public boolean isRetrocedida() { return retrocedida; }
	}

}
