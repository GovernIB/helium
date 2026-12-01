package es.caib.helium.back.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import es.caib.helium.back.helper.*;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.View;

import es.caib.helium.back.command.DefinicioProcesDesplegarCommand;
import es.caib.helium.back.command.DefinicioProcesDesplegarCommand.ACCIO_PROCES;
import es.caib.helium.back.command.DefinicioProcesDesplegarCommand.Desplegament;
import es.caib.helium.back.command.DefinicioProcesExportarCommand;
import es.caib.helium.back.command.DefinicioProcesExportarCommand.Exportacio;
import es.caib.helium.back.command.DefinicioProcesExportarCommand.Importacio;
import es.caib.helium.back.command.DefinicioProcesExportarCommand.Upload;
import es.caib.helium.back.command.DefinicioProcesUpdateCommand;
import es.caib.helium.back.command.DefinicioProcesUpdateCommand.Modificacio;
import es.caib.helium.back.helper.DatatablesHelper.DatatablesResponse;
import es.caib.helium.back.mvc.ArxiuView;
import es.caib.helium.commons.dto.CodiNom;
import es.caib.helium.commons.dto.ConsultaDto;
import es.caib.helium.commons.dto.DefinicioProcesDto;
import es.caib.helium.commons.dto.DefinicioProcesExpedientDto;
import es.caib.helium.commons.dto.DefinicioProcesExpedientDto.IdAmbEtiqueta;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.ExecucioMassivaDto;
import es.caib.helium.commons.dto.ExecucioMassivaDto.ExecucioMassivaTipusDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.ParellaCodiValorDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacio;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacioCommandDto;
import es.caib.helium.logic.intf.service.ExecucioMassivaService;
import es.caib.helium.logic.intf.service.ExpedientService;
import es.caib.helium.logic.intf.service.ExpedientTipusService;

/**
 * Controlador per al manteniment de les definicions de procés. Controla les pipelles del
 * detall i dels recursos. La pipella de tasques la serveix el controlador {@link DefinicioProcesTascaController}
 *
 */
@Controller(value = "definicioProcesControllerV3")
@RequestMapping("/definicioProces")
public class DefinicioProcesController extends BaseDefinicioProcesController {

	@Autowired
	private ExpedientTipusService expedientTipusService;
	@Autowired
	private ExpedientService expedientService;
	@Autowired
	private ExecucioMassivaService execucioMassivaService;

	/** Accés al llistat de definicions de procés de l'entorn des del menú de disseny. */
	@RequestMapping(method = RequestMethod.GET)
	public String llistat(
			HttpServletRequest request,
			Model model) {
		if (SessionHelper.getSessionManager(request).getPotDissenyarEntorn()) {
			return "definicioProcesLlistat";
		} else {
			return "redirect:";
		}
	}

	@RequestMapping(value="/datatable", method = RequestMethod.GET)
	@ResponseBody
	DatatablesResponse datatable(
			HttpServletRequest request,
			Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		PaginacioParamsDto paginacioParams = DatatablesHelper.getPaginacioDtoFromRequest(request);
		return DatatablesHelper.getDatatableResponse(
				request,
				null,
				definicioProcesService.findPerDatatable(
						entornActual.getId(),
						null, // expedientTipusId
						true, // incloure globals
						false, // totes les globals
						paginacioParams.getFiltre(),
						paginacioParams));
	}

	/** Accés al llistat de definicions de procés de l'entorn des del menú de disseny. */
	@RequestMapping(value = "/new", method = RequestMethod.GET)
	public String novaDefinicioProcess(HttpServletRequest request, Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		model.addAttribute("entornId", entornActual.getId());
		model.addAttribute("returnUrl", request.getHeader("referer"));
		return "definicioProcesEditor";
	}

