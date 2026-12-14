<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form" %>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<c:set var="idioma">ca</c:set>
<html>
<head>
	<title><spring:message code='perfil.info.meu_perfil' /></title>
	<hel:modalHead/>

	<meta name="capsaleraTipus" content="llistat"/>
	<link href="<c:url value="/css/datepicker.css"/>" rel="stylesheet">
	<script src="<c:url value="/js/bootstrap-datepicker.js"/>"></script>
	<script src="<c:url value="/js/datepicker-locales/bootstrap-datepicker.ca.js"/>"></script>
	<script src="<c:url value="/js/jquery/jquery.maskedinput.js"/>"></script>
	<link href="<c:url value="/css/DT_bootstrap.css"/>" rel="stylesheet">
	<script src="<c:url value="/webjars/datatables.net/1.10.25/js/jquery.dataTables.min.js"/>"></script>
	<script src="<c:url value="/js/DT_bootstrap.js"/>"></script>
	<script src="<c:url value="/js/jsrender.min.js"/>"></script>
	<script src="<c:url value="/js/helium.datatable.js"/>"></script>
	<link href="<c:url value="/css/select2.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/select2-bootstrap.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/webjars/select2/3.4.8/select2.min.js"/>"></script>
	<script src="<c:url value="/js/select2-locales/select2_locale_${idioma}.js"/>"></script>
	<script>
	$(document).ready(function() {
		
		$('select[name=entornCodi]').on('change', function () {
			$('select[name=expedientTipusDefecteId]').empty();
			$("select[name=expedientTipusDefecteId]").append($('<option value=""></option>'));
			if ($(this).val()) {
				$.ajax({
				    url:'<c:url value="/perfil/consulta/"/>' + $(this).val(),
				    type:'GET',
				    dataType: 'json',
				    success: function(json) {
				        $.each(json, function(i, value) {
				        	$("select[name=expedientTipusDefecteId]").append($('<option>').text(value.nom).attr('value', value.id));
				        });
				        $('select[name=expedientTipusDefecteId]').select2({placeholder: "<spring:message code='perfil.usuari.tipus.expedient'/>", allowClear: true});
				        $('select[name=expedientTipusDefecteId]').val(null).trigger("change");
				    }
				});
			} else {
				$('select[name=expedientTipusDefecteId]').select2({placeholder: "<spring:message code='perfil.usuari.tipus.expedient'/>", allowClear: true});
				$('select[name=expedientTipusDefecteId]').val(null).trigger("change");
			}
		});	

		$('select[name=expedientTipusDefecteId]').on('change', function () {
			$('select[name=consultaId]').empty();
			$("select[name=consultaId]").append($('<option value=""></option>'));
			if ($(this).val()) {
				$.ajax({
				    url:'<c:url value="/perfil/consulta/"/>' + $(this).val() + '/' + $('#entornCodi').val(),
				    type:'GET',
				    dataType: 'json',
				    success: function(json) {
				        $.each(json, function(i, value) {
				        	$("select[name=consultaId]").append($('<option>').text(value.nom).attr('value', value.id));
				        });
				        $('select[name=consultaId]').select2({placeholder: "<spring:message code='perfil.usuari.consulta.tipus'/>", allowClear: true});
				        $('select[name=consultaId]').val(null).trigger("change");
				    }
				});
			} else {
				$('select[name=consultaId]').select2({placeholder: "<spring:message code='perfil.usuari.consulta.tipus'/>", allowClear: true});
				$('select[name=consultaId]').val(null).trigger("change");
			}
		});
		/*
		if($("#consultaId > option").length == 1){
			$('select[name=expedientTipusDefecteId]').trigger("change");	
		}
		*/
		
	});
	</script>
	<style type="text/css">
		.form-horizontal .control-label.col-xs-4 {
			width: 22.333%
		}
		
		.form-horizontal {
			padding-bottom: 30px;
		}
		
		p.help-block {
			padding-left: calc(22.333% + 7px);
		}
		
		div.help-block {
			padding-left: calc(22.333% + 37px);
		}
		
		.label-titol {
			background-color: #fefefe; border: 1px solid #e3e3e3; border-radius: 4px; box-shadow: 0 1px 1px rgba(0, 0, 0, 0.05) inset; margin-bottom: 20px; min-height: 20px; padding: 19px;
		}
		
		.label-titol .control-label {
			padding-bottom: 20px;
		}
		
		.label-titol .form-group .control-label{
			padding-bottom: 0px;
		}
		
		label.checkbox{
			font-weight: 400;
		}
