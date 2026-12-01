package es.caib.helium.logic.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;

import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.PaginacioParamsDto.OrdreDireccioDto;

/**
 * Ordenació de desempat dels llistats paginats: sense, les files amb el mateix valor a la columna ordenada (p. ex. el
 * tipus d'un camp) es poden repetir o ometre entre pàgines.
 */
public class PaginacioHelperDesempatTest {

	private final PaginacioHelper paginacioHelper = new PaginacioHelper();

	@Test
	void totaPaginacioDesempataPerId() {
		Pageable pageable = paginacioHelper.toSpringDataPageable(paginacio("tipus", OrdreDireccioDto.DESCENDENT));
		assertEquals(Sort.by(Direction.DESC, "tipus").and(Sort.by(Direction.ASC, "id")), pageable.getSort());
		assertEquals(2, pageable.getPageNumber());
		assertEquals(10, pageable.getPageSize());
	}

	@Test
	void elDesempatPerIdTambeAmbMapeigDePropietats() {
		Pageable pageable = paginacioHelper.toSpringDataPageable(
			paginacio("unitat", OrdreDireccioDto.ASCENDENT),
			Map.of("unitat", "unitatOrganitzativa.codi"));
		assertEquals(
			Sort.by(Direction.ASC, "unitatOrganitzativa.codi").and(Sort.by(Direction.ASC, "id")),
			pageable.getSort());
	}

	@Test
	void senseOrdenacioOrdenaPerId() {
		PaginacioParamsDto dto = new PaginacioParamsDto();
		dto.setPaginaTamany(10);
		assertEquals(Sort.by(Direction.ASC, "id"), paginacioHelper.toSpringDataPageable(dto).getSort());
	}

	@Test
	void ambDesempatPropiAbansDeLId() {
		Pageable pageable = paginacioHelper.toSpringDataPageableAmbDesempat(
			paginacio("multiple", OrdreDireccioDto.ASCENDENT),
			"codi");
		assertEquals(
			Sort.by(Direction.ASC, "multiple").and(Sort.by(Direction.ASC, "codi")).and(Sort.by(Direction.ASC, "id")),
			pageable.getSort());
	}

	@Test
	void noRepeteixUnaPropietatQueJaEsOrdena() {
		Pageable pageable = paginacioHelper.toSpringDataPageableAmbDesempat(
			paginacio("codi", OrdreDireccioDto.DESCENDENT),
			"codi");
		assertEquals(Sort.by(Direction.DESC, "codi").and(Sort.by(Direction.ASC, "id")), pageable.getSort());
		assertEquals(
			Sort.by(Direction.DESC, "id"),
			paginacioHelper.toSpringDataPageable(paginacio("id", OrdreDireccioDto.DESCENDENT)).getSort());
	}

	private static PaginacioParamsDto paginacio(String camp, OrdreDireccioDto direccio) {
		PaginacioParamsDto dto = new PaginacioParamsDto();
		dto.setPaginaNum(2);
		dto.setPaginaTamany(10);
		dto.afegirOrdre(camp, direccio);
		return dto;
	}

}
