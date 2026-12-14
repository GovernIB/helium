package es.caib.helium.logic.retroces;

import java.util.Date;
import java.util.List;

import javax.annotation.Resource;

import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Purga del detall de l'historial del motor dels expedients finalitzats fa més de
 * {@code HISTORIC_PURGA_DIES} dies (paràmetre per tipus; -1 = no) i que ja no tenen informació de retrocés
 * ({@link WorkflowEngineApi#purgarHistoric}). La crida la purga programada ({@link RetrocesPurgaHelper#purgar()}),
 * per lots, i cada expedient va en una transacció pròpia: un error no atura la resta. L'expedient queda marcat
 * ({@code historicPurgat}); desfinalitzar-lo treu la marca.
 */
@Slf4j
@Component
public class HistoricMotorPurgaHelper {

	@Resource
	private RetrocesConfig config;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private ExpedientRepository expedientRepository;
	@Resource
	@Lazy
	private WorkflowEngineApi workflowEngineApi;
	@Resource
	private PlatformTransactionManager transactionManager;

	/**
	 * @param limit hora (ms) a partir de la qual s'atura
	 * @return nombre d'expedients purgats
	 */
	public long purgar(long limit) {
		long purgats = 0;
		int lot = Math.max(1, config.getPurgaLot());
		for (ExpedientTipus tipus : expedientTipusRepository.findAll()) {
			int dies = config.getHistoricPurgaDies(tipus);
			if (dies < 0 || ExpedientTipusTipusEnumDto.ESTAT.equals(tipus.getTipus())) {
				continue;
			}
			Date tall = new Date(System.currentTimeMillis() - dies * 86_400_000L);
			while (System.currentTimeMillis() <= limit) {
				List<Expedient> pendents = expedientRepository.findPendentsPurgarHistoric(
						tipus.getId(), tall, PageRequest.of(0, lot));
				for (Expedient expedient : pendents) {
					if (System.currentTimeMillis() > limit) {
						log.info("La purga de l'historial del motor s'atura per durada màxima; continuarà a la propera execució");
						return purgats;
					}
					if (purgarExpedient(expedient.getId())) {
						purgats++;
					}
				}
				if (pendents.size() < lot) {
					break;
				}
			}
		}
		if (purgats > 0) {
			log.info("Historial del motor purgat de {} expedients", purgats);
		}
		return purgats;
	}

	private boolean purgarExpedient(Long expedientId) {
		TransactionTemplate template = new TransactionTemplate(transactionManager);
		template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		try {
			return Boolean.TRUE.equals(template.execute(status -> {
				Expedient expedient = expedientRepository.findById(expedientId).orElse(null);
				if (expedient == null) {
					return false;
				}
				int files = workflowEngineApi.purgarHistoric(expedient.getProcessInstanceId());
				// Marcat també si el procés no ha acabat (finalitzat manualment): no es torna a provar cada nit
				expedient.setHistoricPurgat(new Date());
				return files >= 0;
			}));
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut purgar l'historial del motor de l'expedient {}: {}", expedientId, ex.getMessage());
			// Marca en una transacció a part perquè un error persistent no bloquegi el lot
			marcarError(expedientId);
			return false;
		}
	}

	private void marcarError(Long expedientId) {
		try {
			TransactionTemplate template = new TransactionTemplate(transactionManager);
			template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
			template.executeWithoutResult(status -> expedientRepository.findById(expedientId)
					.ifPresent(expedient -> expedient.setHistoricPurgat(new Date())));
		} catch (RuntimeException ex) {
			log.warn("No s'ha pogut marcar l'expedient {}: {}", expedientId, ex.getMessage());
		}
	}

}
