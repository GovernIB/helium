package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.persistence.entity.RetrocesEnCurs;
import es.caib.helium.persistence.repository.RetrocesEnCursRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RetrocesEnCursHelperTest {

	@Mock
	private RetrocesEnCursRepository repository;
	@Mock
	private PlatformTransactionManager transactionManager;

	@InjectMocks
	private RetrocesEnCursHelper helper;

	@AfterEach
	void netejar() {
		helper.desmarcar(1L);
	}

	@Test
	void unaltreRetrocesEnCursImpedeixModificarLExpedient() {
		when(repository.findVigent(eq(1L), any(Date.class))).thenReturn(marca());
		ValidacioException ex = assertThrows(ValidacioException.class, () -> helper.comprovar(1L));
		assertTrue(ex.getMessage().contains("retrocés en curs"));
		assertTrue(ex.getMessage().contains("u1"));
	}

	@Test
	void senseMarcaEsPotModificar() {
		assertDoesNotThrow(() -> helper.comprovar(1L));
	}

	@Test
	void elMateixRetrocesSiQueModificaLExpedientIEnAcabarTreuLaMarca() {
		helper.marcar(1L, "u1");
		verify(repository).esborrarCaducada(eq(1L), any(Date.class));
		verify(repository).saveAndFlush(any(RetrocesEnCurs.class));
		when(repository.findVigent(eq(1L), any(Date.class))).thenReturn(marca());
		assertDoesNotThrow(() -> helper.comprovar(1L));

		helper.desmarcar(1L);
		verify(repository).esborrar(1L);
		assertThrows(ValidacioException.class, () -> helper.comprovar(1L));
	}

	@Test
	void noEsPotComencarUnSegonRetrocesDelMateixExpedient() {
		when(repository.saveAndFlush(any(RetrocesEnCurs.class))).thenThrow(new DataIntegrityViolationException("pk"));
		when(repository.findVigent(eq(1L), any(Date.class))).thenReturn(marca());
		ValidacioException ex = assertThrows(ValidacioException.class, () -> helper.marcar(1L, "u2"));
		assertTrue(ex.getMessage().contains("ja té un retrocés en curs"));
		// No és seu: no la pot treure ni l'eximeix de la comprovació
		assertThrows(ValidacioException.class, () -> helper.comprovar(1L));
		verify(repository, never()).esborrar(1L);
	}

	private static RetrocesEnCurs marca() {
		RetrocesEnCurs marca = new RetrocesEnCurs();
		marca.setExpedientId(1L);
		marca.setUsuari("u1");
		marca.setDataInici(new Date());
		return marca;
	}
}
