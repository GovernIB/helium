<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<c:set var="idioma">ca</c:set>
<c:set var="potDissenyarDefinicioProcesAdmin" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or definicioProces.expedientTipus.permisAdministration
														or definicioProces.expedientTipus.permisDesignAdmin}"/>

<script src="<c:url value="/js/webutil.common.js"/>"></script>
<script src="<c:url value="/js/webutil.modal.js"/>"></script>

<script type="text/javascript" src="<c:url value="/js/jquery/jquery.tablednd.js"/>"></script>

<style type="text/css">
	#definicioProces-info dt {
		color: #999;
		font-style: italic;
		font-weight: normal;
		float: left;
		width: 20em;
		margin: 0 0 0 0;
		padding: .2em .5em;
	}
	#definicioProces-info dd {
		font-size: medium;
		font-weight: bold;
		margin: 0 0 0 0;
		padding: .2em .5em;
	}
</style>

<c:choose>
	<c:when test="${not empty definicioProces}">
		<div class="row info-amb-eines">
		<div class="${potDissenyarDefinicioProcesAdmin ? 'col-md-9' : 'col-md-12'}">
		<form class="well">
			<div id="definicioProces-info" class="row">
				<div class="col-md-12">
					<dl>
						<dt><spring:message code="definicio.proces.detall.camp.id"/></dt>
						<dd>${definicioProces.idPerMostrar}</dd>
						<dt><spring:message code="definicio.proces.detall.camp.codi"/></dt>
						<dd>${definicioProces.bpmKey}</dd>
						<dt><spring:message code="definicio.proces.detall.camp.versio"/></dt>
						<dd>${definicioProces.versio}</dd>
						<c:if test="${not empty definicioProces.etiqueta}">
							<dt><spring:message code="definicio.proces.detall.camp.etiqueta"></spring:message></dt>
							<dd>${definicioProces.etiqueta}</dd>
						</c:if>
						<c:if test="${not empty definicioProces.expedientTipus}">
							<dt><spring:message code="definicio.proces.detall.camp.tipus.expedient"></spring:message></dt>
							<dd><a href='<c:url value="/expedientTipus/${definicioProces.expedientTipus.id}"/>'>
									${definicioProces.expedientTipus.codi} - ${definicioProces.expedientTipus.nom}
								</a></dd>
						</c:if>
						<c:if test="${not empty definicioProces.startTaskName}">
							<dt><spring:message code="definicio.proces.detall.camp.startTaskName"></spring:message></dt>
							<dd>${definicioProces.startTaskName}</dd>
						</c:if>
						<dt><spring:message code="definicio.proces.detall.camp.dataCreacio"/></dt>
						<dd><fmt:formatDate value="${definicioProces.dataCreacio}" pattern="dd/MM/yyyy HH:mm"/></dd>
						<!-- sub definicions de procés -->
						<c:if test="${fn:length(subDefinicionsProces) gt 0}">
							<dt><spring:message code="definicio.proces.detall.subdef"/></dt>
							<dd>
								<c:forEach var="subdp" items="${subDefinicionsProces}" varStatus="status">${subdp.idPerMostrar}<c:if test="${not status.last}">, </c:if></c:forEach>
							</dd>
						</c:if>
					</dl>
				</div>
			</div>
		</form>
		</div>
		<c:if test="${potDissenyarDefinicioProcesAdmin}">
			<div class="col-md-3">
				<div id="definicioProces-info-accio" class="panel panel-default info-eines">
					<div class="panel-heading"><strong><span class="fa fa-cog"></span>&nbsp;<spring:message code="comu.boto.eines"/></strong></div>
					<div class="panel-body">
						<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/update"/>"><span class="fa fa-pencil"></span>&nbsp;<spring:message code="definicio.proces.accio.modificar"/></a>
						<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/definicioProces/${definicioProces.bpmKey}/exportar?definicioProcesId=${definicioProces.id}"/>"><span class="fa fa-sign-out"></span>&nbsp;<spring:message code="comu.filtre.exportar"/></a>
						<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/definicioProces/importar?definicioProcesId=${definicioProces.id}"/>"><span class="fa fa-sign-in"></span>&nbsp;<spring:message code="comu.importar"/></a>
						<div class="eines-separador"></div>
						<a class="btn btn-danger btn-block" href="<c:url value="/definicioProces/${definicioProces.bpmKey}/${definicioProces.id}/delete"/>" data-confirm="<spring:message code="definicio.proces.pipelles.confirmacio.esborrar"/>"><span class="fa fa-trash-o"></span>&nbsp;<spring:message code="comu.boto.esborrar"/></a>
					</div>
				</div>
			</div>
		</c:if>
		</div>
	</c:when>
	<c:otherwise>
		<div class="well well-small"><spring:message code='definicio.proces.detall.cap'/></div>
	</c:otherwise>
</c:choose>

<script type="text/javascript">
// <![CDATA[

$(document).ready(function() {
});

// ]]>
</script>
