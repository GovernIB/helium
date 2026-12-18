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
import es.caib.helium.persistence.entity.AuditoriaBloc;
import es.caib.helium.persistence.entity.AuditoriaConsulta;
import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.fitxers.PaquetsRetroces;
import es.caib.helium.persistence.repository.AuditoriaBlocRepository;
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
	@Resource
	private AuditoriaBlocRepository auditoriaBlocRepository;
	@Resource
	private es.caib.helium.persistence.repository.AuditoriaConsultaRepository auditoriaConsultaRepository;
	@Resource
	@Lazy
	private AuditoriaManifestHelper auditoriaManifestHelper;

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
					arxivats += arxivarAntiguitat(tipus, limit);
				}
				arxivarConsultesTipus(tipus, limit);
				degradarIPurgar(tipus);
				auditoriaConsultaHelper.purgar(tipus);
				purgarBlocsConsultes(tipus);
			} catch (Exception ex) {
				log.error("Error arxivant o purgant l'auditoria del tipus d'expedient {}", tipus.getCodi(), ex);
			}
		}
		// Files sense tipus (p. ex. les purgues del retrocés): valors globals
		degradarIPurgar(null);
		auditoriaConsultaHelper.purgar(null);
		try {
			auditoriaManifestHelper.generar(limit);
		} catch (Exception ex) {
			log.error("Error generant els manifests de l'auditoria arxivada", ex);
		}
		return arxivats;
	}

	/**
	 * Arxiva les operacions antigues sense informació de retrocés dels expedients oberts del tipus.
	 *
	 * @return el nombre d'expedients amb operacions arxivades.
	 */
	private int arxivarAntiguitat(ExpedientTipus tipus, long limit) {
		int arxivats = 0;
		int dies = config.getAuditoriaArxivarDiesAntiguitat(tipus);
		if (dies <= 0) {
			return arxivats;
		}
		Date data = menysDies(new Date(), dies);
		List<Long> expedients = expedientLoggerRepository.findExpedientsObertsAmbAuditoriaArxivable(
				tipus.getId(),
				data,
				PageRequest.of(0, Math.max(1, config.getPurgaLot())));
		for (Long expedientId : expedients) {
			if (System.currentTimeMillis() > limit) {
				return arxivats;
			}
			try {
				Integer files = transaccioNova().execute(status -> arxivarAntigues(expedientId, data));
				if (files != null && files > 0) {
					arxivats++;
				}
			} catch (Exception ex) {
				log.error("No s'han pogut arxivar les operacions antigues de l'expedient {}", expedientId, ex);
			}
		}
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
	 * Arxiva l'auditoria d'un expedient finalitzat: totes les files de la taula passen a un bloc nou (els blocs
	 * anteriors no es toquen), s'actualitza l'índex resum i s'esborra la informació de retrocés que quedi.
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
		desarBloc(expedient, files);
		// La informació de retrocés que quedi referencia les files: ja no es pot retrocedir
		retrocesPurgaHelper.purgarTot(expedientId);
		expedientLoggerRepository.deleteByExpedientId(expedientId);
		log.info("Auditoria de l'expedient {} arxivada ({} files)", expedientId, files.size());
		return files.size();
	}

	/**
	 * Arxiva les operacions d'un expedient obert anteriors a la data que no tenen informació de retrocés (ni en són
	 * el retrocés d'una que en té, ni tenen cap punt de retrocés ancorat), amb les seves accions incloses.
	 *
	 * @return el nombre de files arxivades.
	 */
	public int arxivarAntigues(Long expedientId, Date data) {
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		if (expedient == null || expedient.getDataFi() != null || auditoriaSegellHelper.tePendents(expedientId)) {
			return 0;
		}
		List<ExpedientLog> arrels = expedientLoggerRepository.findOperacionsArxivables(expedientId, data);
		if (arrels.isEmpty()) {
			return 0;
		}
		List<Long> arrelIds = new ArrayList<>();
		for (ExpedientLog arrel : arrels) {
			arrelIds.add(arrel.getId());
		}
		List<ExpedientLog> fills = new ArrayList<>();
		for (int i = 0; i < arrelIds.size(); i += 1000) {
			fills.addAll(expedientLoggerRepository.findByOperacioPareIdIn(arrelIds.subList(i, Math.min(i + 1000, arrelIds.size()))));
		}
		List<ExpedientLog> files = new ArrayList<>(arrels);
		files.addAll(fills);
		desarBloc(expedient, files);
		// Primer les accions incloses (referencien l'operació)
		List<Long> fillIds = new ArrayList<>();
		for (ExpedientLog fill : fills) {
			fillIds.add(fill.getId());
		}
		for (List<Long> ids : List.of(fillIds, arrelIds)) {
			for (int i = 0; i < ids.size(); i += 1000) {
				expedientLoggerRepository.deleteByIdIn(ids.subList(i, Math.min(i + 1000, ids.size())));
			}
		}
		log.info("Operacions antigues de l'expedient {} arxivades ({} files)", expedientId, files.size());
		return files.size();
	}

	/**
	 * Desa les files en un bloc nou: al segment del tipus (sistema de fitxers) o, sense sistema de fitxers, a la base
	 * de dades. Actualitza els comptadors de l'expedient i l'índex resum.
	 */
	private void desarBloc(Expedient expedient, List<ExpedientLog> logs) {
		List<Fila> files = new ArrayList<>();
		for (ExpedientLog log : logs) {
			files.add(Fila.de(log));
		}
		files.sort(ORDRE);
		AuditoriaBloc bloc = nouBloc(expedient, AuditoriaBloc.OPERACIONS);
		bloc.setDataInici(files.get(0).getData());
		bloc.setDataFi(files.get(files.size() - 1).getData());
		bloc.setFiles(files.size());
		int operacions = (int) files.stream().filter(f -> f.getOperacioPareId() == null).count();
		bloc.setOperacions(operacions);
		bloc.setSegellOrdreMaxim(files.stream().map(Fila::getSegellOrdre).filter(java.util.Objects::nonNull)
				.max(Long::compare).orElse(null));
		desarContingut(bloc, expedient, escriure(files));
		expedient.setAuditoriaDataArxivat(bloc.getDataArxivat());
		expedient.setAuditoriaOperacions((expedient.getAuditoriaOperacions() != null ? expedient.getAuditoriaOperacions() : 0) + operacions);
		if (expedient.getTipus() != null && config.isAuditoriaArxivarResum(expedient.getTipus())) {
			List<Fila> totes = new ArrayList<>(llegirFiles(expedient));
			desarResum(expedient, totes);
		}
	}

	private static AuditoriaBloc nouBloc(Expedient expedient, String contingutTipus) {
		AuditoriaBloc bloc = new AuditoriaBloc();
		bloc.setContingutTipus(contingutTipus);
		bloc.setExpedientId(expedient.getId());
		bloc.setExpedientTipusId(expedient.getTipus() != null ? expedient.getTipus().getId() : null);
		bloc.setEntornId(expedient.getEntorn() != null ? expedient.getEntorn().getId() : null);
		bloc.setExpedientNumero(RetrocesHelper.numeroExpedient(expedient));
		bloc.setDataArxivat(new Date());
		return bloc;
	}

	/** Desa el contingut del bloc al segment del tipus (sistema de fitxers) o a la base de dades, i el bloc. */
	private void desarContingut(AuditoriaBloc bloc, Expedient expedient, byte[] contingut) {
		if (MagatzemFitxers.isActiuRetrocesAuditoria()) {
			PaquetsRetroces.Referencia referencia = MagatzemFitxers.desarBlocAuditoria(
					expedient.getTipus() != null ? expedient.getTipus().getCodi() : null,
					AuditoriaBloc.CONSULTES.equals(bloc.getContingutTipus()),
					contingut);
			bloc.setFitxer(referencia.getFitxer());
			bloc.setPosicio(referencia.getPosicio());
			bloc.setLongitud(referencia.getLongitud());
			bloc.setHash(referencia.getHash());
		} else {
			bloc.setContingut(contingut);
			bloc.setLongitud(contingut.length);
			bloc.setHash(hash(contingut));
		}
		auditoriaBlocRepository.save(bloc);
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Consultes

	/**
	 * Resumeix les consultes de l'expedient anteriors a la data: el detall passa a un bloc de consultes i en queda
	 * una fila {@code RESUM_DIA} per usuari i dia, amb el nombre de consultes i de quins elements.
	 *
	 * @return el nombre de consultes resumides.
	 */
	public int arxivarConsultes(Long expedientId, Date data) {
		Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
		if (expedient == null) {
			return 0;
		}
		List<AuditoriaConsulta> detall = auditoriaConsultaRepository.findDetallFins(expedientId, data);
		if (detall.isEmpty()) {
			return 0;
		}
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		Map<String, List<AuditoriaConsulta>> perDia = new LinkedHashMap<>();
		java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyyMMdd");
		try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
			for (AuditoriaConsulta consulta : detall) {
				Map<String, Object> fila = new LinkedHashMap<>();
				fila.put("id", consulta.getId());
				fila.put("data", consulta.getData());
				fila.put("usuari", consulta.getUsuari());
				fila.put("expedientId", consulta.getExpedientId());
				fila.put("expedientTipusId", consulta.getExpedientTipusId());
				fila.put("entornId", consulta.getEntornId());
				fila.put("expedientNumero", consulta.getExpedientNumero());
				fila.put("element", consulta.getElement() != null ? consulta.getElement().name() : null);
				fila.put("elementId", consulta.getElementId());
				fila.put("descripcio", consulta.getDescripcio());
				fila.put("origen", consulta.getOrigen() != null ? consulta.getOrigen().name() : null);
				gzip.write(MAPPER.writeValueAsBytes(fila));
				gzip.write('\n');
				perDia.computeIfAbsent(consulta.getUsuari() + "|" + format.format(consulta.getData()), k -> new ArrayList<>()).add(consulta);
			}
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut generar el bloc de consultes", ex);
		}
		AuditoriaBloc bloc = nouBloc(expedient, AuditoriaBloc.CONSULTES);
		bloc.setDataInici(detall.get(0).getData());
		bloc.setDataFi(detall.get(detall.size() - 1).getData());
		bloc.setFiles(detall.size());
		desarContingut(bloc, expedient, bytes.toByteArray());
		for (List<AuditoriaConsulta> dia : perDia.values()) {
			AuditoriaConsulta primera = dia.get(0);
			Map<String, Integer> perElement = new TreeMap<>();
			for (AuditoriaConsulta consulta : dia) {
				perElement.merge(consulta.getElement() != null ? consulta.getElement().name() : "-", 1, Integer::sum);
			}
			StringBuilder descripcio = new StringBuilder();
			perElement.forEach((element, n) -> descripcio.append(descripcio.length() > 0 ? ", " : "")
					.append(NOMS_ELEMENTS.getOrDefault(element, element)).append(" ×").append(n));
			descripcio.append(" (detall arxivat, bloc ").append(bloc.getId()).append(')');
			AuditoriaConsulta resum = new AuditoriaConsulta();
			resum.setData(primera.getData());
			resum.setUsuari(primera.getUsuari());
			resum.setExpedientId(primera.getExpedientId());
			resum.setExpedientTipusId(primera.getExpedientTipusId());
			resum.setEntornId(primera.getEntornId());
			resum.setExpedientNumero(primera.getExpedientNumero());
			resum.setElement(AuditoriaConsultaElementEnumDto.RESUM_DIA);
			// El bloc amb el detall (per mostrar-lo)
			resum.setElementId(String.valueOf(bloc.getId()));
			resum.setConsultes(dia.size());
			resum.setDescripcio(dia.size() + " consultes: " + (descripcio.length() > 900 ? descripcio.substring(0, 900) : descripcio));
			auditoriaConsultaRepository.save(resum);
		}
		auditoriaConsultaRepository.deleteAll(detall);
		return detall.size();
	}

	/**
	 * Detall arxivat d'una fila {@code RESUM_DIA}: les consultes del bloc del mateix usuari i dia, per data.
	 *
	 * @throws IllegalStateException si el bloc no existeix, no es pot llegir o no supera la verificació del hash.
	 */
	public List<AuditoriaConsulta> consultesArxivades(AuditoriaConsulta resum) {
		Long blocId = blocDelResum(resum);
		AuditoriaBloc bloc = blocId != null ? auditoriaBlocRepository.findById(blocId).orElse(null) : null;
		if (bloc == null || !AuditoriaBloc.CONSULTES.equals(bloc.getContingutTipus())) {
			throw new IllegalStateException("El detall d'aquestes consultes ja no es conserva (bloc " + blocId + ").");
		}
		java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyyMMdd");
		String dia = format.format(resum.getData());
		List<AuditoriaConsulta> consultes = new ArrayList<>();
		try (BufferedReader lector = new BufferedReader(new InputStreamReader(
				new GZIPInputStream(new ByteArrayInputStream(llegirBloc(bloc))), StandardCharsets.UTF_8))) {
			String linia;
			while ((linia = lector.readLine()) != null) {
				if (linia.isBlank()) {
					continue;
				}
				com.fasterxml.jackson.databind.JsonNode fila = MAPPER.readTree(linia);
				AuditoriaConsulta consulta = new AuditoriaConsulta();
				consulta.setId(fila.path("id").isNumber() ? fila.get("id").asLong() : null);
				consulta.setData(fila.path("data").isNumber() ? new Date(fila.get("data").asLong()) : null);
				consulta.setUsuari(text(fila, "usuari"));
				consulta.setExpedientId(resum.getExpedientId());
				consulta.setExpedientTipusId(resum.getExpedientTipusId());
				consulta.setEntornId(resum.getEntornId());
				consulta.setExpedientNumero(text(fila, "expedientNumero"));
				String element = text(fila, "element");
				consulta.setElement(element != null ? AuditoriaConsultaElementEnumDto.valueOf(element) : null);
				consulta.setElementId(text(fila, "elementId"));
				consulta.setDescripcio(text(fila, "descripcio"));
				String origen = text(fila, "origen");
				consulta.setOrigen(origen != null ? OrigenOperacioEnumDto.valueOf(origen) : null);
				if (resum.getUsuari().equals(consulta.getUsuari()) && consulta.getData() != null
						&& dia.equals(format.format(consulta.getData()))) {
					consultes.add(consulta);
				}
			}
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut llegir el bloc " + bloc.getId() + " de consultes", ex);
		}
		consultes.sort(Comparator.comparing(AuditoriaConsulta::getData));
		return consultes;
	}

	/** Id del bloc d'una fila resum ({@code elementId}; les primeres el duien només a la descripció). */
	static Long blocDelResum(AuditoriaConsulta resum) {
		try {
			if (resum.getElementId() != null) {
				return Long.valueOf(resum.getElementId());
			}
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("bloc (\\d+)\\)").matcher(
					resum.getDescripcio() != null ? resum.getDescripcio() : "");
			return m.find() ? Long.valueOf(m.group(1)) : null;
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static String text(com.fasterxml.jackson.databind.JsonNode fila, String camp) {
		com.fasterxml.jackson.databind.JsonNode valor = fila.get(camp);
		return valor == null || valor.isNull() ? null : valor.asText();
	}

	private static final Map<String, String> NOMS_ELEMENTS = Map.of(
			"EXPEDIENT", "fitxa",
			"DADES", "dades",
			"DOCUMENTS", "llista de documents",
			"DOCUMENT", "descàrrega de document",
			"TASCA", "tasca",
			"INTERESSATS", "interessats",
			"REGISTRE", "registre");

	/** Resumeix les consultes antigues dels expedients del tipus (dins l'execució programada). */
	private void arxivarConsultesTipus(ExpedientTipus tipus, long limit) {
		int dies = config.getAuditoriaConsultesArxivarDies(tipus);
		if (dies <= 0) {
			return;
		}
		Date data = menysDies(new Date(), dies);
		for (Long expedientId : auditoriaConsultaRepository.findExpedientsAmbDetallFins(
				tipus.getId(), data, PageRequest.of(0, Math.max(1, config.getPurgaLot())))) {
			if (System.currentTimeMillis() > limit) {
				return;
			}
			try {
				transaccioNova().execute(status -> arxivarConsultes(expedientId, data));
			} catch (Exception ex) {
				log.error("No s'han pogut resumir les consultes de l'expedient {}", expedientId, ex);
			}
		}
	}

	/** Retenció dels blocs de consultes (mateixa durada que les consultes). */
	public void purgarBlocsConsultes(ExpedientTipus tipus) {
		int dies = config.getAuditoriaConsultesPurgaDies(tipus);
		if (tipus == null || dies <= 0) {
			return;
		}
		Date data = menysDies(new Date(), dies);
		transaccioNova().executeWithoutResult(status -> purgarBlocs(tipus.getId(), AuditoriaBloc.CONSULTES, data));
	}

	/** Si l'expedient té auditoria arxivada (document del format anterior o blocs). */
	public boolean teArxivada(Expedient expedient) {
		return expedient.getAuditoriaDocumentId() != null || expedient.getAuditoriaDataArxivat() != null;
	}

	/**
	 * Files d'auditoria arxivades de l'expedient, com a entitats no persistides (per mostrar-les igual que les de la
	 * taula). Buida si no n'hi ha.
	 *
	 * @throws IllegalStateException si el document no existeix o el hash no coincideix.
	 */
	public List<ExpedientLog> logsArxivats(Expedient expedient) {
		List<ExpedientLog> logs = new ArrayList<>();
		for (Fila fila : llegirFiles(expedient)) {
			logs.add(fila.aLog(expedient));
		}
		return logs;
	}

	/** Una fila d'auditoria arxivada de l'expedient, o null. */
	public ExpedientLog logArxivat(Expedient expedient, Long logId) {
		for (Fila fila : llegirFiles(expedient)) {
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
		if (!teArxivada(expedient)) {
			return;
		}
		Map<Long, Long> idsNous = new HashMap<>();
		List<Fila> files = llegirFiles(expedient);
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
		if (documentId != null) {
			documentStoreRepository.deleteById(documentId);
		}
		// Els bytes dels blocs queden com a espai mort al segment fins que caduca
		auditoriaBlocRepository.deleteOperacionsByExpedientId(expedient.getId());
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
					purgarBlocs(tipusId, AuditoriaBloc.OPERACIONS, data);
					// Documents d'auditoria arxivada (format anterior als blocs) arxivats abans de la data
					for (Long expedientId : expedientRepository.findAmbAuditoriaArxivadaFins(tipusId, data)) {
						expedientRepository.findById(expedientId).ifPresent(expedient -> {
							Long documentId = expedient.getAuditoriaDocumentId();
							long ordreArxivat = ordreMaximArxivat(expedient);
							expedient.setAuditoriaDocumentId(null);
							expedient.setAuditoriaHash(null);
							expedient.setAuditoriaOperacions(null);
							documentStoreRepository.deleteById(documentId);
							if (auditoriaBlocRepository.countByExpedientIdAndContingutTipus(expedientId, AuditoriaBloc.OPERACIONS) == 0) {
								expedient.setAuditoriaDataArxivat(null);
								auditoriaResumRepository.deleteByExpedientId(expedientId);
							}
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

	/**
	 * Retenció de l'auditoria arxivada en blocs, des de la data d'arxivat: cada segment s'esborra sencer quan el seu
	 * bloc més recent és anterior a la data; els blocs de la base de dades, un a un.
	 */
	private void purgarBlocs(Long tipusId, String contingutTipus, Date data) {
		Map<Long, Long> ordrePerExpedient = new HashMap<>();
		List<AuditoriaBloc> caducats = new ArrayList<>();
		for (String segment : auditoriaBlocRepository.findSegmentsCaducats(tipusId, contingutTipus, data)) {
			caducats.addAll(auditoriaBlocRepository.findByFitxer(segment));
			MagatzemFitxers.esborrarEnConfirmar(segment);
		}
		caducats.addAll(auditoriaBlocRepository.findBdCaducats(tipusId, contingutTipus, data));
		boolean operacions = AuditoriaBloc.OPERACIONS.equals(contingutTipus);
		for (AuditoriaBloc bloc : caducats) {
			if (operacions && bloc.getExpedientId() != null) {
				ordrePerExpedient.merge(bloc.getExpedientId(),
						bloc.getSegellOrdreMaxim() != null ? bloc.getSegellOrdreMaxim() : 0L, Math::max);
			}
			auditoriaBlocRepository.delete(bloc);
		}
		auditoriaBlocRepository.flush();
		ordrePerExpedient.forEach((expedientId, ordre) -> {
			// La verificació de la cadena ha d'acceptar que falten aquestes files
			auditoriaSegellHelper.marcarCadenaPurgada(expedientId, ordre);
			expedientRepository.findById(expedientId).ifPresent(expedient -> {
				if (expedient.getAuditoriaDocumentId() == null
						&& auditoriaBlocRepository.countByExpedientIdAndContingutTipus(expedientId, AuditoriaBloc.OPERACIONS) == 0) {
					expedient.setAuditoriaDataArxivat(null);
					expedient.setAuditoriaOperacions(null);
					auditoriaResumRepository.deleteByExpedientId(expedientId);
				}
			});
		});
		if (!caducats.isEmpty()) {
			log.info("Auditoria arxivada purgada: {} blocs de {} (tipus {})", caducats.size(), contingutTipus, tipusId);
		}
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

	/** Ordre de les files: per data i, a la mateixa data, per id. */
	private static final Comparator<Fila> ORDRE = Comparator
			.comparing(Fila::getData, Comparator.nullsFirst(Comparator.naturalOrder()))
			.thenComparing(Fila::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

	/**
	 * Totes les files arxivades de l'expedient: les del document del format anterior i les dels blocs, per data.
	 *
	 * @throws IllegalStateException si algun bloc o el document no es pot llegir o no supera la verificació del hash.
	 */
	private List<Fila> llegirFiles(Expedient expedient) {
		List<Fila> files = new ArrayList<>(llegirDocument(expedient));
		if (expedient.getAuditoriaDataArxivat() != null) {
			for (AuditoriaBloc bloc : auditoriaBlocRepository.findByExpedientIdAndContingutTipusOrderByIdAsc(
					expedient.getId(), AuditoriaBloc.OPERACIONS)) {
				files.addAll(llegir(llegirBloc(bloc), "el bloc " + bloc.getId() + " de l'auditoria arxivada de l'expedient " + expedient.getId()));
			}
		}
		files.sort(ORDRE);
		return files;
	}

	/** Contingut (gzip) d'un bloc amb el hash comprovat. */
	public byte[] llegirBloc(AuditoriaBloc bloc) {
		if (bloc.getFitxer() != null) {
			try {
				return MagatzemFitxers.llegirBlocAuditoria(bloc.getFitxer(), bloc.getPosicio() != null ? bloc.getPosicio() : 0L,
						bloc.getLongitud(), bloc.getHash());
			} catch (FitxerNoDisponibleException ex) {
				throw new IllegalStateException("No es pot llegir el bloc " + bloc.getId() + " de l'auditoria arxivada: " + ex.getMessage(), ex);
			}
		}
		byte[] contingut = bloc.getContingut();
		if (contingut == null || !bloc.getHash().equalsIgnoreCase(hash(contingut))) {
			throw new IllegalStateException("El bloc " + bloc.getId()
					+ " de l'auditoria arxivada no supera la verificació d'integritat (el hash no coincideix)");
		}
		return contingut;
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
		return llegir(contingut, "l'auditoria arxivada de l'expedient " + expedient.getId());
	}

	private static List<Fila> llegir(byte[] contingut, String que) {
		List<Fila> files = new ArrayList<>();
		try (BufferedReader lector = new BufferedReader(new InputStreamReader(
				new GZIPInputStream(new ByteArrayInputStream(contingut)), StandardCharsets.UTF_8))) {
			String linia;
			while ((linia = lector.readLine()) != null) {
				if (!linia.isBlank()) {
					files.add(MAPPER.readValue(linia, Fila.class));
				}
			}
		} catch (IOException ex) {
			throw new IllegalStateException("No s'ha pogut llegir " + que, ex);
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
