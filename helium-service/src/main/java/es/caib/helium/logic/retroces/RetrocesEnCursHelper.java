package es.caib.helium.logic.retroces;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.persistence.entity.RetrocesEnCurs;
import es.caib.helium.persistence.repository.RetrocesEnCursRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Marca d'expedient amb un retrocés en curs (pas 2 de la saga). Es posa en una transacció pròpia abans de les
 * compensacions, perquè la vegin els altres fils i nodes, i es treu quan acaba la transacció del retrocés (confirmada o
 * desfeta). Mentre hi és, qualsevol operació que modifiqui l'expedient ({@link RetrocesHelper}, en obrir-ne
 * l'operació) falla, i tampoc no se'n pot començar un altre retrocés. No és un bloqueig de base de dades: les crides
 * externes de les compensacions no retenen connexions ni files bloquejades.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class RetrocesEnCursHelper {

	/** Una marca més antiga es considera abandonada (node aturat a mig retrocés). */
	static final long CADUCITAT_MS = 30L * 60 * 1000;

	/** Expedients marcats pel fil actual: el mateix retrocés sí que els pot modificar. */
	private static final ThreadLocal<Set<Long>> PROPIS = ThreadLocal.withInitial(HashSet::new);

	@Autowired
	private RetrocesEnCursRepository retrocesEnCursRepository;
	@Autowired
	private PlatformTransactionManager transactionManager;

	/**
	 * Posa la marca i la treu en acabar la transacció actual (si n'hi ha; si no, ho ha de fer qui crida amb
	 * {@link #desmarcar(Long)}).
	 *
	 * @throws ValidacioException si l'expedient ja té un retrocés en curs
	 */
	public void marcar(Long expedientId, String usuari) {
		if (PROPIS.get().contains(expedientId)) {
			return;
		}
		Date ara = new Date();
		try {
			nova().executeWithoutResult(status -> {
				retrocesEnCursRepository.esborrarCaducada(expedientId, caducitat(ara));
				RetrocesEnCurs marca = new RetrocesEnCurs();
				marca.setExpedientId(expedientId);
				marca.setUsuari(usuari);
				marca.setDataInici(ara);
				retrocesEnCursRepository.saveAndFlush(marca);
			});
		} catch (DataIntegrityViolationException ex) {
			throw new ValidacioException("Aquest expedient ja té un retrocés en curs" + descripcio(expedientId) + ".");
		}
		PROPIS.get().add(expedientId);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					desmarcar(expedientId);
				}
			});
		}
	}

	/** Treu la marca (transacció pròpia). No falla: si no es pot, caducarà. */
	public void desmarcar(Long expedientId) {
		PROPIS.get().remove(expedientId);
		if (PROPIS.get().isEmpty()) {
			PROPIS.remove();
		}
		try {
			nova().executeWithoutResult(status -> retrocesEnCursRepository.esborrar(expedientId));
		} catch (RuntimeException ex) {
			log.error("No s'ha pogut treure la marca de retrocés en curs de l'expedient {}", expedientId, ex);
		}
	}

	/**
	 * @throws ValidacioException si un altre fil o node té un retrocés en curs de l'expedient
	 */
	public void comprovar(Long expedientId) {
		if (expedientId == null || PROPIS.get().contains(expedientId)) {
			return;
		}
		RetrocesEnCurs marca = retrocesEnCursRepository.findVigent(expedientId, caducitat(new Date()));
		if (marca != null) {
			throw new ValidacioException("No es pot modificar l'expedient: té un retrocés en curs"
					+ descripcio(marca) + ". Tornau-ho a provar quan hagi acabat.");
		}
	}

	/** Marca vigent de l'expedient (per mostrar-la), o null. */
	public RetrocesEnCurs findVigent(Long expedientId) {
		return retrocesEnCursRepository.findVigent(expedientId, caducitat(new Date()));
	}

	private String descripcio(Long expedientId) {
		try {
			RetrocesEnCurs marca = nova().execute(status -> retrocesEnCursRepository.findVigent(expedientId, caducitat(new Date())));
			return descripcio(marca);
		} catch (RuntimeException ex) {
			return "";
		}
	}

	private static String descripcio(RetrocesEnCurs marca) {
		if (marca == null) {
			return "";
		}
		return " (" + (marca.getUsuari() != null ? marca.getUsuari() + ", " : "") + "des de les "
				+ new SimpleDateFormat("HH:mm:ss").format(marca.getDataInici()) + ")";
	}

	private static Date caducitat(Date ara) {
		return new Date(ara.getTime() - CADUCITAT_MS);
	}

	private TransactionTemplate nova() {
		TransactionTemplate tt = new TransactionTemplate(transactionManager);
		tt.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		return tt;
	}
}
