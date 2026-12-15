package es.caib.helium.logic.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import es.caib.helium.commons.dto.RetrocesParametreEnumDto;
import es.caib.helium.logic.retroces.RetrocesConfig;
import es.caib.helium.persistence.entity.ExpedientTipus;

/** Paràmetres del retrocés i l'auditoria del tipus en importar-lo (els exporta {@code getExportacio}). */
@ExtendWith(MockitoExtension.class)
class ExpedientTipusImportacioRetrocesTest {

	@Mock
	private RetrocesConfig retrocesConfig;
	@InjectMocks
	private ExpedientTipusServiceImpl servei;

	@Test
	void elsParametresExportatsSubstitueixenElsDelTipusIElsNoValidsSOmeten() throws Exception {
		ExpedientTipus tipus = new ExpedientTipus();
		Map<String, String> exportats = new HashMap<>();
		exportats.put(RetrocesParametreEnumDto.VALOR_MAX_BYTES.getCodi(), "1000");
		exportats.put(RetrocesParametreEnumDto.LIMIT_DIES.getCodi(), "no és un número");
		exportats.put("es.caib.helium.retroces.desconegut", "x");
		when(retrocesConfig.desarTipus(any(), anyMap()))
				.thenReturn(Map.of(RetrocesParametreEnumDto.LIMIT_DIES.name(), "ENTER"))
				.thenReturn(Map.of());

		importar(tipus, exportats);

		@SuppressWarnings("unchecked")
		ArgumentCaptor<Map<String, String>> valors = ArgumentCaptor.forClass(Map.class);
		verify(retrocesConfig, times(2)).desarTipus(any(), valors.capture());
		List<Map<String, String>> crides = valors.getAllValues();
		// Tots els paràmetres per tipus (els que no hi són, a null: es treuen), per nom; cap de global ni de desconegut
		Map<String, String> darrera = crides.get(1);
		assertEquals("1000", darrera.get(RetrocesParametreEnumDto.VALOR_MAX_BYTES.name()));
		assertNull(darrera.get(RetrocesParametreEnumDto.LIMIT_DIES.name()));
		assertEquals(true, darrera.containsKey(RetrocesParametreEnumDto.LIMIT_OPERACIONS.name()));
		assertEquals(false, darrera.containsKey(RetrocesParametreEnumDto.ACTIU.name()));
	}

	@Test
	void unaExportacioAnteriorSenseParametresNoElsToca() throws Exception {
		importar(new ExpedientTipus(), null);
		verify(retrocesConfig, never()).desarTipus(any(), anyMap());
	}

	private void importar(ExpedientTipus tipus, Map<String, String> parametres) throws Exception {
		Method metode = ExpedientTipusServiceImpl.class.getDeclaredMethod("importarParametresRetroces", ExpedientTipus.class, Map.class);
		metode.setAccessible(true);
		metode.invoke(servei, tipus, parametres);
	}

}
