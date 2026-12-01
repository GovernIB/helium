/*
 * Menú lateral plegable (vegeu css/menu-lateral.css). Cada entrada és un li[id^="pipella-"] amb un enllaç
 * data-toggle="tab" cap a la seva .tab-pane, que es carrega amb carregaTab(href) cada vegada que s'obre.
 *
 *   heliumMenuLateral({
 *       menu: '#id-del-nav',
 *       clau: 'clau a localStorage per recordar si està plegat',
 *       pipellaActiva: 'id sense "pipella-"' (opcional),
 *       pipellaInicial: 'id de la pipella que no es posa a la URL',
 *       textPlegar: '...', textDesplegar: '...',
 *       carregar: function(href) {...}
 *   });
 */
function heliumMenuLateral(opcions) {
	var $menu = $(opcions.menu);
	// Tooltip amb el nom de cada entrada (només amb el menú plegat)
	$('.nav > li > a', $menu).each(function() {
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
	var comprimit = false;
	try {
		comprimit = window.localStorage.getItem(opcions.clau) === 'true';
	} catch (e) {
		// Sense emmagatzematge local: menú desplegat
	}
	mostrar(comprimit);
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
	var $activa = opcions.pipellaActiva ? $('li#pipella-' + opcions.pipellaActiva + ' > a', $menu) : $();
	if ($activa.length == 0) {
		$activa = $('li[id^="pipella-"]:first > a', $menu);
	}
	$activa.click();
}
