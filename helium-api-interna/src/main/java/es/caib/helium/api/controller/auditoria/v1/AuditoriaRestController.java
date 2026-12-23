package es.caib.helium.api.controller.auditoria.v1;

import es.caib.helium.commons.dto.AuditoriaConsultaDto;
import es.caib.helium.commons.dto.AuditoriaVerificacioDto;
import java.util.Date;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import es.caib.helium.commons.dto.AuditoriaFiltreDto;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.AuditoriaCategoriaEnumDto;
import es.caib.helium.commons.dto.AuditoriaAccioDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.RegistreCanvisDto;
import es.caib.helium.commons.dto.RegistreFiltreDto;
import es.caib.helium.commons.dto.RetrocesModeEnumDto;
import es.caib.helium.commons.dto.RetrocesPrevisualitzacioDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.logic.intf.service.EntornService;
import es.caib.helium.logic.intf.service.ExpedientRegistreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * API d'auditoria i retrocés per a eines de suport: operacions d'un expedient, detall dels canvis, previsualització i
 * execució d'un retrocés, i consulta transversal de l'auditoria d'un entorn. Aplica els mateixos permisos que la
 * interfície web.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Tag(name = "Auditoria i retrocés", description = "Consulta de l'auditoria dels expedients i retrocés d'operacions")
@RestController
@RequestMapping("/rest/v1/auditoria")
@RequiredArgsConstructor
public class AuditoriaRestController {

	private final ExpedientRegistreService expedientRegistreService;
	private final EntornService entornService;

	@Operation(summary = "Operacions d'un expedient",
			description = "Operacions (amb les accions incloses a fills) de la més recent a la més antiga, inclosa l'auditoria arxivada")
	@GetMapping("/expedients/{expedientId}/operacions")
	public List<AuditoriaAccioDto> operacions(
			@PathVariable Long expedientId,
			@RequestParam(required = false) String usuari,
			@RequestParam(required = false) AuditoriaCategoriaEnumDto categoria,
			@RequestParam(required = false) OrigenOperacioEnumDto origen,
			@Parameter(description = "OK o ERROR") @RequestParam(required = false) String resultat,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataInici,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataFi) {
		RegistreFiltreDto filtre = new RegistreFiltreDto();
		filtre.setUsuari(usuari);
		filtre.setCategoria(categoria);
		filtre.setOrigen(origen);
		filtre.setResultat(resultat);
		filtre.setDataInici(dataInici);
		filtre.setDataFi(dataFi);
		return expedientRegistreService.registreFindOperacions(expedientId, filtre);
	}

	@Operation(summary = "Detall dels canvis d'una operació", description = "Valor anterior i posterior de cada element modificat")
	@GetMapping("/expedients/{expedientId}/operacions/{accioId}/canvis")
	public RegistreCanvisDto canvis(@PathVariable Long expedientId, @PathVariable Long accioId) {
		return expedientRegistreService.registreDetallCanvis(expedientId, accioId);
	}

	@Operation(summary = "Previsualitza un retrocés",
			description = "Canvis, conflictes, efectes externs, moviment del procés i motius que l'impedeixen, sense fer res")
	@GetMapping("/expedients/{expedientId}/operacions/{accioId}/retroces")
	public RetrocesPrevisualitzacioDto previsualitzar(
			@PathVariable Long expedientId,
			@PathVariable Long accioId,
			@Parameter(description = "SELECTIU (desfer l'operació), TEMPORAL (retrocedir fins aquí), REFER (desfer un retrocés), FLUX (tornar el flux a la tasca que va tramitar l'operació) o PUNT (tornar a un punt de retrocés; accioId = la primera operació posterior al punt)") @RequestParam RetrocesModeEnumDto mode) {
		return expedientRegistreService.registrePrevisualitzarRetroces(expedientId, accioId, mode);
	}

	@Operation(summary = "Executa un retrocés",
			description = "Desfà una operació (SELECTIU), retrocedeix fins a la tramitació d'una tasca (TEMPORAL) o refà un retrocés (REFER)")
	@PostMapping("/expedients/{expedientId}/operacions/{accioId}/retroces")
	public ResponseEntity<Void> retrocedir(
			@PathVariable Long expedientId,
			@PathVariable Long accioId,
			@Parameter(description = "SELECTIU (desfer l'operació), TEMPORAL (retrocedir fins aquí), REFER (desfer un retrocés), FLUX (tornar el flux a la tasca que va tramitar l'operació) o PUNT (tornar a un punt de retrocés; accioId = la primera operació posterior al punt)")
			@RequestParam RetrocesModeEnumDto mode,
			@Parameter(description = "Sobreescriure conflictes; amb permís d'administració, travessar bloquejos i ometre compensacions fallides")
			@RequestParam(defaultValue = "false") boolean forcar,
			@Parameter(description = "Versió de cada document de la previsualització (documents): <id del document>:<ACTUAL o valor "
					+ "d'una opció>. Els que no hi són, amb la versió seleccionada per defecte")
			@RequestParam(required = false) java.util.List<String> documents) {
		java.util.Map<Long, String> versions = new java.util.HashMap<>();
		if (documents != null) {
			for (String document : documents) {
				int separador = document.indexOf(':');
				if (separador <= 0) {
					throw new IllegalArgumentException("Format del paràmetre documents: <id>:<versió> (" + document + ")");
				}
				versions.put(Long.valueOf(document.substring(0, separador).trim()), document.substring(separador + 1).trim());
			}
		}
		expedientRegistreService.registreRetrocedir(expedientId, accioId, mode, forcar, versions);
		return ResponseEntity.noContent().build();
	}

