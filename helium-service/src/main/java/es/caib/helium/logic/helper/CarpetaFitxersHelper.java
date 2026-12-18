package es.caib.helium.logic.helper;

import javax.annotation.PostConstruct;

import org.springframework.stereotype.Component;

import es.caib.helium.persistence.entity.DocumentStore;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.repository.ExpedientRepository;
import es.caib.helium.persistence.fitxers.MagatzemFitxers;

/**
 * Carpeta de l'expedient al magatzem de fitxers ({@link MagatzemFitxers}): {@code <codi tipus>/<número expedient>}
 * (o {@code id-<id>} si l'expedient no té número). Serveix per als documents de qualsevol instància de procés de
 * l'expedient (també subprocessos i l'expedient que s'està iniciant), per a l'auditoria arxivada i per a les dades de
 * retrocés (aquestes, precedides del codi de l'entorn).
 */
@Component
public class CarpetaFitxersHelper implements MagatzemFitxers.ResolutorCarpeta {

	private final ExpedientHelper expedientHelper;
	private final ExpedientRepository expedientRepository;

	public CarpetaFitxersHelper(ExpedientHelper expedientHelper, ExpedientRepository expedientRepository) {
		this.expedientHelper = expedientHelper;
		this.expedientRepository = expedientRepository;
	}

	@PostConstruct
	void registrar() {
		MagatzemFitxers.setResolutor(this);
	}

	@Override
	public String carpetaExpedient(String processInstanceId) {
		Expedient expedient;
		if (processInstanceId.startsWith(DocumentStore.PREFIX_AUDITORIA)) {
			Long id = Long.valueOf(processInstanceId.substring(DocumentStore.PREFIX_AUDITORIA.length()));
			expedient = expedientRepository.findById(id).orElse(null);
		} else {
			expedient = expedientHelper.findExpedientByProcessInstanceId(processInstanceId);
		}
		return expedient != null ? carpeta(expedient) : null;
	}

	@Override
	public String carpetaExpedient(Long expedientId) {
		return expedientRepository.findById(expedientId).map(CarpetaFitxersHelper::carpeta).orElse(null);
	}

	/** {@code <codi entorn>/<codi tipus>/<número>}: carpeta de les dades de retrocés. */
	@Override
	public String carpetaRetroces(Long expedientId) {
		return expedientRepository.findById(expedientId)
				.map(e -> (e.getEntorn() != null ? e.getEntorn().getCodi() : "_sense_entorn") + "/" + carpeta(e))
				.orElse(null);
	}

	static String carpeta(Expedient expedient) {
		String tipus = expedient.getTipus() != null ? expedient.getTipus().getCodi() : null;
		String numero = expedient.getNumero();
		if (numero == null || numero.isBlank()) {
			numero = "id-" + expedient.getId();
		}
		// El número pot dur '/' (p. ex. 2026/0001): no ha de crear subcarpetes
		return (tipus != null ? tipus : "_sense_tipus") + "/" + numero.replace('/', '-').replace('\\', '-');
	}

}
