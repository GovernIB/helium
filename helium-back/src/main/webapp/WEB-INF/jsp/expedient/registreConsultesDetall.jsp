<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Detall arxivat d'una fila "Resum del dia" del registre de consultes: les consultes d'aquell usuari i dia, llegides
	del bloc de l'auditoria arxivada (hash verificat). Des de la pestanya Registre (amb "Tornar") i des de /auditoria.
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.consultes.detall.titol"/></title>
	<hel:modalHead/>
</head>
<body>
	<c:choose>
		<c:when test="${not empty error}">
			<div class="alert alert-danger">${fn:escapeXml(error)}</div>
		</c:when>
		<c:when test="${empty detall}">
			<p class="text-muted"><spring:message code="expedient.registre.consultes.cap"/></p>
		</c:when>
		<c:otherwise>
			<p class="text-muted"><small><spring:message code="expedient.registre.consultes.detall.info"/></small></p>
			<table class="table table-striped table-bordered table-condensed">
				<thead>
					<tr>
						<th><spring:message code="expedient.document.data"/></th>
						<th><spring:message code="expedient.registre.usuari"/></th>
						<c:if test="${empty tornar}"><th><spring:message code="auditoria.filtre.expedient"/></th></c:if>
						<th><spring:message code="expedient.registre.consultes.element"/></th>
						<th><spring:message code="expedient.registre.consultes.descripcio"/></th>
						<th><spring:message code="expedient.registre.origen"/></th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="consulta" items="${detall}">
						<tr>
							<td><fmt:formatDate value="${consulta.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
							<td>${fn:escapeXml(consulta.usuari)}</td>
							<c:if test="${empty tornar}"><td>${fn:escapeXml(consulta.expedientNumero)}</td></c:if>
							<td><spring:message code="auditoria.consulta.element.${consulta.element}"/></td>
							<td>${fn:escapeXml(consulta.descripcio)}</td>
							<td><c:if test="${not empty consulta.origen}"><spring:message code="expedient.log.origen.${consulta.origen}"/></c:if></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</c:otherwise>
	</c:choose>
	<div id="modal-botons" class="well">
		<c:if test="${not empty tornar}">
			<a href="../../consultes" class="btn btn-default"><span class="fa fa-arrow-left"></span>&nbsp;<spring:message code="expedient.registre.consultes.detall.tornar"/></a>
		</c:if>
		<button type="button" class="btn btn-default modal-tancar" name="submit" value="cancel"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
