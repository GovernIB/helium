package es.caib.helium.logic.helper;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.annotation.PreDestroy;
import javax.annotation.Resource;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;

import es.caib.comanda.model.management.Tasca;
import es.caib.helium.logic.config.JacksonObjectMapperProvider;
import es.caib.helium.persistence.entity.ComandaPendent;
import es.caib.helium.persistence.entity.ComandaPendent.Operacio;
import es.caib.helium.persistence.repository.ComandaPendentRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Cua d'enviament de tasques a Comanda (outbox), perquè les crides HTTP no allarguin ni bloquegin la transacció del
 * motor:
 * <ol>
 * <li>Dins la transacció, cada canvi d'una tasca es desa a {@code HEL_COMANDA_PENDENT} (una fila per tasca i
 * transacció: només en queda el darrer estat). Es desfà amb la transacció, així que mai s'envia res no confirmat.</li>
 * <li>En confirmar-la, s'envia en segon pla (un sol fil): les tasques a desar en una crida
 * {@code POST /tasques/v1/multiple} per lots, les que s'han d'esborrar una a una.</li>
 * <li>Si falla, la fila es reintenta més tard (1, 2, 4... minuts, fins a 1 hora) des de la tasca programada
 * {@code enviarComanda}, que també envia el que hagi quedat pendent (reinici, un altre node).</li>
 * </ol>
 * Si dues files de la mateixa tasca coincideixen, només s'envia la més recent. Enviar dues vegades el mateix és
 * inofensiu (Comanda crea o actualitza), per això entre nodes no cal cap bloqueig.
 */
@Slf4j
@Component
public class ComandaCuaHelper {

	static final int LOT = 50;
	static final int MAX_FILES = 500;
	static final long DURADA_MAX_MS = 45_000L;
	static final long ESPERA_MAX_MS = 60 * 60_000L;

	private static final Object CLAU_TRANSACCIO = new Object();

	@Resource
	private ComandaPendentRepository comandaPendentRepository;
	@Resource
	private ComandaHelper comandaHelper;
	@Resource
	private PlatformTransactionManager transactionManager;

	private final ObjectMapper objectMapper = new JacksonObjectMapperProvider().getContext(Tasca.class);

