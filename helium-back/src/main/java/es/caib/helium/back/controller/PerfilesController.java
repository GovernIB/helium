package es.caib.helium.back.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.Resource;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;

import es.caib.helium.back.helper.ModalHelper;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import es.caib.helium.back.command.PersonaUsuariCommand;
import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.SessionHelper;
import es.caib.helium.commons.dto.ConsultaDto;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.ParellaCodiValorDto;
import es.caib.helium.commons.dto.PersonaDto;
import es.caib.helium.commons.dto.Sexe;
import es.caib.helium.commons.dto.UsuariPreferenciesDto;
import es.caib.helium.logic.intf.service.AdminService;
import es.caib.helium.logic.intf.service.AplicacioService;
import es.caib.helium.logic.intf.service.DissenyService;
import es.caib.helium.logic.intf.service.EntornService;

/**
 * Controlador per la gestió d'perfils
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Controller
@RequestMapping("/perfil")
public class PerfilesController extends BaseController {

	@Autowired
	private EntornService entornService;
	@Autowired
	private AplicacioService aplicacioService;
	@Autowired
	private AdminService adminService;

	@Autowired
	private DissenyService dissenyService;

	@RequestMapping(method = RequestMethod.GET)
	public String get(
			HttpServletRequest request,
			Model model) {
		model.addAttribute(getFiltreCommand(request, model));
		return "persona/perfil";
	}

	/*@RequestMapping(value = "/logout", method = RequestMethod.GET)
	public String logout(
			HttpServletRequest request, HttpServletResponse response) throws IOException {
		HttpSession session = request.getSession(false);
		SecurityContextHolder.clearContext();
        session= request.getSession(false);
		if (session != null) {
			session.invalidate();
        }// Només per Jboss
        for (Cookie cookie : request.getCookies()) {
        	Cookie ck = new Cookie(cookie.getName(), null);
        	if (cookie.getName().startsWith("es.caib.loginModule")) {
    			ck.setPath("/");
        	} else {
    			ck.setPath(request.getContextPath());
        	}
			ck.setMaxAge(0);
			response.addCookie(ck);
        }
		return "persona/logout";
	}*/

	@RequestMapping(value = "/consulta/{entornCodi}", method = RequestMethod.GET)
	@ResponseBody
	public List<ExpedientTipusDto> getExpedientTipus(
			HttpServletRequest request,
			@PathVariable String entornCodi) {
		for (EntornDto entorn: entornService.findActiusAmbPermisAcces()) {
			if (entorn.getCodi().equals(entornCodi)) {
				List<ExpedientTipusDto> expedientsTipus = dissenyService.findExpedientTipusAmbPermisReadUsuariActual(entorn.getId());
				return expedientsTipus;

			}
		}
		return null;
	}

	@RequestMapping(value = "/consulta/{expedientTipusId}/{entornCodi}", method = RequestMethod.GET)
	@ResponseBody
	public List<ConsultaDto> getConsultas(
			HttpServletRequest request,
			@PathVariable Long expedientTipusId,
			@PathVariable String entornCodi) {
		for (EntornDto entorn: entornService.findActiusAmbPermisAcces()) {
			if (entorn.getCodi().equals(entornCodi)) {
				return dissenyService.findConsultesActivesAmbEntornIExpedientTipusOrdenat(entorn.getId(),expedientTipusId);
			}
		}
		return null;
	}

	@ModelAttribute("numElementsPagina")
	public List<ParellaCodiValorDto> numElementsPagina(HttpServletRequest request) {
		List<ParellaCodiValorDto> resposta = new ArrayList<ParellaCodiValorDto>();
		resposta.add(new ParellaCodiValorDto("10", "10"));
		resposta.add(new ParellaCodiValorDto("50", "50"));
		resposta.add(new ParellaCodiValorDto("100", "100"));
		return resposta;
	}

	@ModelAttribute("cabeceras")
	public List<ParellaCodiValorDto> cabeceras(HttpServletRequest request) {
		List<ParellaCodiValorDto> resposta = new ArrayList<ParellaCodiValorDto>();
		resposta.add(new ParellaCodiValorDto("0", getMessage(request, "perfil.usuari.completa")));
		resposta.add(new ParellaCodiValorDto("1", getMessage(request, "perfil.usuari.reducida")));
		return resposta;
	}

	@ModelAttribute("pantallas")
	public List<ParellaCodiValorDto> paginas(HttpServletRequest request) {
		List<ParellaCodiValorDto> resposta = new ArrayList<ParellaCodiValorDto>();
		resposta.add(new ParellaCodiValorDto("0", getMessage(request, "perfil.usuari.expedients")));
		resposta.add(new ParellaCodiValorDto("1", getMessage(request, "perfil.usuari.tasques")));
		resposta.add(new ParellaCodiValorDto("2", getMessage(request, "perfil.usuari.informes")));
		return resposta;
	}

	@ModelAttribute("vistesDisseny")
	public List<ParellaCodiValorDto> vistesDisseny(HttpServletRequest request) {
		List<ParellaCodiValorDto> resposta = new ArrayList<ParellaCodiValorDto>();
		resposta.add(new ParellaCodiValorDto("false", getMessage(request, "perfil.usuari.disseny.menu")));
		resposta.add(new ParellaCodiValorDto("true", getMessage(request, "perfil.usuari.disseny.pestanyes")));
		return resposta;
	}

	@ModelAttribute("sexes")
	public List<ParellaCodiValorDto> sexes(HttpServletRequest request) {
		List<ParellaCodiValorDto> resposta = new ArrayList<ParellaCodiValorDto>();
		resposta.add(new ParellaCodiValorDto("0", getMessage(request, "txt.dona")));
		resposta.add(new ParellaCodiValorDto("1", getMessage(request, "txt.home")));
		return resposta;
	}

	private PersonaUsuariCommand getFiltreCommand(HttpServletRequest request, Model model) {
		PersonaUsuariCommand filtreCommand = new PersonaUsuariCommand();
		UsuariPreferenciesDto preferencies = aplicacioService.getUsuariPreferencies();
		if (preferencies == null)
			preferencies = new UsuariPreferenciesDto();
		EntornDto entornUsuari = null;
		List<EntornDto> entorns = entornService.findActiusAmbPermisAcces();
		for (EntornDto entorn: entorns) {
			if (entorn.getCodi().equals(preferencies.getDefaultEntornCodi())) {
				entornUsuari = entorn;
				break;
			}
		}
		// Comprova que l'usuari pugi accedir a l'entorn que té configurat
		if (preferencies.getDefaultEntornCodi() != null && entornUsuari == null) {
			MissatgesHelper.error(request, getMessage(request, "info.perfil.entorn.error", new Object[] {preferencies.getDefaultEntornCodi()}));
		}
		filtreCommand.setEntornCodi(preferencies.getDefaultEntornCodi());

		List<ExpedientTipusDto> expedientTipusConConsultas = new ArrayList<ExpedientTipusDto>();
		ExpedientTipusDto expedientTipusUsuari = null;
		if (entornUsuari != null) {
			List<ExpedientTipusDto> expedientTipus = dissenyService.findExpedientTipusAmbPermisReadUsuariActual(entornUsuari.getId());
			model.addAttribute("expedientTipus", expedientTipus);
			for (ExpedientTipusDto expTip : expedientTipus) {
				if (!expTip.getConsultes().isEmpty()) {
					expedientTipusConConsultas.add(expTip);
				}
				if (preferencies.getExpedientTipusDefecteId() != null
						&& expTip.getId().equals(preferencies.getExpedientTipusDefecteId())) {
					expedientTipusUsuari = expTip;
				}
			}
		}
		model.addAttribute("expedientTipusConConsultas", expedientTipusConConsultas);
		List<ConsultaDto> consultes = null;
		if (preferencies.getExpedientTipusDefecteId() != null) {
			// Comprova que l'usuari pugui accedir al tipus d'expedient configurat
			if (expedientTipusUsuari == null) {
				MissatgesHelper.error(request, getMessage(request, "info.perfil.tipus.error", new Object[] {preferencies.getExpedientTipusDefecteId()}));
			} else {
				filtreCommand.setExpedientTipusId(preferencies.getExpedientTipusDefecteId());
				consultes = dissenyService.findConsultesActivesAmbEntornIExpedientTipusOrdenat(entornUsuari.getId(),filtreCommand.getExpedientTipusId());
				if (preferencies.getConsultaId() != null) {
					ConsultaDto consultaUsuari = null;
					for (ConsultaDto c : consultes) {
						if (c.getId().equals(preferencies.getConsultaId())) {
							consultaUsuari = c;
							break;
						}
					}
					if (consultaUsuari == null) {
						MissatgesHelper.error(request, getMessage(request, "info.perfil.consulta.error", new Object[] {preferencies.getConsultaId()}));
						filtreCommand.setConsultaId(null);
					} else {
						filtreCommand.setConsultaId(preferencies.getConsultaId());
					}
				}
			}
		}
		model.addAttribute("consultes", consultes != null ? consultes : new ArrayList<ConsultaDto>());
		filtreCommand.setCabeceraReducida(preferencies.isCabeceraReducida());
		filtreCommand.setFiltroExpedientesActivos(preferencies.isFiltroTareasActivas());
		filtreCommand.setListado(preferencies.getListado());
		filtreCommand.setNumElementosPagina(preferencies.getNumElementosPagina());
		filtreCommand.setExpedientTipusDefecteId(preferencies.getExpedientTipusDefecteId());
		filtreCommand.setCorreusBustia(preferencies.isCorreusBustia());
		filtreCommand.setCorreusBustiaAgrupatsDia(preferencies.isCorreusBustiaAgrupatsDia());
		filtreCommand.setEmailAlternatiu(preferencies.getEmailAlternatiu());
		filtreCommand.setDissenyPestanyes(preferencies.isDissenyPestanyes());
		PersonaDto usuari = getPersonaActual(request);
		filtreCommand.setNomSencer(usuari.getNomSencer());
		filtreCommand.setNom(usuari.getNom());
		filtreCommand.setLlinatge1(usuari.getLlinatge1());
		filtreCommand.setLlinatge2(usuari.getLlinatge2());
		filtreCommand.setDni(usuari.getDni());
		filtreCommand.setEmail(usuari.getEmail());
		filtreCommand.setHombre(usuari.getSexe().equals(Sexe.SEXE_HOME));

		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		List<String> rolsUsuari = new ArrayList<String>();
		if (auth!=null) {
			Iterator<? extends GrantedAuthority> authorities = auth.getAuthorities().iterator();
			while(authorities.hasNext()) {
				String rol = authorities.next().getAuthority();
				if (!rol.contains("@")) {
					rolsUsuari.add(rol);
				}
			}
		}

		filtreCommand.setRolsUsuari(rolsUsuari);

		return filtreCommand;
	}

	@RequestMapping(method = RequestMethod.POST)
	public String formPost(
			HttpServletRequest request,
			@RequestParam(value = "accio", required = false) String accio,
			@Valid @ModelAttribute PersonaUsuariCommand personaUsuariCommand,
			BindingResult result,
			Model model) {
        try {
    		if ("Guardar".equals(accio)) {
	        	UsuariPreferenciesDto preferencies = new UsuariPreferenciesDto();
	        	preferencies.setCodi(request.getUserPrincipal().getName());
	        	preferencies.setCabeceraReducida(personaUsuariCommand.isCabeceraReducida());
	        	preferencies.setConsultaId(personaUsuariCommand.getConsultaId());
	        	preferencies.setExpedientTipusDefecteId(personaUsuariCommand.getExpedientTipusDefecteId());
	        	preferencies.setDefaultEntornCodi(personaUsuariCommand.getEntornCodi());
	        	preferencies.setFiltroTareasActivas(personaUsuariCommand.isFiltroExpedientesActivos());
	        	preferencies.setListado(personaUsuariCommand.getListado());
	        	preferencies.setNumElementosPagina(personaUsuariCommand.getNumElementosPagina());
	        	preferencies.setCorreusBustia(personaUsuariCommand.isCorreusBustia());
	        	preferencies.setCorreusBustiaAgrupatsDia(personaUsuariCommand.isCorreusBustiaAgrupatsDia());
	        	preferencies.setEmailAlternatiu(personaUsuariCommand.getEmailAlternatiu());
	        	preferencies.setDissenyPestanyes(personaUsuariCommand.isDissenyPestanyes());
	        	adminService.updatePerfil(preferencies);
	        	SessionHelper.getSessionManager(request).setPreferenciesUsuari(preferencies);
        	} else if ("Modificar".equals(accio) && !result.hasErrors()) {
        		PersonaDto persona = new PersonaDto();
        		persona.setCodi(request.getUserPrincipal().getName());
        		persona.setDni(personaUsuariCommand.getDni());
        		persona.setEmail(personaUsuariCommand.getEmail());
        		persona.setLlinatge1(personaUsuariCommand.getLlinatge1());
        		persona.setLlinatge2(personaUsuariCommand.getLlinatge2());
        		persona.setNom(personaUsuariCommand.getNom());
        		persona.setSexe(personaUsuariCommand.isHombre() ? Sexe.SEXE_HOME : Sexe.SEXE_DONA);
        		adminService.updatePersona(persona);
        	} else {
                MissatgesHelper.error(request, getMessage(request, "error.guardar.perfil"));

                PersonaUsuariCommand pars = getFiltreCommand(request, model);
                personaUsuariCommand.setCabeceraReducida(pars.isCabeceraReducida());
                personaUsuariCommand.setConsultaId(pars.getConsultaId());
                personaUsuariCommand.setEntornCodi(pars.getEntornCodi());
                personaUsuariCommand.setExpedientTipusId(pars.getExpedientTipusId());
                personaUsuariCommand.setExpedientTipusDefecteId(pars.getExpedientTipusDefecteId());
                personaUsuariCommand.setFiltroExpedientesActivos(pars.isFiltroExpedientesActivos());
                personaUsuariCommand.setListado(pars.getListado());
                personaUsuariCommand.setNumElementosPagina(pars.getNumElementosPagina());
                personaUsuariCommand.setCorreusBustia(pars.isCorreusBustia());
                personaUsuariCommand.setCorreusBustiaAgrupatsDia(pars.isCorreusBustiaAgrupatsDia());
                personaUsuariCommand.setDissenyPestanyes(pars.isDissenyPestanyes());
        		return "persona/perfil";
        	}
    		SessionHelper.getSessionManager(request).setFiltreConsultaGeneral(null);
			MissatgesHelper.success(request,getMessage(request, "info.perfil.guardat"));
			if (ModalHelper.isModal(request)) {
				// Tanca la modal i refresca la pàgina: les preferències (capçalera, llistat, etc.) i el nom hi afecten
				return modalUrlTancar();
			}
        } catch (Exception ex) {
        	MissatgesHelper.error(request, getMessage(request, "error.guardar.perfil"), ex);
        	logger.error("No s'ha pogut guardar el perfil", ex);
        }
		return get(request, model);
	}

	/** Capçalera reduïda (compacta) des del botó sota els logos: desa la preferència de l'usuari. */
	@RequestMapping(value = "/preferencia/capcaleraReduida", method = RequestMethod.POST)
	@ResponseBody
	public boolean preferenciaCapcaleraReduida(
			HttpServletRequest request,
			@RequestParam boolean valor) {
		actualitzarPreferencies(request, preferencies -> preferencies.setCabeceraReducida(valor));
		return valor;
	}

	/** Disseny amb pestanyes o amb menú lateral des del tipus d'expedient o la definició de procés. */
	@RequestMapping(value = "/preferencia/dissenyPestanyes", method = RequestMethod.POST)
	@ResponseBody
	public boolean preferenciaDissenyPestanyes(
			HttpServletRequest request,
			@RequestParam boolean valor) {
		actualitzarPreferencies(request, preferencies -> preferencies.setDissenyPestanyes(valor));
		return valor;
	}

	/** Modifica una preferència de l'usuari actual, la desa i actualitza la còpia de la sessió. */
	private void actualitzarPreferencies(
			HttpServletRequest request,
			java.util.function.Consumer<UsuariPreferenciesDto> canvi) {
		UsuariPreferenciesDto preferencies = aplicacioService.getUsuariPreferencies();
		if (preferencies == null) {
			preferencies = new UsuariPreferenciesDto();
		}
		preferencies.setCodi(request.getUserPrincipal().getName());
		canvi.accept(preferencies);
		adminService.updatePerfil(preferencies);
		SessionHelper.getSessionManager(request).setPreferenciesUsuari(preferencies);
	}

	private PersonaDto getPersonaActual(
			HttpServletRequest request) {
		String usuariCodi = request.getUserPrincipal().getName();
		return aplicacioService.findPersonaAmbCodi(usuariCodi);
	}

	private static final Logger logger = LoggerFactory.getLogger(PerfilesController.class);
}
