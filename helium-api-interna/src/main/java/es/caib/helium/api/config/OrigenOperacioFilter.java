package es.caib.helium.api.config;

import java.io.IOException;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import es.caib.helium.commons.utils.OrigenOperacio;

/**
 * Marca les operacions de les peticions al API interna amb l'origen API_INTERNA per a l'auditoria dels expedients. Les crides
 * als EJB locals s'executen al mateix fil, així que el servei el llegeix d'{@link OrigenOperacio}.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class OrigenOperacioFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		try (OrigenOperacio.Ambit origen = OrigenOperacio.obrir(OrigenOperacioEnumDto.API_INTERNA, null)) {
			filterChain.doFilter(request, response);
		}
	}

}
