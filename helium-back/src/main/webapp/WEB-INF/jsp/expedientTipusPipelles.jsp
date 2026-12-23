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

<c:set var="potDissenyarExpedientTipusAdmin" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or expedientTipus.permisAdministration
														or expedientTipus.permisDesignAdmin}"/>
<c:set var="potDissenyarExpedientTipusDelegat" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or expedientTipus.permisAdministration
														or expedientTipus.permisDesignAdmin
														or expedientTipus.permisDesignDeleg}"/>

<html>
<head>
	<title><spring:message code="expedient.tipus.pipelles.titol"/></title>
	<meta name="title" content="<spring:message code="expedient.tipus.pipelles.titol"/>"/>
	<meta name="subtitle" content="${fn:escapeXml(expedientTipus.nom)}"/>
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
</style>
<script type="text/javascript">
	$(document).ready(function() {
		heliumMenuLateral({
			menu: '#expedientTipus-menu',
			clau: 'helium.disseny.menuComprimit',
			pipellaActiva: '${pipellaActiva}',
			pipellaInicial: 'informacio',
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
	<div id="expedientTipus-pipelles" class="${menuLateral ? 'amb-menu-lateral' : 'amb-pestanyes'}">
		<nav id="expedientTipus-menu" class="${menuLateral ? 'menu-lateral' : 'menu-pestanyes'}">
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
					<div class="scroller scroller-right"><i class="glyphicon glyphicon-chevron-right"></i></div>
					<div class="wrapper">
				</c:otherwise>
			</c:choose>
			<ul class="nav ${menuLateral ? 'nav-pills nav-stacked' : 'nav-tabs pipelles'}" role="tablist">
				<li role="presentation" id="pipella-informacio"><a href="#contingut-informacio" role="tab" data-toggle="tab"><span class="fa fa-fw fa-info-circle menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.informacio"/></span></a></li>
				<c:if test="${potDissenyarExpedientTipusDelegat}">
				<li class="menu-grup"><spring:message code="expedient.tipus.menu.grup.disseny"/></li>
				</c:if>
				<c:if test="${expedientTipus.tipus == 'FLOW' && potDissenyarExpedientTipusDelegat }">
				<li role="presentation" id="pipella-definicions-proces"><a href="#contingut-definicions-proces" role="tab" data-toggle="tab"><span class="fa fa-fw fa-sitemap menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.definicions.proces"/></span></a></li>
				</c:if>
				<c:if test="${potDissenyarExpedientTipusAdmin}">
				<li role="presentation" id="pipella-variables"><a href="#contingut-variables" role="tab" data-toggle="tab"><span class="fa fa-fw fa-list-alt menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.variables"/></span></a></li>
				</c:if>
				<c:if test="${potDissenyarExpedientTipusDelegat}">
				<li role="presentation" id="pipella-documents"><a href="#contingut-documents" role="tab" data-toggle="tab"><span class="fa fa-fw fa-file-text-o menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.documents"/></span></a></li>
				</c:if>
				<c:if test="${expedientTipus.tipus == 'FLOW' && potDissenyarExpedientTipusAdmin}">
				<li role="presentation" id="pipella-tasques"><a href="#contingut-tasques" role="tab" data-toggle="tab"><span class="fa fa-fw fa-clipboard menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.tasques"/></span></a></li>
				</c:if>
				<c:if test="${potDissenyarExpedientTipusAdmin}">
				<li role="presentation" id="pipella-terminis"><a href="#contingut-terminis" role="tab" data-toggle="tab"><span class="fa fa-fw fa-clock-o menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.terminis"/></span></a></li>
				<li role="presentation" id="pipella-accions"><a href="#contingut-accions" role="tab" data-toggle="tab"><span class="fa fa-fw fa-bolt menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.accions"/></span></a></li>
				<li role="presentation" id="pipella-estats"><a href="#contingut-estats" role="tab" data-toggle="tab"><span class="fa fa-fw fa-flag menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.estats"/></span></a></li>
				</c:if>
				<c:if test="${potDissenyarExpedientTipusDelegat}">
				<li role="presentation" id="pipella-enumeracions"><a href="#contingut-enumeracions" role="tab" data-toggle="tab"><span class="fa fa-fw fa-list-ol menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.enumeracions"/></span></a></li>
				<li role="presentation" id="pipella-consultes"><a href="#contingut-consultes" role="tab" data-toggle="tab"><span class="fa fa-fw fa-search menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.consultes"/></span></a></li>
				</c:if>
				<c:if test="${potDissenyarExpedientTipusAdmin}">
				<li role="presentation" id="pipella-dominis"><a href="#contingut-dominis" role="tab" data-toggle="tab"><span class="fa fa-fw fa-cubes menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.dominis"/></span></a></li>
				<li class="menu-grup"><spring:message code="expedient.tipus.menu.grup.integracions"/></li>
				<li role="presentation" id="pipella-nti"><a href="#contingut-metadadesnti" role="tab" data-toggle="tab"><span class="fa fa-fw fa-archive menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.arxiu"/></span></a></li>
				<li role="presentation" id="pipella-integracio-tramits"><a href="#contingut-integracio-tramits" role="tab" data-toggle="tab"><span class="fa fa-fw fa-exchange menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.sistra"/></span></a></li>
				<li role="presentation" id="pipella-integracio-distribucio"><a href="#contingut-integracio-distribucio" role="tab" data-toggle="tab"><span class="fa fa-fw fa-inbox menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.distribucio"/></span></a></li>
				<li role="presentation" id="pipella-integracio-forms"><a href="#contingut-integracio-forms" role="tab" data-toggle="tab"><span class="fa fa-fw fa-pencil-square-o menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.forms"/></span></a></li>
				<li role="presentation" id="pipella-integracio-notib"><a href="#contingut-integracio-notib" role="tab" data-toggle="tab"><span class="fa fa-fw fa-paper-plane menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.notib"/></span></a></li>
				<li role="presentation" id="pipella-integracio-pinbal"><a href="#contingut-integracio-pinbal" role="tab" data-toggle="tab"><span class="fa fa-fw fa-user menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.integracio.pinbal"/></span></a></li>
				<li class="menu-grup"><spring:message code="expedient.tipus.menu.grup.altres"/></li>
				<li role="presentation" id="pipella-redireccions"><a href="#contingut-redireccions" role="tab" data-toggle="tab"><span class="fa fa-fw fa-share menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.redireccions"/></span></a></li>
				<li role="presentation" id="pipella-recursos"><a href="#contingut-recursos" role="tab" data-toggle="tab"><span class="fa fa-fw fa-paperclip menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.recursos"/></span></a></li>
				<li role="presentation" id="pipella-retroces"><a href="#contingut-retroces" role="tab" data-toggle="tab"><span class="fa fa-fw fa-history menu-icona"></span><span class="menu-text"><spring:message code="expedient.tipus.pipelles.pipella.retroces"/></span></a></li>
				</c:if>
			</ul>
			<c:if test="${not menuLateral}"></div></c:if>
		</nav>
		<div class="menu-lateral-contingut">
			<div class="tab-content">
				<div id="contingut-informacio" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/informacio"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<c:if test="${expedientTipus.tipus == 'FLOW'}">
					<div id="contingut-definicions-proces" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/definicionsProces"/>">
						<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
					</div>
				</c:if>
				<div id="contingut-variables" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/variables"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-documents" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/documents"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-tasques" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/tasques"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-terminis" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/terminis"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-accions" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/accions"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-estats" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/estats"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-enumeracions" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/enumeracions"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-dominis" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/dominis"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-consultes" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/consultes"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-metadadesnti" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/metadadesNti"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-integracio-tramits" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/integracioTramits"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-integracio-distribucio" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/integracioDistribucio"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-integracio-forms" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/integracioForms"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-integracio-notib" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/integracioNotib"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-integracio-pinbal" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/integracioPinbal"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-redireccions" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/redireccions"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-recursos" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/recursos"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
				<div id="contingut-retroces" class="tab-pane" data-href="<c:url value="/nodeco/expedientTipus/${expedientTipus.id}/retroces"/>">
					<div class="contingut-carregant"><span class="fa fa-circle-o-notch fa-spin fa-3x"></span></div>
				</div>
			</div>
		</div>
	</div>
</body>
</html>
