package es.caib.helium.logic.service;


import java.util.List;
import java.util.Map;

import javax.annotation.Resource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.ParametreDto;
import es.caib.helium.logic.helper.ConversioTipusHelper;
import es.caib.helium.logic.helper.PaginacioHelper;
import es.caib.helium.logic.helper.ParametreHelper;
import es.caib.helium.logic.intf.service.ParametreService;
import es.caib.helium.logic.retroces.RetrocesConfig;
import es.caib.helium.persistence.entity.Parametre;
import es.caib.helium.persistence.repository.ParametreRepository;


/**
 * Implementació del servei de gestió de paràmetres.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Service
public class ParametreServiceImpl implements ParametreService {

	@Resource
	private ParametreHelper parametreHelper;
	@Resource
	private ParametreRepository parametreRepository;
	@Resource
	private ConversioTipusHelper conversioTipusHelper;
	@Resource
	private PaginacioHelper paginacioHelper;
	@Resource
	private RetrocesConfig retrocesConfig;


	@Transactional
	@Override
	public ParametreDto create(ParametreDto parametre) {
		logger.debug("Creant un nou paràmetre (" +
				"parametre=" + parametre + ")");
		Parametre entity = Parametre.getBuilder(
					parametre.getCodi(),
					parametre.getNom(),
					parametre.getDescripcio(),
					parametre.getValor()).build();

		return conversioTipusHelper.convertir(
				parametreRepository.save(entity),
				ParametreDto.class);
	}


	@Transactional
	@Override
	public ParametreDto update(
			ParametreDto parametre) {
		logger.debug("Actualitzant paràmetre existent (" +
				"paràmetre=" + parametre + ")");

		Parametre parametreEntity = parametreRepository.findById(parametre.getId()).orElse(null);
		parametreEntity.update(
				parametre.getCodi(),
				parametre.getNom(),
				parametre.getDescripcio(),
				parametre.getValor());
		return conversioTipusHelper.convertir(
				parametreEntity,
				ParametreDto.class);
	}


	@Transactional
	@Override
	public ParametreDto delete(
			Long id) {
		logger.debug("Esborrant paràmetre (" +
				"id=" + id +  ")");

		Parametre parametreEntity = parametreRepository.findById(id).orElse(null);
		parametreRepository.delete(parametreEntity);
		return conversioTipusHelper.convertir(
				parametreEntity,
				ParametreDto.class);
	}

	@Transactional(readOnly = true)
	@Override
	public ParametreDto findById(Long id) {
		logger.debug("Consulta del paràmetre (" +
				"id=" + id + ")");

		Parametre parametreEntity = parametreRepository.findById(id).orElse(null);
		ParametreDto dto = conversioTipusHelper.convertir(
				parametreEntity,
				ParametreDto.class);
		return dto;
	}

	@Override
	public List<ParametreDto> findAll() {
		List<Parametre> parametres = parametreRepository.findAll();
		return conversioTipusHelper.convertirList(
				parametres,
				ParametreDto.class);

	}

	@Transactional(readOnly = true)
	@Override
	public PaginaDto<ParametreDto> findPaginat(PaginacioParamsDto paginacioParams) {
		logger.debug("Consulta de totes els paràmetres paginats (" +
				"paginacioParams=" + paginacioParams + ")");
		PaginaDto<ParametreDto> resposta;
		if (paginacioHelper.esPaginacioActivada(paginacioParams)) {
			resposta = paginacioHelper.toPaginaDto(
					parametreRepository.findAll(
							paginacioHelper.toSpringDataPageable(paginacioParams)),
					ParametreDto.class);
		} else {
			resposta = paginacioHelper.toPaginaDto(
					parametreRepository.findAll(
							paginacioHelper.toSpringDataSort(paginacioParams)),
					ParametreDto.class);
		}
		return resposta;
	}


	@Transactional
	@Override
	public ParametreDto findByCodi(String codi) {
		logger.debug("Consulta del paràmetre (" +
				"codi=" + codi + ")");

		Parametre parametreEntity = parametreRepository.findByCodi(codi);
		ParametreDto dto = conversioTipusHelper.convertir(
				parametreEntity,
				ParametreDto.class);
		return dto;
	}

	@Override
	@Transactional
	public Long getMidaMaximaFitxerInBytes() {
		return parametreHelper.getMidaMaximaFitxerInBytes();
	}


	@Override
	@Transactional
	public String getMidaMaximaFitxer() {
		return parametreHelper.getMidaMaximaFitxer();
	}

	@Override
	@Transactional(readOnly = true)
	public Map<String, String> retrocesParametresFind() {
		return retrocesConfig.getValorsGlobals();
	}

	@Override
	public Map<String, String> retrocesParametresDefecte() {
		return retrocesConfig.getValorsDefecte();
	}

	@Override
	public boolean isEmmagatzematgeExtern() {
		return es.caib.helium.persistence.fitxers.MagatzemFitxers.isActiuRetrocesAuditoria();
	}

	@Override
	@Transactional
	public Map<String, String> retrocesParametresUpdate(Map<String, String> valors) {
		logger.debug("Modificant els paràmetres globals del retrocés i l'auditoria (valors=" + valors + ")");
		return retrocesConfig.desarGlobals(valors);
	}

	private static final Logger logger = LoggerFactory.getLogger(ParametreServiceImpl.class);
}
