package es.caib.helium.logic.helper;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.ws.rs.core.MediaType;

import com.fasterxml.jackson.jaxrs.json.JacksonJsonProvider;
import com.sun.jersey.api.client.config.ClientConfig;
import com.sun.jersey.api.client.config.DefaultClientConfig;
import es.caib.comanda.model.management.Prioritat;
import es.caib.comanda.model.management.Tasca;
import es.caib.comanda.model.management.TascaEstat;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.commons.config.PropertyConfig;
import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.logic.config.JacksonObjectMapperProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.sun.jersey.api.client.Client;
import com.sun.jersey.api.client.ClientResponse;
import com.sun.jersey.api.client.UniformInterfaceException;
import com.sun.jersey.api.client.filter.HTTPBasicAuthFilter;

import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.logic.intf.util.DatesUtils;

/**
 *
 * Helper de Comanda
 *
 * @author Limit Tecnologies <limit@limit.es>
 *
 */
@Slf4j
@Component
public class ComandaHelper {

	@Value("${" + PropertyConfig.PROP_COMANDA_API_URL + ":#{null}}")
	private String API_URL;
	@Value("${" + PropertyConfig.PROP_COMANDA_API_USER + ":#{null}}")
	private String API_USER;
	@Value("${" + PropertyConfig.PROP_COMANDA_API_PASSWORD + ":#{null}}")
	private String API_PASS;
	@Value("${" + PropertyConfig.PROP_BASE_URL + ":#{null}}")
	private String HELIUM_BASE_URL;
	@Value("${" + PropertyConfig.PROP_ENTORN_HELIUM + ":#{null}}")
	private String ENTORN;
	private final String APP_CODI = "HEL2";

	private Client client;

	@javax.annotation.Resource
	@org.springframework.context.annotation.Lazy
	private ComandaCuaHelper comandaCuaHelper;

	public Tasca getTasca(String tascaId) throws UniformInterfaceException, InterruptedException, ExecutionException {
		ClientResponse response = getClient()
								.resource(API_URL + "/tasques/v1/" + tascaId)
								.queryParam("appCodi", APP_CODI)
								.queryParam("entornCodi", ENTORN)
								.get(ClientResponse.class);

		if(response.getStatus() == 200) {
		 return response.getEntity(Tasca.class);
		}

		return null;
	}

	/**
	 * Posa a la cua d'enviament a Comanda l'estat actual de la tasca (no fa cap crida: l'envia
	 * {@link ComandaCuaHelper} en segon pla després de confirmar la transacció). Sense responsable, s'esborra de
	 * Comanda.
	 */
	public void upsertTasca(Expedient expedient, WTaskInstance task, TascaEstat estat) {
		String taskId = task.getId();
		String expedientNumero = expedient != null ? expedient.getNumeroIdentificador() : null;
		try {
			if (!isActiu()) {
				return;
			}
			if (task.getActorId() == null) {
				comandaCuaHelper.encuarEsborrar(taskId);
				return;
			}
			comandaCuaHelper.encuarDesar(taskId, construirTasca(expedient, task, estat));
		} catch(Exception e) {
			log.error(
				"Error inesperat a la creació/actualització de la tasca amb id '" + taskId + "' del expedient " + expedientNumero,
				e);
		}
	}

	/** Enviament de tasques a Comanda activat i configurat. */
	public boolean isActiu() {
		String potEnviar = GlobalProperties.getInstance().getProperty("app.comanda.notifica.tasques", "true");
		return !potEnviar.trim().equalsIgnoreCase("FALSE") && API_URL != null && !API_URL.trim().isEmpty();
	}

