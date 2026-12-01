package es.caib.helium.logic.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.codahale.metrics.MetricRegistry;

import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.commons.dto.TascaDadaDto;
import es.caib.helium.logic.helper.DocumentHelperV3;
import es.caib.helium.logic.helper.ExpedientDadaHelper;
import es.caib.helium.logic.helper.ExpedientDocumentHelper;
import es.caib.helium.logic.helper.ExpedientHelper;
import es.caib.helium.logic.helper.ExpedientLoggerHelper;
import es.caib.helium.logic.helpers.MesuresTemporalsHelper;
import es.caib.helium.logic.helper.TascaHelper;
import es.caib.helium.logic.helper.VariableHelper;
import es.caib.helium.logic.intf.service.WorkflowEngineApi;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientTasca;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.ExpedientTascaRepository;
import es.caib.helium.persistence.repository.RegistreRepository;
import es.caib.helium.persistence.repository.TascaRepository;
import es.caib.helium.persistence.repository.TerminiIniciatRepository;

/**
 * En completar una tasca, les dades del formulari passen a les dades del procés abans que el motor continuï (els
 * handlers, les activitats de crida i les expressions que s'executen de forma síncrona les han de veure), i no es
 * passen com a variables del motor.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class TascaServiceImplCompletarTest {

	private static final String TASCA_ID = "t1";
	private static final String PROCES_ID = "p1";

	@Mock
	private TascaHelper tascaHelper;
	@Mock
	private ExpedientHelper expedientHelper;
	@Mock
	private MesuresTemporalsHelper mesuresTemporalsHelper;
	@Spy
	private MetricRegistry metricRegistry = new MetricRegistry();
	@Mock
	private ExpedientLoggerHelper expedientLoggerHelper;
	@Mock
	private WorkflowEngineApi workflowEngineApi;
	@Mock
	private ExpedientTascaRepository expedientTascaRepository;
	@Mock
	private VariableHelper variableHelper;
	@Mock
	private ExpedientDadaHelper expedientDadaHelper;
	@Mock
	private DocumentHelperV3 documentHelper;
	@Mock
	private ExpedientDocumentHelper expedientDocumentHelper;
	@Mock
	private TerminiIniciatRepository terminiIniciatRepository;
	@Mock
	private TascaRepository tascaRepository;
	@Mock
	private RegistreRepository registreRepository;
	@InjectMocks
	private TascaServiceImpl tascaService;

	private Expedient expedient;

	@BeforeEach
	void preparar() {
		SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("usuari", null));
		expedient = new Expedient();
		Entorn entorn = new Entorn();
		entorn.setCodi("entorn");
		expedient.setEntorn(entorn);
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setCodi("tipus");
		expedient.setTipus(tipus);

		WTaskInstance task = mock(WTaskInstance.class);
		when(task.getId()).thenReturn(TASCA_ID);
		when(task.getProcessInstanceId()).thenReturn(PROCES_ID);
		when(tascaHelper.getTascaComprovacionsTramitacio(TASCA_ID, true, true)).thenReturn(task);
		when(tascaHelper.isTascaValidada(task)).thenReturn(true);
		when(tascaHelper.isDocumentsComplet(task)).thenReturn(true);
		when(tascaHelper.isSignaturesComplet(task)).thenReturn(true);
		when(workflowEngineApi.getTaskById(TASCA_ID)).thenReturn(task);
		when(expedientHelper.findExpedientByProcessInstanceId(PROCES_ID)).thenReturn(expedient);
		ExpedientLog log = mock(ExpedientLog.class);
		when(log.getExpedient()).thenReturn(expedient);
		when(expedientLoggerHelper.afegirLogExpedientPerTasca(eq(TASCA_ID), any(), any(), any(), any())).thenReturn(log);

		ExpedientTasca expedientTasca = mock(ExpedientTasca.class);
		when(expedientTasca.getExpedient()).thenReturn(expedient);
		when(expedientTascaRepository.findByTaskId(TASCA_ID)).thenReturn(expedientTasca);
		TascaDadaDto dada = new TascaDadaDto();
		dada.setVarCodi("dada");
		dada.setWriteTo(true);
		when(variableHelper.findDadesPerInstanciaTasca(task)).thenReturn(List.of(dada));
		when(expedientDadaHelper.getDadesValors(expedient, null, TASCA_ID)).thenReturn(Map.of("dada", "valor"));
	}

	@AfterEach
	void netejar() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void lesDadesDelFormulariPassenAlProcesAbansDeContinuarElMotor() {
		tascaService.completarMassiu(TASCA_ID, "sortida");

		InOrder ordre = inOrder(expedientDadaHelper, workflowEngineApi);
		ordre.verify(expedientDadaHelper).setDades(expedient, PROCES_ID, null, Map.of("dada", "valor"));
		ordre.verify(workflowEngineApi).endTaskInstance(eq(TASCA_ID), eq("sortida"), isNull());
	}

}
