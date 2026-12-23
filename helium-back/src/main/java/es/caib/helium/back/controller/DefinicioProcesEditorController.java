/**
 *
 */
package es.caib.helium.back.controller;

import es.caib.helium.back.helper.*;
import es.caib.helium.commons.config.BaseConfig;
import es.caib.helium.commons.dto.*;
import es.caib.helium.commons.dto.handlers.HandlerDto;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Controlador per a la pipella de l'editor de la definició de procés.
 *
 */
@Controller(value = "definicioProcesEditorControllerV3")
@RequestMapping("/definicioProces")
public class DefinicioProcesEditorController extends BaseDefinicioProcesController {

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/editor")
	public String editor(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			Model model) {
		if (!NodecoHelper.isNodeco(request)) {
			return mostrarInformacioDefinicioProcesPerPipelles(
					request,
					jbmpKey,
					definicioProcesId,
					model,
					"editor");
		}
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		if (entornActual != null) {
			DefinicioProcesDto definicioProces = definicioProcesService.findAmbIdPermisDissenyar(entornActual.getId(),
					definicioProcesId);
			model.addAttribute("definicioProces", definicioProces);
			model.addAttribute("expedientTipusId", definicioProces.getExpedientTipus() != null? definicioProces.getExpedientTipus().getId() : null);
			model.addAttribute("baseUrl", (BaseConfig.BACK_CONTEXT_PREFIX + "/definicioProces/" + definicioProces.getBpmKey() + "/" + definicioProces.getId().toString()));
		}
		model.addAttribute("entornId", entornActual.getId());
		model.addAttribute("returnUrl", request.getHeader("referer"));
		return "definicioProcesEditor";
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/editorXml")
	@ResponseBody
	public String editorXml(
		HttpServletRequest request,
		@PathVariable String jbmpKey,
		@PathVariable Long definicioProcesId) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		if (entornActual != null) {
			return definicioProcesService.getXml(entornActual.getId(), definicioProcesId);
		} else {
			return null;
		}
	}

	/** Retorna la llista de handlers disponibles per al select de classes Java de l'editor. */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/handlers", method = RequestMethod.GET)
	@ResponseBody
	public List<HandlerDto> handlers(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId) {
		List<HandlerDto> handlers = new ArrayList<>();
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		if (entornActual != null) {
			// Handlers predefinits
			try {
				handlers.addAll(dissenyService.getHandlersPredefinits());
			} catch (Exception e) {
				logger.error("Error carregant els handlers predefinits: " + e.getMessage(), e);
			}
			// Handlers propis (pujats com a JAR/class)
			try {
				handlers.addAll(dissenyService.findHandlersBpmOrdenats(definicioProcesId));
				// I els del tipus d'expedient, que en execució també es resolen (HeliumHandlerFactory)
				DefinicioProcesDto definicioProces = definicioProcesService.findAmbIdPermisDissenyar(
						entornActual.getId(), definicioProcesId);
				if (definicioProces.getExpedientTipus() != null) {
					java.util.Set<String> classes = new java.util.HashSet<>();
					handlers.forEach(h -> classes.add(h.getClasse()));
					for (HandlerDto handler : dissenyService.findHandlersRecursos(definicioProces.getExpedientTipus().getId())) {
						if (classes.add(handler.getClasse())) {
							handlers.add(handler);
						}
					}
				}
			} catch (Exception e) {
				logger.error("Error carregant els handlers propis: " + e.getMessage(), e);
			}
		}
		return handlers;
	}

	/**
	 * Retorna els terminis que es poden associar a una tasca d'usuari des de l'editor (pel desplegable
	 * «Termini», que es desa com a {@code <helium:termini codi="..."/>}).
	 *
	 * <p>En execució el codi es resol segons si el tipus d'expedient té informació pròpia
	 * ({@code HeliumApiImpl.termini}): del tipus d'expedient o de la definició de procés. Per això es
	 * retornen els dos conjunts, sense duplicats per codi (guanya el de la definició) i ordenats per codi.</p>
	 */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/list/terminis", method = RequestMethod.GET)
	@ResponseBody
	public List<TerminiDto> terminis(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId) {
		List<TerminiDto> terminis = new ArrayList<>();
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		if (entornActual != null) {
			try {
				terminis.addAll(definicioProcesService.terminiFindAll(definicioProcesId));
			} catch (Exception e) {
				logger.error("Error carregant els terminis de la definició de procés: " + e.getMessage(), e);
			}
			try {
				DefinicioProcesDto definicioProces = definicioProcesService.findById(definicioProcesId);
				if (definicioProces != null && definicioProces.getExpedientTipus() != null) {
					for (TerminiDto termini : terminiService.findAll(definicioProces.getExpedientTipus().getId(), null)) {
						if (terminis.stream().noneMatch(t -> termini.getCodi().equals(t.getCodi()))) {
							terminis.add(termini);
						}
					}
				}
			} catch (Exception e) {
				logger.error("Error carregant els terminis del tipus d'expedient: " + e.getMessage(), e);
			}
		}
		terminis.sort(Comparator.comparing(TerminiDto::getCodi, Comparator.nullsLast(Comparator.naturalOrder())));
		return terminis;
	}

	private static final Log logger = LogFactory.getLog(DefinicioProcesEditorController.class);
}
