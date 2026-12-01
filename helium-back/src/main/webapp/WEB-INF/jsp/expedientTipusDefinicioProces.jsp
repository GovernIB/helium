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

<script src="<c:url value="/js/webutil.common.js"/>"></script>
<script src="<c:url value="/js/webutil.datatable.js"/>"></script>
<script src="<c:url value="/js/webutil.modal.js"/>"></script>

<script type="text/javascript" src="<c:url value="/js/jquery/jquery.tablednd.js"/>"></script>

<c:choose>
	<c:when test="${not empty expedientTipus}">

		<div class="botons-titol text-right">
		</div>
		<table	id="expedientTipusDefinicioProces"
				data-rowId="id"
				data-toggle="datatable"
				data-url="${expedientTipus.id}/definicionsProces/datatable"
				data-paging-enabled="true"
				data-info-type="search+button"
				data-ordering="true"
				data-botons-template="#tableExpedientTipusDefinicioProcesButtonsTemplate"
				data-default-order="1"
				data-rowhref-template="#rowhrefTemplate"
				class="table table-striped table-bordered table-hover">
			<thead>
				<tr>
					<th data-col-name="id" data-visible="false"/>
					<th data-col-name="bpmKey" width="20%" data-template="#cellExpedientTipusDefinicioBpmkeyTemplate">
					<spring:message code="expedient.tipus.definicioProces.llistat.columna.nom"/>
						<script id="cellExpedientTipusDefinicioBpmkeyTemplate" type="text/x-jsrender">
								{{if heretat }}
									<span class="dada-heretada">{{:bpmKey}}</span>
									<span class="label label-primary herencia" title="<spring:message code="expedient.tipus.definicioProces.llistat.columna.nom.heretat"/>">R</span>
								{{else}}
									{{:bpmKey}}
									{{if sobreescriu }}
										<span class="label label-warning herencia" title="<spring:message code="expedient.tipus.definicioProces.llistat.columna.nom.sobreescriu"/>">S</span>
									{{/if}}
								{{/if}}
						</script>
					</th>
					<th data-col-name="versioCount" data-orderable="false"><spring:message code="expedient.tipus.definicioProces.llistat.columna.versions"/></th>
					<th data-col-name="dataCreacio" data-converter="datetime"><spring:message code="expedient.tipus.definicioProces.llistat.columna.dataDarreraVersio"/></th>
					<th data-col-name="versio" data-orderable="true"><spring:message code="definicio.proces.llistat.columna.versio"/></th>
					<th data-col-name="bpmKey" data-template="#cellexpedientTipusDefinicioProcesInicialTemplate">
					<spring:message code="expedient.tipus.definicioProces.llistat.columna.inicial"/>
						<script id="cellexpedientTipusDefinicioProcesInicialTemplate" type="text/x-jsrender">
						{{if ~inicial(bpmKey) && expedientTipus != null }}
							<spring:message code="comu.check"></spring:message>
						{{/if}}
						</script>
					</th>
					<th data-col-name="expedientTipus.id" data-template="#cellexpedientTipusDefinicioProcesGlobalTemplate">
					<spring:message code="expedient.tipus.definicioProces.llistat.columna.global"/>
						<script id="cellexpedientTipusDefinicioProcesGlobalTemplate" type="text/x-jsrender">
						{{if expedientTipus == null }}
							<spring:message code="comu.check"></spring:message>
						{{/if}}
						</script>
					</th>
					<th data-template="#cellexpedientTipusDefinicioProcesAccionsTemplate" data-orderable="false" width="10%">
						<script id="cellexpedientTipusDefinicioProcesAccionsTemplate" type="text/x-jsrender">
						<div class="dropdown">
							<button class="btn btn-primary" data-toggle="dropdown"><span class="fa fa-cog"></span>&nbsp;<spring:message code="comu.boto.accions"/>&nbsp;<span class="caret"></span></button>
							<ul class="dropdown-menu">
								<li><a href="../definicioProces/{{:bpmKey}}/{{:id}}?origen=expedientTipus" class="consultar-expedient"><span class="fa fa-folder-open"></span>&nbsp;<spring:message code="expedient.tipus.definicioProces.llistat.definicioProces.dissenyar"/></a></li>
								{{if ${!heretat && potDissenyarExpedientTipusAdmin} }}
									<li><a data-toggle="ajax" class="btn-inicial" data-bpmkey="{{:bpmKey}}" href="${expedientTipus.id}/definicionsProces/{{:id}}/inicial"><span class="fa fa-flag-checkered"></span>&nbsp;<spring:message code="expedient.tipus.definicioProces.llistat.definicioProces.inicial"/></a></li>
									<li><a data-toggle="modal" href="${expedientTipus.id}/definicionsProces/{{:id}}/incorporar"><span class="fa fa-download"></span>&nbsp;<spring:message code="expedient.tipus.definicioProces.llistat.definicioProces.incorporar"/></a></li>
									<li><a data-toggle="modal" href="../definicioProces/{{:bpmKey}}/exportar?definicioProcesId={{:id}}"><span class="fa fa-sign-out"></span>&nbsp;<spring:message code="comu.filtre.exportar"/></a></li>
									<li><a data-toggle="modal" href="../definicioProces/importar?definicioProcesId={{:id}}"><span class="fa fa-sign-in"></span>&nbsp;<spring:message code="comu.importar"/></a></li>
									<li><a data-toggle="ajax" class="btn-delete" href="../definicioProces/{{:bpmKey}}/{{:id}}/delete" data-confirm="<spring:message code="expedient.tipus.definicioProces.llistat.definicioProces.esborrar.confirmacio"/>"><span class="fa fa-trash-o"></span>&nbsp;<spring:message code="expedient.tipus.definicioProces.llistat.definicioProces.esborrar"/></a></li>
								{{/if}}
							</ul>
						</div>
						</script>
					</th>
					<th data-col-name="sobreescriu" data-visible="false"/>
					<th data-col-name="heretat" data-visible="false"/>
				</tr>
			</thead>
		</table>
		<script id="rowhrefTemplate" type="text/x-jsrender">../definicioProces/{{:bpmKey}}/{{:id}}?origen=expedientTipus</script>
		<script id="tableExpedientTipusDefinicioProcesButtonsTemplate" type="text/x-jsrender">
			<div class="botons-titol text-right">
				<button type="button" id="botoGlobalsNoUtilitzades" class="btn btn-default" aria-pressed="false"
						title="<spring:message code="expedient.tipus.definicioProces.llistat.globals.totes.info"/>">
					<span class="fa fa-globe"></span>&nbsp;<spring:message code="expedient.tipus.definicioProces.llistat.globals.totes"/></button>
			{{if ${potDissenyarExpedientTipusAdmin} }}
					<a class="btn btn-default" href="../definicioProces/desplegar?expedientTipusId=${expedientTipus.id}" data-toggle="modal">
						<span class="fa fa-download"></span>&nbsp;<spring:message code="comu.filtre.desplegar"/></a>
					<a class="btn btn-primary" href="<c:url value="/expedientTipus/${expedientTipus.id}/definicionsProces/new" />">
						<span class="fa fa-object-group"></span>&nbsp;<spring:message code="definicio.proces.pipelles.pipella.editor"/></a>
			{{/if}}
			</div>
		</script>
	</c:when>
	<c:otherwise>
		<div class="well well-small"><spring:message code='expedient.dada.expedient.cap'/></div>
	</c:otherwise>
