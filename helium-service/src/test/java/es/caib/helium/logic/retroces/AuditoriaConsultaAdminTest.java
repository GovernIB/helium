package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import es.caib.helium.commons.dto.AuditoriaConsultaElementEnumDto;
import es.caib.helium.commons.dto.PermisDto;
import es.caib.helium.commons.dto.PrincipalTipusEnumDto;
import es.caib.helium.commons.utils.EntornActual;
import es.caib.helium.persistence.entity.Entorn;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.AuditoriaConsultaRepository;

/**
 * Registre de consultes ({@link AuditoriaConsultaHelper}: activació per tipus i finestra de repetició) i resum dels
 * paràmetres de les accions d'administració ({@link AuditoriaAdminHelper}).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class AuditoriaConsultaAdminTest {

	@Mock
	private RetrocesConfig config;
	@Mock
	private AuditoriaConsultaRepository auditoriaConsultaRepository;
	@Mock
	private org.springframework.transaction.PlatformTransactionManager transactionManager;

	@InjectMocks
	private AuditoriaConsultaHelper consultes;

	private Expedient expedient;

	@BeforeEach
	void setUp() {
		ExpedientTipus tipus = new ExpedientTipus();
		tipus.setId(10L);
		Entorn entorn = new Entorn();
		entorn.setId(3L);
		expedient = new Expedient();
		expedient.setId(7L);
		expedient.setTipus(tipus);
		expedient.setEntorn(entorn);
		expedient.setNumero("EXP-7");
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("usuari1", null));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
		EntornActual.setEntornId(null);
	}

	@Test
	void nomesRegistraElsTipusAmbElRegistreActiu() {
		when(config.isAuditoriaConsultes(any())).thenReturn(false);
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DADES, null, null);
		assertEquals(0, consultes.pendents());

		when(config.isAuditoriaConsultes(any())).thenReturn(true);
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DADES, null, null);
		assertEquals(1, consultes.pendents());
	}

	@Test
	void unaConsultaRepetidaDinsLaFinestraNomesEsRegistraUnCop() {
		when(config.isAuditoriaConsultes(any())).thenReturn(true);
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, "1", "DOC1");
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, "1", "DOC1");
		assertEquals(1, consultes.pendents());
		// Un altre element o un altre document sí
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, "2", "DOC2");
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DADES, null, null);
		assertEquals(3, consultes.pendents());
		// Un altre usuari també
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("usuari2", null));
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, "1", "DOC1");
		assertEquals(4, consultes.pendents());
	}

	@Test
	void unLotQueNoEsPotDesarTornaALaCua() {
		when(config.isAuditoriaConsultes(any())).thenReturn(true);
		when(transactionManager.getTransaction(any()))
				.thenReturn(new org.springframework.transaction.support.SimpleTransactionStatus());
		when(auditoriaConsultaRepository.saveAll(any()))
				.thenThrow(new IllegalStateException("BD no disponible"))
				.thenReturn(java.util.List.of());
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DADES, null, null);
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DOCUMENT, "1", "DOC1");

		consultes.escriure();
		assertEquals(2, consultes.pendents());

		consultes.escriure();
		assertEquals(0, consultes.pendents());
		org.mockito.Mockito.verify(auditoriaConsultaRepository, org.mockito.Mockito.times(2)).saveAll(any());
	}

	@Test
	void unErrorNoImpedeixLaConsulta() {
		when(config.isAuditoriaConsultes(any())).thenThrow(new IllegalStateException("BD"));
		consultes.registrar(expedient, AuditoriaConsultaElementEnumDto.DADES, null, null);
		assertEquals(0, consultes.pendents());
	}

	@Test
	void identificaElsMetodesQueModifiquen() {
		assertTrue(AuditoriaAdminHelper.esEscriptura("create"));
		assertTrue(AuditoriaAdminHelper.esEscriptura("permisUpdate"));
		assertTrue(AuditoriaAdminHelper.esEscriptura("definicioProcesDesplegar"));
		assertTrue(AuditoriaAdminHelper.esEscriptura("importar"));
		assertFalse(AuditoriaAdminHelper.esEscriptura("findAmbId"));
		assertFalse(AuditoriaAdminHelper.esEscriptura("permisFindAll"));
	}

	@Test
	void senseTipusNiEntornAlsParametresAgafaLEntornActual() {
		EntornActual.setEntornId(3L);
		// Esborrar per id: cap paràmetre identifica el tipus ni l'entorn
		AuditoriaAdminHelper.Ambit ambit = new AuditoriaAdminHelper.Ambit();
		ambit.afegir("EnumeracioServiceImpl", "enumeracioId", 152L);
		ambit.completar(null, null);
		assertEquals(3L, ambit.entornId);
		assertNull(ambit.tipusId);

		// Si els paràmetres en diuen l'entorn, preval
		AuditoriaAdminHelper.Ambit explicit = new AuditoriaAdminHelper.Ambit();
		explicit.afegir("EnumeracioServiceImpl", "entornId", 1L);
		explicit.completar(null, null);
		assertEquals(1L, explicit.entornId);
	}

	@Test
	void resumeixElsParametresSenseContinguts() {
		assertEquals("5", AuditoriaAdminHelper.resum(5L));
		assertEquals("3 bytes", AuditoriaAdminHelper.resum(new byte[3]));
		assertNull(AuditoriaAdminHelper.resum(new Object()));
		String llarg = "x".repeat(300);
		assertTrue(AuditoriaAdminHelper.resum(llarg).length() < 110);

		PermisDto permis = new PermisDto();
		permis.setPrincipalTipus(PrincipalTipusEnumDto.USUARI);
		permis.setPrincipalNom("anna");
		permis.setRead(true);
		permis.setAdministration(true);
		String text = AuditoriaAdminHelper.resum(permis);
		assertTrue(text.contains("USUARI anna"), text);
		assertTrue(text.contains("read"), text);
		assertTrue(text.contains("administration"), text);
		assertFalse(text.contains("write"), text);
	}

}
