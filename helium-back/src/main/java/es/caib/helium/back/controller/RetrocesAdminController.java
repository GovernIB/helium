package es.caib.helium.back.controller;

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

}
