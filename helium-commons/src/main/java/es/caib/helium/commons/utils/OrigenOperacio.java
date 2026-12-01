package es.caib.helium.commons.utils;

import es.caib.helium.commons.dto.OrigenOperacioEnumDto;

/**
 * Origen de les operacions que fa el fil actual (pantalla, API, execució massiva...), per a l'auditoria dels
 * expedients. És a helium-commons perquè l'estableixen els mòduls web i el llegeix helium-service: les crides als EJB
 * locals s'executen al mateix fil.
 *
 * <p>Si no s'ha establert, l'operació es considera del sistema (timers, jobs del motor, tasques programades).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public final class OrigenOperacio {

	private static final ThreadLocal<Estat> ESTAT = new ThreadLocal<>();

	private OrigenOperacio() {}

	/**
	 * Estableix l'origen fins que es tanqui el valor retornat, que restaura l'anterior. Pensat per a
	 * try-with-resources.
	 */
	public static Ambit obrir(OrigenOperacioEnumDto origen, Long execucioMassivaId) {
		Estat anterior = ESTAT.get();
		ESTAT.set(new Estat(origen, execucioMassivaId));
		return () -> {
			if (anterior != null) {
				ESTAT.set(anterior);
			} else {
				ESTAT.remove();
			}
		};
	}

	/** Estableix l'origen del fil (p. ex. al principi d'una petició web). S'ha de netejar amb {@link #netejar()}. */
	public static void establir(OrigenOperacioEnumDto origen) {
		ESTAT.set(new Estat(origen, null));
	}

	public static void netejar() {
		ESTAT.remove();
	}

	/** Origen actual, o {@link OrigenOperacioEnumDto#SISTEMA} si no se n'ha establert cap. */
	public static OrigenOperacioEnumDto getOrigen() {
		Estat estat = ESTAT.get();
		return estat != null && estat.origen != null ? estat.origen : OrigenOperacioEnumDto.SISTEMA;
	}

	public static Long getExecucioMassivaId() {
		Estat estat = ESTAT.get();
		return estat != null ? estat.execucioMassivaId : null;
	}

	/** Àmbit d'un origen establert amb {@link #obrir}. */
	public interface Ambit extends AutoCloseable {
		@Override
		void close();
	}

	private static final class Estat {
		private final OrigenOperacioEnumDto origen;
		private final Long execucioMassivaId;
		private Estat(OrigenOperacioEnumDto origen, Long execucioMassivaId) {
			this.origen = origen;
			this.execucioMassivaId = execucioMassivaId;
		}
	}

}
