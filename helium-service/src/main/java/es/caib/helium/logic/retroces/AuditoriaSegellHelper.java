package es.caib.helium.logic.retroces;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.annotation.Resource;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import es.caib.helium.persistence.entity.AuditoriaCadena;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.RetrocesPurga;
import es.caib.helium.persistence.repository.AuditoriaCadenaRepository;
import es.caib.helium.persistence.repository.ExpedientLoggerRepository;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.RetrocesPurgaRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Integritat de l'auditoria: segellat encadenat de {@code hel_expedient_log} i verificació.
 *
 * <p>Cada fila pertany a una <em>cadena</em> (la de l'expedient, la del tipus d'expedient per a les accions
 * d'administració, la de l'entorn o la global; vegeu {@link ExpedientLog#cadenaPer}). Una tasca programada segella les
 * files noves cada minut, per ordre d'identificador: cada fila rep el seu ordre dins la cadena, el segell de l'anterior
 * i el seu segell, un HMAC-SHA256 (amb la clau de la propietat {@value #PROPIETAT_CLAU}, que no és a la base de dades)
 * o, sense clau, un SHA-256, del segell anterior i del contingut de la fila. {@code hel_auditoria_cadena} guarda el
 * darrer segell de cada cadena, per detectar que s'han esborrat les darreres files.</p>
 *
 * <p>Qualsevol modificació d'una fila segellada, l'esborrat d'una fila del mig o del final o una fila afegida amb un
 * ordre inventat fan que la verificació falli. Sense la clau, algú amb accés d'escriptura a la base de dades podria
 * recalcular tota la cadena; amb la clau, no. Els canvis legítims posteriors al segellat estan previstos: la
 * degradació esborra el resum de canvis però en conserva el hash ({@code resum_hash}), la retenció final anota fins on
 * ha esborrat ({@code ordre_purgat}), l'arxivat conserva els segells al document i desarxivar els torna a la taula
 * (amb identificadors nous: per això el segell no inclou l'id, sinó l'ordre, i el pare es desa per ordre).</p>
 *
 * <p>Les files de les darreres dades (fins que es segellen) no estan protegides: és la finestra del segellat
 * periòdic.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class AuditoriaSegellHelper {

	/** Propietat (fitxer de propietats de l'aplicació, no {@code hel_parametre}) amb la clau HMAC. */
	public static final String PROPIETAT_CLAU = "es.caib.helium.auditoria.segell.clau";
	public static final String ALGORISME_HMAC = "HMAC-SHA256";
	public static final String ALGORISME_SHA = "SHA-256";
	/** Fila de {@code hel_retroces_purga} que fa de bloqueig entre nodes i guarda la darrera execució. */
	public static final String CODI_BLOQUEIG = "SEGELL";

	/** Versió del format del contingut segellat. */
	private static final String VERSIO = "1";
	private static final String SEPARADOR = "\u001f";
	private static final int LOT = 500;
	private static final int LOT_VERIFICAR = 20;
	private static final int CADUCITAT_BLOQUEIG_MINUTS = 30;
	private static final int MAX_ERRORS = 20;

	@Resource
	private ExpedientLoggerRepository expedientLoggerRepository;
	@Resource
	private AuditoriaCadenaRepository auditoriaCadenaRepository;
	@Resource
	private RetrocesPurgaRepository retrocesPurgaRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	@Lazy
	private AuditoriaArxiuHelper auditoriaArxiuHelper;
	@Resource
	private RetrocesConfig config;
	@Resource
	private PlatformTransactionManager transactionManager;
	@Resource
	private Environment environment;

	// ---------------------------------------------------------------------------------------------------------------
	// Execució programada

	/**
	 * Segella les files pendents i verifica les cadenes amb files noves o que fa massa que no es verifiquen. Només un
	 * node alhora.
	 *
	 * @param duradaMaxMs temps màxim; el que quedi es fa a la propera execució.
	 */
	public void executar(long duradaMaxMs) {
		String node = node();
		Date inici = new Date();
		if (!agafarBloqueig(node, inici)) {
			log.debug("El segellat de l'auditoria ja s'està executant en un altre node");
			return;
		}
		long limit = inici.getTime() + duradaMaxMs;
		long[] comptadors = new long[3]; // files segellades, cadenes verificades, cadenes amb errors
		String error = null;
		try {
			comptadors[0] = segellarPendents(limit);
			verificarPendents(limit, comptadors);
		} catch (Exception ex) {
			error = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
			log.error("Error segellant o verificant l'auditoria", ex);
		} finally {
			alliberarBloqueig(comptadors, error);
		}
	}

	/** Segella les files pendents per lots, fins que no n'hi ha o s'arriba al límit. */
	long segellarPendents(long limit) {
		long total = 0;
		while (System.currentTimeMillis() < limit) {
			Integer segellades = transaccioNova().execute(status -> segellarLot());
			if (segellades == null || segellades == 0) {
				break;
			}
			total += segellades;
		}
		if (total > 0) {
			log.debug("Auditoria: {} files segellades", total);
		}
		return total;
	}

	/** Segella un lot de files pendents (dins una transacció). */
	int segellarLot() {
		List<Long> ids = expedientLoggerRepository.findPendentsSegellar(PageRequest.of(0, LOT));
		if (ids.isEmpty()) {
			return 0;
		}
		List<ExpedientLog> files = new ArrayList<>(expedientLoggerRepository.findAllById(ids));
		files.sort(Comparator.comparing(ExpedientLog::getId));
		Map<String, List<ExpedientLog>> perCadena = new LinkedHashMap<>();
		for (ExpedientLog fila : files) {
			perCadena.computeIfAbsent(cadena(fila), c -> new ArrayList<>()).add(fila);
		}
		String clau = clau();
		String algorisme = clau != null ? ALGORISME_HMAC : ALGORISME_SHA;
		int segellades = 0;
		for (Map.Entry<String, List<ExpedientLog>> entrada : perCadena.entrySet()) {
			String cadena = entrada.getKey();
			AuditoriaCadena estat = auditoriaCadenaRepository.findById(cadena).orElseGet(() -> {
				AuditoriaCadena nova = new AuditoriaCadena();
				nova.setCadena(cadena);
				return nova;
			});
			Map<Long, Long> ordres = new HashMap<>();
			for (ExpedientLog fila : entrada.getValue()) {
				Long pare = null;
				if (fila.getOperacioPareId() != null) {
					pare = ordres.get(fila.getOperacioPareId());
					if (pare == null) {
						pare = expedientLoggerRepository.findSegellOrdre(fila.getOperacioPareId());
					}
					if (pare == null && expedientLoggerRepository.existsById(fila.getOperacioPareId())) {
						// El pare encara no està segellat: la resta de la cadena, a la propera execució
						break;
					}
				}
				long ordre = estat.getOrdre() + 1;
				String resumHash = fila.getResumCanvis() != null ? sha256(fila.getResumCanvis()) : null;
				String anterior = estat.getHash() != null ? estat.getHash() : "";
				// Sense modificar l'entitat carregada: es desaria sencera en confirmar i trepitjaria el segell
				Desnormalitzat expedient = Desnormalitzat.de(fila);
				String hash = segell(algorisme, clau, anterior, contingut(fila, cadena, ordre, pare, resumHash, expedient));
				int actualitzades = expedientLoggerRepository.segellar(
						fila.getId(),
						cadena,
						ordre,
						pare,
						anterior,
						hash,
						algorisme,
						resumHash,
						expedient.numero,
						expedient.tipusId,
						expedient.entornId);
				if (actualitzades != 1) {
					// Ja segellada per un altre procés (no hauria de passar, hi ha bloqueig)
					break;
				}
				ordres.put(fila.getId(), ordre);
				estat.setOrdre(ordre);
				estat.setHash(hash);
				estat.setDataSegell(new Date());
				segellades++;
			}
			auditoriaCadenaRepository.save(estat);
		}
		return segellades;
	}

	private void verificarPendents(long limit, long[] comptadors) {
		int dies = config.getAuditoriaReverificarDies();
		Date reverificar = dies > 0 ? menysDies(dies) : new Date(0);
		while (System.currentTimeMillis() < limit) {
			List<String> cadenes = auditoriaCadenaRepository.findPerVerificar(reverificar, PageRequest.of(0, LOT_VERIFICAR));
			if (cadenes.isEmpty()) {
				return;
			}
			for (String cadena : cadenes) {
				if (System.currentTimeMillis() > limit) {
					return;
				}
				AuditoriaVerificacioDto resultat = verificarIDesar(cadena);
				comptadors[1]++;
				if (!resultat.isOk()) {
					comptadors[2]++;
					log.error("La verificació d'integritat de l'auditoria (cadena {}) ha fallat: {}", cadena, resultat.getErrors());
				}
			}
		}
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Verificació

	/**
	 * Verifica totes les cadenes ara (botó "Verificar-les totes" de l'administració) i en desa el resultat.
	 *
	 * @param limit hora (en ms) a partir de la qual s'atura.
	 * @return {cadenes verificades, cadenes amb errors, 1 si s'ha aturat pel límit abans d'acabar}.
	 */
	public long[] verificarTotes(long limit) {
		long[] resultat = new long[3];
		// Totes les cadenes comencen per una lletra (X, T, N, G): l'espai és anterior a totes (Oracle no admet "")
		String darrera = " ";
		while (true) {
			List<String> cadenes = auditoriaCadenaRepository.findCadenesDesDe(darrera, PageRequest.of(0, LOT_VERIFICAR));
			if (cadenes.isEmpty()) {
				return resultat;
			}
			for (String cadena : cadenes) {
				if (System.currentTimeMillis() > limit) {
					resultat[2] = 1;
					return resultat;
				}
				AuditoriaVerificacioDto verificacio = verificarIDesar(cadena);
				resultat[0]++;
				if (!verificacio.isOk()) {
					resultat[1]++;
					log.error("La verificació d'integritat de l'auditoria (cadena {}) ha fallat: {}", cadena, verificacio.getErrors());
				}
				darrera = cadena;
			}
		}
	}

	/** Verifica la cadena d'un expedient i en desa el resultat. */
	public AuditoriaVerificacioDto verificarExpedient(Expedient expedient) {
		return verificarIDesar(ExpedientLog.cadenaPer(expedient.getId(), null, null));
	}

	/** Verifica una cadena i en desa el resultat (en una transacció nova). */
	public AuditoriaVerificacioDto verificarIDesar(String cadena) {
		return transaccioNova().execute(status -> {
			AuditoriaVerificacioDto resultat = verificar(cadena);
			auditoriaCadenaRepository.findById(cadena).ifPresent(estat -> {
				estat.setVerificatData(resultat.getData());
				estat.setVerificatOk(resultat.isOk());
				String text = String.join(" · ", resultat.getErrors());
				estat.setVerificatError(text.isEmpty() ? null : text.length() > 1024 ? text.substring(0, 1024) : text);
			});
			return resultat;
		});
	}

	/** Verifica una cadena sense desar-ne el resultat. */
	public AuditoriaVerificacioDto verificar(String cadena) {
		AuditoriaVerificacioDto resultat = new AuditoriaVerificacioDto();
		resultat.setCadena(cadena);
		resultat.setData(new Date());
		List<String> errors = new ArrayList<>();
		List<ExpedientLog> files = new ArrayList<>(expedientLoggerRepository.findSegelladesPerCadena(cadena));
		Expedient expedient = expedientDeLaCadena(cadena);
		if (expedient != null) {
			resultat.setExpedientId(expedient.getId());
			resultat.setExpedientNumero(RetrocesHelper.numeroExpedient(expedient));
			if (expedient.getAuditoriaDocumentId() != null) {
				try {
					for (ExpedientLog arxivada : auditoriaArxiuHelper.logsArxivats(expedient)) {
						if (arxivada.getSegellOrdre() != null) {
							files.add(arxivada);
						}
					}
				} catch (IllegalStateException ex) {
					errors.add(ex.getMessage());
				}
			}
		} else if (!files.isEmpty()) {
			resultat.setExpedientNumero(files.get(0).getExpedientNumero());
		}
		files.sort(Comparator.comparing(ExpedientLog::getSegellOrdre));
		AuditoriaCadena estat = auditoriaCadenaRepository.findById(cadena).orElse(null);
		long purgat = estat != null ? estat.getOrdrePurgat() : 0;
		Map<Long, Long> ordrePerId = new HashMap<>();
		for (ExpedientLog fila : files) {
			ordrePerId.put(fila.getId(), fila.getSegellOrdre());
		}
		String clau = clau();
		ExpedientLog anterior = null;
		for (ExpedientLog fila : files) {
			long ordre = fila.getSegellOrdre();
			String descripcio = descripcio(fila);
			if (fila.getSegellAlgorisme() != null) {
				resultat.getAlgorismes().add(fila.getSegellAlgorisme());
			}
			long esperat = anterior != null ? anterior.getSegellOrdre() + 1 : 1;
			if (ordre < esperat) {
				errors.add("Hi ha dues files amb l'ordre " + ordre + " " + descripcio);
			} else if (ordre > esperat) {
				if (ordre - 1 > purgat) {
					errors.add("Falten les files " + rang(esperat, ordre - 1) + " (esborrades)");
				} else {
					resultat.setFilesPurgades(resultat.getFilesPurgades() + (ordre - esperat));
				}
			}
			// Enllaç amb l'anterior
			if (anterior != null && ordre == anterior.getSegellOrdre() + 1) {
				if (!Objects.equals(buit(fila.getSegellAnterior()), buit(anterior.getSegellHash()))) {
					errors.add("La fila " + ordre + " " + descripcio + " no enllaça amb l'anterior");
				}
			} else if (ordre == 1 && !buit(fila.getSegellAnterior()).isEmpty()) {
				errors.add("La primera fila " + descripcio + " té un segell anterior");
			}
			// Segell de la fila
			if (ALGORISME_HMAC.equals(fila.getSegellAlgorisme()) && clau == null) {
				errors.add("La fila " + ordre + " està segellada amb clau i la propietat " + PROPIETAT_CLAU + " no està configurada");
			} else {
				String calculat = segell(
						fila.getSegellAlgorisme(),
						clau,
						buit(fila.getSegellAnterior()),
						contingut(fila, cadena, ordre, fila.getSegellPare(), fila.getResumHash(), Desnormalitzat.tal(fila)));
				if (!calculat.equals(fila.getSegellHash())) {
					errors.add("La fila " + ordre + " " + descripcio + " s'ha modificat després de segellar-la");
				}
			}
			// Resum de canvis (la degradació l'esborra; si hi és, ha de coincidir)
			if (fila.getResumCanvis() != null && !Objects.equals(sha256(fila.getResumCanvis()), fila.getResumHash())) {
				errors.add("El resum de canvis de la fila " + ordre + " " + descripcio + " s'ha modificat");
			}
			// Operació pare
			if (fila.getOperacioPareId() != null) {
				Long ordrePare = ordrePerId.get(fila.getOperacioPareId());
				if (ordrePare != null && !ordrePare.equals(fila.getSegellPare())) {
					errors.add("La fila " + ordre + " " + descripcio + " s'ha mogut a una altra operació");
				} else if (ordrePare == null && (fila.getSegellPare() == null || fila.getSegellPare() > purgat)) {
					errors.add("Falta l'operació de la fila " + ordre + " " + descripcio);
				}
			} else if (fila.getSegellPare() != null) {
				errors.add("La fila " + ordre + " " + descripcio + " s'ha separat de la seva operació");
			}
			anterior = fila;
		}
		// Final de la cadena
		if (estat == null) {
			if (!files.isEmpty()) {
				errors.add("No consta l'estat de la cadena (darrer segell)");
			}
		} else if (anterior == null) {
			if (estat.getOrdre() > purgat) {
				errors.add("Falten totes les files " + rang(purgat + 1, estat.getOrdre()));
			}
		} else if (anterior.getSegellOrdre() < estat.getOrdre()) {
			errors.add("Falten les darreres files " + rang(anterior.getSegellOrdre() + 1, estat.getOrdre()) + " (esborrades)");
		} else if (anterior.getSegellOrdre() > estat.getOrdre()) {
			errors.add("Hi ha files posteriors al darrer segell de la cadena (afegides)");
		} else if (!Objects.equals(anterior.getSegellHash(), estat.getHash())) {
			errors.add("La darrera fila no coincideix amb el darrer segell de la cadena");
		}
		resultat.setFilesVerificades(files.size());
		resultat.setFilesPendents(expedientLoggerRepository.countPendentsSegellarCadena(cadena));
		if (errors.size() > MAX_ERRORS) {
			int mes = errors.size() - MAX_ERRORS;
			errors = new ArrayList<>(errors.subList(0, MAX_ERRORS));
			errors.add("... i " + mes + " incidències més");
		}
		resultat.setErrors(errors);
		resultat.setOk(errors.isEmpty());
		return resultat;
	}

	/**
	 * Retenció final de l'auditoria arxivada d'un expedient (el document s'esborra): les files fins a l'ordre indicat
	 * s'han esborrat legítimament.
	 */
	public void marcarCadenaPurgada(Long expedientId, long finsOrdre) {
		auditoriaCadenaRepository.findById(ExpedientLog.cadenaPer(expedientId, null, null)).ifPresent(estat -> {
			if (finsOrdre > estat.getOrdrePurgat()) {
				estat.setOrdrePurgat(finsOrdre);
			}
		});
	}

	/** Si l'expedient té files d'auditoria sense segellar (no es pot arxivar fins que no estiguin segellades). */
	public boolean tePendents(Long expedientId) {
		return expedientLoggerRepository.countPendentsSegellarCadena(ExpedientLog.cadenaPer(expedientId, null, null)) > 0;
	}

	/** Estat del segellat i de la integritat (pantalla d'administració del retrocés i l'auditoria). */
	public void omplirEstat(es.caib.helium.commons.dto.RetrocesEstatDto estat) {
		estat.setSegellClau(isClauConfigurada());
		estat.setReverificarDies(config.getAuditoriaReverificarDies());
		estat.setSegellFilesPendents(expedientLoggerRepository.countPendentsSegellar());
		estat.setSegellCadenes(auditoriaCadenaRepository.countCadenes());
		estat.setSegellCadenesPendentsVerificar(auditoriaCadenaRepository.countPendentsVerificar());
		estat.setSegellCadenesAmbErrors(auditoriaCadenaRepository.countAmbErrors());
		retrocesPurgaRepository.findById(CODI_BLOQUEIG).ifPresent(fila -> {
			estat.setSegellNode(fila.getNode());
			estat.setSegellDataInici(fila.getDataInici());
			estat.setSegellDataFi(fila.getDataFi());
			estat.setSegellFiles(fila.getOperacions());
			estat.setSegellVerificades(fila.getExpedients());
			estat.setSegellIncidencies(fila.getDocuments());
			estat.setSegellError(fila.getError());
		});
		for (AuditoriaCadena cadena : auditoriaCadenaRepository.findAmbErrors(PageRequest.of(0, MAX_ERRORS))) {
			AuditoriaVerificacioDto dto = new AuditoriaVerificacioDto();
			dto.setCadena(cadena.getCadena());
			dto.setData(cadena.getVerificatData());
			dto.setOk(false);
			if (cadena.getVerificatError() != null) {
				dto.getErrors().add(cadena.getVerificatError());
			}
			Long expedientId = expedientIdDeCadena(cadena.getCadena());
			if (expedientId != null) {
				dto.setExpedientId(expedientId);
				expedientRepository.findById(expedientId).ifPresent(e -> dto.setExpedientNumero(e.getIdentificador()));
			}
			estat.getSegellErrors().add(dto);
		}
	}

	/** Id de l'expedient d'una cadena {@code X<id>}; null per a les cadenes de tipus, entorn o globals. */
	static Long expedientIdDeCadena(String cadena) {
		if (cadena != null && cadena.startsWith("X")) {
			try {
				return Long.valueOf(cadena.substring(1));
			} catch (NumberFormatException ex) {
				return null;
			}
		}
		return null;
	}

	/** Si hi ha una clau HMAC configurada. */
	public boolean isClauConfigurada() {
		return clau() != null;
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Càlcul del segell

	/**
	 * Contingut segellat d'una fila: tots els camps que no canvien un cop desada, en un ordre fix. No hi ha l'id (canvia
	 * en desarxivar), ni l'expedient (es desvincula en esborrar-lo), ni el resum de canvis (la degradació l'esborra: hi
	 * va el seu hash).
	 */
	static String contingut(ExpedientLog fila, String cadena, long ordre, Long pare, String resumHash, Desnormalitzat expedient) {
		return String.join(SEPARADOR,
				VERSIO,
				cadena,
				Long.toString(ordre),
				text(pare),
				fila.getData() != null ? Long.toString(fila.getData().getTime()) : "",
				text(fila.getUsuari()),
				fila.getAccioTipus() != null ? fila.getAccioTipus().name() : "",
				text(fila.getTargetId()),
				text(fila.getProcessInstanceId()),
				text(fila.getAccioParams()),
				fila.getEstat() != null ? fila.getEstat().name() : "",
				fila.getCategoria() != null ? fila.getCategoria().name() : "",
				fila.getOrigen() != null ? fila.getOrigen().name() : "",
				fila.getResultat() != null ? fila.getResultat().name() : "",
				text(fila.getError()),
				text(fila.getDescripcio()),
				text(resumHash),
				text(fila.getExecucioMassivaId()),
				text(expedient.tipusId),
				text(expedient.entornId),
				text(expedient.numero));
	}

	/** Segell d'una fila: HMAC-SHA256 amb la clau o SHA-256, del segell anterior i del contingut. */
	static String segell(String algorisme, String clau, String anterior, String contingut) {
		byte[] dades = (anterior + "\n" + contingut).getBytes(StandardCharsets.UTF_8);
		try {
			if (ALGORISME_HMAC.equals(algorisme)) {
				Mac mac = Mac.getInstance("HmacSHA256");
				mac.init(new SecretKeySpec(clau.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
				return hex(mac.doFinal(dades));
			}
			return hex(MessageDigest.getInstance("SHA-256").digest(dades));
		} catch (Exception ex) {
			throw new IllegalStateException("No s'ha pogut calcular el segell de l'auditoria", ex);
		}
	}

	static String sha256(String text) {
		try {
			return hex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

	String clau() {
		String clau = environment != null ? environment.getProperty(PROPIETAT_CLAU) : null;
		return clau != null && !clau.isBlank() ? clau : null;
	}

	/** Número, tipus i entorn de l'expedient d'una fila (formen part del segell). */
	static final class Desnormalitzat {
		final String numero;
		final Long tipusId;
		final Long entornId;

		private Desnormalitzat(String numero, Long tipusId, Long entornId) {
			this.numero = numero;
			this.tipusId = tipusId;
			this.entornId = entornId;
		}

		/** Els valors de la fila. */
		static Desnormalitzat tal(ExpedientLog fila) {
			return new Desnormalitzat(fila.getExpedientNumero(), fila.getExpedientTipusId(), fila.getEntornId());
		}

		/** Els valors de la fila, completats amb els de l'expedient si encara no els té. */
		static Desnormalitzat de(ExpedientLog fila) {
			Expedient expedient = fila.getExpedient();
			if (expedient == null) {
				return tal(fila);
			}
			return new Desnormalitzat(
					fila.getExpedientNumero() != null ? fila.getExpedientNumero() : RetrocesHelper.numeroExpedient(expedient),
					fila.getExpedientTipusId() != null || expedient.getTipus() == null ? fila.getExpedientTipusId() : expedient.getTipus().getId(),
					fila.getEntornId() != null || expedient.getEntorn() == null ? fila.getEntornId() : expedient.getEntorn().getId());
		}
	}

	private static String cadena(ExpedientLog fila) {
		if (fila.getCadena() != null) {
			return fila.getCadena();
		}
		return ExpedientLog.cadenaPer(
				fila.getExpedient() != null ? fila.getExpedient().getId() : null,
				fila.getExpedientTipusId(),
				fila.getEntornId());
	}

	private Expedient expedientDeLaCadena(String cadena) {
		if (cadena == null || !cadena.startsWith("X")) {
			return null;
		}
		try {
			return expedientRepository.findById(Long.valueOf(cadena.substring(1))).orElse(null);
		} catch (NumberFormatException ex) {
			return null;
		}
	}

	private static String descripcio(ExpedientLog fila) {
		StringBuilder text = new StringBuilder("(");
		if (fila.getData() != null) {
			text.append(new SimpleDateFormat("dd/MM/yyyy HH:mm:ss").format(fila.getData())).append(", ");
		}
		text.append(fila.getUsuari()).append(", ").append(fila.getAccioTipus()).append(')');
		return text.toString();
	}

	private static String rang(long de, long fins) {
		return de == fins ? Long.toString(de) : de + "–" + fins;
	}

	private static String text(Object valor) {
		return valor != null ? valor.toString() : "";
	}

	private static String buit(String valor) {
		return valor != null ? valor : "";
	}

	private static String hex(byte[] bytes) {
		StringBuilder hex = new StringBuilder(bytes.length * 2);
		for (byte b : bytes) {
			hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
		}
		return hex.toString();
	}

	// ---------------------------------------------------------------------------------------------------------------
	// Bloqueig entre nodes (fila SEGELL de hel_retroces_purga)

	private boolean agafarBloqueig(String node, Date ara) {
		try {
			return agafarBloqueigTransaccio(node, ara);
		} catch (org.springframework.dao.DataIntegrityViolationException ex) {
			// Un altre node ha creat la fila de bloqueig alhora
			return false;
		}
	}

	private boolean agafarBloqueigTransaccio(String node, Date ara) {
		Boolean agafat = transaccioNova().execute(status -> {
			if (!retrocesPurgaRepository.existsById(CODI_BLOQUEIG)) {
				RetrocesPurga fila = new RetrocesPurga();
				fila.setCodi(CODI_BLOQUEIG);
				fila.setNode(node);
				fila.setDataInici(ara);
				retrocesPurgaRepository.saveAndFlush(fila);
				return true;
			}
			Calendar caducitat = Calendar.getInstance();
			caducitat.setTime(ara);
			caducitat.add(Calendar.MINUTE, -CADUCITAT_BLOQUEIG_MINUTS);
			return retrocesPurgaRepository.agafarBloqueig(CODI_BLOQUEIG, node, ara, caducitat.getTime()) == 1;
		});
		return Boolean.TRUE.equals(agafat);
	}

	private void alliberarBloqueig(long[] comptadors, String error) {
		try {
			transaccioNova().executeWithoutResult(status ->
				retrocesPurgaRepository.findById(CODI_BLOQUEIG).ifPresent(fila -> {
					fila.setDataFi(new Date());
					// Mateixes columnes que la purga, amb un altre significat (vegeu RetrocesEstatDto)
					fila.setOperacions(comptadors[0]);
					fila.setExpedients(comptadors[1]);
					fila.setDocuments(comptadors[2]);
					fila.setError(error != null && error.length() > 1024 ? error.substring(0, 1024) : error);
				}));
		} catch (Exception ex) {
			log.error("No s'ha pogut alliberar el bloqueig del segellat de l'auditoria", ex);
		}
	}

	private TransactionTemplate transaccioNova() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		return template;
	}

	private static Date menysDies(int dies) {
		Calendar calendar = Calendar.getInstance();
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
