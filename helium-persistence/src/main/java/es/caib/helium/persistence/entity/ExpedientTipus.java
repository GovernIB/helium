/**
 *
 */
package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

import javax.persistence.Basic;
import javax.persistence.CollectionTable;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.ElementCollection;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.Lob;
import javax.persistence.ManyToOne;
import javax.persistence.MapKey;
import javax.persistence.MapKeyColumn;
import javax.persistence.OneToMany;
import javax.persistence.OrderBy;
import javax.persistence.Table;
import javax.persistence.TableGenerator;
import javax.persistence.Transient;
import javax.persistence.UniqueConstraint;

import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import org.hibernate.annotations.ForeignKey;
import org.hibernate.annotations.Sort;
import org.hibernate.annotations.SortType;
import org.hibernate.annotations.Type;

import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;

/**
 * Objecte de domini que representa un tipus d'expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Entity
@Table(	name="hel_expedient_tipus",
		uniqueConstraints={@UniqueConstraint(columnNames={"codi", "entorn_id"})})
public class ExpedientTipus  implements Serializable, GenericEntity<Long> {

	private Long id;
	private String codi;
	private String nom;
	private String bpmProcessDefinitionKey;
	private Boolean teNumero;
	private Boolean teTitol;
	private Boolean demanaNumero;
	private Boolean demanaTitol;
	private String expressioNumero;
	private long sequencia = 1;
	private long sequenciaDef = 1;
	private boolean reiniciarCadaAny;
	private int anyActual = 0;
	private String responsableDefecteCodi;
	private boolean restringirPerGrup;
	private boolean tramitacioMassiva;
	private boolean seleccionarAny;
	private boolean ambRetroaccio;
	/** Desa l'auditoria dels expedients del tipus (sense, no hi ha retroacció possible). */
	private boolean ambAuditoria = true;
	private boolean enviarCorreuAnotacions;

	/** Indica si el tipus d'expedient està basat en un flux o en estats
	 *
	 */
	private ExpedientTipusTipusEnumDto tipus;

	/** Indica si el tipus d'expedient té lligada la informació de les variables, agrupacions i documents
	 * directament o a través de la definició de procesos tal i com s'ha fet fins ara.
	 */
	private boolean ambInfoPropia;
	/** Indica si altres tipus d'expedient amb informació pròpia poden heretar d'aquest tipus d'expedient. */
	private boolean heretable;
	/** Propietat de qui hereta les dades el tipus d'expedient. */
	private ExpedientTipus expedientTipusPare;

	private String diesNoLaborables;

	// Integració NOTIB
	private Boolean notibActiu;
	/** codi DIR3 de l'organimse emissor. */
	private String notibEmisor;
	private String notibCodiProcediment;

	// Integració SISTRA
	//  - Notificacions
	private boolean notificacionsActivades;
	private String notificacioOrganCodi;
	private String notificacioOficinaCodi;
	private String notificacioUnitatAdministrativa;
	private String notificacioCodiProcediment;
	private String notificacioAvisTitol;
	private String notificacioAvisText;
	private String notificacioAvisTextSms;
	private String notificacioOficiTitol;
	private String notificacioOficiText;

	//  - Tràmits
	private boolean sistraActiu;
	private String sistraTramitCodi;
	private String sistraTramitMapeigCamps;
	private String sistraTramitMapeigDocuments;
	private String sistraTramitMapeigAdjunts;

	// Integració FORMS
	private String formextUrl;
	private String formextUsuari;
	private String formextContrasenya;

	// Integració DISTRIBUCIO
	private boolean distribucioActiu;
	private String distribucioCodiProcediment;
	private String distribucioCodiAssumpte;
	/** Opció de filtre per crear la regla segons si l'anotació és prensencial o no. */
	private Boolean distribucioPresencial;
	/** Indica si processar automàticament l'anotació de registre associada. */
	private boolean distribucioProcesAuto;
	/** Indica si s'ha d'aplicar la integració amb SISTRA quan es processi l'anotació. */
	private boolean distribucioSistra;

	//Manual d'ajuda
	private String manualAjudaNom;
	private byte[] manualAjudaContent;
	private Entorn entorn;
	private List<Estat> estats = new ArrayList<Estat>();
	private List<MapeigSistra> mapeigSistras = new ArrayList<MapeigSistra>();
	private Set<Expedient> expedients = new HashSet<Expedient>();
	private Set<DefinicioProces> definicionsProces = new HashSet<DefinicioProces>();
	private Set<Consulta> consultes = new HashSet<Consulta>();
	private Set<Domini> dominis = new HashSet<Domini>();
	private Set<Enumeracio> enumeracions = new HashSet<Enumeracio>();

	private SortedMap<Integer, SequenciaAny> sequenciaAny = new TreeMap<Integer, SequenciaAny>();
	private SortedMap<Integer, SequenciaDefaultAny> sequenciaDefaultAny = new TreeMap<Integer, SequenciaDefaultAny>();

	private Set<Camp> camps = new HashSet<Camp>();
	private List<CampAgrupacio> agrupacions = new ArrayList<CampAgrupacio>();
	private List<Document> documents = new ArrayList<Document>();
	private List<Termini> terminis = new ArrayList<Termini>();
	private List<Accio> accions = new ArrayList<Accio>();
	private List<ExecucioMassiva> execucionsMassives  = new ArrayList<ExecucioMassiva>();
	private List<Repro> repros  = new ArrayList<Repro>();
	/** Paràmetres del retrocés i l'auditoria que sobreescriuen els globals (codi de {@code RetrocesParametreEnumDto} → valor). */
	private Map<String, String> parametresRetroces = new HashMap<String, String>();
	private List<Recurs> recursos = new ArrayList<Recurs>();

	//MetadadesNti
	private boolean ntiActiu;
	private String ntiOrgano;
	private String ntiClasificacion;
	private String ntiSerieDocumental;
	private boolean arxiuActiu;
	private boolean procedimentComu;
	private boolean pinbalActiu;
	private String pinbalNifCif;

	public ExpedientTipus() {}
	public ExpedientTipus(String codi, String nom, Entorn entorn) {
		this.codi = codi;
		this.nom = nom;
		this.entorn = entorn;
	}
	public ExpedientTipus(String codi, String nom, String bpmProcessDefinitionKey, Entorn entorn) {
		this.codi = codi;
		this.nom = nom;
		this.bpmProcessDefinitionKey = bpmProcessDefinitionKey;
		this.entorn = entorn;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.TABLE, generator="gen_expedient_tipus")
	@TableGenerator(name="gen_expedient_tipus", table="hel_idgen", pkColumnName="taula", valueColumnName="valor")
	@Column(name="id")
	public Long getId() {
		return id;
	}
	public void setId(Long id) {
		this.id = id;
	}

	@Column(name="codi", length=64, nullable=false)
	public String getCodi() {
		return codi;
	}
	public void setCodi(String codi) {
		this.codi = codi;
	}

	@Column(name="nom", length=255, nullable=false)
	public String getNom() {
		return nom;
	}
	public void setNom(String nom) {
		this.nom = nom;
	}

	@Column(name="bpm_pd_key", length=255, nullable=true)
	public String getBpmProcessDefinitionKey() {
		return bpmProcessDefinitionKey;
	}
	public void setBpmProcessDefinitionKey(String bpmProcessDefinitionKey) {
		this.bpmProcessDefinitionKey = bpmProcessDefinitionKey;
	}

	@Column(name="te_numero")
	public Boolean getTeNumero() {
		if (teNumero == null)
			return Boolean.FALSE;
		return teNumero;
	}
	public void setTeNumero(Boolean teNumero) {
		this.teNumero = teNumero;
	}

	@Column(name="te_titol")
	public Boolean getTeTitol() {
		if (teTitol == null)
			return Boolean.FALSE;
		return teTitol;
	}
	public void setTeTitol(Boolean teTitol) {
		this.teTitol = teTitol;
	}

	@Column(name="demana_numero")
	public Boolean getDemanaNumero() {
		if (demanaNumero == null)
			return Boolean.FALSE;
		return demanaNumero;
	}
	public void setDemanaNumero(Boolean demanaNumero) {
		this.demanaNumero = demanaNumero;
	}

	@Column(name="demana_titol")
	public Boolean getDemanaTitol() {
		if (demanaTitol == null)
			return Boolean.FALSE;
		return demanaTitol;
	}
	public void setDemanaTitol(Boolean demanaTitol) {
		this.demanaTitol = demanaTitol;
	}

	@Column(name="expressio_numero", length=255)
	public String getExpressioNumero() {
		return expressioNumero;
	}
	public void setExpressioNumero(String expressioNumero) {
		this.expressioNumero = expressioNumero;
	}

	@Column(name="sequencia")
	public long getSequencia() {
		return sequencia;
	}
	public void setSequencia(long sequencia) {
		this.sequencia = sequencia;
	}

	@Column(name="sequencia_def")
	public long getSequenciaDef() {
		return sequenciaDef;
	}
	public void setSequenciaDef(long sequenciaDefault) {
		this.sequenciaDef = sequenciaDefault;
	}

	@Column(name="reiniciar_anual")
	public boolean isReiniciarCadaAny() {
		return reiniciarCadaAny;
	}
	public void setReiniciarCadaAny(boolean reiniciarCadaAny) {
		this.reiniciarCadaAny = reiniciarCadaAny;
	}

	@Column(name="any_actual")
	public int getAnyActual() {
		return anyActual;
	}
	public void setAnyActual(int anyActual) {
		this.anyActual = anyActual;
	}

	@Column(name="respdefault_codi", length=64)
	public String getResponsableDefecteCodi() {
		return responsableDefecteCodi;
	}
	public void setResponsableDefecteCodi(String responsableDefecteCodi) {
		this.responsableDefecteCodi = responsableDefecteCodi;
	}

	@Column(name="restringir_grup")
	public boolean isRestringirPerGrup() {
		return restringirPerGrup;
	}
	public void setRestringirPerGrup(boolean restringirPerGrup) {
		this.restringirPerGrup = restringirPerGrup;
	}

	@Column(name="tram_massiva")
	public boolean isTramitacioMassiva() {
		return tramitacioMassiva;
	}
	public void setTramitacioMassiva(boolean tramitacioMassiva) {
		this.tramitacioMassiva = tramitacioMassiva;
	}

	@Column(name="seleccionar_any")
	public boolean isSeleccionarAny() {
		return seleccionarAny;
	}
	public void setSeleccionarAny(boolean seleccionarAny) {
		this.seleccionarAny = seleccionarAny;
	}

	@Column(name="amb_retroaccio")
	public boolean isAmbRetroaccio() {
		return ambRetroaccio;
	}
	@Column(name="tipus")
	public ExpedientTipusTipusEnumDto getTipus() {
		return tipus;
	}

	public void setAmbRetroaccio(boolean ambRetroaccio) {
		this.ambRetroaccio = ambRetroaccio;
	}

	@Column(name="amb_auditoria", nullable=false)
	public boolean isAmbAuditoria() {
		return ambAuditoria;
	}
	public void setAmbAuditoria(boolean ambAuditoria) {
		this.ambAuditoria = ambAuditoria;
	}
	public void setTipus(ExpedientTipusTipusEnumDto tipus) {
		this.tipus = tipus;
	}

	@Column(name="amb_info_propia")
	public boolean isAmbInfoPropia() {
		return ambInfoPropia;
	}
	public void setAmbInfoPropia(boolean ambInfoPropia) {
		this.ambInfoPropia = ambInfoPropia;
	}
	@Column(name="heretable")
	public boolean isHeretable() {
		return heretable;
	}
	public void setHeretable(boolean heretable) {
		this.heretable = heretable;
	}
	@ManyToOne
	@JoinColumn(name="expedient_tipus_pare_id")
	@ForeignKey(name="hel_exptipus_pare_exptipus_fk")
	public ExpedientTipus getExpedientTipusPare() {
		return expedientTipusPare;
	}
	public void setExpedientTipusPare(ExpedientTipus expedientTipusPare) {
		this.expedientTipusPare = expedientTipusPare;
	}
	/** Propietat transcient calculada. Retorna true si és un tipus d'expedient amb informació pròpia i
	 * té expedient tipus pare.
	 * @return
	 */
	@Transient
	public boolean isAmbHerencia() {
		return this.isAmbInfoPropia() && this.getExpedientTipusPare() != null;
	}
	@Column(name="dies_no_labs")
	public String getDiesNoLaborables() {
		return diesNoLaborables;
	}
	public void setDiesNoLaborables(String diesNoLaborables) {
		this.diesNoLaborables = diesNoLaborables;
	}

	@Column(name="notificacions_activades")
	public boolean isNotificacionsActivades() {
		return notificacionsActivades;
	}
	public void setNotificacionsActivades(boolean notificacionsActivades) {
		this.notificacionsActivades = notificacionsActivades;
	}

	@Column(name="notificacio_organcodi", length = 100)
	public String getNotificacioOrganCodi() {
		return notificacioOrganCodi;
	}
	public void setNotificacioOrganCodi(String notificacioOrganCodi) {
		this.notificacioOrganCodi = notificacioOrganCodi;
	}

	@Column(name="notificacio_oficinacodi", length = 100)
	public String getNotificacioOficinaCodi() {
		return notificacioOficinaCodi;
	}
	public void setNotificacioOficinaCodi(String notificacioOficinaCodi) {
		this.notificacioOficinaCodi = notificacioOficinaCodi;
	}

	@Column(name="notificacio_unitatadmin", length = 100)
	public String getNotificacioUnitatAdministrativa() {
		return notificacioUnitatAdministrativa;
	}
	public void setNotificacioUnitatAdministrativa(String notificacioUnitatAdministrativa) {
		this.notificacioUnitatAdministrativa = notificacioUnitatAdministrativa;
	}

	@Column(name="notificacio_codproc", length = 100)
	public String getNotificacioCodiProcediment() {
		return notificacioCodiProcediment;
	}
	public void setNotificacioCodiProcediment(String notificacioCodiProcediment) {
		this.notificacioCodiProcediment = notificacioCodiProcediment;
	}

	@Column(name="notificacio_avistitol", length = 256)
	public String getNotificacioAvisTitol() {
		return notificacioAvisTitol;
	}
	public void setNotificacioAvisTitol(String notificacioAvisTitol) {
		this.notificacioAvisTitol = notificacioAvisTitol;
	}

	@Column(name="notificacio_avistext", length = 1024)
	public String getNotificacioAvisText() {
		return notificacioAvisText;
	}
	public void setNotificacioAvisText(String notificacioAvisText) {
		this.notificacioAvisText = notificacioAvisText;
	}

	@Column(name="notificacio_avistextsms", length = 200)
	public String getNotificacioAvisTextSms() {
		return notificacioAvisTextSms;
	}
	public void setNotificacioAvisTextSms(String notificacioAvisTextSms) {
		this.notificacioAvisTextSms = notificacioAvisTextSms;
	}

	@Column(name="notificacio_oficititol", length = 256)
	public String getNotificacioOficiTitol() {
		return notificacioOficiTitol;
	}
	public void setNotificacioOficiTitol(String notificacioOficiTitol) {
		this.notificacioOficiTitol = notificacioOficiTitol;
	}

	@Column(name="notificacio_oficitext", length = 1024)
	public String getNotificacioOficiText() {
		return notificacioOficiText;
	}
	public void setNotificacioOficiText(String notificacioOficiText) {
		this.notificacioOficiText = notificacioOficiText;
	}

	@Column(name="sistra_codtra", length=64, unique=true)
	public String getSistraTramitCodi() {
		return sistraTramitCodi;
	}
	public void setSistraTramitCodi(String sistraTramitCodi) {
		this.sistraTramitCodi = sistraTramitCodi;
	}

	@Column(name="sistra_mapcamps", length=2048)
	public String getSistraTramitMapeigCamps() {
		return sistraTramitMapeigCamps;
	}
	public void setSistraTramitMapeigCamps(String sistraTramitMapeigCamps) {
		this.sistraTramitMapeigCamps = sistraTramitMapeigCamps;
	}

	@Column(name="sistra_mapdocs", length=2048)
	public String getSistraTramitMapeigDocuments() {
		return sistraTramitMapeigDocuments;
	}
	public void setSistraTramitMapeigDocuments(String sistraTramitMapeigDocuments) {
		this.sistraTramitMapeigDocuments = sistraTramitMapeigDocuments;
	}

	@Column(name="sistra_mapadj", length=2048)
	public String getSistraTramitMapeigAdjunts() {
		return sistraTramitMapeigAdjunts;
	}
	public void setSistraTramitMapeigAdjunts(String sistraTramitMapeigAdjunts) {
		this.sistraTramitMapeigAdjunts = sistraTramitMapeigAdjunts;
	}

	/// Integració amb el NOTIB

	@Column(name="notib_actiu")
	public Boolean getNotibActiu() {
		return notibActiu;
	}

	public void setNotibActiu(Boolean notibActiu) {
		this.notibActiu = notibActiu;
	}

	/** Codi DIR3 de l'organisme emissor. */
	@Column(name="notib_emisor", length=256)
	public String getNotibEmisor() {
		return notibEmisor;
	}
	public void setNotibEmisor(String notibEmisor) {
		this.notibEmisor = notibEmisor;
	}

	@Column(name="notib_codi_procediment", length=9)
	public String getNotibCodiProcediment() {
		return notibCodiProcediment;
	}

	public void setNotibCodiProcediment(String notibCodiProcediment) {
		this.notibCodiProcediment = notibCodiProcediment;
	}

	@Column(name="formext_url", length=255)
	public String getFormextUrl() {
		return formextUrl;
	}
	public void setFormextUrl(String formextUrl) {
		this.formextUrl = formextUrl;
	}

	@Column(name="distr_actiu")
	public boolean isDistribucioActiu() {
		return distribucioActiu;
	}
	public void setDistribucioActiu(boolean distribucioActiu) {
		this.distribucioActiu = distribucioActiu;
	}

	@Column(name="distr_proces_auto")
	public boolean isDistribucioProcesAuto() {
		return distribucioProcesAuto;
	}
	public void setDistribucioProcesAuto(boolean distribucioProcesAuto) {
		this.distribucioProcesAuto = distribucioProcesAuto;
	}

	@Column(name="distr_sistra")
	public boolean isDistribucioSistra() {
		return distribucioSistra;
	}
	public void setDistribucioSistra(boolean distribucioSistra) {
		this.distribucioSistra = distribucioSistra;
	}

	@Column(name="distr_codi_procediment", length=200)
	public String getDistribucioCodiProcediment() {
		return distribucioCodiProcediment;
	}
	public void setDistribucioCodiProcediment(String distribucioCodiProcediment) {
		this.distribucioCodiProcediment = distribucioCodiProcediment;
	}

	@Column(name="distr_presencial")
	public Boolean getDistribucioPresencial() {
		return distribucioPresencial;
	}
	public void setDistribucioPresencial(Boolean presencial) {
		this.distribucioPresencial = presencial;
	}

	@Column(name="distr_codi_assumpte", length=200)
	public String getDistribucioCodiAssumpte() {
		return distribucioCodiAssumpte;
	}
	public void setDistribucioCodiAssumpte(String distribucioCodiAssumpte) {
		this.distribucioCodiAssumpte = distribucioCodiAssumpte;
	}

	@Column(name="formext_usuari", length=255)
	public String getFormextUsuari() {
		return formextUsuari;
	}
	public void setFormextUsuari(String formextUsuari) {
		this.formextUsuari = formextUsuari;
	}

	@Column(name="formext_contrasenya", length=255)
	public String getFormextContrasenya() {
		return formextContrasenya;
	}
	public void setFormextContrasenya(String formextContrasenya) {
		this.formextContrasenya = formextContrasenya;
	}

	@ManyToOne(optional=false)
	@JoinColumn(name="entorn_id")
	@ForeignKey(name="hel_entorn_exptipus_fk")
	public Entorn getEntorn() {
		return entorn;
	}
	public void setEntorn(Entorn entorn) {
		this.entorn = entorn;
	}

	@OneToMany(mappedBy="expedientTipus", fetch=FetchType.EAGER, cascade={CascadeType.ALL})
	@OrderBy("ordre asc")
	@Fetch(value = FetchMode.SUBSELECT)
	public List<Estat> getEstats() {
		return this.estats;
	}
	public void setEstats(List<Estat> estats) {
		this.estats = estats;
	}
	public void addEstat(Estat estat) {
		getEstats().add(estat);
	}
	public void removeEstat(Estat estat) {
		getEstats().remove(estat);
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	@OrderBy("codiHelium asc")
	public List<MapeigSistra> getMapeigSistras() {
		return this.mapeigSistras;
	}
	public void setMapeigSistras(List<MapeigSistra> mapeigSistras) {
		this.mapeigSistras = mapeigSistras;
	}
	public void addMapeigSistras(MapeigSistra mapeigSistra) {
		getMapeigSistras().add(mapeigSistra);
	}
	public void removeMapeigSistras(MapeigSistra mapeigSistra) {
		getMapeigSistras().remove(mapeigSistra);
	}

	@OneToMany(mappedBy="tipus")
	public Set<Expedient> getExpedients() {
		return this.expedients;
	}
	public void setExpedients(Set<Expedient> expedients) {
		this.expedients = expedients;
	}
	public void addExpedient(Expedient expedient) {
		getExpedients().add(expedient);
	}
	public void removeExpedient(Expedient expedient) {
		getExpedients().remove(expedient);
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public Set<DefinicioProces> getDefinicionsProces() {
		return this.definicionsProces;
	}
	public void setDefinicionsProces(Set<DefinicioProces> definicionsProces) {
		this.definicionsProces = definicionsProces;
	}
	public void addDefinicioProces(DefinicioProces definicioProces) {
		getDefinicionsProces().add(definicioProces);
	}
	public void removeDefinicioProces(DefinicioProces definicioProces) {
		getDefinicionsProces().remove(definicioProces);
	}

	@OneToMany(mappedBy="expedientTipus", fetch=FetchType.EAGER, cascade={CascadeType.ALL})
	@Fetch(value = FetchMode.SUBSELECT)
	@OrderBy("ordre asc")
	public Set<Consulta> getConsultes() {
		return this.consultes;
	}
	public void setConsultes(Set<Consulta> consultes) {
		this.consultes = consultes;
	}
	public void addConsulta(Consulta consulta) {
		getConsultes().add(consulta);
	}
	public void removeConsulta(Consulta consulta) {
		getConsultes().remove(consulta);
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL}, fetch=FetchType.EAGER)
	@Fetch(value = FetchMode.SUBSELECT)
	public Set<Domini> getDominis() {
		return this.dominis;
	}
	public void setDominis(Set<Domini> dominis) {
		this.dominis = dominis;
	}
	public void addDomini(Domini domini) {
		getDominis().add(domini);
	}
	public void removeDomini(Domini domini) {
		getDominis().remove(domini);
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public Set<Enumeracio> getEnumeracions() {
		return this.enumeracions;
	}
	public void setEnumeracions(Set<Enumeracio> enumeracions) {
		this.enumeracions = enumeracions;
	}
	public void addEnumeracio(Enumeracio enumeracio) {
		getEnumeracions().add(enumeracio);
	}
	public void removeEnumeracio(Enumeracio enumeracio) {
		getEnumeracions().remove(enumeracio);
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL}, fetch=FetchType.EAGER)
	@Fetch(value = FetchMode.SUBSELECT)
	@MapKey(name = "any")
	@Sort(type = SortType.NATURAL)
	public SortedMap<Integer, SequenciaAny> getSequenciaAny() {
		return sequenciaAny;
	}
	public void setSequenciaAny(SortedMap<Integer, SequenciaAny> sequenciaAny) {
		this.sequenciaAny = sequenciaAny;
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL}, fetch=FetchType.EAGER)
	@Fetch(value = FetchMode.SUBSELECT)
	@MapKey(name = "any")
	@Sort(type = SortType.NATURAL)
	public SortedMap<Integer, SequenciaDefaultAny> getSequenciaDefaultAny() {
		return sequenciaDefaultAny;
	}
	public void setSequenciaDefaultAny(SortedMap<Integer, SequenciaDefaultAny> sequenciaDefaultAny) {
		this.sequenciaDefaultAny = sequenciaDefaultAny;
	}

	public void updateSequencia(Integer any, long increment) {
		if (any == null) any = Calendar.getInstance().get(Calendar.YEAR);
		if (this.isReiniciarCadaAny()) {
			if (this.getSequenciaAny().containsKey(any)) {
				this.getSequenciaAny().get(any).setSequencia(this.getSequenciaAny().get(any).getSequencia() + increment);
			} else {
				SequenciaAny sa = new SequenciaAny(this, any, increment);
				this.getSequenciaAny().put(any, sa);
			}
		} else {
			this.sequencia = this.sequencia + increment;
		}
	}

	public void updateSequenciaDefault(Integer any, long increment) {
		if (any == null) any = Calendar.getInstance().get(Calendar.YEAR);
		if (this.isReiniciarCadaAny()) {
			if (this.getSequenciaDefaultAny().containsKey(any)) {
				this.getSequenciaDefaultAny().get(any).setSequenciadefault(this.getSequenciaDefaultAny().get(any).getSequenciadefault() + increment);
			} else {
				SequenciaDefaultAny sda = new SequenciaDefaultAny(this, any, increment);
				this.getSequenciaDefaultAny().put(any, sda);
			}
		} else {
			this.sequenciaDef = this.sequenciaDef + increment;
		}
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public Set<Camp> getCamps() {
		return this.camps;
	}
	public void setCamps(Set<Camp> camps) {
		this.camps= camps;
	}
	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	@OrderBy("ordre asc")
	public List<CampAgrupacio> getAgrupacions() {
		return this.agrupacions;
	}
	public void setAgrupacions(List<CampAgrupacio> agrupacions) {
		this.agrupacions = agrupacions;
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public List<Document> getDocuments() {
		return this.documents;
	}
	public void setDocuments(List<Document> documents) {
		this.documents = documents;
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public List<Termini> getTerminis() {
		return this.terminis;
	}
	public void setTerminis(List<Termini> terminis) {
		this.terminis = terminis;
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public List<Accio> getAccions() {
		return this.accions;
	}
	public void setAccions(List<Accio> accions) {
		this.accions = accions;
	}

	@OneToMany(mappedBy="expedientTipus", cascade={CascadeType.ALL})
	public List<ExecucioMassiva> getExecucionsMassives() {
		return execucionsMassives;
	}
	public void setExecucionsMassives(List<ExecucioMassiva> execucionsMassives) {
		this.execucionsMassives = execucionsMassives;
	}
	@Column(name="nti_actiu")
	public boolean isNtiActiu() {
		return ntiActiu;
	}
	public void setNtiActiu(boolean ntiActiu) {
		this.ntiActiu = ntiActiu;
	}

	@Column(name="pinbal_actiu")
	public boolean isPinbalActiu() {
		return pinbalActiu;
	}
	public void setPinbalActiu(boolean pinbalActiu) {
		this.pinbalActiu = pinbalActiu;
	}
	@Column(name="pinbal_nif_cif", length=44)
	public String getPinbalNifCif() {
		return pinbalNifCif;
	}
	public void setPinbalNifCif(String pinbalNifCif) {
		this.pinbalNifCif = pinbalNifCif;
	}

	@Column(name="sistra_actiu")
	public boolean isSistraActiu() {
		return sistraActiu;
	}

	public void setSistraActiu(boolean sistraActiu) {
		this.sistraActiu = sistraActiu;
	}
	@Column(name="nti_organo", length=256)
	public String getNtiOrgano() {
		return ntiOrgano;
	}
	public void setNtiOrgano(String ntiOrgano) {
		this.ntiOrgano = ntiOrgano;
	}

	@Column(name="nti_clasificacion", length=44)
	public String getNtiClasificacion() {
		return ntiClasificacion;
	}
	public void setNtiClasificacion(String ntiClasificacion) {
		this.ntiClasificacion = ntiClasificacion;
	}

	@Column(name="nti_seriedocumental", length=16)
	public String getNtiSerieDocumental() {
		return ntiSerieDocumental;
	}
	public void setNtiSerieDocumental(String ntiSerieDocumental) {
		this.ntiSerieDocumental = ntiSerieDocumental;
	}

	@Column(name="arxiu_actiu")
	public boolean isArxiuActiu() {
		return arxiuActiu;
	}
	public void setArxiuActiu(boolean arxiuActiu) {
		this.arxiuActiu = arxiuActiu;
	}

	@Column(name="procediment_comu")
	public boolean isProcedimentComu() {
		return procedimentComu;
	}
	public void setProcedimentComu(boolean procedimentComu) {
		this.procedimentComu = procedimentComu;
	}
	@ElementCollection(fetch=FetchType.LAZY)
	@CollectionTable(name="hel_expedient_tipus_param", joinColumns=@JoinColumn(name="expedient_tipus_id"))
	@MapKeyColumn(name="codi", length=255)
	@Column(name="valor", length=255)
	public Map<String, String> getParametresRetroces() {
		return parametresRetroces;
	}
	public void setParametresRetroces(Map<String, String> parametresRetroces) {
		this.parametresRetroces = parametresRetroces;
	}

	@OneToMany(mappedBy="expedientTipus", fetch=FetchType.LAZY, cascade={CascadeType.ALL})
	public List<Repro> getRepros() {
		return repros;
	}
	public void setRepros(List<Repro> repros) {
		this.repros = repros;
	}
	@OneToMany(mappedBy="expedientTipus", fetch=FetchType.LAZY, cascade={CascadeType.ALL})
	public List<Recurs> getRecursos() {
		return recursos;
	}
	public void setRecursos(List<Recurs> recursos) {
		this.recursos = recursos;
	}

	@Column(name="manual_ajuda_nom", length=256)
	public String getManualAjudaNom() {
		return manualAjudaNom;
	}
	public void setManualAjudaNom(String manualAjudaNom) {
		this.manualAjudaNom = manualAjudaNom;
	}

	@Lob
	@Type(type="org.hibernate.type.BinaryType")
	@Basic(fetch=FetchType.LAZY)
	@Column(name="manual_ajuda_content", length=256)
	public byte[] getManualAjudaContent() {
		return manualAjudaContent;
	}
	public void setManualAjudaContent(byte[] manualAjudaContent) {
		this.manualAjudaContent = manualAjudaContent;
	}

	@Column(name="enviar_correu_anotacions")
	public boolean isEnviarCorreuAnotacions() {
		return enviarCorreuAnotacions;
	}
	public void setEnviarCorreuAnotacions(boolean enviarCorreuAnotacions) {
		this.enviarCorreuAnotacions = enviarCorreuAnotacions;
	}
	public static long getSerialversionuid() {
		return serialVersionUID;
	}
	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((codi == null) ? 0 : codi.hashCode());
		return result;
	}
	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		ExpedientTipus other = (ExpedientTipus) obj;
		if (entorn == null) {
			if (other.entorn != null)
				return false;
		} else if (!entorn.equals(other.entorn))
			return false;
		if (codi == null) {
			if (other.codi != null)
				return false;
		} else if (!codi.equals(other.codi))
			return false;
		return true;
	}

	private static final long serialVersionUID = 1L;
}
