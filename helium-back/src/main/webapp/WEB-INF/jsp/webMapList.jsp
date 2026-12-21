<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<c:set var="idioma">ca</c:set>
<html>
<head>
	<title><spring:message code='decorator.menu.webMap'/></title>
	<meta name="title" content="<spring:message code='decorator.menu.webMap'/>"/>
	<meta name="subtitle" content="<spring:message code="sitemap.description" arguments="Helium"/>"/>
	<meta name="screen" content="webMap">
	<meta name="title-icon-class" content="fa fa-folder"/>
	<link href="<c:url value="/css/select2.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/select2-bootstrap.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/webjars/select2/3.4.8/select2.min.js"/>"></script>
	<script src="<c:url value="/js/select2-locales/select2_locale_${idioma}.js"/>"></script>
	<script src="<c:url value="/webjars/datatables.net/1.10.25/js/jquery.dataTables.min.js"/>"></script>
	<script src="<c:url value="/js/jsrender.min.js"/>"></script>
	<script src="<c:url value="/js/jquery/jquery.maskedinput.js"/>"></script>
</head>
<body>
<div class="container">
	<!-- Sección principal: Expedientes y tareas -->
	<section aria-labelledby="seccio-principal">
		<h2 id="seccio-principal"><spring:message code="sitemap.seccio.principal"/></h2>
		<ul>
			<c:choose>
				<c:when test="${entornActual.codi == preferenciesUsuari.defaultEntornCodi && preferenciesUsuari.consultaId != null}">
					<c:url var="expedientsUrl" value="/expedient/consulta/${preferenciesUsuari.consultaId}"/>
				</c:when>
				<c:otherwise>
					<c:url var="expedientsUrl" value="/expedient"/>
				</c:otherwise>
			</c:choose>
			<li><a href="${expedientsUrl}"><spring:message code="decorator.menu.expedients"/></a></li>
			<li><a href="<c:url value="/tasca"/>"><spring:message code="decorator.menu.tasques"/></a></li>
			<c:if test="${dadesPersona.admin || potProcessarAnotacions}">
				<li><a href="<c:url value="/anotacio"/>"><spring:message code="decorator.menu.anotacions"/></a></li>
			</c:if>
			<li><a href="<c:url value="/fluxeFirma"/>"><spring:message code="decorator.menu.fluxes"/></a></li>
		</ul>
	</section>

	<!-- Sección: Diseño -->
	<c:if test="${potDissenyarEntorn or potDissenyarExpedientTipus}">
		<section aria-labelledby="seccio-disseny">
			<h2 id="seccio-disseny"><spring:message code="comuns.disseny"/></h2>
			<ul>
				<c:if test="${potDissenyarEntorn or potDissenyarExpedientTipus}">
					<li><a href="<c:url value="/expedientTipus"/>"><spring:message code='decorator.menu.disseny.tipus.expedient' /></a></li>
				</c:if>
				<c:if test="${potDissenyarEntorn}">
					<li><a href="<c:url value="/definicioProces"/>"><spring:message code='decorators.entorn.defs_proces' /></a></li>
					<li><a href="<c:url value="/enumeracio"/>"><spring:message code='decorators.entorn.enumeracions' /></a></li>
					<li><a href="<c:url value="/domini"/>"><spring:message code='decorators.entorn.dominis' /></a></li>
				</c:if>
			</ul>
		</section>
	</c:if>

	<!-- Sección: Organización -->
	<c:if test="${propOrganigramaActiu && dadesPersona.admin}">
		<section aria-labelledby="seccio-organitzacio">
			<h2 id="seccio-organitzacio"><spring:message code="decorator.menu.organitzacio"/></h2>
			<ul>
				<li><a href="<c:url value="/entorn-area"/>"><spring:message code='comuns.arees' /></a></li>
				<li><a href="<c:url value="/entorn-tipus-area"/>"><spring:message code='comuns.tipusArea' /></a></li>
				<li><a href="<c:url value="/entorn-carrec"/>"><spring:message code='comuns.carrecs' /></a></li>
			</ul>
		</section>
	</c:if>

	<!-- Sección: Consultar -->
	<section aria-labelledby="seccio-consultar">
		<h2 id="seccio-consultar"><spring:message code="decorator.menu.consultar"/></h2>
		<ul>
			<c:if test="${dadesPersona.admin || (fn:length(expedientTipusAdmin) gt 0)}">
				<li><a href="<c:url value="/consultesPinbal"/>"><spring:message code='decorator.menu.consultar.consultes.pinbal' /></a></li>
			</c:if>
			<c:if test="${dadesPersona.admin || (fn:length(expedientTipusAdmin) gt 0) || (fn:length(expedientTipusAccessibles) gt 0)}">
				<li><a href="<c:url value="/notificacionsNotib"/>"><spring:message code='decorator.menu.consultar.notificacions' /></a></li>
				<li><a href="<c:url value="/enviamentsPortafib"/>"><spring:message code='decorator.menu.consultar.documents.enviats.portafib' /></a></li>
			</c:if>
			<li><a href="<c:url value="/unitatOrganitzativa"/>"><spring:message code="decorator.menu.unitats.organitzatives"/></a></li>
			<li><a href="<c:url value="/procediment"/>"><spring:message code="decorator.menu.procediments"/></a></li>
		</ul>
	</section>

	<!-- Sección: Administración -->
	<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
		<section aria-labelledby="seccio-administracio">
			<h2 id="seccio-administracio"><spring:message code="decorator.menu.administracio"/></h2>

			<!-- Subsección: Monitorización -->
			<h3><spring:message code="sitemap.administracio.monitoritzacio"/></h3>
			<ul>
				<c:if test="${propExpedientMonitor && potAdministrarEntorn}">
					<li><a href="<c:url value="/modal/monitor"/>"><spring:message code='expedient.monitor' /></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/metriques"/>"><spring:message code='expedient.metriques' /></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/monitorIntegracio"/>"><spring:message code='decorator.menu.administracio.monitor.integracio' /></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/monitorDomini"/>"><spring:message code='decorator.menu.administracio.monitor.domini' /></a></li>
				</c:if>
			</ul>

			<!-- Subsección: Tareas y ejecución -->
			<h3><spring:message code="sitemap.administracio.tasques"/></h3>
			<ul>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/modal/tasca/pendentsCompletar"/>"><spring:message code='decorator.menu.administracio.tasques.execucio' /></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin}">
					<li><a href="<c:url value='/modal/tascaSegonPla'/>"><spring:message code='decorator.menu.administracio.tasques.segonPla' /></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/modal/execucionsMassives/admin"/>"><spring:message code='comuns.massiu' /></a></li>
				</c:if>
			</ul>

			<!-- Subsección: Configuración -->
			<h3><spring:message code="sitemap.administracio.configuracio"/></h3>
			<ul>
				<c:if test="${dadesPersona.admin}">
					<li><a href="<c:url value="/entorn"/>"><spring:message code='decorators.superior.entorns' /></a></li>
					<li><a href="<c:url value="/carrec"/>"><spring:message code='comuns.carrecs' /></a></li>
					<li><a href="<c:url value="/area"/>"><spring:message code='comuns.arees' /></a></li>
					<li><a href="<c:url value="/modal/configuracio/festius"/>"><spring:message code='decorators.superior.festius' /></a></li>
					<li><a href="<c:url value="/modal/configuracio/parametres"/>"><spring:message code='decorators.superior.parametres' /></a></li>
				</c:if>
			</ul>

			<!-- Subsección: Estadísticas y búsquedas -->
			<h3><spring:message code="sitemap.administracio.estadistiques"/></h3>
			<ul>
				<c:if test="${dadesPersona.admin || potAdministrarEntorn}">
					<li><a href="<c:url value="/estadistica"/>"><spring:message code='decorators.superior.estadistica' /></a></li>
					<li><a href="<c:url value="/cercadorTipologies"/>"><spring:message code='decorator.menu.administracio.cercador.tipologies' /></a></li>
				</c:if>
			</ul>

			<!-- Subsección: Gestión -->
			<h3><spring:message code="sitemap.administracio.gestio"/></h3>
			<ul>
				<c:if test="${dadesPersona.admin || potDissenyarAvisos}">
					<li><a href="<c:url value="/avis"/>"><spring:message code="decorator.menu.avisos"/></a></li>
				</c:if>
				<c:if test="${dadesPersona.admin}">
					<li><a href="<c:url value="/excepcions"/>"><spring:message code="decorator.menu.excepcions"/></a></li>
					<li><a href="<c:url value="/serveisPinbal"/>"><spring:message code="decorator.menu.serveisPinbal"/></a></li>
					<li><a href="<c:url value="/usernames"/>"><spring:message code="decorator.usuari.codi.mapeig"/></a></li>
				</c:if>
			</ul>
		</section>
	</c:if>
</div>
</body>
</html>