	/** Mètode per esborrar una versió específica des del disseny de la definició de procés. */
	@RequestMapping(value = "/{bpmKey}/{definicioProcesId}/delete", method = RequestMethod.GET)
	public String delete(
			HttpServletRequest request,
			@PathVariable String bpmKey,
			@PathVariable Long definicioProcesId,
			Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		Long definicioProcesAnteriorId = null;
		try {
			DefinicioProcesDto definicioProces = definicioProcesService.findAmbIdPermisDissenyar(entornActual.getId(), definicioProcesId);
			if (definicioProces == null)
				throw new NoTrobatException(DefinicioProcesDto.class, definicioProcesId);

			Long expedientTipusId = definicioProces.getExpedientTipus() != null ? definicioProces.getExpedientTipus().getId() : null;

			this.deleteDefinicioProces(entornActual.getId(), request, definicioProces);

			// Cerca la darrera definició de procés per codi bpm i expedient Tipus
			definicioProces = definicioProcesService.findByEntornTipusIdAndBpmKey(
					entornActual.getId(),
					expedientTipusId,
					bpmKey);

			// Si no es troba la definició de procés anterior torna al llistat
			if (definicioProces == null) {
				return "redirect:/definicioProces";
			}
			definicioProcesAnteriorId = definicioProces.getId();
		} catch (Exception e) {
			logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage(), e);
			MissatgesHelper.error(request, getMessage(request, "definicio.proces.delete.error", new Object[] {e.getLocalizedMessage()}), e);
		}
		// Retorna a la pàgina de pipelles
		return "redirect:/definicioProces/"+bpmKey + (definicioProcesAnteriorId != null ? "/" + definicioProcesAnteriorId : "");
	}

	/** Mètode privat compartit per esborrar una definició de procés.
	 * @throws Exception
	 */
	private boolean deleteDefinicioProces(
			Long entornId,
			HttpServletRequest request,
			DefinicioProcesDto definicioProces) throws Exception {

		// Comprova si hi ha consultes amb variables que apuntaven a la versió recentment esborrada i en cas afirmatiu avisa
		if (definicioProces.getExpedientTipus() != null && definicioProces.getExpedientTipus().getConsultes() != null) {
			List<ConsultaDto> consultes = expedientTipusService.consultaFindRelacionadesAmbDefinicioProces(
					entornId,
					definicioProces.getExpedientTipus().getId(),
					definicioProces.getBpmKey(),
					definicioProces.getVersio());
			Set<Long> consultesAvisades = new HashSet<Long>();
			for(ConsultaDto consulta : consultes )
				if (!consultesAvisades.contains(consulta.getId())) {
					consultesAvisades.add(consulta.getId());
					MissatgesHelper.warning(
							request,
							getMessage(request, "definicio.proces.delete.avis.consultes",
									new Object[] {consulta.getCodi(), consulta.getNom()}));
				}
		}

		// Esborra la definició de procés
		boolean success = false;
		long processosCount = expedientService.countAmbDefinicioProcesId(definicioProces.getId());
		if (processosCount == 0)
		{
			// Invoca al servei per despublicar la definició de procés
			definicioProcesService.delete(
					entornId,
					definicioProces.getId());
			MissatgesHelper.success(request, getMessage(request, "definicio.proces.delete.success",
					new Object[] {
							definicioProces.getBpmKey(),
							definicioProces.getVersio()}));
			success = true;
		} else {
			MissatgesHelper.error(request, getMessage(request, "definicio.proces.delete.error.processos",
						new Object[] {
								definicioProces.getBpmKey(),
								definicioProces.getVersio(),
								processosCount}));
		}
		return success;
	}

	/** Antigament mostrava la darrera versió de la definició de procés de l'entonr però s'ha d'expecificar una versió o tipus d'expedient. */
	@RequestMapping(value = "/{jbmpKey}", method = RequestMethod.GET)
	public String pipelles(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			Model model) {
		MissatgesHelper.warning(
				request,
				getMessage(
						request,
						"definicio.proces.pipelles.no.identificador"));
		return "redirect:/definicioProces";
	}

	/** Vista de les pipelles per a la definició de procés mostrant una específica. */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}", method = RequestMethod.GET)
	public String pipellesDefinicioProces(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			Model model) {
		return mostrarInformacioDefinicioProcesPerPipelles(
				request,
				jbmpKey,
				definicioProcesId,
				model,
				"detall");
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/update", method = RequestMethod.GET)
	public String modificar(
			HttpServletRequest request,
			@PathVariable Long definicioProcesId,
			Model model) {

		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto dto = definicioProcesService.findAmbIdPermisDissenyar(
				entornActual.getId(),
				definicioProcesId);
		DefinicioProcesUpdateCommand command = new DefinicioProcesUpdateCommand();
		command.setId(definicioProcesId);
		command.setEtiqueta(dto.getEtiqueta());
		command.setBpmKey(dto.getBpmKey());
		command.setHasStartTask(dto.isHasStartTask());
		command.setVersio(dto.getVersio());
		model.addAttribute("definicioProcesUpdateCommand", command);
		return "definicioProcesUpdateForm";
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/update", method = RequestMethod.POST)
	public String modificarPost(
			HttpServletRequest request,
			@PathVariable Long definicioProcesId,
			@Validated(Modificacio.class) DefinicioProcesUpdateCommand command,
			BindingResult bindingResult,
			Model model) {
    	DefinicioProcesDto dto = null;
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
        if (bindingResult.hasErrors()) {
    		dto = definicioProcesService.findAmbIdPermisDissenyar(
    				entornActual.getId(),
    				definicioProcesId);
    		command.setId(definicioProcesId);
    		command.setBpmKey(dto.getBpmKey());
    		command.setVersio(dto.getVersio());
    		model.addAttribute("definicioProcesUpdateCommand", command);
        	return "definicioProcesUpdateForm";
        } else {
        	try {
        		dto = definicioProcesService.findAmbIdPermisDissenyar(
        				entornActual.getId(),
        				definicioProcesId);
        		definicioProcesService.update(
            			entornActual.getId(),
        				definicioProcesId,
        				command.getEtiqueta(),
        				command.isHasStartTask());
    			return getModalControllerReturnValueSuccess(
    					request,
    					"redirect:/definicioProces",
    					"definicio.procees.controller.modificat");
        	} catch(Exception e) {
        		if (dto != null) {
            		command.setId(definicioProcesId);
            		command.setBpmKey(dto.getBpmKey());
            		command.setVersio(dto.getVersio());
        		}
        		model.addAttribute("definicioProcesUpdateCommand", command);
        		MissatgesHelper.error(request, getMessage(request, "definicio.procees.controller.modificat.error", new Object[] {e.getMessage()}));
            	return "definicioProcesUpdateForm";
        	}
        }
	}


	/** Pipella del detall. */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/detall")
	public String detall(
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
					"detall");
		}
		model.addAttribute("bpmKey", jbmpKey);
		model.addAttribute("definicioProcesId", definicioProcesId);
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = null;
		if (entornActual != null) {
			definicioProces = definicioProcesService.findById(definicioProcesId);
			// Tipus d'expedient amb els permisos, per al plafó d'eines
			if (definicioProces != null && definicioProces.getExpedientTipus() != null)
				definicioProces.setExpedientTipus(
						expedientTipusService.findAmbIdPermisDissenyarDelegat(
								entornActual.getId(),
								definicioProces.getExpedientTipus().getId()));
			model.addAttribute("definicioProces", definicioProces);
			if (definicioProces != null) {
				model.addAttribute("subDefinicionsProces",
						definicioProcesService.findSubDefinicionsProces(definicioProcesId));
			}
		}
		return "definicioProcesDetall";
	}

	/** Pipella dels recursos. */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs")
	public String recurs(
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
					"recurs");
		}
		model.addAttribute("bpmKey", jbmpKey);
		model.addAttribute("definicioProcesId", definicioProcesId);
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = null;
		if (entornActual != null) {
			definicioProces = definicioProcesService.findById(definicioProcesId);
			model.addAttribute("definicioProces", definicioProces);
			if (definicioProces != null) {
				// Llistat de recursos
				Set<String> recursos = dissenyService.getRecursosNom(definicioProcesId);
				model.addAttribute("recursos", recursos);
				// Noms dels recursos emmagatzemats a la taula de recursos (els únics esborrables)
				model.addAttribute("recursosEsborrables", dissenyService.getRecursosPropisNom(definicioProcesId));
			}
		}
		return "definicioProcesRecurs";
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs/delete", method = RequestMethod.GET)
	@ResponseBody
	public boolean recursDelete(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			@RequestParam String nom,
			Model model) {

		try {
			dissenyService.recursDelete(definicioProcesId, nom);

			MissatgesHelper.success(
					request,
					getMessage(
							request,
							"definico.proces.recurs.esborrar.correcte"));
			return true;
		} catch(Exception e) {
			MissatgesHelper.error(
					request,
					getMessage(
							request,
							"definico.proces.recurs.esborrar.error"),
					e);
			logger.error("S'ha produit un error al intentar eliminar el recurs amb nom '" + nom + "' de la definició de procés amb id '" + definicioProcesId, e);
			return false;
		}
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs/new", method = RequestMethod.GET)
	public String recursNew(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = definicioProcesService.findById(definicioProcesId);
		DefinicioProcesDesplegarCommand command = new DefinicioProcesDesplegarCommand();
		command.setDefinicioProcesId(definicioProcesId);
		command.setEntornId(entornActual.getId());
		command.setAccio(ACCIO_PROCES.PROCES_DESPLEGAR);
		model.addAttribute("bpmKey", jbmpKey);
		model.addAttribute("definicioProces", definicioProces);
		model.addAttribute("command", command);
		return "definicioProcesRecursForm";
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs/new", method = RequestMethod.POST)
	public String recursNewPost(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			@ModelAttribute("command") @Validated(Desplegament.class) DefinicioProcesDesplegarCommand command,
			BindingResult bindingResult,
			Model model) throws IOException {
		command.setDefinicioProcesId(definicioProcesId);
		boolean error = false;
		if (bindingResult.hasErrors()) {
			error = true;
		} else {
			try {
				List<String> recursos = dissenyService.recursDesplegar(
						definicioProcesId,
						command.getFile().getOriginalFilename(),
						command.getFile().getBytes());
				MissatgesHelper.success(
						request,
						getMessage(
								request,
								"definico.proces.recurs.desplegar.form.success",
								new Object[] {recursos.size(), recursos}));
			} catch (Exception e) {
				logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage(), e);
				MissatgesHelper.error(
						request,
						getMessage(
								request,
								"definicio.proces.actualitzar.excepcio",
								new Object[] {e.getMessage()}),
						e);
				error = true;
			}
		}
		if (error) {
			model.addAttribute("bpmKey", jbmpKey);
			model.addAttribute("definicioProces", definicioProcesService.findById(definicioProcesId));
			return "definicioProcesRecursForm";
		} else {
			return modalUrlTancar(false);
		}
	}

	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs/descarregar")
	public View recursDescarregar(
			HttpServletRequest request,
			HttpServletResponse response,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			@RequestParam String nom,
			Model model) throws IOException {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = null;
		if (entornActual != null) {
			definicioProces = definicioProcesService.findById(definicioProcesId);
			if (definicioProces != null) {
				model.addAttribute(ArxiuView.MODEL_ATTRIBUTE_FILENAME,nom);
				model.addAttribute(
						ArxiuView.MODEL_ATTRIBUTE_DATA,
						dissenyService.getRecursContingut(
								definicioProcesId,
								nom));
			}
		}
		return arxiuView;
	}

	/** Mètode per crear un .zip i descarregar el .par per una versió de la definició de procés.
	 *
	 * @param request
	 * @param jbmpKey
	 * @param definicioProcesId
	 * @param model
	 * @return
	 */
	@RequestMapping(value = "/{jbmpKey}/{definicioProcesId}/recurs/par")
	public View recursDescarregarPar(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = null;
		if (entornActual != null) {
			definicioProces = definicioProcesService.findById(definicioProcesId);
			if (definicioProces != null) {
				model.addAttribute(ArxiuView.MODEL_ATTRIBUTE_FILENAME, definicioProces.getBpmKey() + "_v." + definicioProces.getVersio() + ".par");
				model.addAttribute(
						ArxiuView.MODEL_ATTRIBUTE_DATA,
						dissenyService.getParContingut(definicioProcesId));
			}
		}
		return arxiuView;
	}

	/** Modal per exportar la informació del tipus d'expedient. */
	@RequestMapping(value = "/{jbmpKey}/exportar", method = RequestMethod.GET)
	public String exportar(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@RequestParam(required = false) Long definicioProcesId,
			Model model) {

		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = null;
		if (definicioProcesId == null) {
			MissatgesHelper.warning(
					request,
					getMessage(
							request,
							"definicio.proces.pipelles.no.identificador"));
			return "redirect:/definicioProces";

		}
		definicioProces = definicioProcesService.findById(definicioProcesId);
		DefinicioProcesExportarCommand command = new DefinicioProcesExportarCommand();
		command.setId(definicioProcesId);
		model.addAttribute("inici", true); // per marcar tots els checboxs inicialment
		model.addAttribute("command", command);

		this.omplirModelFormulariExportacio(
				entornActual.getId(),
				definicioProcesId,
				model,
				definicioProces);

		return "definicioProcesExportarForm";
	}

	/** Crida Ajax per recarregar les opcions d'exportació quan canvia la versió de la definició de procés
	 * escollida. */
	@RequestMapping(value = "/{jbmpKey}/exportar/{definicioProcesId}/opcions", method = RequestMethod.GET)
	public String exportarOpcions(
			HttpServletRequest request,
			@PathVariable String jbmpKey,
			@PathVariable Long definicioProcesId,
			Model model) {

		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto definicioProces = definicioProcesService.findById(definicioProcesId);
		DefinicioProcesExportarCommand command = new DefinicioProcesExportarCommand();
		command.setId(definicioProcesId);
		model.addAttribute("inici", true); // per marcar tots els checboxs inicialment
		model.addAttribute("command", command);

		this.omplirModelFormulariExportacio(
				entornActual.getId(),
				definicioProcesId,
				model,
				definicioProces);

		return "definicioProcesExportarOpcions";
	}

	@RequestMapping(value = "/{bpmKey}/exportar", method = RequestMethod.POST)
	public String exportarPost(
			HttpServletRequest request,
			@PathVariable String bpmKey,
			@ModelAttribute("command")
			@Validated(Exportacio.class) DefinicioProcesExportarCommand command,
			BindingResult bindingResult,
			Model model) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesDto dto = definicioProcesService.findById(command.getId());
		if (bindingResult.hasErrors()) {
			model.addAttribute("command", command);
			this.omplirModelFormulariExportacio(
					entornActual.getId(),
					command.getId(),
					model,
					dto);
			return "definicioProcesExportarForm";
        } else {
        	try {
        		model.addAttribute("filename", dto.getBpmKey() +"_v" + dto.getVersio() + ".exp");
        		DefinicioProcesExportacio definicioProcesExportacio =
        				definicioProcesService.exportar(
        						entornActual.getId(),
        						command.getId(),
        						ConversioTipus.convertir(
        								command,
        								DefinicioProcesExportacioCommandDto.class));
        		model.addAttribute("data", definicioProcesExportacio);
        		return "serialitzarView";
        	} catch(Exception e) {
        		model.addAttribute("command", command);
        		this.omplirModelFormulariExportacio(
    					entornActual.getId(),
    					command.getId(),
    					model,
    					dto);
        		MissatgesHelper.error(
    					request,
    					"Error exportant : " + e.getMessage(),
    					e);
        		return "definicioProcesExportarForm";
        	}
        }
	}

	private void omplirModelFormulariExportacio(
			Long entornId,
			Long definicioProcesId,
			Model model,
			DefinicioProcesDto definicioProces) {

		model.addAttribute("definicioProces", definicioProces);
		// Select de les versions
		if (definicioProces != null) {
			DefinicioProcesExpedientDto d = dissenyService.getDefinicioProcesByEntorIdAndProcesId(
					entornId,
					definicioProces.getId());
			List<ParellaCodiValorDto> versions = new ArrayList<ParellaCodiValorDto>();
			for (IdAmbEtiqueta i : d.getListIdAmbEtiqueta()) {
				versions.add(new ParellaCodiValorDto(i.getId().toString(), i.getEtiqueta()));
			}
			model.addAttribute("versions", versions);
		}
		model.addAttribute("tasques", definicioProcesService.tascaFindAll(definicioProcesId));
		model.addAttribute("variables", campService.findAllOrdenatsPerCodi(null, definicioProcesId));
		model.addAttribute("documents", documentService.findAll(null, definicioProcesId));
		model.addAttribute("terminis", definicioProcesService.terminiFindAll(definicioProcesId));
		model.addAttribute("agrupacions", campService.agrupacioFindAll(null, definicioProcesId, false));
		model.addAttribute("accions", accioService.findAll(null, definicioProcesId));
	}


	/** Modal per importar la informació de la definició de procés des d'un arxiu d'exportació.
	 * Si el paràmetre definicioProcesId està informat llavors el que s'està realitzant és una importació
	 * de les dades d'un fitxer exportat sobre una definició de procés existent.
	 * Si definicioProcesId és null i el paràmetre expedientTipusId està informat llavors el que s'està realitzant
	 * és un desplegament dins del tipus d'expedient.
	 * Si expedientTipusId i definicioProcesId són nuls llavors el que s'està fent és un desplegament dins l'entorn actual. */
	@RequestMapping(value = "/importar", method = RequestMethod.GET)
	public String importar(
			HttpServletRequest request,
			@RequestParam(required = false) Long expedientTipusId,
			@RequestParam(required = false) Long definicioProcesId,
			Model model) {

		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		DefinicioProcesExportarCommand command = new DefinicioProcesExportarCommand();
		model.addAttribute("command", command);
		if (entornActual != null) {
			model.addAttribute("entorn", entornActual);
			command.setEntornId(entornActual.getId());
			if (expedientTipusId != null) {
				ExpedientTipusDto expedientTipus = expedientTipusService.findAmbIdPermisDissenyar(
							entornActual.getId(),
							expedientTipusId);
				model.addAttribute("expedientTipus", expedientTipus);
				command.setExpedientTipusId(expedientTipusId);
			}
			if (definicioProcesId != null) {
				DefinicioProcesDto definicioProces = definicioProcesService.findById(definicioProcesId);
				if (definicioProces != null
						&& definicioProces.getEntorn().getId().equals(entornActual.getId())){
					model.addAttribute("definicioProces", definicioProces);
					command.setId(definicioProcesId);
				}
			}
		}
		return "definicioProcesImportarForm";
	}

	/** Carrega el formulari per ajax i mostra les opcions per importar les dades del fitxer importat. */
	@RequestMapping(value = "/importar/upload", method = RequestMethod.POST)
	public String importarUploadPost(
			HttpServletRequest request,
			@Validated(Upload.class)
			@ModelAttribute("command")
			DefinicioProcesExportarCommand command,
			BindingResult bindingResult,
			Model model) {

		// Processament del fitxer fet en el validador ExpedientTipusUploadValidator
		DefinicioProcesExportacio exportacio = command.getExportacio();
		if (bindingResult.hasErrors()) {
			// es limitarà a mostrar els errors de validació
		}
		model.addAttribute("inici", true); // per marcar tots els checboxs inicialment
		model.addAttribute("command", command);
		command.setVersio(exportacio != null ? exportacio.getDefinicioProcesDto().getVersio() : null);
	 	EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		this.omplirModelFormulariImportacio(entornActual.getId(), command.getId(), exportacio, model);

		return "definicioProcesImportarOpcions";
	}

	/** Acció d'enviament del fitxer i les opcions sobre les dades de la definició de procés.
	 * La validació es fa en el <i>DefinicioProcesImportarValidator</i>.
	 * @param request
	 * @param command
	 * @param bindingResult
	 * @param model
	 * @see es.caib.helium.back.validator.DefinicioProcesImportarValidator
	 * @return
	 * @throws IOException
	 */
	@RequestMapping(value = "/importar", method = RequestMethod.POST)
	public String importarPost(
			HttpServletRequest request,
			@Validated(Importacio.class)
			@ModelAttribute("command")
			DefinicioProcesExportarCommand command,
			BindingResult bindingResult,
			Model model) throws IOException {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();

		// Processament del fitxer fet en el validador ExpedientTipusImportarValidator
		DefinicioProcesExportacio importacio = command.getExportacio();

		if (bindingResult.hasErrors()) {
    		model.addAttribute("command", command);
    		this.omplirModelFormulariImportacio(entornActual.getId(), command.getId(), importacio, model);
        	return "definicioProcesImportarOpcions";
        } else {
        	DefinicioProcesDto definicioProces = definicioProcesService.importar(
        			entornActual.getId(),
        			command.getExpedientTipusId(),
        			command.getId(),
        			ConversioTipus.convertir(
							command,
							DefinicioProcesExportacioCommandDto.class),
        			importacio);

    		MissatgesHelper.success(
					request,
					getMessage(
							request,
							"definicio.proces.importar.form.success"));
    		// Indica que la importació ha finalitzat per no haver de processar més codi
    		model.addAttribute("importacioFinalitzada", true);
        	if (command.getId() != null)
	    		return modalUrlTancar();
        	else {
        		// retorna la redirecció
        		model.addAttribute("redireccioUrl",  request.getContextPath() + "/definicioProces/" + definicioProces.getBpmKey());
            	return "definicioProcesImportarOpcions";
        	}
        }
	}

	private void omplirModelFormulariImportacio(
			Long entornId,
			Long definicioProcesId,
			DefinicioProcesExportacio exportacio,
			Model model) {
		DefinicioProcesDto dto = null;
		if (definicioProcesId != null) {
			dto = definicioProcesService.findById(definicioProcesId);
			model.addAttribute("definicioProces", dto);
			// avisa si el codi de la exportació és diferent del codi al qual s'importa
			if (exportacio != null
					&& dto != null
					&& ! dto.getBpmKey().equals(exportacio.getDefinicioProcesDto().getBpmKey())) {
				model.addAttribute("exportacio", exportacio);
				model.addAttribute("avisImportacioDefinicioProcesDiferent", true);
			}
	 	}
		// Per indicar a la pàgina si s'ha pogut fer una importació del fitxer.
		model.addAttribute("fitxerImportat", exportacio != null);
		if (exportacio != null) {
			model.addAttribute("tasques", exportacio.getTasques());
			model.addAttribute("variables", exportacio.getCamps());
			model.addAttribute("documents", exportacio.getDocuments());
			model.addAttribute("terminis", exportacio.getTerminis());
			model.addAttribute("agrupacions", exportacio.getAgrupacions());
			model.addAttribute("accions", exportacio.getAccions());
		}
	}

	/** Modal per desplegar una definició de procés des d'un arxiu d'exportació .par de BPM.
	 * Si el paràmetre definicioProcesId està informat llavors el que s'està realitzant és un desplegament
	 * sobre una definició de procés existent i es permetrà sobre escriure els handlers.
	 * Si definicioProcesId és null i el paràmetre expedientTipusId està informat llavors el que s'està realitzant
	 * és un desplegament dins del tipus d'expedient.
	 * Si expedientTipusId i definicioProcesId són nuls llavors el que s'està fent és un desplegament dins l'entorn actual. */
	@RequestMapping(value = "/desplegar", method = RequestMethod.GET)
	public String desplegar(
			HttpServletRequest request,
			@RequestParam(required = false) Long expedientTipusId,
			@RequestParam(required = false) Long definicioProcesId,
			Model model) {

		DefinicioProcesDesplegarCommand command = new DefinicioProcesDesplegarCommand();
		command.setAccio(ACCIO_PROCES.PROCES_DESPLEGAR);
		command.setExpedientTipusId(expedientTipusId);
		command.setId(definicioProcesId);
		this.omplirModelFormulariDesplegament(command, model, request);
		return "definicioProcesDesplegarForm";
	}

	/** Acció d'enviament del fitxer i les opcions sobre les dades de la definició de procés.
	 * La validació es fa en el <i>DefinicioProcesImportarValidator</i>.
	 * @param request
	 * @param command
	 * @param bindingResult
	 * @param model
	 * @see es.caib.helium.back.validator.DefinicioProcesImportarValidator
	 * @return
	 * @throws IOException
	 */
	@RequestMapping(value = "/desplegar", method = RequestMethod.POST)
	public String desplegarPost(
			HttpServletRequest request,
			@ModelAttribute("command")
			@Validated(Desplegament.class)
			DefinicioProcesDesplegarCommand command,
			BindingResult bindingResult,
			Model model) throws IOException {
		if (bindingResult.hasErrors()) {
    		this.omplirModelFormulariDesplegament(command, model, request);
        	return "definicioProcesDesplegarForm";
        } else {
    		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
        	boolean error = false;
        	try {
        		if (ACCIO_PROCES.PROCES_DESPLEGAR.equals(command.getAccio())) {
        			// Recupera la informació del contingut del fitxer
        			DefinicioProcesExportacio exportacio =
        					dissenyService.getDefinicioProcesExportacioFromContingut(
            					command.getFile().getOriginalFilename(),
        						command.getFile().getBytes()
        					);

					exportacio.setHasStartTask(command.isHasStartTask());
        			// Guarda la darrera per copiar dades
        			DefinicioProcesDto darreraDefinicioProces =
        					definicioProcesService.findByEntornTipusIdAndBpmKey(
        							entornActual.getId(),
        							command.getExpedientTipusId(),
        							exportacio.getDefinicioProcesDto().getBpmKey());
        			// Realitza la importació com a una nova versió
        			exportacio.getDefinicioProcesDto().setEtiqueta(command.getEtiqueta());
        			DefinicioProcesDto definicioProces = definicioProcesService.importar(
            				command.getEntornId() != null? command.getEntornId() : entornActual.getId(),
            				command.getExpedientTipusId(),
            				command.getId(),
            				null, 	// DefinicioProcesExportacioCommandDto
            				exportacio);
        			// Copia les dades de la darrera versió a la nova
        			if (darreraDefinicioProces != null)
        				definicioProcesService.copiarDefinicioProces(
	        					darreraDefinicioProces.getId(),
	        					definicioProces.getId());
    	        	// Invoca al mètode per relacionar les darreres definicions de procés
        			if (definicioProces.getExpedientTipus() != null)
        				definicioProcesService.relacionarDarreresVersions(definicioProces.getExpedientTipus().getId());

            		MissatgesHelper.success(request, getMessage( request, "definicio.proces.desplegar.form.success"));
            		if (command.isActualitzarExpedientsActius()) {
            				// Programació de la tasca d'actualització d'expedients actius
		        			ExecucioMassivaDto dto = new ExecucioMassivaDto();
		    				dto.setDataInici(new Date());
		    				dto.setEnviarCorreu(false);
		    				dto.setParam1(definicioProces.getBpmKey());
		    				dto.setParam2(execucioMassivaService.serialize(Integer.valueOf(definicioProces.getVersio())));
		    				dto.setTipus(ExecucioMassivaTipusDto.ACTUALITZAR_VERSIO_DEFPROC);
		    				dto.setProcInstIds(
		    						expedientService.findProcesInstanceIdsAmbEntornTipusAndProcessDefinitionName(
							    						entornActual.getId(),
							    						definicioProces.getExpedientTipus() != null? definicioProces.getExpedientTipus().getId() : null,
							    						definicioProces.getBpmKey()));
		        			try {
		        				execucioMassivaService.crearExecucioMassiva(dto);
		        				MissatgesHelper.success(request, getMessage(request, "info.canvi.versio.massiu", new Object[] {dto.getProcInstIds().size()}));
		        			} catch(Exception e) {
		        				logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage());
		        				MissatgesHelper.error(
		        						request,
		        						getMessage(
		        								request,
		        								"definicio.proces.desplegar.error.actualitzarExpedientActius",
		        								new Object[] {e.getMessage()}),
		        						e);
		        				error = true;
		        			}
            		}
        		} else if (ACCIO_PROCES.PROCES_ACTUALITZAR.equals(command.getAccio())){
        			DefinicioProcesDto definicioProces = null;
        			try {
        				definicioProces = dissenyService.updateHandlers(
							entornActual.getId(),
							command.getExpedientTipusId(),
							command.getDefinicioProcesId(),
        					command.getFile().getOriginalFilename(),
    						command.getFile().getBytes());
        				if (definicioProces.getExpedientTipus() != null)
	                		MissatgesHelper.success(request,
	                				getMessage(
	                						request,
	                						"definicio.proces.actualitzar.confirmacio.expedientTipus",
	                						new Object[] {
	                								definicioProces.getBpmKey(),
	                								definicioProces.getVersio(),
	                								definicioProces.getExpedientTipus().getCodi(),
	                								definicioProces.getExpedientTipus().getNom() }));
        				else
	                		MissatgesHelper.success(request,
	                				getMessage(
	                						request,
	                						"definicio.proces.actualitzar.confirmacio.global",
	                						new Object[] {
	                								definicioProces.getBpmKey(),
	                								definicioProces.getVersio() }));

        			} catch (Exception e) {
        				logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage());
        				MissatgesHelper.error(
        						request,
        						getMessage(
        								request,
        								"definicio.proces.actualitzar.excepcio",
        								new Object[] {e.getMessage()}),
        						e);
        				error = true;
        			}
            	}
        	} catch (Exception e) {
        		logger.error("Error: (" + e.getClass() + ") ", e );
        		MissatgesHelper.error(request,
        				getMessage(
        						request,
        						"definicio.proces.desplegar.form.error",
        						new Object[] {e.getLocalizedMessage()}),
    					e);
        		error = true;
        	}
        	if (error) {
        		this.omplirModelFormulariDesplegament(command, model, request);
            	return "definicioProcesDesplegarForm";
        	} else {
        		return modalUrlTancar(false);
        	}
        }
	}

	/** Acció d'enviament del fitxer i les opcions sobre les dades de la definició de procés.
	 * La validació es fa en el <i>DefinicioProcesImportarValidator</i>.
	 * @param request
	 * @param command
	 * @param bindingResult
	 * @param model
	 * @see es.caib.helium.back.validator.DefinicioProcesImportarValidator
	 * @return
	 * @throws IOException
	 */
	@RequestMapping(value = "/editor/desplegar", method = RequestMethod.POST)
	@ResponseBody
	public ResponseEntity<AjaxHelper.AjaxFormResponse> editorDesplegar(
		HttpServletRequest request,
		@ModelAttribute("command")
		@Validated(Desplegament.class)
		DefinicioProcesDesplegarCommand command,
		@NotNull BindingResult bindingResult,
		Model model) throws IOException {
		if (bindingResult.hasErrors()) {
			AjaxHelper.AjaxFormResponse response = AjaxHelper.generarAjaxFormErrors(command, bindingResult);
			return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
		}  else {
			EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
			boolean error = false;
			AjaxHelper.AjaxFormResponse response = new AjaxHelper.AjaxFormResponse(null);
			try {
				if (ACCIO_PROCES.PROCES_DESPLEGAR.equals(command.getAccio())) {
					// Recupera la informació del contingut del fitxer
					DefinicioProcesExportacio exportacio =
						dissenyService.getDefinicioProcesExportacioFromContingut(
							command.getFile().getOriginalFilename(),
							command.getFile().getBytes()
						);

					exportacio.setHasStartTask(command.isHasStartTask());
					// Guarda la darrera per copiar dades
					DefinicioProcesDto darreraDefinicioProces =
						definicioProcesService.findByEntornTipusIdAndBpmKey(
							entornActual.getId(),
							command.getExpedientTipusId(),
							exportacio.getDefinicioProcesDto().getBpmKey());
					// Realitza la importació com a una nova versió
					exportacio.getDefinicioProcesDto().setEtiqueta(command.getEtiqueta());
					DefinicioProcesDto definicioProces = definicioProcesService.importar(
						command.getEntornId() != null? command.getEntornId() : entornActual.getId(),
						command.getExpedientTipusId(),
						command.getId(),
						null, 	// DefinicioProcesExportacioCommandDto
						exportacio);
					// Copia les dades de la darrera versió a la nova
					if (darreraDefinicioProces != null)
						definicioProcesService.copiarDefinicioProces(
							darreraDefinicioProces.getId(),
							definicioProces.getId());
					// Invoca al mètode per relacionar les darreres definicions de procés
					if (definicioProces.getExpedientTipus() != null)
						definicioProcesService.relacionarDarreresVersions(definicioProces.getExpedientTipus().getId());

					MissatgesHelper.success(request, getMessage( request, "definicio.proces.desplegar.form.success"));
					if (command.isActualitzarExpedientsActius()) {
						// Programació de la tasca d'actualització d'expedients actius
						ExecucioMassivaDto dto = new ExecucioMassivaDto();
						dto.setDataInici(new Date());
						dto.setEnviarCorreu(false);
						dto.setParam1(definicioProces.getBpmKey());
						dto.setParam2(execucioMassivaService.serialize(Integer.valueOf(definicioProces.getVersio())));
						dto.setTipus(ExecucioMassivaTipusDto.ACTUALITZAR_VERSIO_DEFPROC);
						dto.setProcInstIds(
							expedientService.findProcesInstanceIdsAmbEntornTipusAndProcessDefinitionName(
								entornActual.getId(),
								definicioProces.getExpedientTipus() != null? definicioProces.getExpedientTipus().getId() : null,
								definicioProces.getBpmKey()));
						try {
							execucioMassivaService.crearExecucioMassiva(dto);
							MissatgesHelper.success(request, getMessage(request, "info.canvi.versio.massiu", new Object[] {dto.getProcInstIds().size()}));
						} catch(Exception e) {
							logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage());
							response.addErrorGlobal(new AjaxHelper.AjaxFormError("", getMessage(
								request,
								"definicio.proces.desplegar.error.actualitzarExpedientActius",
								new Object[] {e.getMessage()})));
							response.setEstat(AjaxHelper.AjaxFormEstatEnum.ERROR);
							error = true;
						}
					}
				} else if (ACCIO_PROCES.PROCES_ACTUALITZAR.equals(command.getAccio())){
					DefinicioProcesDto definicioProces = null;
					try {
						definicioProces = dissenyService.updateHandlers(
							entornActual.getId(),
							command.getExpedientTipusId(),
							command.getDefinicioProcesId(),
							command.getFile().getOriginalFilename(),
							command.getFile().getBytes());
						if (definicioProces.getExpedientTipus() != null)
							MissatgesHelper.success(request,
								getMessage(
									request,
									"definicio.proces.actualitzar.confirmacio.expedientTipus",
									new Object[] {
										definicioProces.getBpmKey(),
										definicioProces.getVersio(),
										definicioProces.getExpedientTipus().getCodi(),
										definicioProces.getExpedientTipus().getNom() }));
						else
							MissatgesHelper.success(request,
								getMessage(
									request,
									"definicio.proces.actualitzar.confirmacio.global",
									new Object[] {
										definicioProces.getBpmKey(),
										definicioProces.getVersio() }));

					} catch (Exception e) {
						logger.error("Error : (" + e.getClass() + ") " + e.getLocalizedMessage());
						response.addErrorGlobal(new AjaxHelper.AjaxFormError("", getMessage(
							request,
							"definicio.proces.actualitzar.excepcio",
							new Object[] {e.getMessage()})));
						response.setEstat(AjaxHelper.AjaxFormEstatEnum.ERROR);
						error = true;
					}
				}
			} catch (Exception e) {
				logger.error("Error: (" + e.getClass() + ") ", e );
				response.addErrorGlobal(new AjaxHelper.AjaxFormError("", getMessage(
					request,
					"definicio.proces.desplegar.form.error",
					new Object[] {e.getMessage()})));
				response.setEstat(AjaxHelper.AjaxFormEstatEnum.ERROR);
				error = true;
			}
			if (error)
				return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);

			return ResponseEntity.ok(AjaxHelper.generarAjaxFormOk());
		}

	}

	@RequestMapping(value = "/editor/data", method = RequestMethod.GET)
	@ResponseBody
	public Map<String, Object> data(HttpServletRequest request) {
		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		Map<String, Object> response = new HashMap<String, Object>();
		if (entornActual != null) {
			//response.put("entorn", entornActual);
			// Select dels tipus d'expedient de l'entorn
			List<ExpedientTipusDto> expedientsTipus = expedientTipusService.findAmbEntornPermisDissenyar(entornActual.getId());
			// Retorna només els que son de tipus FLUX.
			response.put(
				"expedientsTipus",
				expedientsTipus.stream().
					filter(et -> ExpedientTipusTipusEnumDto.FLOW.equals(et.getTipus())).
					map(te -> CodiNom.builder().codi(te.getId().toString()).nom(te.getNom()).build()).
					collect(Collectors.toList()));
		} else {
			response.put("expedientsTipus", new ArrayList<CodiNom>());
		}
		return response;
	}

	private void omplirModelFormulariDesplegament(
			DefinicioProcesDesplegarCommand command,
			Model model,
			HttpServletRequest request) {

		EntornDto entornActual = SessionHelper.getSessionManager(request).getEntornActual();
		// Per indicar a la pàgina si s'ha pogut fer una importació del fitxer.
		model.addAttribute("command", command);

		if (entornActual != null) {
			model.addAttribute("entorn", entornActual);
			command.setEntornId(entornActual.getId());
			if (command.getExpedientTipusId() != null) {
				ExpedientTipusDto expedientTipus = expedientTipusService.findAmbIdPermisDissenyar(
							entornActual.getId(),
							command.getExpedientTipusId());
				model.addAttribute("expedientTipus", expedientTipus);
			}
			if (command.getId() != null) {
				DefinicioProcesDto definicioProces = definicioProcesService.findById(command.getId());
				if (definicioProces != null
						&& definicioProces.getEntorn().getId().equals(entornActual.getId()))
					model.addAttribute("definicioProces", definicioProces);
			}
			// Select dels tipus d'expedient de l'entorn
			List<ExpedientTipusDto> expedientsTipus = expedientTipusService.findAmbEntornPermisDissenyar(entornActual.getId());
			// Retorna només els que son de tipus FLUX.
			model.addAttribute(
				"expedientsTipus",
				expedientsTipus.stream().
					filter(et -> ExpedientTipusTipusEnumDto.FLOW.equals(et.getTipus())).
					collect(Collectors.toList()));
		}

		// Select de les accions bpm
		List<ParellaCodiValorDto> accions = new ArrayList<ParellaCodiValorDto>();
		accions.add(new ParellaCodiValorDto(
				DefinicioProcesDesplegarCommand.ACCIO_PROCES.PROCES_DESPLEGAR.toString(),
				getMessage(request, "definicio.proces.desplegar.form.accio.desplegar")));
		accions.add(new ParellaCodiValorDto(
				DefinicioProcesDesplegarCommand.ACCIO_PROCES.PROCES_ACTUALITZAR.toString(),
				getMessage(request, "definicio.proces.desplegar.form.accio.actualitzar")));
		model.addAttribute("accionsProces", accions);

	}

	@InitBinder
	public void initBinder(WebDataBinder binder) {
	    binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
	}

	private static final Log logger = LogFactory.getLog(DefinicioProcesController.class);
}
