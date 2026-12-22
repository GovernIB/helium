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

import es.caib.helium.commons.dto.AuditoriaAccioDto;

/**
 * Vista per estats de la pestanya Registre ({@link RegistreVista#perEstats}): estades de l'expedient en cada estat,
 * incloses les que provoquen un desfer i un refer.
 */
public class RegistreVistaTest {

	@Test
	void unaFilaPerEstadaAmbLesOperacionsFetesMentreHiEra() {
		// De la més antiga a la més recent
		AuditoriaAccioDto modificarAbans = log(1, "PROCES_VARIABLE_MODIFICAR", null, null);
		AuditoriaAccioDto iniciar = log(2, "EXPEDIENT_INICIAR", null, null);
		iniciar.getFills().add(log(3, "EXPEDIENT_ESTAT_CANVIAR", "Inici", null));
		AuditoriaAccioDto modificar = log(4, "PROCES_VARIABLE_MODIFICAR", null, "Dades: a");
		AuditoriaAccioDto revisio = log(5, "EXPEDIENT_ESTAT_CANVIAR", "Revisió", "Expedient: estat, estatsPrevis");
		AuditoriaAccioDto fallit = log(6, "EXPEDIENT_ESTAT_CANVIAR", "Tancat", null);
		fallit.setResultat("ERROR");
		AuditoriaAccioDto desfer = log(7, "EXPEDIENT_RETROCEDIR", "5", "Expedient: estat, estatsPrevis");
		AuditoriaAccioDto refer = log(8, "EXPEDIENT_REFER", "7", "Expedient: estat, estatsPrevis");
		AuditoriaAccioDto desferDades = log(9, "EXPEDIENT_RETROCEDIR", "4", "Dades: a");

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
	void lesPassesDeLesEstadesPortenLObertura() {
		AuditoriaAccioDto iniciar = log(1, "EXPEDIENT_INICIAR", null, "Expedient: estat");
		iniciar.getFills().add(log(2, "EXPEDIENT_ESTAT_CANVIAR", "Inici", null));
		AuditoriaAccioDto revisio = log(3, "EXPEDIENT_ESTAT_CANVIAR", "Revisió", "Expedient: estat");
		revisio.setRetrocesEstat("RETROCEDIT");
		AuditoriaAccioDto modificar = log(4, "PROCES_VARIABLE_MODIFICAR", null, "Dades: a");
		AuditoriaAccioDto desfer = log(5, "EXPEDIENT_RETROCEDIR", "3", "Expedient: estat");

		List<RegistreVista.Fila> files = RegistreVista.perEstats(mesRecentPrimer(iniciar, revisio, modificar, desfer));

		RegistreVista.Passa actual = files.get(0).getPassa();
		assertEquals(RegistreVista.Passa.Tipus.ESTAT, actual.getTipus());
		assertEquals("Inici", actual.getEtiqueta());
		assertEquals(5L, actual.getObertura());
		assertTrue(actual.isActual());
		// L'estada a Revisió desapareix perquè se'n va desfer el canvi d'estat, encara que en quedi una modificació
		RegistreVista.Passa desfeta = files.get(1).getPassa();
		assertEquals(3L, desfeta.getObertura());
		assertEquals("4,3", desfeta.getOps());
		assertTrue(desfeta.isRetrocedida());
		assertFalse(desfeta.isActual());
		assertEquals(1L, files.get(2).getPassa().getObertura());
	}

	@Test
	void lesPassesDeLaVistaDetalladaSegonsLOperacio() {
		AuditoriaAccioDto iniciar = log(1, "EXPEDIENT_INICIAR", null, null);
		iniciar.getFills().add(log(2, "EXPEDIENT_ESTAT_CANVIAR", "Inici", null));
		AuditoriaAccioDto completar = log(3, "TASCA_COMPLETAR", null, null);
		completar.setDescripcio("Revisar");
		AuditoriaAccioDto fallit = log(4, "EXPEDIENT_ESTAT_CANVIAR", "Tancat", null);
		fallit.setResultat("ERROR");

		List<RegistreVista.Grup> grups = RegistreVista.agrupar(
				mesRecentPrimer(iniciar, completar, fallit),
				Collections.emptyList(),
				"p1",
				RegistreVista.Vista.UNICA,
				RegistreVista.Agrupacio.DETALL);

		List<RegistreVista.Fila> files = grups.get(0).getFiles();
		assertEquals(RegistreVista.Passa.Tipus.OPERACIO, files.get(0).getPassa().getTipus());
		assertTrue(files.get(0).getPassa().isError());
		assertEquals(RegistreVista.Passa.Tipus.TASCA, files.get(1).getPassa().getTipus());
		assertEquals("Revisar", files.get(1).getPassa().getEtiqueta());
		assertEquals(3L, files.get(1).getPassa().getObertura());
		assertEquals(RegistreVista.Passa.Tipus.INICI, files.get(2).getPassa().getTipus());
		assertEquals("Inici", files.get(2).getPassa().getEtiqueta());
	}

	@Test
	void lOrdreAscendentGiraLesFilesILesOperacionsDeCadaFila() {
		AuditoriaAccioDto iniciar = log(1, "EXPEDIENT_INICIAR", null, null);
		iniciar.getFills().add(log(2, "EXPEDIENT_ESTAT_CANVIAR", "Inici", null));
		AuditoriaAccioDto modificar = log(3, "PROCES_VARIABLE_MODIFICAR", null, "Dades: a");
		AuditoriaAccioDto revisio = log(4, "EXPEDIENT_ESTAT_CANVIAR", "Revisió", null);

		List<RegistreVista.Fila> files = RegistreVista.ordenarFiles(
				RegistreVista.perEstats(mesRecentPrimer(iniciar, modificar, revisio)),
				RegistreVista.Ordre.ASC);

		assertEquals("Inici", files.get(0).getTasca().getNomEstat());
		assertEquals(1L, files.get(0).getTasca().getOperacions().get(0).getId());
		assertEquals(3L, files.get(0).getTasca().getOperacions().get(1).getId());
		assertEquals("Revisió", files.get(1).getTasca().getNomEstat());
		// Els fills de l'operació conserven el seu ordre
		assertEquals(2L, files.get(0).getTasca().getOperacions().get(0).getFills().get(0).getId());
	}

	@Test
	void laTascaInicialCompletadaEnIniciarEsMostraComATasca() {
		AuditoriaAccioDto iniciar = log(1, "EXPEDIENT_INICIAR", null, "Dades: a");
		AuditoriaAccioDto completarInicial = log(2, "TASCA_COMPLETAR", null, null);
		completarInicial.setTargetTasca(true);
		completarInicial.setTargetId("t1");
		completarInicial.setDescripcio("Sol·licitud");
		iniciar.getFills().add(completarInicial);
		AuditoriaAccioDto modificar = log(3, "PROCES_VARIABLE_MODIFICAR", null, "Dades: b");

		assertEquals("Sol·licitud", iniciar.getTascaInicial());
		assertNull(modificar.getTascaInicial());

		List<RegistreVista.Grup> perTasques = RegistreVista.agrupar(
				mesRecentPrimer(iniciar, modificar),
				Collections.emptyList(),
				"p1",
				RegistreVista.Vista.UNICA,
				RegistreVista.Agrupacio.TASQUES);
		RegistreVista.Tasca tasca = perTasques.get(0).getFiles().get(1).getTasca();
		assertEquals("Sol·licitud", tasca.getNom());
		assertTrue(tasca.isCompletada());
		assertEquals(1L, tasca.getOperacions().get(0).getId());

		List<RegistreVista.Grup> detall = RegistreVista.agrupar(
				mesRecentPrimer(iniciar, modificar),
				Collections.emptyList(),
				"p1",
				RegistreVista.Vista.UNICA,
				RegistreVista.Agrupacio.DETALL);
		RegistreVista.Passa inici = detall.get(0).getFiles().get(1).getPassa();
		assertEquals(RegistreVista.Passa.Tipus.INICI, inici.getTipus());
		assertEquals("Sol·licitud", inici.getEtiqueta());
	}

	@Test
	void senseOperacionsNoHiHaFiles() {
		assertTrue(RegistreVista.perEstats(Collections.<AuditoriaAccioDto>emptyList()).isEmpty());
	}

	private static List<String> noms(List<RegistreVista.Fila> files) {
		List<String> noms = new ArrayList<String>();
		for (RegistreVista.Fila fila : files) {
			String nom = fila.getTasca().getNomEstat();
			noms.add(nom != null ? nom : "(sense)");
		}
		return noms;
	}

	private static List<AuditoriaAccioDto> mesRecentPrimer(AuditoriaAccioDto... logs) {
		List<AuditoriaAccioDto> llista = new ArrayList<AuditoriaAccioDto>(List.of(logs));
		Collections.reverse(llista);
		return llista;
	}

	private static AuditoriaAccioDto log(long id, String accioTipus, String accioParams, String resumCanvis) {
		AuditoriaAccioDto log = new AuditoriaAccioDto();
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
