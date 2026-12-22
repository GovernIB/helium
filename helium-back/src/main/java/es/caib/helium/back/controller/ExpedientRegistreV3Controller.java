/**
 *
 */
package es.caib.helium.back.controller;

import es.caib.helium.commons.dto.PaginacioParamsDto;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletResponse;

import org.springframework.format.annotation.DateTimeFormat;

import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.exception.ValidacioException;
import javax.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.ui.ModelMap;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.RegistreVista;
import es.caib.helium.commons.dto.InstanciaProcesDto;
import es.caib.helium.commons.dto.ExpedientDto;
import es.caib.helium.logic.intf.service.ExpedientRegistreService;
import es.caib.helium.logic.intf.service.ExpedientService;

/**
 * Controlador per a la pàgina d'informació de l'expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/expedient")
public class ExpedientRegistreV3Controller extends BaseExpedientController {

	@Autowired
	private ExpedientService expedientService;
	@Autowired
	private ExpedientRegistreService expedientRegistreService;



	/**
	 * Pestanya Registre: operacions de l'expedient (auditoria) amb les niades, filtres i accions de retrocés.
	 */
	@RequestMapping(value = "/{expedientId}/registre", method = RequestMethod.GET)
	public String registre(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@RequestParam(value = "usuari", required = false) String usuari,
			@RequestParam(value = "categoria", required = false) AuditoriaCategoriaEnumDto categoria,
			@RequestParam(value = "origen", required = false) OrigenOperacioEnumDto origen,
			@RequestParam(value = "resultat", required = false) String resultat,
			@RequestParam(value = "dataInici", required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date dataInici,
			@RequestParam(value = "dataFi", required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date dataFi,
			@RequestParam(value = "vista", required = false, defaultValue = "PROCESSOS") RegistreVista.Vista vista,
			@RequestParam(value = "agrupacio", required = false, defaultValue = "DETALL") RegistreVista.Agrupacio agrupacio,
			@RequestParam(value = "ordre", required = false, defaultValue = "ASC") RegistreVista.Ordre ordre,
			Model model) {
		ExpedientDto expedient = expedientService.findAmbIdAmbPermis(expedientId);
		RegistreFiltreDto filtre = filtre(usuari, categoria, origen, resultat, dataInici, dataFi);
		List<AuditoriaAccioDto> operacions = expedientRegistreService.registreFindOperacions(expedientId, filtre);
		// Els expedients per estats no tenen procés al motor (el processInstanceId no és de cap instància)
		boolean perEstats = ExpedientTipusTipusEnumDto.ESTAT.equals(expedient.getTipus().getTipus());
		List<InstanciaProcesDto> arbre = expedient.getProcessInstanceId() != null && !perEstats
				? expedientService.getArbreInstanciesProces(expedient.getProcessInstanceId())
				: Collections.<InstanciaProcesDto>emptyList();
		// Els expedients per estats no tenen tasques: s'agrupen per estats (i a l'inrevés)
		if (perEstats && agrupacio == RegistreVista.Agrupacio.TASQUES) {
			agrupacio = RegistreVista.Agrupacio.ESTATS;
		} else if (!perEstats && agrupacio == RegistreVista.Agrupacio.ESTATS) {
			agrupacio = RegistreVista.Agrupacio.TASQUES;
		}
		model.addAttribute("perEstats", perEstats);
		model.addAttribute("expedient", expedient);
		model.addAttribute("filtre", filtre);
		model.addAttribute("vista", vista);
		model.addAttribute("agrupacio", agrupacio);
		model.addAttribute("ordre", ordre);
		model.addAttribute("categories", AuditoriaCategoriaEnumDto.values());
		model.addAttribute("origens", OrigenOperacioEnumDto.values());
		model.addAttribute("numOperacions", operacions.size());
		// A la vista única, les operacions dels subprocessos indiquen de quin procés són
		Map<String, String> titolsProces = new HashMap<String, String>();
		for (InstanciaProcesDto proces : arbre) {
			if (!proces.getId().equals(expedient.getProcessInstanceId())) {
				titolsProces.put(proces.getId(), proces.getTitol());
			}
		}
		model.addAttribute("titolsProces", titolsProces);
		model.addAttribute(
				"grups",
				RegistreVista.ordenar(
						RegistreVista.agrupar(operacions, arbre, expedient.getProcessInstanceId(), vista, agrupacio),
						ordre));
		return "expedientRegistre";
	}

	/** Exporta a CSV les operacions del registre de l'expedient (amb el mateix filtre que la pestanya). */
	@RequestMapping(value = "/{expedientId}/registre/csv", method = RequestMethod.GET)
	public void registreCsv(
			HttpServletRequest request,
			HttpServletResponse response,
			@PathVariable Long expedientId,
			@RequestParam(value = "usuari", required = false) String usuari,
			@RequestParam(value = "categoria", required = false) AuditoriaCategoriaEnumDto categoria,
			@RequestParam(value = "origen", required = false) OrigenOperacioEnumDto origen,
			@RequestParam(value = "resultat", required = false) String resultat,
			@RequestParam(value = "dataInici", required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date dataInici,
			@RequestParam(value = "dataFi", required = false) @DateTimeFormat(pattern = "dd/MM/yyyy") Date dataFi) throws IOException {
		ExpedientDto expedient = expedientService.findAmbIdAmbPermis(expedientId);
		List<AuditoriaAccioDto> operacions = expedientRegistreService.registreFindOperacions(
				expedientId,
				filtre(usuari, categoria, origen, resultat, dataInici, dataFi));
		SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
		StringBuilder csv = new StringBuilder();
		csv.append("id;operacio;data;usuari;accio;categoria;origen;resultat;descripcio;parametres;canvis;error;retroces\n");
		boolean perEstats = ExpedientTipusTipusEnumDto.ESTAT.equals(expedient.getTipus().getTipus());
		for (AuditoriaAccioDto operacio : operacions) {
			afegirFilaCsv(request, csv, operacio, null, sdf, perEstats);
			for (AuditoriaAccioDto fill : operacio.getFills()) {
				afegirFilaCsv(request, csv, fill, operacio.getId(), sdf, perEstats);
			}
		}
		writeFileToResponse(
				"registre_" + (expedient.getNumero() != null ? expedient.getNumero() : expedientId).toString().replaceAll("[^A-Za-z0-9_.-]", "_") + ".csv",
				("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8),
				response);
	}

	/** Registre de consultes de l'expedient (modal): les 1000 més recents. */
	@RequestMapping(value = "/{expedientId}/registre/consultes", method = RequestMethod.GET)
	public String consultes(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		PaginacioParamsDto paginacio = new PaginacioParamsDto();
		paginacio.setPaginaNum(0);
		paginacio.setPaginaTamany(1000);
		paginacio.afegirOrdre("data", PaginacioParamsDto.OrdreDireccioDto.DESCENDENT);
		model.addAttribute("consultes", expedientRegistreService.registreConsultesFind(expedientId, paginacio));
		return "expedient/registreConsultes";
	}

	/** Detall arxivat d'una fila "Resum del dia" del registre de consultes (a la mateixa modal, amb "Tornar"). */
	@RequestMapping(value = "/{expedientId}/registre/consultes/{consultaId}/detall", method = RequestMethod.GET)
	public String consultesDetall(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long consultaId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute("tornar", true);
		try {
			model.addAttribute("detall", expedientRegistreService.registreConsultesArxivades(expedientId, consultaId));
		} catch (Exception ex) {
			logger.error("No s'ha pogut llegir el detall arxivat de les consultes (consultaId=" + consultaId + ")", ex);
			model.addAttribute("error", missatge(ex));
		}
		return "expedient/registreConsultesDetall";
	}

	/**
	 * Flux de l'expedient (modal): diagrames de les definicions de procés de l'expedient amb els nodes en curs i el
	 * recorregut que ha fet, que es pot reproduir pas a pas. Les dades es carreguen de {@code flux/dades}.
	 */
	@RequestMapping(value = "/{expedientId}/registre/flux", method = RequestMethod.GET)
	public String flux(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		return "expedient/registreFlux";
	}

	/** Dades del flux de l'expedient (JSON): instàncies de procés, diagrames i recorregut del motor. */
	@RequestMapping(value = "/{expedientId}/registre/flux/dades", method = RequestMethod.GET)
	@ResponseBody
	public es.caib.helium.commons.dto.FluxExpedientDto fluxDades(
			HttpServletRequest request,
			@PathVariable Long expedientId) {
		return expedientRegistreService.registreFlux(expedientId);
	}

	/** Verifica ara la integritat de l'auditoria de l'expedient (modal). */
	@RequestMapping(value = "/{expedientId}/registre/integritat", method = RequestMethod.GET)
	public String integritat(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute("verificacio", expedientRegistreService.registreVerificarIntegritat(expedientId));
		return "expedient/registreIntegritat";
	}

	/** Detall dels canvis d'una operació (modal). */
	@RequestMapping(value = "/{expedientId}/registre/{accioId}/canvis", method = RequestMethod.GET)
	public String canvis(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long accioId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute("detall", expedientRegistreService.registreDetallCanvis(expedientId, accioId));
		return "expedient/registreCanvis";
	}

		/** Previsualització d'un retrocés (modal). */
	@RequestMapping(value = "/{expedientId}/registre/{accioId}/retroces", method = RequestMethod.GET)
	public String retrocesPrevisualitzar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long accioId,
			@RequestParam(value = "mode", required = true) RetrocesModeEnumDto mode,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute(
				"previsualitzacio",
				expedientRegistreService.registrePrevisualitzarRetroces(expedientId, accioId, mode));
		return "expedient/registreRetroces";
	}

	/** Tornar el flux a una tasca tramitada sense modificar dades (des de la modal Flux): previsualització. */
	@RequestMapping(value = "/{expedientId}/registre/flux/tasca/{taskId}/retroces", method = RequestMethod.GET)
	public String fluxTornarPrevisualitzar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable String taskId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute(
				"previsualitzacio",
				expedientRegistreService.registrePrevisualitzarTornarFlux(expedientId, taskId));
		return "expedient/registreRetroces";
	}

	@RequestMapping(value = "/{expedientId}/registre/flux/tasca/{taskId}/retroces", method = RequestMethod.POST)
	public String fluxTornarExecutar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable String taskId,
			@RequestParam(value = "forcar", required = false, defaultValue = "false") boolean forcar,
			Model model) {
		try {
			expedientRegistreService.registreTornarFlux(expedientId, taskId, forcar);
			MissatgesHelper.success(request, getMessage(request, "expedient.registre.flux.tornar.correcte"));
			return modalUrlTancar();
		} catch (Exception ex) {
			logger.error("No s'ha pogut tornar el flux (expedientId=" + expedientId + ", taskId=" + taskId + ")", ex);
			MissatgesHelper.error(request, getMessage(request, "error.executar.retroces") + ": " + missatge(ex));
			return fluxTornarPrevisualitzar(request, expedientId, taskId, model);
		}
	}

	/** Punts de retrocés amb nom (modal): llista, tornar-hi, esborrar i crear-ne un amb l'estat actual. */
	@RequestMapping(value = "/{expedientId}/registre/punts", method = RequestMethod.GET)
	public String punts(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		model.addAttribute("punts", expedientRegistreService.registrePuntsFind(expedientId));
		return "expedient/registrePunts";
	}

	@RequestMapping(value = "/{expedientId}/registre/punts", method = RequestMethod.POST)
	public String puntCrear(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@RequestParam(value = "nom", required = false) String nom,
			Model model) {
		try {
			expedientRegistreService.registrePuntCrear(expedientId, nom);
			MissatgesHelper.success(request, getMessage(request, "expedient.registre.punts.creat"));
		} catch (Exception ex) {
			logger.error("No s'ha pogut crear el punt de retrocés (expedientId=" + expedientId + ")", ex);
			MissatgesHelper.error(request, missatge(ex));
		}
		return punts(request, expedientId, model);
	}

	@RequestMapping(value = "/{expedientId}/registre/punts/{puntId}/esborrar", method = RequestMethod.POST)
	public String puntEsborrar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long puntId,
			Model model) {
		try {
			expedientRegistreService.registrePuntEsborrar(expedientId, puntId);
			MissatgesHelper.success(request, getMessage(request, "expedient.registre.punts.esborrat"));
		} catch (Exception ex) {
			logger.error("No s'ha pogut esborrar el punt de retrocés (puntId=" + puntId + ")", ex);
			MissatgesHelper.error(request, missatge(ex));
		}
		return punts(request, expedientId, model);
	}

	/** Tornar a un punt: previsualització del retrocés temporal des de la primera operació posterior. */
	@RequestMapping(value = "/{expedientId}/registre/punts/{puntId}/retroces", method = RequestMethod.GET)
	public String puntRetroces(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long puntId,
			Model model) {
		Long accioId;
		try {
			accioId = expedientRegistreService.registrePuntOperacioRetroces(expedientId, puntId);
		} catch (Exception ex) {
			MissatgesHelper.error(request, missatge(ex));
			return punts(request, expedientId, model);
		}
		return retrocesPrevisualitzar(request, expedientId, accioId, RetrocesModeEnumDto.PUNT, model);
	}

	/** Comparador de l'estat de l'expedient entre dos moments (modal). */
	@RequestMapping(value = "/{expedientId}/registre/comparar", method = RequestMethod.GET)
	public String comparar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@RequestParam(value = "des", required = false) String des,
			@RequestParam(value = "fins", required = false) String fins,
			Model model) {
		model.addAttribute("expedient", expedientService.findAmbIdAmbPermis(expedientId));
		try {
			model.addAttribute("comparacio", expedientRegistreService.registreComparar(expedientId, des, fins));
		} catch (Exception ex) {
			logger.error("No s'ha pogut comparar l'estat de l'expedient (expedientId=" + expedientId + ")", ex);
			MissatgesHelper.error(request, missatge(ex));
			model.addAttribute("comparacio", expedientRegistreService.registreComparar(expedientId, null, null));
		}
		return "expedient/registreComparar";
	}

	/** Executa un retrocés (selectiu o temporal) o refà un retrocés. */
	@RequestMapping(value = "/{expedientId}/registre/{accioId}/retroces", method = RequestMethod.POST)
	public String retrocesExecutar(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@PathVariable Long accioId,
			@RequestParam(value = "mode", required = true) RetrocesModeEnumDto mode,
			@RequestParam(value = "forcar", required = false, defaultValue = "false") boolean forcar,
			Model model) {
		try {
			expedientRegistreService.registreRetrocedir(expedientId, accioId, mode, forcar, versionsDocuments(request));
			MissatgesHelper.success(
					request,
					getMessage(request, mode == RetrocesModeEnumDto.REFER ? "expedient.registre.refer.correcte" : "expedient.registre.correcte"));
			return modalUrlTancar();
		} catch (Exception ex) {
			logger.error("No s'ha pogut executar el retrocés (expedientId=" + expedientId + ", accioId=" + accioId + ", mode=" + mode + ")", ex);
			MissatgesHelper.error(request, getMessage(request, "error.executar.retroces") + ": " + missatge(ex));
			return retrocesPrevisualitzar(request, expedientId, accioId, mode, model);
		}
	}

	/** Versió triada per a cada document de la previsualització (paràmetres {@code document_<id>}). */
	private static java.util.Map<Long, String> versionsDocuments(HttpServletRequest request) {
		java.util.Map<Long, String> versions = new java.util.HashMap<>();
		for (java.util.Map.Entry<String, String[]> parametre : request.getParameterMap().entrySet()) {
			if (parametre.getKey().startsWith("document_") && parametre.getValue().length > 0) {
				try {
					versions.put(Long.valueOf(parametre.getKey().substring("document_".length())), parametre.getValue()[0]);
				} catch (NumberFormatException ex) {
					// Paràmetre que no és d'un document
				}
			}
		}
		return versions;
	}

	private static RegistreFiltreDto filtre(
			String usuari,
			AuditoriaCategoriaEnumDto categoria,
			OrigenOperacioEnumDto origen,
			String resultat,
			Date dataInici,
			Date dataFi) {
		RegistreFiltreDto filtre = new RegistreFiltreDto();
		filtre.setUsuari(usuari);
		filtre.setCategoria(categoria);
		filtre.setOrigen(origen);
		filtre.setResultat(resultat != null && !resultat.isEmpty() ? resultat : null);
		filtre.setDataInici(dataInici);
		filtre.setDataFi(dataFi);
		return filtre;
	}

	private void afegirFilaCsv(
			HttpServletRequest request,
			StringBuilder csv,
			AuditoriaAccioDto log,
			Long operacioId,
			SimpleDateFormat sdf,
			boolean perEstats) {
		String accio = textAccioAuditoria(request, log.getAccioTipus(), perEstats);
		csv.append(log.getId()).append(';')
			.append(operacioId != null ? operacioId : "").append(';')
			.append(log.getData() != null ? sdf.format(log.getData()) : "").append(';')
			.append(csvValor(log.getUsuari())).append(';')
			.append(csvValor(accio)).append(';')
			.append(csvValor(log.getCategoria())).append(';')
			.append(csvValor(log.getOrigen())).append(';')
			.append(csvValor(log.getResultat())).append(';')
			.append(csvValor(log.getDescripcio())).append(';')
			.append(csvValor(log.getAccioParams())).append(';')
			.append(csvValor(log.getResumCanvis())).append(';')
			.append(csvValor(log.getError())).append(';')
			.append(csvValor(log.getRetrocesEstat())).append('\n');
	}

	private static String csvValor(String valor) {
		if (valor == null) {
			return "";
		}
		return "\"" + valor.replace("\"", "\"\"").replace('\n', ' ').replace('\r', ' ') + "\"";
	}

	private static String missatge(Throwable ex) {
		Throwable causa = ex;
		while (causa.getCause() != null && causa.getCause() != causa && !(causa instanceof ValidacioException)) {
			causa = causa.getCause();
		}
		return causa.getMessage() != null ? causa.getMessage() : ex.getClass().getSimpleName();
	}

	/** Vista simplificada per expedients basats en estats. En comptes de veuve el registre per
	 * procesos es mostra una taula amb els canvis d'estat.
	 * Si es demana el registre detallat llavors es comprova que l'usuari tingui permís per veure el registre
	 * o que sigui administrador.
	 *
	 * @param request
	 * @param expedientId
	 * @param detall
	 * @param model
	 * @return
	 */
	@RequestMapping(value = "/{expedientId}/estat", method = RequestMethod.GET)
	public String estat(
			HttpServletRequest request,
			@PathVariable Long expedientId,
			@RequestParam(value = "detall", required = false, defaultValue = "false") Boolean detall,
			@RequestParam(value = "ordre", required = false, defaultValue = "ASC") RegistreVista.Ordre ordre,
			Model model) {
		ExpedientDto expedient = expedientService.findAmbIdAmbPermis(expedientId);
		model.addAttribute(
				"expedient",
				expedient);
		model.addAttribute(
				"detall",
				detall);
		List<AuditoriaAccioDto> logs = expedientRegistreService.registreFindExpedientCanvisEstat(expedient.getId(), detall);
		model.addAttribute("ordre", ordre);
		if (detall) {
			// Totes les files, de la més antiga a la més recent
			if (ordre == RegistreVista.Ordre.DESC) {
				Collections.reverse(logs);
			}
			model.addAttribute("logs", logs);
		} else {
			// Una fila per estada en cada estat (té en compte els retrocessos i els intents fallits), amb el plafó de passes
			model.addAttribute("estades", RegistreVista.ordenarFiles(RegistreVista.perEstats(logs), ordre));
		}
		return "expedientEstat";
	}



	@RequestMapping(value = "scriptForm/{accioId}")
	public String logScript(
			HttpServletRequest request,
			@PathVariable Long accioId,
			ModelMap model) {
		model.addAttribute(
				"log",
				expedientRegistreService.registreFindAccioById(
						accioId));
		return "expedient/logScript";
	}

	private static final Logger logger = LoggerFactory.getLogger(ExpedientRegistreV3Controller.class);

}
