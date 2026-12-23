<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%@ taglib uri="http://www.opensymphony.com/sitemesh/decorator" prefix="decorator"%>
<% pageContext.setAttribute("avisos",es.caib.helium.back.helper.AvisHelper.getAvisos(request));%>
<!DOCTYPE html>
<%-- Capçalera reduïda (compacta) segons la preferència de l'usuari (El meu perfil o botó sota els logos) --%>
<html lang="ca"<c:if test="${preferenciesUsuari.cabeceraReducida}"> class="capcalera-compacta"</c:if>>
<head>
	<meta charset="utf-8">
	<spring:message code="decorator.titol.default" var="titolDefault"/>
	<title>Helium: <decorator:title default="${titolDefault}"/></title>
	<meta name="viewport" content="width=device-width,initial-scale=1.0"/>
	<meta http-equiv="X-UA-Compatible" content="IE=edge,chrome=1"/>
	<meta name="description" content=""/>
	<meta name="author" content=""/>
	<link href="<c:url value="/webjars/bootstrap/3.3.6/dist/css/bootstrap.min.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/webjars/font-awesome/4.5.0/css/font-awesome.min.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/webjars/jquery-ui/1.12.0/jquery-ui.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/estils-v3.css?versio=${versioNom}"/>" rel="stylesheet">
	<link rel="shortcut icon" href="<c:url value="/img/ico/favicon.png"/>">
	<link rel="icon" type="image/png" href="<c:url value="/img/ico/favicon.png"/>">
	<script src="<c:url value="/webjars/jquery/2.0.0/jquery.min.js"/>" type="text/javascript"></script>
	<script src="<c:url value="/webjars/jquery-ui/1.12.0/jquery-ui.min.js"/>" type="text/javascript"></script>
	<!--[if lt IE 9]>
		<script src="http://html5shim.googlecode.com/svn/trunk/html5.js"></script>
		<script type='text/javascript' src="<c:url value="/js/respond.js"/>"></script>
	<![endif]-->
	<script src="<c:url value="/webjars/bootstrap/3.3.6/dist/js/bootstrap.min.js"/>"></script>
	<script src="<c:url value="/js/helium.modal.js"/>"></script>
	<script src="<c:url value="/js/webutil.common.js"/>"></script>
	<script src="<c:url value="/js/webutil.modal.js"/>"></script>
	<style>
		body {
			background-image:url(<c:url value="/img/background-pattern.jpg"/>);
			color:#666666;
			padding-top: 148px;
		}
		.navbar-right {margin-right: 0px;}
		.nav-consulta-tipus {
			color: black;
		    list-style-type: none;
		    margin-left: 30px;
		    text-align: left;
			padding-right: 15px;
		}
		.nav-consulta-tipus-generic{
			color: black;
		    text-align: left;
			padding-right: 15px;
		}

		.nav-consulta-tipus a {
			padding: 3px 0px !important;
		}
		.big-size{
			font-size: large;
		}
		.text-limit{
		    display:inline-block;
		    white-space: nowrap;
		    overflow:hidden !important;
		    text-overflow: ellipsis;
		    margin-bottom: -7px;
		}

		.text-limit.w475{
			max-width:475px;
		}
		.text-limit.w900{
			max-width:900px;
		}

		ul.ul-menu{
			margin-bottom: 5px;
		}

		.top-sep{
			margin-top: 20px;
		}

		#iniciar-expediente a{
			margin-right: 10px;
			border-bottom-right-radius: 4px;
    		border-top-right-radius: 4px;
		}
		.dada-heretada{
			color:gray !important;
		}
		#overlay {
			background-color: rgba(0,0,0, 0.25);
			color: #666666;
			position: fixed;
			height: 100%;
			width: 100%;
			z-index: 5000;
			top: 0;
			left: 0;
			float: left;
			text-align: center;
			padding-top: 25%;
		}

<c:choose>
	<c:when test="${entornActual.colorFons!=null  && not empty entornActual.colorFons}">
		.navbar-app {
			background: ${entornActual.colorFons} !important;
		}
	</c:when>
	<c:otherwise>
		<c:if test="${!empty propCapsaleraColorFons}">
			.navbar-app {
				background: propCapsaleraColorFons} !important;
			}
		</c:if>
	</c:otherwise>
</c:choose>

