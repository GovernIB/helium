package es.caib.helium.back.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import es.caib.helium.commons.config.PropertyConfig;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import es.caib.helium.back.command.ParametresCommand;
import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.commons.dto.ParametreDto;
import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.logic.intf.service.ParametreService;

/**
 * Controlador per a la pàgina de configuració de paràmetres de l'aplicació Helium.
 * De moment aquesta pàgina només es crea per al paràmetre de la redirecció de menús
 * antics cap a la nova interfície v3. Si s'ha d'amplicar es pot pensar en posar
 * els paràmetres a nivell de BBDD o crear un Map<String, Object> de paràmetres.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/configuracio/parametres")
public class ConfiguracioParametresController extends BaseController {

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

	public enum Accions {
		RESTAURAR,
		GUARDAR;
	}

	/** Map per guardar els valors per defecte en el cas de restaurar els valors. */
	private Map<String, String> valorsDefecte = new HashMap<String, String>();

	@RequestMapping(method = RequestMethod.GET)
	public String get(
			HttpServletRequest request,
			@RequestParam(required = false) String pestanya,
			Model model) {
		ParametresCommand parametresCommand = new ParametresCommand();
		parametresCommand.setValors(parametreService.retrocesParametresFind());
		parametresCommand.setPestanya(pestanya);
		List<ParametreDto> parametres = parametreService.findAll();
		for(ParametreDto parametre: parametres) {
			if(parametre.getCodi()!=null && parametre.getCodi().equals(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS)) {
				parametresCommand.setPropagarEsborratExpedients("0".equals(parametre.getValor()) ? false : true);
			}
			if(parametre.getCodi()!=null && parametre.getCodi().equals(ParametreService.APP_CONFIGURACIO_FITXER_MIDA_MAXIM)) {
				parametresCommand.setFitxerMidaMaxim(parametre.getValor());
			}
		}

		omplirModel(model, parametres, parametresCommand, null);
		return "parametres";
	}

	private void omplirModel(
			Model model,
			List<ParametreDto> parametres,
			ParametresCommand parametresCommand,
			Map<String, String> errorsRetroces) {
		model.addAttribute("entorn", GlobalProperties.getInstance().getProperty(
			PropertyConfig.PROP_ENTORN_HELIUM,
			""));
		// Els del retrocés i l'auditoria tenen les seves pestanyes
		model.addAttribute("parametres", parametres.stream()
				.filter(p -> !RetrocesParametreEnumDto.esParametreRetroces(p.getCodi()))
				.collect(Collectors.toList()));
		model.addAttribute("parametresCommand", parametresCommand);
		model.addAttribute("parametresRetroces", RetrocesParametreEnumDto.perGrup(RetrocesParametreEnumDto.Grup.RETROCES, false, retrocesFitxers()));
		model.addAttribute("parametresAuditoria", RetrocesParametreEnumDto.perGrup(RetrocesParametreEnumDto.Grup.AUDITORIA, false, retrocesFitxers()));
		model.addAttribute("errorsRetroces", errorsRetroces);
		model.addAttribute("perfilsRetroces", es.caib.helium.commons.dto.RetrocesPerfilEnumDto.values());
	}

	@RequestMapping(method = RequestMethod.POST)
	public String post (
			HttpServletRequest request,
			@RequestParam(required = false, defaultValue = "GUARDAR") Accions accio,
			ParametresCommand parametresCommand,
			Model model) {
		String messageKey="configuracio.parametres.accio.restaurar.confirmacio";
		// Si la pestanya arriba repetida (camp ocult i paràmetre de la URL), Spring l'ajunta amb comes
		if (parametresCommand.getPestanya() != null && parametresCommand.getPestanya().contains(",")) {
			parametresCommand.setPestanya(parametresCommand.getPestanya().split(",")[0]);
		}
		List<ParametreDto> parametres = parametreService.findAll();
		if (Accions.GUARDAR.equals(accio)) {
			// Retrocés i auditoria: es validen i desen primer; amb errors no es desa res
			Map<String, String> errors = parametreService.retrocesParametresUpdate(parametresCommand.getValors());
			if (!errors.isEmpty()) {
				Map<String, String> missatges = getMissatgesErrorsParametresRetroces(request, errors);
				MissatgesHelper.error(
						request,
						getMessage(request, "retroces.parametre.error.validacio"));
				if (parametresCommand.getPestanya() == null || "general".equals(parametresCommand.getPestanya())) {
					RetrocesParametreEnumDto primer = RetrocesParametreEnumDto.valueOf(errors.keySet().iterator().next());
					parametresCommand.setPestanya(primer.getGrup() == RetrocesParametreEnumDto.Grup.RETROCES ? "retroces" : "auditoria");
				}
				omplirModel(model, parametres, parametresCommand, missatges);
				return "parametres";
			}
			for(ParametreDto parametre: parametres) { //De moment només serà configurable des de l'app Helium el paràmetre Propagar Esborrat expedients(els demés via BBDD només)
				if(parametre.getCodi()!=null && parametre.getCodi().equals(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS)) {
					parametre.setValor(parametresCommand.isPropagarEsborratExpedients() ? "1" : "0");
					parametreService.update(parametre);
					messageKey = "configuracio.parametres.accio.guardar.confirmacio";
//					Guardar els valors en les propietats
//					logger.info("Guardant els valors dels paràmetres: {propagar_esborrat_expedients: "+parametresCommand.isPropagarEsborratExpedients() +"}");
//					GlobalProperties.getInstance().setProperty(parametre.getCodi(), String.valueOf(parametresCommand.isPropagarEsborratExpedients()));
				}
				if(parametre.getCodi()!=null && parametre.getCodi().equals(ParametreService.APP_CONFIGURACIO_FITXER_MIDA_MAXIM)) {
					parametre.setValor(parametresCommand.getFitxerMidaMaxim());
					parametreService.update(parametre);
				}
			}
		} else {
			if(valorsDefecte==null || valorsDefecte.isEmpty()) {
				// Omple amb els valors del fitxer de propietats per defecte
				guardarValorsPerDefecte(parametresCommand);
			}
			// Restaurar els valors
			logger.info("Restaurant els valors per defecte dels paràmetres");
			// Restaura els valors per defecte
			for (String valorDefecte : valorsDefecte.keySet()){
				for(ParametreDto parametre: parametres) {
						//en el cas de la data de darrera sincronització no hi serà al fitxer de properties
						if (valorsDefecte.containsKey(parametre.getCodi()) && !ParametreService.APP_CONFIGURACIO_DATA_SINCRONITZACIO_UO.equals(parametre.getCodi())) {
							if(parametre.getCodi()!=null && parametre.getCodi().equals(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS)) {
								parametre.setValor(valorsDefecte.get(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS).equals("true") ? "1" : "0");
							} else {
								parametre.setValor(valorsDefecte.get(valorDefecte));//en els demés casos no és boolean
							}
							GlobalProperties.getInstance().updateProperty(valorDefecte, valorsDefecte.get(valorDefecte));
							parametreService.update(parametre);
						}
				}
			}
		}
		MissatgesHelper.success(
				request,
				getMessage(
						request,
						messageKey));

		String pestanya = parametresCommand.getPestanya();
		return "redirect:/modal/configuracio/parametres"
				+ (pestanya != null && pestanya.matches("[a-z]+") ? "?pestanya=" + pestanya : "");
	}

	/** Mètode per guardar el valor per defecte de la propietat de propagació d'esborrat d'expedients.*/
	private void guardarValorsPerDefecte(ParametresCommand parametresCommand) {
		// Guarda el valor per defecte del fitxer de propietats
		if (!valorsDefecte.containsKey(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS)) {
			valorsDefecte.put(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS, String.valueOf("true".equalsIgnoreCase(GlobalProperties.getInstance().getProperty(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS))));
			parametresCommand.setPropagarEsborratExpedients(Boolean.valueOf(valorsDefecte.get(GlobalProperties.getInstance().getProperty(ParametreService.APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS))));
		} else if (!valorsDefecte.containsKey(ParametreService.APP_CONFIGURACIO_CODI_ARREL_UO)) {
			valorsDefecte.put(ParametreService.APP_CONFIGURACIO_CODI_ARREL_UO, String.valueOf("true".equalsIgnoreCase(GlobalProperties.getInstance().getProperty(ParametreService.APP_CONFIGURACIO_CODI_ARREL_UO))));
			parametresCommand.setCodi(valorsDefecte.get(GlobalProperties.getInstance().getProperty(ParametreService.APP_CONFIGURACIO_CODI_ARREL_UO)));
		}
	}

	private static final Log logger = LogFactory.getLog(ConfiguracioParametresController.class);
}
