package es.caib.helium.logic.retroces;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.annotation.Resource;

import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import es.caib.helium.commons.dto.ExpedientLogCategoriaEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.persistence.entity.AuditoriaResum;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaCadenaRepository;
import es.caib.helium.persistence.repository.AuditoriaResumRepository;
import es.caib.helium.persistence.repository.DocumentStoreRepository;
import es.caib.helium.persistence.repository.ExpedientLoggerRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * Arxivat de l'auditoria dels expedients finalitzats en un document intern ({@code auditoria.jsonl.gz}: una línia
 * JSON per fila, amb el hash SHA-256 a l'expedient), amb un índex resum per a les cerques transversals, i els dos
 * altres nivells de control del volum: degradació (esborrar el resum de canvis de les files antigues) i retenció
 * final. Tot és configurable per tipus d'expedient (vegeu {@link RetrocesConfig}); per defecte no fa res.
 *
 * <p>El document no és de l'expedient electrònic: és un {@link DocumentStore} sense enllaç a l'expedient (no surt a
 * la llista de documents, ni a l'índex ENI ni a les exportacions) i només es llegeix des de la pestanya Registre, de
 * manera transparent ({@link #logsArxivats}).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class AuditoriaArxiuHelper {

	/** Codi del document intern i prefix de la seva "instància de procés" (no correspon a cap procés real). */
	static final String CODI_DOCUMENT = "__auditoria__";
	static final String PREFIX_PROCES = DocumentStore.PREFIX_AUDITORIA;

	private static final ObjectMapper MAPPER = new ObjectMapper()
			.setSerializationInclusion(JsonInclude.Include.NON_NULL)
			.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

	@Resource
	private RetrocesConfig config;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private ExpedientLoggerRepository expedientLoggerRepository;
	@Resource
	private AuditoriaResumRepository auditoriaResumRepository;
	@Resource
	private DocumentStoreRepository documentStoreRepository;
	@Resource
	@Lazy
	private RetrocesPurgaHelper retrocesPurgaHelper;
	@Resource
	private PlatformTransactionManager transactionManager;
	@Resource
	@Lazy
	private AuditoriaSegellHelper auditoriaSegellHelper;
	@Resource
	private AuditoriaCadenaRepository auditoriaCadenaRepository;
	@Resource
	@Lazy
	private AuditoriaConsultaHelper auditoriaConsultaHelper;

	/**
	 * Execució programada (dins la purga, amb el seu bloqueig entre nodes): arxiva els expedients finalitzats que
	 * toquen, degrada i aplica la retenció final.
	 *
	 * @param limit hora (en ms) a partir de la qual s'atura; continuarà a la propera execució.
	 * @return el nombre d'expedients amb l'auditoria arxivada.
	 */
	public int executar(long limit) {
		int arxivats = 0;
		for (ExpedientTipus tipus : expedientTipusRepository.findAll()) {
			if (System.currentTimeMillis() > limit) {
				return arxivats;
			}
			try {
				if (config.getAuditoriaArxivarMode(tipus) == RetrocesConfig.ModeArxivat.DOCUMENT) {
					arxivats += arxivarTipus(tipus, limit);
				}
				degradarIPurgar(tipus);
				auditoriaConsultaHelper.purgar(tipus);
			} catch (Exception ex) {
				log.error("Error arxivant o purgant l'auditoria del tipus d'expedient {}", tipus.getCodi(), ex);
			}
		}
		// Files sense tipus (p. ex. les purgues del retrocés): valors globals
		degradarIPurgar(null);
		auditoriaConsultaHelper.purgar(null);
		return arxivats;
	}

	private int arxivarTipus(ExpedientTipus tipus, long limit) {
		int arxivats = 0;
		Date data = menysDies(new Date(), config.getAuditoriaArxivarDiesFinalitzat(tipus));
		List<Long> expedients = expedientLoggerRepository.findExpedientsFinalitzatsAmbAuditoria(
				tipus.getId(),
				data,
				PageRequest.of(0, Math.max(1, config.getPurgaLot())));
		for (Long expedientId : expedients) {
			if (System.currentTimeMillis() > limit) {
				return arxivats;
			}
			try {
				Integer files = transaccioNova().execute(status -> arxivar(expedientId));
				if (files != null && files > 0) {
					arxivats++;
				}
			} catch (Exception ex) {
				log.error("No s'ha pogut arxivar l'auditoria de l'expedient {}", expedientId, ex);
			}
		}
		return arxivats;
	}

	/**
	 * Arxiva l'auditoria de l'expedient: genera el document amb totes les files (les d'un document anterior, si es va
	 * desfinalitzar, i les de la taula), en desa el hash i l'índex resum i esborra les files de la taula i la
	 * informació de retrocés que quedi.
	 *
	 * @return el nombre de files arxivades, o 0 si no n'hi havia cap a la taula.
	 */
	public int arxivar(Long expedientId) {
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		if (expedient == null) {
			return 0;
		}
		List<ExpedientLog> files = expedientLoggerRepository.findAmbExpedientIdOrdenatsPerData(expedientId);
		if (files.isEmpty()) {
			return 0;
		}
		if (auditoriaSegellHelper.tePendents(expedientId)) {
			// Un cop arxivades, les files ja no es podrien segellar: s'arxivarà a la propera execució
			log.info("L'auditoria de l'expedient {} té files sense segellar: no s'arxiva encara", expedientId);
			return 0;
		}
		List<Fila> totes = new ArrayList<>(llegirDocument(expedient));
		for (ExpedientLog log : files) {
			totes.add(Fila.de(log));
		}
		totes.sort(Comparator.comparing(Fila::getData, Comparator.nullsFirst(Comparator.naturalOrder()))
				.thenComparing(Fila::getId, Comparator.nullsFirst(Comparator.naturalOrder())));
		byte[] contingut = escriure(totes);
		// Document nou (una versió nova si ja n'hi havia un)
		Long anterior = expedient.getAuditoriaDocumentId();
		Date ara = new Date();
		DocumentStore document = new DocumentStore(
				PREFIX_PROCES + expedient.getId(),
				CODI_DOCUMENT,
				ara,
				ara,
				"auditoria-" + expedient.getId() + ".jsonl.gz");
		document.setArxiuContingut(contingut);
		document = documentStoreRepository.save(document);
		expedient.setAuditoriaDocumentId(document.getId());
		expedient.setAuditoriaHash(hash(contingut));
		expedient.setAuditoriaDataArxivat(ara);
		expedient.setAuditoriaOperacions((int) totes.stream().filter(f -> f.getOperacioPareId() == null).count());
		if (anterior != null) {
			documentStoreRepository.deleteById(anterior);
		}
		if (config.isAuditoriaArxivarResum(expedient.getTipus())) {
			desarResum(expedient, totes);
		}
		// La informació de retrocés que quedi referencia les files: ja no es pot retrocedir
		retrocesPurgaHelper.purgarTot(expedientId);
		expedientLoggerRepository.deleteByExpedientId(expedientId);
		log.info("Auditoria de l'expedient {} arxivada ({} files)", expedientId, totes.size());
		return files.size();
	}

	/**
	 * Files d'auditoria arxivades de l'expedient, com a entitats no persistides (per mostrar-les igual que les de la
	 * taula). Buida si no n'hi ha.
	 *
	 * @throws IllegalStateException si el document no existeix o el hash no coincideix.
	 */
	public List<ExpedientLog> logsArxivats(Expedient expedient) {
		List<ExpedientLog> logs = new ArrayList<>();
		for (Fila fila : llegirDocument(expedient)) {
			logs.add(fila.aLog(expedient));
		}
		return logs;
	}

	/** Una fila d'auditoria arxivada de l'expedient, o null. */
	public ExpedientLog logArxivat(Expedient expedient, Long logId) {
		for (Fila fila : llegirDocument(expedient)) {
			if (logId.equals(fila.getId())) {
				return fila.aLog(expedient);
			}
		}
		return null;
	}

	/**
	 * Torna l'auditoria arxivada a la taula (abans d'esborrar l'expedient, perquè l'auditoria es conservi
	 * desvinculada com la de qualsevol altre expedient) i esborra el document. L'índex resum es conserva.
	 */
	public void desarxivar(Expedient expedient) {
		if (expedient.getAuditoriaDocumentId() == null) {
			return;
		}
		Map<Long, Long> idsNous = new HashMap<>();
		List<Fila> files = llegirDocument(expedient);
		// Primer les operacions i després les accions niades (que referencien l'id nou de la seva operació)
		for (boolean niades : new boolean[] {false, true}) {
			for (Fila fila : files) {
				if ((fila.getOperacioPareId() != null) != niades) {
					continue;
				}
				ExpedientLog log = fila.aLog(expedient);
				log.setId(null);
				if (fila.getOperacioPareId() != null) {
					log.setOperacioPareId(idsNous.get(fila.getOperacioPareId()));
				}
				idsNous.put(fila.getId(), expedientLoggerRepository.save(log).getId());
			}
		}
		Long documentId = expedient.getAuditoriaDocumentId();
		expedient.setAuditoriaDocumentId(null);
		expedient.setAuditoriaHash(null);
		expedient.setAuditoriaDataArxivat(null);
		expedient.setAuditoriaOperacions(null);
		documentStoreRepository.deleteById(documentId);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Degradació i retenció final

	private void degradarIPurgar(ExpedientTipus tipus) {
		int degradar = config.getAuditoriaDegradarAnys(tipus);
		int purgar = config.getAuditoriaPurgaAnys(tipus);
		if (degradar <= 0 && purgar <= 0) {
			return;
		}
		transaccioNova().executeWithoutResult(status -> {
			Long tipusId = tipus != null ? tipus.getId() : null;
			if (degradar > 0) {
				int files = expedientLoggerRepository.degradar(menysAnys(degradar), tipusId == null, tipusId);
				if (files > 0) {
					log.info("Auditoria degradada: {} files (tipus {})", files, tipus != null ? tipus.getCodi() : "-");
				}
			}
			if (purgar > 0) {
				Date data = menysAnys(purgar);
				// La verificació de la integritat ha d'acceptar que falten aquestes files
				auditoriaCadenaRepository.marcarPurgat(data, tipusId == null, tipusId);
				int files = expedientLoggerRepository.purgarFins(data, tipusId == null, tipusId);
				if (tipusId != null) {
					// Documents d'auditoria arxivada dels expedients finalitzats abans de la data
					for (Long expedientId : expedientRepository.findAmbAuditoriaArxivadaFins(tipusId, data)) {
						expedientRepository.findById(expedientId).ifPresent(expedient -> {
							Long documentId = expedient.getAuditoriaDocumentId();
							long ordreArxivat = ordreMaximArxivat(expedient);
							expedient.setAuditoriaDocumentId(null);
							expedient.setAuditoriaHash(null);
							expedient.setAuditoriaOperacions(null);
							documentStoreRepository.deleteById(documentId);
							auditoriaResumRepository.deleteByExpedientId(expedientId);
							auditoriaSegellHelper.marcarCadenaPurgada(expedientId, ordreArxivat);
						});
					}
				}
				if (files > 0) {
					log.info("Auditoria purgada: {} files (tipus {})", files, tipus != null ? tipus.getCodi() : "-");
				}
			}
		});
	}

	/** Ordre de segell més alt de les files arxivades de l'expedient (0 si no se'n pot llegir cap). */
	private long ordreMaximArxivat(Expedient expedient) {
		try {
			long maxim = 0;
			for (Fila fila : llegirDocument(expedient)) {
				if (fila.getSegellOrdre() != null && fila.getSegellOrdre() > maxim) {
					maxim = fila.getSegellOrdre();
				}
			}
			return maxim;
		} catch (IllegalStateException ex) {
			log.warn("No s'ha pogut llegir l'auditoria arxivada de l'expedient {} abans d'esborrar-la: {}", expedient.getId(), ex.getMessage());
			return 0;
		}
	}

	// ---------------------------------------------------------------------------------------------------------------

	private void desarResum(Expedient expedient, List<Fila> files) {
		auditoriaResumRepository.deleteByExpedientId(expedient.getId());
		Map<String, AuditoriaResum> perUsuari = new LinkedHashMap<>();
		Map<String, Map<String, Integer>> categories = new HashMap<>();
		for (Fila fila : files) {
			if (fila.getOperacioPareId() != null || fila.getUsuari() == null) {
				continue;
			}
			AuditoriaResum resum = perUsuari.computeIfAbsent(fila.getUsuari(), usuari -> {
				AuditoriaResum nou = new AuditoriaResum();
				nou.setExpedientId(expedient.getId());
				nou.setExpedientTipusId(expedient.getTipus().getId());
				nou.setEntornId(expedient.getEntorn() != null ? expedient.getEntorn().getId() : null);
				nou.setExpedientNumero(RetrocesHelper.numeroExpedient(expedient));
				nou.setUsuari(usuari);
				nou.setPrimeraData(fila.getData());
				nou.setDarreraData(fila.getData());
				return nou;
			});
			resum.setOperacions(resum.getOperacions() + 1);
			if (fila.getData() != null) {
				if (fila.getData().before(resum.getPrimeraData())) {
					resum.setPrimeraData(fila.getData());
				}
				if (fila.getData().after(resum.getDarreraData())) {
					resum.setDarreraData(fila.getData());
				}
			}
			if (fila.getCategoria() != null) {
				categories.computeIfAbsent(fila.getUsuari(), u -> new TreeMap<>())
						.merge(fila.getCategoria(), 1, Integer::sum);
			}
		}
		for (AuditoriaResum resum : perUsuari.values()) {
			Map<String, Integer> perCategoria = categories.get(resum.getUsuari());
			if (perCategoria != null) {
				StringBuilder text = new StringBuilder();
				perCategoria.forEach((categoria, n) -> text.append(text.length() > 0 ? "," : "").append(categoria).append('=').append(n));
				resum.setCategories(text.length() > 1024 ? text.substring(0, 1024) : text.toString());
			}
			auditoriaResumRepository.save(resum);
		}
	}

	private List<Fila> llegirDocument(Expedient expedient) {
		List<Fila> files = new ArrayList<>();
		if (expedient.getAuditoriaDocumentId() == null) {
			return files;
		}
		DocumentStore document = documentStoreRepository.findById(expedient.getAuditoriaDocumentId()).orElse(null);
		if (document == null || document.getArxiuContingut() == null) {
			throw new IllegalStateException("No es troba el document d'auditoria arxivada de l'expedient " + expedient.getId());
		}
		byte[] contingut = document.getArxiuContingut();
		if (expedient.getAuditoriaHash() != null && !expedient.getAuditoriaHash().equals(hash(contingut))) {
			throw new IllegalStateException("L'auditoria arxivada de l'expedient " + expedient.getId()
					+ " no supera la verificació d'integritat (el hash no coincideix)");
		}
		try (BufferedReader lector = new BufferedReader(new InputStreamReader(
				new GZIPInputStream(new ByteArrayInputStream(contingut)), StandardCharsets.UTF_8))) {
			String linia;
			while ((linia = lector.readLine()) != null) {
				if (!linia.isBlank()) {
					files.add(MAPPER.readValue(linia, Fila.class));
				}
			}
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut llegir l'auditoria arxivada de l'expedient " + expedient.getId(), ex);
		}
		return files;
	}

	static byte[] escriure(List<Fila> files) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
			for (Fila fila : files) {
				gzip.write(MAPPER.writeValueAsBytes(fila));
				gzip.write('\n');
			}
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut generar el document d'auditoria", ex);
		}
		return bytes.toByteArray();
	}

	static String hash(byte[] contingut) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(contingut);
			StringBuilder hex = new StringBuilder();
			for (byte b : digest) {
				hex.append(String.format("%02x", b));
			}
			return hex.toString();
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private TransactionTemplate transaccioNova() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		return template;
	}

	private static Date menysDies(Date data, int dies) {
		Calendar calendar = Calendar.getInstance();
		calendar.setTime(data);
		calendar.add(Calendar.DAY_OF_MONTH, -dies);
		return calendar.getTime();
	}

	private static Date menysAnys(int anys) {
		Calendar calendar = Calendar.getInstance();
		calendar.add(Calendar.YEAR, -anys);
		return calendar.getTime();
	}

	/** Una fila d'auditoria al document arxivat (els mateixos camps que la taula). */
	@Getter
	@Setter
	static class Fila {
		private Long id;
		private Date data;
		private String usuari;
		private String accioTipus;
		private String accioParams;
		private String estat;
		private String targetId;
		private String processInstanceId;
		private String categoria;
		private String origen;
		private String resultat;
		private String error;
		private String descripcio;
		private String resumCanvis;
		private Long operacioPareId;
		private Long execucioMassivaId;
		private Long expedientTipusId;
		private Long entornId;
		private String expedientNumero;
		// Segell (vegeu AuditoriaSegellHelper): es conserva per poder verificar la cadena també a l'arxiu
		private String cadena;
		private Long segellOrdre;
		private Long segellPare;
		private String segellAnterior;
		private String segellHash;
		private String segellAlgorisme;
		private String resumHash;

		static Fila de(ExpedientLog log) {
			Fila fila = new Fila();
			fila.id = log.getId();
			fila.data = log.getData();
			fila.usuari = log.getUsuari();
			fila.accioTipus = log.getAccioTipus() != null ? log.getAccioTipus().name() : null;
			fila.accioParams = log.getAccioParams();
			fila.estat = log.getEstat() != null ? log.getEstat().name() : null;
			fila.targetId = log.getTargetId();
			fila.processInstanceId = log.getProcessInstanceId();
			fila.categoria = log.getCategoria() != null ? log.getCategoria().name() : null;
			fila.origen = log.getOrigen() != null ? log.getOrigen().name() : null;
			fila.resultat = log.getResultat() != null ? log.getResultat().name() : null;
			fila.error = log.getError();
			fila.descripcio = log.getDescripcio();
			fila.resumCanvis = log.getResumCanvis();
			fila.operacioPareId = log.getOperacioPareId();
			fila.execucioMassivaId = log.getExecucioMassivaId();
			fila.expedientTipusId = log.getExpedientTipusId();
			fila.entornId = log.getEntornId();
			fila.expedientNumero = log.getExpedientNumero();
			fila.cadena = log.getCadena();
			fila.segellOrdre = log.getSegellOrdre();
			fila.segellPare = log.getSegellPare();
			fila.segellAnterior = log.getSegellAnterior();
			fila.segellHash = log.getSegellHash();
			fila.segellAlgorisme = log.getSegellAlgorisme();
			fila.resumHash = log.getResumHash();
			return fila;
		}

		ExpedientLog aLog(Expedient expedient) {
			ExpedientLog log = new ExpedientLog(
					expedient,
					usuari,
					targetId != null ? targetId : "-",
					ExpedientLogAccioTipus.valueOf(accioTipus));
			log.setId(id);
			log.setData(data);
			log.setAccioParams(accioParams);
			if (estat != null) {
				log.setEstat(ExpedientLog.ExpedientLogEstat.valueOf(estat));
			}
			log.setProcessInstanceId(processInstanceId);
			log.setCategoria(categoria != null ? ExpedientLogCategoriaEnumDto.valueOf(categoria) : null);
			log.setOrigen(origen != null ? OrigenOperacioEnumDto.valueOf(origen) : null);
			log.setResultat(resultat != null ? ExpedientLog.ExpedientLogResultat.valueOf(resultat) : null);
			log.setError(error);
			log.setDescripcio(descripcio);
			log.setResumCanvis(resumCanvis);
			log.setOperacioPareId(operacioPareId);
			log.setExecucioMassivaId(execucioMassivaId);
			log.setExpedientTipusId(expedientTipusId);
			log.setEntornId(entornId);
			log.setExpedientNumero(expedientNumero);
			log.setCadena(cadena);
			log.setSegellOrdre(segellOrdre);
			log.setSegellPare(segellPare);
			log.setSegellAnterior(segellAnterior);
			log.setSegellHash(segellHash);
			log.setSegellAlgorisme(segellAlgorisme);
			log.setResumHash(resumHash);
			return log;
		}
	}

}
