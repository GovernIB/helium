<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form" %>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<c:set var="idioma">ca</c:set>
<c:set var="pestanya" value="${empty parametresCommand.pestanya ? 'general' : parametresCommand.pestanya}"/>

<html>
<head>
	<title><spring:message code="configuracio.parametres.titol"/></title>
	<hel:modalHead/>
	<script type="text/javascript" src="<c:url value="/js/jquery/jquery.keyfilter-1.8.js"/>"></script>
	<script type="text/javascript" src="<c:url value="/js/jquery.price_format.1.8.min.js"/>"></script>
	<script type="text/javascript" src="<c:url value="/js/jquery/jquery.maskedinput.js"/>"></script>
	<link href="<c:url value="/css/select2.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/select2-bootstrap.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/webjars/select2/3.4.8/select2.min.js"/>"></script>
	<script src="<c:url value="/js/select2-locales/select2_locale_${idioma}.js"/>"></script>
	<script src="<c:url value="/js/helium.modal.js"/>"></script>
	<style type="text/css">
		#parametres-pestanyes {margin-bottom: 15px;}
		.retroces-parametres-seccio {margin: 10px 0 12px; padding-bottom: 4px; border-bottom: 1px solid #e5e5e5; font-size: 15px;}
		.retroces-parametres-seccio:first-child {margin-top: 0;}
		.retroces-parametre-info {font-size: 90%; margin-bottom: 0;}
	</style>
	<script type="text/javascript">
	// <![CDATA[
	$(document).ready(function() {
		$('select.retroces-parametre-select').select2({width: '100%', minimumResultsForSearch: -1});
		$('#parametres-pestanyes a[data-toggle="tab"]').on('shown.bs.tab', function() {
			$('#pestanya').val($(this).data('pestanya'));
		});
	});
	// ]]>
	</script>
</head>
<body>
	<c:url var="parametresAction" value="/modal/configuracio/parametres"/>
	<form:form action="${parametresAction}" cssClass="form-horizontal" enctype="multipart/form-data" method="post" modelAttribute="parametresCommand">
		<form:hidden path="pestanya" id="pestanya"/>
		<ul id="parametres-pestanyes" class="nav nav-tabs" role="tablist">
			<li class="${pestanya == 'general' ? 'active' : ''}"><a href="#parametres-general" data-pestanya="general" role="tab" data-toggle="tab"><spring:message code="configuracio.parametres.pestanya.general"/></a></li>
			<li class="${pestanya == 'retroces' ? 'active' : ''}"><a href="#parametres-retroces" data-pestanya="retroces" role="tab" data-toggle="tab"><spring:message code="configuracio.parametres.pestanya.retroces"/></a></li>
			<li class="${pestanya == 'auditoria' ? 'active' : ''}"><a href="#parametres-auditoria" data-pestanya="auditoria" role="tab" data-toggle="tab"><spring:message code="configuracio.parametres.pestanya.auditoria"/></a></li>
		</ul>
		<div class="tab-content">
			<div id="parametres-general" class="tab-pane ${pestanya == 'general' ? 'active' : ''}">
				<table class="table">
					<tbody>
						<hel:inputCheckbox name="propagarEsborratExpedients" textKey="configuracio.parametres.propagarEsborratExpedients" comment="configuracio.parametres.propagarEsborratExpedients.info" />
						<strong><spring:message code="configuracio.parametres.unitats.organitzatives"/></strong>


						<tr>
							<td colspan="1">
								<hel:inputText  readonly="false" name="fitxerMidaMaxim" textKey="configuracio.parametres.fitxerMidaMaxim"/>
								<strong><spring:message code="configuracio.parametres.fitxerMidaMaxim.info"/></strong>
							</td>
						</tr>
						<c:forEach var="parametres" items="${parametres}">
						<tr>
							<c:if test="${parametres.codi != 'app.configuracio.propagar.esborrar.expedients' and parametres.codi != 'app.configuracio.fitxer.mida.maxim'}">
								<td colspan="1">
									<hel:inputText  readonly="true" name="valor" text="${parametres.nom}" placeholder="${parametres.valor}"/>
								</td>
							</c:if>
						</tr>
						</c:forEach>
						<tr>
							<td colspan="1">
								<div class="form-group">
									<label class="control-label col-xs-4  hiddenInfoContainer" for="fitxerMidaMaxim">
										<spring:message code="perfil.usuari.entorn"/>
									</label>
									<div class="col-xs-8">
										<span class="form-control" disabled>
											${entorn}
										</span>
										<p class="comment">app.entorn.helium</p>
									</div>
								</div>
							</td>
						</tr>
					</tbody>
				</table>
			</div>
			<div id="parametres-retroces" class="tab-pane ${pestanya == 'retroces' ? 'active' : ''}">
				<p class="text-muted"><spring:message code="configuracio.parametres.retroces.info"/></p>
				<hel:retrocesPerfils perfils="${perfilsRetroces}"/>
				<hel:retrocesParametres parametres="${parametresRetroces}" valors="${parametresCommand.valors}" errors="${errorsRetroces}" defectes="${defectesRetroces}"/>
			</div>
			<div id="parametres-auditoria" class="tab-pane ${pestanya == 'auditoria' ? 'active' : ''}">
				<p class="text-muted"><spring:message code="configuracio.parametres.auditoria.info"/></p>
				<hel:retrocesPerfils perfils="${perfilsRetroces}"/>
				<hel:retrocesParametres parametres="${parametresAuditoria}" valors="${parametresCommand.valors}" errors="${errorsRetroces}" defectes="${defectesRetroces}"/>
			</div>
		</div>
		<div id="modal-botons" class="well">
			<button type="button" class="btn btn-default" data-modal-cancel="true">
				<spring:message code="comu.boto.tancar"/>
			</button>
			<button type="submit" name="accio" value="RESTAURAR" class="btn btn-warning right">
				<span class="fa fa-undo"></span> <spring:message code="configuracio.parametres.accio.restaurar"/>
			</button>
			<button type="submit" name="accio" value="GUARDAR" class="btn btn-success right">
				<span class="fa fa-save"></span> <spring:message code="comu.boto.guardar"/>
			</button>
		</div>
	</form:form>
</body>
</html>
