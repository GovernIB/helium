package es.caib.helium.logic.retroces;

import es.caib.helium.persistence.repository.ExpedientRepository;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.PreDestroy;
import javax.annotation.Resource;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.commons.utils.OrigenOperacio;
import es.caib.helium.persistence.entity.AuditoriaConsulta;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaConsultaRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Registre de consultes: qui ha vist quina informació d'un expedient, per als tipus d'expedient que ho tenen activat
 * (paràmetre {@code AUDITORIA_CONSULTES}, pensat per als expedients amb dades sensibles).
 *
 * <p>Les consultes es fan dins transaccions de només lectura i són molt més freqüents que les modificacions, per això
 * no s'escriuen al moment: es posen en una cua en memòria i una tasca les desa per lots cada pocs segons. Una consulta
 * repetida (mateix usuari, expedient i element) dins la finestra de {@value #FINESTRA_MINUTS} minuts només es
 * registra una vegada. Si el node s'atura de cop, es perden les consultes dels darrers segons.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class AuditoriaConsultaHelper {

	static final int FINESTRA_MINUTS = 5;
	private static final long FINESTRA_MS = FINESTRA_MINUTS * 60_000L;
	/** Màxim de consultes a la cua: si la base de dades no respon, no s'omple la memòria. */
	private static final int MAX_CUA = 20_000;
	private static final int LOT_ESCRIPTURA = 1000;

	@Resource
	private RetrocesConfig config;
	@Resource
	private AuditoriaConsultaRepository auditoriaConsultaRepository;
	@Resource
	private PlatformTransactionManager transactionManager;
	@Resource
	private ExpedientRepository expedientRepository;

	private final Queue<AuditoriaConsulta> cua = new ConcurrentLinkedQueue<>();
	private final AtomicInteger midaCua = new AtomicInteger();
	/** Darrera consulta registrada per clau (usuari, expedient, element, id), per no repetir-la dins la finestra. */
	private final Map<String, Long> darreres = new ConcurrentHashMap<>();

	/**
	 * Registra que l'usuari actual ha consultat informació de l'expedient, si el seu tipus té el registre de
	 * consultes actiu.
	 *
	 * @param elementId identificador de l'element (document, tasca...), si n'hi ha.
	 * @param descripcio text per identificar-lo (codi, nom...), si n'hi ha.
	 */
	public void registrar(Expedient expedient, AuditoriaConsultaElementEnumDto element, String elementId, String descripcio) {
		try {
			if (expedient == null || expedient.getId() == null || !config.isAuditoriaConsultes(expedient.getTipus())) {
				return;
			}
			String usuari = RetrocesHelper.usuariActual();
			long ara = System.currentTimeMillis();
			String clau = usuari + "|" + expedient.getId() + "|" + element + "|" + (elementId != null ? elementId : "");
			Long darrera = darreres.get(clau);
			if (darrera != null && ara - darrera < FINESTRA_MS) {
				return;
			}
			darreres.put(clau, ara);
			if (midaCua.get() >= MAX_CUA) {
				log.warn("La cua del registre de consultes és plena ({}): es descarta la consulta de l'expedient {}", MAX_CUA, expedient.getId());
				return;
			}
			AuditoriaConsulta consulta = new AuditoriaConsulta();
			consulta.setData(new Date(ara));
			consulta.setUsuari(usuari);
			consulta.setExpedientId(expedient.getId());
			consulta.setExpedientTipusId(expedient.getTipus() != null ? expedient.getTipus().getId() : null);
			consulta.setEntornId(expedient.getEntorn() != null ? expedient.getEntorn().getId() : null);
			consulta.setExpedientNumero(RetrocesHelper.numeroExpedient(expedient));
			consulta.setElement(element);
			consulta.setElementId(retallar(elementId, 255));
			consulta.setDescripcio(retallar(descripcio, 1024));
			consulta.setOrigen(OrigenOperacio.getOrigen());
			cua.add(consulta);
			midaCua.incrementAndGet();
		} catch (Exception ex) {
			// El registre de consultes no ha d'impedir mai la consulta
			log.warn("No s'ha pogut registrar la consulta de l'expedient {}: {}", expedient != null ? expedient.getId() : null, ex.getMessage());
		}
	}

	/** Com {@link #registrar(Expedient, AuditoriaConsultaElementEnumDto, String, String)}, a partir de l'id. */
	public void registrar(Long expedientId, AuditoriaConsultaElementEnumDto element, String elementId, String descripcio) {
		if (expedientId == null) {
			return;
		}
		try {
			expedientRepository.findById(expedientId).ifPresent(expedient -> registrar(expedient, element, elementId, descripcio));
		} catch (Exception ex) {
			log.warn("No s'ha pogut registrar la consulta de l'expedient {}: {}", expedientId, ex.getMessage());
		}
	}

	/** Desa les consultes de la cua (cada 10 segons i en aturar l'aplicació). */
	@Scheduled(fixedDelay = 10_000, initialDelay = 10_000)
	public void escriure() {
		while (true) {
			List<AuditoriaConsulta> lot = new ArrayList<>();
			AuditoriaConsulta consulta;
			while (lot.size() < LOT_ESCRIPTURA && (consulta = cua.poll()) != null) {
				midaCua.decrementAndGet();
				lot.add(consulta);
			}
			if (lot.isEmpty()) {
				break;
			}
			try {
				transaccioNova().executeWithoutResult(status -> auditoriaConsultaRepository.saveAll(lot));
			} catch (Exception ex) {
				// Es tornen a la cua per a la propera execució (sense superar el màxim; l'id assignat pel desat fallit
				// es descarta perquè es tornin a inserir)
				int retornades = 0;
				for (AuditoriaConsulta pendent : lot) {
					if (midaCua.get() >= MAX_CUA) {
						break;
					}
					pendent.setId(null);
					cua.add(pendent);
					midaCua.incrementAndGet();
					retornades++;
				}
				log.error("No s'han pogut desar {} consultes al registre de consultes ({} tornen a la cua, {} es descarten)",
						lot.size(), retornades, lot.size() - retornades, ex);
				break;
			}
		}
		long limit = System.currentTimeMillis() - FINESTRA_MS;
		darreres.values().removeIf(darrera -> darrera < limit);
	}

	@PreDestroy
	public void aturar() {
		escriure();
	}

	/** Retenció: esborra les consultes més antigues que els dies configurats per al tipus (o globals, sense tipus). */
	public void purgar(ExpedientTipus tipus) {
		int dies = config.getAuditoriaConsultesPurgaDies(tipus);
		if (dies <= 0) {
			return;
		}
		Calendar data = Calendar.getInstance();
		data.add(Calendar.DAY_OF_MONTH, -dies);
		Long tipusId = tipus != null ? tipus.getId() : null;
		Integer esborrades = transaccioNova().execute(status ->
				auditoriaConsultaRepository.purgarFins(data.getTime(), tipusId == null, tipusId));
		if (esborrades != null && esborrades > 0) {
			log.info("Registre de consultes purgat: {} files (tipus {})", esborrades, tipus != null ? tipus.getCodi() : "-");
		}
	}

	/** Consultes pendents d'escriure (proves). */
	int pendents() {
		return midaCua.get();
	}

	private TransactionTemplate transaccioNova() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		return template;
	}

	private static String retallar(String text, int max) {
		return text != null && text.length() > max ? text.substring(0, max) : text;
	}

}
