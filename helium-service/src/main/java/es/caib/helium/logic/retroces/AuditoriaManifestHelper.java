package es.caib.helium.logic.retroces;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import es.caib.helium.integracio.plugins.firma.FirmaResposta;
import es.caib.helium.logic.helper.PluginHelper;
import es.caib.helium.persistence.entity.AuditoriaBloc;
import es.caib.helium.persistence.entity.AuditoriaManifest;
import es.caib.helium.persistence.fitxers.FitxerNoDisponibleException;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;
import es.caib.helium.persistence.fitxers.SegmentsAuditoria;
import es.caib.helium.persistence.repository.AuditoriaBlocRepository;
import es.caib.helium.persistence.repository.AuditoriaManifestRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Manifests de l'auditoria arxivada. Cada dia tancat, els blocs arxivats aquell dia (fins a {@value #MAX_BLOCS} per
 * manifest) es llisten en un manifest JSON amb el seu hash i el hash del manifest anterior (cadena global): modificar,
 * treure o afegir un bloc o un manifest trenca la cadena. Amb la propietat {@value #PROPIETAT_SIGNAR}, cada manifest
 * es signa amb el plugin de signatura en servidor (segell d'òrgan); si falla, es reintenta a la propera execució.
 * S'executa dins la purga programada (bloqueig entre nodes), per això la cadena és única.
 */
@Slf4j
@Component
public class AuditoriaManifestHelper {

	public static final String PROPIETAT_SIGNAR = "es.caib.helium.auditoria.manifest.signar";
	static final int MAX_BLOCS = 1000;
	private static final ObjectMapper MAPPER = new ObjectMapper().disable(SerializationFeature.INDENT_OUTPUT);

	@Resource
	private AuditoriaBlocRepository auditoriaBlocRepository;
	@Resource
	private AuditoriaManifestRepository auditoriaManifestRepository;
	@Resource
	@Lazy
	private PluginHelper pluginHelper;
	@Resource
	private Environment environment;
	@Resource
	private PlatformTransactionManager transactionManager;

	/**
	 * Genera els manifests dels dies tancats pendents i reintenta les signatures que falten.
	 *
	 * @return el nombre de manifests generats.
	 */
	public int generar(long limit) {
		int generats = 0;
		Date avui = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
		while (System.currentTimeMillis() < limit) {
			Long id = transaccioNova().execute(status -> generarUn(avui));
			if (id == null) {
				break;
			}
			generats++;
		}
		if (isSignar()) {
			for (AuditoriaManifest manifest : auditoriaManifestRepository.findBySignaturaTipusIsNullOrderByIdAsc()) {
				if (System.currentTimeMillis() > limit) {
					break;
				}
				Long id = manifest.getId();
				transaccioNova().executeWithoutResult(status -> signar(auditoriaManifestRepository.getById(id)));
			}
		}
		return generats;
	}

	/** Genera un manifest amb els blocs pendents del dia tancat més antic; null si no n'hi ha. */
	Long generarUn(Date fins) {
		List<AuditoriaBloc> pendents = auditoriaBlocRepository.findSenseManifestFins(fins, PageRequest.of(0, MAX_BLOCS));
		if (pendents.isEmpty()) {
			return null;
		}
		LocalDate dia = dia(pendents.get(0).getDataArxivat());
		List<AuditoriaBloc> blocs = new ArrayList<>();
		for (AuditoriaBloc bloc : pendents) {
			if (dia(bloc.getDataArxivat()).equals(dia)) {
				blocs.add(bloc);
			}
		}
		AuditoriaManifest anterior = auditoriaManifestRepository.findTopByOrderByIdDesc();
		AuditoriaManifest manifest = new AuditoriaManifest();
		manifest.setDia(Date.from(dia.atStartOfDay(ZoneId.systemDefault()).toInstant()));
		manifest.setBlocs(blocs.size());
		manifest.setHashAnterior(anterior != null ? anterior.getHash() : null);
		manifest.setDataCreacio(new Date());
		manifest.setHash("-");
		manifest = auditoriaManifestRepository.save(manifest);
		byte[] contingut = contingut(manifest, dia, blocs);
		manifest.setHash(SegmentsAuditoria.hash(contingut));
		if (MagatzemFitxers.isActiuRetrocesAuditoria()) {
			manifest.setFitxer(MagatzemFitxers.desarManifest(dia, manifest.getId(), contingut));
		} else {
			manifest.setContingut(contingut);
		}
		for (AuditoriaBloc bloc : blocs) {
			bloc.setManifestId(manifest.getId());
		}
		if (isSignar()) {
			signar(manifest, contingut);
		}
		log.info("Manifest d'auditoria {} del {} generat ({} blocs)", manifest.getId(), dia, blocs.size());
		return manifest.getId();
	}

	static byte[] contingut(AuditoriaManifest manifest, LocalDate dia, List<AuditoriaBloc> blocs) {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("versio", 1);
		json.put("id", manifest.getId());
		json.put("dia", dia.toString());
		json.put("anterior", manifest.getHashAnterior());
		List<Map<String, Object>> llista = new ArrayList<>();
		for (AuditoriaBloc bloc : blocs) {
			Map<String, Object> fila = new LinkedHashMap<>();
			fila.put("id", bloc.getId());
			fila.put("expedientId", bloc.getExpedientId());
			fila.put("expedientNumero", bloc.getExpedientNumero());
			fila.put("expedientTipusId", bloc.getExpedientTipusId());
			fila.put("fitxer", bloc.getFitxer());
			fila.put("posicio", bloc.getPosicio());
			fila.put("longitud", bloc.getLongitud());
			fila.put("files", bloc.getFiles());
			fila.put("hash", bloc.getHash());
			llista.add(fila);
		}
		json.put("blocs", llista);
		try {
			return MAPPER.writeValueAsBytes(json);
		} catch (Exception ex) {
			throw new IllegalStateException("No s'ha pogut generar el manifest d'auditoria", ex);
		}
	}

	private void signar(AuditoriaManifest manifest) {
		try {
			signar(manifest, llegirContingut(manifest));
		} catch (RuntimeException ex) {
			manifest.setError(abreujar(ex.getMessage()));
		}
	}

	private void signar(AuditoriaManifest manifest, byte[] contingut) {
		try {
			FirmaResposta resposta = pluginHelper.firmaServidorContingut(
					"auditoria-manifest-" + manifest.getId(),
					"auditoria-manifest-" + manifest.getId() + ".json",
					"Manifest de l'auditoria arxivada de Helium",
					contingut,
					"application/json");
			if (manifest.getFitxer() != null) {
				MagatzemFitxers.desarSignaturaManifest(manifest.getFitxer(), resposta.getContingut());
			} else {
				manifest.setSignatura(resposta.getContingut());
			}
			manifest.setSignaturaTipus(resposta.getTipusFirmaEni() != null ? resposta.getTipusFirmaEni() : resposta.getTipusFirma());
			if (manifest.getSignaturaTipus() == null) {
				manifest.setSignaturaTipus("SIGNAT");
			}
			manifest.setDataSignatura(new Date());
			manifest.setError(null);
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut signar el manifest d'auditoria {}: {}", manifest.getId(), ex.getMessage());
			manifest.setError(abreujar("Signatura: " + ex.getMessage()));
		}
	}

	/**
	 * Verifica la cadena de manifests: contingut llegible, hash, enllaç amb l'anterior, i que cada bloc que encara
	 * existeix té el hash que hi consta. Amb {@code llegirBlocs}, també llegeix cada bloc i en comprova el contingut.
	 *
	 * @return els errors trobats (buit si tot és correcte).
	 */
	public List<String> verificar(boolean llegirBlocs, long limit, AuditoriaArxiuHelper arxiu) {
		List<String> errors = new ArrayList<>();
		String anterior = null;
		for (AuditoriaManifest manifest : auditoriaManifestRepository.findAllByOrderByIdAsc()) {
			if (System.currentTimeMillis() > limit) {
				errors.add("Verificació interrompuda per temps al manifest " + manifest.getId() + ".");
				break;
			}
			if (anterior != null && !anterior.equals(manifest.getHashAnterior())) {
				errors.add("Manifest " + manifest.getId() + ": no enllaça amb l'anterior (cadena trencada).");
			}
			anterior = manifest.getHash();
			byte[] contingut;
			try {
				contingut = llegirContingut(manifest);
			} catch (RuntimeException ex) {
				errors.add("Manifest " + manifest.getId() + ": " + ex.getMessage());
				continue;
			}
			if (!manifest.getHash().equalsIgnoreCase(SegmentsAuditoria.hash(contingut))) {
				errors.add("Manifest " + manifest.getId() + ": el hash no coincideix.");
				continue;
			}
			if (isSignar() && manifest.getSignaturaTipus() == null) {
				errors.add("Manifest " + manifest.getId() + ": encara no està signat.");
			}
			try {
				JsonNode json = MAPPER.readTree(contingut);
				Map<Long, String> hashos = new LinkedHashMap<>();
				for (JsonNode bloc : json.get("blocs")) {
					hashos.put(bloc.get("id").asLong(), bloc.get("hash").asText());
				}
				for (AuditoriaBloc bloc : auditoriaBlocRepository.findByManifestIdOrderByIdAsc(manifest.getId())) {
					String esperat = hashos.get(bloc.getId());
					if (esperat == null) {
						errors.add("Bloc " + bloc.getId() + ": no és al manifest " + manifest.getId() + " que el referencia.");
					} else if (!esperat.equalsIgnoreCase(bloc.getHash())) {
						errors.add("Bloc " + bloc.getId() + ": el hash no és el del manifest " + manifest.getId() + ".");
					} else if (llegirBlocs) {
						try {
							arxiu.llegirBloc(bloc);
						} catch (RuntimeException ex) {
							errors.add(ex.getMessage());
						}
					}
				}
			} catch (java.io.IOException ex) {
				errors.add("Manifest " + manifest.getId() + ": no és un JSON vàlid.");
			}
		}
		return errors;
	}

	/** Estat de l'auditoria arxivada per a la pantalla d'administració. */
	public void omplirEstat(es.caib.helium.commons.dto.RetrocesEstatDto estat) {
		List<Object[]> files = auditoriaBlocRepository.findEstadistiques();
		if (!files.isEmpty() && files.get(0) != null) {
			Object[] fila = files.get(0);
			estat.setArxiuBlocs(numero(fila[0]));
			estat.setArxiuBlocsBytes(numero(fila[1]));
			estat.setArxiuSegments(numero(fila[2]));
			estat.setArxiuBlocsSenseManifest(numero(fila[3]));
		}
		estat.setArxiuFitxers(MagatzemFitxers.isActiuRetrocesAuditoria());
		estat.setManifests(auditoriaManifestRepository.count());
		estat.setManifestsSenseSignar(auditoriaManifestRepository.countBySignaturaTipusIsNull());
		estat.setManifestSignar(isSignar());
		AuditoriaManifest darrer = auditoriaManifestRepository.findTopByOrderByIdDesc();
		if (darrer != null) {
			estat.setManifestDarrerDia(darrer.getDia());
			estat.setManifestDarrerError(darrer.getError());
		}
	}

	private static long numero(Object valor) {
		return valor instanceof Number ? ((Number) valor).longValue() : 0L;
	}

	private byte[] llegirContingut(AuditoriaManifest manifest) {
		if (manifest.getFitxer() != null) {
			if (!MagatzemFitxers.existeix(manifest.getFitxer())) {
				throw new FitxerNoDisponibleException(manifest.getFitxer(), "el fitxer no existeix");
			}
			return MagatzemFitxers.llegir(manifest.getFitxer());
		}
		if (manifest.getContingut() == null) {
			throw new IllegalStateException("el manifest no té contingut");
		}
		return manifest.getContingut();
	}

	public boolean isSignar() {
		return Boolean.parseBoolean(environment.getProperty(PROPIETAT_SIGNAR, "false").trim());
	}

	private static LocalDate dia(Date data) {
		return data.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
	}

	private static String abreujar(String text) {
		return text != null && text.length() > 1000 ? text.substring(0, 1000) : text;
	}

	private TransactionTemplate transaccioNova() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		return template;
	}

}
