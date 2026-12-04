package es.caib.helium.logic.retroces;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;

import javax.annotation.Resource;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import es.caib.helium.commons.dto.PermisDto;
import es.caib.helium.commons.utils.EntornActual;
import es.caib.helium.persistence.entity.DefinicioProces;
import es.caib.helium.persistence.entity.ExpedientLog;
import es.caib.helium.persistence.entity.ExpedientLog.ExpedientLogAccioTipus;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.repository.DefinicioProcesRepository;
import es.caib.helium.persistence.repository.ExpedientTipusRepository;
import lombok.extern.slf4j.Slf4j;

/**
 * Auditoria de les accions d'administració: canvis al disseny dels tipus d'expedient i de les definicions de procés,
 * als permisos i a la configuració de l'entorn i de l'aplicació. Les crida {@link AuditoriaAspecte} després de
 * cada mètode d'escriptura dels serveis de disseny i administració.
 *
 * <p>Cada acció és una fila de {@code hel_expedient_log} sense expedient, amb el tipus d'expedient i l'entorn
 * afectats (es veu a la pantalla d'auditoria transversal) i la cadena de segells del tipus o de l'entorn. La descripció
 * és el servei i el mètode, amb el codi de l'element si se'n pot obtenir, i els paràmetres en resum (identificadors,
 * codis, noms i, per als permisos, a qui s'atorguen i quins). No s'hi desen continguts (fitxers, scripts...).</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Slf4j
@Component
public class AuditoriaAdminHelper {

	/** Mètodes que modifiquen (la resta són consultes). */
	private static final Pattern ESCRIPTURA = Pattern.compile(
			"(?i).*(create|update|delete|upsert|afegir|moure|importar|incorporar|desplegar|propagar|copiar|relacionar|"
			+ "setinicial|remoure|canviar).*");
	/** Serveis de configuració (la resta, de disseny). */
	private static final Pattern CONFIGURACIO = Pattern.compile(
			"(Entorn|Parametre|Area|Carrec|EntornArea|EntornAreaMembre|EntornCarrec|EntornTipusArea)ServiceImpl");
	private static final int MAX_VALOR = 100;
	private static final int MAX_PARAMETRES = 2000;

	@Resource
	private RetrocesHelper retrocesHelper;
	@Resource
	private ExpedientTipusRepository expedientTipusRepository;
	@Resource
	private DefinicioProcesRepository definicioProcesRepository;

	static boolean esEscriptura(String metode) {
		return ESCRIPTURA.matcher(metode).matches();
	}

	/** Desa la fila d'auditoria d'una acció d'administració que ha acabat bé. No falla mai. */
	public void registrar(JoinPoint punt, Object resultat) {
		try {
			String servei = punt.getTarget() != null
					? punt.getTarget().getClass().getSimpleName()
					: punt.getSignature().getDeclaringType().getSimpleName();
			servei = servei.replaceAll("\\$\\$.*", "");
			String metode = punt.getSignature().getName();
			String[] noms = punt.getSignature() instanceof MethodSignature
					? ((MethodSignature) punt.getSignature()).getParameterNames()
					: null;
			Object[] args = punt.getArgs();
			Ambit ambit = new Ambit();
			StringBuilder parametres = new StringBuilder();
			String codi = null;
			for (int i = 0; i < args.length; i++) {
				String nom = noms != null && i < noms.length ? noms[i] : "p" + i;
				Object valor = args[i];
				ambit.afegir(servei, nom, valor);
				if (codi == null) {
					codi = codi(valor);
				}
				String text = resum(valor);
				if (text != null) {
					parametres.append(parametres.length() > 0 ? "; " : "").append(nom).append('=').append(text);
				}
			}
			// Un tipus d'expedient creat: l'id és al resultat
			if (ambit.tipusId == null && "ExpedientTipusServiceImpl".equals(servei)) {
				Long id = id(resultat);
				if (id != null) {
					ambit.tipusId = id;
				}
			}
			ambit.completar(expedientTipusRepository, definicioProcesRepository);
			ExpedientLogAccioTipus tipus = metode.toLowerCase().contains("permis")
					? ExpedientLogAccioTipus.ADMIN_PERMIS
					: CONFIGURACIO.matcher(servei).matches()
							? ExpedientLogAccioTipus.ADMIN_CONFIGURACIO
							: ExpedientLogAccioTipus.ADMIN_DISSENY;
			String objectiu = servei.replace("ServiceImpl", "") + "." + metode;
			ExpedientLog fila = new ExpedientLog(null, RetrocesHelper.usuariActual(), objectiu, tipus);
			fila.setExpedientTipusId(ambit.tipusId);
			fila.setEntornId(ambit.entornId);
			fila.setDescripcio(codi != null ? objectiu + " (" + codi + ")" : objectiu);
			fila.setAccioParams(parametres.length() > 0
					? parametres.length() > MAX_PARAMETRES ? parametres.substring(0, MAX_PARAMETRES) + "…" : parametres.toString()
					: null);
			retrocesHelper.desarLog(fila);
		} catch (Exception ex) {
			log.warn("No s'ha pogut auditar l'acció d'administració {}: {}", punt.getSignature().toShortString(), ex.getMessage());
		}
	}

	/** Tipus d'expedient i entorn afectats, a partir dels paràmetres. */
	static class Ambit {
		Long entornId;
		Long tipusId;
		Long definicioProcesId;

		void afegir(String servei, String nom, Object valor) {
			if (valor instanceof Long) {
				Long id = (Long) valor;
				if ("entornId".equals(nom) || ("EntornServiceImpl".equals(servei) && "id".equals(nom))) {
					entornId = entornId != null ? entornId : id;
				} else if ("expedientTipusId".equals(nom) || "tipusId".equals(nom)
						|| ("ExpedientTipusServiceImpl".equals(servei) && ("id".equals(nom) || "expedientTipusId".equals(nom)))) {
					tipusId = tipusId != null ? tipusId : id;
				} else if ("definicioProcesId".equals(nom)
						|| ("DefinicioProcesServiceImpl".equals(servei) && "id".equals(nom))) {
					definicioProcesId = definicioProcesId != null ? definicioProcesId : id;
				}
			} else if (valor != null && tipusId == null && valor.getClass().getSimpleName().equals("ExpedientTipusDto")) {
				tipusId = id(valor);
			}
		}

		void completar(ExpedientTipusRepository expedientTipusRepository, DefinicioProcesRepository definicioProcesRepository) {
			if (definicioProcesId != null && (tipusId == null || entornId == null)) {
				DefinicioProces definicio = definicioProcesRepository.findById(definicioProcesId).orElse(null);
				if (definicio != null) {
					if (tipusId == null && definicio.getExpedientTipus() != null) {
						tipusId = definicio.getExpedientTipus().getId();
					}
					if (entornId == null && definicio.getEntorn() != null) {
						entornId = definicio.getEntorn().getId();
					}
				}
			}
			if (tipusId != null && entornId == null) {
				ExpedientTipus tipus = expedientTipusRepository.findById(tipusId).orElse(null);
				if (tipus != null && tipus.getEntorn() != null) {
					entornId = tipus.getEntorn().getId();
				}
			}
			if (entornId == null) {
				// Sense cap pista als paràmetres (p. ex. esborrar per id): l'entorn des d'on es fa l'acció,
				// perquè la fila surti a la consulta d'auditoria dels administradors de l'entorn
				entornId = EntornActual.getEntornId();
			}
		}
	}

	/** Text curt d'un paràmetre; null si no s'ha de desar (continguts, objectes sense identificació). */
	static String resum(Object valor) {
		if (valor == null) {
			return null;
		}
		if (valor instanceof Number || valor instanceof Boolean || valor instanceof Enum) {
			return valor.toString();
		}
		if (valor instanceof String) {
			String text = (String) valor;
			return text.length() > MAX_VALOR ? text.substring(0, MAX_VALOR) + "…" : text;
		}
		if (valor instanceof byte[]) {
			return ((byte[]) valor).length + " bytes";
		}
		if (valor instanceof Collection) {
			return ((Collection<?>) valor).size() + " elements";
		}
		if (valor instanceof Map) {
			return ((Map<?, ?>) valor).size() + " valors";
		}
		if (valor instanceof PermisDto) {
			return permis((PermisDto) valor);
		}
		if (valor.getClass().getName().startsWith("es.caib.helium.")) {
			StringBuilder text = new StringBuilder(valor.getClass().getSimpleName()).append('[');
			Long id = id(valor);
			String codi = codi(valor);
			String nom = propietat(valor, "getNom");
			boolean primer = true;
			if (id != null) {
				text.append("id=").append(id);
				primer = false;
			}
			if (codi != null) {
				text.append(primer ? "" : ", ").append("codi=").append(codi);
				primer = false;
			}
			if (nom != null) {
				text.append(primer ? "" : ", ").append("nom=").append(nom.length() > MAX_VALOR ? nom.substring(0, MAX_VALOR) + "…" : nom);
			}
			return text.append(']').toString();
		}
		return null;
	}

	/** A qui s'atorga el permís i quins permisos. */
	static String permis(PermisDto permis) {
		StringBuilder text = new StringBuilder("Permis[");
		if (permis.getId() != null) {
			text.append("id=").append(permis.getId()).append(", ");
		}
		text.append(permis.getPrincipalTipus()).append(' ').append(permis.getPrincipalNom());
		if (permis.getUnitatOrganitzativaCodi() != null) {
			text.append(" (UO ").append(permis.getUnitatOrganitzativaCodi()).append(')');
		}
		StringBuilder concedits = new StringBuilder();
		for (Method metode : PermisDto.class.getMethods()) {
			if (metode.getName().startsWith("is") && metode.getParameterCount() == 0
					&& (metode.getReturnType() == boolean.class || metode.getReturnType() == Boolean.class)) {
				try {
					if (Boolean.TRUE.equals(metode.invoke(permis))) {
						String nom = metode.getName().substring(2);
						concedits.append(concedits.length() > 0 ? "," : "")
								.append(Character.toLowerCase(nom.charAt(0))).append(nom.substring(1));
					}
				} catch (Exception ex) {
					// propietat no llegible
				}
			}
		}
		return text.append(": ").append(concedits.length() > 0 ? concedits : "cap").append(']').toString();
	}

	static String codi(Object valor) {
		if (valor == null || valor instanceof String || valor instanceof Number) {
			return null;
		}
		return propietat(valor, "getCodi");
	}

	static Long id(Object valor) {
		if (valor == null) {
			return null;
		}
		if (valor instanceof Long) {
			return (Long) valor;
		}
		try {
			Method metode = valor.getClass().getMethod("getId");
			Object id = metode.invoke(valor);
			return id instanceof Long ? (Long) id : null;
		} catch (Exception ex) {
			return null;
		}
	}

	private static String propietat(Object valor, String getter) {
		try {
			Method metode = valor.getClass().getMethod(getter);
			Object resultat = metode.invoke(valor);
			return resultat instanceof String ? (String) resultat : null;
		} catch (Exception ex) {
			return null;
		}
	}

}
