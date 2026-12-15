(function($) {
	$.fn.contextMenu = function (settings) {
        return this.each(function () {
            $(this).on("contextmenu", function (e) {
            	$(this).append('<ul class="dropdown-menu" id="dropdown-menu-context'+$(this).data('id')+'" style="display:none">'+$("td", this).find('.dropdown-menu').html()+'</ul>');
            	$(this).contextMenu({
				    menuSelector: "#dropdown-menu-context"+$(this).data('id'),
				    menuSelected: function (invokedOn, selectedMenu) {}
				});
    			$('#dropdown-menu-context'+$(this).data('id')+' a').heliumEvalLink({
    				refrescarAlertes: true,
    				refrescarPagina: false
    			});
            	if($('.dropdown-menu').is(":visible") == false) {
	                $(settings.menuSelector)
	                    .data("invokedOn", $(e.target))
	                    .show()
	                    .offset({position: "absolute", left:getLeftLocation(e), top:getTopLocation(e)})
	                    .off('click')
	                    .on('click', function (e) {
	                        $(this).hide();

	                        var $invokedOn = $(this).data("invokedOn");
	                        var $selectedMenu = $(e.target);

	                        settings.menuSelected.call(this, $invokedOn, $selectedMenu);
	                });
            	}
                return false;
            });
            $(document).click(function () {
        		$(settings.menuSelector).hide();
            });
        });
        function getLeftLocation(e) {
            var mouseWidth = e.pageX+5;
            var pageWidth = $(window).width();
            var menuWidth = $(settings.menuSelector).width();

            if (mouseWidth + menuWidth > pageWidth &&
                menuWidth < mouseWidth) {
                return mouseWidth - menuWidth;
            }
            return mouseWidth;
        }
        function getTopLocation(e) {
            var mouseHeight = e.pageY+5;
            var pageHeight = $(window).height();
            var menuHeight = $(settings.menuSelector).height();

            if (mouseHeight + menuHeight > pageHeight &&
                menuHeight < mouseHeight) {
                return mouseHeight - menuHeight;
            }
            return mouseHeight;
        }
    };
	$.fn.heliumDataTable = function(options) {
		return this.filter("table").each(function() {
			var settings = $.extend({
				paginacio: true,
				backgroundColor: "white",
				infoOcultar: false,
				ajaxRefrescarTaula: true,
				ajaxRefrescarAlertes: true,
				ajaxRefrescarPagina: false,
				modalRefrescarTaula: true,
				modalRefrescarAlertes: true,
				modalRefrescarPagina: false,
				ajaxRequestType: "GET"
			}, options);
			var taula = $(this);
			var aoColumns = [];
			var aaSorting = [];
			var aProps = [];
			$('thead th', this).each(function() {
				var sortable = ($(this).data("rdt-sortable") !== undefined) ? $(this).data("rdt-sortable") === true : true;
				var visible = ($(this).data("rdt-visible") !== undefined) ? $(this).data("rdt-visible") === true: true;
				aoColumns.push({"bSortable": sortable, "bVisible": visible});
				if ($(this).data("rdt-sorting"))
					aaSorting.push([aoColumns.length - 1, $(this).data("rdt-sorting")]);
				aProps.push($(this).data("rdt-property"));
				$("[data-rdt-content]", this).each(function() {
					$(this).css("display", "none");
				});
			});
            //make sure menu closes on any click
            $(document).click(function () {
                $(settings.menuSelector).hide();
            });
			var seleccioActiva = $(this).data("rdt-seleccionable");
			var seleccioColumna = 0;
			var seleccioUrl;
			if (seleccioActiva && $(this).data("rdt-seleccionable-columna"))
				seleccioColumna = $(this).data("rdt-seleccionable-columna");
			if (seleccioActiva && settings.ajaxSourceUrl) {
				seleccioUrl = settings.ajaxSourceUrl;
				seleccioUrl = seleccioUrl.substring(0, seleccioUrl.lastIndexOf("/")) + "/selection";
			}
			var ordenacioActiva = $(this).data("rdt-ordenable");
			var ordenacioUrl;
			if (ordenacioActiva && settings.ajaxSourceUrl) {
				ordenacioUrl = settings.ajaxSourceUrl;
				ordenacioUrl = ordenacioUrl.substring(0, ordenacioUrl.lastIndexOf("/")) + "/move";
			}
			var paginacioActiva = true;
			if ($(this).attr("data-rdt-paginable")) {
				paginacioActiva = ($(this).data("rdt-paginable") == 'true');
			}
			var reduirParametres = $(this).data("rdt-reduir-parametres");
			var ajaxErrorFunction = function ( jqXHR, exception) {
				if (jqXHR.status === 0) {
					if (!userAborted(jqXHR))
						alert.error('Not connected. Verify network.');
					else
						console.warn("Datatables: User cancels request");
	            } else if (jqXHR.status == 404) {
	                alert('Requested page not found [404].');
	            } else if (jqXHR.status == 500) {
	                alert('Internal server error [500].');
	            } else if (exception === 'parsererror') {
	                alert('Requested JSON parse failed.');
	            } else if (exception === 'timeout') {
	                alert('Timeout error.');
	            } else if (exception === 'abort') {
	            	console.error('Ajax request aborted.');
	            } else {
	                alert('Unknown error:\n' + jqXHR.responseText);
	            }
			};
			var dataTableLinkClick = function() {
				// Confirmació amb la modal pròpia (webutilConfirmar); en acceptar es repeteix el clic
				if ($(this).data('rdt-link-confirm') && !this._confirmat) {
					var enllac = this;
					webutilConfirmar($(this).data('rdt-link-confirm'), function() {
						enllac._confirmat = true;
						enllac.click();
					});
					return false;
				}
				this._confirmat = false;
				var confirmat = true;
				var ajax = ($(this).data("rdt-link-ajax") !== undefined) ? $(this).data("rdt-link-ajax") === true : false;
				var callback = ($(this).data("rdt-link-callback") != undefined) ? $(this).data("rdt-link-callback") : false;
				var modal = ($(this).data("rdt-link-modal") !== undefined) ? $(this).data("rdt-link-modal") === true : false;
				var refrescarTaulaFunction = function(data, callback) {
					if (taula !== null) {
						var refrescat = false;
						$('.dataTables_paginate li', taula.parent()).each(function() {
							if ($(this).hasClass('active')) {
								$('a', this).click();
								refrescat = true;
							}
						});
						if (!refrescat)
							taula.dataTable().fnDraw();
						if (refrescat && callback) {
							executeCallbackFunction(data);
						}
					}
				};
				var refrescarPaginaFunction = function() {
					window.parent.location.reload();
				};
				var refrescarAlertesFunction = function() {
					$.ajax({
						url: settings.alertesRefreshUrl,
						async: false,
						timeout: 20000,
						success: function (data) {
							$('#contingut-alertes *').remove();
							$('#contingut-alertes').append(data);
						},
						error: ajaxErrorFunction
					});
				};
				var executeCallbackFunction = function(data) {
					//alert('REF. CALLBACK');
					var scb = callback;
					var sep = scb.indexOf('(');
					if ( sep != -1) {
						callbackFunctionName = scb.substring(0, sep);
						callbackFunctionParams = scb.substring(sep + 1, scb.lastIndexOf(')')).split(",");
						datatableExecuteFunctionByName(callbackFunctionName, window, callbackFunctionParams, data);
					}
				};
				if (confirmat) {
					if (ajax) {
						var ajaxUrl = $(this).attr("href");
						// if (ajaxUrl.indexOf("../") != -1)
						// 	ajaxUrl = ajaxUrl.substr(0, ajaxUrl.lastIndexOf("../") + "../".length) + "ajax/" + ajaxUrl.substr(ajaxUrl.lastIndexOf("../") + "../".length);
						// else
						// 	ajaxUrl = "ajax/" + ajaxUrl;
						$.ajax({
							type: "GET",
							url: ajaxUrl,
							async: false,
							timeout: 20000,
							success: function( data ) {
								if (settings.ajaxRefrescarTaula)
									refrescarTaulaFunction(data, callback);
								if (settings.ajaxRefrescarPagina)
									refrescarPaginaFunction();
								if (settings.ajaxRefrescarAlertes && settings.alertesRefreshUrl)
									refrescarAlertesFunction();
							},
							error: ajaxErrorFunction
						});
						return false;
					} else if (modal) {
						var modalDivId = taula.attr('id') + "_modal";
						if ($('#' + modalDivId).length === 0)
							taula.parent().append('<div id="' + modalDivId + '"></div>');
						$('#' + modalDivId).heliumModal({
							modalUrl: $(this).attr("href"),
							maximize: $(this).data("rdt-link-modal-maximize"),
							minHeight:  $(this).data("rdt-link-modal-min-height"),
							callback:  $(this).data("rdt-link-callback"),
							ajax:  $(this).data("rdt-link-ajax"),
							dataTable: taula,
							refrescarPagina: settings.modalRefrescarPagina,
							refrescarAlertes: settings.modalRefrescarAlertes,
							refrescarTaula: settings.modalRefrescarTaula,
							alertesRefreshUrl: settings.alertesRefreshUrl
						});
						return false;
					} else {
						return true;
					}
				} else {
					return false;
				}
			};
			if ($(this).data("rdt-filtre-form-id")) {
				var filtreFormId = $(this).data("rdt-filtre-form-id");
				$('button[type=submit][name=accio]').click(function() {
					if ($('input[name=accio]', $(this).parent()).length === 0) {
						$(this).after('<input type="hidden" name="accio" value="' + $(this).val() + '"/>');
					} else {
						$('input[name=accio]', $(this).parent()).val($(this).val());
					}
					return true;
				});
				$('#' + filtreFormId).on('submit', function() {
					var accio = $('input[name=accio]', $('#' + filtreFormId)).val();
					var refrescar = false;
					if (accio == 'netejar') {
						// Si el botó de netejar té la propietat de refrescar es recarregarà la pàgina sencera
						refrescar = $('[name="accio"][value="netejar"]', $('#' + filtreFormId)).data('refrescar');
						if (!refrescar) {
							$(':input', '#' + filtreFormId)
							.not(':button, :submit, :reset, :hidden')
							.val('')
							.removeAttr('checked')
							.removeAttr('selected');
							$(':input.select2-offscreen', '#' + filtreFormId).not(':disabled').select2("val", "", true);
							//netejam l'estat dels botons del filtre
							$(':button.filtre-button', '#' + filtreFormId).removeClass("active");
						}
					}
					$.ajax({
						type: "POST",
						url: $('#' + filtreFormId).attr('action'),
						data: $('#' + filtreFormId).serialize(),
						async: false
					});
					if (refrescar)
						location.reload(true);
					else
						taula.dataTable().fnDraw();
					return false;
				});
			}
			var dataTableParams = {
				"iDisplayLength": ($(this).data("rdt-display-length-default") != undefined) ? $(this).data("rdt-display-length-default") : 10,
				"aLengthMenu": [[10, 50, 100], [10, 50, 100]],
				"aaSorting": aaSorting,
				"aoColumns": aoColumns,
				"bAutoWidth": false,
				"bProcessing": settings.ajaxSourceUrl !== null,
				"bServerSide": settings.ajaxSourceUrl !== null,
				"bPaginate": paginacioActiva,
				"oLanguage": {"sUrl": settings.localeUrl},
				"fnPreDrawCallback": function() {
					if (!$("tbody .datatable-dades-carregant", taula).length)
						$("tbody", taula).append("<div class='datatable-dades-carregant'><span class='fa fa-circle-o-notch fa-spin fa-3x'></span></div>");
				},
				"fnDrawCallback": function(oSettings) {
					$('.datatable-dades-carregant', this).hide();
					// Selector d'elements per pàgina com a grup de botons, com als llistats de webutil.datatable.js
					$('div.dataTables_length', this.closest('.dataTables_wrapper')).each(function() {
						var $label = $('label', this);
						var $select = $('select', this);
						if ($select.length == 0 || $label.data('processed')) {
							return;
						}
						var $botons = $('<div class="btn-group"></div>');
						$('option', $select).each(function() {
							var actiu = $(this).val() == $select.val();
							$botons.append('<button type="button" value="' + $(this).val() + '" class="btn btn-default' + (actiu ? ' active' : '') + '">' + $(this).text() + '</button>');
						});
						$label.css('display', 'none').data('processed', true);
						$(this).prepend($botons);
						$('button', $botons).on('click', function() {
							$('button', $botons).removeClass('active');
							$(this).addClass('active');
							$select.val($(this).val()).trigger('change');
						});
					});
					$('.dataTables_info', this.parent()).removeClass('hidden');
					if (oSettings.aoData.length === 0)
						$('.dataTables_info', this.parent()).addClass('hidden');
					if (settings.infoOcultar)
						$('.dataTables_info', this.parent()).addClass('hidden');
					$("a", this.parent()).on('click', dataTableLinkClick);
					if (seleccioActiva) {
						$(".tooltip").hide();
						$("th:eq(" + seleccioColumna + ")", taula).html('<input type="checkbox"/>');
						var canviSeleccio = function(ids) {
							var seleccio = [];
							$.ajax({
								dataType: "json",
								type: "POST",
								url: seleccioUrl,
								data: {ids: ids},
								async: false,
								success: function(data) {
									$("td input.rdt-seleccio[type=checkbox]", taula).each(function(index) {
										this.checked = false;
										for (var i = 0; i < data.length; i++) {
											if (data[i] == $(this).val()) {
												this.checked = true;
												break;
											}
										}
										seleccio = data;
									});
								},
								timeout: 20000,
								error: ajaxErrorFunction
							});
							if ($("td input.rdt-seleccio[type=checkbox]", taula).length > 0) {
								var checkedAll = true;
								$("td input.rdt-seleccio[type=checkbox]", taula).each(function() {
									if (!this.checked)
										checkedAll = false;
								});
								if (checkedAll)
									$("th:eq(" + seleccioColumna + ") input[type=checkbox]", taula)[0].checked = true;
							}
							return seleccio;
						};
						$("th:eq(" + seleccioColumna + ") input[type=checkbox]", taula).on('click', function() {
							var ids = "";
							var checked = this.checked;
							var numChecks = $("td input.rdt-seleccio[type=checkbox]", taula).length;
							$("td input.rdt-seleccio[type=checkbox]", taula).each(function(index) {
								if (!checked)
									ids += "-";
								ids += $(this).val();
								if (index < numChecks - 1)
									ids += ",";
							});
							var seleccionat = canviSeleccio(ids);
							if (settings.seleccioCallback)
								settings.seleccioCallback(seleccionat);
						});
						$("td input.rdt-seleccio[type=checkbox]", taula).on('click', function() {
							var ids = (this.checked) ? $(this).val() : "-" + $(this).val();
							var seleccionat = canviSeleccio(ids);
							if (!this.checked)
								$("th:eq(" + seleccioColumna + ") input[type=checkbox]", taula)[0].checked = false;
							if (settings.seleccioCallback)
								settings.seleccioCallback(seleccionat);
						});
						var seleccionat = canviSeleccio();
						if (settings.seleccioCallback)
							settings.seleccioCallback(seleccionat);
					}
					if (ordenacioActiva) {
						$("tbody", taula).sortable({
							cursor: 'move',
							update: function(e, ui) {
								var metaDadaId = ui.item.data('id');
								var newIndex = ui.item.index();
								var sortUrl = ordenacioUrl + "/" + metaDadaId + "/" + newIndex;
								$.ajax({
									url: sortUrl,
									async: false,
									timeout: 20000,
									success: function (data) {
										taula.dataTable().fnDraw();
									},
									error: ajaxErrorFunction
								});
							},
							helper: function(e, ui) {
								ui.children().each(function() {
									$(this).width($(this).width());
								});
								return ui;
							}
						});
					}
					if (settings.drawCallback)
						settings.drawCallback(oSettings);
					$('[title]').tooltip({container: 'body'});
				},
				"fnRowCallback": function(nRow, aData, iDisplayIndex, iDisplayIndexFull) {
					$('th', this).each(function() {
						var index = $(this).index();
						var propName = $(this).data('rdt-property');
                        var propTipus = $(this).data('tipus');
						var propIndex = aProps.indexOf(propName);

                        var content = aData[propIndex];
                        if(propTipus == 'REGISTRE' && content && content.length > 0) {
                            var jsonContent = JSON.parse(content);
                            var numFiles = (Array.isArray(jsonContent) ? jsonContent[0] : jsonContent).v?.length || 0;
                            var el = $("td:eq(" + index + ")", nRow);
                            var btn = $(`<button onclick="showRegistre(this)" class="btn btn-default"><span class="fa fa-table"/><span> ${numFiles} files</span></button>`);
                            btn.attr('data-content', content);
                            el.html(btn);
                        }

                        if (propIndex === 0 && propName == 'id') {
							$(nRow).data('id', aData[propIndex]);
						}
						$('[data-rdt-content]', this).each(function() {
							$("td:eq(" + index + ")", nRow).html(this.innerHTML);
						});
					});
					$('th[data-rdt-template]', this).each(function() {
						var index = $(this).index();
						var dataObj = [];
						for (var i = 0; i < aData.length; i++) {
							var propName = aProps[i];
							dataObj[propName.replace(".", "_")] = aData[i];
						}
						var templateData = new Array(dataObj);
						$("td:eq(" + index + ")", nRow).html(
							$("#" + $(this).data('rdt-template')).render(
								templateData, {
									alert: function(text) {
										alert(text);
									},
									eval: function(expression) {
										return eval(expression);
									}
								}
							)
						);
						if ($(this).data('rdt-context') && $("td:eq(" + index + ")", nRow).find('.dropdown-menu').length > 0) {
							$(nRow).contextMenu({
							    menuSelector: "#dropdown-menu-context"+$(nRow).data('id'),
							    menuSelected: function (invokedOn, selectedMenu) {}
							});
						}
					});
					$('th[data-rdt-type]', this).each(function() {
						var index = $(this).index();
						var propIndex = aProps.indexOf($(this).data('rdt-property'));
						var property = aData[propIndex];
						if (property === null) {
							$("td:eq(" + index + ")", nRow).empty();
						} else {
							var type = $(this).data('rdt-type');
							if (type.indexOf('date') === 0 || type.indexOf('time') != -1) {
								var data = new Date(property);
								var horaAmbFormat = "";
								var dataAmbFormat;
								if (type.indexOf('time') != -1) {
									var hores = ("00" + data.getHours()).slice(-2);
									var minuts = ("00" + data.getMinutes()).slice(-2);
									var segons = ("00" + data.getSeconds()).slice(-2);
									horaAmbFormat = hores + ":" + minuts + ":" + segons;
								}
								if (type.indexOf('date') === 0) {
									var dia = ("00" + data.getDate()).slice(-2);
									var mes = ("00" + (data.getMonth() + 1)).slice(-2);
									var any = data.getFullYear();
									dataAmbFormat = dia + "/" + mes + "/" + any;
									if (type == 'datetime') {
										dataAmbFormat += " " + horaAmbFormat;
									}
								} else {
									dataAmbFormat = horaAmbFormat;
								}
								$("td:eq(" + index + ")", nRow).html(dataAmbFormat);
							} else if (type == 'time') {
								var data = new Date(property);
								var hores = ("00" + data.getHours()).slice(-2);
								var minuts = ("00" + data.getMinutes()).slice(-2);
								var segons = ("00" + data.getSeconds()).slice(-2);
								var dataAmbFormat = hores + ":" + minuts + ":" + segons;
								$("td:eq(" + index + ")", nRow).html(dataAmbFormat);
							}
						}
					});
					if (seleccioActiva) {
						$("td:eq(" + seleccioColumna + ")", nRow).html('<input class="rdt-seleccio" type="checkbox" value="' + aData[seleccioColumna] + '"/>');
					}
					if (settings.rowClickCallback) {
						// Ajuda en passar per sobre de la fila (tooltip del navegador, apareix al cap d'un segon)
						if (taula.data('rdt-fila-ajuda'))
							ajudaFila(nRow, taula.data('rdt-fila-ajuda'));
						$('td', nRow).each(function() {
							var clickable = $('input', this).length == 0 && $('button', this).length == 0;
							if (clickable) {
								$(this).mouseenter(function() {
									$(this).css('cursor', 'pointer');
								});
								$(this).mouseleave(function() {
									$(this).css('cursor', 'auto');
								});
								$(this).click(function(event) {
									settings.rowClickCallback($(this).closest('tr')[0], event);
								});
							}
						});
					}
				},
				"fnServerParams": function(aoData) {
					if ($(this).data("rdt-button-template") && $(this).data("rdt-button-template").length > 0) {
						$.templates("templateNew", $("#" + $(this).data('rdt-button-template')).html());
						$('#dataTables_new', this.parent()).html($.render.templateNew());
					}
					$('.datatable-dades-carregant', this).show();
					if (settings.serverParamsCallback)
						settings.serverParamsCallback(aoData);
				}
			};
			if (settings.ajaxSourceUrl !== null) {
				dataTableParams.sAjaxSource = settings.ajaxSourceUrl;
				var ajaxRequestType = settings.ajaxRequestType;
				dataTableParams.fnServerData = function (sSource, aoData, fnCallback, oSettings) {
					if (reduirParametres)
						aoData = aoData.filter(checkParametreNecessari);
					for (var i = 0; i < aProps.length; i++) {
						aoData.push({"name": "aProp_" + i, "value": aProps[i]});
					}
					$.ajax({
						dataType: "json",
						type: ajaxRequestType,
						url: sSource,
						data: aoData,
						success: fnCallback,
						error: function (xhr, textStatus, errorThrown) {
							$('.datatable-dades-carregant', this).hide();
							ajaxErrorFunction(xhr, textStatus, errorThrown);
						}
					});
				};
			}
			$(this).dataTable(dataTableParams);
		});
	};
}(jQuery));

