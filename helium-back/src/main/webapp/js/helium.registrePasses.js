/*
 * Previsualització al plafó de passes (pestanya Registre) de l'efecte d'una icona de retrocés, en passar-hi per sobre.
 *
 * Dades de la taula (tags registreOperacio i registrePassa):
 *   tr[data-op-id]: operacions arrel, amb data-op-data (ms), data-op-retroces (estat de retrocés),
 *                   data-op-retroces-accio (retrocés que l'ha desfet) i, les de retrocés, data-op-objectiu (operació
 *                   que desfan);
 *   td.registre-passa[data-passa-ops]: passes, amb el tipus, les operacions que representen i la que les obre;
 *   a[data-retroces-mode][data-retroces-op]: icones de retrocés (SELECTIU, TEMPORAL o REFER).
 *
 * Operacions que es desfarien: SELECTIU i REFER, només la de la icona; TEMPORAL, aquesta i les posteriors per data
 * (com RetrocesExecucioHelper). Operacions que reapareixerien (REFER): les que va desfer aquell retrocés; si alguna
 * és un altre retrocés, la que aquest desfà es tornaria a desfer.
 * Una passa desapareix si se'n desfà l'operació que l'obre (estades i vista detallada) o totes les seves operacions
 * (tasques); reapareix si estava retrocedida i se'n refà l'obertura o alguna operació.
 * On es tornaria: TEMPORAL, la passa de l'operació (la tasca que completava torna a estar activa); REFER, la passa més
 * recent (tasca o estat) que reapareix; SELECTIU d'un canvi d'estat, l'estat anterior.
 */
function registrePassesPrevisualitzacio($taules) {
	$taules.each(function() {
		var $taula = $(this);
		if (!$taula.find('td.registre-passa[data-passa-ops]').length) {
			return;
		}
		$taula.on('mouseenter', 'a[data-retroces-mode]', function() {
			registrePassesPrevisualitzar($taula, String($(this).data('retroces-mode')), String($(this).data('retroces-op')));
		});
		$taula.on('mouseleave click', 'a[data-retroces-mode]', function() {
			registrePassesNetejar($taula);
		});
	});
}

function registrePassesPrevisualitzar($taula, mode, opId) {
	registrePassesNetejar($taula);
	var ops = {};
	$taula.find('tr[data-op-id]').each(function() {
		var $tr = $(this);
		var id = String($tr.attr('data-op-id'));
		ops[id] = {
			id: Number(id),
			data: Number($tr.attr('data-op-data') || 0),
			retrocedit: $tr.attr('data-op-retroces') === 'RETROCEDIT',
			retrocesLog: String($tr.attr('data-op-retroces-accio') || ''),
			objectiu: String($tr.attr('data-op-objectiu') || '')
		};
	});
	var x = ops[opId];
	if (!x) {
		return;
	}
	var desfetes = {};
	var refetes = {};
	if (mode === 'TEMPORAL') {
		$.each(ops, function(id, op) {
			if (!op.retrocedit && (op.data > x.data || (op.data === x.data && op.id >= x.id))) {
				desfetes[id] = true;
			}
		});
	} else {
		desfetes[opId] = true;
	}
	if (mode === 'REFER') {
		$.each(ops, function(id, op) {
			if (op.retrocesLog === opId) {
				refetes[id] = true;
				// Refer un retrocés torna a desfer el que aquest desfeia
				if (op.objectiu && ops[op.objectiu]) {
					desfetes[op.objectiu] = true;
				}
			}
		});
	}
	// Passes de la més antiga a la més recent (la taula pot anar en un ordre o l'altre: data-ordre)
	var celles = $taula.find('td.registre-passa[data-passa-ops]').get();
	if ($taula.attr('data-ordre') === 'DESC') {
		celles.reverse();
	}
	var passes = celles.map(function(td) {
		var $td = $(td);
		return {
			$td: $td,
			tipus: $td.attr('data-passa-tipus'),
			ops: String($td.attr('data-passa-ops')).split(','),
			obertura: $td.attr('data-passa-obertura') ? String($td.attr('data-passa-obertura')) : null,
			retrocedida: $td.hasClass('passa-retrocedida')
		};
	});
	$.each(passes, function(i, passa) {
		var vives = $.grep(passa.ops, function(id) {
			return ops[id] && !ops[id].retrocedit;
		});
		passa.desapareix = !passa.retrocedida && (passa.obertura
				? !!desfetes[passa.obertura]
				: vives.length > 0 && $.grep(vives, function(id) { return !desfetes[id]; }).length === 0);
		passa.reapareix = passa.retrocedida && (passa.obertura
				? !!refetes[passa.obertura]
				: $.grep(passa.ops, function(id) { return refetes[id]; }).length > 0);
	});
	var desti = null;
	var i;
	if (mode === 'TEMPORAL') {
		for (i = 0; i < passes.length && !desti; i++) {
			if ($.inArray(opId, passes[i].ops) >= 0) {
				desti = passes[i];
			}
		}
	} else if (mode === 'REFER') {
		for (i = passes.length - 1; i >= 0 && !desti; i--) {
			if (passes[i].reapareix && (passes[i].tipus === 'TASCA' || passes[i].tipus === 'ESTAT')) {
				desti = passes[i];
			}
		}
	} else {
		for (i = 0; i < passes.length; i++) {
			var passa = passes[i];
			if (passa.obertura === opId && passa.tipus === 'ESTAT' && passa.desapareix) {
				for (var j = i - 1; j >= 0 && !desti; j--) {
					var anterior = passes[j];
					var esEstat = anterior.tipus === 'ESTAT' || (anterior.tipus === 'INICI' && anterior.$td.find('.passa-etiqueta').length);
					if (esEstat && !anterior.desapareix && (!anterior.retrocedida || anterior.reapareix)) {
						desti = anterior;
					}
				}
				break;
			}
		}
	}
	if (desti) {
		desti.desapareix = false;
		desti.desti = true;
	}
	$.each(passes, function(i, passa) {
		var $tr = passa.$td.closest('tr');
		if (passa.desti) {
			passa.$td.addClass('passa-desti');
			$tr.addClass('passa-previsualitza-desti');
		} else if (passa.reapareix) {
			passa.$td.addClass('passa-reapareix');
			$tr.addClass('passa-previsualitza-reapareix');
		} else if (passa.desapareix) {
			passa.$td.addClass('passa-desapareix');
			$tr.addClass('passa-previsualitza-desapareix');
		}
	});
	$taula.addClass('passes-previsualitzant');
}

function registrePassesNetejar($taula) {
	$taula.removeClass('passes-previsualitzant');
	$taula.find('td.registre-passa').removeClass('passa-desapareix passa-desti passa-reapareix');
	$taula.find('tr').removeClass('passa-previsualitza-desapareix passa-previsualitza-desti passa-previsualitza-reapareix');
}
