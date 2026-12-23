package es.caib.helium.logic.helper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.commons.dto.AccioTipusEnumDto;
import es.caib.helium.commons.dto.ExpedientTipusTipusEnumDto;
import es.caib.helium.logic.intf.bpmn.ExecucioHandler;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.logic.retroces.RetrocesHelper;
import es.caib.helium.persistence.entity.Accio;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;

/**
 * Accions script: també en els tipus per estats, l'script s'executa amb el context d'execució obert i se'n desa el
 * {@code scriptRetroces} com a compensació (amb les dades que l'script hagi desat amb {@code setDadaRetroces}).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExpedientHelperAccioScriptTest {

	@Mock private WorkflowEngineApi workflowEngineApi;
	@Mock private RetrocesHelper retrocesHelper;
	@InjectMocks private ExpedientHelper expedientHelper;

	@Test
	void lesAccionsScriptDelsTipusPerEstatsDesenElRetroces() {
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setTipus(ExpedientTipusTipusEnumDto.ESTAT);
		Expedient expedient = new Expedient();
		expedient.setId(7L);
		expedient.setTipus(tipus);
		expedient.setProcessInstanceId("PI-7");
		Accio accio = new Accio();
		accio.setId(3L);
		accio.setCodi("enviar");
		accio.setTipus(AccioTipusEnumDto.SCRIPT);
		accio.setScript("heliumApi.setDadaRetroces('id', '42')");
		accio.setScriptRetroces("cancelar(dadesRetroces.get('id'))");
		// L'script desa una dada de retrocés dins el context d'execució
		doAnswer(inv -> {
			ExecucioHandler.actual().setDadaRetroces("id", "42");
			return null;
		}).when(workflowEngineApi).evaluateScript(any(HeliumApi.class), eq(accio.getScript()));

		expedientHelper.executarAccio(null, accio, expedient);

		verify(retrocesHelper).scriptExecutat(expedient, 3L, "enviar", true, "PI-7", Map.of("id", "42"));
	}

}