	/** Un sol fil; mentre envia, com a molt una execució més en espera (la resta no caldrien: ja ho enviarà). */
	private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
			1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(1),
			r -> {
				Thread t = new Thread(r, "helium-comanda");
				t.setDaemon(true);
				return t;
			},
			new ThreadPoolExecutor.DiscardPolicy());
	private final AtomicBoolean enviant = new AtomicBoolean();

	public void encuarDesar(String tascaId, Tasca tasca) throws Exception {
		encuar(tascaId, Operacio.DESAR, objectMapper.writeValueAsString(tasca));
	}

	public void encuarEsborrar(String tascaId) {
		encuar(tascaId, Operacio.ESBORRAR, null);
	}

	private void encuar(String tascaId, Operacio operacio, String dades) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			// Sense transacció: es desa tot sol i s'envia de seguida
			comandaPendentRepository.save(nova(tascaId, operacio, dades));
			enviarEnSegonPla();
			return;
		}
		@SuppressWarnings("unchecked")
		Map<String, ComandaPendent> perTasca = (Map<String, ComandaPendent>) TransactionSynchronizationManager.getResource(CLAU_TRANSACCIO);
		if (perTasca == null) {
			Map<String, ComandaPendent> mapa = new HashMap<>();
			perTasca = mapa;
			TransactionSynchronizationManager.bindResource(CLAU_TRANSACCIO, mapa);
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void suspend() {
					TransactionSynchronizationManager.unbindResourceIfPossible(CLAU_TRANSACCIO);
				}
				@Override
				public void resume() {
					// Les transaccions internes (REQUIRES_NEW) el desvinculen: es torna a lligar en reprendre
					if (!TransactionSynchronizationManager.hasResource(CLAU_TRANSACCIO)) {
						TransactionSynchronizationManager.bindResource(CLAU_TRANSACCIO, mapa);
					}
				}
				@Override
				public void afterCompletion(int status) {
					TransactionSynchronizationManager.unbindResourceIfPossible(CLAU_TRANSACCIO);
					if (status == STATUS_COMMITTED) {
						enviarEnSegonPla();
					}
				}
			});
		}
		ComandaPendent fila = perTasca.get(tascaId);
		if (fila == null) {
			fila = comandaPendentRepository.save(nova(tascaId, operacio, dades));
			perTasca.put(tascaId, fila);
		} else {
			// La mateixa tasca ja ha canviat en aquesta transacció: només en val el darrer estat
			fila.setOperacio(operacio);
			fila.setDades(dades);
			fila.setData(new Date());
			fila.setVersio(fila.getVersio() + 1);
		}
	}

	private static ComandaPendent nova(String tascaId, Operacio operacio, String dades) {
		ComandaPendent fila = new ComandaPendent();
		fila.setTascaId(tascaId);
		fila.setOperacio(operacio);
		fila.setDades(dades);
		Date ara = new Date();
		fila.setData(ara);
		fila.setProperIntent(ara);
		return fila;
	}

	/** Llança l'enviament en el fil de Comanda (no bloqueja qui el crida). */
	public void enviarEnSegonPla() {
		try {
			executor.execute(this::enviarPendents);
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut llançar l'enviament a Comanda: {}", ex.getMessage());
		}
	}

	/**
	 * Envia els canvis pendents que toquen (tasca programada i segon pla). Si ja s'està enviant en aquest node, no fa
	 * res.
	 *
	 * @return files enviades correctament
	 */
	public int enviarPendents() {
		if (!enviant.compareAndSet(false, true)) {
			return 0;
		}
		try {
			int enviades = 0;
			long limit = System.currentTimeMillis() + DURADA_MAX_MS;
			while (System.currentTimeMillis() < limit) {
				List<ComandaPendent> files = llegirPendents();
				if (files.isEmpty()) {
					break;
				}
				int correctes = enviar(files);
				enviades += correctes;
				if (files.size() < MAX_FILES || correctes == 0) {
					// Tot enviat, o Comanda no respon: ja es reintentarà
					break;
				}
			}
			return enviades;
		} finally {
			enviant.set(false);
		}
	}

	private List<ComandaPendent> llegirPendents() {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		template.setReadOnly(true);
		return template.execute(status -> {
			List<ComandaPendent> files = comandaPendentRepository.findPendents(new Date(), PageRequest.of(0, MAX_FILES));
			// Carrega les dades (LOB) dins la transacció
			files.forEach(ComandaPendent::getDades);
			return files;
		});
	}

	/** @return files resoltes (enviades, o substituïdes per una de més recent de la mateixa tasca) */
	int enviar(List<ComandaPendent> files) {
		// Només la fila més recent de cada tasca; les anteriors es resolen amb ella
		Map<String, List<ComandaPendent>> perTasca = new LinkedHashMap<>();
		for (ComandaPendent fila : files) {
			perTasca.computeIfAbsent(fila.getTascaId(), k -> new ArrayList<>()).add(fila);
		}
		List<List<ComandaPendent>> desar = new ArrayList<>();
		List<List<ComandaPendent>> esborrar = new ArrayList<>();
		for (List<ComandaPendent> grup : perTasca.values()) {
			ComandaPendent darrera = grup.get(grup.size() - 1);
			(darrera.getOperacio() == Operacio.ESBORRAR ? esborrar : desar).add(grup);
		}
		int resoltes = 0;
		for (int i = 0; i < desar.size(); i += LOT) {
			List<List<ComandaPendent>> lot = desar.subList(i, Math.min(i + LOT, desar.size()));
			try {
				List<Tasca> tasques = new ArrayList<>();
				for (List<ComandaPendent> grup : lot) {
					tasques.add(objectMapper.readValue(grup.get(grup.size() - 1).getDades(), Tasca.class));
				}
				comandaHelper.desarTasques(tasques);
				resoltes += resoldre(lot);
			} catch (Exception ex) {
				log.warn("[COMANDA] Error enviant {} tasques: {}", lot.size(), ex.getMessage());
				marcarError(lot, ex);
			}
		}
		for (List<ComandaPendent> grup : esborrar) {
			try {
				comandaHelper.esborrarTasca(grup.get(0).getTascaId());
				resoltes += resoldre(java.util.Collections.singletonList(grup));
			} catch (Exception ex) {
				log.warn("[COMANDA] Error esborrant la tasca {}: {}", grup.get(0).getTascaId(), ex.getMessage());
				marcarError(java.util.Collections.singletonList(grup), ex);
			}
		}
		return resoltes;
	}

	private int resoldre(List<List<ComandaPendent>> grups) {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		Integer n = template.execute(status -> {
			int esborrades = 0;
			for (List<ComandaPendent> grup : grups) {
				for (ComandaPendent fila : grup) {
					// Si ha canviat mentre s'enviava, es queda per al proper enviament
					esborrades += comandaPendentRepository.deleteEnviat(fila.getId(), fila.getVersio());
				}
			}
			return esborrades;
		});
		return n != null ? n : 0;
	}

	private void marcarError(List<List<ComandaPendent>> grups, Exception ex) {
		String error = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getName();
		String errorCurt = error.length() > 2000 ? error.substring(0, 2000) : error;
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		template.executeWithoutResult(status -> {
			for (List<ComandaPendent> grup : grups) {
				for (ComandaPendent fila : grup) {
					Date proper = new Date(System.currentTimeMillis() + espera(fila.getIntents() + 1));
					comandaPendentRepository.marcarError(fila.getId(), fila.getVersio(), proper, errorCurt);
				}
			}
		});
	}

	/** Espera abans del reintent n (1, 2, 4... minuts, fins a 1 hora). */
	static long espera(int intent) {
		long minuts = 1L << Math.min(Math.max(intent - 1, 0), 6);
		return Math.min(minuts * 60_000L, ESPERA_MAX_MS);
	}

	@PreDestroy
	public void aturar() {
		executor.shutdownNow();
	}

}
