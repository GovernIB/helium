package es.caib.helium.logic.retroces;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Set;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.exception.HeliumHandlerException;

/**
 * {@link HeliumApi} de només lectura per a les compensacions (el retrocés dels handlers i dels scripts de les accions):
 * permet consultar l'expedient i desfer efectes externs, però no escriure dades, perquè la restauració posterior les
 * sobreescriuria.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class HeliumApiNomesLectura {

	/** Prefixos dels mètodes permesos (consultes). */
	private static final String[] PREFIXOS = {"get", "consulta", "terminiCalcular"};
	/** Altres mètodes permesos: consultes i desfer efectes externs. */
	private static final Set<String> PERMESOS = Set.of(
		"enumeracioGetValor",
		"documentConsultar",
		"documentLlegirProcesPare",
		"expedientConsultar",
		"portasignaturesCancelar",
		// Els interessats no són dades de l'expedient: Helium no els restaura, ho fan els handlers d'interessats.
		"interessatCrear",
		"interessatModificar",
		"interessatEliminar");

	private HeliumApiNomesLectura() {}

	static HeliumApi crear(HeliumApi api) {
		InvocationHandler handler = (proxy, method, args) -> {
			if (method.getDeclaringClass() == Object.class) {
				return method.invoke(api, args);
			}
			if (!permes(method)) {
				throw new HeliumHandlerException("En retrocedir, la HeliumApi és de només lectura: no es pot cridar "
					+ method.getName() + " (Helium restaura les dades de l'expedient; aquí només s'han de desfer "
					+ "els efectes externs)");
			}
			try {
				return method.invoke(api, args);
			} catch (InvocationTargetException ex) {
				throw ex.getCause();
			}
		};
		return (HeliumApi) Proxy.newProxyInstance(
			HeliumApi.class.getClassLoader(),
			new Class<?>[] {HeliumApi.class},
			handler);
	}

	static boolean permes(Method method) {
		String nom = method.getName();
		if (PERMESOS.contains(nom)) {
			return true;
		}
		for (String prefix : PREFIXOS) {
			if (nom.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

}
