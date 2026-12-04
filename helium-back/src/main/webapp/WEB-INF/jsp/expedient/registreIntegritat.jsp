<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Resultat de la verificació de la integritat (segells encadenats) de l'auditoria de l'expedient.
--%>
<html>
<head>
	<title><spring:message code="expedient.registre.integritat.titol"/></title>
	<hel:modalHead/>
</head>
<body>
	<c:choose>
		<c:when test="${verificacio.ok}">
			<div class="alert alert-success"><span class="fa fa-check"></span>&nbsp;<spring:message code="expedient.registre.integritat.ok"/></div>
		</c:when>
		<c:otherwise>
			<div class="alert alert-danger"><span class="fa fa-exclamation-triangle"></span>&nbsp;<spring:message code="expedient.registre.integritat.error"/></div>
		</c:otherwise>
	</c:choose>
	<dl class="dl-horizontal">
		<dt><spring:message code="expedient.registre.integritat.data"/></dt>
		<dd><fmt:formatDate value="${verificacio.data}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
		<dt><spring:message code="expedient.registre.integritat.verificades"/></dt>
		<dd>${verificacio.filesVerificades}</dd>
		<dt><spring:message code="expedient.registre.integritat.pendents"/></dt>
		<dd>${verificacio.filesPendents}</dd>
		<dt><spring:message code="expedient.registre.integritat.purgades"/></dt>
		<dd>${verificacio.filesPurgades}</dd>
		<dt><spring:message code="retroces.admin.integritat.algorisme"/></dt>
		<dd><c:forEach var="algorisme" items="${verificacio.algorismes}" varStatus="st">${fn:escapeXml(algorisme)}<c:if test="${!st.last}">, </c:if></c:forEach></dd>
	</dl>
	<c:if test="${not empty verificacio.errors}">
		<ul class="text-danger">
			<c:forEach var="error" items="${verificacio.errors}"><li>${fn:escapeXml(error)}</li></c:forEach>
		</ul>
	</c:if>
	<p class="text-muted"><small><spring:message code="expedient.registre.integritat.peu"/></small></p>
	<div id="modal-botons" class="well">
		<button type="button" class="btn btn-default modal-tancar" name="submit" value="cancel"><spring:message code="comu.boto.tancar"/></button>
	</div>
</body>
</html>
