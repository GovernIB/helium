package es.caib.helium.bpmn.handler;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;

/**
 * Handler que sap desfer els seus efectes externs (crides a serveis, Portafirmes, l'Arxiu...) quan es retrocedeix
 * l'expedient.
 *
 * <p>Dins {@link #execute(HeliumApi)}, el handler desa el que necessitarà per desfer amb
 * {@link HeliumApi#setDadaRetroces(String, String)} (p. ex. l'identificador de la petició creada). En retrocedir,
 * Helium crea una instància nova del handler, li injecta els mateixos paràmetres (ja avaluats) i crida
 * {@link #retrocedir(HeliumApi, DadesRetroces)}. Les dades de l'expedient les restaura Helium: aquí només s'han de
 * desfer els efectes externs.</p>
 *
 * <p>La {@link HeliumApi} que rep {@code retrocedir} és de només lectura: no pot escriure dades, perquè la
 * restauració posterior les sobreescriuria. Sí que pot crear, modificar i eliminar interessats, que Helium no
 * restaura.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface HeliumBpmnHandlerRetrocedible extends HeliumBpmnHandler {

	/**
	 * Desfà els efectes externs d'una execució anterior del handler. Ha de ser idempotent:
	 * {@link DadesRetroces#getClauIdempotencia()} és única per execució i no canvia entre reintents.
	 *
	 * @throws HeliumHandlerException si no es poden desfer: el retrocés s'atura i l'operació queda parcial.
	 */
	void retrocedir(HeliumApi heliumApi, DadesRetroces dades) throws HeliumHandlerException;

}
