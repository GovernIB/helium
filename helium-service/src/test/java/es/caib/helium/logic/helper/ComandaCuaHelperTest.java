package es.caib.helium.logic.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import es.caib.comanda.model.management.Tasca;
import es.caib.helium.persistence.entity.ComandaPendent;
import es.caib.helium.persistence.entity.ComandaPendent.Operacio;
import es.caib.helium.persistence.repository.ComandaPendentRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ComandaCuaHelperTest {

	@Mock
	private ComandaPendentRepository repository;
	@Mock
	private ComandaHelper comandaHelper;
	@Mock
	private PlatformTransactionManager transactionManager;
	@InjectMocks
	private ComandaCuaHelper helper;

	private final AtomicLong ids = new AtomicLong();
	private final List<ComandaPendent> desades = new ArrayList<>();

	@BeforeEach
	void preparar() {
		when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
		when(repository.save(any())).thenAnswer(i -> {
			ComandaPendent fila = i.getArgument(0);
			fila.setId(ids.incrementAndGet());
			desades.add(fila);
			return fila;
		});
		when(repository.deleteEnviat(anyLong(), anyInt())).thenReturn(1);
	}

	@AfterEach
	void netejar() {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.clearSynchronization();
		}
		TransactionSynchronizationManager.unbindResourceIfPossible(clau());
	}

	@Test
	void dinsUnaTransaccioNomesEsDesaElDarrerEstatDeCadaTascaINoEsCridaComanda() throws Exception {
		TransactionSynchronizationManager.initSynchronization();
		helper.encuarDesar("t1", tasca("t1", "primer"));
		helper.encuarDesar("t1", tasca("t1", "segon"));
		helper.encuarEsborrar("t2");

		assertEquals(2, desades.size());
		ComandaPendent t1 = desades.get(0);
		assertEquals(Operacio.DESAR, t1.getOperacio());
		assertTrue(t1.getDades().contains("segon"));
		assertEquals(1, t1.getVersio());
		assertEquals(Operacio.ESBORRAR, desades.get(1).getOperacio());
		assertNull(desades.get(1).getDades());
		assertEquals(1, TransactionSynchronizationManager.getSynchronizations().size());
		verify(comandaHelper, never()).desarTasques(any());
	}

	@Test
	void siLaTransaccioEsDesfaNoSEnviaRes() throws Exception {
		TransactionSynchronizationManager.initSynchronization();
		helper.encuarDesar("t1", tasca("t1", "x"));
		for (TransactionSynchronization s : TransactionSynchronizationManager.getSynchronizations()) {
			s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
		}
		Thread.sleep(200);
		verify(repository, never()).findPendents(any(), any());
	}

	@Test
	void sEnviaEnLotsUnaSolaVegadaPerTascaIEsborraLesFilesResoltes() throws Exception {
		List<ComandaPendent> files = new ArrayList<>();
		for (int i = 0; i < 60; i++) {
			files.add(fila(i + 1, "t" + i, Operacio.DESAR, json("t" + i, "v1")));
		}
		// Una fila més recent de t0: substitueix l'anterior
		files.add(fila(100, "t0", Operacio.DESAR, json("t0", "v2")));
		files.add(fila(101, "t-esborrar", Operacio.ESBORRAR, null));

		assertEquals(62, helper.enviar(files));

		@SuppressWarnings({"unchecked", "rawtypes"})
		ArgumentCaptor<List<Tasca>> lots = ArgumentCaptor.forClass((Class) List.class);
		verify(comandaHelper, times(2)).desarTasques(lots.capture());
		assertEquals(50, lots.getAllValues().get(0).size());
		assertEquals(10, lots.getAllValues().get(1).size());
		Tasca t0 = lots.getAllValues().get(0).get(0);
		assertEquals("t0", t0.getIdentificador());
		assertEquals("v2", t0.getNom());
		verify(comandaHelper).esborrarTasca("t-esborrar");
		verify(repository).deleteEnviat(1L, 0);
		verify(repository).deleteEnviat(100L, 0);
	}

	@Test
	void unErrorDeComandaDeixaLesFilesPerReintentarAmbEsperaCreixent() throws Exception {
		doThrow(new IllegalStateException("HTTP 503")).when(comandaHelper).desarTasques(any());
		ComandaPendent fila = fila(7, "t7", Operacio.DESAR, json("t7", "x"));
		fila.setIntents(2);

		long abans = System.currentTimeMillis();
		assertEquals(0, helper.enviar(Arrays.asList(fila)));

		ArgumentCaptor<Date> proper = ArgumentCaptor.forClass(Date.class);
		verify(repository).marcarError(eq(7L), eq(0), proper.capture(), eq("HTTP 503"));
		long espera = proper.getValue().getTime() - abans;
		assertTrue(espera >= 4 * 60_000L - 1000 && espera <= 4 * 60_000L + 5000, "espera " + espera);
		verify(repository, never()).deleteEnviat(anyLong(), anyInt());
	}

	@Test
	void lEsperaEntreReintentsCreixFinsAUnaHora() {
		assertEquals(60_000L, ComandaCuaHelper.espera(1));
		assertEquals(120_000L, ComandaCuaHelper.espera(2));
		assertEquals(32 * 60_000L, ComandaCuaHelper.espera(6));
		assertEquals(60 * 60_000L, ComandaCuaHelper.espera(7));
		assertEquals(60 * 60_000L, ComandaCuaHelper.espera(30));
	}

	@Test
	void esborrarUnaTascaQueJaNoHiEsNoEsError() throws Exception {
		assertEquals(1, helper.enviar(Arrays.asList(fila(3, "t3", Operacio.ESBORRAR, null))));
		verify(repository, never()).marcarError(anyLong(), anyInt(), any(), anyString());
	}

	private static Object clau() {
		try {
			java.lang.reflect.Field f = ComandaCuaHelper.class.getDeclaredField("CLAU_TRANSACCIO");
			f.setAccessible(true);
			return f.get(null);
		} catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static Tasca tasca(String id, String nom) {
		return new Tasca().identificador(id).nom(nom);
	}

	private static String json(String id, String nom) throws Exception {
		return new es.caib.helium.logic.config.JacksonObjectMapperProvider().getContext(Tasca.class)
				.writeValueAsString(tasca(id, nom));
	}

	private static ComandaPendent fila(long id, String tascaId, Operacio operacio, String dades) {
		ComandaPendent fila = new ComandaPendent();
		fila.setId(id);
		fila.setTascaId(tascaId);
		fila.setOperacio(operacio);
		fila.setDades(dades);
		fila.setData(new Date());
		fila.setProperIntent(new Date());
		return fila;
	}

}
