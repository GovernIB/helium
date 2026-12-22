package es.caib.helium.back.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.CustomDateEditor;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import es.caib.helium.back.command.AuditoriaFiltreCommand;
import es.caib.helium.back.helper.DatatablesHelper;
import es.caib.helium.back.helper.DatatablesHelper.DatatablesResponse;
import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.SessionHelper;
import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.logic.intf.service.ExpedientRegistreService;

/**
 * Auditoria transversal: qui ha fet què, a quins expedients, quan, des d'on i amb quin resultat, sobre tots els
 * expedients dels tipus que l'usuari administra (o de l'entorn, si l'administra). Inclou l'índex resum dels expedients
 * amb l'auditoria arxivada.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/auditoria")
public class AuditoriaController extends BaseController {

	private static final String SESSION_ATTRIBUTE_FILTRE = "AuditoriaController.session.filtre";
	/** Màxim de files de l'exportació CSV. */
	private static final int MAX_FILES_CSV = 50000;

	@Autowired
	private ExpedientRegistreService expedientRegistreService;

	@RequestMapping(method = RequestMethod.GET)
	public String get(HttpServletRequest request, Model model) {
		EntornDto entorn = SessionHelper.getSessionManager(request).getEntornActual();
		if (entorn == null) {
			return "redirect:/";
		}
		List<ExpedientTipusDto> tipus = expedientRegistreService.auditoriaFindTipusPermesos(entorn.getId());
		if (tipus.isEmpty()) {
			MissatgesHelper.error(request, getMessage(request, "auditoria.error.permis"));
			return "redirect:/";
		}
		model.addAttribute(getFiltreCommand(request));
		model.addAttribute("expedientsTipus", tipus);
		model.addAttribute("categories", AuditoriaCategoriaEnumDto.values());
		model.addAttribute("origens", OrigenOperacioEnumDto.values());
		model.addAttribute("elementsConsulta", AuditoriaConsultaElementEnumDto.values());
		return "auditoria";
	}

	@RequestMapping(method = RequestMethod.POST)
	public String post(
			HttpServletRequest request,
			AuditoriaFiltreCommand filtreCommand,
			@RequestParam(value = "accio", required = false) String accio) {
		if ("netejar".equals(accio)) {
			SessionHelper.removeAttribute(request, SESSION_ATTRIBUTE_FILTRE);
		} else {
			SessionHelper.setAttribute(request, SESSION_ATTRIBUTE_FILTRE, filtreCommand);
		}
		return "redirect:auditoria";
	}

	@RequestMapping(value = "/datatable", method = RequestMethod.GET)
	@ResponseBody
	public DatatablesResponse datatable(HttpServletRequest request) {
		PaginacioParamsDto paginacioParams = DatatablesHelper.getPaginacioDtoFromRequest(request);
		PaginaDto<AuditoriaAccioDto> pagina = expedientRegistreService.auditoriaFind(
				entornId(request),
				getFiltreCommand(request).toDto(),
				paginacioParams);
		if (pagina.getContingut() != null) {
			for (AuditoriaAccioDto fila : pagina.getContingut()) {
				fila.setAccioText(textAccioAuditoria(request, fila.getAccioTipus(), fila.isExpedientPerEstats()));
			}
		}
		return DatatablesHelper.getDatatableResponse(request, null, pagina);
	}

	@RequestMapping(value = "/resum/datatable", method = RequestMethod.GET)
	@ResponseBody
	public DatatablesResponse resumDatatable(HttpServletRequest request) {
		PaginacioParamsDto paginacioParams = DatatablesHelper.getPaginacioDtoFromRequest(request);
		return DatatablesHelper.getDatatableResponse(
				request,
				null,
				expedientRegistreService.auditoriaResumFind(
						entornId(request),
						getFiltreCommand(request).toDto(),
						paginacioParams));
	}

	/** Registre de consultes (tipus amb el paràmetre AUDITORIA_CONSULTES), amb el filtre d'usuari, número i dates. */
	@RequestMapping(value = "/consultes/datatable", method = RequestMethod.GET)
	@ResponseBody
	public DatatablesResponse consultesDatatable(HttpServletRequest request) {
		PaginacioParamsDto paginacioParams = DatatablesHelper.getPaginacioDtoFromRequest(request);
		return DatatablesHelper.getDatatableResponse(
				request,
				null,
				expedientRegistreService.auditoriaConsultesFind(
						entornId(request),
						getFiltreCommand(request).toDto(),
						paginacioParams));
	}

	/** Detall arxivat d'una fila "Resum del dia" del registre de consultes (modal). */
	@RequestMapping(value = "/consultes/{consultaId}/detall", method = RequestMethod.GET)
	public String consultesDetall(
			HttpServletRequest request,
			@org.springframework.web.bind.annotation.PathVariable Long consultaId,
			org.springframework.ui.Model model) {
		try {
			model.addAttribute("detall", expedientRegistreService.auditoriaConsultesArxivades(entornId(request), consultaId));
		} catch (Exception ex) {
			model.addAttribute("error", ex.getMessage());
		}
		return "expedient/registreConsultesDetall";
	}

	/** Exporta a CSV les files del filtre actual (com a màxim {@value #MAX_FILES_CSV}). */
	@RequestMapping(value = "/csv", method = RequestMethod.GET)
	public void csv(HttpServletRequest request, HttpServletResponse response) throws IOException {
		PaginacioParamsDto totes = new PaginacioParamsDto();
		totes.setPaginaNum(0);
		totes.setPaginaTamany(0);
		PaginaDto<AuditoriaAccioDto> pagina = expedientRegistreService.auditoriaFind(
				entornId(request),
				getFiltreCommand(request).toDto(),
				totes);
		List<AuditoriaAccioDto> files = pagina.getContingut() != null ? pagina.getContingut() : new ArrayList<AuditoriaAccioDto>();
		SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
		StringBuilder csv = new StringBuilder();
		csv.append("id;operacio;data;usuari;tipus;expedient;accio;descripcio;categoria;origen;execucioMassiva;resultat;error;canvis\n");
		int n = 0;
		for (AuditoriaAccioDto fila : files) {
			if (n++ >= MAX_FILES_CSV) {
				break;
			}
			csv.append(fila.getId()).append(';')
				.append(fila.getOperacioPareId() != null ? fila.getOperacioPareId() : "").append(';')
				.append(fila.getData() != null ? sdf.format(fila.getData()) : "").append(';')
				.append(valor(fila.getUsuari())).append(';')
				.append(valor(fila.getExpedientTipusNom())).append(';')
				.append(valor(fila.getExpedientNumero())).append(';')
				.append(valor(textAccioAuditoria(request, fila.getAccioTipus(), fila.isExpedientPerEstats()))).append(';')
				.append(valor(fila.getDescripcio())).append(';')
				.append(valor(fila.getCategoria())).append(';')
				.append(valor(fila.getOrigen())).append(';')
				.append(fila.getExecucioMassivaId() != null ? fila.getExecucioMassivaId() : "").append(';')
				.append(valor(fila.getResultat())).append(';')
				.append(valor(fila.getError())).append(';')
				.append(valor(fila.getResumCanvis())).append('\n');
		}
		writeFileToResponse(
				"auditoria_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".csv",
				("﻿" + csv).getBytes(StandardCharsets.UTF_8),
				response);
	}

	@InitBinder
	public void initBinder(WebDataBinder binder) {
		binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
		SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy");
		dateFormat.setLenient(false);
		binder.registerCustomEditor(Date.class, new CustomDateEditor(dateFormat, true));
	}

	private AuditoriaFiltreCommand getFiltreCommand(HttpServletRequest request) {
		AuditoriaFiltreCommand filtreCommand = (AuditoriaFiltreCommand) SessionHelper.getAttribute(request, SESSION_ATTRIBUTE_FILTRE);
		if (filtreCommand == null) {
			filtreCommand = new AuditoriaFiltreCommand();
			SessionHelper.setAttribute(request, SESSION_ATTRIBUTE_FILTRE, filtreCommand);
		}
		return filtreCommand;
	}

	private static Long entornId(HttpServletRequest request) {
		return SessionHelper.getSessionManager(request).getEntornActual().getId();
	}

	private static String valor(String valor) {
		if (valor == null) {
			return "";
		}
		return "\"" + valor.replace("\"", "\"\"").replace('\n', ' ').replace('\r', ' ') + "\"";
	}

}
