package es.caib.helium.logic.bpmn;

import java.util.Map;

import es.caib.helium.bpmn.api.HeliumApi;
import es.caib.helium.bpmn.handler.DadesRetroces;

/**
 * Retrocés dels handlers d'interessats. Els interessats no són dades de l'expedient, així que Helium no els restaura
 * en retrocedir: ho fan els mateixos handlers. Abans de modificar o eliminar un interessat, el handler en desa l'estat
 * amb {@link HeliumApi#setDadaRetroces} (claus = {@link HeliumApi#getInteressat}) i, en retrocedir, el torna a deixar
 * com estava.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
final class InteressatRetroces {

	private InteressatRetroces() {}

	/** Desa l'estat actual de l'interessat a les dades de retrocés de l'execució. */
	static void desarEstat(HeliumApi heliumApi, String codi) {
		Map<String, String> dades = heliumApi.getInteressat(codi);
		if (dades != null) {
			dades.forEach(heliumApi::setDadaRetroces);
		}
	}

	/** Torna a crear l'interessat desat si ja no existeix (idempotent). */
	static void recrear(HeliumApi heliumApi, String codi, DadesRetroces dades) {
		if (dades.get("codi") == null || heliumApi.getInteressat(codi) != null) {
			return;
		}
		heliumApi.interessatCrear(
			codi,
			dades.get("nom"),
			dades.get("tipusDocIdent"),
			dades.get("documentIdent"),
			dades.get("dir3Codi"),
			dades.get("llinatge1"),
			dades.get("llinatge2"),
			dades.get("tipus"),
			dades.get("email"),
			dades.get("telefon"),
			boolea(dades, "entregaPostal"),
			dades.get("entregaTipus"),
			dades.get("linia1"),
			dades.get("linia2"),
			boolea(dades, "entregaDeh"),
			boolea(dades, "entregaDehObligat"),
			dades.get("direccio"),
			dades.get("pais"),
			dades.get("provincia"),
			dades.get("municipi"),
			dades.get("canalNotif"),
			dades.get("codiPostal"));
	}

	/** Torna l'interessat als valors desats; si ja no existeix, no fa res. */
	static void restaurar(HeliumApi heliumApi, String codi, DadesRetroces dades) {
		if (dades.get("codi") == null || heliumApi.getInteressat(codi) == null) {
			return;
		}
		heliumApi.interessatModificar(
			codi,
			dades.get("nom"),
			dades.get("tipusDocIdent"),
			dades.get("documentIdent"),
			dades.get("dir3Codi"),
			dades.get("llinatge1"),
			dades.get("llinatge2"),
			dades.get("tipus"),
			dades.get("email"),
			dades.get("telefon"),
			boolea(dades, "entregaPostal"),
			dades.get("entregaTipus"),
			dades.get("linia1"),
			dades.get("linia2"),
			boolea(dades, "entregaDeh"),
			boolea(dades, "entregaDehObligat"),
			dades.get("direccio"),
			dades.get("pais"),
			dades.get("provincia"),
			dades.get("municipi"),
			dades.get("canalNotif"),
			dades.get("codiPostal"));
	}

	/** Elimina l'interessat si encara existeix (idempotent). */
	static void eliminar(HeliumApi heliumApi, String codi) {
		if (heliumApi.getInteressat(codi) != null) {
			heliumApi.interessatEliminar(codi);
		}
	}

	private static Boolean boolea(DadesRetroces dades, String clau) {
		String valor = dades.get(clau);
		return valor != null ? Boolean.valueOf(valor) : null;
	}

}
