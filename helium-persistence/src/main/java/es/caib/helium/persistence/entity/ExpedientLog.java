/**
 *
 */
package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.Lob;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.TableGenerator;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import javax.persistence.Transient;

import org.hibernate.annotations.ForeignKey;

import es.caib.helium.commons.dto.ExpedientLogCategoriaEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;

/**
 * Objecte de domini que representa una entrada de log d'un expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Entity
@Table(name="hel_expedient_log")
public class ExpedientLog implements Serializable, GenericEntity<Long> {

	private static int MAX_PARAMETERS_LENGTH = 2048;
	private static final int MAX_ERROR_LENGTH = 1024;
	private static final int MAX_DESCRIPCIO_LENGTH = 1024;

	public enum ExpedientLogAccioTipus {
		PROCES_VARIABLE_CREAR,			// 0
		PROCES_VARIABLE_MODIFICAR,
		PROCES_VARIABLE_ESBORRAR,
		PROCES_DOCUMENT_AFEGIR,
		PROCES_DOCUMENT_MODIFICAR,
		PROCES_DOCUMENT_ESBORRAR,		// 5
		PROCES_DOCUMENT_ADJUNTAR,
		PROCES_SCRIPT_EXECUTAR,
		PROCES_ACTUALITZAR,
		TASCA_REASSIGNAR,
		TASCA_FORM_GUARDAR,				// 10
		TASCA_FORM_VALIDAR,
		TASCA_FORM_RESTAURAR,
		TASCA_ACCIO_EXECUTAR,
		TASCA_DOCUMENT_AFEGIR,
		TASCA_DOCUMENT_MODIFICAR,		// 15
		TASCA_DOCUMENT_ESBORRAR,
		TASCA_DOCUMENT_SIGNAR,
		TASCA_COMPLETAR,
		TASCA_SUSPENDRE,
		TASCA_CONTINUAR,				// 20
		TASCA_CANCELAR,
		TASCA_MARCAR_FINALITZAR,
		EXPEDIENT_INICIAR,
		EXPEDIENT_MODIFICAR,
		EXPEDIENT_ATURAR,				// 25
		EXPEDIENT_REPRENDRE,
		EXPEDIENT_RELACIO_AFEGIR,
		EXPEDIENT_RELACIO_ESBORRAR,
		EXPEDIENT_ACCIO,
		EXPEDIENT_RETROCEDIR,			// 30
		PROCES_DOCUMENT_PORTAFIRMES,
		EXPEDIENT_RETROCEDIR_TASQUES,
		PROCES_LLAMAR_SUBPROCES,
		EXPEDIENT_FINALITZAR,
		EXPEDIENT_DESFINALITZAR,		// 35
		EXPEDIENT_MIGRAR_ARXIU,
		ANOTACIO_RELACIONAR,
		PROCES_DOCUMENT_FIRMAR,
		EXPEDIENT_ESTAT_CANVIAR,
		// Els valors es desen per ordinal: els nous sempre al final.
		/** Canvis fets pel sistema (timers, jobs asíncrons del motor) sense cap operació d'usuari. */
		PROCES_EXECUCIO_AUTOMATICA,		// 40
		/** Desfà un retrocés. */
		EXPEDIENT_REFER,
		EXPEDIENT_ESBORRAR,
		EXPEDIENT_TOKEN_REDIRIGIR,
		TERMINI_INICIAR,
		TERMINI_PAUSAR,					// 45
		TERMINI_CONTINUAR,
		TERMINI_CANCELAR,
		TERMINI_MODIFICAR,
		PROCES_DOCUMENT_SIGNATURA_ESBORRAR,
		/** Purga programada de la informació de retrocés (sense expedient). */
		RETROCES_PURGAR,				// 50
		INTERESSAT_CREAR,
		INTERESSAT_MODIFICAR,
		INTERESSAT_ESBORRAR,
		/** Canvi al disseny d'un tipus d'expedient, d'una definició de procés o d'un element global de l'entorn. */
		ADMIN_DISSENY,
		/** Canvi de permisos (tipus d'expedient, estats, entorn). */
		ADMIN_PERMIS,					// 55
		/** Canvi de configuració de l'entorn o de l'aplicació (paràmetres, àrees, càrrecs...). */
		ADMIN_CONFIGURACIO,
		/** Restaurar una versió anterior d'un document (pestanya Documents). */
		PROCES_DOCUMENT_VERSIO_RESTAURAR,
		/** Tornar el flux a una tasca anterior sense modificar dades ni documents (modal Flux de la pestanya Registre). */
		EXPEDIENT_RETROCEDIR_FLUX,
		/** Anul·lar l'expedient (ordinal 59: la consulta d'explotació, ExplotacioFetsRepository, en treu la data). */
		EXPEDIENT_ANULAR
		}

	/** Resultat d'una operació. */
	public enum ExpedientLogResultat {
		OK,
		ERROR}

	public enum ExpedientLogEstat {
		NORMAL,
		RETROCEDIT,
		IGNORAR,
		BLOCAR,
		RETROCEDIT_TASQUES}

	private Long id;
	private String usuari;
	private String accioParams;
	private Date data = new Date();
	private String targetId;
	private Long bpmLogId;
	private String processInstanceId;
	private ExpedientLogEstat estat = ExpedientLogEstat.NORMAL;
	private ExpedientLogAccioTipus accioTipus;
	private Expedient expedient;
	private Long iniciadorRetroces;

	// Auditoria
	private ExpedientLogCategoriaEnumDto categoria;
	private OrigenOperacioEnumDto origen;
	private ExpedientLogResultat resultat = ExpedientLogResultat.OK;
	private String error;
	private String descripcio;
	private String resumCanvis;
	/** Operació dins la qual s'ha fet aquesta (p. ex. una acció dins una tasca, o el retrocés que es refà). */
	private Long operacioPareId;
	private Long execucioMassivaId;
	// Desnormalitzats: cerques transversals i traça dels expedients esborrats
	private Long expedientTipusId;
	private Long entornId;
	private String expedientNumero;

	// Integritat (segellat encadenat, vegeu AuditoriaSegellHelper)
	/** Cadena a la qual pertany la fila: {@code X<expedientId>}, {@code T<tipusId>}, {@code N<entornId>} o {@code G}. */
	private String cadena;
	/** Posició dins la cadena (1, 2, ...). Null mentre no s'ha segellat. */
	private Long segellOrdre;
	/** Ordre de l'operació pare en segellar (l'id canvia si l'auditoria es desarxiva). */
	private Long segellPare;
	/** Segell de la fila anterior de la cadena (buit per a la primera). */
	private String segellAnterior;
	/** HMAC-SHA256 (o SHA-256 sense clau) del segell anterior i del contingut de la fila. */
	private String segellHash;
	/** Algorisme del segell ({@code HMAC-SHA256} o {@code SHA-256}). */
	private String segellAlgorisme;
	/** SHA-256 del resum de canvis en segellar: la degradació l'esborra però el segell continua verificable. */
	private String resumHash;

	public ExpedientLog() {}
	public ExpedientLog(
			Expedient expedient,
			String usuari,
			String targetId,
			ExpedientLogAccioTipus accioTipus) {
		this.expedient = expedient;
		this.usuari = usuari;
		this.targetId = targetId;
		this.accioTipus = accioTipus;
		this.categoria = categoriaPer(accioTipus);
	}

	@Id
	@GeneratedValue(strategy = GenerationType.TABLE, generator="gen_expedient_log")
	@TableGenerator(name="gen_expedient_log", table="hel_idgen", pkColumnName="taula", valueColumnName="valor")
	@Column(name="id")
	public Long getId() {
		return id;
	}
	public void setId(Long id) {
		this.id = id;
	}

	@Column(name="usuari", length=255, nullable=false)
	public String getUsuari() {
		return usuari;
	}
	public void setUsuari(String usuari) {
		this.usuari = usuari;
	}

	@Column(name="accio_params", length=2048, nullable=true)
	public String getAccioParams() {
		return accioParams;
	}
	public void setAccioParams(String accioParams) {
		if (accioParams != null) {
			if (accioParams.length() > MAX_PARAMETERS_LENGTH)
				this.accioParams = accioParams.substring(0, MAX_PARAMETERS_LENGTH);
			else
				this.accioParams = accioParams;
		} else {
			this.accioParams = accioParams;
		}
	}

	@Column(name="data", nullable=false)
	@Temporal(TemporalType.TIMESTAMP)
	public Date getData() {
		return data;
	}
	public void setData(Date data) {
		this.data = data;
	}

	@Column(name="target_id", nullable=false)
	public String getTargetId() {
		return targetId;
	}
	public void setTargetId(String targetId) {
		this.targetId = targetId;
	}

	@Column(name="bpm_logid")
	public Long getBpmLogId() {
		return bpmLogId;
	}
	public void setBpmLogId(Long bpmLogId) {
		this.bpmLogId = bpmLogId;
	}

	@Column(name="process_instance_id")
	public String getProcessInstanceId() {
		return processInstanceId;
	}
	public void setProcessInstanceId(String processInstanceId) {
		this.processInstanceId = processInstanceId;
	}

	@Column(name="estat", nullable=false)
	public ExpedientLogEstat getEstat() {
		return estat;
	}
	public void setEstat(ExpedientLogEstat estat) {
		this.estat = estat;
	}

	@Column(name="accio_tipus", nullable=false)
	public ExpedientLogAccioTipus getAccioTipus() {
		return accioTipus;
	}
	public void setAccioTipus(ExpedientLogAccioTipus accioTipus) {
		this.accioTipus = accioTipus;
		this.categoria = categoriaPer(accioTipus);
	}

	/** Null si l'expedient s'ha esborrat (la traça es conserva amb el número desnormalitzat). */
	@ManyToOne(optional=true)
	@JoinColumn(name="expedient_id")
	@ForeignKey(name="hel_expedient_logs_fk")
	public Expedient getExpedient() {
		return expedient;
	}
	public void setExpedient(Expedient expedient) {
		this.expedient = expedient;
	}

	@Column(name="ini_retroces", nullable=true)
	public Long getIniciadorRetroces() {
		return iniciadorRetroces;
	}
	public void setIniciadorRetroces(Long iniciadorRetroces) {
		this.iniciadorRetroces = iniciadorRetroces;
	}

	@Column(name="categoria", length=32)
	@Enumerated(EnumType.STRING)
	public ExpedientLogCategoriaEnumDto getCategoria() {
		return categoria;
	}
	public void setCategoria(ExpedientLogCategoriaEnumDto categoria) {
		this.categoria = categoria;
	}

	@Column(name="origen", length=32)
	@Enumerated(EnumType.STRING)
	public OrigenOperacioEnumDto getOrigen() {
		return origen;
	}
	public void setOrigen(OrigenOperacioEnumDto origen) {
		this.origen = origen;
	}

	@Column(name="resultat", length=16)
	@Enumerated(EnumType.STRING)
	public ExpedientLogResultat getResultat() {
		return resultat;
	}
	public void setResultat(ExpedientLogResultat resultat) {
		this.resultat = resultat;
	}

	@Column(name="error", length=1024)
	public String getError() {
		return error;
	}
	public void setError(String error) {
		this.error = retallar(error, MAX_ERROR_LENGTH);
	}

	@Column(name="descripcio", length=1024)
	public String getDescripcio() {
		return descripcio;
	}
	public void setDescripcio(String descripcio) {
		this.descripcio = retallar(descripcio, MAX_DESCRIPCIO_LENGTH);
	}

	/** Codis de les variables i documents afectats (i, si es configura, valors resumits). */
	@Lob
	@Column(name="resum_canvis")
	public String getResumCanvis() {
		return resumCanvis;
	}
	public void setResumCanvis(String resumCanvis) {
		this.resumCanvis = resumCanvis;
	}

	@Column(name="operacio_pare_id")
	public Long getOperacioPareId() {
		return operacioPareId;
	}
	public void setOperacioPareId(Long operacioPareId) {
		this.operacioPareId = operacioPareId;
	}

	@Column(name="execucio_massiva_id")
	public Long getExecucioMassivaId() {
		return execucioMassivaId;
	}
	public void setExecucioMassivaId(Long execucioMassivaId) {
		this.execucioMassivaId = execucioMassivaId;
	}

	@Column(name="expedient_tipus_id")
	public Long getExpedientTipusId() {
		return expedientTipusId;
	}
	public void setExpedientTipusId(Long expedientTipusId) {
		this.expedientTipusId = expedientTipusId;
	}

	@Column(name="entorn_id")
	public Long getEntornId() {
		return entornId;
	}
	public void setEntornId(Long entornId) {
		this.entornId = entornId;
	}

	@Column(name="expedient_numero", length=255)
	public String getExpedientNumero() {
		return expedientNumero;
	}
	public void setExpedientNumero(String expedientNumero) {
		this.expedientNumero = expedientNumero;
	}

	@Column(name="cadena", length=64)
	public String getCadena() {
		return cadena;
	}
	public void setCadena(String cadena) {
		this.cadena = cadena;
	}

	@Column(name="segell_ordre")
	public Long getSegellOrdre() {
		return segellOrdre;
	}
	public void setSegellOrdre(Long segellOrdre) {
		this.segellOrdre = segellOrdre;
	}

	@Column(name="segell_pare")
	public Long getSegellPare() {
		return segellPare;
	}
	public void setSegellPare(Long segellPare) {
		this.segellPare = segellPare;
	}

	@Column(name="segell_anterior", length=64)
	public String getSegellAnterior() {
		return segellAnterior;
	}
	public void setSegellAnterior(String segellAnterior) {
		this.segellAnterior = segellAnterior;
	}

	@Column(name="segell_hash", length=64)
	public String getSegellHash() {
		return segellHash;
	}
	public void setSegellHash(String segellHash) {
		this.segellHash = segellHash;
	}

	@Column(name="segell_algorisme", length=16)
	public String getSegellAlgorisme() {
		return segellAlgorisme;
	}
	public void setSegellAlgorisme(String segellAlgorisme) {
		this.segellAlgorisme = segellAlgorisme;
	}

	@Column(name="resum_hash", length=64)
	public String getResumHash() {
		return resumHash;
	}
	public void setResumHash(String resumHash) {
		this.resumHash = resumHash;
	}

	/**
	 * La cadena es fixa en inserir la fila, perquè l'expedient es pot esborrar (i la fila desvincular) abans que es
	 * segelli.
	 */
	@PrePersist
	public void calcularCadena() {
		if (cadena == null) {
			cadena = cadenaPer(
					expedient != null ? expedient.getId() : null,
					expedientTipusId,
					entornId);
		}
	}

	/** Clau de la cadena de segells d'una fila. */
	public static String cadenaPer(Long expedientId, Long expedientTipusId, Long entornId) {
		if (expedientId != null) {
			return "X" + expedientId;
		}
		if (expedientTipusId != null) {
			return "T" + expedientTipusId;
		}
		if (entornId != null) {
			return "N" + entornId;
		}
		return "G";
	}

	private static String retallar(String text, int max) {
		return text != null && text.length() > max ? text.substring(0, max) : text;
	}

	/** Tipologia agrupada de cada tipus d'acció. */
	public static ExpedientLogCategoriaEnumDto categoriaPer(ExpedientLogAccioTipus tipus) {
		if (tipus == null) {
			return null;
		}
		switch (tipus) {
			case PROCES_VARIABLE_CREAR:
			case PROCES_VARIABLE_MODIFICAR:
			case PROCES_VARIABLE_ESBORRAR:
			case TASCA_FORM_GUARDAR:
			case TASCA_FORM_VALIDAR:
			case TASCA_FORM_RESTAURAR:
				return ExpedientLogCategoriaEnumDto.DADES;
			case PROCES_DOCUMENT_AFEGIR:
			case PROCES_DOCUMENT_MODIFICAR:
			case PROCES_DOCUMENT_ESBORRAR:
			case PROCES_DOCUMENT_ADJUNTAR:
			case PROCES_DOCUMENT_FIRMAR:
			case PROCES_DOCUMENT_SIGNATURA_ESBORRAR:
			case TASCA_DOCUMENT_AFEGIR:
			case TASCA_DOCUMENT_MODIFICAR:
			case TASCA_DOCUMENT_ESBORRAR:
			case TASCA_DOCUMENT_SIGNAR:
				return ExpedientLogCategoriaEnumDto.DOCUMENTS;
			case PROCES_DOCUMENT_PORTAFIRMES:
				return ExpedientLogCategoriaEnumDto.INTEGRACIO;
			case PROCES_SCRIPT_EXECUTAR:
			case TASCA_ACCIO_EXECUTAR:
			case EXPEDIENT_ACCIO:
			case PROCES_EXECUCIO_AUTOMATICA:
				return ExpedientLogCategoriaEnumDto.EXECUCIO;
			case TASCA_REASSIGNAR:
			case TASCA_COMPLETAR:
			case TASCA_SUSPENDRE:
			case TASCA_CONTINUAR:
			case TASCA_CANCELAR:
			case TASCA_MARCAR_FINALITZAR:
			case PROCES_LLAMAR_SUBPROCES:
			case EXPEDIENT_TOKEN_REDIRIGIR:
				return ExpedientLogCategoriaEnumDto.TRAMITACIO;
			case TERMINI_INICIAR:
			case TERMINI_PAUSAR:
			case TERMINI_CONTINUAR:
			case TERMINI_CANCELAR:
			case TERMINI_MODIFICAR:
				return ExpedientLogCategoriaEnumDto.TERMINIS;
			case EXPEDIENT_RETROCEDIR:
			case EXPEDIENT_RETROCEDIR_TASQUES:
			case EXPEDIENT_RETROCEDIR_FLUX:
			case EXPEDIENT_REFER:
			case RETROCES_PURGAR:
				return ExpedientLogCategoriaEnumDto.RETROCES;
			case PROCES_ACTUALITZAR:
			case EXPEDIENT_MIGRAR_ARXIU:
			case ANOTACIO_RELACIONAR:
			case ADMIN_CONFIGURACIO:
				return ExpedientLogCategoriaEnumDto.ADMINISTRACIO;
			case INTERESSAT_CREAR:
			case INTERESSAT_MODIFICAR:
			case INTERESSAT_ESBORRAR:
				return ExpedientLogCategoriaEnumDto.INTERESSATS;
			case ADMIN_DISSENY:
				return ExpedientLogCategoriaEnumDto.DISSENY;
			case ADMIN_PERMIS:
				return ExpedientLogCategoriaEnumDto.PERMISOS;
			default:
				return ExpedientLogCategoriaEnumDto.EXPEDIENT;
		}
	}

	@Transient
	public boolean isTargetTasca() {
		return	accioTipus.equals(ExpedientLogAccioTipus.TASCA_REASSIGNAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_FORM_GUARDAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_FORM_VALIDAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_FORM_RESTAURAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_DOCUMENT_AFEGIR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_DOCUMENT_MODIFICAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_DOCUMENT_ESBORRAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_DOCUMENT_SIGNAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_COMPLETAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_SUSPENDRE) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_CONTINUAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_CANCELAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_ACCIO_EXECUTAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.TASCA_MARCAR_FINALITZAR);
	}
	@Transient
	public boolean isTargetProces() {
		return	accioTipus.equals(ExpedientLogAccioTipus.PROCES_VARIABLE_CREAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_VARIABLE_MODIFICAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_VARIABLE_ESBORRAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_AFEGIR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_MODIFICAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_ESBORRAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_ADJUNTAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_PORTAFIRMES) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_SCRIPT_EXECUTAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_ACTUALITZAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.PROCES_DOCUMENT_FIRMAR);
	}
	@Transient
	public boolean isTargetExpedient() {
		return	accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_INICIAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_MODIFICAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_ATURAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_ANULAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_REPRENDRE) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_RELACIO_AFEGIR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_RELACIO_ESBORRAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_ACCIO) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_FINALITZAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_DESFINALITZAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_MIGRAR_ARXIU) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_TASQUES) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_RETROCEDIR_FLUX) ||
				accioTipus.equals(ExpedientLogAccioTipus.ANOTACIO_RELACIONAR) ||
				accioTipus.equals(ExpedientLogAccioTipus.EXPEDIENT_ESTAT_CANVIAR);
	}

	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result
				+ ((accioParams == null) ? 0 : accioParams.hashCode());
		result = prime * result
				+ ((accioTipus == null) ? 0 : accioTipus.hashCode());
		result = prime * result + ((data == null) ? 0 : data.hashCode());
		result = prime * result
				+ ((expedient == null) ? 0 : expedient.hashCode());
		result = prime * result + ((usuari == null) ? 0 : usuari.hashCode());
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
		ExpedientLog other = (ExpedientLog) obj;
		if (accioParams == null) {
			if (other.accioParams != null)
				return false;
		} else if (!accioParams.equals(other.accioParams))
			return false;
		if (accioTipus != other.accioTipus)
			return false;
		if (data == null) {
			if (other.data != null)
				return false;
		} else if (!data.equals(other.data))
			return false;
		if (expedient == null) {
			if (other.expedient != null)
				return false;
		} else if (!expedient.equals(other.expedient))
			return false;
		if (usuari == null) {
			if (other.usuari != null)
				return false;
		} else if (!usuari.equals(other.usuari))
			return false;
		return true;
	}



	private static final long serialVersionUID = 1L;

}
