/**
 *
 */
package es.caib.helium.commons.exportacio;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import es.caib.helium.commons.constants.ExportacioTipusEnum;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.SequenciaAnyDto;
import es.caib.helium.commons.dto.SequenciaDefaultAnyDto;
import lombok.Getter;
import lombok.Setter;


/**
 * DTO amb informació d'un tipus d'expedient per a la exportació.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Setter
@Getter
public class ExpedientTipusExportacio extends HeliumExportacio implements Serializable {

	private Long id;
	private String codi;
	private String nom;
	private String bpmProcessDefinitionKey;
	private boolean teNumero;
	private boolean teTitol;
	private boolean demanaNumero;
	private boolean demanaTitol;
	private String expressioNumero;
	private long sequencia = 1;
	private long sequenciaDefault = 1;
	private boolean reiniciarCadaAny;
	private int anyActual = 0;
	private String responsableDefecteCodi;
	private boolean restringirPerGrup;
	private boolean tramitacioMassiva;
	private boolean seleccionarAny;
	private boolean ambRetroaccio;
	/** Null en les exportacions anteriors: auditoria activada. */
	private Boolean ambAuditoria;
	/** Paràmetres del retrocés i l'auditoria propis del tipus (codi del paràmetre → valor). Null en exportacions antigues. */
	private java.util.Map<String, String> parametresRetroces;
	private ExpedientTipusTipusEnumDto tipus;
	private boolean ambInfoPropia;
	private boolean heretable;

	private boolean sistraActiu;
	private String expedientTipusPareCodi;

	private Map<Integer, SequenciaAnyDto> sequenciaAny = new TreeMap<Integer, SequenciaAnyDto>();
	private Map<Integer, SequenciaDefaultAnyDto> sequenciaDefaultAny = new TreeMap<Integer, SequenciaDefaultAnyDto>();

	private String manualAjudaNom;
	private byte[] manualAjudaContent;


	// integració amb forms
	private String formextUrl;
	private String formextUsuari;
	private String formextContrasenya;
	// Integració amb tràmits Sistra
	private String sistraTramitCodi;
	private List<MapeigSistraExportacio> sistraMapejos = new ArrayList<MapeigSistraExportacio>();

	// Dades NTI i Arxiu
	private boolean ntiActiu;
	private String ntiOrgano;
	private String ntiClasificacion;
	private String ntiSerieDocumental;
	private boolean arxiuActiu;
	private boolean procedimentComu;

	//Integracio PINBAL
	private boolean pinbalActiu;
	private String pinbalNifCif;

	// Integració DISTRIBUCIO
	private boolean distribucioActiu;
	private String distribucioCodiProcediment;
	private String distribucioCodiAssumpte;
	private Boolean distribucioPresencial;
	private boolean distribucioProcesAuto;
	private boolean distribucioSistra;

	// Integració amb NOTIB
	private Boolean notibActiu;
	private String notibEmisor;
	private String notibCodiProcediment;


	private List<EstatExportacio> estats = new ArrayList<EstatExportacio>();
	private List<CampExportacio> camps = new ArrayList<CampExportacio>();
	private List<AgrupacioExportacio> agrupacions = new ArrayList<AgrupacioExportacio>();
	private List<DefinicioProcesExportacio> definicions = new ArrayList<DefinicioProcesExportacio>();
	private List<EnumeracioExportacio> enumeracions = new ArrayList<EnumeracioExportacio>();
	private List<DocumentExportacio> documents = new ArrayList<DocumentExportacio>();
	private List<TerminiExportacio> terminis = new ArrayList<TerminiExportacio>();
	private List<AccioExportacio> accions = new ArrayList<AccioExportacio>();
	private List<DominiExportacio> dominis = new ArrayList<DominiExportacio>();
	private List<ConsultaExportacio> consultes = new ArrayList<ConsultaExportacio>();
	private List<RecursExportacio> recursos = new ArrayList<RecursExportacio>();

	/** Informació de camps i tasques relacionats amb les definicions de procés en cas de ser un tipus d'expedient que hereta. Conté una llista
	 * d'informació de tasques per la clau segons el codi de la definició de procés*/
	private Map<String, List<TascaExportacio>> herenciaTasques;

	private static final long serialVersionUID = 4423574853273245620L;

	public ExpedientTipusExportacio(ExportacioTipusEnum exportacioTipus, String versio) {
		super(exportacioTipus, versio);
	}
}
