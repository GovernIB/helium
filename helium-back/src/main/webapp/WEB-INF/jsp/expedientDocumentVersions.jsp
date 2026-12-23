<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>

<html>
<head>
    <title><spring:message code="expedient.document.versions.historial"/>: ${expedientDocument.adjuntTitol}</title>
    <hel:modalHead/>
</head>

<body>

<div class="container-fluid">
    <c:choose>
    	<c:when test="errorArxiuNoUuid">
    		<div class="alert alert-warn">
                <spring:message code="expedient.document.versions.warn.arxiunoactiu"/>
            </div>
    	</c:when>
        <c:when test="${(empty arxiuDetall.versionsDocument)}">
            <c:if test="${empty versionsRetroces.versions}">
                <div class="alert alert-info">
                    <spring:message code="expedient.document.versions.cap"/>
                </div>
            </c:if>
        </c:when>
        <c:otherwise>
            <table class="table table-striped table-bordered table-condensed">
                <thead>
                    <tr>
                        <th><spring:message code="expedient.document.versions.nom"/></th>
                        <th><spring:message code="expedient.document.versions.extensio"/></th>
                        <th><spring:message code="expedient.document.versions.versio"/></th>
                        <th><spring:message code="expedient.document.versions.data"/></th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="versio" items="${arxiuDetall.versionsDocument}" varStatus="status">
                        <tr>
                            <td>${versio.nom}</td>
                            <td>${versio.eniExtensio}</td>
                            <td>${versio.eniVersio}</td>
                            <td>
                                <fmt:formatDate value="${versio.eniDataCaptura}" pattern="dd/MM/yyyy HH:mm:ss"/>
                            </td>
                            <td>
                                <!-- TODO: endpoint real de descarrega, aquest es provisional -->
                                <a class="btn btn-default btn-sm"
								   aria-label="descarregar"
                                   href="<c:url value='/expedient/${expedientId}/proces/${expedientDocument.processInstanceId}/document/${expedientDocument.id}/descarregar/versio/${versio.eniVersio}/false'/>">
                                    <span class="fa fa-download"></span>
                                </a>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </c:otherwise>
    </c:choose>

    <c:if test="${not empty versionsRetroces and (not empty versionsRetroces.versions or not empty versionsRetroces.motiu)}">
        <h4><spring:message code="expedient.document.versions.retroces"/></h4>
        <p class="text-muted"><small><spring:message code="expedient.document.versions.retroces.info"/></small></p>
        <c:if test="${not empty versionsRetroces.motiu}">
            <div class="alert alert-info">${fn:escapeXml(versionsRetroces.motiu)}</div>
        </c:if>
        <p><spring:message code="expedient.document.versions.retroces.actual"/>: <strong>${fn:escapeXml(versionsRetroces.actual)}</strong></p>
        <c:if test="${not empty versionsRetroces.versions}">
            <table class="table table-striped table-bordered table-condensed">
                <thead>
                    <tr>
                        <th><spring:message code="expedient.document.versions.retroces.abans"/></th>
                        <th><spring:message code="expedient.document.versions.data"/></th>
                        <th><spring:message code="expedient.document.versions.retroces.usuari"/></th>
                        <th><spring:message code="expedient.document.versions.nom"/></th>
                        <th><spring:message code="expedient.document.versions.versio"/></th>
                        <th></th>
                    </tr>
                </thead>
                <tbody>
                    <c:forEach var="versio" items="${versionsRetroces.versions}">
                        <tr>
                            <td>${fn:escapeXml(versio.operacio)}</td>
                            <td><fmt:formatDate value="${versio.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
                            <td>${fn:escapeXml(versio.usuari)}</td>
                            <td>${fn:escapeXml(versio.arxiuNom)}</td>
                            <td><c:if test="${not empty versio.arxiuVersio}"><spring:message code="expedient.document.versions.retroces.arxiu" arguments="${versio.arxiuVersio}"/></c:if></td>
                            <td style="white-space: nowrap;">
                                <a class="btn btn-default btn-sm" title="<spring:message code='comu.boto.descarregar'/>"
                                   href="<c:url value='/expedient/${expedientId}/proces/${processInstanceId}/document/${documentStoreId}/versionsRetroces/${versio.accioId}/descarregar'/>">
                                    <span class="fa fa-download"></span>
                                </a>
                                <c:if test="${empty versionsRetroces.motiu}">
                                    <form method="post" style="display: inline;"
                                          action="<c:url value='/modal/expedient/${expedientId}/proces/${processInstanceId}/document/${documentStoreId}/versionsRetroces/${versio.accioId}/restaurar'/>">
                                        <button type="submit" class="btn btn-primary btn-sm"
                                                onclick="return webutilConfirmarClic(this, '<spring:message code="expedient.document.versions.retroces.confirmar" javaScriptEscape="true"/>');">
                                            <span class="fa fa-undo"></span>&nbsp;<spring:message code="expedient.document.versions.retroces.restaurar"/>
                                        </button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                </tbody>
            </table>
        </c:if>
    </c:if>

</div>

<div id="modal-botons" class="well">
    <button type="button" class="btn btn-default modal-tancar" data-modal-cancel="true">
        <spring:message code="comu.boto.tancar"/>
    </button>
</div>

</body>
</html>
