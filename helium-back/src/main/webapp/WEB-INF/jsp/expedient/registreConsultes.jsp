<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Registre de consultes de l'expedient: qui ha vist què i quan (només si el tipus té el registre de consultes actiu).
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.consultes.titol"/></title>
	<hel:modalHead/>
</head>
<body>
	<c:choose>
		<c:when test="${empty consultes.contingut}">
			<p class="text-muted"><spring:message code="expedient.registre.consultes.cap"/></p>
		</c:when>
		<c:otherwise>
			<c:if test="${consultes.elementsTotal > fn:length(consultes.contingut)}">
				<p class="text-muted"><spring:message code="expedient.registre.consultes.limit" arguments="${fn:length(consultes.contingut)},${consultes.elementsTotal}"/></p>
			</c:if>
			<table class="table table-striped table-bordered table-condensed">
				<thead>
					<tr>
						<th><spring:message code="expedient.document.data"/></th>
						<th><spring:message code="expedient.registre.usuari"/></th>
						<th><spring:message code="expedient.registre.consultes.element"/></th>
						<th><spring:message code="expedient.registre.consultes.descripcio"/></th>
						<th><spring:message code="expedient.registre.origen"/></th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="consulta" items="${consultes.contingut}">
						<tr>
							<td><fmt:formatDate value="${consulta.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
							<td>${fn:escapeXml(consulta.usuari)}</td>
							<td><spring:message code="auditoria.consulta.element.${consulta.element}"/></td>
							<td>
								${fn:escapeXml(consulta.descripcio)}
								<c:if test="${consulta.element == 'RESUM_DIA'}">
									<br/><a href="consultes/${consulta.id}/detall"><span class="fa fa-search"></span> <spring:message code="expedient.registre.consultes.detall"/></a>
								</c:if>
							</td>
							<td><c:if test="${not empty consulta.origen}"><spring:message code="expedient.log.origen.${consulta.origen}"/></c:if></td>
						</tr>
					</c:forEach>
				</tbody>
			</table>
		</c:otherwise>
	</c:choose>
	<p class="text-muted"><small><spring:message code="expedient.registre.consultes.peu"/></small></p>
	<div id="modal-botons" class="well">
		<button type="button" class="btn btn-default modal-tancar" name="submit" value="cancel"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
