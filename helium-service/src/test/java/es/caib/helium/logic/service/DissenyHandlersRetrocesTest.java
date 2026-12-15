package es.caib.helium.logic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import javassist.ClassPool;
import javassist.CtClass;
import javassist.bytecode.AnnotationsAttribute;
import javassist.bytecode.ConstPool;
import javassist.bytecode.annotation.Annotation;
import javassist.bytecode.annotation.EnumMemberValue;

/** Mode de retrocés dels handlers propis llegit del bytecode dels recursos. */
public class DissenyHandlersRetrocesTest {

	private final ClassPool pool = new ClassPool(false);

	private CtClass classe(String nom, String pare, String... interficies) throws Exception {
		CtClass ct = pool.makeClass(nom);
		ct.getClassFile2().setSuperclass(pare);
		ct.getClassFile2().setInterfaces(interficies);
		return ct;
	}

	private void anotar(CtClass ct, String valor) {
		ConstPool cp = ct.getClassFile2().getConstPool();
		AnnotationsAttribute atribut = new AnnotationsAttribute(cp, AnnotationsAttribute.visibleTag);
		Annotation anotacio = new Annotation("es.caib.helium.bpmn.handler.HeliumRetroces", cp);
		EnumMemberValue v = new EnumMemberValue(cp);
		v.setType("es.caib.helium.bpmn.handler.HeliumRetroces$Tipus");
		v.setValue(valor);
		anotacio.addMemberValue("value", v);
		atribut.addAnnotation(anotacio);
		ct.getClassFile2().addAttribute(atribut);
	}

	@Test
	void retrocedibleTambePerUnaBaseAbstracta() throws Exception {
		classe("p.Base", "java.lang.Object", "es.caib.helium.bpmn.HeliumBpmnHandlerRetrocedible");
		classe("p.H", "p.Base");
		assertEquals("RETROCEDIBLE", DissenyServiceImpl.modeRetroces(pool, "p.H"));
	}

	@Test
	void anotacioHeretadaIDesconegut() throws Exception {
		anotar(classe("p.Base2", "java.lang.Object", "es.caib.helium.bpmn.HeliumBpmnHandler"), "NO_RETROCEDIBLE");
		classe("p.H2", "p.Base2");
		assertEquals("NO_RETROCEDIBLE", DissenyServiceImpl.modeRetroces(pool, "p.H2"));
		anotar(classe("p.H3", "java.lang.Object"), "SENSE_EFECTES_EXTERNS");
		assertEquals("SENSE_EFECTES_EXTERNS", DissenyServiceImpl.modeRetroces(pool, "p.H3"));
		classe("p.H4", "java.lang.Object", "es.caib.helium.bpmn.HeliumBpmnHandler");
		assertNull(DissenyServiceImpl.modeRetroces(pool, "p.H4"));
	}
}
