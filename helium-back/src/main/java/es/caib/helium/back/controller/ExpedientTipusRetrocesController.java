package es.caib.helium.back.controller;

import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import es.caib.helium.back.command.RetrocesParametresCommand;
import es.caib.helium.back.helper.AjaxHelper;
import es.caib.helium.back.helper.AjaxHelper.AjaxFormResponse;
import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.NodecoHelper;
import es.caib.helium.back.helper.SessionHelper;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.logic.intf.service.ParametreService;

/**
 * Pipella "Retrocés i auditoria" del tipus d'expedient: paràmetres que sobreescriuen els globals (Administració &gt;
 * Paràmetres aplicació).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/expedientTipus")
public class ExpedientTipusRetrocesController extends BaseExpedientTipusController {

	@Autowired
	private ParametreService parametreService;
	@Autowired
	private org.springframework.core.env.Environment environment;

	/** Si la informació de retrocés va al sistema de fitxers (llavors no es mostren els llindars de captura). */
	private boolean retrocesFitxers() {
		String arrel = environment.getProperty("es.caib.helium.fitxers.arrel");
		return arrel != null && !arrel.isBlank()
				&& Boolean.parseBoolean(environment.getProperty("es.caib.helium.retroces.fitxers", "false").trim());
	}

	@RequestMapping(value = "/{expedientTipusId}/retroces")
	public String retroces(
			HttpServletRequest request,
			@PathVariable Long expedientTipusId,
			Model model) {
		if (!NodecoHelper.isNodeco(request)) {
			return mostrarInformacioExpedientTipusPerPipelles(
					request,
					expedientTipusId,
					model,
					"retroces");
		}
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		if (entornActual != null) {
			ExpedientTipusDto expedientTipus = expedientTipusService.findAmbIdPermisDissenyar(
					entornActual.getId(),
					expedientTipusId);
			model.addAttribute("expedientTipus", expedientTipus);
			RetrocesParametresCommand command = new RetrocesParametresCommand();
			command.setValors(expedientTipusService.retrocesParametresFind(expedientTipusId));
			command.setAmbRetroaccio(expedientTipus.isAmbRetroaccio());
			command.setAmbAuditoria(expedientTipus.isAmbAuditoria());
			model.addAttribute("retrocesParametresCommand", command);
			Map<String, String> globals = parametreService.retrocesParametresFind();
			model.addAttribute("globals", globals);
			String actiu = globals.get(RetrocesParametreEnumDto.ACTIU.name());
			model.addAttribute("retrocesGlobalActiu", Boolean.parseBoolean(actiu != null ? actiu : RetrocesParametreEnumDto.ACTIU.getDefecte()));
			model.addAttribute("perfilsRetroces", es.caib.helium.commons.dto.RetrocesPerfilEnumDto.values());
			model.addAttribute("parametresRetroces", RetrocesParametreEnumDto.perGrup(RetrocesParametreEnumDto.Grup.RETROCES, true, retrocesFitxers()));
			model.addAttribute("parametresAuditoria", RetrocesParametreEnumDto.perGrup(RetrocesParametreEnumDto.Grup.AUDITORIA, true, retrocesFitxers()));
		}
		return "expedientTipusRetroces";
	}

	@RequestMapping(value = "/{expedientTipusId}/retroces", method = RequestMethod.POST)
	@ResponseBody
	public AjaxFormResponse retrocesPost(
			HttpServletRequest request,
			@PathVariable Long expedientTipusId,
			RetrocesParametresCommand command) {
		Map<String, String> errors = expedientTipusService.retrocesParametresUpdate(
				expedientTipusId,
				command.isAmbRetroaccio(),
				command.isAmbAuditoria(),
				command.getValors());
		if (!errors.isEmpty()) {
			BindingResult bindingResult = new BeanPropertyBindingResult(command, "retrocesParametresCommand");
			// La retroacció sense auditoria no és un paràmetre: error al camp del tipus
			if (errors.remove("ambRetroaccio") != null) {
				bindingResult.rejectValue(
						"ambRetroaccio",
						"expedient.tipus.validacio.ambRetroaccio.auditoria",
						getMessage(request, "expedient.tipus.validacio.ambRetroaccio.auditoria"));
			}
			for (Map.Entry<String, String> error : getMissatgesErrorsParametresRetroces(request, errors).entrySet()) {
				bindingResult.rejectValue("valors[" + error.getKey() + "]", "retroces.parametre.error", error.getValue());
			}
			MissatgesHelper.error(
					request,
					getMessage(request, "retroces.parametre.error.validacio"));
			return AjaxHelper.generarAjaxFormErrors(command, bindingResult);
		}
		MissatgesHelper.success(
				request,
				getMessage(request, "expedient.tipus.retroces.guardat"));
		return AjaxHelper.generarAjaxFormOk();
	}

}