<c:choose>
	<c:when test="${entornActual.colorLletra!=null  && not empty entornActual.colorLletra}">
		.navbar-app .list-inline li.dropdown>a {
			color: ${entornActual.colorLletra};
		}
		.caret-white {
			border-top-color: ${entornActual.colorLletra} !important;
		}
		.list-inline.pull-right {
			color: ${entornActual.colorLletra} !important;
		}
		.navbar-app .list-inline li {
			border-right-color: ${entornActual.colorLletra} !important;
		}
		#govern-logo {
			border-right-color: ${entornActual.colorLletra} !important;
		}
	</c:when>
	<c:otherwise>
		<c:if test="${propCapsaleraColorLletra !=null  && not empty propCapsaleraColorLletra}">
			.navbar-app .list-inline li.dropdown>a {
				color: ${propCapsaleraColorLletra};
			}
			.caret-white {
				border-top-color: ${propCapsaleraColorLletra} !important;
			}
			.list-inline.pull-right {
				color: ${propCapsaleraColorLletra} !important;
			}
			.navbar-app .list-inline li {
				border-right-color: ${propCapsaleraColorLletra} !important;
			}
			#govern-logo {
				border-right-color: ${propCapsaleraColorLletra} !important;
			}
		</c:if>
	</c:otherwise>
</c:choose>

		.arrow-top {
			display: none;
			position: fixed;
			bottom: 80px;
			right: 5px;
			width: 35px;
			height: 35px;
			background-color: #ddd;
			font-size: 25px;
			text-align: center;
			cursor: pointer;
		}
	</style>
	<script type="text/javascript">
		document.alertesRefreshUrl = "<c:url value="/nodeco/missatges"/>";
		$(document).ready(function(){

			$('#menuEntorns').click(function () {
				setTimeout( function(){
						$('#searchEntorns').focus();
					}, 0);
			});

			$('#searchEntorns').on('input', function(){
				searchEntorns($('#searchEntorns').val());

			}).click(function(e){
				e.preventDefault();
				e.stopPropagation();
				$('#searchEntorns').focus().select();
				return false;
			});

			$(".dropdown-menu").css("max-height", ($(window).height() - 75) +"px");

			if($(".nav-consulta-tipus").length == 0) {
				$("#btnConsultes").remove();
			}

			// La pestanya té el mateix fons que la capçalera: la franja inferior del degradat a la seva posició
			function fonsPestanyaCapcalera() {
				var $capcalera = $('.navbar-app');
				var $pestanya = $('#capcalera-commutar');
				if ($pestanya.length == 0 || !$pestanya.is(':visible')) {
					return;
				}
				var estil = window.getComputedStyle($capcalera[0]);
				var x = $pestanya.offset().left - $capcalera.offset().left;
				$pestanya.css({
					'background-color': estil.backgroundColor != 'rgba(0, 0, 0, 0)' ? estil.backgroundColor : '',
					'background-image': estil.backgroundImage,
					'background-size': $capcalera.outerWidth() + 'px ' + $capcalera.outerHeight() + 'px',
					'background-position': (-x) + 'px bottom'
				});
			}
			fonsPestanyaCapcalera();
			$(window).on('resize', fonsPestanyaCapcalera);

			// Botó per reduir/ampliar la capçalera: es mostra en passar per sobre dels logos (o del botó) i desa la
			// preferència "Capçalera" de l'usuari (la mateixa d'El meu perfil)
			var amagarCommutar;
			$('.navbar-app .navbar-header, #capcalera-commutar').on('mouseenter', function() {
				clearTimeout(amagarCommutar);
				$('#capcalera-commutar').addClass('visible');
			}).on('mouseleave', function() {
				amagarCommutar = setTimeout(function() {
					$('#capcalera-commutar').removeClass('visible');
				}, 600);
			});
			$('#capcalera-commutar').click(function() {
				var compacta = !$('html').hasClass('capcalera-compacta');
				aplicarCapcalera(compacta);
				$(this).blur().tooltip('hide');
				$.ajax({
					type: 'POST',
					url: '<c:url value="/perfil/preferencia/capcaleraReduida"/>',
					data: {valor: compacta},
					error: function() {
						// No s'ha pogut desar: es torna a l'estat anterior
						aplicarCapcalera(!compacta);
					}
				});
			});
			function aplicarCapcalera(compacta) {
				$('html').toggleClass('capcalera-compacta', compacta);
				heliumPlaceholdersCompactes();
				$(document).trigger('heliumCapcalera', [compacta]);
				$(window).trigger('resize');
			}

			$('[title]').tooltip({container: 'body', trigger : 'hover'});

			$('#topBtn').click(function(){
				// Scroll a l'inici
				window.scrollTo({ top: 0, behavior: 'smooth' });
			})
		}).scroll(function() {
			var y = $(this).scrollTop();
			if (y > 750) {
			$('.arrow-top').fadeIn();
			} else {
			 $('.arrow-top').fadeOut();
			}
		});

		/*
		 * Camps amb data-placeholder-compacte: amb la capçalera compacta (on els filtres no mostren els títols dels
		 * camps) el placeholder passa a ser el nom del camp. Les pàgines el criden després de posar l'atribut.
		 */
		function heliumPlaceholdersCompactes() {
			var compacta = $('html').hasClass('capcalera-compacta');
			$('[data-placeholder-compacte]').each(function() {
				var $camp = $(this);
				if ($camp.attr('data-placeholder-normal') === undefined) {
					$camp.attr('data-placeholder-normal', $camp.attr('placeholder') || '');
				}
				$camp.attr('placeholder', compacta ? $camp.attr('data-placeholder-compacte') : $camp.attr('data-placeholder-normal'));
			});
		}

		function searchEntorns(text) {
			fadeoutMs = 300;
			$('.liEntorn').each(function() {
				$entorn = $(this);
				if (text == ""
						|| $('a', this).text().toLowerCase().includes(text.toLowerCase()))
				{
					$entorn.show();

				} else {
					// amaga l'entorn
					$entorn.hide(fadeoutMs);
				}
			});
		}

	</script>
	<decorator:head />
