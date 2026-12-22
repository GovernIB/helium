/*
 * Flux de l'expedient (modal de la pestanya Registre, expedient/registreFlux.jsp).
 *
 * Dades (ExpedientRegistreService.registreFlux): una entrada per instància de procés (la principal i els
 * subprocessos) amb el diagrama BPMN i les activitats per on ha passat el motor (historial de Flowable, també les
 * transicions), amb data d'inici i de fi (null = en curs) i l'ordre dins la transacció.
 *
 * Una pestanya per instància, cadascuna amb el seu visor (bpmn-js, global BpmnJS, creat la primera vegada que es
 * mostra). El plafó de la dreta llista els passos (totes les activitats menys les transicions) de totes les
 * instàncies per ordre. Posició null = estat actual: tot el recorregut marcat i els nodes en curs remarcats. En una
 * posició concreta (reproducció o clic a un pas) es marca el recorregut fins a aquell pas, el pas mateix i els nodes
 * que en aquell moment estaven en curs; si el pas és d'una altra instància, es canvia de pestanya. Un comptador
 * indica els nodes recorreguts més d'una vegada. Clic a una activitat de crida: obre el subprocés que va iniciar.
 */
function registreFlux(opcions) {
	var $arrel = $(opcions.arrel);
	var textos = opcions.textos;
	var $diagrames = $arrel.find('.flux-diagrames');
	var $pestanyes = $arrel.find('.flux-pestanyes');
	var $passes = $arrel.find('.flux-passes');
	var $posicio = $arrel.find('.flux-posicio');
	var $play = $arrel.find('.flux-boto-play');

	function missatge(text, classe) {
		$diagrames.html($('<div class="flux-missatge"/>').addClass(classe || '').text(text));
	}
	if (typeof BpmnJS === 'undefined') {
		missatge(textos.senseVisor, 'text-danger');
		return;
	}

	var processos = [];
	var totes = [];
	var passes = [];
	var posicio = null;
	var mostrat = null;
	var temporitzador = null;

	$.ajax({url: opcions.dadesUrl, dataType: 'json', cache: false}).done(function(flux) {
		processos = flux.processos || [];
		if (flux.historicPurgat && textos.historicPurgat) {
			$arrel.before($('<div class="alert alert-info"/>').text(textos.historicPurgat));
		}
		if (!processos.length) {
			missatge(textos.senseProcessos);
			return;
		}
		$diagrames.empty();
		$.each(processos, function(i, proces) {
			proces.index = i;
			$.each(proces.activitats || [], function(j, activitat) {
				activitat.proces = proces;
				activitat.t = data(activitat.inici);
				activitat.tFi = activitat.fi ? data(activitat.fi) : null;
				totes.push(activitat);
			});
		});
		// Totes les activitats per ordre (dins d'una instància ja venen ordenades; entre instàncies, per data)
		totes.sort(function(a, b) {
			return (a.t - b.t) || ((a.ordre || 0) - (b.ordre || 0)) || (a.proces.index - b.proces.index);
		});
		$.each(totes, function(i, activitat) {
			activitat.posicioTotes = i;
			if (activitat.activityType !== 'sequenceFlow') {
				activitat.pas = passes.length;
				passes.push(activitat);
			}
		});
		construirPestanyes();
		construirPasses();
		mostrar(processos[0]);
		pintar();
	}).fail(function() {
		missatge(textos.error, 'text-danger');
	});

	function data(valor) {
		return valor == null ? 0 : new Date(valor).getTime();
	}

	function format(t) {
		if (!t) {
			return '';
		}
		var d = new Date(t);
		function dos(n) { return (n < 10 ? '0' : '') + n; }
		return dos(d.getDate()) + '/' + dos(d.getMonth() + 1) + '/' + d.getFullYear() + ' '
			+ dos(d.getHours()) + ':' + dos(d.getMinutes()) + ':' + dos(d.getSeconds());
	}

	function nomProces(proces) {
		return (proces.nom || proces.processDefinitionKey)
			+ (proces.processDefinitionVersion ? ' v' + proces.processDefinitionVersion : '');
	}

	function construirPestanyes() {
		$.each(processos, function(i, proces) {
			var $a = $('<a href="#"/>').text(nomProces(proces));
			if (proces.superProcessInstanceId) {
				$a.prepend($('<small class="text-muted"/>').text(textos.subproces + ': '));
			}
			$a.append(' ').append($('<span class="label"/>')
				.addClass(proces.fi ? 'label-default' : 'label-success')
				.text(proces.fi ? textos.finalitzat : textos.enCurs));
			$a.on('click', function() {
				mostrar(proces);
				return false;
			});
			proces.$pestanya = $('<li/>').append($a).appendTo($pestanyes);
			proces.$diagrama = $('<div class="flux-diagrama"/>').hide().appendTo($diagrames);
		});
		$pestanyes.toggle(processos.length > 1);
		$arrel.toggleClass('flux-amb-pestanyes', processos.length > 1);
	}

	var ICONES = {
		startEvent: 'fa-play-circle-o', endEvent: 'fa-stop-circle-o', userTask: 'fa-user', serviceTask: 'fa-cog',
		scriptTask: 'fa-file-code-o', receiveTask: 'fa-envelope-o', sendTask: 'fa-paper-plane-o',
		manualTask: 'fa-hand-paper-o', exclusiveGateway: 'fa-code-fork', parallelGateway: 'fa-plus-square-o',
		inclusiveGateway: 'fa-circle-o-notch', eventBasedGateway: 'fa-random', callActivity: 'fa-external-link-square',
		subProcess: 'fa-object-group', intermediateCatchEvent: 'fa-pause-circle-o',
		intermediateThrowEvent: 'fa-bullhorn', boundaryEvent: 'fa-bolt'
	};

	function construirPasses() {
		$.each(passes, function(i, pas) {
			var $li = $('<li class="flux-pas"/>').attr('data-pas', i);
			$li.append($('<span class="fa fa-fw flux-pas-icona"/>').addClass(ICONES[pas.activityType] || 'fa-circle-o')
				.attr('title', pas.activityType));
			var $text = $('<div class="flux-pas-text"/>').appendTo($li);
			$text.append($('<div class="flux-pas-nom"/>').text(pas.nom || pas.activityId));
			var detall = format(pas.t);
			if (pas.assignee) {
				detall += ' · ' + pas.assignee;
			}
			$text.append($('<div class="flux-pas-detall"/>').text(detall));
			if (pas.proces.superProcessInstanceId) {
				$text.append($('<div class="flux-pas-proces"/>').text(nomProces(pas.proces)));
			}
			afegirAccionsRetroces($li, pas);
			if (pas.cancelada) {
				$li.addClass('flux-pas-cancelada').attr('title', textos.cancelada);
			} else if (!pas.tFi) {
				$li.addClass('flux-pas-encurs');
			}
			$li.on('click', function() {
				aturar();
				anarA(i);
			});
			pas.$li = $li.appendTo($passes);
		});
	}

	/**
	 * Tasques tramitades on es pot tornar (les marca el servei segons els permisos de retrocés): «Retrocedir fins
	 * aquí» (desfà també les dades, mode TEMPORAL) i «Tornar el flux aquí» (només el motor). Obren la previsualització
	 * del retrocés dins la mateixa modal.
	 */
	function afegirAccionsRetroces($li, pas) {
		if (!opcions.retrocesUrl || (!pas.retrocesAccioId && !pas.tornarFlux)) {
			return;
		}
		var $accions = $('<div class="flux-pas-accions"/>').appendTo($li);
		if (pas.retrocesAccioId) {
			$accions.append(enllac(opcions.retrocesUrl + pas.retrocesAccioId + '/retroces?mode=TEMPORAL',
				'fa-reply-all', textos.retrocedir));
		}
		$accions.append(enllac(opcions.retrocesUrl + 'flux/tasca/' + encodeURIComponent(pas.taskId) + '/retroces',
			'fa-code-fork', textos.tornarFlux));
	}

	function enllac(url, icona, titol) {
		return $('<a class="flux-pas-accio"/>').attr('href', url).attr('title', titol)
			.append($('<span class="fa"/>').addClass(icona))
			.on('click', function(e) {
				e.stopPropagation();
				aturar();
			});
	}

	/** Mostra la pestanya de la instància (i en crea el visor la primera vegada). */
	function mostrar(proces) {
		if (mostrat === proces) {
			return;
		}
		mostrat = proces;
		$.each(processos, function(i, p) {
			p.$pestanya.toggleClass('active', p === proces);
			p.$diagrama.toggle(p === proces);
		});
		if (!proces.xml) {
			proces.$diagrama.html($('<div class="flux-missatge"/>').text(textos.senseDiagrama));
			return;
		}
		if (!proces.visor) {
			proces.visor = new BpmnJS({container: proces.$diagrama[0]});
			proces.marcats = [];
			diagramaDibuixable(proces.xml).then(function(resultat) {
				if (resultat.generat) {
					$('<div class="flux-avis"/>').text(textos.disposicioAutomatica).appendTo(proces.$diagrama);
				}
				return proces.visor.importXML(resultat.xml);
			}).then(function() {
				proces.importat = true;
				proces.visor.get('eventBus').on('element.click', function(e) {
					obrirSubproces(proces, e.element);
				});
				pintarProces(proces);
				if (posicio === null) {
					enquadrar(proces);
				}
			}).catch(function(err) {
				proces.$diagrama.html($('<div class="flux-missatge text-danger"/>')
					.text(textos.noDibuixable + ': ' + (err.message || String(err))));
			});
		}
	}

	/**
	 * XML que es pot dibuixar: si el BPMN no porta la part gràfica (escrit a mà o per una altra eina), se'n genera una
	 * disposició automàtica (HeliumDisposicio, del dissenyador: designer/visor-bpmn/disposicio-automatica.js). Si no es
	 * pot llegir, es torna tal com és i en mostra l'error la importació.
	 */
	function diagramaDibuixable(xml) {
		if (!window.HeliumDisposicio) {
			return Promise.resolve({xml: xml, generat: false});
		}
		return window.HeliumDisposicio.ambDiagrama(xml).catch(function() {
			return {xml: xml, generat: false};
		});
	}

	/** Clic a una activitat de crida: obre el darrer subprocés que va iniciar. */
	function obrirSubproces(proces, element) {
		var cridat = null;
		$.each(proces.activitats, function(i, a) {
			if (a.activityId === element.id && a.calledProcessInstanceId) {
				cridat = a.calledProcessInstanceId;
			}
		});
		$.each(processos, function(i, p) {
			if (cridat && p.processInstanceId === cridat) {
				aturar();
				mostrar(p);
			}
		});
	}

	/** Estat de cada node a la posició actual. */
	function estat() {
		var limit = posicio === null ? totes.length - 1 : passes[posicio].posicioTotes;
		var actual = posicio === null ? null : passes[posicio];
		var moment = actual ? actual.t : null;
		var nodes = {};
		for (var i = 0; i <= limit; i++) {
			var a = totes[i];
			var clau = a.proces.index + '|' + a.activityId;
			var node = nodes[clau] || (nodes[clau] = {proces: a.proces, id: a.activityId, vegades: 0, classes: {}});
			node.classes['flux-visitat'] = true;
			if (a.activityType !== 'sequenceFlow') {
				node.vegades++;
			}
			// En curs: a l'estat actual, les que no han acabat; en un pas, les que en aquell moment no havien acabat
			var enCurs = a.activityType !== 'sequenceFlow' && !a.cancelada
				&& (moment === null ? !a.tFi : (a !== actual && (!a.tFi || a.tFi > moment)));
			if (enCurs) {
				node.classes['flux-actiu'] = true;
			}
			if (a === actual) {
				node.classes['flux-pas'] = true;
			}
		}
		return nodes;
	}

	function pintar() {
		var nodes = estat();
		$.each(processos, function(i, proces) {
			proces.nodes = {};
		});
		$.each(nodes, function(clau, node) {
			node.proces.nodes[node.id] = node;
		});
		$.each(processos, function(i, proces) {
			pintarProces(proces);
		});
		// Plafó
		$passes.children().removeClass('flux-pas-actual flux-pas-futur');
		if (posicio === null) {
			$posicio.text(textos.estatActual);
		} else {
			$posicio.text(textos.pas.replace('{0}', posicio + 1).replace('{1}', passes.length));
			$.each(passes, function(i, pas) {
				if (i > posicio) {
					pas.$li.addClass('flux-pas-futur');
				}
			});
			var $actual = passes[posicio].$li.addClass('flux-pas-actual');
			var top = $actual.position().top;
			if (top < 0 || top > $passes.height() - $actual.outerHeight()) {
				$passes.scrollTop($passes.scrollTop() + top - $passes.height() / 2);
			}
		}
	}

	function pintarProces(proces) {
		if (!proces.importat) {
			return;
		}
		seguir(proces);
		var canvas = proces.visor.get('canvas');
		var registre = proces.visor.get('elementRegistry');
		var overlays = proces.visor.get('overlays');
		$.each(proces.marcats, function(i, marca) {
			canvas.removeMarker(marca[0], marca[1]);
		});
		proces.marcats = [];
		overlays.remove({type: 'flux-comptador'});
		$.each(proces.nodes || {}, function(id, node) {
			if (!registre.get(id)) {
				return;
			}
			$.each(node.classes, function(classe) {
				canvas.addMarker(id, classe);
				proces.marcats.push([id, classe]);
			});
			if (node.vegades > 1) {
				overlays.add(id, 'flux-comptador', {
					position: {top: -10, right: 10},
					html: $('<span class="flux-comptador"/>').text('×' + node.vegades)[0]
				});
			}
		});
	}

	/**
	 * Enquadra el pas actual si és d'aquesta instància: si el diagrama es veu massa petit (diagrames grans ajustats a
	 * la finestra), s'hi apropa; si el pas queda fora de la vista, s'hi desplaça. A l'estat actual, tot el diagrama.
	 */
	function seguir(proces) {
		var canvas = proces.visor.get('canvas');
		if (posicio === null) {
			if (proces.seguint) {
				proces.seguint = false;
				enquadrar(proces);
			}
			return;
		}
		var pas = passes[posicio];
		var element = pas.proces === proces ? proces.visor.get('elementRegistry').get(pas.activityId) : null;
		if (!element) {
			return;
		}
		proces.seguint = true;
		var vista = canvas.viewbox();
		var centre = {x: element.x + element.width / 2, y: element.y + element.height / 2};
		if (vista.scale < 0.7) {
			canvas.zoom(0.9, centre);
			vista = canvas.viewbox();
		}
		var marge = 60;
		if (element.x < vista.x + marge || element.y < vista.y + marge
				|| element.x + element.width > vista.x + vista.width - marge
				|| element.y + element.height > vista.y + vista.height - marge) {
			canvas.viewbox({
				x: centre.x - vista.width / 2,
				y: centre.y - vista.height / 2,
				width: vista.width,
				height: vista.height
			});
		}
	}

	/**
	 * Enquadra el recorregut de la instància (els elements per on ha passat, amb els nodes en curs), centrat i sense
	 * ampliar més del 100%. En els diagrames grans, ajustar-los sencers a la finestra els faria illegibles.
	 */
	function enquadrar(proces) {
		var canvas = proces.visor.get('canvas');
		var registre = proces.visor.get('elementRegistry');
		var x1 = Infinity, y1 = Infinity, x2 = -Infinity, y2 = -Infinity;
		$.each(proces.nodes || {}, function(id) {
			var element = registre.get(id);
			if (!element) {
				return;
			}
			var punts = element.waypoints || [{x: element.x, y: element.y}, {x: element.x + element.width, y: element.y + element.height}];
			$.each(punts, function(i, p) {
				x1 = Math.min(x1, p.x); y1 = Math.min(y1, p.y); x2 = Math.max(x2, p.x); y2 = Math.max(y2, p.y);
			});
		});
		if (x1 === Infinity) {
			canvas.zoom('fit-viewport', 'auto');
			return;
		}
		var marge = 60;
		var ample = x2 - x1 + 2 * marge, alt = y2 - y1 + 2 * marge;
		var mida = canvas.viewbox().outer;
		var escala = Math.min(mida.width / ample, mida.height / alt, 1);
		var w = mida.width / escala, h = mida.height / escala;
		canvas.viewbox({x: (x1 + x2) / 2 - w / 2, y: (y1 + y2) / 2 - h / 2, width: w, height: h});
	}

	function anarA(nova) {
		posicio = nova;
		if (posicio !== null) {
			mostrar(passes[posicio].proces);
		}
		pintar();
	}

	function avancar() {
		if (posicio === null) {
			anarA(0);
		} else if (posicio + 1 < passes.length) {
			anarA(posicio + 1);
		} else {
			aturar();
			anarA(null);
		}
	}

	function reproduir() {
		if (!passes.length) {
			return;
		}
		if (posicio === null) {
			anarA(0);
		}
		temporitzador = setInterval(avancar, Number($arrel.find('.flux-velocitat').val()));
		titol($play, textos.pausa).find('.fa').removeClass('fa-play').addClass('fa-pause');
	}

	function aturar() {
		if (temporitzador) {
			clearInterval(temporitzador);
			temporitzador = null;
		}
		titol($play, textos.play).find('.fa').removeClass('fa-pause').addClass('fa-play');
	}

	/**
	 * Canvia el títol d'un botó. Els tooltips (jQuery UI a les modals, o Bootstrap) en guarden una còpia mentre es
	 * mostren: es tanquen perquè el pròxim agafi el text nou.
	 */
	function titol($boto, text) {
		$boto.attr('title', text).attr('data-original-title', text).removeData('ui-tooltip-title');
		$.each(['close', 'hide'], function(i, metode) {
			try {
				$boto.tooltip(metode);
			} catch (e) {
				// L'altra biblioteca de tooltips, o el botó encara no en té
			}
		});
		return $boto;
	}

	$play.on('click', function() {
		if (temporitzador) {
			aturar();
		} else {
			reproduir();
		}
	});
	$arrel.find('.flux-velocitat').on('change', function() {
		if (temporitzador) {
			aturar();
			reproduir();
		}
	});
	$arrel.find('.flux-boto-inici').on('click', function() {
		aturar();
		if (passes.length) {
			anarA(0);
		}
	});
	$arrel.find('.flux-boto-anterior').on('click', function() {
		aturar();
		if (passes.length) {
			anarA(posicio === null ? passes.length - 1 : Math.max(0, posicio - 1));
		}
	});
	$arrel.find('.flux-boto-seguent').on('click', function() {
		aturar();
		if (passes.length) {
			avancar();
		}
	});
	$arrel.find('.flux-boto-final').on('click', function() {
		aturar();
		anarA(null);
	});
	$(window).on('resize', function() {
		if (mostrat && mostrat.importat) {
			mostrat.visor.get('canvas').resized();
			if (posicio === null) {
				enquadrar(mostrat);
			}
		}
	});
}
