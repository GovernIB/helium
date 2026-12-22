<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Punts de retrocés amb nom de l'expedient: els que marquen els usuaris (estat del moment) i els handlers (estat
	d'abans de l'operació on s'executen). Tornar-hi obre la previsualització del retrocés temporal.
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.punts.titol"/></title>
	<hel:modalHead/>
	<style>
		.registre-punts-taula td {vertical-align: middle !important;}
		.registre-punts-taula td.accions {white-space: nowrap; text-align: right;}
		.registre-punts-taula form {display: inline;}
	</style>
</head>
<body>
	<p class="text-muted"><spring:message code="expedient.registre.punts.info"/></p>
	<c:choose>
		<c:when test="${empty punts}">
			<div class="well well-small"><spring:message code="expedient.registre.punts.cap"/></div>
		</c:when>
		<c:otherwise>
			<table class="table table-striped table-bordered table-condensed registre-punts-taula">
				<thead>
					<tr>
						<th><spring:message code="expedient.registre.punts.nom"/></th>
						<th><spring:message code="expedient.document.data"/></th>
						<th><spring:message code="expedient.registre.usuari"/></th>
						<th><spring:message code="expedient.registre.punts.estat"/></th>
						<th></th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="punt" items="${punts}">
						<tr>
							<td><span class="fa fa-flag text-primary"></span>&nbsp;<strong>${fn:escapeXml(punt.nom)}</strong>
								<br/><small class="text-muted"><spring:message code="expedient.registre.punts.origen.${punt.origen}"/></small></td>
							<td><fmt:formatDate value="${punt.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
							<td>${fn:escapeXml(punt.usuari)}</td>
							<td>
								<spring:message code="expedient.registre.punts.${punt.abans ? 'abans' : 'despres'}"/>
								<c:if test="${not empty punt.operacioDescripcio}">
									<hel:accioAuditoria tipus="${punt.operacioDescripcio}" perEstats="${expedient.tipus.tipus == 'ESTAT'}"/>
									(<fmt:formatDate value="${punt.operacioData}" pattern="dd/MM/yyyy HH:mm:ss"/>)
								</c:if>
							</td>
							<td class="accions">
								<a class="btn btn-default btn-sm" href="<c:url value="/modal/expedient/${expedient.id}/registre/comparar?des=punt:${punt.id}&fins=ara"/>" title="<spring:message code='expedient.registre.punts.comparar.info'/>"><span class="fa fa-columns"></span>&nbsp;<spring:message code="expedient.registre.punts.comparar"/></a>
								<c:if test="${expedient.permisLogManage}">
									<c:choose>
										<c:when test="${not empty punt.retrocesAccioId}">
											<a class="btn btn-primary btn-sm" href="<c:url value="/modal/expedient/${expedient.id}/registre/punts/${punt.id}/retroces"/>" title="<spring:message code='expedient.registre.punts.tornar.info'/>"><span class="fa fa-undo"></span>&nbsp;<spring:message code="expedient.registre.punts.tornar"/></a>
										</c:when>
										<c:otherwise>
											<button type="button" class="btn btn-default btn-sm" disabled="disabled" title="${fn:escapeXml(punt.motiu)}"><span class="fa fa-undo"></span>&nbsp;<spring:message code="expedient.registre.punts.tornar"/></button>
										</c:otherwise>
									</c:choose>
									<form method="post" action="<c:url value="/modal/expedient/${expedient.id}/registre/punts/${punt.id}/esborrar"/>" onsubmit="return webutilConfirmarEnviament(event, this, '<spring:message code="expedient.registre.punts.esborrar.confirmacio" javaScriptEscape="true"/>');">
										<button type="submit" class="btn btn-default btn-sm" title="<spring:message code='expedient.registre.punts.esborrar'/>"><span class="fa fa-trash"></span></button>
									</form>
								</c:if>
							</td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</c:otherwise>
	</c:choose>
	<c:if test="${expedient.permisLogManage}">
		<form method="post" action="<c:url value="/modal/expedient/${expedient.id}/registre/punts"/>" class="form-inline well well-small">
			<label for="punt-nom"><spring:message code="expedient.registre.punts.nou"/></label>
			<input type="text" id="punt-nom" name="nom" class="form-control" maxlength="255" required="required" style="width: 50%;" placeholder="<spring:message code='expedient.registre.punts.nou.placeholder'/>"/>
			<button type="submit" class="btn btn-primary"><span class="fa fa-flag"></span>&nbsp;<spring:message code="expedient.registre.punts.marcar"/></button>
		</form>
	</c:if>
	<div id="modal-botons" class="well">
		<a class="btn btn-default" href="<c:url value="/modal/expedient/${expedient.id}/registre/comparar"/>"><span class="fa fa-columns"></span>&nbsp;<spring:message code="expedient.registre.comparar"/></a>
		<button type="button" class="btn btn-default modal-tancar" name="submit" value="cancel"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
