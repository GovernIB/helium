<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib uri="http://www.springframework.org/tags/form" prefix="form" %>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Auditoria transversal: operacions de tots els expedients dels tipus que l'usuari administra, amb filtre, exportació
	CSV i, a part, l'índex resum dels expedients amb l'auditoria arxivada.
--%>
<html>
<head>
	<title><spring:message code="auditoria.titol"/></title>
	<meta name="title" content="<spring:message code='auditoria.titol'/>"/>
	<meta name="screen" content="auditoria">
	<meta name="title-icon-class" content="fa fa-history"/>
	<script src="<c:url value="/webjars/datatables.net/1.10.25/js/jquery.dataTables.min.js"/>"></script>
	<script src="<c:url value="/webjars/datatables.net-bs/1.10.19/js/dataTables.bootstrap.min.js"/>"></script>
	<script src="<c:url value="/js/jquery/jquery.maskedinput.js"/>"></script>
	<script src="<c:url value="/js/moment.js"/>"></script>
	<script src="<c:url value="/js/moment-with-locales.min.js"/>"></script>
	<script src="<c:url value="/js/bootstrap-datetimepicker.js"/>"></script>
	<link href="<c:url value="/css/bootstrap-datetimepicker.min.css"/>" rel="stylesheet">
	<link href="<c:url value="/webjars/datatables.net-bs/1.10.19/css/dataTables.bootstrap.min.css"/>" rel="stylesheet"></link>
	<link href="<c:url value="/css/select2.css"/>" rel="stylesheet"/>
	<link href="<c:url value="/css/select2-bootstrap.css"/>" rel="stylesheet"/>
	<script src="<c:url value="/webjars/select2/3.4.8/select2.min.js"/>"></script>
	<script src="<c:url value="/js/select2-locales/select2_locale_ca.js"/>"></script>
	<script src="<c:url value="/js/jsrender.min.js"/>"></script>
	<script src="<c:url value="/js/webutil.common.js"/>"></script>
	<script src="<c:url value="/js/webutil.datatable.js"/>"></script>
	<script src="<c:url value="/js/webutil.modal.js"/>"></script>
	<style type="text/css">
		#auditoriaDatatable td.canvis {font-size: 85%; color: #555; max-width: 320px; word-wrap: break-word;}
		#auditoriaDatatable td small {color: #777;}
		.auditoria-seccio {margin-top: 20px;}
	</style>
	<script type="text/javascript">
	// <![CDATA[
	$(document).ready(function() {
		$("#netejar").click(function() {
			$('#expedientTipusId, #categoria, #origen, #resultat').val('').change();
		});
	});
	// ]]>
	</script>
