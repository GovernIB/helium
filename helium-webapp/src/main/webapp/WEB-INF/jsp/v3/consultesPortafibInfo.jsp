<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>

<c:set var="titol"><spring:message code="consultes.potafib.detall.titol"/></c:set>
<html>
<head>
	<title>${titol}</title>
	<hel:modalHead/>
</head>
<body>
	<div class="container" style="width: 100%;">
		<div class="row">
			<div class="col-sm-6" style="height:100%;">
			<c:if test="${not empty dto}">
				<dl class="dl-horizontal">
					
					<spring:message var="msg_entorn" code="consultes.pinbal.camp.entorn"/>
					<dt title="${msg_entorn}">${msg_entorn}</dt>
					<dd>${dto.entornNom}</dd>
					
					<spring:message var="msg_tipus" code="consultes.pinbal.camp.tipus"/>
					<dt title="${msg_tipus}">${msg_tipus}</dt>
					<dd>${dto.tipusExpedientNom}</dd>
					
					<spring:message var="msg_exp" code="consultes.pinbal.camp.exp"/>
					<dt title="${msg_exp}">${msg_exp}</dt>
					<dd>${dto.expedientIdentificador}</dd>
					
					<spring:message var="msg_nomDoc" code="consultes.potafib.camp.nomDoc"/>
					<dt title="${msg_nomDoc}">${msg_nomDoc}</dt>
					<dd>${dto.documentNom}</dd>
					
					<spring:message var="msg_uuid" code="anotacio.annex.detalls.camp.arxiu.uuid"/>
					<dt title="${msg_uuid}">${msg_uuid}</dt>
					<dd>${dto.documentUUID}</dd>
					
					<spring:message var="msg_dataPeticio" code="consultes.pinbal.camp.dataPeticio"/>
					<dt ${msg_dataPeticio}>${msg_dataPeticio}</dt>
					<dd><fmt:formatDate value="${dto.dataEnviat}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
					
					<spring:message var="msg_estat" code="consultes.pinbal.camp.estat"/>
					<dt title="${msg_estat}">${msg_estat}</dt>
					<dd>${dto.estat}</dd>
					
					<c:if test="${dto.estat=='REBUTJAT'}">
						<spring:message var="msg_dataRebuig" code="consultes.potafib.camp.dataRebuig"/>
						<dt title="${msg_dataRebuig}">${msg_dataRebuig}</dt>
						<dd><fmt:formatDate value="${dto.dataSignatRebutjat}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
									
						<spring:message var="msg_motiuRebuig" code="consultes.potafib.camp.motiuRebuig"/>
						<dt title="${msg_motiuRebuig}">${msg_motiuRebuig}</dt>
						<dd>${dto.motiuRebuig}</dd>
					</c:if>
					
					<c:if test="${dto.estat!='REBUTJAT'}">
					<spring:message var="msg_dataFirmat" code="consultes.potafib.camp.dataFirmat"/>
						<dt title="${msg_dataFirmat}">${msg_dataFirmat}</dt>
						<dd><fmt:formatDate value="${dto.dataSignatRebutjat}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
					</c:if>
					
					<spring:message var="msg_dataProcessamentPrimer" code="consultes.potafib.camp.dataProcessamentPrimer"/>
					<dt title="${msg_dataProcessamentPrimer}">${msg_dataProcessamentPrimer}</dt>
					<dd><fmt:formatDate value="${dto.dataProcessamentPrimer}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
					
					<spring:message var="msg_dataProcessamentDarrer" code="consultes.potafib.camp.dataProcessamentDarrer"/>
					<dt title="${msg_dataProcessamentDarrer}">${msg_dataProcessamentDarrer}</dt>
					<dd><fmt:formatDate value="${dto.dataProcessamentDarrer}" pattern="dd/MM/yyyy HH:mm:ss"/></dd>
					
				</dl>
				<c:if test="${not empty dto.errorProcessant}">
					<div class="panel-body" >
						<pre style="height:300px; white-space: pre-wrap; word-break: keep-all;">
							<c:out value="${dto.errorProcessant}" escapeXml="true"/>
						</pre>
					</div>
				</c:if>
			</c:if>
			</div>
			<c:if test="${not empty urlFluxFirmes}">
			<div class="col-sm-6" style="height:100%;">
				<div class="blocks_container">
					<iframe width="100%" height="300px" frameborder="0" allowtransparency="true" src="${urlFluxFirmes}"></iframe>
				</div>
			</div>
			</c:if>
		</div>
	<div class="container" style="width: 100%;">
	<div id="modal-botons">
		<a href="<c:url value="/enviamentsPortafib"/>" class="btn btn-default" data-modal-cancel="true"><spring:message code="comu.boto.tancar"/></a>
	</div>
</body>