	@Operation(summary = "Consulta transversal de l'auditoria d'un entorn",
			description = "Operacions dels tipus d'expedient que l'usuari administra (o de tot l'entorn si l'administra)")
	@GetMapping("/entorns/{entornCodi}")
	public PaginaDto<AuditoriaAccioDto> auditoria(
			@PathVariable String entornCodi,
			@RequestParam(required = false) Long expedientTipusId,
			@RequestParam(required = false) String usuari,
			@RequestParam(required = false) String expedientNumero,
			@RequestParam(required = false) AuditoriaCategoriaEnumDto categoria,
			@RequestParam(required = false) OrigenOperacioEnumDto origen,
			@RequestParam(required = false) String resultat,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataInici,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataFi,
			@RequestParam(defaultValue = "true") boolean nomesOperacions,
			@Parameter(description = "Número de pàgina (des de 0)") @RequestParam(defaultValue = "0") int p,
			@Parameter(description = "Mida de pàgina") @RequestParam(defaultValue = "100") int s) {
		EntornDto entorn = entornService.findAmbCodi(entornCodi);
		if (entorn == null) {
			throw new NoTrobatException(EntornDto.class, entornCodi);
		}
		AuditoriaFiltreDto filtre = new AuditoriaFiltreDto();
		filtre.setExpedientTipusId(expedientTipusId);
		filtre.setUsuari(usuari);
		filtre.setExpedientNumero(expedientNumero);
		filtre.setCategoria(categoria);
		filtre.setOrigen(origen);
		filtre.setResultat(resultat);
		filtre.setDataInici(dataInici);
		filtre.setDataFi(dataFi);
		filtre.setNomesOperacions(nomesOperacions);
		PaginacioParamsDto paginacio = new PaginacioParamsDto();
		paginacio.setPaginaNum(Math.max(0, p));
		paginacio.setPaginaTamany(Math.max(1, Math.min(s, 1000)));
		paginacio.afegirOrdre("data", PaginacioParamsDto.OrdreDireccioDto.DESCENDENT);
		return expedientRegistreService.auditoriaFind(entorn.getId(), filtre, paginacio);
	}

	@Operation(summary = "Verifica la integritat de l'auditoria d'un expedient",
			description = "Recalcula els segells encadenats (inclosa l'auditoria arxivada) i en desa el resultat. Cal permís d'administració de l'expedient")
	@PostMapping("/expedients/{expedientId}/integritat")
	public AuditoriaVerificacioDto integritat(@PathVariable Long expedientId) {
		return expedientRegistreService.registreVerificarIntegritat(expedientId);
	}

	@Operation(summary = "Consultes registrades d'un expedient",
			description = "Qui ha consultat la informació de l'expedient, de la més recent a la més antiga (tipus amb el registre de consultes actiu)")
	@GetMapping("/expedients/{expedientId}/consultes")
	public PaginaDto<AuditoriaConsultaDto> consultesExpedient(
			@PathVariable Long expedientId,
			@Parameter(description = "Número de pàgina (des de 0)") @RequestParam(defaultValue = "0") int p,
			@Parameter(description = "Mida de pàgina") @RequestParam(defaultValue = "100") int s) {
		return expedientRegistreService.registreConsultesFind(expedientId, paginacio(p, s));
	}

	@Operation(summary = "Registre de consultes transversal d'un entorn",
			description = "Consultes dels expedients dels tipus que l'usuari administra (o de tot l'entorn si l'administra)")
	@GetMapping("/entorns/{entornCodi}/consultes")
	public PaginaDto<AuditoriaConsultaDto> consultes(
			@PathVariable String entornCodi,
			@RequestParam(required = false) Long expedientTipusId,
			@RequestParam(required = false) String usuari,
			@RequestParam(required = false) String expedientNumero,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataInici,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date dataFi,
			@Parameter(description = "Número de pàgina (des de 0)") @RequestParam(defaultValue = "0") int p,
			@Parameter(description = "Mida de pàgina") @RequestParam(defaultValue = "100") int s) {
		EntornDto entorn = entornService.findAmbCodi(entornCodi);
		if (entorn == null) {
			throw new NoTrobatException(EntornDto.class, entornCodi);
		}
		AuditoriaFiltreDto filtre = new AuditoriaFiltreDto();
		filtre.setExpedientTipusId(expedientTipusId);
		filtre.setUsuari(usuari);
		filtre.setExpedientNumero(expedientNumero);
		filtre.setDataInici(dataInici);
		filtre.setDataFi(dataFi);
		return expedientRegistreService.auditoriaConsultesFind(entorn.getId(), filtre, paginacio(p, s));
	}

	private static PaginacioParamsDto paginacio(int p, int s) {
		PaginacioParamsDto paginacio = new PaginacioParamsDto();
		paginacio.setPaginaNum(Math.max(0, p));
		paginacio.setPaginaTamany(Math.max(1, Math.min(s, 1000)));
		paginacio.afegirOrdre("data", PaginacioParamsDto.OrdreDireccioDto.DESCENDENT);
		return paginacio;
	}

}
