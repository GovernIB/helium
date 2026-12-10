package es.caib.helium.back.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import es.caib.helium.commons.dto.ExpedientLogDto;

/**
 * Vista per estats de la pestanya Registre ({@link RegistreVista#perEstats}): estades de l'expedient en cada estat,
 * incloses les que provoquen un desfer i un refer.
 */
public class RegistreVistaTest {

	@Test
	void unaFilaPerEstadaAmbLesOperacionsFetesMentreHiEra() {
		// De la més antiga a la més recent
		ExpedientLogDto modificarAbans = log(1, "PROCES_VARIABLE_MODIFICAR", null, null);
		ExpedientLogDto iniciar = log(2, "EXPEDIENT_INICIAR", null, null);
		iniciar.getFills().add(log(3, "EXPEDIENT_ESTAT_CANVIAR", "Inici", null));
		ExpedientLogDto modificar = log(4, "PROCES_VARIABLE_MODIFICAR", null, "Dades: a");
		ExpedientLogDto revisio = log(5, "EXPEDIENT_ESTAT_CANVIAR", "Revisió", "Expedient: estat, estatsPrevis");
		ExpedientLogDto fallit = log(6, "EXPEDIENT_ESTAT_CANVIAR", "Tancat", null);
		fallit.setResultat("ERROR");
		ExpedientLogDto desfer = log(7, "EXPEDIENT_RETROCEDIR", "5", "Expedient: estat, estatsPrevis");
		ExpedientLogDto refer = log(8, "EXPEDIENT_REFER", "7", "Expedient: estat, estatsPrevis");
		ExpedientLogDto desferDades = log(9, "EXPEDIENT_RETROCEDIR", "4", "Dades: a");

		List<RegistreVista.Fila> files = RegistreVista.perEstats(
				mesRecentPrimer(modificarAbans, iniciar, modificar, revisio, fallit, desfer, refer, desferDades));

		assertEquals(List.of("Revisió", "Inici", "Revisió", "Inici", "(sense)"), noms(files));
		RegistreVista.Tasca actual = files.get(0).getTasca();
		assertTrue(actual.isActual());
		assertTrue(actual.isPerEstat());
		// El refer torna a Revisió; el desfer de dades posterior no canvia d'estat
		assertEquals(List.of(desferDades, refer), actual.getOperacions());
		// El desfer del canvi a Revisió torna a Inici
		assertEquals(List.of(desfer), files.get(1).getTasca().getOperacions());
		// L'intent fallit no canvia d'estat
		RegistreVista.Tasca primeraRevisio = files.get(2).getTasca();
		assertEquals(List.of(fallit, revisio), primeraRevisio.getOperacions());
		assertTrue(primeraRevisio.isError());
		assertFalse(primeraRevisio.isActual());
		// El canvi a l'estat inicial inclòs a l'inici obre l'estada
		assertEquals(List.of(modificar, iniciar), files.get(3).getTasca().getOperacions());
		assertNull(files.get(4).getTasca().getNomEstat());
		assertEquals(List.of(modificarAbans), files.get(4).getTasca().getOperacions());
	}

	@Test
	void senseOperacionsNoHiHaFiles() {
		assertTrue(RegistreVista.perEstats(Collections.<ExpedientLogDto>emptyList()).isEmpty());
	}

	private static List<String> noms(List<RegistreVista.Fila> files) {
		List<String> noms = new ArrayList<String>();
		for (RegistreVista.Fila fila : files) {
			String nom = fila.getTasca().getNomEstat();
			noms.add(nom != null ? nom : "(sense)");
		}
		return noms;
	}

	private static List<ExpedientLogDto> mesRecentPrimer(ExpedientLogDto... logs) {
		List<ExpedientLogDto> llista = new ArrayList<ExpedientLogDto>(List.of(logs));
		Collections.reverse(llista);
		return llista;
	}

	private static ExpedientLogDto log(long id, String accioTipus, String accioParams, String resumCanvis) {
		ExpedientLogDto log = new ExpedientLogDto();
		log.setId(id);
		log.setData(new Date(id * 1000L));
		log.setUsuari("usuari1");
		log.setAccioTipus(accioTipus);
		log.setAccioParams(accioParams);
		log.setResumCanvis(resumCanvis);
		log.setResultat("OK");
		return log;
	}
}
