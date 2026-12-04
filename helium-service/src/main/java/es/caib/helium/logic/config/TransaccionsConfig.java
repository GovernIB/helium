package es.caib.helium.logic.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Gestió declarativa de les transaccions amb un ordre explícit (substitueix la de l'autoconfiguració de Spring Boot,
 * que es desactiva sola si n'hi ha una).
 *
 * <p>Les transaccions han d'embolcallar els aspectes d'auditoria ({@code AuditoriaAspecte}), que tenen l'ordre més
 * intern: així, quan un servei llança una excepció, l'aspecte en desa el motiu a l'operació en curs abans que la
 * transacció es desfaci i se'n registri l'intent fallit, i les accions d'administració s'auditen dins la mateixa
 * transacció que el canvi.</p>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Configuration
@EnableTransactionManagement(proxyTargetClass = true, order = TransaccionsConfig.ORDRE_TRANSACCIONS)
public class TransaccionsConfig {

	public static final int ORDRE_TRANSACCIONS = Ordered.LOWEST_PRECEDENCE - 100;

}
