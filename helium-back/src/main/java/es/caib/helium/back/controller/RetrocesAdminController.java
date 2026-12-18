package es.caib.helium.back.controller;

import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.UsuariActualHelper;
import es.caib.helium.logic.intf.service.TascaProgramadaService;

/**
 * Administració de la informació de retrocés i de l'auditoria: darrera purga, volum i configuració per tipus
 * d'expedient, i purga manual (només administradors de Helium).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/retroces")
public class RetrocesAdminController extends BaseController {

	@Autowired
	private TascaProgramadaService tascaProgramadaService;

	@RequestMapping(method = RequestMethod.GET)
	public String get(HttpServletRequest request, Model model) {
		if (!UsuariActualHelper.isAdministrador()) {
			MissatgesHelper.error(request, getMessage(request, "retroces.admin.error.permis"));
			return "redirect:/";
		}
		model.addAttribute("estat", tascaProgramadaService.retrocesEstat());
		return "retrocesAdmin";
	}

	/** Purga manual: tota la configuració (amb l'arxivat de l'auditoria) o només un tipus d'expedient. */
	@RequestMapping(value = "/purgar", method = RequestMethod.POST)
	public String purgar(
			HttpServletRequest request,
			@RequestParam(value = "expedientTipusId", required = false) Long expedientTipusId) {
		try {
			if (expedientTipusId != null) {
				tascaProgramadaService.purgarRetroces(expedientTipusId, null);
			} else {
				tascaProgramadaService.purgarRetroces();
			}
			MissatgesHelper.success(request, getMessage(request, "retroces.admin.purga.ok"));
		} catch (Exception ex) {
			MissatgesHelper.error(request, getMessage(request, "retroces.admin.purga.error") + ": " + ex.getMessage(), ex);
		}
		return "redirect:/retroces";
	}

	/** Torna a verificar ara totes les cadenes de segells de l'auditoria (amb una durada màxima). */
	@RequestMapping(value = "/verificarTotes", method = RequestMethod.POST)
	public String verificarTotes(HttpServletRequest request) {
		try {
			long[] resultat = tascaProgramadaService.verificarTotesCadenesAuditoria();
			Object[] arguments = {resultat[0], resultat[1]};
			if (resultat[1] > 0) {
				MissatgesHelper.error(request, getMessage(request, "retroces.admin.integritat.verificarTotes.errors", arguments));
			} else {
				MissatgesHelper.success(request, getMessage(request, "retroces.admin.integritat.verificarTotes.ok", arguments));
			}
			if (resultat[2] > 0) {
				MissatgesHelper.warning(request, getMessage(request, "retroces.admin.integritat.verificarTotes.parcial"));
			}
		} catch (Exception ex) {
			MissatgesHelper.error(request, getMessage(request, "retroces.admin.integritat.verificar.error") + ": " + ex.getMessage(), ex);
		}
		return "redirect:/retroces";
	}

	/** Verifica la cadena de manifests de l'auditoria arxivada (i, si es demana, el contingut dels blocs). */
	@RequestMapping(value = "/verificarManifests", method = RequestMethod.POST)
	public String verificarManifests(
			HttpServletRequest request,
			@RequestParam(value = "blocs", required = false, defaultValue = "false") boolean blocs) {
		try {
			java.util.List<String> errors = tascaProgramadaService.verificarManifestsAuditoria(blocs);
			if (errors.isEmpty()) {
				MissatgesHelper.success(request, getMessage(request, "retroces.admin.arxiu.verificar.ok"));
			} else {
				StringBuilder text = new StringBuilder(getMessage(request, "retroces.admin.arxiu.verificar.errors",
						new Object[] {errors.size()}));
				errors.stream().limit(20).forEach(error -> text.append("<br/>").append(org.springframework.web.util.HtmlUtils.htmlEscape(error)));
				MissatgesHelper.error(request, text.toString());
			}
		} catch (Exception ex) {
			MissatgesHelper.error(request, getMessage(request, "retroces.admin.integritat.verificar.error") + ": " + ex.getMessage(), ex);
		}
		return "redirect:/retroces";
	}

	/** Torna a verificar ara una cadena de segells de l'auditoria. */
	@RequestMapping(value = "/verificar", method = RequestMethod.POST)
	public String verificar(
			HttpServletRequest request,
			@RequestParam("cadena") String cadena) {
		try {
			AuditoriaVerificacioDto resultat = tascaProgramadaService.verificarCadenaAuditoria(cadena);
			if (resultat.isOk()) {
				MissatgesHelper.success(request, getMessage(request, "retroces.admin.integritat.verificar.ok", new Object[] {resultat.getFilesVerificades()}));
			} else {
				MissatgesHelper.error(request, getMessage(request, "retroces.admin.integritat.verificar.error") + ": " + String.join(" · ", resultat.getErrors()));
			}
		} catch (Exception ex) {
			MissatgesHelper.error(request, getMessage(request, "retroces.admin.integritat.verificar.error") + ": " + ex.getMessage(), ex);
		}
		return "redirect:/retroces";
	}

}
