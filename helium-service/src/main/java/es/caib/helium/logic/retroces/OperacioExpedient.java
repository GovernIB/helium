package es.caib.helium.logic.retroces;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import lombok.Getter;
import lombok.Setter;

/**
 * El que fa una operació sobre un expedient dins una transacció: la fila d'auditoria arrel, les niades i els valors
 * anteriors de tot el que modifica. Es recull en memòria i s'escriu en una sola inserció en confirmar la transacció
 * ({@link RetrocesHelper#tancar}).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class OperacioExpedient {

	private final Long expedientId;
	private Long expedientTipusId;
	private Long entornId;
	private String expedientNumero;
	private String processInstanceId;
	private boolean retrocesActiu;
	private int valorMaxBytes;
	private int documentMaxBytes;
	private boolean auditoriaValors;
	private OrigenOperacioEnumDto origen;
	private Long execucioMassivaId;

	/** Primera fila d'auditoria de la transacció: l'operació. */
	private AuditoriaAccio arrel;
	/** Files niades (operacions fetes dins l'arrel). */
	private final List<AuditoriaAccio> accions = new ArrayList<>();
	/** Camps de l'expedient en obrir l'operació. */
	private Map<String, String> campsExpedient;
	/** Foto del motor d'abans de l'operació. */
	private EstatMotorDto motor;
	private final Map<String, RetrocesDelta> deltes = new LinkedHashMap<>();
	/** Codis de documents per document (deltes de contingut), per filtrar els "No retrocedir valor". */
	private final Map<Long, String[]> documentsContingut = new LinkedHashMap<>();
	private final Set<String> codisDades = new TreeSet<>();
	private final Set<String> codisDocuments = new TreeSet<>();
	private final Map<String, String> valorsAuditoria = new LinkedHashMap<>();
	/** Instància de procés de cada dada amb valors a l'auditoria (per saber si és "No retrocedir valor"). */
	private final Map<String, String> processosValorsAuditoria = new java.util.HashMap<>();
	private boolean bloquejant;
	/** Punts de retrocés marcats per handlers dins l'operació: es desen en tancar-la, ancorats "abans" de l'arrel. */
	private final List<String> punts = new ArrayList<>();
	private String error;
	/** Efectes externs dels handlers i scripts executats dins l'operació. */
	private final List<RetrocesCompensacio> compensacions = new ArrayList<>();
	/** Informació pròpia d'una operació de retrocés o de refer. */
	private RetrocesDades extra;

	public OperacioExpedient(Long expedientId) {
		this.expedientId = expedientId;
	}

	/** Una variable ha canviat. Els valors són el DadesValor en JSON ("null" si el valor és nul, null si no hi era). */
	void registrarDada(String p, String k, String codi, String anterior, String nou) {
		codisDades.add(codi);
		if (auditoriaValors) {
			valorsAuditoria.putIfAbsent(codi, RetrocesHelper.resumValorDada(anterior));
			processosValorsAuditoria.putIfAbsent(codi, p);
			valorsAuditoria.put(codi + "→", RetrocesHelper.resumValorDada(nou));
		}
		if (!retrocesActiu) {
			return;
		}
		String clau = RetrocesDelta.clau(RetrocesDelta.Tipus.DADA, p, k, codi);
		RetrocesDelta delta = deltes.get(clau);
		if (delta == null) {
			delta = new RetrocesDelta(RetrocesDelta.Tipus.DADA, p, k, codi);
			delta.setE(anterior != null);
			if (anterior != null && anterior.length() > valorMaxBytes) {
				delta.setNr(true);
			} else {
				delta.setA(anterior);
			}
			deltes.put(clau, delta);
		}
		delta.setH(RetrocesHelper.hash(nou));
	}

	/** Un document s'enllaçarà, se substituirà o es desenllaçarà d'un procés o tasca (abans del canvi). */
	void registrarEnllac(String p, String k, String codi, Long documentStoreAnterior) {
		codisDocuments.add(codi);
		if (!retrocesActiu) {
			return;
		}
		String clau = RetrocesDelta.clau(RetrocesDelta.Tipus.DOCUMENT, p, k, codi);
		if (!deltes.containsKey(clau)) {
			RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.DOCUMENT, p, k, codi);
			delta.setE(documentStoreAnterior != null);
			delta.setA(documentStoreAnterior != null ? documentStoreAnterior.toString() : null);
			deltes.put(clau, delta);
		}
	}

	/**
	 * Un document desenllaçat en aquesta operació s'esborrarà de debò (massa gran per conservar-lo): els desenllaços
	 * que el tenien com a document anterior ja no es poden desfer.
	 */
	void marcarDocumentNoConservat(Long documentStoreId) {
		String id = documentStoreId.toString();
		for (RetrocesDelta delta : deltes.values()) {
			if (delta.getT() == RetrocesDelta.Tipus.DOCUMENT && id.equals(delta.getA())) {
				delta.setNr(true);
			}
		}
	}

	/** Les metadades o el contingut d'un document canviaran (abans del canvi). */
	void registrarContingut(Long documentStoreId, String codi, String processInstanceId, String anterior, boolean noRestaurable) {
		codisDocuments.add(codi);
		if (!retrocesActiu) {
			return;
		}
		String clau = RetrocesDelta.clau(RetrocesDelta.Tipus.DOCUMENT_CONTINGUT, null, null, documentStoreId.toString());
		if (!deltes.containsKey(clau)) {
			RetrocesDelta delta = new RetrocesDelta(RetrocesDelta.Tipus.DOCUMENT_CONTINGUT, null, null, documentStoreId.toString());
			delta.setE(true);
			delta.setA(anterior);
			delta.setNr(noRestaurable);
			deltes.put(clau, delta);
			documentsContingut.put(documentStoreId, new String[] {codi, processInstanceId});
		}
	}

	/** Si ja s'ha desat l'estat anterior del document en aquesta operació. */
	boolean teContingut(Long documentStoreId) {
		return deltes.containsKey(RetrocesDelta.clau(RetrocesDelta.Tipus.DOCUMENT_CONTINGUT, null, null, documentStoreId.toString()));
	}

	/** Versió de l'Arxiu que deixa l'operació en un document del qual s'ha desat el contingut anterior. */
	void registrarVersioArxiu(Long documentStoreId, String versio) {
		RetrocesDelta delta = deltes.get(RetrocesDelta.clau(RetrocesDelta.Tipus.DOCUMENT_CONTINGUT, null, null, documentStoreId.toString()));
		if (delta != null) {
			delta.setV(versio);
		}
	}

	boolean teCanvis() {
		return !deltes.isEmpty() || !codisDades.isEmpty() || !codisDocuments.isEmpty() || !compensacions.isEmpty();
	}

	List<AuditoriaAccio> getTotsElsLogs() {
		List<AuditoriaAccio> tots = new ArrayList<>();
		if (arrel != null) {
			tots.add(arrel);
		}
		tots.addAll(accions);
		return tots;
	}

}
