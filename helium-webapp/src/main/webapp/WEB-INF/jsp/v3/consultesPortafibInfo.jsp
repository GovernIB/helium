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
				<ul class="list-group">
					
					<li class="list-group-item">
						<spring:message var="msg_entorn" code="consultes.pinbal.camp.entorn"/>
						<strong title="${msg_entorn}">${msg_entorn}</strong>
						<span class="pull-right">${dto.entornCodi} - ${dto.entornNom}</span>
					</li>
					
					<li class="list-group-item" style="overflow: auto;">
						<spring:message var="msg_tipus" code="consultes.pinbal.camp.tipus"/>
						<strong title="${msg_tipus}">${msg_tipus}</strong>
						<span class="pull-right">${dto.tipusExpedientCodi} - ${dto.tipusExpedientNom}</span>
					</li>
					
					<li class="list-group-item" style="overflow: auto;">
						<spring:message var="msg_exp" code="consultes.pinbal.camp.exp"/>
						<strong title="${msg_exp}">${msg_exp}</strong>
						<span class="pull-right"><a href="<c:url value="/v3/expedient/${dto.expedientId}"/>" target="_blank">${dto.expedientIdentificador}</a></span>
					</li>
					
					<li class="list-group-item">
						<spring:message var="msg_documentId" code="consultes.potafib.camp.documentId"/>
						<strong title="${msg_documentId}">${msg_documentId}</strong>
						<span class="pull-right">${dto.documentId}</span>
					</li>
					
					<%-- <li class="list-group-item">
						<spring:message var="msg_nomDoc" code="consultes.potafib.camp.nomDoc"/>
						<strong title="${msg_nomDoc}">${msg_nomDoc}</strong>
						<span class="pull-right">${dto.documentNom}</span>
					</li> --%>
					
					<c:if test="${not empty dto.documentStoreId and not empty dto.expedientId}">
						<li class="list-group-item" style="overflow: auto;">
							<spring:message var="msg_docOriginal" code="anotacio.annex.detalls.camp.fitxer.descarregar.original"/>
							<strong title="${msg_docOriginal}">${msg_docOriginal}</strong>
							<span class="pull-right">
								<a href="<c:url value="/v3/expedient/${dto.expedientId}/document/${dto.documentStoreId}/descarregar/original"/>" target="_blank">${dto.documentNom} <span class="fa fa-download" title="${msg_docOriginal}"></span></a>
								</span>
						</li>
					</c:if>
					
					<li class="list-group-item" style="overflow: auto;">
						<spring:message var="msg_uuid" code="anotacio.annex.detalls.camp.arxiu.uuid"/>
						<strong title="${msg_uuid}">${msg_uuid}</strong>
						<span class="pull-right">${dto.documentUUID}</span>
					</li>
					
					<c:if test="${not empty dto.signaturaUrlVerificacio}">
						<li class="list-group-item" style="overflow: auto;">
							<spring:message var="msg_signaturaUrl" code="consultes.potafib.camp.signaturaUrlVerificacio"/>
							<spring:message var="msg_signat" code="expedient.document.signat"/>
							<strong title="${msg_signaturaUrl}">${msg_signaturaUrl}</strong>
							<span class="pull-right" style="word-break: break-all;"><a href="${dto.signaturaUrlVerificacio}" target="_blank"><span class="fa fa-certificate" title="${msg_signat}"></span> ${dto.signaturaUrlVerificacio}</a></span>
						</li>
					</c:if>
					
					<li class="list-group-item">
						<spring:message var="msg_dataPeticio" code="consultes.pinbal.camp.dataPeticio"/>
						<strong title="${msg_dataPeticio}">${msg_dataPeticio}</strong>
						<span class="pull-right"><fmt:formatDate value="${dto.dataEnviat}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
					</li>
					
					<li class="list-group-item">
						<spring:message var="msg_estat" code="consultes.pinbal.camp.estat"/>
						<strong title="${msg_estat}">${msg_estat}</strong>
						<span class="pull-right">${dto.estat}</span>
					</li>
					
					<c:if test="${not empty dto.transicio}">
						<li class="list-group-item">
							<spring:message var="msg_transicio" code="consultes.potafib.camp.transicio"/>
							<strong title="${msg_transicio}">${msg_transicio}</strong>
							<span class="pull-right">${dto.transicio}</span>
						</li>
					</c:if>
					
					<c:if test="${not empty dto.transicioOK}">
						<li class="list-group-item">
							<spring:message var="msg_transicioOK" code="consultes.potafib.camp.transicioOK"/>
							<strong title="${msg_transicioOK}">${msg_transicioOK}</strong>
							<span class="pull-right">${dto.transicioOK}</span>
						</li>
					</c:if>
					
					<c:if test="${not empty dto.transicioKO}">
						<li class="list-group-item">
							<spring:message var="msg_transicioKO" code="consultes.potafib.camp.transicioKO"/>
							<strong title="${msg_transicioKO}">${msg_transicioKO}</strong>
							<span class="pull-right">${dto.transicioKO}</span>
						</li>
					</c:if>
					
					<c:if test="${dto.estat=='REBUTJAT'}">
						<li class="list-group-item">
							<spring:message var="msg_dataRebuig" code="consultes.potafib.camp.dataRebuig"/>
							<strong title="${msg_dataRebuig}">${msg_dataRebuig}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataSignatRebutjat}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					
						<li class="list-group-item" style="overflow: auto;">
							<spring:message var="msg_motiuRebuig" code="consultes.potafib.camp.motiuRebuig"/>
							<strong title="${msg_motiuRebuig}">${msg_motiuRebuig}</strong>
							<span class="pull-right">${dto.motiuRebuig}</span>
						</li>
					</c:if>
					
					<c:if test="${dto.estat!='REBUTJAT'}">
						<li class="list-group-item">
							<spring:message var="msg_dataFirmat" code="consultes.potafib.camp.dataFirmat"/>
							<strong title="${msg_dataFirmat}">${msg_dataFirmat}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataSignatRebutjat}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>
					
					<c:if test="${not empty dto.dataProcessamentPrimer}">
						<li class="list-group-item">
							<spring:message var="msg_dataProcessamentPrimer" code="consultes.potafib.camp.dataProcessamentPrimer"/>
							<strong title="${msg_dataProcessamentPrimer}">${msg_dataProcessamentPrimer}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataProcessamentPrimer}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>
					
					<c:if test="${not empty dto.dataProcessamentDarrer}">
					<li class="list-group-item">
						<spring:message var="msg_dataProcessamentDarrer" code="consultes.potafib.camp.dataProcessamentDarrer"/>
						<strong title="${msg_dataProcessamentDarrer}">${msg_dataProcessamentDarrer}</strong>
						<span class="pull-right"><fmt:formatDate value="${dto.dataProcessamentDarrer}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
					</li>
					</c:if>
					
					<c:if test="${not empty dto.dataCustodiaIntent}">
						<li class="list-group-item">
							<spring:message var="msg_dataCustodiaIntent" code="consultes.potafib.camp.dataCustodiaIntent"/>
							<strong title="${msg_dataCustodiaIntent}">${msg_dataCustodiaIntent}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataCustodiaIntent}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>

					<c:if test="${not empty dto.dataCustodiaOk}">
						<li class="list-group-item">
							<spring:message var="msg_dataCustodiaOk" code="consultes.potafib.camp.dataCustodiaOk"/>
							<strong title="${msg_dataCustodiaOk}">${msg_dataCustodiaOk}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataCustodiaOk}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>

					<c:if test="${not empty dto.dataSignalIntent}">
						<li class="list-group-item">
							<spring:message var="msg_dataSignalIntent" code="consultes.potafib.camp.dataSignalIntent"/>
							<strong title="${msg_dataSignalIntent}">${msg_dataSignalIntent}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataSignalIntent}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>

					<c:if test="${not empty dto.dataSignalOk}">
						<li class="list-group-item">
							<spring:message var="msg_dataSignalOk" code="consultes.potafib.camp.dataSignalOk"/>
							<strong title="${msg_dataSignalOk}">${msg_dataSignalOk}</strong>
							<span class="pull-right"><fmt:formatDate value="${dto.dataSignalOk}" pattern="dd/MM/yyyy HH:mm:ss"/></span>
						</li>
					</c:if>
				</ul>
			</c:if>
			</div>
			<c:if test="${not empty urlFluxFirmes}">
			<div class="col-sm-6" style="height:100%;">
				<div class="blocks_container">
					<iframe width="100%" height="300px" frameborder="0" allowtransparency="true" src="${urlFluxFirmes}"></iframe>
				</div>
				
				<c:if test="${dadesPersona.admin && ((dto.estat != 'SIGNAT' && dto.estat != 'REBUTJAT' && dto.estat != 'CANCELAT' && dto.estat != 'PROCESSAT' && dto.estat != 'ESBORRAT') || not empty dto.errorProcessant)}">
				<div class="pull-right">
					<a id="botoActualitzarEstat" href="<c:url value="/modal/v3/enviamentsPortafib/${dto.id}/actualitzarEstat"/>" class="btn btn-primary">
						<span class="fa fa-refresh"></span> <spring:message code="consultes.potafib.boto.processar"/>
					</a>
				</div>
				</c:if>
			</div>
			</c:if>
			<c:if test="${not empty dto.errorProcessant}">
				<div class="col-sm-12">
				<div class="panel-group" id="accordion" role="tablist" aria-multiselectable="true">
					<div class="panel panel-default">
						<div class="panel-heading" role="tab" id="headingOne">
							<h4 class="panel-title">
								<a role="button" data-toggle="collapse" data-parent="#accordion" href="#collapseOne" aria-expanded="true" aria-controls="collapseOne" class="">
									<strong><spring:message code="common.icones.doc.psigna.error.processant"/></strong>
								</a>
							</h4>
						</div>
						
						<div id="collapseOne" class="panel-collapse collapse in" role="tabpanel" aria-labelledby="headingOne" aria-expanded="true" style="">
							<div class="panel-body panell-error" style="overflow: overlay;">
								<c:out value="${dto.errorProcessant}" escapeXml="true"/>
							</div>
						</div>
					</div>
				</div>
				</div>
			</c:if>
		</div>
	</div>
	<div id="modal-botons">
		<a href="<c:url value="/enviamentsPortafib"/>" class="btn btn-default" data-modal-cancel="true"><spring:message code="comu.boto.tancar"/></a>
	</div>

	<script type="text/javascript">
	// <![CDATA[
		$(document).ready(function() {
			$('#botoActualitzarEstat').click(function() {
				$('.div-dades-carregant', window.parent.document).show();
				$(this).attr('disabled', 'disabled');
			});
		});
	// ]]>
	</script>
</body>