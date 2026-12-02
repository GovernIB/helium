<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form"%>
<%@ taglib uri="http://www.springframework.org/security/tags" prefix="security"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<c:set var="idioma">ca</c:set>
<%-- Navegació amb menú lateral (per defecte) o amb pestanyes, segons el perfil de l'usuari --%>
<c:set var="menuLateral" value="${not preferenciesUsuari.dissenyPestanyes}"/>
<c:set var="potDissenyarDefinicioProcesAdmin" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or definicioProces.expedientTipus.permisAdministration
														or definicioProces.expedientTipus.permisDesignAdmin}"/>
<c:set var="potDissenyarDefinicioProcesDeleg" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or definicioProces.expedientTipus.permisAdministration
														or definicioProces.expedientTipus.permisDesignAdmin
														or definicioProces.expedientTipus.permisDesignDeleg}"/>

<c:set var="expedientTipusCodi">
	<c:choose>
		<c:when test="${definicioProces.expedientTipus != null}">
			[${definicioProces.expedientTipus.codi}]</c:when>
		<c:otherwise></c:otherwise>
	</c:choose>
</c:set>

<html>
<head>
	<title><spring:message code="definicio.proces.pipelles.titol"/></title>
	<meta name="title" content="<spring:message code="definicio.proces.pipelles.titol"/>"/>
	<meta name="subtitle" content="${fn:escapeXml(definicioProces.bpmKey)} ${fn:escapeXml(expedientTipusCodi)}"/>
	<meta name="title-icon-class" content="fa fa-folder-open"/>
	<script src="<c:url value="/webjars/datatables.net/1.10.25/js/jquery.dataTables.min.js"/>"></script>
	<script src="<c:url value="/webjars/datatables.net-bs/1.10.19/js/dataTables.bootstrap.min.js"/>"></script>
	<link href="<c:url value="/webjars/datatables.net-bs/1.10.19/css/dataTables.bootstrap.min.css"/>" rel="stylesheet"></link>
	<link href="<c:url value="/css/select2.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/select2-bootstrap.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/webjars/select2/3.4.8/select2.min.js"/>"></script>
	<script src="<c:url value="/js/select2-locales/select2_locale_${idioma}.js"/>"></script>
	<script src="<c:url value="/js/moment.js"/>"></script>
	<script src="<c:url value="/js/moment-with-locales.min.js"/>"></script>
	<script src="<c:url value="/js/webutil.common.js"/>"></script>
	<script src="<c:url value="/js/webutil.datatable.js"/>"></script>
	<script src="<c:url value="/js/webutil.modal.js"/>"></script>
	<script src="<c:url value="/js/jsrender.min.js"/>"></script>
<link href="<c:url value="/css/menu-lateral.css"/>" rel="stylesheet"/>
<script src="<c:url value="/js/menu-lateral.js"/>"></script>
<style type="text/css">
	.edita {
		color: #428bca
	}
	.edita:hover {
		color: #3071a9
	}
	.right-btn {
		float: right;
		margin-top: -4px;
	}
	#definicioProces-versio {
		padding-top: 10px;
		padding-bottom: 10px;
		margin-bottom: 15px;
	}
	#definicioProces-versio .form-group {
		margin-bottom: 0;
	}
</style>
<script type="text/javascript">
	$(document).ready(function() {
		heliumMenuLateral({
			menu: '#definicioProces-menu',
			clau: 'helium.disseny.menuComprimit',
			pipellaActiva: '${pipellaActiva}',
			pipellaInicial: 'detall',
			textPlegar: '<spring:message code="expedient.tipus.menu.plegar" javaScriptEscape="true"/>',
			textDesplegar: '<spring:message code="expedient.tipus.menu.desplegar" javaScriptEscape="true"/>',
			carregar: carregaTab
		});
	});

	function carregaTab(targetHref) {
		//mostrem cada cop l'icona de càrrega
		$(targetHref).html('<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>');
		$(targetHref).load(
			$(targetHref).data('href'),
			function (responseText, textStatus, jqXHR) {
				if (textStatus == 'error') {
					modalAjaxErrorFunction(jqXHR, textStatus);
				} else {
					$(this).data('loaded', 'true');
				}
			}
		);
	}
</script>

</head>
<body>

