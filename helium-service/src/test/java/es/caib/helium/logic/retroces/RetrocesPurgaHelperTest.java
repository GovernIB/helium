package es.caib.helium.logic.retroces;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Calendar;
import java.util.TimeZone;

import org.junit.jupiter.api.Test;

/**
 * Purga del retrocés ({@link RetrocesPurgaHelper}).
 */
public class RetrocesPurgaHelperTest {

	/** La data de tall "sense límit" ha de ser vàlida per a Oracle (any màxim 9999). */
	@Test
	void laDataSenseLimitEsValidaPerOracle() {
		Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
		calendar.setTime(RetrocesPurgaHelper.senseLimit());
		assertEquals(9999, calendar.get(Calendar.YEAR));
	}

}
