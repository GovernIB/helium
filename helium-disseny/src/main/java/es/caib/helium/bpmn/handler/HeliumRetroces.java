package es.caib.helium.bpmn.handler;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declara què passa amb els efectes d'un handler que no implementa {@link HeliumBpmnHandlerRetrocedible} quan es
 * retrocedeix l'expedient. Sense aquesta anotació, Helium no sap si el handler fa crides externes i la
 * previsualització del retrocés en mostra un avís.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface HeliumRetroces {

	Tipus value();

	enum Tipus {
		/** Només modifica dades de Helium (que el retrocés restaura): no cal fer res. */
		SENSE_EFECTES_EXTERNS,
		/**
		 * Té efectes externs que no es poden desfer (p. ex. una notificació o un registre de sortida): no es pot
		 * retrocedir per sobre de l'operació sense forçar-ho (amb permís d'administració).
		 */
		NO_RETROCEDIBLE
	}

}