<c:choose>
	<c:when test="${not empty definicioProces and potDissenyarDefinicioProcesDeleg}">

	<c:if test="${not menuLateral}">
		<form id="definicioProces-versio" class="well form-horizontal">
			<hel:inputSelect required="false" emptyOption="false" name="versions" textKey="definicio.proces.pipelles.definicio.proces.actual" optionItems="${versions}" optionValueAttribute="codi" optionTextAttribute="valor"/>
		</form>
	</c:if>
	<div id="definicioProces-pipelles" class="${menuLateral ? 'amb-menu-lateral' : 'amb-pestanyes'}">
		<nav id="definicioProces-menu" class="${menuLateral ? 'menu-lateral' : 'menu-pestanyes'}">
			<c:choose>
				<c:when test="${menuLateral}">
					<div class="menu-lateral-capcalera">
						<hel:vistaDisseny pestanyes="false"/>
						<button type="button" class="menu-lateral-commutar"><span class="fa fa-angle-double-left"></span></button>
					</div>
				</c:when>
				<c:otherwise>
					<hel:vistaDisseny pestanyes="true"/>
					<div class="scroller scroller-left"><i class="glyphicon glyphicon-chevron-left"></i></div>
					<%-- Amb pestanyes, l'enllaç per tornar al tipus d'expedient va fora de la llista, alineat a la dreta --%>
					<c:if test="${param.origen == 'expedientTipus' and not empty definicioProces.expedientTipus}">
						<a class="menu-tornar-pestanyes" href="<c:url value="/expedientTipus/${definicioProces.expedientTipus.id}?pipellaActiva=definicions-proces"/>"><span class="fa fa-arrow-left"></span>&nbsp;<spring:message code="definicio.proces.menu.tornar.tipus"/></a>
					</c:if>
					<div class="scroller scroller-right"><i class="glyphicon glyphicon-chevron-right"></i></div>
					<div class="wrapper">
				</c:otherwise>
			</c:choose>
			<ul class="nav ${menuLateral ? 'nav-pills nav-stacked' : 'nav-tabs pipelles'}" role="tablist">
				<li id="pipella-detall"><a href="#contingut-detall" role="tab" data-toggle="tab"><span class="fa fa-fw fa-info-circle menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.detalls"/></span></a></li>
				<c:if test="${potDissenyarDefinicioProcesAdmin}">
				<li id="pipella-tasques"><a href="#contingut-tasques" role="tab" data-toggle="tab"><span class="fa fa-fw fa-clipboard menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.tasques"/></span></a></li>
				<li id="pipella-variables"><a href="#contingut-variables" role="tab" data-toggle="tab"><span class="fa fa-fw fa-list-alt menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.variables"/></span></a></li>
				</c:if>
				<li id="pipella-documents"><a href="#contingut-documents" role="tab" data-toggle="tab"><span class="fa fa-fw fa-file-text-o menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.documents"/></span></a></li>
				<c:if test="${potDissenyarDefinicioProcesAdmin}">
				<li id="pipella-terminis"><a href="#contingut-terminis" role="tab" data-toggle="tab"><span class="fa fa-fw fa-clock-o menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.terminis"/></span></a></li>
				<li id="pipella-accions"><a href="#contingut-accions" role="tab" data-toggle="tab"><span class="fa fa-fw fa-bolt menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.accions"/></span></a></li>
				<li id="pipella-editor"><a href="#contingut-editor" role="tab" data-toggle="tab"><span class="fa fa-fw fa-object-group menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.editor"/></span></a></li>
				<li id="pipella-recursos"><a href="#contingut-recursos" role="tab" data-toggle="tab"><span class="fa fa-fw fa-paperclip menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.pipelles.pipella.recursos"/></span></a></li>
				</c:if>
				<%-- Accés des de la pipella de definicions de procés del tipus d'expedient: opció per tornar-hi --%>
				<c:if test="${menuLateral and param.origen == 'expedientTipus' and not empty definicioProces.expedientTipus}">
					<li class="menu-separador"></li>
					<li class="menu-tornar"><a href="<c:url value="/expedientTipus/${definicioProces.expedientTipus.id}?pipellaActiva=definicions-proces"/>"><span class="fa fa-fw fa-arrow-left menu-icona"></span><span class="menu-text"><spring:message code="definicio.proces.menu.tornar.tipus"/></span></a></li>
				</c:if>
			</ul>
			<c:if test="${not menuLateral}"></div></c:if>
		</nav>
		<div class="menu-lateral-contingut">
			<c:if test="${menuLateral}">
				<form id="definicioProces-versio" class="well form-horizontal">
					<hel:inputSelect required="false" emptyOption="false" name="versions" textKey="definicio.proces.pipelles.definicio.proces.actual" optionItems="${versions}" optionValueAttribute="codi" optionTextAttribute="valor"/>
				</form>
			</c:if>
			<div class="tab-content">
				<div id="contingut-detall" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/detall"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-tasques" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/tasca"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-variables" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/variable"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-documents" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/documents"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-terminis" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/terminis"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-accions" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/accions"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-editor" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/editor"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-recursos" class="tab-pane" data-href="<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/recurs"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
			</div>
		</div>
	</div>
		<script type="text/javascript">
		// <![CDATA[
			$(document).ready(function() {
				$('#versions').val('${definicioProces.id}').change();
				$('#versions').change(function() {
					// adapta els enllaços
					const definicioProcesId = $(this).val();
					$('#contingut-detall').data('href', '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/detall');
					$('#contingut-tasques').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/tasca');
					$('#contingut-variables').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/variable');
					$('#contingut-documents').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/documents');
					$('#contingut-terminis').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/terminis');
					$('#contingut-accions').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/accions');
					$('#contingut-editor').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/editor');
					$('#contingut-recursos').data('href',  '<c:url value="/nodeco/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId+'/recurs');
					window.history.pushState(null, null, '<c:url value="/definicioProces/${definicioProces.bpmKey}/"/>'+definicioProcesId + window.location.search);
					// recarrega la pipella activa
					carregaTab($('#definicioProces-menu li.active > a').attr('href'));
				});
			});
		//]]>
		</script>
	</c:when>
	<c:otherwise>
		<div class="well well-small"><spring:message code='definicio.proces.pipelles.cap'/></div>
	</c:otherwise>
</c:choose>
</body>
</html>