</c:choose>

<script type="text/javascript">
// <![CDATA[
// Valor bpmKey de la DP inicial del TE
var bpmProcessDefinitionKey = "${expedientTipus.bpmProcessDefinitionKey}";

// Funció per al template de la columna inicial per comparar amb la variable javascript anterior
function inicialFunction(bpmKey) {
	return bpmProcessDefinitionKey == bpmKey;
}

$(document).ready(function() {

	// Afegeix la funció javascript pel template de la columna inicial
	var templateHelpers = {inicial: inicialFunction};
	$.views.helpers(templateHelpers);

	// Botó per mostrar també les definicions globals que no crida cap definició del tipus d'expedient
	$(document).off('click.globalsNoUtilitzades').on('click.globalsNoUtilitzades', '#botoGlobalsNoUtilitzades', function() {
		var $boto = $(this);
		var totes = !$boto.hasClass('active');
		$boto.toggleClass('active', totes).attr('aria-pressed', totes);
		$('#expedientTipusDefinicioProces').webutilDatatable('refresh', {totesGlobals: totes});
	});

	// Events quan la taula es pinta
	$('#expedientTipusDefinicioProces').on('draw.dt', function() {
		// Botó per incorporar la informació de la definició de procés
		$("#expedientTipusDefinicioProces a.btn-incorporar").click(function(e) {
			var $a = $(this);
			var getUrl = $a.attr('href');
			$.ajax({
				type: 'GET',
				url: getUrl,
				async: true,
				error: function(error) {
					console.log('Error:'+error);
				},
				complete: function() {
					webutilRefreshMissatges();
					$a.closest('div .dropdown').removeClass('open');
				}
			});
			e.stopImmediatePropagation();
			return false;
		});
	});
});

function refrescaTaula() {
	//$('#expedientTipusDefinicioProces').webutilDatatable('refresh');
}

// ]]>
</script>
