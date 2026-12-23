package es.caib.helium.api.controller.rest;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import es.caib.helium.logic.intf.service.PortasignaturesService;

import java.security.Principal;

@Slf4j
public class ProcessDocumentPortafibRunnable implements Runnable {

	private Integer documentId;
	private boolean rebujat;
	private String motiuRebuig;
	private String usuariCodi;
	private PortasignaturesService portasignaturesService;

	ProcessDocumentPortafibRunnable(
		Integer documentId,
		boolean rebujat,
		String motiuRebuig,
		String usuariCodi, PortasignaturesService portasignaturesService) {
		this.documentId = documentId;
		this.rebujat = rebujat;
		this.motiuRebuig = motiuRebuig;
		this.portasignaturesService = portasignaturesService;
	}

	@Override
	public void run() {
		try {
			// Posa l'usuari al thread per evitar errors guardant el registre d'accions.
			if (usuariCodi == null || usuariCodi.isEmpty()) {
				usuariCodi = "anonymousUser";
			}
			Principal principal = new Principal() {
				public String getName() {
					return usuariCodi;
				}
			};
			Authentication authentication =  new UsernamePasswordAuthenticationToken(principal, null);
			SecurityContextHolder.getContext().setAuthentication(authentication);

			// Executa l'acció de forma separada del callback
			this.portasignaturesService.processarDocumentCallbackPortasignatures(
				documentId,
				rebujat,
				motiuRebuig);
		} catch (Exception ex) {
			log.error("Error procés petició callback portasignatures (id=" + documentId + "): " + ex.getMessage());
		}
	}

}
