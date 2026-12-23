package es.caib.helium.back.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import javax.servlet.http.HttpServletRequest;

@Controller
@RequestMapping("/webMap")
public class WebMapController {

	@RequestMapping(method = RequestMethod.GET)
	public String get(
		HttpServletRequest request,
		Model model) {

		return "webMapList";
	}
}