</style>
</head>
<body>

	<div class="well well-white">
		<div class="row-fluid">
			<form:form action="" cssClass="form-horizontal form-tasca" modelAttribute="personaUsuariCommand" method="post" style="padding-bottom: 0px;">
				<div class="control-group fila_reducida">
					<hel:inputSelect disabled="true" name="rolsUsuari" textKey="rol.test.rols_usu" optionItems="${personaUsuariCommand.rolsUsuari}" multiple="true" inline="false"/>
				</div>
			</form:form>
		</div>
	</div>

	<c:set var="esPersonesActiu" value="true"/>
	<c:if test="${esPersonesActiu}">
		<c:set var="esReadOnly" value="true"/>
		<c:set var="tipusText"><c:choose><c:when test="${not esReadOnly}">text</c:when><c:otherwise>static</c:otherwise></c:choose></c:set>
		<c:set var="tipusSelect"><c:choose><c:when test="${not esReadOnly}">select</c:when><c:otherwise>static</c:otherwise></c:choose></c:set>
		<div class="page-header">
			<h4><spring:message code='perfil.info.dades_perso' /></h4>
		</div>
		<div class="well well-white">
			<div class="row-fluid">
				<form:form action="" cssClass="form-horizontal form-tasca" modelAttribute="personaUsuariCommand" method="post">
					<div class="control-group fila_reducida">
						<hel:inputText disabled="${esReadOnly}" name="nomSencer" textKey="persona.form.nomSencer" placeholderKey="persona.form.nomSencer" inline="false"/>
					</div>
					<div class="control-group fila_reducida">
						<hel:inputText disabled="${esReadOnly}" name="dni" textKey="persona.form.dni" placeholderKey="persona.form.dni" inline="false"/>
					</div>
					<div class="control-group fila_reducida">
						<hel:inputText disabled="${esReadOnly}" name="email" textKey="persona.consulta.email" placeholderKey="persona.consulta.email" inline="false"/>
					</div>
					<%-- <div class="control-group fila_reducida">
						<hel:inputSelect disabled="${esReadOnly}" name="hombre" textKey="comuns.sexe" placeholderKey="comuns.sexe" optionItems="${sexes}" optionValueAttribute="codi" optionTextAttribute="valor" inline="false"/>
					</div> --%>
					<!--  
					<div class="pull-right">
						<input <c:if test="${esReadOnly}">disabled="disabled"</c:if> class="btn btn-primary" type="submit" id="guardar" name="accio" value="Modificar" />
					</div>	-->			
				</form:form>			
			</div>
		</div>
	</c:if>
	<div class="page-header">
		<h4><spring:message code='perfil.info.preferencies' /></h4>
	</div>		
	<div class="well well-white">
		<div class="row-fluid">    
			<form:form action="" method="post" cssClass="formbox form-horizontal" modelAttribute="personaUsuariCommand">
			<div class="control-group">
					<div class="label-titol">
						<label class="control-label"><spring:message code="perfil.usuari.nota.enviament.correus"/></label>
						<div class="form-group">
							<div class="help-block">
								<hel:inputCheckbox name="correusBustia" textKey="perfil.usuari.nota.enviament.correus.avisos.bustia" inline="true"/>
								<hel:inputCheckbox name="correusBustiaAgrupatsDia" textKey="perfil.usuari.nota.enviament.correus.bustia.agrupats" inline="true"/>
							</div>
							<div class="control-group fila_reducida">
								<hel:inputText name="emailAlternatiu" textKey="persona.consulta.email.alternatiu" placeholderKey="persona.consulta.email" inline="false"/>
							</div>
						</div>
					</div>
				</div>
				<div class="control-group">
					<div class="label-titol">
						<label class="control-label" for="lc_time"><spring:message code="perfil.usuari.nota.generales"/></label>
						<!-- 
						<div class="control-group">
							<hel:inputSelect name="expedientTipusId" text="Tipo de expediente" placeholder="Tipo de expediente" optionItems="${expedientTipus}" optionValueAttribute="id" optionTextAttribute="nom" inline="false"/>
							<p class="help-block">
								<span class="label label-info">Nota</span> Tipo de expediente per defecte.
							</p>
						</div>
						 -->
						<div class="control-group">
							<hel:inputSelect name="listado" textKey="perfil.usuari.llistat.inicial" placeholderKey="perfil.usuari.llistat.inicial" optionItems="${pantallas}" optionValueAttribute="codi" optionTextAttribute="valor" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.pantalla"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="cabeceraReducida" textKey="perfil.usuari.cabecera" placeholderKey="perfil.usuari.cabecera" optionItems="${cabeceras}" optionValueAttribute="codi" optionTextAttribute="valor" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.cabecera"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="dissenyPestanyes" textKey="perfil.usuari.disseny" placeholderKey="perfil.usuari.disseny" optionItems="${vistesDisseny}" optionValueAttribute="codi" optionTextAttribute="valor" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.disseny"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="numElementosPagina" textKey="perfil.usuari.elements.page" placeholderKey="perfil.usuari.elements.page" optionItems="${numElementsPagina}" optionValueAttribute="codi" optionTextAttribute="valor" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.numelements"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="entornCodi" textKey="perfil.usuari.entorn" placeholderKey="perfil.usuari.entorn" optionItems="${entorns}" optionValueAttribute="codi" optionTextAttribute="nom" emptyOption="true" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.entorn"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="expedientTipusDefecteId" textKey="perfil.usuari.tipus.expedient" placeholderKey="perfil.usuari.tipus.expedient" optionItems="${expedientTipus}" optionValueAttribute="id" optionTextAttribute="nom" emptyOption="true" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.tipusexpedientdefecte"/>
							</p>
						</div>
						<div class="control-group">
							<hel:inputSelect name="consultaId" textKey="perfil.usuari.consulta.tipus" placeholderKey="perfil.usuari.consulta.tipus" optionItems="${consultes}" optionValueAttribute="id" optionTextAttribute="nom" emptyOption="true" inline="false"/>
							<p class="help-block">
								<span class="label label-info"><spring:message code="perfil.usuari.nota"/></span> <spring:message code="perfil.usuari.nota.consulta"/>
							</p>
						</div>
					</div>
				</div>
				<div class="control-group">
					<div class="label-titol">
						<label class="control-label"><spring:message code="perfil.usuari.nota.filtres"/></label>
						<div class="form-group">
							<div class="help-block">
								<hel:inputCheckbox name="filtroExpedientesActivos" textKey="perfil.usuari.nota.filtre.defecte" inline="true"/>
							</div>
						</div>
					</div>
				</div>
				<div id="modal-botons" class="pull-right">
					<button type="button" class="btn btn-default" data-modal-cancel="true"><spring:message code="comu.boto.tancar"/></button>
					<input class="btn btn-primary" type="submit" id="guardar" name="accio" value="<spring:message code="tasca.tramitacio.boto.guardar"/>" />
				</div>
			</form:form>
		</div>
	</div>
</body>
</html>
