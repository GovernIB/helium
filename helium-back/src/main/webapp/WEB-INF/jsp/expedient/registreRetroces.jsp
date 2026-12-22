<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Previsualització d'un retrocés (o d'un refer): operacions que es desfan, canvis, conflictes, dades que es mantenen,
	moviment del procés i motius que l'impedeixen. Confirmar-lo envia el formulari.
--%>
<c:set var="prev" value="${previsualitzacio}"/>
<html>
<head>
	<title><spring:message code="expedient.registre.retroces.titol.${prev.mode}"/></title>
	<hel:modalHead/>
	<style type="text/css">
		.retroces-seccio {margin-top: 12px;}
		.retroces-canvis td {vertical-align: top; word-break: break-word;}
		.retroces-canvis tr.CONFLICTE td {background: #fcf8e3;}
		.retroces-canvis tr.MANTINGUT td, .retroces-canvis tr.NO_RESTAURABLE td {color: #888;}
		.retroces-motor {font-family: monospace; font-size: 90%;}
	</style>
</head>
<body>
	<p><spring:message code="expedient.registre.retroces.descripcio.${prev.mode}"/></p>

	<c:if test="${not empty prev.errors}">
		<div class="alert alert-danger">
			<strong><spring:message code="expedient.registre.retroces.impossible"/></strong>
			<ul><c:forEach var="error" items="${prev.errors}"><li>${fn:escapeXml(error)}</li></c:forEach></ul>
		</div>
	</c:if>
	<c:if test="${not empty prev.bloquejos}">
		<div class="alert alert-warning">
			<strong><spring:message code="expedient.registre.retroces.bloquejos"/></strong>
			<ul><c:forEach var="bloqueig" items="${prev.bloquejos}"><li>${fn:escapeXml(bloqueig)}</li></c:forEach></ul>
		</div>
	</c:if>
	<c:if test="${not empty prev.avisos}">
		<div class="alert alert-info">
			<ul><c:forEach var="avis" items="${prev.avisos}"><li>${fn:escapeXml(avis)}</li></c:forEach></ul>
		</div>
	</c:if>

	<c:if test="${not empty prev.operacions}">
	<div class="retroces-seccio">
		<h4><spring:message code="expedient.registre.retroces.operacions"/></h4>
		<table class="table table-condensed table-bordered">
			<c:forEach var="operacio" items="${prev.operacions}">
				<tr>
					<td><fmt:formatDate value="${operacio.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
					<td>${fn:escapeXml(operacio.usuari)}</td>
					<td>
						<hel:accioAuditoria tipus="${operacio.accioTipus}" perEstats="${expedient.tipus.tipus == 'ESTAT'}"/>
						<c:if test="${not empty operacio.descripcio}"> · ${fn:escapeXml(operacio.descripcio)}</c:if>
					</td>
					<td><c:if test="${operacio.retrocesEstat == 'RETROCEDIT'}"><span class="label label-default"><spring:message code="expedient.registre.estat.RETROCEDIT"/></span></c:if></td>
				</tr>
			</c:forEach>
		</table>
	</div>
	</c:if>

	<c:if test="${not empty prev.compensacions}">
		<div class="retroces-seccio">
			<h4><spring:message code="expedient.registre.retroces.compensacions"/></h4>
			<p class="text-muted"><spring:message code="expedient.registre.retroces.compensacions.info"/></p>
			<ul><c:forEach var="compensacio" items="${prev.compensacions}"><li>${fn:escapeXml(compensacio)}</li></c:forEach></ul>
		</div>
	</c:if>

	<c:if test="${prev.mouMotor}">
		<div class="retroces-seccio">
			<h4><spring:message code="expedient.registre.retroces.motor"/></h4>
			<div class="row">
				<div class="col-xs-6">
					<strong><spring:message code="expedient.registre.retroces.motor.actual"/></strong>
					<ul class="retroces-motor"><c:forEach var="linia" items="${prev.motorActual}"><li>${fn:escapeXml(linia)}</li></c:forEach></ul>
				</div>
				<div class="col-xs-6">
					<strong><spring:message code="expedient.registre.retroces.motor.desti"/></strong>
					<ul class="retroces-motor"><c:forEach var="linia" items="${prev.motorDesti}"><li>${fn:escapeXml(linia)}</li></c:forEach></ul>
				</div>
			</div>
		</div>
	</c:if>

	<div class="retroces-seccio">
		<h4><spring:message code="expedient.registre.retroces.canvis"/></h4>
		<c:choose>
			<c:when test="${empty prev.canvis}">
				<div class="well well-small"><spring:message code="expedient.registre.retroces.canvis.cap"/></div>
			</c:when>
			<c:otherwise>
				<table class="table table-condensed table-bordered retroces-canvis">
					<thead>
						<tr>
							<th><spring:message code="expedient.registre.retroces.element"/></th>
							<th><spring:message code="expedient.registre.retroces.ambit"/></th>
							<th><spring:message code="expedient.registre.retroces.valorActual"/></th>
							<th><spring:message code="expedient.registre.retroces.valorRestaurat"/></th>
							<th></th>
						</tr>
					</thead>
					<tbody>
						<c:forEach var="canvi" items="${prev.canvis}">
							<tr class="${canvi.estat}">
								<td><spring:message code="expedient.registre.retroces.tipus.${canvi.tipus}"/>: <strong>${fn:escapeXml(canvi.codi)}</strong></td>
								<td>${fn:escapeXml(canvi.ambit)}</td>
								<td>${fn:escapeXml(canvi.valorActual)}</td>
								<td>${fn:escapeXml(canvi.valorRestaurat)}</td>
								<td>
									<spring:message code="expedient.registre.retroces.estat.${canvi.estat}"/>
									<c:if test="${not empty canvi.motiu}"><br/><small>${fn:escapeXml(canvi.motiu)}</small></c:if>
								</td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</c:otherwise>
		</c:choose>
	</div>

	<c:choose>
		<c:when test="${not empty prev.taskId}"><c:url var="retrocesAccio" value="/modal/expedient/${prev.expedientId}/registre/flux/tasca/${prev.taskId}/retroces"/></c:when>
		<c:otherwise><c:url var="retrocesAccio" value="/modal/expedient/${prev.expedientId}/registre/${prev.accioId}/retroces"/></c:otherwise>
	</c:choose>
	<form id="retrocesForm" method="post" action="${retrocesAccio}">
		<input type="hidden" name="mode" value="${prev.mode}"/>
		<c:if test="${not empty prev.documents}">
			<div class="retroces-seccio">
				<h4><spring:message code="expedient.registre.retroces.documents"/></h4>
				<p class="text-muted"><small><spring:message code="expedient.registre.retroces.documents.info"/></small></p>
				<table class="table table-condensed table-bordered retroces-canvis">
					<thead>
						<tr>
							<th><spring:message code="expedient.registre.retroces.element"/></th>
							<th><spring:message code="expedient.registre.retroces.valorActual"/></th>
							<th><spring:message code="expedient.registre.retroces.documents.versio"/></th>
						</tr>
					</thead>
					<tbody>
						<c:forEach var="document" items="${prev.documents}">
							<tr class="${not empty document.motiu ? 'NO_RESTAURABLE' : ''}">
								<td><strong>${fn:escapeXml(document.codi)}</strong></td>
								<td>${fn:escapeXml(document.actual)}</td>
								<td>
									<select name="document_${document.documentStoreId}" class="form-control input-sm" ${not empty document.motiu ? 'disabled' : ''}>
										<c:forEach var="opcio" items="${document.opcions}">
											<option value="${fn:escapeXml(opcio.valor)}" ${opcio.valor == document.seleccionada ? 'selected' : ''}>${fn:escapeXml(opcio.descripcio)}</option>
										</c:forEach>
									</select>
									<c:if test="${not empty document.motiu}"><small>${fn:escapeXml(document.motiu)}</small></c:if>
									<c:if test="${not empty document.avis}"><small class="text-warning"><span class="fa fa-exclamation-triangle"></span> ${fn:escapeXml(document.avis)}</small></c:if>
								</td>
							</tr>
						</c:forEach>
					</tbody>
				</table>
			</div>
		</c:if>
		<c:if test="${prev.possible && (prev.numConflictes > 0 || ((not empty prev.bloquejos || prev.compensacionsAmbError) && prev.potForcar))}">
			<div class="checkbox">
				<label>
					<input type="checkbox" name="forcar" value="true"/>
					<c:choose>
						<c:when test="${not empty prev.bloquejos}"><spring:message code="expedient.registre.retroces.forcar.bloquejos"/></c:when>
						<c:when test="${prev.compensacionsAmbError && prev.potForcar}"><spring:message code="expedient.registre.retroces.forcar.compensacions"/></c:when>
						<c:otherwise><spring:message code="expedient.registre.retroces.forcar.conflictes" arguments="${prev.numConflictes}"/></c:otherwise>
					</c:choose>
				</label>
			</div>
		</c:if>
		<div id="modal-botons" class="well">
			<button type="button" class="btn btn-default modal-tancar"><spring:message code="comu.boto.cancelar"/></button>
			<c:if test="${prev.possible && (empty prev.bloquejos || prev.potForcar)}">
				<button type="submit" class="btn btn-primary" onclick="return webutilConfirmarClic(this, '<spring:message code="expedient.registre.retroces.confirmar" javaScriptEscape="true"/>');">
					<span class="fa fa-undo"></span>&nbsp;<spring:message code="expedient.registre.retroces.boto.${prev.mode}"/>
				</button>
			</c:if>
		</div>
	</form>
</body>
</html>
