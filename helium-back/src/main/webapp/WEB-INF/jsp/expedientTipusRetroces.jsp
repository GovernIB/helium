<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Pipella "Retrocés i auditoria" del tipus d'expedient: paràmetres que sobreescriuen els globals (buit = el global).
--%>
<style type="text/css">
	#retrocesParametresCommand .panel {margin-bottom: 15px;}
	#retrocesParametresCommand .retroces-parametres-seccio {margin: 10px 0 12px; padding-bottom: 4px; border-bottom: 1px solid #e5e5e5; font-size: 15px;}
	#retrocesParametresCommand .retroces-parametres-seccio:first-child {margin-top: 0;}
	#retrocesParametresCommand .retroces-parametre-info {font-size: 90%; margin-bottom: 0;}
</style>
<script type="text/javascript">
// <![CDATA[
$(document).ready(function() {
	$('select.retroces-parametre-select', '#retrocesParametresCommand').select2({width: '100%', minimumResultsForSearch: -1});
	$('#retrocesParametresCommand').submit(function(e) {
		$('#accioGuardarProcessantRetroces').show();
		webutilRefreshMissatges();
		$(this).webutilNetejarErrorsCamps();
		$('.help-block.retroces-error', this).remove();
		$.ajax({
			type: "POST",
			url: '<c:url value="/expedientTipus/${expedientTipus.id}/retroces"/>',
			data: $(this).serialize(),
			success: function(ajaxResponse) {
				if (ajaxResponse.estatError) {
					var $form = $('#retrocesParametresCommand');
					$form.webutilMostrarErrorsCamps(ajaxResponse.errorsCamps);
					$.each(ajaxResponse.errorsCamps, function(i, error) {
						var $camp = $(':input[name="' + error.camp + '"]', $form);
						($camp.prev('.select2-container').length ? $camp.prev('.select2-container') : $camp).after($('<p class="help-block retroces-error"/>').text(error.missatge));
					});
				}
			},
			complete: function() {
				webutilRefreshMissatges();
				$('#accioGuardarProcessantRetroces').hide();
			}
		});
		e.preventDefault();
		return false;
	});
});
// ]]>
</script>
<c:choose>
	<c:when test="${not empty expedientTipus}">
		<form:form cssClass="form-horizontal" method="post" modelAttribute="retrocesParametresCommand">
			<p class="text-muted"><spring:message code="expedient.tipus.retroces.info"/></p>
			<c:if test="${not expedientTipus.ambRetroaccio}">
				<div class="alert alert-warning"><span class="fa fa-exclamation-triangle"></span> <spring:message code="expedient.tipus.retroces.inactiu.tipus"/></div>
			</c:if>
			<c:if test="${not retrocesGlobalActiu}">
				<div class="alert alert-warning"><span class="fa fa-exclamation-triangle"></span> <spring:message code="expedient.tipus.retroces.inactiu.global"/></div>
			</c:if>
			<div class="row">
				<div class="col-md-6">
					<div class="panel panel-default">
						<div class="panel-heading"><strong><spring:message code="configuracio.parametres.pestanya.retroces"/></strong></div>
						<div class="panel-body">
							<hel:retrocesParametres parametres="${parametresRetroces}" valors="${retrocesParametresCommand.valors}" globals="${globals}" perTipus="true"/>
						</div>
					</div>
				</div>
				<div class="col-md-6">
					<div class="panel panel-default">
						<div class="panel-heading"><strong><spring:message code="configuracio.parametres.pestanya.auditoria"/></strong></div>
						<div class="panel-body">
							<hel:retrocesParametres parametres="${parametresAuditoria}" valors="${retrocesParametresCommand.valors}" globals="${globals}" perTipus="true"/>
						</div>
					</div>
				</div>
			</div>
			<div class="well" style="text-align: right;">
				<span id="accioGuardarProcessantRetroces" style="display:none;">
					<span class="fa fa-spinner fa-spin fa-fw" title="<spring:message code="comu.processant"/>..."></span><span class="sr-only">&hellip;</span>
				</span>
				<button class="btn btn-primary right" type="submit" name="accio" value="guardar">
					<span class="fa fa-save"></span> <spring:message code='comu.boto.guardar' />
				</button>
			</div>
		</form:form>
	</c:when>
	<c:otherwise>
		<div class="well well-small"><spring:message code='expedient.dada.expedient.cap'/></div>
	</c:otherwise>
</c:choose>
