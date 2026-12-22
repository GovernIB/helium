package es.caib.helium.logic.retroces;

import java.util.HashMap;
import es.caib.helium.commons.dto.RetrocesEstatDto;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Resource;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.AuditoriaAccioHelper;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.AuditoriaAccio.AuditoriaAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.entity.RetrocesPurga;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;
import es.caib.helium.persistence.repository.RetrocesPurgaRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Purga de la informació de retrocés. Mai no toca l'auditoria: una operació purgada es continua veient al registre,
 * però ja no es pot retrocedir.
 *
 * <p>Regles (globals i sobreescrivibles per tipus d'expedient, vegeu {@link RetrocesConfig}): antiguitat de
 * l'operació, expedient finalitzat i quota d'operacions per expedient. El retrocés temporal necessita tota la cadena
 * d'operacions posteriors, per això la purga sempre talla per una data i esborra tot el que hi ha fins a aquella data,
 * mai operacions soltes del mig. Els documents que només es conservaven pel retrocés (esborrats lògicament o creats
 * per operacions retrocedides) s'esborren físicament quan es purga l'última operació que els referencia.</p>
 *
 * <p>Esborra per lots en transaccions curtes, s'atura quan arriba a la durada màxima i una fila de
 * {@code hel_retroces_purga} evita que dos nodes la facin alhora.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class RetrocesPurgaHelper {

	@Resource
	@org.springframework.context.annotation.Lazy
	private AuditoriaSegellHelper auditoriaSegellHelper;

	/** Un node que ha començat una purga fa més d'aquest temps es considera aturat. */
	private static final int CADUCITAT_BLOQUEIG_HORES = 12;

	@Resource
	private RetrocesConfig config;
	@Resource
	private es.caib.helium.persistence.repository.RetrocesPuntRepository retrocesPuntRepository;
	@Resource
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Resource
	private RetrocesPurgaRepository retrocesPurgaRepository;
	@Resource
	private es.caib.helium.persistence.repository.RetrocesDocumentRepository retrocesDocumentRepository;
	@javax.annotation.Resource
	@org.springframework.context.annotation.Lazy
	private AuditoriaManifestHelper auditoriaManifestHelper;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private AuditoriaAccioRepository auditoriaAccioRepository;
	@Resource
	@Lazy
	private DocumentHelperV3 documentHelper;
	@Resource
	private PlatformTransactionManager transactionManager;
	@Resource
	@Lazy
	private AuditoriaAccioHelper auditoriaAccioHelper;
	@Resource
	@Lazy
	private AuditoriaArxiuHelper auditoriaArxiuHelper;
	@Resource
	@Lazy
	private HistoricMotorPurgaHelper historicMotorPurgaHelper;

	/**
	 * Data de tall "sense límit" (31/12/9999): purga totes les operacions de l'expedient. No pot ser més enllà, perquè
	 * Oracle no admet dates posteriors a l'any 9999 (amb {@code Long.MAX_VALUE} les consultes fallaven).
	 */
	static Date senseLimit() {
		return new Date(253402214400000L);
	}

	/** Purga programada: aplica les regles a tots els tipus d'expedient. */
	public void purgar() {
		purgar(null, null);
	}

	/**
	 * Purga la informació de retrocés.
	 *
	 * @param expedientTipusId
	 *            Si s'informa (purga manual), només aquest tipus.
	 * @param expedientId
	 *            Si s'informa (purga manual), tota la informació d'aquest expedient, sense aplicar les regles.
	 */
	public void purgar(Long expedientTipusId, Long expedientId) {
		String node = node();
		Date inici = new Date();
		if (!agafarBloqueig(node, inici)) {
			log.info("La purga del retrocés ja s'està executant en un altre node");
			return;
		}
		long limit = inici.getTime() + config.getPurgaDuradaMaxMinuts() * 60_000L;
		long[] comptadors = new long[4]; // expedients, operacions, documents, expedients amb l'auditoria arxivada
		String error = null;
		try {
			if (expedientId != null) {
				Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
				if (expedient != null) {
					purgarLot(java.util.Collections.singletonMap(expedientId, senseLimit()), comptadors);
				}
			} else {
				List<Long> tipusIds = expedientTipusId != null
						? java.util.Collections.singletonList(expedientTipusId)
						: retrocesOperacioRepository.findExpedientTipusIds();
				for (Long tipusId : tipusIds) {
					if (System.currentTimeMillis() > limit) {
						break;
					}
					Map<Long, Date> talls = calcularTalls(tipusId);
					List<Long> expedients = new ArrayList<>(talls.keySet());
					int lot = Math.max(1, config.getPurgaLot());
					for (int i = 0; i < expedients.size(); i += lot) {
						if (System.currentTimeMillis() > limit) {
							log.info("La purga del retrocés s'atura per durada màxima; continuarà a la propera execució");
							return;
						}
						Map<Long, Date> parcial = new LinkedHashMap<>();
						for (Long id : expedients.subList(i, Math.min(i + lot, expedients.size()))) {
							parcial.put(id, talls.get(id));
						}
						purgarLot(parcial, comptadors);
					}
				}
				if (expedientTipusId == null && System.currentTimeMillis() <= limit) {
					// Auditoria: arxivat dels expedients finalitzats, degradació i retenció final
					comptadors[3] += auditoriaArxiuHelper.executar(limit);
				}
				if (expedientTipusId == null && System.currentTimeMillis() <= limit) {
					// Historial del motor dels expedients finalitzats sense informació de retrocés
					historicMotorPurgaHelper.purgar(limit);
				}
			}
		} catch (Exception ex) {
			error = ex.getMessage();
			log.error("Error purgant la informació de retrocés", ex);
		} finally {
			alliberarBloqueig(comptadors, error);
		}
	}

	/**
	 * Elimina tota la informació de retrocés d'un expedient ("Eliminar informació de retrocés", també en
	 * execució massiva i amb el handler predefinit), dins la transacció en curs. L'auditoria es conserva i la
	 * purga hi queda com una operació de l'expedient.
	 *
	 * @return el nombre d'operacions purgades.
	 */
	public long buidarExpedient(Expedient expedient) {
		long[] comptadors = new long[3];
		purgarExpedient(expedient.getId(), senseLimit(), comptadors);
		// Sense deltes, els punts de retrocés ja no permeten tornar-hi ni comparar
		retrocesPuntRepository.deleteByExpedientId(expedient.getId());
		auditoriaAccioHelper.registrarAccio(
				expedient.getId(),
				AuditoriaAccioTipus.RETROCES_PURGAR,
				"operacions=" + comptadors[1] + ", documents=" + comptadors[2]);
		return comptadors[1];
	}

	/** Estat per a la pantalla d'administració. */
	public RetrocesEstatDto estat() {
		RetrocesEstatDto estat = new RetrocesEstatDto();
		estat.setPurgaCron(config.getPurgaCron());
		retrocesPurgaRepository.findById(RetrocesPurga.CODI).ifPresent(purga -> {
			estat.setPurgaNode(purga.getNode());
			estat.setPurgaDataInici(purga.getDataInici());
			estat.setPurgaDataFi(purga.getDataFi());
			estat.setPurgaExpedients(purga.getExpedients());
			estat.setPurgaOperacions(purga.getOperacions());
			estat.setPurgaDocuments(purga.getDocuments());
			estat.setPurgaArxivats(purga.getArxivats());
			estat.setPurgaError(purga.getError());
		});
		Map<Long, Object[]> volum = new HashMap<>();
		for (Object[] fila : retrocesOperacioRepository.findEstadistiquesPerTipus()) {
			volum.put((Long) fila[0], fila);
		}
		for (ExpedientTipus tipus : expedientTipusRepository.findAll()) {
			Object[] fila = volum.get(tipus.getId());
			if (!tipus.isAmbRetroaccio() && fila == null
					&& config.getAuditoriaArxivarMode(tipus) == RetrocesConfig.ModeArxivat.NO
					&& !config.isAuditoriaConsultes(tipus)) {
				continue;
			}
			RetrocesEstatDto.Tipus dto = new RetrocesEstatDto.Tipus();
			dto.setId(tipus.getId());
			dto.setCodi(tipus.getCodi());
			dto.setNom(tipus.getNom());
			dto.setActiu(config.isActiu(tipus));
			dto.setOperacions(fila != null ? ((Number) fila[1]).longValue() : 0);
			dto.setBytes(fila != null && fila[2] != null ? ((Number) fila[2]).longValue() : 0);
			dto.setPurgaDies(config.getPurgaDies(tipus));
			dto.setPurgaDiesFinalitzat(config.getPurgaDiesFinalitzat(tipus));
			dto.setPurgaMaxOperacions(config.getPurgaMaxOperacions(tipus));
			dto.setArxivatMode(config.getAuditoriaArxivarMode(tipus).name());
			dto.setArxivatDiesFinalitzat(config.getAuditoriaArxivarDiesFinalitzat(tipus));
			dto.setDegradarAnys(config.getAuditoriaDegradarAnys(tipus));
			dto.setPurgaAnys(config.getAuditoriaPurgaAnys(tipus));
			dto.setConsultes(config.isAuditoriaConsultes(tipus));
			dto.setConsultesPurgaDies(config.getAuditoriaConsultesPurgaDies(tipus));
			estat.getTipus().add(dto);
		}
		omplirEstatFitxers(estat);
		auditoriaManifestHelper.omplirEstat(estat);
		auditoriaSegellHelper.omplirEstat(estat);
		estat.getTipus().sort(java.util.Comparator.comparing(RetrocesEstatDto.Tipus::getCodi, java.util.Comparator.nullsLast(String::compareTo)));
		return estat;
	}

	/** Màxim de temps per comprovar que hi són els fitxers referenciats (pantalla d'administració). */
	private static final long COMPROVACIO_FITXERS_MS = 5_000;

	/**
	 * Operacions amb la informació al sistema de fitxers i fitxers referenciats que no hi són. Amb el mode desactivat o
	 * sense arrel, les operacions ja desades a fitxers no es poden retrocedir fins que es torni a configurar l'arrel.
	 */
	private void omplirEstatFitxers(RetrocesEstatDto estat) {
		estat.setFitxersActiu(MagatzemFitxers.isActiuRetroces());
		estat.setEmmagatzematgeExtern(MagatzemFitxers.isActiuRetrocesAuditoria());
		estat.setEmmagatzematgeDescripcio(MagatzemFitxers.getDescripcio());
		for (Object[] fila : retrocesOperacioRepository.findEstadistiquesFitxers()) {
			estat.setFitxersOperacions(((Number) fila[0]).longValue());
			estat.setFitxersBytes(((Number) fila[1]).longValue());
		}
		if (estat.getFitxersOperacions() == 0) {
			return;
		}
		List<String> fitxers = retrocesOperacioRepository.findFitxers();
		estat.setFitxersReferenciats(fitxers.size());
		if (!estat.isEmmagatzematgeExtern()) {
			return;
		}
		long limit = System.currentTimeMillis() + COMPROVACIO_FITXERS_MS;
		for (String fitxer : fitxers) {
			if (System.currentTimeMillis() > limit) {
				break;
			}
			estat.setFitxersComprovats(estat.getFitxersComprovats() + 1);
			if (!MagatzemFitxers.existeix(fitxer)) {
				estat.setFitxersNoTrobats(estat.getFitxersNoTrobats() + 1);
			}
		}
	}

	/** Purga tota la informació de retrocés de l'expedient (en arxivar-ne l'auditoria), dins la transacció en curs. */
	public void purgarTot(Long expedientId) {
		purgarExpedient(expedientId, senseLimit(), new long[3]);
	}

	/** Data fins a la qual es purga cada expedient del tipus (la més restrictiva de les regles). */
	private Map<Long, Date> calcularTalls(Long expedientTipusId) {
		Map<Long, Date> talls = new LinkedHashMap<>();
		ExpedientTipus tipus = expedientTipusRepository.findById(expedientTipusId).orElse(null);
		Date ara = new Date();
		if (tipus == null || !config.isActiu(tipus)) {
			// Sense retrocés actiu, la informació que quedi ja no serveix
			afegirTalls(talls, retrocesOperacioRepository.findTallsPerData(expedientTipusId, new Date(ara.getTime() + 1000)));
			return talls;
		}
		int dies = config.getPurgaDies(tipus);
		if (dies > 0) {
			afegirTalls(talls, retrocesOperacioRepository.findTallsPerData(expedientTipusId, menysDies(ara, dies)));
		}
		int diesFinalitzat = config.getPurgaDiesFinalitzat(tipus);
		if (diesFinalitzat >= 0) {
			afegirTalls(talls, retrocesOperacioRepository.findTallsPerFinalitzacio(expedientTipusId, menysDies(ara, diesFinalitzat)));
		}
		int maxim = config.getPurgaMaxOperacions(tipus);
		if (maxim > 0) {
			for (Object[] fila : retrocesOperacioRepository.findExpedientsPerSobreQuota(expedientTipusId, maxim)) {
				Long expedientId = (Long) fila[0];
				List<Date> dates = retrocesOperacioRepository.findDatesByExpedientIdDesc(expedientId);
				if (dates.size() > maxim) {
					afegirTall(talls, expedientId, dates.get(maxim));
				}
			}
		}
		return talls;
	}

	private void purgarLot(Map<Long, Date> talls, long[] comptadors) {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		template.executeWithoutResult(status -> {
			for (Map.Entry<Long, Date> tall : talls.entrySet()) {
				purgarExpedient(tall.getKey(), tall.getValue(), comptadors);
			}
		});
	}

	private void purgarExpedient(Long expedientId, Date tall, long[] comptadors) {
		// Documents que referencien les operacions que es purguen
		Set<Long> documents = new HashSet<>();
		for (RetrocesOperacio operacio : retrocesOperacioRepository.findAmbDocumentsFins(expedientId, tall)) {
			afegirDocuments(operacio, documents);
		}
		List<String> fitxers = retrocesOperacioRepository.findFitxersFins(expedientId, tall);
		int esborrades = retrocesOperacioRepository.deleteFins(expedientId, tall);
		retrocesDocumentRepository.deleteFins(expedientId, tall);
		esborrarFitxersSenseUs(fitxers);
		comptadors[0]++;
		comptadors[1] += esborrades;
		if (documents.isEmpty()) {
			return;
		}
		// Els que encara referencien operacions que es poden retrocedir es conserven
		for (RetrocesOperacio operacio : retrocesOperacioRepository.findAmbDocumentsFins(expedientId, senseLimit())) {
			Set<Long> usats = new HashSet<>();
			if (!afegirDocuments(operacio, usats)) {
				// No se sap quins documents fa servir: no se n'esborra cap
				return;
			}
			documents.removeAll(usats);
		}
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		for (Long documentStoreId : documents) {
			try {
				if (documentHelper.esborrarDocumentOrfe(expedient, documentStoreId)) {
					comptadors[2]++;
				}
			} catch (Exception ex) {
				log.warn("No s'ha pogut esborrar el document orfe {} de l'expedient {}: {}",
						documentStoreId, expedientId, ex.getMessage());
			}
		}
	}

	/**
	 * Esborra, en confirmar, els fitxers que ja no referencia cap operació: un {@code .pack} quan la purga n'ha esborrat
	 * totes les operacions (la purga talla per data, per això els dels mesos antics s'esborren sencers) i els fitxers
	 * antics, un per operació.
	 */
	void esborrarFitxersSenseUs(List<String> fitxers) {
		for (String fitxer : fitxers) {
			if (retrocesOperacioRepository.countByFitxer(fitxer) == 0) {
				MagatzemFitxers.esborrarEnConfirmar(fitxer);
			}
		}
	}

	/** Afegeix els documents que referencia l'operació; false si no se'n poden llegir les dades. */
	private static boolean afegirDocuments(RetrocesOperacio operacio, Set<Long> documents) {
		RetrocesDades dades;
		try {
			dades = RetrocesHelper.descomprimir(operacio.getDades());
		} catch (FitxerNoDisponibleException ex) {
			// Sense les dades no se'n coneixen els documents: es conserven (orfes) en lloc d'esborrar-ne cap de més
			log.warn("Purga: no s'han pogut llegir els documents de l'operació {}: {}", operacio.getAccioId(), ex.getMessage());
			return false;
		}
		for (RetrocesDelta delta : dades.getDeltes()) {
			if (delta.getT() == RetrocesDelta.Tipus.DOCUMENT) {
				if (delta.getA() != null) {
					documents.add(Long.valueOf(delta.getA()));
				}
				if (delta.getD() != null) {
					documents.add(delta.getD());
				}
			}
		}
		return true;
	}

	private boolean agafarBloqueig(String node, Date ara) {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		Boolean agafat = template.execute(status -> {
			if (!retrocesPurgaRepository.existsById(RetrocesPurga.CODI)) {
				RetrocesPurga purga = new RetrocesPurga();
				purga.setCodi(RetrocesPurga.CODI);
				purga.setNode(node);
				purga.setDataInici(ara);
				retrocesPurgaRepository.saveAndFlush(purga);
				return true;
			}
			Calendar caducitat = Calendar.getInstance();
			caducitat.setTime(ara);
			caducitat.add(Calendar.HOUR_OF_DAY, -CADUCITAT_BLOQUEIG_HORES);
			return retrocesPurgaRepository.agafarBloqueig(RetrocesPurga.CODI, node, ara, caducitat.getTime()) == 1;
		});
		return Boolean.TRUE.equals(agafat);
	}

	private void alliberarBloqueig(long[] comptadors, String error) {
		try {
			TransactionTemplate template = new TransactionTemplate(transactionManager);
			template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
			template.executeWithoutResult(status -> {
				RetrocesPurga purga = retrocesPurgaRepository.findById(RetrocesPurga.CODI).orElse(null);
				if (purga != null) {
					purga.setDataFi(new Date());
					purga.setExpedients(comptadors[0]);
					purga.setOperacions(comptadors[1]);
					purga.setDocuments(comptadors[2]);
					purga.setArxivats(comptadors[3]);
					purga.setError(error != null && error.length() > 1024 ? error.substring(0, 1024) : error);
				}
				// La purga queda a l'auditoria (sense expedient)
				AuditoriaAccio log = new AuditoriaAccio(
						null,
						RetrocesHelper.usuariActual(),
						RetrocesPurga.CODI,
						AuditoriaAccioTipus.RETROCES_PURGAR);
				log.setAccioParams("expedients=" + comptadors[0] + ", operacions=" + comptadors[1]
						+ ", documents=" + comptadors[2] + ", arxivats=" + comptadors[3]);
				log.setOrigen(es.caib.helium.commons.utils.OrigenOperacio.getOrigen());
				if (error != null) {
					log.setResultat(AuditoriaAccio.AuditoriaAccioResultat.ERROR);
					log.setError(error);
				}
				auditoriaAccioRepository.save(log);
			});
		} catch (Exception ex) {
			log.error("No s'ha pogut alliberar el bloqueig de la purga del retrocés", ex);
		}
	}

	private static void afegirTalls(Map<Long, Date> talls, List<Object[]> files) {
		for (Object[] fila : files) {
			afegirTall(talls, (Long) fila[0], (Date) fila[1]);
		}
	}

	private static void afegirTall(Map<Long, Date> talls, Long expedientId, Date data) {
		Date actual = talls.get(expedientId);
		if (data != null && (actual == null || data.after(actual))) {
			talls.put(expedientId, data);
		}
	}

	private static Date menysDies(Date data, int dies) {
		Calendar calendar = Calendar.getInstance();
		calendar.setTime(data);
		calendar.add(Calendar.DAY_OF_MONTH, -dies);
		return calendar.getTime();
	}

	private static String node() {
		try {
			return InetAddress.getLocalHost().getHostName() + "/" + ProcessHandle.current().pid();
		} catch (Exception ex) {
			return "desconegut/" + ProcessHandle.current().pid();
		}
	}

}
