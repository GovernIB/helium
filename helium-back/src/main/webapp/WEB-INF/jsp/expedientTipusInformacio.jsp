<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>

<c:set var="potDissenyarExpedientTipusAdmin" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or expedientTipus.permisAdministration
														or expedientTipus.permisDesignAdmin}"/>
<c:set var="potDissenyarExpedientTipusDelegat" value="${potAdministrarEntorn
														or potDissenyarEntorn
														or expedientTipus.permisDesignAdmin
														or expedientTipus.permisAdministration
														or expedientTipus.permisDesignDeleg}"/>

<script src="<c:url value="/js/webutil.common.js"/>"></script>
<script src="<c:url value="/js/webutil.modal.js"/>"></script>

<script type="text/javascript" src="<c:url value="/js/jquery/jquery.tablednd.js"/>"></script>

<style type="text/css">
	#expedientTipus-info dt {
		color: #999;
		font-style: italic;
		font-weight: normal;
		float: left;
		width: 20em;
		margin: 0 0 0 0;
		padding: .2em .5em;
	}
	#expedientTipus-info dd {
		font-size: medium;
		font-weight: bold;
		margin: 0 0 0 0;
		padding: .2em .5em;
	}
</style>
<c:choose>
	<c:when test="${not empty expedientTipus}">
		<div class="row info-amb-eines">
		<div class="${potDissenyarExpedientTipusDelegat ? 'col-md-9' : 'col-md-12'}">
		<form class="well">
			<div id="expedientTipus-info" class="row">
				<div class="col-md-12">
					<dl>
						<dt><spring:message code="expedient.tipus.info.camp.codi"/></dt>
						<dd>${expedientTipus.codi}</dd>
						<dt><spring:message code="expedient.tipus.info.camp.titol"/></dt>
						<dd>${expedientTipus.nom}</dd>
						<dt><spring:message code="expedient.tipus.info.camp.tipus"/></dt>
						<dd><spring:message code="expedient.tipus.tipus.enum.${expedientTipus.tipus}"/></dd>
						<dt><spring:message code="expedient.tipus.info.camp.ambInfoPropia"/></dt>
						<dd>
							<spring:message code="comu.${expedientTipus.ambInfoPropia}"></spring:message>
							<c:if test="${expedientTipus.heretable}">
								, <spring:message code="expedient.tipus.info.camp.ambInfoPropia.heretable"/>
							</c:if>
							<c:if test="${not empty expedientTipusPare}">
								,
								<a aria-label="info" href="../expedientTipus/${expedientTipusPare.id}">
									<span class="label label-primary"
										title="<spring:message code="expedient.tipus.info.camp.ambInfoPropia.expedientTipusPare"
										arguments="${expedientTipusPare.codi},${expedientTipusPare.nom}" htmlEscape="true"/>">R</span>
								</a>
							</c:if>
						</dd>
						<dt><spring:message code="expedient.tipus.info.camp.amb.titol"/></dt>
						<dd><spring:message code="comu.${expedientTipus.teTitol}"></spring:message></dd>
						<dt><spring:message code="expedient.tipus.info.camp.demana.titol"/></dt>
						<dd><spring:message code="comu.${expedientTipus.demanaTitol}"></spring:message></dd>
						<dt><spring:message code="expedient.tipus.info.camp.amb.numero"/></dt>
						<dd><spring:message code="comu.${expedientTipus.teNumero}"></spring:message></dd>
						<dt><spring:message code="expedient.tipus.info.camp.demana.numero"/></dt>
						<dd><spring:message code="comu.${expedientTipus.demanaNumero}"></spring:message></dd>
						<dt><spring:message code="expedient.tipus.info.camp.permet.retroaccio"/></dt>
						<dd><spring:message code="comu.${expedientTipus.ambRetroaccio}"></spring:message></dd>
						<dt><spring:message code="expedient.tipus.form.camp.ambAuditoria"/></dt>
						<dd><spring:message code="comu.${expedientTipus.ambAuditoria}"></spring:message></dd>
						<c:if test="${not empty expedientTipus.responsableDefecteCodi}">
							<dt><spring:message code="expedient.tipus.info.camp.reponsable.defecte"></spring:message></dt>
							<dd>
								${responsableDefecte.nomSencer != null ? responsableDefecte.nomSencer : responsableDefecte.codi}
								<c:if test="${errorResonsableNoTrobat}">
									<p class="help-block has-error" style="color: rgb(169, 68, 66)">
										<span class="fa fa-exclamation-triangle"></span>
										<spring:message code="expedient.tipus.info.camp.reponsable.defecte.error"></spring:message>
									</p>
								</c:if>
							</dd>
						</c:if>
						<c:if test="${expedientTipus.tipus eq 'FLOW' && not empty definicioProcesInicial}">
							<dt><spring:message code="expedient.tipus.info.camp.definicio.proces.inicial"/></dt>
							<dd>${definicioProcesInicial.bpmKey}</dd>
						</c:if>

						<c:if test="${expedientTipus.restringirPerGrup == true}">
							<dt><spring:message code="expedient.tipus.info.camp.restringirPerGrup"/></dt>
							<dd>
								<spring:message code="comu.${expedientTipus.restringirPerGrup}"></spring:message>
							</dd>
						</c:if>
						<c:if test="${expedientTipus.manualAjudaNom != null}">
							<dt><spring:message code="expedient.tipus.form.camp.manual.ajuda"/></dt>
							<dd>
								<c:set var="arxiuUrl">/expedient/${expedientTipus.id}/documentDownload"</c:set>
								<a aria-label="descarregar" id="descarregarZip"
									href="<c:url value="${arxiuUrl}"/>" title="<spring:message code="expedient.tipus.form.camp.manual.ajuda.descarregar"/>">
									<span  class="fa fa-book"></span> ${expedientTipus.manualAjudaNom}
								</a>
							</dd>
						</c:if>

					</dl>
				</div>
			</div>
		</form>
		</div>
		<c:if test="${potDissenyarExpedientTipusDelegat}">
			<div class="col-md-3">
				<div id="expedientTipus-info-accio" class="panel panel-default info-eines">
					<div class="panel-heading"><strong><span class="fa fa-cog"></span>&nbsp;<spring:message code="comu.boto.eines"/></strong></div>
					<div class="panel-body">
						<c:if test="${ potDissenyarExpedientTipusAdmin }">
							<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/expedientTipus/${expedientTipus.id}/update"/>"><span class="fa fa-pencil"></span>&nbsp;<spring:message code="expedient.tipus.info.accio.modificar"/></a>
							<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/expedientTipus/${expedientTipus.id}/exportar"/>"><span class="fa fa-sign-out"></span>&nbsp;<spring:message code="comu.filtre.exportar"/></a>
							<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/expedientTipus/importar?expedientTipusId=${expedientTipus.id}"/>"><span class="fa fa-sign-in"></span>&nbsp;<spring:message code="comu.importar"/></a>
						</c:if>
						<c:if test="${expedientTipus.tipus eq 'FLOW'}">
							<a class="btn btn-default btn-block" href="<c:url value="/expedientTipus/${expedientTipus.id}/propagarPlantilles"/>" title="<spring:message code="exptipus.info.propagar.plantilles.info"/>"><span class="fa fa-files-o"></span>&nbsp;<spring:message code="exptipus.info.propagar.plantilles"/></a>
							<a class="btn btn-default btn-block" href="<c:url value="/expedientTipus/${expedientTipus.id}/propagarConsultes"/>" title="<spring:message code="exptipus.info.propagar.consultes.info"/>"><span class="fa fa-search"></span>&nbsp;<spring:message code="exptipus.info.propagar.consultes"/></a>
							<c:if test="${ potDissenyarExpedientTipusAdmin }">
								<a class="btn btn-default btn-block" data-toggle="modal" href="<c:url value="/expedientTipus/${expedientTipus.id}/propagarHandlers"/>" title="<spring:message code="expedient.info.propagar.handlers.info"/>"><span class="fa fa-code"></span>&nbsp;<spring:message code="expedient.info.propagar.handlers"/>...</a>
							</c:if>
						</c:if>
						<c:if test="${potDissenyarEntorn or potAdministrarEntorn}">
							<div class="eines-separador"></div>
							<a class="btn btn-danger btn-block" href="<c:url value="/expedientTipus/${expedientTipus.id}/delete"/>" data-confirm="<spring:message code="expedient.tipus.llistat.confirmacio.esborrar"/>"><span class="fa fa-trash-o"></span>&nbsp;<spring:message code="expedient.llistat.accio.esborrar"/></a>
						</c:if>
					</div>
				</div>
			</div>
		</c:if>
		</div>
	</c:when>
	<c:otherwise>
		<div class="well well-small"><spring:message code='expedient.dada.expedient.cap'/></div>
	</c:otherwise>