// Ajuda d'una fila: es mostra on és el cursor quan s'hi atura un segon (els tooltips de Bootstrap es col·loquen
// respecte de l'element, no del cursor)
function ajudaFila(fila, text) {
	var temporitzador = null;
	var amagar = function() {
		clearTimeout(temporitzador);
		$('#rdt-ajuda-fila').remove();
	};
	$(fila).on('mousemove', function(e) {
		amagar();
		// Les cel·les amb botons o caselles (Accions, selecció) no responen al clic de la fila, i sobre els enllaços el
		// clic tampoc fa el que diu l'ajuda
		var cella = $(e.target).closest('td');
		if ($(e.target).closest('a').length || $('button, input', cella).length)
			return;
		temporitzador = setTimeout(function() {
			var ajuda = $('<div id="rdt-ajuda-fila" class="tooltip bottom in" role="tooltip"><div class="tooltip-arrow"></div><div class="tooltip-inner"></div></div>');
			$('.tooltip-inner', ajuda).text(text);
			ajuda.css({position: 'fixed', top: (e.clientY + 18) + 'px', left: e.clientX + 'px', 'pointer-events': 'none'});
			$('body').append(ajuda);
			ajuda.css('margin-left', -(ajuda.outerWidth() / 2) + 'px');
		}, 1000);
	}).on('mouseleave click', amagar);
}

function checkParametreNecessari(parametre) {
	var necessari = true;
	if (parametre.name != null &&
			(
				parametre.name.startsWith("bRegex_")
				|| parametre.name.startsWith("sSearch_")
				|| parametre.name.startsWith("bSortable_")
				|| parametre.name.startsWith("bSearchable_")
			)
		)
	{
		necessari = false;
	}
	return necessari
}

function datatableExecuteFunctionByName(functionName, context /*, args */) {
	var argsarr = [].slice.call(arguments).splice(2);
	var args = argsarr[0];
	for (var i = 0; i < args.length; i++)
		args[i] = args[i].trim();
	args.push(argsarr[1]);
	var namespaces = functionName.split(".");
	var func = namespaces.pop();
	for(var i = 0; i < namespaces.length; i++) {
		context = context[namespaces[i]];
	}
	if (context[func] === undefined)
		return false;
	return context[func].apply(this, args);
}

/** Retorna true si ha estat l'usuari que ha apretat la tecla ESC o
 * ha navegat cap a una altra pàgina.
 */
function userAborted(xhr) {
	return !xhr.getAllResponseHeaders();
}
