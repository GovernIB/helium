/**
 *
 */
package es.caib.helium.back.controller;

import java.io.IOException;

import javax.activation.MimetypesFileTypeMap;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceAware;
import org.springframework.web.servlet.support.RequestContext;

import com.fasterxml.jackson.core.SerializableString;
import com.fasterxml.jackson.core.io.CharacterEscapes;
import com.fasterxml.jackson.databind.ObjectMapper;

import es.caib.helium.back.helper.AjaxHelper;
import es.caib.helium.back.helper.MissatgesHelper;
import es.caib.helium.back.helper.ModalHelper;
import es.caib.helium.back.mvc.ArxiuView;
import es.caib.helium.back.mvc.SerialitzarView;

/**
 * Controlador base que implementa funcionalitats comunes.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public class BaseController implements MessageSourceAware {

	/* Propietat estàtica on posar el valor de la propietat server.servlet.context-path amb el context de l'aplicació. */
	@Value("${server.servlet.context-path}")
	protected String ESQUEMA_PREFIX;

	MessageSource messageSource;

	@Autowired
	protected ArxiuView arxiuView;
	@Autowired
	protected SerialitzarView serialitzarView;

	protected String modalUrlTancar(boolean refrescar) {
		if (refrescar)
			return modalUrlTancar();
		else
			return "redirect:/nodeco/utils/modalTancar";
	}

	protected String modalUrlTancar() {
		return "utils/modalTancarIRefrescar";
	}

	protected String ajaxUrlOk() {
		return "redirect:/nodeco/util/ajaxOk";
	}

	protected String getAjaxControllerReturnValueSuccess(
			HttpServletRequest request,
			String url,
			String messageKey) {
		return getAjaxControllerReturnValueSuccess(
				request,
				url,
				messageKey,
				null);
	}
	protected String getAjaxControllerReturnValueSuccess(
			HttpServletRequest request,
			String url,
			String messageKey,
			Object[] messageArgs) {
		if (messageKey != null) {
			MissatgesHelper.success(
					request,
					getMessage(
							request,
							messageKey,
							messageArgs));
		}
		if (AjaxHelper.isAjax(request)) {
			return ajaxUrlOk();
		} else {
			return url;
		}
	}
	protected String getAjaxControllerReturnValueError(
			HttpServletRequest request,
			String url,
			String messageKey) {
		return getAjaxControllerReturnValueError(
				request,
				url,
				messageKey,
				null);
	}
	protected String getAjaxControllerReturnValueError(
			HttpServletRequest request,
			String url,
			String messageKey,
			Object[] messageArgs) {
		if (messageKey != null) {
			MissatgesHelper.error(
					request,
					getMessage(
							request,
							messageKey,
							messageArgs));
		}
		if (AjaxHelper.isAjax(request)) {
			return ajaxUrlOk();
		} else {
			return url;
		}
	}

	protected String getModalControllerReturnValueSuccess(
			HttpServletRequest request,
			String url,
			String messageKey) {
		return getModalControllerReturnValueSuccess(
				request,
				url,
				messageKey,
				null);
	}
	protected String getModalControllerReturnValueSuccess(
			HttpServletRequest request,
			String url,
			String messageKey,
			Object[] messageArgs) {
		if (messageKey != null) {
			MissatgesHelper.success(
					request,
					getMessage(
							request,
							messageKey,
							messageArgs));
		}
		if (ModalHelper.isModal(request)) {
			return modalUrlTancar();
		} else {
			return url;
		}
	}

	protected String getModalControllerReturnValueError(
			HttpServletRequest request,
			String url,
			String messageKey) {
		return getModalControllerReturnValueError(
				request,
				url,
				messageKey,
				null);
	}
	protected String getModalControllerReturnValueError(
			HttpServletRequest request,
			String url,
			String messageKey,
			Object[] messageArgs) {
		if (messageKey != null) {
			MissatgesHelper.error(
					request,
					getMessage(
							request,
							messageKey,
							messageArgs));
		}
		if (ModalHelper.isModal(request)) {
			return modalUrlTancar();
		} else {
			return url;
		}
	}

	protected void writeFileToResponse(
			String fileName,
			byte[] fileContent,
			HttpServletResponse response) throws IOException {
		response.setHeader("Pragma", "");
		response.setHeader("Expires", "");
		response.setHeader("Cache-Control", "");
		response.setHeader("Content-Disposition","attachment; filename=\"" + fileName + "\"");
		response.setContentType(new MimetypesFileTypeMap().getContentType(fileName));
		response.getOutputStream().write(fileContent);
	}

	/**
	 * Missatges dels errors de validació dels paràmetres del retrocés i l'auditoria.
	 *
	 * @param errors
	 *            nom del paràmetre → tipus del paràmetre (resposta del servei).
	 * @return nom del paràmetre → missatge.
	 */
	/**
	 * Si la informació de retrocés de les operacions noves va al sistema de fitxers (llavors no es mostren els
	 * llindars de captura): cal la carpeta arrel i el paràmetre global {@code RETROCES_FITXERS} (desat o, si no
	 * n'hi ha, el de la propietat).
	 */
	protected boolean retrocesFitxers(
			org.springframework.core.env.Environment environment,
			java.util.Map<String, String> globals,
			java.util.Map<String, String> defectes) {
		String arrel = environment.getProperty("es.caib.helium.fitxers.arrel");
		if (arrel == null || arrel.isBlank()) {
			return false;
		}
		String nom = es.caib.helium.commons.dto.RetrocesParametreEnumDto.RETROCES_FITXERS.name();
		String valor = globals != null ? globals.get(nom) : null;
		if (valor == null && defectes != null) {
			valor = defectes.get(nom);
		}
		return Boolean.parseBoolean(valor);
	}

	protected java.util.Map<String, String> getMissatgesErrorsParametresRetroces(
			HttpServletRequest request,
			java.util.Map<String, String> errors) {
		java.util.Map<String, String> missatges = new java.util.LinkedHashMap<String, String>();
		for (java.util.Map.Entry<String, String> error : errors.entrySet()) {
			es.caib.helium.commons.dto.RetrocesParametreEnumDto parametre =
					es.caib.helium.commons.dto.RetrocesParametreEnumDto.valueOf(error.getKey());
			missatges.put(
					error.getKey(),
					getMessage(
							request,
							"retroces.parametre.error." + error.getValue(),
							new Object[] {parametre.getMinim(), String.join(", ", parametre.getOpcions())}));
		}
		return missatges;
	}

	protected String getMessage(
			HttpServletRequest request,
			String key,
			Object[] args) {
		String message = messageSource.getMessage(
				key,
				args,
				"???" + key + "???",
				new RequestContext(request).getLocale());
		return message;
	}
	protected String getMessage(
			HttpServletRequest request,
			String key) {
		return getMessage(request, key, null);
	}

	/**
	 * Nom de l'acció d'una fila d'auditoria. En els expedients per estats, si n'hi ha, el text sense procés ni tasca
	 * ({@code expedient.log.accio.estats.<tipus>}, com el tag {@code hel:accioLog}).
	 */
	protected String textAccioLog(HttpServletRequest request, String accioTipus, boolean perEstats) {
		if (perEstats) {
			String text = getMessage(request, "expedient.log.accio.estats." + accioTipus);
			if (!text.startsWith("???")) {
				return text;
			}
		}
		return getMessage(request, "expedient.log.accio." + accioTipus);
	}

	protected String redirectByModal(HttpServletRequest request, String url){
		if (ModalHelper.isModal(request)){
			url = "/modal" + url;
		}
		return "redirect:" + url;
	}

	public void setMessageSource(MessageSource messageSource) {
		this.messageSource = messageSource;
	}

	private class HTMLCharacterEscapes extends CharacterEscapes {

		private final int[] asciiEscapes;

		public HTMLCharacterEscapes() {
			int[] esc = CharacterEscapes.standardAsciiEscapesForJSON();
			esc['<'] = CharacterEscapes.ESCAPE_STANDARD;
			esc['>'] = CharacterEscapes.ESCAPE_STANDARD;
			esc['&'] = CharacterEscapes.ESCAPE_STANDARD;
			esc['\''] = CharacterEscapes.ESCAPE_STANDARD;
			asciiEscapes = esc;
		}

		@Override
		public int[] getEscapeCodesForAscii() {
			return asciiEscapes;
		}

		@Override
		public SerializableString getEscapeSequence(int ch) {
			return null;
		}

		private static final long serialVersionUID = 7857770126102468040L;
	}

	/**
	 * Transforma un Object a String en format JSON
	 */
	protected String getObjectInJSON(Object object) {
		ObjectMapper mapper = new ObjectMapper();
		mapper.getFactory().setCharacterEscapes(new HTMLCharacterEscapes());
		String result = null;
		try {
			result = mapper.writeValueAsString(object);
		} catch (Exception e) {
			logger.error(e);
		}
		return result;
	}

	private static final Log logger = LogFactory.getLog(BaseController.class);
}
