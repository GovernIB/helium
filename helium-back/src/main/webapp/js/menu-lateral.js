/*
 * Menú lateral plegable (vegeu css/menu-lateral.css), o pestanyes si el nav no té la classe menu-lateral (preferència de
 * l'usuari). Cada entrada és un li[id^="pipella-"] amb un enllaç
 * data-toggle="tab" cap a la seva .tab-pane, que es carrega amb carregaTab(href) cada vegada que s'obre.
 *
 *   heliumMenuLateral({
 *       menu: '#id-del-nav',
 *       clau: 'clau a localStorage per recordar si està plegat (per defecte, plegat)',
 *       pipellaActiva: 'id sense "pipella-"' (opcional),
 *       pipellaInicial: 'id de la pipella que no es posa a la URL',
 *       textPlegar: '...', textDesplegar: '...',
 *       carregar: function(href) {...}
 *   });
 */
function heliumMenuLateral(opcions) {
	var $menu = $(opcions.menu);
	var lateral = $menu.hasClass('menu-lateral');
	// Tooltip amb el nom de cada entrada (només amb el menú plegat)
	$('.nav > li > a', $menu).each(function() {
		if (!lateral) {
			return;
		}
		$(this).tooltip({
			title: $.trim($('.menu-text', this).text()),
			placement: 'right',
			container: 'body',
			trigger: 'hover'
		});
	});
	function mostrar(comprimit) {
		$menu.toggleClass('comprimit', comprimit);
		$('.menu-lateral-commutar .fa', $menu)
			.toggleClass('fa-angle-double-left', !comprimit)
			.toggleClass('fa-angle-double-right', comprimit);
		$('.menu-lateral-commutar', $menu).attr('title', comprimit ? opcions.textDesplegar : opcions.textPlegar);
		$('.nav > li > a', $menu).tooltip(comprimit ? 'enable' : 'disable');
	}
	// Per defecte plegat; es recorda el darrer estat triat per l'usuari
	var comprimit = true;
	try {
		comprimit = window.localStorage.getItem(opcions.clau) !== 'false';
	} catch (e) {
		// Sense emmagatzematge local: menú plegat
	}
	if (lateral) {
		mostrar(comprimit);
	}
	$('.menu-lateral-commutar', $menu).click(function() {
		comprimit = !$menu.hasClass('comprimit');
		mostrar(comprimit);
		try {
			window.localStorage.setItem(opcions.clau, comprimit);
		} catch (e) {
			// Es recorda només mentre no es recarregui la pàgina
		}
		// Les taules ajusten l'amplada al nou espai
		setTimeout(function() {
			$(window).trigger('resize');
		}, 200);
	});
	$('a[data-toggle="tab"]', $menu).on('shown.bs.tab', function(e) {
		opcions.carregar($(e.target).attr('href'));
	});
	// Pipella activa a la URL, per poder refrescar
	$('li[id^="pipella-"]', $menu).click(function() {
		var url = new URL(window.location);
		var pipella = $(this).attr('id').replace('pipella-', '');
		if (pipella != opcions.pipellaInicial) {
			url.searchParams.set('pipellaActiva', pipella);
		} else {
			url.searchParams.delete('pipellaActiva');
		}
		window.history.replaceState({}, '', url);
	});
	if (!lateral) {
		heliumPestanyesDesplacament($menu);
	}
	var $activa = opcions.pipellaActiva ? $('li#pipella-' + opcions.pipellaActiva + ' > a', $menu) : $();
	if ($activa.length == 0) {
		$activa = $('li[id^="pipella-"]:first > a', $menu);
	}
	$activa.click();
}

/* Pestanyes: botons a esquerra i dreta per desplaçar-les quan no hi caben (com abans). */
function heliumPestanyesDesplacament($menu) {
	var scrollBarWidths = 40;
	var $wrapper = $('.wrapper', $menu);
	var $pipelles = $('.pipelles', $menu);
	var $esquerra = $('.scroller-left', $menu);
	var $dreta = $('.scroller-right', $menu);
	function widthOfList() {
		var itemsWidth = 0;
		$('li', $pipelles).each(function() {
			itemsWidth += $(this).outerWidth();
		});
		return itemsWidth;
	}
	function getLeftPosi() {
		return $pipelles.length > 0 ? $pipelles.position().left : 0;
	}
	function widthOfHidden() {
		return ($wrapper.outerWidth() - widthOfList() - getLeftPosi()) - scrollBarWidths;
	}
	function reAdjust() {
		if ($wrapper.outerWidth() < widthOfList()) {
			$dreta.show();
		} else {
			$dreta.hide();
		}
		if (getLeftPosi() < 0) {
			$esquerra.show();
		} else {
			$pipelles.animate({left: "-=" + getLeftPosi() + "px"}, 'slow');
			$esquerra.hide();
		}
	}
	$(window).on('resize', reAdjust);
	$dreta.click(function() {
		$esquerra.fadeIn('slow');
		$dreta.fadeOut('slow');
		$pipelles.animate({left: "+=" + widthOfHidden() + "px"}, 'slow');
	});
	$esquerra.click(function() {
		$dreta.fadeIn('slow');
		$esquerra.fadeOut('slow');
		$pipelles.animate({left: "-=" + getLeftPosi() + "px"}, 'slow');
	});
	reAdjust();
}

/* Canvi de vista (menú lateral o pestanyes) des del desplegable de vistaDisseny.tag: desa la preferència i recarrega. */
$(document).on('click', '.vista-disseny [data-vista-pestanyes]', function(e) {
	e.preventDefault();
	var pestanyes = $(this).data('vista-pestanyes') === true || $(this).data('vista-pestanyes') === 'true';
	$.ajax({
		type: 'POST',
		url: $(this).closest('ul').data('url'),
		data: {valor: pestanyes},
		success: function() {
			location.reload();
		}
	});
});
