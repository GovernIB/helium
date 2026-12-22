<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Comparador de l'estat de l'expedient entre dos moments (inici, després d'una operació, un punt de retrocés o ara),
	calculat amb els deltes de les operacions que hi ha entremig. No retrocedeix res.
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.comparar.titol"/></title>
	<hel:modalHead/>
	<style>
		.registre-canvis-taula td {vertical-align: top; word-break: break-word;}
		.registre-canvis-taula td.valor {white-space: pre-wrap; font-family: monospace; font-size: 90%;}
		.registre-canvis-taula td.buit {color: #999;}
		.registre-canvis-taula td.tipus {white-space: nowrap;}
		.registre-comparar-form select {max-width: 42%;}
	</style>
</head>
<body>
	<c:set var="perEstats" value="${expedient.tipus.tipus == 'ESTAT'}"/>
	<form method="get" action="<c:url value="/modal/expedient/${expedient.id}/registre/comparar"/>" class="form-inline well well-small registre-comparar-form">
		<c:forEach var="camp" items="des,fins">
			<label for="comparar-${camp}"><spring:message code="expedient.registre.comparar.${camp}"/></label>
			<select id="comparar-${camp}" name="${camp}" class="form-control">
				<c:forEach var="m" items="${comparacio.moments}">
					<c:set var="seleccionat" value="${camp == 'des' ? comparacio.des : comparacio.fins}"/>
					<option value="${m.clau}"<c:if test="${m.clau == seleccionat}"> selected="selected"</c:if>>
						<c:choose>
							<c:when test="${m.tipus == 'INICI'}"><spring:message code="expedient.registre.comparar.moment.inici"/></c:when>
							<c:when test="${m.tipus == 'ARA'}"><spring:message code="expedient.registre.comparar.moment.ara"/></c:when>
							<c:when test="${m.tipus == 'PUNT'}">&#9873; ${fn:escapeXml(m.nom)} (<spring:message code="expedient.registre.punts.${m.abans ? 'abans' : 'despres'}"/> <fmt:formatDate value="${m.data}" pattern="dd/MM/yyyy HH:mm:ss"/>)</c:when>
							<c:otherwise><fmt:formatDate value="${m.data}" pattern="dd/MM/yyyy HH:mm:ss"/> · <hel:accioAuditoria tipus="${m.accioTipus}" perEstats="${perEstats}"/> · ${fn:escapeXml(m.usuari)}</c:otherwise>
						</c:choose>
					</option>
				</c:forEach>
			</select>
		</c:forEach>
		<button type="submit" class="btn btn-primary"><span class="fa fa-columns"></span>&nbsp;<spring:message code="expedient.registre.comparar.boto"/></button>
	</form>
	<p class="text-muted"><spring:message code="expedient.registre.comparar.resum" arguments="${comparacio.numOperacions},${fn:length(comparacio.canvis)}"/></p>
	<c:forEach var="avis" items="${comparacio.avisos}">
		<div class="alert alert-warning">${fn:escapeXml(avis)}</div>
	</c:forEach>
	<c:choose>
		<c:when test="${empty comparacio.canvis}">
			<div class="well well-small"><spring:message code="expedient.registre.comparar.cap"/></div>
		</c:when>
		<c:otherwise>
			<table class="table table-condensed table-bordered registre-canvis-taula">
				<thead>
					<tr>
						<th><spring:message code="expedient.registre.canvis.tipus"/></th>
						<th><spring:message code="expedient.registre.canvis.codi"/></th>
						<th><spring:message code="expedient.registre.retroces.ambit"/></th>
						<th><spring:message code="expedient.registre.comparar.valorDes"/></th>
						<th><spring:message code="expedient.registre.comparar.valorFins"/></th>
						<th><spring:message code="expedient.registre.canvis.nota"/></th>
					</tr>
				</thead>
				<tbody>
					<c:forEach var="canvi" items="${comparacio.canvis}">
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
	<div id="modal-botons" class="well">
		<a class="btn btn-default" href="<c:url value="/modal/expedient/${expedient.id}/registre/punts"/>"><span class="fa fa-flag"></span>&nbsp;<spring:message code="expedient.registre.punts"/></a>
		<button type="button" class="btn btn-default modal-tancar" name="submit" value="cancel"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