</head>
<body class="amb-capcalera">
	<!-- default v3 -->
	<div class="navbar navbar-default navbar-fixed-top navbar-app nav-container" role="navigation">
		<div class="container container-v3">
			<div class="navbar-header top-sep">
				<div class="navbar-brand">
					<div id="govern-logo" class="pull-left">
						<img src="<c:url value="/img/govern-logo.png?"/>" alt="<spring:message code='decorator.logo.govern'/>" height="80px"/>
					</div>
					<div id="app-logo" class="pull-left">
						<a href="<c:url value="/"/>">
							<img src="<c:url value="/img/logo-helium-w.png"/>" alt="Helium" />
							<span style="
							    color: white;
							    font-size: 1.5em;
							    font-weight: bold;
							    position: relative;
							    left: -1px;
							    top: -10px;
							">2</span>
						</a>
					</div>
				</div>
			</div>
			<div class="navbar-collapse collapse">
				<div class="nav navbar-nav navbar-right">
					<div class="capcalera-selectors">
					<ul class="list-inline pull-right ul-menu">
						<li class="dropdown big-size">
							<c:if test="${fn:length(entorns) gt 1}"><a id="menuEntorns" href="#" data-toggle="dropdown"></c:if>
							<span class="fa fa-cubes"></span> <span id="entornActualNom" data-toggle="tooltip" data-placement="bottom" title="${entornActual.nom}" class="text-limit w475" >${entornActual.nom}</span>
							<ul class="dropdown-menu" id="ulEntorn" role="menu" aria-labelledby="dLabel">
								<li style="display: block; min-width:350px; ">
									<span class="fa fa-search" style="position: absolute;float: left;padding-left:30px;padding-top: 10px;"></span>
									<input id="searchEntorns" class="form-control"
											placeholder="<spring:message code="perfil.usuari.filtrar"/>"
											 autocomplete="off" spellcheck="false" autocorrect="off" tabindex="1" inline="true"
										 style="padding-left: 30px; margin-left:7%; width:90% ; margin-right:9%; margin-top:2%;">
								</li>
								<c:forEach var="entorn" items="${entorns}">
									<li class="liEntorn">
										<a href="<c:url value="/index"><c:param name="entornCanviarAmbId" value="${entorn.id}"/></c:url>">${entorn.nom}</a>
									</li>
			    				</c:forEach>
							</ul>
						</li>
					</ul>
					<div class="clearfix"></div>

					<ul class="list-inline pull-right ul-menu">

						<li class="dropdown">
							<span class="fa fa-cube"></span>
							<c:if test="${fn:length(expedientTipusAccessibles) gt 0}"><a href="#" data-toggle="dropdown"></c:if>
							<c:choose>
								<c:when test="${not empty expedientTipusActual}">${expedientTipusActual.nom}</c:when>
								<c:otherwise><spring:message code="comuns.tots.tipus"/></c:otherwise>
							</c:choose>
							<c:if test="${fn:length(expedientTipusAccessibles) gt 0}"><b class="caret caret-white"></b></a></c:if>
							<ul class="dropdown-menu">
								<c:forEach var="expedientTipus" items="${expedientTipusAccessibles}">
									<li><a href="<c:url value="/index"><c:param name="expedientTipusCanviarAmbId" value="${expedientTipus.id}"/></c:url>">${expedientTipus.nom}</a></li>
								</c:forEach>
								<li class="divider"></li>
								<li><a href="<c:url value="/index"><c:param name="expedientTipusCanviarAmbId" value=""/></c:url>"><spring:message code="comuns.tots.tipus"/></a></li>
							</ul>
						</li>
						<li class="dropdown">
							<a href="#" data-toggle="dropdown">
								<span class="fa fa-user"></span> ${dadesPersona.nom} ${dadesPersona.llinatge1}
								<b class="caret caret-white"></b>
							</a>
							<ul id="ul-perfil" class="dropdown-menu" role="menu" aria-labelledby="dLabel">
								<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/modal/perfil"/>"><spring:message code='perfil.info.meu_perfil' /></a></li>
								<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/modal/execucionsMassives/user"/>"><spring:message code='comuns.massiu' /></a></li>
			    				<li><a href="<c:url value="/usuari/logout"/>"><i class="fa fa-power-off"></i> <spring:message code='login.desconnectar' /></a></li>
			    			</ul>
			    			<script type="text/javascript">
								$('#ul-perfil a').heliumEvalLink({
									alertesRefreshUrl: "<c:url value="/nodeco/missatges"/>",
									refrescarAlertes: false,
									refrescarPagina: false
								});
							</script>
						</li>
					</ul>
					</div>
					<div class="clearfix"></div>
					<div class="btn-group navbar-btn navbar-right">
						<c:choose>
							<c:when test="${entornActual.codi == preferenciesUsuari.defaultEntornCodi && preferenciesUsuari.consultaId != null}">
								<c:url var="expedientsUrl" value="/expedient/consulta/${preferenciesUsuari.consultaId}"/>
							</c:when>
							<c:otherwise>
								<c:url var="expedientsUrl" value="/expedient"/>
							</c:otherwise>
						</c:choose>

						<a id="menuExpedients" class="btn btn-primary" href="${expedientsUrl}"><spring:message code="decorator.menu.expedients"/></a>

						<a id="menuTasques" class="btn btn-primary" href="<c:url value="/tasca"/>"><spring:message code="decorator.menu.tasques"/></a>

						<c:if test="${dadesPersona.admin || potProcessarAnotacions}">
							<a id="menuAnotacions" class="btn btn-primary" href="<c:url value="/anotacio"/>"><spring:message code="decorator.menu.anotacions"/></a>
						</c:if>

						<a id="menuFluxosFirma" class="btn btn-primary" href="<c:url value="/fluxeFirma"/>"><spring:message code="decorator.menu.fluxes"/></a>

						<c:if test="${potDissenyarEntorn or potDissenyarExpedientTipus}">
							<div id="menuDisseny" class="btn-group" >
								<button class="btn btn-primary dropdown-toggle" data-toggle="dropdown"><spring:message code="comuns.disseny"/> <span class="caret"></span></button>
								<ul class="dropdown-menu">
									<c:if test="${potDissenyarEntorn or potDissenyarExpedientTipus}">
										<li><a id="menuTipusExpedient" href="<c:url value="/expedientTipus"/>"><spring:message code='decorator.menu.disseny.tipus.expedient' /></a></li>
									</c:if>
									<c:if test="${potDissenyarEntorn}">
										<li><a id="menuDefinicioProces" href="<c:url value="/definicioProces"/>"><spring:message code='decorators.entorn.defs_proces' /></a></li>
										<li><a href="<c:url value="/enumeracio"/>"><spring:message code='decorators.entorn.enumeracions' /></a></li>
										<li><a href="<c:url value="/domini"/>"><spring:message code='decorators.entorn.dominis' /></a></li>
									</c:if>
								</ul>
							</div>
						</c:if>
						<c:if test="${propOrganigramaActiu && dadesPersona.admin}">
							<div id="menuOrganitzacio" class="btn-group">
								<button class="btn btn-primary dropdown-toggle" data-toggle="dropdown"><spring:message code="decorator.menu.organitzacio"/> <span class="caret"></span></button>
								<ul class="dropdown-menu" id="organitzacio">
									<li><a href="<c:url value="/entorn-area"/>"><spring:message code='comuns.arees' /></a></li>
									<li><a href="<c:url value="/entorn-tipus-area"/>"><spring:message code='comuns.tipusArea' /></a></li>
									<li><a href="<c:url value="/entorn-carrec"/>"><spring:message code='comuns.carrecs' /></a></li>
								</ul>
							</div>
						</c:if>
							<div id="menuConsultar" class="btn-group">
								<button class="btn btn-primary dropdown-toggle" data-toggle="dropdown"><spring:message code="decorator.menu.consultar"/> <span class="caret"></span></button>
								<ul class="dropdown-menu" id="consultar">
									<c:if test="${dadesPersona.admin || (fn:length(expedientTipusAdmin) gt 0)}">
										<li><a href="<c:url value="/consultesPinbal"/>"><spring:message code='decorator.menu.consultar.consultes.pinbal' /></a></li>
									</c:if>

									<c:if test="${dadesPersona.admin || potAdministrarEntorn || (fn:length(expedientTipusAdmin) gt 0)}">
										<li><a href="<c:url value="/auditoria"/>"><spring:message code='decorator.menu.consultar.auditoria' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || (fn:length(expedientTipusAdmin) gt 0) || (fn:length(expedientTipusAccessibles) gt 0)}">
										<li><a href="<c:url value="/notificacionsNotib"/>"><spring:message code='decorator.menu.consultar.notificacions' /></a></li>
										<li><a href="<c:url value="/enviamentsPortafib"/>"><spring:message code='decorator.menu.consultar.documents.enviats.portafib' /></a></li>
									</c:if>

									<li><a id="unitatsOrganitzatives" href="<c:url value="/unitatOrganitzativa"/>"><spring:message code="decorator.menu.unitats.organitzatives"/></a></li>
									<li><a id="procediments" href="<c:url value="/procediment"/>"><spring:message code="decorator.menu.procediments"/></a></li>
								</ul>
							</div>
						<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
							<div id="menuAdministracio" class="btn-group">
								<button class="btn btn-primary dropdown-toggle" data-toggle="dropdown"><spring:message code="decorator.menu.administracio"/> <span class="caret"></span></button>
								<ul class="dropdown-menu" id="mesures">
									<c:if test="${propExpedientMonitor && potAdministrarEntorn}">
										<li><a data-toggle="modal" data-maximized="true" id="botoMonitor" href="<c:url value="/modal/monitor"/>"><spring:message code='expedient.monitor' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a data-toggle="modal" data-maximized="true" id="botoMetriques" href="<c:url value="/metriques"/>"><spring:message code='expedient.metriques' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/monitorIntegracio"/>"><spring:message code='decorator.menu.administracio.monitor.integracio' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/monitorDomini"/>"><spring:message code='decorator.menu.administracio.monitor.domini' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a data-toggle="modal" href="<c:url value="/modal/tasca/pendentsCompletar"/>"><spring:message code='decorator.menu.administracio.tasques.execucio' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin}">
									  <li><a
									     data-toggle="modal"
									     data-maximized="true"
									     href="<c:url value='/modal/tascaSegonPla'/>">
									     <spring:message code='decorator.menu.administracio.tasques.segonPla' />
									  </a></li>
									</c:if>

									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/modal/execucionsMassives/admin"/>"><spring:message code='comuns.massiu' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin}"><li><a href="<c:url value="/retroces"/>"><spring:message code='decorator.menu.administracio.retroces' /></a></li></c:if>
									<c:if test="${dadesPersona.admin}"><li><a href="<c:url value="/entorn"/>"><spring:message code='decorators.superior.entorns' /></a></li></c:if>
									<c:if test="true">
										<c:if test="${dadesPersona.admin}"><li><a href="<c:url value="/carrec"/>"><spring:message code='comuns.carrecs' /></a></li></c:if>
										<c:if test="${dadesPersona.admin}"><li><a href="<c:url value="/area"/>"><spring:message code='comuns.arees' /></a></li></c:if>
									</c:if>
									<c:if test="${dadesPersona.admin}"><li><a data-toggle="modal" data-maximized="true" href="<c:url value="/modal/configuracio/festius"/>"><spring:message code='decorators.superior.festius' /></a></li></c:if>
									<c:if test="${dadesPersona.admin}">
										<li><a data-toggle="modal" data-maximized="true" href="<c:url value="/modal/configuracio/parametres"/>"><spring:message code='decorators.superior.parametres' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a id="botoMetriques" href="<c:url value="/estadistica"/>"><spring:message code='decorators.superior.estadistica' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
										<li><a id="botoCercaTipologies" href="<c:url value="/cercadorTipologies"/>"><spring:message code='decorator.menu.administracio.cercador.tipologies' /></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin || potDissenyarAvisos}">
										<li><a id="menuAvisos" href="<c:url value="/avis"/>"><spring:message code="decorator.menu.avisos"/></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin}">
										<li><a id="excepcions" href="<c:url value="/excepcions"/>"><spring:message code="decorator.menu.excepcions"/></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin}">
										<li><a id="serveisPinbal" href="<c:url value="/serveisPinbal"/>"><spring:message code="decorator.menu.serveisPinbal"/></a></li>
									</c:if>
									<c:if test="${dadesPersona.admin}">
										<li><a id="usernames" href="<c:url value="/usernames"/>"><spring:message code="decorator.usuari.codi.mapeig"/></a></li>
									</c:if>
								</ul>
								<script type="text/javascript">
									$('#mesures a').heliumEvalLink({
										alertesRefreshUrl: "<c:url value="/nodeco/missatges"/>",
										refrescarAlertes: true,
										refrescarPagina: false
									});
								</script>
							</div>
						</c:if>
					</div>
					<c:if test="${hiHaTramitsPerIniciar}">
						<div id="iniciar-expediente" class="btn-group navbar-btn navbar-right">
							<a data-toggle="modal" data-callback="refrescarTaulaDades();" data-maximized="true" class="btn btn-primary" href="<c:url value="/expedient/iniciar"/>"><span class="fa fa-plus"></span>&nbsp;<spring:message code="expedient.llistat.accio.nou"/></a>
							<script type="text/javascript">
								function refrescarTaulaDades() {
									try {
										$('#taulaDades').dataTable().fnDraw();
									}catch(e) {
										// no hi ha cap taula de dades amb aquest id
									}
								}
								$('#iniciar-expediente a').heliumEvalLink({
									refrescarAlertes: false,
									refrescarPagina: false
								});
							</script>
						</div>
					</c:if>
				</div>
			</div>
		</div>
		<%-- Pestanya per comprimir/expandir la capçalera, alineada a l'esquerra amb el contingut --%>
		<div class="capcalera-commutar-fila">
			<div class="container container-v3">
				<button type="button" id="capcalera-commutar" class="capcalera-commutar" title="<spring:message code="decorator.capcalera.commutar"/>"><span class="fa"></span></button>
			</div>
		</div>
	</div>
	<div class="container container-v3 container-main">
		<div class="panel panel-default">
			<c:set var="decoratorMetaTitle"><decorator:getProperty property="meta.title"/></c:set>
			<c:set var="screen"><decorator:getProperty property="meta.screen"/></c:set>
			<c:set var="metaTitleIconClass"><decorator:getProperty property="meta.title-icon-class"/></c:set>
			<c:set var="decoratorMetaSubtitle"><decorator:getProperty property="meta.subtitle"/></c:set>
			<c:if test="${not empty avisos}">
			<div id="accordion">
				<c:forEach var="avis" items="${avisos}" varStatus="status">
						<div class="card avisCard ${avis.avisNivell == 'INFO' ? 'avisCardInfo':''} ${avis.avisNivell == 'WARNING' ? 'avisCardWarning':''} ${avis.avisNivell == 'ERROR' ? 'avisCardError':''}">

							<div data-toggle="collapse" data-target="#collapse${status.index}" class="card-header avisCardHeader">
								${avis.avisNivell == 'INFO' ? '<span class="fa fa-info-circle text-info"></span>':''} ${avis.avisNivell == 'WARNING' ? '<span class="fa fa-exclamation-triangle text-warning"></span>':''} ${avis.avisNivell == 'ERROR' ? '<span class="fa fa-warning text-danger"></span>':''} ${avis.assumpte}
							<button class="btn btn-default btn-xs pull-right"><span class="fa fa-chevron-down "></span></button>
							</div>

							<div id="collapse${status.index}" class="collapse" data-parent="#accordion">
								<div class="card-body avisCardBody" >${avis.missatge}</div>
							</div>
						</div>
				</c:forEach>
			</div>
		</c:if>

			<c:if test="${not empty decoratorMetaTitle}">
				<div class="panel-heading">
					<div class="row">
						<div class="col-md-10" id="capcalera-titol">
							<h2>
								<div>
									<c:if test="${not empty metaTitleIconClass}"><span class="${metaTitleIconClass}"></span></c:if>
									<div class="text-limit w900" title="${decoratorMetaTitle}">
										${decoratorMetaTitle}
										<c:if test="${not empty decoratorMetaSubtitle}">
											<small><decorator:getProperty property="meta.subtitle"/></small>
										</c:if>
									</div>
								</div>
							</h2>
						</div>
						<div class="col-md-2" id="capcalera-botons">
							<c:if test="${not empty screen && screen=='expedients'}">
								<c:if test="${not empty expedientTipusAccessiblesAmbConsultesActives}">
									<div id="btnConsultes" class="btn-group pull-right" >
										<button class="btn btn-primary dropdown-toggle" data-toggle="dropdown"><spring:message code="decorator.menu.consultes"/> <span class="caret"></span></button>
										<ul class="dropdown-menu">
											<li class="nav-consulta-tipus"><a href="<c:url value="/expedient"></c:url>"><spring:message code="decorator.menu.consultes.generic"/></a></li>
											<c:forEach var="expedientTipus" items="${expedientTipusAccessiblesAmbConsultesActives}" varStatus="consultaStatus">
												<c:if test="${empty expedientTipusActual or expedientTipusActual.id == expedientTipus.id}">
													<c:if test="${consultaStatus.index == 0}"><li class="divider"></li></c:if>
													<li class="nav-header">${expedientTipus.nom}</li>
													<c:forEach var="consulta" items="${expedientTipus.consultes}">
														<li class="nav-consulta-tipus"><a href="<c:url value="/expedient/consulta/${consulta.id}"></c:url>">${consulta.nom}</a></li>
													</c:forEach>
												</c:if>
											</c:forEach>
										</ul>
									</div>
								</c:if>
							</c:if>
						</div>
					</div>
				</div>
			</c:if>
			<div class="panel-body">
				<div id="contingut-alertes"><hel:missatges/></div>
				<decorator:body />
			</div>
		</div>
	</div>
	<div class="container container-v3 container-foot"
	     style="display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 15px;">
		<div class="app-version">
			<p style="margin: 0;">Helium ${versioNom} <span style="color:rgba(0,0,0,0);">(${versioData})</span></p>
		</div>

		<div class="govern-footer" style="flex: 1; text-align: end;">
			<a style="color: inherit" href="<c:url value="/webMap"/>"><spring:message code='decorator.menu.webMap'/></a>
		</div>

		<div class="govern-footer">
			<p style="margin: 0;">
				<img src="<c:url value="/img/govern-logo-neg.png"/>" hspace="5" height="30" alt="<spring:message code='decorator.logo.govern'/>" />
				<img src="<c:url value="/img/una_manera.png"/>" 	 hspace="5" height="30" alt="<spring:message code='decorator.logo.manera'/>" />
				<img src="<c:url value="/img/feder7.png"/>" 	     hspace="5" height="35" alt="<spring:message code='decorator.logo.feder'/>" />
				<img src="<c:url value="/img/uenegroma.png"/>"	     hspace="5" height="50" alt="<spring:message code='decorator.logo.ue'/>" />
			</p>
		</div>
	</div>

	<div id="topBtn" class="arrow-top" title="<spring:message code="decorator.arrow-top"/>">
		<span class="fa fa-4 fa-angle-double-up"></span>
	</div>

	<div id="overlay" style="display:none;">
		<span id="overlay-spin" class="fa fa-circle-o-notch fa-spin fa-3x"></span>
	</div>
</body>
</html>
