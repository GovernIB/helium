<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Flux de l'expedient (modal de la pestanya Registre): el diagrama de cada instància de procés (principal i
	subprocessos, una pestanya per instància) amb els nodes en curs i el recorregut del motor, i un plafó a la dreta
	amb els passos per ordre que es poden reproduir (js/helium.registreFlux.js, css/registreFlux.css).
	El visor és el de bpmn-js, copiat pel build del dissenyador a /designer/visor-bpmn (scripts/copiar-visor-bpmn.mjs).
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.flux.titol"/></title>
	<hel:modalHead/>
	<link href="<c:url value="/designer/visor-bpmn/diagram-js.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/designer/visor-bpmn/bpmn-js.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/designer/visor-bpmn/bpmn-font/css/bpmn.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/registreFlux.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/designer/visor-bpmn/bpmn-navigated-viewer.production.min.js"/>"></script>
	<script src="<c:url value="/designer/visor-bpmn/disposicio-automatica.js"/>"></script>
	<script src="<c:url value="/js/helium.registreFlux.js"/>"></script>
</head>
<body>
	<div id="flux" class="flux">
		<div class="flux-principal">
			<ul class="nav nav-tabs flux-pestanyes"></ul>
			<div class="flux-diagrames">
				<div class="flux-missatge"><span class="fa fa-circle-o-notch fa-spin"></span>&nbsp;<spring:message code="expedient.registre.flux.carregant"/></div>
			</div>
			<div class="flux-llegenda">
				<span class="flux-llegenda-actiu"><spring:message code="expedient.registre.flux.llegenda.actiu"/></span>
				<span class="flux-llegenda-pas"><spring:message code="expedient.registre.flux.llegenda.pas"/></span>
				<span class="flux-llegenda-visitat"><spring:message code="expedient.registre.flux.llegenda.visitat"/></span>
				<span class="flux-llegenda-comptador">&times;2</span> <spring:message code="expedient.registre.flux.llegenda.comptador"/>
			</div>
		</div>
		<div class="flux-plafo">
			<div class="flux-controls">
				<div class="btn-group btn-group-sm">
					<button type="button" class="btn btn-default flux-boto-inici" title="<spring:message code='expedient.registre.flux.inici'/>"><span class="fa fa-fast-backward"></span></button>
					<button type="button" class="btn btn-default flux-boto-anterior" title="<spring:message code='expedient.registre.flux.anterior'/>"><span class="fa fa-step-backward"></span></button>
					<button type="button" class="btn btn-primary flux-boto-play" title="<spring:message code='expedient.registre.flux.play'/>"><span class="fa fa-play"></span></button>
					<button type="button" class="btn btn-default flux-boto-seguent" title="<spring:message code='expedient.registre.flux.seguent'/>"><span class="fa fa-step-forward"></span></button>
					<button type="button" class="btn btn-default flux-boto-final" title="<spring:message code='expedient.registre.flux.final'/>"><span class="fa fa-fast-forward"></span></button>
				</div>
				<select class="form-control input-sm flux-velocitat" title="<spring:message code='expedient.registre.flux.velocitat'/>">
					<option value="2000">0,5&times;</option>
					<option value="1000" selected="selected">1&times;</option>
					<option value="500">2&times;</option>
					<option value="250">4&times;</option>
				</select>
			</div>
			<div class="flux-posicio"></div>
			<ol class="flux-passes"></ol>
		</div>
	</div>
	<script type="text/javascript">
	// <![CDATA[
	$(document).ready(function() {
		registreFlux({
			arrel: '#flux',
			dadesUrl: '<c:url value="/expedient/${expedient.id}/registre/flux/dades"/>',
			retrocesUrl: '<c:url value="/modal/expedient/${expedient.id}/registre/"/>',
			textos: {
				senseVisor: '<spring:message code="expedient.registre.flux.senseVisor" javaScriptEscape="true"/>',
				error: '<spring:message code="expedient.registre.flux.error" javaScriptEscape="true"/>',
				senseProcessos: '<spring:message code="expedient.registre.flux.senseProcessos" javaScriptEscape="true"/>',
				historicPurgat: '<spring:message code="expedient.registre.flux.historicPurgat" javaScriptEscape="true"/>',
				senseDiagrama: '<spring:message code="expedient.registre.flux.senseDiagrama" javaScriptEscape="true"/>',
				noDibuixable: '<spring:message code="expedient.registre.flux.noDibuixable" javaScriptEscape="true"/>',
				disposicioAutomatica: '<spring:message code="expedient.registre.flux.disposicioAutomatica" javaScriptEscape="true"/>',
				subproces: '<spring:message code="expedient.registre.flux.subproces" javaScriptEscape="true"/>',
				enCurs: '<spring:message code="expedient.registre.flux.enCurs" javaScriptEscape="true"/>',
				finalitzat: '<spring:message code="expedient.registre.flux.finalitzat" javaScriptEscape="true"/>',
				cancelada: '<spring:message code="expedient.registre.flux.cancelada" javaScriptEscape="true"/>',
				estatActual: '<spring:message code="expedient.registre.flux.estatActual" javaScriptEscape="true"/>',
				pas: '<spring:message code="expedient.registre.flux.pas" javaScriptEscape="true"/>',
				play: '<spring:message code="expedient.registre.flux.play" javaScriptEscape="true"/>',
				pausa: '<spring:message code="expedient.registre.flux.pausa" javaScriptEscape="true"/>',
				obrirSubproces: '<spring:message code="expedient.registre.flux.obrirSubproces" javaScriptEscape="true"/>',
				retrocedir: '<spring:message code="expedient.registre.flux.retrocedir" javaScriptEscape="true"/>',
				tornarFlux: '<spring:message code="expedient.registre.flux.tornarFlux" javaScriptEscape="true"/>'
			}
		});
	});
	// ]]>
	</script>
</body>
</html>
