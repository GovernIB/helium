package es.caib.helium.intellij;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.junit.Test;

public class LectorBpmnTest {

	@Test
	public void llegeixLaClauElNomIElsHandlers() {
		LectorBpmn.Proces proces = LectorBpmn.llegir(bpmn(""
				+ "<bpmn:process id=\"pool\" isExecutable=\"false\"/>"
				+ "<bpmn:process id=\"alta\" name=\"Alta d'expedient\" isExecutable=\"true\">"
				+ "  <bpmn:serviceTask id=\"t1\" implementation=\"http://www.caib.es/helium/bpmn/handler\">"
				+ "    <bpmn:extensionElements><helium:handler classe=\"es.limit.lic.AltaHandler\">"
				+ "      <helium:parametre nom=\"x\" valor=\"1\"/></helium:handler></bpmn:extensionElements>"
				+ "  </bpmn:serviceTask>"
				+ "  <bpmn:serviceTask id=\"t2\"><bpmn:extensionElements>"
				+ "    <helium:handler classe=\"es.caib.helium.disseny.handler.ExpedientIniciarHandler\"/>"
				+ "  </bpmn:extensionElements></bpmn:serviceTask>"
				+ "  <bpmn:serviceTask id=\"t3\"><bpmn:extensionElements>"
				+ "    <helium:handler expressio=\"${handlerBean}\"/></bpmn:extensionElements></bpmn:serviceTask>"
				+ "  <bpmn:serviceTask id=\"t4\" flowable:class=\"es.limit.lic.AnticHandler\"/>"
				+ "  <bpmn:userTask id=\"t5\"><bpmn:extensionElements>"
				+ "    <flowable:taskListener event=\"create\" class=\"no.es.flowable.Ns\" flowable:class=\"es.limit.lic.Listener\"/>"
				+ "  </bpmn:extensionElements></bpmn:userTask>"
				+ "</bpmn:process>"));

		assertEquals("alta", proces.clau());
		assertEquals("Alta d'expedient", proces.nom());
		assertEquals(Set.of("es.limit.lic.AltaHandler", "es.caib.helium.disseny.handler.ExpedientIniciarHandler",
				"es.limit.lic.AnticHandler", "es.limit.lic.Listener"), proces.classes());
	}

	@Test
	public void senseNomNiProcessosExecutablesAgafaElPrimer() {
		LectorBpmn.Proces proces = LectorBpmn.llegir(bpmn("<bpmn:process id=\"unic\" isExecutable=\"false\"/>"));
		assertEquals("unic", proces.clau());
		assertNull(proces.nom());
	}

	@Test
	public void rebutjaElQueNoEsUnBpmn() {
		assertThrows(IllegalArgumentException.class, () -> LectorBpmn.llegir("no és xml".getBytes(StandardCharsets.UTF_8)));
		assertThrows(IllegalArgumentException.class, () -> LectorBpmn.llegir(bpmn("")));
		// Sense DTD (entitats externes)
		assertThrows(IllegalArgumentException.class, () -> LectorBpmn.llegir((
				"<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
						+ "<x>&e;</x>").getBytes(StandardCharsets.UTF_8)));
	}

	static byte[] bpmn(String processos) {
		return ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
				+ "<bpmn:definitions xmlns:bpmn=\"http://www.omg.org/spec/BPMN/20100524/MODEL\""
				+ " xmlns:helium=\"http://www.caib.es/helium/bpmn\" xmlns:flowable=\"http://flowable.org/bpmn\""
				+ " id=\"d\" targetNamespace=\"http://bpmn.io/schema/bpmn\">"
				+ processos
				+ "</bpmn:definitions>").getBytes(StandardCharsets.UTF_8);
	}

}