</head>
<body>
	<form:form action="" method="post" cssClass="well" modelAttribute="auditoriaFiltreCommand">
		<div class="row">
			<div class="col-md-3">
				<hel:inputSelect name="expedientTipusId" textKey="auditoria.filtre.tipus" placeholderKey="auditoria.filtre.tipus"
					optionItems="${expedientsTipus}" optionValueAttribute="id" optionTextAttribute="nom" emptyOption="true" inline="true"/>
			</div>
			<div class="col-md-3">
				<hel:inputText name="expedientNumero" textKey="auditoria.filtre.expedient" placeholderKey="auditoria.filtre.expedient" inline="true"/>
			</div>
			<div class="col-md-2">
				<hel:inputText name="usuari" textKey="expedient.registre.filtre.usuari" placeholderKey="expedient.registre.filtre.usuari" inline="true"/>
			</div>
			<div class="col-md-2">
				<hel:inputDate name="dataInici" textKey="expedient.registre.filtre.dataInici" placeholderKey="expedient.registre.filtre.dataInici" inline="true"/>
			</div>
			<div class="col-md-2">
				<hel:inputDate name="dataFi" textKey="expedient.registre.filtre.dataFi" placeholderKey="expedient.registre.filtre.dataFi" inline="true"/>
			</div>
		</div>
		<div class="row">
			<div class="col-md-3">
				<select name="categoria" id="categoria" class="form-control registre-select">
					<option value=""></option>
					<c:forEach var="categoria" items="${categories}">
						<option value="${categoria}"<c:if test="${auditoriaFiltreCommand.categoria == categoria}"> selected</c:if>><spring:message code="expedient.log.categoria.${categoria}"/></option>
					</c:forEach>
				</select>
			</div>
			<div class="col-md-3">
				<select name="origen" id="origen" class="form-control registre-select">
					<option value=""></option>
					<c:forEach var="origen" items="${origens}">
						<option value="${origen}"<c:if test="${auditoriaFiltreCommand.origen == origen}"> selected</c:if>><spring:message code="expedient.log.origen.${origen}"/></option>
					</c:forEach>
				</select>
			</div>
			<div class="col-md-2">
				<select name="resultat" id="resultat" class="form-control registre-select">
					<option value=""></option>
					<option value="OK"<c:if test="${auditoriaFiltreCommand.resultat == 'OK'}"> selected</c:if>><spring:message code="expedient.log.resultat.OK"/></option>
					<option value="ERROR"<c:if test="${auditoriaFiltreCommand.resultat == 'ERROR'}"> selected</c:if>><spring:message code="expedient.log.resultat.ERROR"/></option>
				</select>
			</div>
			<div class="col-md-2">
				<div class="checkbox" style="margin-top: 7px;">
					<label><form:checkbox path="ambAccions"/> <spring:message code="auditoria.filtre.ambAccions"/></label>
				</div>
			</div>
			<div class="col-md-2">
				<div class="pull-right">
					<a class="btn btn-default" href="<c:url value="/auditoria/csv"/>" title="<spring:message code='expedient.registre.exportar.csv'/>"><span class="fa fa-download"></span></a>
					<button id="netejar" type="submit" name="accio" value="netejar" class="btn btn-default"><spring:message code="comu.filtre.netejar"/></button>
					<button type="submit" name="accio" value="consultar" class="btn btn-primary"><span class="fa fa-filter"></span>&nbsp;<spring:message code="comu.filtre.filtrar"/></button>
				</div>
			</div>
		</div>
	</form:form>

	<table	id="auditoriaDatatable"
			data-toggle="datatable"
			data-url="<c:url value="/auditoria/datatable"/>"
			data-paging-enabled="true"
			data-ordering="true"
			data-default-order="0"
			data-default-dir="desc"
			class="table table-striped table-bordered table-hover">
		<thead>
			<tr>
				<th data-col-name="data" data-converter="datetime" width="12%"><spring:message code="expedient.document.data"/></th>
				<th data-col-name="usuari" width="10%"><spring:message code="expedient.registre.usuari"/></th>
				<th data-col-name="expedientTipusNom" width="12%"><spring:message code="auditoria.filtre.tipus"/></th>
				<th data-col-name="expedientNumero" data-template="#cellExpedientTemplate" width="12%"><spring:message code="auditoria.filtre.expedient"/>
					<script id="cellExpedientTemplate" type="text/x-jsrender">
						{{if expedientId}}<a href="<c:url value="/expedient/{{:expedientId}}"/>?pipellaActiva=registre" target="_blank">{{>expedientNumero}}</a>{{else expedientNumero}}{{>expedientNumero}} <span class="label label-default"><spring:message code="auditoria.expedient.esborrat"/></span>{{else}}<span class="label label-info"><spring:message code="auditoria.expedient.administracio"/></span>{{/if}}
					</script>
				</th>
				<th data-col-name="accioTipus" data-template="#cellAccioTemplate"><spring:message code="expedient.log.accio"/>
					<script id="cellAccioTemplate" type="text/x-jsrender">
						{{>accioText}}{{if descripcio}}<br/><small>{{>descripcio}}</small>{{/if}}
						{{if !expedientId && !expedientNumero && accioParams}}<br/><small>{{>accioParams}}</small>{{/if}}
						{{if resultat == 'ERROR'}}<br/><span class="label label-danger"><spring:message code="expedient.log.resultat.ERROR"/></span> <small>{{>error}}</small>{{/if}}
					</script>
				</th>
				<th data-col-name="categoria" data-template="#cellCategoriaTemplate" width="8%"><spring:message code="expedient.registre.categoria"/>
					<script id="cellCategoriaTemplate" type="text/x-jsrender">{{if categoria}}{{:~textCategoria(categoria)}}{{/if}}</script>
				</th>
				<th data-col-name="origen" data-template="#cellOrigenTemplate" width="8%"><spring:message code="expedient.registre.origen"/>
					<script id="cellOrigenTemplate" type="text/x-jsrender">{{if origen}}{{:~textOrigen(origen)}}{{/if}}{{if execucioMassivaId}} &#35;{{:execucioMassivaId}}{{/if}}</script>
				</th>
				<th data-col-name="resumCanvis" data-orderable="false" data-template="#cellCanvisTemplate"><spring:message code="expedient.registre.canvis"/>
					<script id="cellCanvisTemplate" type="text/x-jsrender">
						<span style="font-size: 85%; color: #555;">{{>resumCanvis}}</span>
					</script>
				</th>
				<%-- Propietats que fan servir les plantilles: el datatable només envia les de les columnes declarades --%>
				<th data-col-name="expedientId" data-visible="false" data-orderable="false"></th>
				<th data-col-name="accioText" data-visible="false" data-orderable="false"></th>
				<th data-col-name="descripcio" data-visible="false" data-orderable="false"></th>
				<th data-col-name="resultat" data-visible="false" data-orderable="false"></th>
				<th data-col-name="error" data-visible="false" data-orderable="false"></th>
				<th data-col-name="execucioMassivaId" data-visible="false" data-orderable="false"></th>
				<th data-col-name="accioParams" data-visible="false" data-orderable="false"></th>
			</tr>
		</thead>
	</table>

	<div class="auditoria-seccio">
		<h4><spring:message code="auditoria.consultes.titol"/></h4>
		<p class="text-muted"><spring:message code="auditoria.consultes.info"/></p>
		<table	id="auditoriaConsultesDatatable"
				data-toggle="datatable"
				data-url="<c:url value="/auditoria/consultes/datatable"/>"
				data-paging-enabled="true"
				data-ordering="true"
				data-default-order="0"
				data-default-dir="desc"
				class="table table-striped table-bordered table-hover">
			<thead>
				<tr>
					<th data-col-name="data" data-converter="datetime" width="12%"><spring:message code="expedient.document.data"/></th>
					<th data-col-name="usuari" width="10%"><spring:message code="expedient.registre.usuari"/></th>
					<th data-col-name="expedientTipusNom" width="12%"><spring:message code="auditoria.filtre.tipus"/></th>
					<th data-col-name="expedientNumero" data-template="#cellConsultaExpedientTemplate" width="12%"><spring:message code="auditoria.filtre.expedient"/>
						<script id="cellConsultaExpedientTemplate" type="text/x-jsrender">
							{{if expedientId}}<a href="<c:url value="/expedient/{{:expedientId}}"/>?pipellaActiva=registre" target="_blank">{{>expedientNumero}}</a>{{else}}{{>expedientNumero}} <span class="label label-default"><spring:message code="auditoria.expedient.esborrat"/></span>{{/if}}
						</script>
					</th>
					<th data-col-name="element" data-template="#cellConsultaElementTemplate"><spring:message code="expedient.registre.consultes.element"/>
						<script id="cellConsultaElementTemplate" type="text/x-jsrender">{{:~textElement(element)}}{{if descripcio}}<br/><small>{{>descripcio}}</small>{{/if}}{{if element == 'RESUM_DIA'}}<br/><a href="<c:url value="/auditoria/consultes"/>/{{:id}}/detall" data-toggle="modal"><span class="fa fa-search"></span> <spring:message code="expedient.registre.consultes.detall"/></a>{{/if}}</script>
					</th>
					<th data-col-name="origen" data-template="#cellConsultaOrigenTemplate" width="8%"><spring:message code="expedient.registre.origen"/>
						<script id="cellConsultaOrigenTemplate" type="text/x-jsrender">{{if origen}}{{:~textOrigen(origen)}}{{/if}}</script>
					</th>
					<th data-col-name="expedientId" data-visible="false" data-orderable="false"></th>
					<th data-col-name="descripcio" data-visible="false" data-orderable="false"></th>
				</tr>
			</thead>
		</table>
	</div>

	<div class="auditoria-seccio">
		<h4><spring:message code="auditoria.resum.titol"/></h4>
		<p class="text-muted"><spring:message code="auditoria.resum.info"/></p>
		<table	id="auditoriaResumDatatable"
				data-toggle="datatable"
				data-url="<c:url value="/auditoria/resum/datatable"/>"
				data-paging-enabled="true"
				data-ordering="true"
				data-default-order="4"
				data-default-dir="desc"
				class="table table-striped table-bordered table-hover">
			<thead>
				<tr>
					<th data-col-name="usuari"><spring:message code="expedient.registre.usuari"/></th>
					<th data-col-name="expedientTipusNom"><spring:message code="auditoria.filtre.tipus"/></th>
					<th data-col-name="expedientNumero" data-template="#cellResumExpedientTemplate"><spring:message code="auditoria.filtre.expedient"/>
						<script id="cellResumExpedientTemplate" type="text/x-jsrender">
							<a href="<c:url value="/expedient/{{:expedientId}}"/>?pipellaActiva=registre" target="_blank">{{>expedientNumero}}</a>
						</script>
					</th>
					<th data-col-name="primeraData" data-converter="datetime"><spring:message code="auditoria.resum.primera"/></th>
					<th data-col-name="darreraData" data-converter="datetime"><spring:message code="auditoria.resum.darrera"/></th>
					<th data-col-name="operacions"><spring:message code="auditoria.resum.operacions"/></th>
					<th data-col-name="categories" data-orderable="false"><spring:message code="expedient.registre.categoria"/></th>
					<th data-col-name="expedientId" data-visible="false" data-orderable="false"></th>
				</tr>
			</thead>
		</table>
	</div>

	<script type="text/javascript">
	// <![CDATA[
	var textsCategoria = {<c:forEach var="categoria" items="${categories}" varStatus="st">"${categoria}": "<spring:message code='expedient.log.categoria.${categoria}' javaScriptEscape='true'/>"<c:if test="${!st.last}">,</c:if></c:forEach>};
	var textsOrigen = {<c:forEach var="origen" items="${origens}" varStatus="st">"${origen}": "<spring:message code='expedient.log.origen.${origen}' javaScriptEscape='true'/>"<c:if test="${!st.last}">,</c:if></c:forEach>};
	var textsElement = {<c:forEach var="element" items="${elementsConsulta}" varStatus="st">"${element}": "<spring:message code='auditoria.consulta.element.${element}' javaScriptEscape='true'/>"<c:if test="${!st.last}">,</c:if></c:forEach>};
	$.views.helpers({
		textElement: function(codi) { return textsElement[codi] || codi; },
		textCategoria: function(codi) { return textsCategoria[codi] || codi; },
		textOrigen: function(codi) { return textsOrigen[codi] || codi; }
	});
	$(document).ready(function() {
		var placeholders = {
			categoria: "<spring:message code='expedient.registre.filtre.categoria' javaScriptEscape='true'/>",
			origen: "<spring:message code='expedient.registre.filtre.origen' javaScriptEscape='true'/>",
			resultat: "<spring:message code='expedient.registre.filtre.resultat' javaScriptEscape='true'/>"
		};
		$('select.registre-select').each(function() {
			$(this).select2({width: '100%', theme: 'bootstrap', placeholder: placeholders[this.id], allowClear: true, minimumResultsForSearch: 10});
		});
	});
	// ]]>
	</script>
</body>
</html>
