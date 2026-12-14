<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Pipella "Retrocés i auditoria" del tipus d'expedient: paràmetres que sobreescriuen els globals (buit = el global).
	A la capçalera de cada apartat, l'interruptor que activa la retroacció o l'auditoria del tipus (els mateixos camps que
	el formulari del tipus, es desen amb el botó Guardar). Amb l'interruptor apagat, els paràmetres de l'apartat no es
	poden editar (i no s'envien: es conserven). La retroacció necessita l'auditoria.
--%>
<style type="text/css">
	#retrocesParametresCommand .panel {margin-bottom: 15px;}
	#retrocesParametresCommand .retroces-parametres-seccio {margin: 10px 0 12px; padding-bottom: 4px; border-bottom: 1px solid #e5e5e5; font-size: 15px;}
	#retrocesParametresCommand .retroces-parametres-seccio:first-child {margin-top: 0;}
	#retrocesParametresCommand .retroces-parametre-info {font-size: 90%; margin-bottom: 0;}
	#retrocesParametresCommand .retroces-apartat-capcalera {overflow: hidden; line-height: 24px;}
	#retrocesParametresCommand .retroces-apartat-inactiu {opacity: .5;}
</style>
<script type="text/javascript">
// <![CDATA[
$(document).ready(function() {
	$('select.retroces-parametre-select', '#retrocesParametresCommand').select2({width: '100%', minimumResultsForSearch: -1});
	// Activa o desactiva els paràmetres de cada apartat segons el seu interruptor (la retroacció necessita l'auditoria)
	function sincronitzarActivacio() {
		var auditoria = $('#ambAuditoria').is(':checked');
		if (!auditoria) {
			$('#ambRetroaccio').prop('checked', false);
		}
		$('#ambRetroaccio').prop('disabled', !auditoria);
		$('.retroces-apartat').each(function() {
			var actiu = $($(this).data('interruptor')).is(':checked');
			var $parametres = $(this).find('.retroces-apartat-parametres');
			$parametres.toggleClass('retroces-apartat-inactiu', !actiu);
			$parametres.find(':input').prop('disabled', !actiu);
			$parametres.find('select.retroces-parametre-select').select2('enable', actiu);
		});
	}
	$('#ambAuditoria, #ambRetroaccio').change(sincronitzarActivacio);
	sincronitzarActivacio();
	// La pipella es carrega per ajax: el decorador no n'ha inicialitzat els tooltips
	$('.retroces-apartat-capcalera [title]', '#retrocesParametresCommand').tooltip({container: 'body', trigger: 'hover'});
	$('#retrocesParametresCommand').submit(function(e) {
		$('#accioGuardarProcessantRetroces').show();
		webutilRefreshMissatges();
		$(this).webutilNetejarErrorsCamps();
		$('.help-block.retroces-error', this).remove();
		$.ajax({
			type: "POST",
			url: '<c:url value="/expedientTipus/${expedientTipus.id}/retroces"/>',
			// Els paràmetres desactivats no s'envien (es conserven); form:checkbox envia _ambRetroaccio, per això un interruptor desactivat es desa com a false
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
			<c:if test="${not retrocesGlobalActiu}">
				<div class="alert alert-warning"><span class="fa fa-exclamation-triangle"></span> <spring:message code="expedient.tipus.retroces.inactiu.global"/></div>
			</c:if>
			<hel:retrocesPerfils perfils="${perfilsRetroces}" info="retroces.perfil.info.tipus"/>
			<div class="row">
				<div class="col-md-6">
					<div class="panel panel-default retroces-apartat" data-interruptor="#ambRetroaccio">
						<div class="panel-heading retroces-apartat-capcalera">
							<strong><spring:message code="configuracio.parametres.pestanya.retroces"/></strong>
							<label class="hel-interruptor pull-right" for="ambRetroaccio" title="<spring:message code="expedient.tipus.form.camp.ambRetroaccio"/>: <spring:message code="expedient.tipus.form.camp.ambRetroaccio.info"/>">
								<form:checkbox path="ambRetroaccio" id="ambRetroaccio"/><i></i>
							</label>
						</div>
						<div class="panel-body">
							<div class="retroces-apartat-parametres">
								<hel:retrocesParametres parametres="${parametresRetroces}" valors="${retrocesParametresCommand.valors}" globals="${globals}" perTipus="true"/>
							</div>
						</div>
					</div>
				</div>
				<div class="col-md-6">
					<div class="panel panel-default retroces-apartat" data-interruptor="#ambAuditoria">
						<div class="panel-heading retroces-apartat-capcalera">
							<strong><spring:message code="configuracio.parametres.pestanya.auditoria"/></strong>
							<label class="hel-interruptor pull-right" for="ambAuditoria" title="<spring:message code="expedient.tipus.form.camp.ambAuditoria"/>: <spring:message code="expedient.tipus.form.camp.ambAuditoria.info"/>">
								<form:checkbox path="ambAuditoria" id="ambAuditoria"/><i></i>
							</label>
						</div>
						<div class="panel-body">
							<div class="retroces-apartat-parametres">
								<hel:retrocesParametres parametres="${parametresAuditoria}" valors="${retrocesParametresCommand.valors}" globals="${globals}" perTipus="true"/>
							</div>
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
