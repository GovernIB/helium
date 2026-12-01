<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Detall dels canvis d'una operació del registre: valor anterior i posterior de cada variable, document o camp de
	l'expedient, i les accions incloses en l'operació.
--%>
<c:set var="operacio" value="${detall.operacio}"/>
<html>
<head>
	<title><spring:message code="expedient.registre.canvis.titol"/></title>
	<hel:modalHead/>
	<style type="text/css">
		.registre-canvis-seccio {margin-top: 12px;}
		.registre-canvis-taula td {vertical-align: top; word-break: break-word;}
		.registre-canvis-taula td.valor {white-space: pre-wrap; font-family: monospace; font-size: 90%;}
		.registre-canvis-taula td.buit {color: #999;}
		.registre-canvis-operacio dt {width: 110px;}
		.registre-canvis-operacio dd {margin-left: 130px;}
		.registre-canvis-seccio h4 .btn {margin-top: -4px;}
		.registre-canvis-taula td.tipus {white-space: nowrap;}
	</style>
</head>
<body>
	<dl class="dl-horizontal registre-canvis-operacio">
		<dt><spring:message code="expedient.document.data"/></dt>
		<dd><fmt:formatDate value="${operacio.data}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
		<dt><spring:message code="expedient.registre.usuari"/></dt>
		<dd>${fn:escapeXml(operacio.usuari)}</dd>
		<dt><spring:message code="expedient.log.accio"/></dt>
		<dd>
			<spring:message code="expedient.log.accio.${operacio.accioTipus}" text="${operacio.accioTipus}"/>
			<c:if test="${not empty operacio.descripcio}"> · ${fn:escapeXml(operacio.descripcio)}</c:if>
		</dd>
		<c:if test="${not empty operacio.origen}">
			<dt><spring:message code="expedient.registre.origen"/></dt>
			<dd><spring:message code="expedient.log.origen.${operacio.origen}"/><c:if test="${not empty operacio.execucioMassivaId}"> #${operacio.execucioMassivaId}</c:if></dd>
		</c:if>
		<c:if test="${operacio.resultatError}">
			<dt><spring:message code="expedient.registre.filtre.resultat"/></dt>
			<dd><span class="label label-danger"><spring:message code="expedient.log.resultat.ERROR"/></span> ${fn:escapeXml(operacio.error)}</dd>
		</c:if>
	</dl>

	<c:if test="${not empty detall.avis}">
		<div class="alert alert-info">${fn:escapeXml(detall.avis)}</div>
	</c:if>

	<div class="registre-canvis-seccio">
		<h4>
			<spring:message code="expedient.registre.canvis"/>
			<c:if test="${not empty detall.canvis}">
				<button type="button" id="registre-canvis-copiar" class="btn btn-default btn-sm pull-right" title="<spring:message code='expedient.registre.canvis.copiar.info'/>">
					<span class="fa fa-clipboard"></span>&nbsp;<span class="text"><spring:message code="expedient.registre.canvis.copiar"/></span>
				</button>
			</c:if>
		</h4>
		<c:choose>
			<c:when test="${empty detall.canvis}">
				<div class="well well-small"><spring:message code="expedient.registre.canvis.cap"/></div>
			</c:when>
			<c:otherwise>
				<table id="registre-canvis-taula" class="table table-condensed table-bordered registre-canvis-taula">
					<thead>
						<tr>
							<th><spring:message code="expedient.registre.canvis.tipus"/></th>
							<th><spring:message code="expedient.registre.canvis.codi"/></th>
							<th><spring:message code="expedient.registre.retroces.ambit"/></th>
							<th><spring:message code="expedient.registre.canvis.valorAnterior"/></th>
							<th><spring:message code="expedient.registre.canvis.valorNou"/></th>
							<th><spring:message code="expedient.registre.canvis.nota"/></th>
						</tr>
					</thead>
					<tbody>
						<c:forEach var="canvi" items="${detall.canvis}">
							<tr>
								<td class="tipus"><spring:message code="expedient.registre.retroces.tipus.${canvi.tipus}"/></td>
								<td><strong>${fn:escapeXml(canvi.codi)}</strong></td>
								<td>${fn:escapeXml(canvi.ambit)}</td>
								<c:choose>
									<c:when test="${empty canvi.valorAnterior}"><td class="buit"><spring:message code="expedient.registre.canvis.desconegut"/></td></c:when>
									<c:otherwise><td class="valor">${fn:escapeXml(canvi.valorAnterior)}</td></c:otherwise>
								</c:choose>
								<c:choose>
									<c:when test="${empty canvi.valorNou}"><td class="buit"><spring:message code="expedient.registre.canvis.desconegut"/></td></c:when>
									<c:otherwise><td class="valor">${fn:escapeXml(canvi.valorNou)}</td></c:otherwise>
								</c:choose>
								<td><c:if test="${not empty canvi.nota}"><small class="text-muted">${fn:escapeXml(canvi.nota)}</small></c:if></td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</c:otherwise>
		</c:choose>
	</div>

	<c:if test="${not empty detall.efectesExterns}">
		<div class="registre-canvis-seccio">
			<h4><spring:message code="expedient.registre.canvis.efectesExterns"/></h4>
			<ul><c:forEach var="efecte" items="${detall.efectesExterns}"><li>${fn:escapeXml(efecte)}</li></c:forEach></ul>
		</div>
	</c:if>

	<c:if test="${not empty operacio.fills}">
		<div class="registre-canvis-seccio">
			<h4><spring:message code="expedient.registre.fills"/></h4>
			<table class="table table-condensed table-bordered registre-canvis-taula">
				<c:forEach var="fill" items="${operacio.fills}">
					<tr>
						<td style="white-space: nowrap;"><fmt:formatDate value="${fill.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
						<td>
							<spring:message code="expedient.log.accio.${fill.accioTipus}" text="${fill.accioTipus}"/>
							<c:if test="${not empty fill.descripcio}"> · ${fn:escapeXml(fill.descripcio)}</c:if>
							<c:if test="${not empty fill.accioParams}"><br/><small class="text-muted">${fn:escapeXml(fill.accioParams)}</small></c:if>
							<c:if test="${fill.resultatError}"><br/><span class="label label-danger"><spring:message code="expedient.log.resultat.ERROR"/></span> <small>${fn:escapeXml(fill.error)}</small></c:if>
						</td>
					</tr>
				</c:forEach>
			</table>
		</div>
	</c:if>

	<script type="text/javascript">
	// <![CDATA[
	// Copia la taula de canvis al portaretalls: en HTML (per enganxar-la com a taula) i en text separat per
	// tabuladors (per a fulls de càlcul i editors de text).
	$(document).ready(function() {
		$('#registre-canvis-copiar').on('click', function() {
			var boto = $(this);
			var taula = document.getElementById('registre-canvis-taula');
			var text = $(taula).find('tr').map(function() {
				return $(this).children('th, td').map(function() {
					return $(this).text().replace(/\s+/g, ' ').trim();
				}).get().join('\t');
			}).get().join('\n');
			var html = '<table border="1">' + taula.innerHTML + '</table>';
			var copiat = function() {
				var etiqueta = boto.find('.text');
				var original = etiqueta.data('original') || etiqueta.text();
				etiqueta.data('original', original).text('<spring:message code="expedient.registre.canvis.copiat" javaScriptEscape="true"/>');
				boto.find('.fa').removeClass('fa-clipboard').addClass('fa-check');
				setTimeout(function() {
					etiqueta.text(original);
					boto.find('.fa').removeClass('fa-check').addClass('fa-clipboard');
				}, 2000);
			};
			var copiarAmbSeleccio = function() {
				var area = $('<textarea/>').val(text).css({position: 'fixed', top: 0, left: 0, opacity: 0}).appendTo('body');
				area[0].select();
				try {
					if (document.execCommand('copy')) {
						copiat();
					}
				} finally {
					area.remove();
				}
			};
			if (navigator.clipboard && window.ClipboardItem) {
				navigator.clipboard.write([new ClipboardItem({
					'text/html': new Blob([html], {type: 'text/html'}),
					'text/plain': new Blob([text], {type: 'text/plain'})
				})]).then(copiat, copiarAmbSeleccio);
			} else if (navigator.clipboard) {
				navigator.clipboard.writeText(text).then(copiat, copiarAmbSeleccio);
			} else {
				copiarAmbSeleccio();
			}
		});
	});
	// ]]>
	</script>

	<div id="modal-botons" class="well">
		<button type="button" class="btn btn-default modal-tancar"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
