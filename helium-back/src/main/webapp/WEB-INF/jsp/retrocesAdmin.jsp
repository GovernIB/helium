<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Administració del retrocés i de l'auditoria: darrera purga, volum i configuració efectiva per tipus d'expedient
	(paràmetres de l'aplicació, sobreescrivibles a la pipella del tipus) i purga manual.
--%>
<html>
<head>
	<title><spring:message code="retroces.admin.titol"/></title>
	<meta name="title" content="<spring:message code='retroces.admin.titol'/>"/>
	<meta name="title-icon-class" content="fa fa-history"/>
	<style type="text/css">
		.retroces-admin td.num, .retroces-admin th.num {text-align: right; white-space: nowrap;}
		.retroces-admin .panel {margin-bottom: 15px;}
	</style>
</head>
<body>
	<div class="retroces-admin">
		<div class="panel panel-default">
			<div class="panel-heading"><strong><spring:message code="retroces.admin.purga"/></strong></div>
			<div class="panel-body">
				<dl class="dl-horizontal">
					<dt><spring:message code="retroces.admin.purga.programacio"/></dt>
					<dd><code>${fn:escapeXml(estat.purgaCron)}</code></dd>
					<dt><spring:message code="retroces.admin.purga.darrera"/></dt>
					<dd>
						<c:choose>
							<c:when test="${empty estat.purgaDataInici}"><spring:message code="retroces.admin.purga.mai"/></c:when>
							<c:otherwise>
								<fmt:formatDate value="${estat.purgaDataInici}" pattern="dd/MM/yyyy HH:mm:ss"/>
								<c:choose>
									<c:when test="${empty estat.purgaDataFi}"> <span class="label label-info"><spring:message code="retroces.admin.purga.enCurs"/></span></c:when>
									<c:otherwise> → <fmt:formatDate value="${estat.purgaDataFi}" pattern="dd/MM/yyyy HH:mm:ss"/></c:otherwise>
								</c:choose>
								<small class="text-muted">(${fn:escapeXml(estat.purgaNode)})</small>
							</c:otherwise>
						</c:choose>
					</dd>
					<c:if test="${not empty estat.purgaDataFi}">
						<dt><spring:message code="retroces.admin.purga.resultat"/></dt>
						<dd><spring:message code="retroces.admin.purga.comptadors" arguments="${estat.purgaExpedients},${estat.purgaOperacions},${estat.purgaDocuments}"/></dd>
					</c:if>
					<c:if test="${not empty estat.purgaError}">
						<dt><spring:message code="expedient.log.resultat.ERROR"/></dt>
						<dd class="text-danger">${fn:escapeXml(estat.purgaError)}</dd>
					</c:if>
				</dl>
				<form method="post" action="<c:url value="/retroces/purgar"/>" onsubmit="return webutilConfirmarEnviament(event, this, '<spring:message code="retroces.admin.purga.confirmar" javaScriptEscape="true"/>');">
					<button type="submit" class="btn btn-primary"><span class="fa fa-eraser"></span>&nbsp;<spring:message code="retroces.admin.purga.ara"/></button>
				</form>
			</div>
		</div>

		<table class="table table-striped table-bordered table-condensed">
			<thead>
				<tr>
					<th><spring:message code="auditoria.filtre.tipus"/></th>
					<th><spring:message code="retroces.admin.actiu"/></th>
					<th class="num"><spring:message code="auditoria.resum.operacions"/></th>
					<th class="num"><spring:message code="retroces.admin.mida"/></th>
					<th class="num" title="<spring:message code='retroces.admin.regles.info'/>"><spring:message code="retroces.admin.regles"/></th>
					<th><spring:message code="retroces.admin.arxivat"/></th>
					<th class="num"><spring:message code="retroces.admin.retencio"/></th>
					<th></th>
				</tr>
			</thead>
			<tbody>
				<c:forEach var="tipus" items="${estat.tipus}">
					<tr>
						<td>${fn:escapeXml(tipus.codi)} <small class="text-muted">${fn:escapeXml(tipus.nom)}</small></td>
						<td><c:choose><c:when test="${tipus.actiu}"><span class="fa fa-check text-success"></span></c:when><c:otherwise><span class="fa fa-times text-muted"></span></c:otherwise></c:choose></td>
						<td class="num">${tipus.operacions}</td>
						<td class="num"><fmt:formatNumber value="${tipus.bytes / 1024}" maxFractionDigits="0"/> KB</td>
						<td class="num">${tipus.purgaDies} d · ${tipus.purgaDiesFinalitzat} d · ${tipus.purgaMaxOperacions}</td>
						<td>
							<c:choose>
								<c:when test="${tipus.arxivatMode == 'DOCUMENT'}"><spring:message code="retroces.admin.arxivat.document" arguments="${tipus.arxivatDiesFinalitzat}"/></c:when>
								<c:otherwise><spring:message code="retroces.admin.arxivat.no"/></c:otherwise>
							</c:choose>
						</td>
						<td class="num">
							<c:choose><c:when test="${tipus.degradarAnys > 0}">${tipus.degradarAnys}</c:when><c:otherwise>—</c:otherwise></c:choose>
							/
							<c:choose><c:when test="${tipus.purgaAnys > 0}">${tipus.purgaAnys}</c:when><c:otherwise>—</c:otherwise></c:choose>
						</td>
						<td>
							<form method="post" action="<c:url value="/retroces/purgar"/>" style="margin: 0;">
								<input type="hidden" name="expedientTipusId" value="${tipus.id}"/>
								<button type="submit" class="btn btn-default btn-xs" title="<spring:message code='retroces.admin.purga.tipus'/>"><span class="fa fa-eraser"></span></button>
							</form>
						</td>
					</tr>
				</c:forEach>
				<c:if test="${empty estat.tipus}">
					<tr><td colspan="8"><spring:message code="retroces.admin.cap"/></td></tr>
				</c:if>
			</tbody>
		</table>
		<p class="text-muted">
			<small><spring:message code="retroces.admin.peu"/></small>
			<a class="btn btn-default btn-xs" data-toggle="modal" data-maximized="true" href="<c:url value="/modal/configuracio/parametres?pestanya=retroces"/>"><span class="fa fa-cog"></span>&nbsp;<spring:message code="decorators.superior.parametres"/></a>
		</p>
	</div>
</body>
</html>