	/**
	 * Tipus = nom del tipus d'expedient, nom = nom de la tasca, descripció = identificador de l'expedient (número i/o
	 * títol, segons el tipus) i expedient = número (o el número per defecte si el tipus no en té).
	 */
	private Tasca construirTasca(Expedient expedient, WTaskInstance task, TascaEstat estat) throws MalformedURLException {
		String taskId = task.getId();
		return new Tasca()
				.appCodi(APP_CODI)
				.entornCodi(ENTORN)
				.identificador(String.valueOf(taskId))
				.tipus(expedient != null ? expedient.getTipus().getNom() : null)
				.nom(task.getName())
				.descripcio(expedient != null ? expedient.getIdentificador() : null)
				.estat(estat)
				.estatDescripcio(null)
				.numeroExpedient(expedient != null ? expedient.getNumeroIdentificador() : null)
				.prioritat(Prioritat.NORMAL)
				.dataInici(DatesUtils.toOffsetDateTime(task.getStartTime()))
				.dataFi(DatesUtils.toOffsetDateTime(task.getEndTime()))
				.dataCaducitat(DatesUtils.toOffsetDateTime(task.getDueDate()))
				.redireccio(new URL(HELIUM_BASE_URL + "/tasca/" + taskId))
				.grup(null)
				.responsable(task.getActorId())
				.usuarisAmbPermis(new ArrayList<>(task.getPooledActors()))
				.grupsAmbPermis(new ArrayList<>(task.getRols()));
	}

	/**
	 * Crea o actualitza les tasques a Comanda amb una sola crida (POST /tasques/v1/multiple).
	 *
	 * @throws IllegalStateException si Comanda no respon 200
	 */
	public void desarTasques(List<Tasca> tasques) {
		ClientResponse response = getClient()
				.resource(API_URL + "/tasques/v1/multiple")
				.type(MediaType.APPLICATION_JSON)
				.accept(MediaType.APPLICATION_JSON)
				.post(ClientResponse.class, tasques);
		if (response.getStatus() != 200) {
			throw new IllegalStateException("[COMANDA] POST multiple: HTTP " + response.getStatus() + " " + llegirCos(response));
		}
	}

	/**
	 * Esborra la tasca de Comanda; que no hi sigui (404) també és correcte.
	 *
	 * @throws IllegalStateException si Comanda respon amb un altre error
	 */
	public void esborrarTasca(String tascaId) {
		ClientResponse response = getClient()
				.resource(API_URL + "/tasques/v1/" + tascaId)
				.queryParam("appCodi", APP_CODI)
				.queryParam("entornCodi", ENTORN)
				.delete(ClientResponse.class);
		if (response.getStatus() != 200 && response.getStatus() != 204 && response.getStatus() != 404) {
			throw new IllegalStateException("[COMANDA] DELETE " + tascaId + ": HTTP " + response.getStatus() + " " + llegirCos(response));
		}
	}

	private static String llegirCos(ClientResponse response) {
		try {
			String cos = response.getEntity(String.class);
			return cos != null && cos.length() > 500 ? cos.substring(0, 500) : cos;
		} catch (Exception ex) {
			return "";
		}
	}

	public Tasca deleteTasca(String tascaId) throws UniformInterfaceException {
		ClientResponse response = getClient()
			.resource(API_URL + "/tasques/v1/" + tascaId)
			.queryParam("appCodi", APP_CODI)
			.queryParam("entornCodi", ENTORN)
			.delete(ClientResponse.class);

		if(response.getStatus() == 200) {
			return response.getEntity(Tasca.class);
		}

		log.error("[COMANDA] DELETE: {}", response);
		return null;
	}

	public Client getClient() {
		if(client == null) {
			ClientConfig clientConfig = new DefaultClientConfig();
			clientConfig.getSingletons().add(new JacksonObjectMapperProvider());
			clientConfig.getClasses().add(JacksonJsonProvider.class);
			client = Client.create(clientConfig);
			// Temps de connnexió en ms
			client.setConnectTimeout(3000);
			// Temps de lectura en ms
			client.setReadTimeout(20000);
			client.addFilter(new HTTPBasicAuthFilter(API_USER, API_PASS));
		}
		return client;
	}

}
