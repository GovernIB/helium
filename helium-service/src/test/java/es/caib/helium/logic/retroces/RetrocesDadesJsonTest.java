package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import es.caib.helium.logic.intf.bpmn.EstatMotorDto;
import es.caib.helium.persistence.entity.RetrocesOperacio;

/** Format JSON compacte de la informació de retrocés ({@link RetrocesDades}, {@link EstatMotorJson}). */
class RetrocesDadesJsonTest {

	@Test
	void elFormatCompacteConservaLesDadesINoEscriuElsValorsPerDefecte() throws Exception {
		RetrocesDades dades = new RetrocesDades();
		EstatMotorDto motor = new EstatMotorDto();
		motor.setVersio(EstatMotorDto.VERSIO_ACTUAL);
		EstatMotorDto.Instancia instancia = new EstatMotorDto.Instancia();
		instancia.setProcessInstanceId("pi1");
		instancia.setProcessDefinitionId("pd1");
		instancia.getActivitats().add("tascaA");
		instancia.getExecucions().add("ex1");
		EstatMotorDto.Tasca tasca = new EstatMotorDto.Tasca();
		tasca.setTaskId("t1");
		tasca.setTaskDefinitionKey("tascaA");
		tasca.setAssignee("usuari");
		instancia.getTasques().add(tasca);
		EstatMotorDto.MultiInstancia multi = new EstatMotorDto.MultiInstancia();
		multi.setActivitatId("mi");
		EstatMotorDto.InstanciaMultiinstancia im = new EstatMotorDto.InstanciaMultiinstancia();
		im.setIndex(2);
		im.setElementDesat(false);
		multi.getInstancies().add(im);
		instancia.getMultiinstancies().add(multi);
		motor.getInstancies().add(instancia);
		dades.setMotor(motor);
		dades.getOperacions().add(new RetrocesDades.OperacioAfectada(5L, RetrocesOperacio.Estat.DISPONIBLE, null));

		String json = RetrocesHelper.MAPPER.writeValueAsString(dades);
		for (String llarg : List.of("processInstanceId", "candidatsUsuaris", "candidatsGrups", "suspesa", "mouMotor",
				"deltes", "compensacions", "multiinstancies", "pareProcessInstanceId", "retrocesAccioIdAnterior")) {
			assertFalse(json.contains(llarg), "no s'escriu " + llarg + ": " + json);
		}
		assertTrue(json.contains("\"ed\":false"), "elementDesat=false sí que s'escriu: " + json);

		RetrocesDades llegides = RetrocesHelper.descomprimir(RetrocesHelper.comprimir(dades));
		EstatMotorDto.Instancia i = llegides.getMotor().getInstancia("pi1");
		assertEquals(EstatMotorDto.VERSIO_ACTUAL, llegides.getMotor().getVersio());
		assertEquals("pd1", i.getProcessDefinitionId());
		assertEquals(List.of("tascaA"), i.getActivitats());
		assertEquals("usuari", i.getTasques().get(0).getAssignee());
		assertTrue(i.getTasques().get(0).getCandidatsUsuaris().isEmpty());
		assertFalse(i.getMultiinstancies().get(0).getInstancies().get(0).isElementDesat());
		assertEquals(2, i.getMultiinstancies().get(0).getInstancies().get(0).getIndex());
		assertEquals(RetrocesOperacio.Estat.DISPONIBLE, llegides.getOperacions().get(0).getEstatAnterior());
		assertFalse(llegides.isMouMotor());
	}

	@Test
	void esLlegeixElFormatAntic() throws Exception {
		String antic = "{\"deltes\":[{\"t\":\"DADA\",\"c\":\"codi\",\"h\":\"x\"}],\"mouMotor\":true,"
				+ "\"operacions\":[{\"id\":7,\"estatAnterior\":\"RETROCEDIT\",\"retrocesLogIdAnterior\":9}],"
				+ "\"motor\":{\"versio\":3,\"instancies\":[{\"processInstanceId\":\"pi\",\"processDefinitionId\":\"pd\","
				+ "\"pareProcessInstanceId\":null,\"suspesa\":false,\"activitats\":[\"a\"],\"execucions\":[],"
				+ "\"multiinstancies\":[{\"activitatId\":\"mi\",\"instancies\":[{\"index\":1,\"activa\":true}]}],"
				+ "\"tasques\":[{\"taskId\":\"t\",\"taskDefinitionKey\":\"a\",\"nom\":\"A\",\"assignee\":null,"
				+ "\"candidatsUsuaris\":[\"u\"],\"candidatsGrups\":[]}]}]}}";
		RetrocesDades dades = RetrocesHelper.MAPPER.readValue(antic, RetrocesDades.class);
		assertEquals("codi", dades.getDeltes().get(0).getC());
		assertTrue(dades.isMouMotor());
		assertEquals(9L, dades.getOperacions().get(0).getRetrocesAccioIdAnterior());
		EstatMotorDto.Instancia i = dades.getMotor().getInstancia("pi");
		assertEquals("pd", i.getProcessDefinitionId());
		assertNull(i.getPareProcessInstanceId());
		assertEquals(List.of("u"), i.getTasques().get(0).getCandidatsUsuaris());
		// Sense elementDesat a la foto antiga: el valor per defecte (true).
		assertTrue(i.getMultiinstancies().get(0).getInstancies().get(0).isElementDesat());
		assertTrue(i.getMultiinstancies().get(0).getInstancies().get(0).isActiva());
	}

}