</c:choose>

<script type="text/javascript">
// <![CDATA[

$(document).ready(function() {

	var bpmProcessDefinitionKey = "${expedientTipus.bpmProcessDefinitionKey}";

	$('#expedientTipusDefinicioProces').on('draw.dt', function() {
		// Mira si la definicio de proces coincideix amb la del tipus d'expedient
		$("tr", this).each(function(){
			if ($(this).find("td").length > 0) {
				$bpmKey = $(this).find("td:nth-child(4)");
				if ($bpmKey.html() == bpmProcessDefinitionKey)
					$bpmKey.html("<spring:message code='comu.true'></spring:message>");
				else
					$bpmKey.html("<spring:message code='comu.false'></spring:message>");
			}
		});
		// Botó per marcar com a inicial una definicó de procés
		$("#expedientTipusDefinicioProces a.btn-inicial").click(function(e) {
			var getUrl = $(this).attr('href');
			var bpmKey = $(this).data('bpmkey');
			$.ajax({
				type: 'GET',
				url: getUrl,
				async: true,
				success: function(result) {
					if (result) {
						bpmProcessDefinitionKey = bpmKey;
						refrescaTaula();
					}
				},
				error: function(error) {
					console.log('Error:'+error);
				},
				complete: function() {
					webutilRefreshMissatges();
				}
			});
			e.stopImmediatePropagation();
			return false;
		});

		// Botó per esborrar una definicó de procés
		$("#expedientTipusDefinicioProces a.btn-delete").click(function(e) {
			var getUrl = $(this).attr('href');
			$.ajax({
				type: 'GET',
				url: getUrl,
				async: true,
				success: function(result) {
					if (result) {
						refrescaTaula();
					}
				},
				error: function(error) {
					console.log('Error:'+error);
				},
				complete: function() {
					webutilRefreshMissatges();
				}
			});
			e.stopImmediatePropagation();
			return false;
		});
	});
});

function callbackModaldefinicionsProces() {
	webutilRefreshMissatges();
	refrescaTaula();
}

function refrescaTaula() {
	$('#expedientTipusDefinicioProces').webutilDatatable('refresh');
}
// ]]>
</script>
