package es.caib.helium.logic.retroces;

import javax.annotation.Resource;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Auditoria transversal dels serveis. Té l'ordre més intern: s'executa dins la transacció del servei (vegeu
 * {@code TransaccionsConfig}).
 *
 * <ul>
 *   <li><b>Motiu dels intents fallits.</b> Quan qualsevol servei llança una excepció, se'n desa el missatge a les
 *   operacions en curs ({@link RetrocesHelper#marcarError}): si la transacció es desfà, la fila ERROR de l'auditoria
 *   porta aquest motiu en lloc del missatge genèric. El primer missatge (el del servei més intern) és el que es
 *   conserva.</li>
 *   <li><b>Accions d'administració.</b> Els mètodes que modifiquen el disseny, els permisos o la configuració
 *   (vegeu {@link AuditoriaAdminHelper}) deixen una fila d'auditoria sense expedient. Només la crida més externa: un
 *   servei que en crida d'altres (p. ex. importar un tipus d'expedient) en deixa una de sola.</li>
 * </ul>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class AuditoriaAspecte {

	/** Profunditat de les crides a serveis d'administració del fil (per auditar només la més externa). */
	private static final ThreadLocal<int[]> PROFUNDITAT_ADMIN = ThreadLocal.withInitial(() -> new int[1]);

	@Resource
	private AuditoriaAdminHelper auditoriaAdminHelper;

	@AfterThrowing(
			pointcut = "within(es.caib.helium.logic.service..*) && execution(public * *(..))",
			throwing = "error")
	public void error(Throwable error) {
		RetrocesHelper.marcarError(error);
	}

	@Around("execution(public * *(..)) && ("
			+ "within(es.caib.helium.logic.service.ExpedientTipusServiceImpl) || "
			+ "within(es.caib.helium.logic.service.DefinicioProcesServiceImpl) || "
			+ "within(es.caib.helium.logic.service.DissenyServiceImpl) || "
			+ "within(es.caib.helium.logic.service.CampServiceImpl) || "
			+ "within(es.caib.helium.logic.service.AccioServiceImpl) || "
			+ "within(es.caib.helium.logic.service.DocumentServiceImpl) || "
			+ "within(es.caib.helium.logic.service.DominiServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EnumeracioServiceImpl) || "
			+ "within(es.caib.helium.logic.service.TerminiServiceImpl) || "
			+ "within(es.caib.helium.logic.service.ValidacioServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EntornServiceImpl) || "
			+ "within(es.caib.helium.logic.service.ParametreServiceImpl) || "
			+ "within(es.caib.helium.logic.service.AreaServiceImpl) || "
			+ "within(es.caib.helium.logic.service.CarrecServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EntornAreaServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EntornAreaMembreServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EntornCarrecServiceImpl) || "
			+ "within(es.caib.helium.logic.service.EntornTipusAreaServiceImpl))")
	public Object administracio(ProceedingJoinPoint punt) throws Throwable {
		if (!AuditoriaAdminHelper.esEscriptura(punt.getSignature().getName())) {
			return punt.proceed();
		}
		int[] profunditat = PROFUNDITAT_ADMIN.get();
		profunditat[0]++;
		try {
			Object resultat = punt.proceed();
			if (profunditat[0] == 1) {
				auditoriaAdminHelper.registrar(punt, resultat);
			}
			return resultat;
		} finally {
			if (--profunditat[0] == 0) {
				PROFUNDITAT_ADMIN.remove();
			}
		}
	}

}
