<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Pestanya Registre de l'expedient: operacions (auditoria) per data (ordre, per defecte de la més antiga a la més
	recent; la capçalera Data el canvia), amb filtres, exportació
	CSV i les accions de retrocés (desfer, retrocedir fins aquí i refer).
	Vista: una taula per procés (com les altres pestanyes) o una de sola. Agrupació: totes les operacions (detallat,
	amb les accions niades desplegables) o una fila per tasca que desplega les seves operacions (per tasques).
	Amb una sola taula, plafó gràfic de passes a la dreta (registrePassa.tag, css/registrePasses.css): en passar per
	sobre d'una icona de retrocés, previsualitza com quedaria (js/helium.registrePasses.js).
--%>
<link href="<c:url value="/css/registrePasses.css?v=3"/>" rel="stylesheet"/>
<script src="<c:url value="/js/helium.registrePasses.js?v=3"/>"></script>
<style type="text/css">
#contingut-registre th.registre-ordre {cursor: pointer; white-space: nowrap;}
#contingut-registre .registre-filtre .input-group-addon {cursor: pointer;}
#contingut-registre .registre-opcions .btn-group {margin-right: 6px;}
#contingut-registre .registre-eines {margin: 0 0 12px 0;}
#contingut-registre .registre-eines .btn {margin: 0 4px 4px 0;}
#contingut-registre table.registre-operacions {margin-bottom: 10px;}
#contingut-registre table.registre-operacions td {vertical-align: top;}
#contingut-registre table.registre-operacions td.registre-data {white-space: nowrap;}
#contingut-registre tr.registre-fill td {background: #f7f7f7; font-size: 90%;}
#contingut-registre tr.registre-nivell-1 td:first-child {padding-left: 24px;}
#contingut-registre tr.registre-nivell-2 td:first-child {padding-left: 44px;}
#contingut-registre tr.registre-error td {color: #a94442;}
#contingut-registre tr.registre-retrocedit td {text-decoration: line-through; color: #888;}
#contingut-registre tr.registre-retrocedit td.registre-accions {text-decoration: none;}
#contingut-registre tr.registre-tasca td {background: #eef4fa;}
#contingut-registre .registre-canvis {font-size: 85%; color: #555; max-width: 380px;}
#contingut-registre .registre-canvis-contingut {display: flex; align-items: flex-start;}
#contingut-registre .registre-canvis-elements {flex: 1; min-width: 0;}
#contingut-registre .registre-canvi {display: inline-block; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; vertical-align: top; padding: 0 6px; margin: 0 3px 3px 0; border: 1px solid #ccc; border-radius: 3px; background: #f5f5f5; color: #333;}
#contingut-registre .registre-canvi-DADES {background: #eaf2fb; border-color: #b9d0ec;}
#contingut-registre .registre-canvi-DOCUMENTS {background: #ebf6ea; border-color: #b9dcb5;}
#contingut-registre .registre-canvi-EXPEDIENT {background: #fcf3e3; border-color: #ebd3a6;}
#contingut-registre .registre-veure-canvis {flex: none; margin-left: 6px; font-size: 14px;}
#contingut-registre .registre-accions {white-space: nowrap; text-align: right;}
#contingut-registre .registre-accions a {padding: 0 3px;}
#contingut-registre .registre-desplegar {cursor: pointer; width: 10px;}
#contingut-registre div.procesRegistre {
	color: white !important;
	background-color: #428bca !important;
	border-color: #357ebd !important;
	font-weight: bold;
}
#contingut-registre div.procesRegistre:hover {
	background-color: #3071a9 !important;
	border-color: #285e8e !important;
}
#contingut-registre div.procesRegistre .badge {background-color: white; color: #428bca; margin-right: 6px;}
#contingut-registre .registre-proces > .panel-body {padding: 10px 10px 0 10px;}
#contingut-registre .registre-proces > .panel-body > .well {margin-bottom: 10px;}
</style>

<form id="registre-filtre" class="well registre-filtre" onsubmit="return registreFiltrar();">
	<input type="hidden" name="vista" value="${vista}"/>
	<input type="hidden" name="agrupacio" value="${agrupacio}"/>
	<input type="hidden" name="ordre" value="${ordre}"/>
	<div class="row">
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-usuari"><spring:message code="expedient.registre.filtre.usuari"/></label>
				<input type="text" id="registre-usuari" class="form-control" name="usuari" value="${fn:escapeXml(filtre.usuari)}" placeholder="<spring:message code='expedient.registre.filtre.usuari'/>"/>
			</div>
		</div>
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-categoria"><spring:message code="expedient.registre.categoria"/></label>
				<select id="registre-categoria" class="form-control registre-select" name="categoria" data-placeholder="<spring:message code='expedient.registre.filtre.categoria'/>">
					<option value=""></option>
					<c:forEach var="categoria" items="${categories}">
						<option value="${categoria}"<c:if test="${filtre.categoria == categoria}"> selected</c:if>><spring:message code="expedient.log.categoria.${categoria}"/></option>
					</c:forEach>
				</select>
			</div>
		</div>
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-origen"><spring:message code="expedient.registre.origen"/></label>
				<select id="registre-origen" class="form-control registre-select" name="origen" data-placeholder="<spring:message code='expedient.registre.filtre.origen'/>">
					<option value=""></option>
					<c:forEach var="origen" items="${origens}">
						<option value="${origen}"<c:if test="${filtre.origen == origen}"> selected</c:if>><spring:message code="expedient.log.origen.${origen}"/></option>
					</c:forEach>
				</select>
			</div>
		</div>
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-resultat"><spring:message code="expedient.registre.filtre.resultat"/></label>
				<select id="registre-resultat" class="form-control registre-select" name="resultat" data-placeholder="<spring:message code='expedient.registre.filtre.resultat'/>">
					<option value=""></option>
					<option value="OK"<c:if test="${filtre.resultat == 'OK'}"> selected</c:if>><spring:message code="expedient.log.resultat.OK"/></option>
					<option value="ERROR"<c:if test="${filtre.resultat == 'ERROR'}"> selected</c:if>><spring:message code="expedient.log.resultat.ERROR"/></option>
				</select>
			</div>
		</div>
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-dataInici"><spring:message code="expedient.registre.filtre.dataInici"/></label>
				<div class="input-group">
					<input type="text" id="registre-dataInici" class="form-control registre-dia" name="dataInici" value="<fmt:formatDate value='${filtre.dataInici}' pattern='dd/MM/yyyy'/>" placeholder="<spring:message code='expedient.registre.filtre.dataInici'/>" autocomplete="off"/>
					<span class="input-group-addon"><span class="fa fa-calendar"></span></span>
				</div>
			</div>
		</div>
		<div class="col-md-2">
			<div class="form-group">
				<label class="sr-only" for="registre-dataFi"><spring:message code="expedient.registre.filtre.dataFi"/></label>
				<div class="input-group">
					<input type="text" id="registre-dataFi" class="form-control registre-dia" name="dataFi" value="<fmt:formatDate value='${filtre.dataFi}' pattern='dd/MM/yyyy'/>" placeholder="<spring:message code='expedient.registre.filtre.dataFi'/>" autocomplete="off"/>
					<span class="input-group-addon"><span class="fa fa-calendar"></span></span>
				</div>
			</div>
		</div>
	</div>
	<div class="row">
		<div class="col-md-10 registre-opcions">
			<div class="btn-group">
				<button type="button" class="btn btn-default<c:if test="${agrupacio == 'DETALL'}"> active</c:if>" onclick="registreOpcio('agrupacio', 'DETALL');" title="<spring:message code='expedient.registre.agrupacio.DETALL.info'/>"><span class="fa fa-list"></span>&nbsp;<spring:message code="expedient.registre.agrupacio.DETALL"/></button>
				<c:choose>
					<c:when test="${perEstats}">
						<button type="button" class="btn btn-default<c:if test="${agrupacio == 'ESTATS'}"> active</c:if>" onclick="registreOpcio('agrupacio', 'ESTATS');" title="<spring:message code='expedient.registre.agrupacio.ESTATS.info'/>"><span class="fa fa-flag"></span>&nbsp;<spring:message code="expedient.registre.agrupacio.ESTATS"/></button>
					</c:when>
					<c:otherwise>
						<button type="button" class="btn btn-default<c:if test="${agrupacio == 'TASQUES'}"> active</c:if>" onclick="registreOpcio('agrupacio', 'TASQUES');" title="<spring:message code='expedient.registre.agrupacio.TASQUES.info'/>"><span class="fa fa-tasks"></span>&nbsp;<spring:message code="expedient.registre.agrupacio.TASQUES"/></button>
					</c:otherwise>
				</c:choose>
				<button type="button" class="btn btn-default<c:if test="${agrupacio == 'USUARIS'}"> active</c:if>" onclick="registreOpcio('agrupacio', 'USUARIS');" title="<spring:message code='expedient.registre.agrupacio.USUARIS.info'/>"><span class="fa fa-users"></span>&nbsp;<spring:message code="expedient.registre.agrupacio.USUARIS"/></button>
			</div>
			<c:if test="${not perEstats}">
			<div class="btn-group">
				<button type="button" class="btn btn-default<c:if test="${vista == 'PROCESSOS'}"> active</c:if>" onclick="registreOpcio('vista', 'PROCESSOS');" title="<spring:message code='expedient.registre.vista.PROCESSOS.info'/>"><span class="fa fa-sitemap"></span>&nbsp;<spring:message code="expedient.registre.vista.PROCESSOS"/></button>
				<button type="button" class="btn btn-default<c:if test="${vista == 'UNICA'}"> active</c:if>" onclick="registreOpcio('vista', 'UNICA');" title="<spring:message code='expedient.registre.vista.UNICA.info'/>"><span class="fa fa-bars"></span>&nbsp;<spring:message code="expedient.registre.vista.UNICA"/></button>
			</div>
			</c:if>
		</div>
		<div class="col-md-2">
			<div class="pull-right">
				<button type="button" class="btn btn-default" onclick="registreNetejar();"><spring:message code="comu.filtre.netejar"/></button>
				<button type="submit" class="btn btn-primary"><span class="fa fa-filter"></span>&nbsp;<spring:message code="comu.filtre.filtrar"/></button>
			</div>
		</div>
	</div>
</form>
<%-- Eines del registre (no formen part del filtre) --%>
<div class="registre-eines">
		<a class="btn btn-default" id="registre-csv" href="#"><span class="fa fa-download"></span>&nbsp;<spring:message code="expedient.registre.exportar.csv"/></a>
		<c:if test="${!perEstats}">
			<a id="registre-flux" class="btn btn-default registre-modal" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/flux"/>" title="<spring:message code='expedient.registre.flux.info'/>"><span class="fa fa-share-alt"></span>&nbsp;<spring:message code="expedient.registre.flux"/></a>
		</c:if>
		<a id="registre-punts" class="btn btn-default registre-modal" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/punts"/>" title="<spring:message code='expedient.registre.punts.info'/>"><span class="fa fa-flag"></span>&nbsp;<spring:message code="expedient.registre.punts"/></a>
		<a id="registre-comparar" class="btn btn-default registre-modal" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/comparar"/>" title="<spring:message code='expedient.registre.comparar.info'/>"><span class="fa fa-columns"></span>&nbsp;<spring:message code="expedient.registre.comparar"/></a>
		<a id="registre-consultes" class="btn btn-default registre-modal" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/consultes"/>" title="<spring:message code='expedient.registre.consultes.info'/>"><span class="fa fa-eye"></span>&nbsp;<spring:message code="expedient.registre.consultes"/></a>
		<c:if test="${expedient.permisAdministration}">
			<a id="registre-integritat" class="btn btn-default registre-modal" data-rdt-link-modal="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/integritat"/>" title="<spring:message code='expedient.registre.integritat.info'/>"><span class="fa fa-shield"></span>&nbsp;<spring:message code="expedient.registre.integritat"/></a>
		</c:if>
</div>

<c:choose>
	<c:when test="${numOperacions == 0}">
		<div class="well well-small"><spring:message code='expedient.log.expedient.cap' /></div>
	</c:when>
	<c:otherwise>
		<%-- Plafó gràfic de passes: només amb una sola taula (registre únic o expedient per estats) i no per usuaris --%>
		<c:set var="ambPasses" value="${fn:length(grups) == 1 && agrupacio != 'USUARIS'}"/>
		<c:forEach var="grup" items="${grups}" varStatus="grupStatus">
			<c:set var="ambCapcalera" value="${not empty grup.processInstanceId}"/>
			<c:if test="${ambCapcalera}">
				<div class="panel panel-default registre-proces">
					<div id="registre-titol-${grupStatus.index}" class="panel-heading clicable procesRegistre" data-toggle="collapse" data-target="#registre-panel-${grupStatus.index}">
						<span class="badge">${fn:length(grup.files)}</span>
						<c:choose>
							<c:when test="${grup.principal}"><spring:message code='common.tabsexp.proc_princip'/></c:when>
							<c:when test="${grup.desconegut}"><spring:message code='expedient.registre.proces.desconegut' arguments="${grup.processInstanceId}"/></c:when>
							<c:otherwise>${fn:escapeXml(grup.titol)}</c:otherwise>
						</c:choose>
						<div class="pull-right"><span class="icona-collapse fa ${grupStatus.first ? 'fa-chevron-up' : 'fa-chevron-down'}"></span></div>
					</div>
					<div id="registre-panel-${grupStatus.index}" class="panel-body collapse<c:if test="${grupStatus.first}"> in</c:if>">
			</c:if>
			<c:choose>
				<c:when test="${empty grup.files}">
					<div class="well well-small"><spring:message code="expedient.registre.proces.cap"/></div>
				</c:when>
				<c:otherwise>
					<table class="table table-bordered table-condensed registre-operacions" data-ordre="${ordre}">
						<thead>
							<tr>
								<th class="registre-ordre" onclick="registreOpcio('ordre', '${ordre == 'ASC' ? 'DESC' : 'ASC'}');" title="<spring:message code='expedient.registre.ordre.${ordre}'/>"><spring:message code="expedient.document.data"/>&nbsp;<span class="fa fa-sort-amount-${ordre == 'ASC' ? 'asc' : 'desc'}"></span></th>
								<th><spring:message code="expedient.registre.usuari"/></th>
								<th><spring:message code="expedient.log.accio"/></th>
								<th><spring:message code="expedient.registre.categoria"/></th>
								<th><spring:message code="expedient.registre.origen"/></th>
								<th><spring:message code="expedient.registre.canvis"/></th>
								<th></th>
								<c:if test="${ambPasses}"><th class="registre-passa-capcalera" title="<spring:message code='expedient.registre.passes.info'/>"><span class="fa fa-history"></span>&nbsp;<spring:message code="expedient.registre.passes"/><div class="passa-llegenda"><span class="passa-llegenda-desapareix"><spring:message code="expedient.registre.passes.desapareix"/></span> <span class="passa-llegenda-desti"><spring:message code="expedient.registre.passes.desti"/></span> <span class="passa-llegenda-reapareix"><spring:message code="expedient.registre.passes.reapareix"/></span></div></th></c:if>
							</tr>
						</thead>
						<tbody>
							<c:forEach var="fila" items="${grup.files}" varStatus="filaStatus">
								<c:set var="posicio" value="${filaStatus.first && filaStatus.last ? 'unica' : (filaStatus.first ? 'primera' : (filaStatus.last ? 'darrera' : ''))}"/>
								<c:choose>
									<c:when test="${fila.esTasca}">
										<%-- Vista per tasques: una fila per tasca que desplega les seves operacions --%>
										<c:set var="tasca" value="${fila.tasca}"/>
										<c:set var="grupTasca" value="t${grupStatus.index}-${tasca.id}"/>
										<tr class="registre-tasca<c:if test="${tasca.retrocedida}"> registre-retrocedit</c:if>">
											<td class="registre-data">
												<span class="fa fa-caret-right registre-desplegar" data-grup="${fn:escapeXml(grupTasca)}" title="<spring:message code='expedient.registre.tasca.operacions.info'/>"></span>
												<fmt:formatDate value="${tasca.dataFi}" pattern="dd/MM/yyyy HH:mm:ss"/>
												<c:if test="${tasca.dataInici != tasca.dataFi}"><br/><small class="text-muted"><spring:message code="expedient.registre.tasca.des.de"/> <fmt:formatDate value="${tasca.dataInici}" pattern="dd/MM/yyyy HH:mm:ss"/></small></c:if>
											</td>
											<td>${fn:escapeXml(tasca.usuaris)}</td>
											<td>
												<c:choose>
													<c:when test="${tasca.perUsuari}"><strong><spring:message code="expedient.registre.usuari"/>: ${fn:escapeXml(tasca.nom)}</strong></c:when>
													<c:when test="${tasca.perEstat && empty tasca.nomEstat}"><strong><spring:message code="expedient.registre.estada.sense"/></strong></c:when>
													<c:when test="${tasca.perEstat}"><strong><spring:message code="expedient.registre.estada"/>: ${fn:escapeXml(tasca.nomEstat)}</strong></c:when>
													<c:otherwise><strong><spring:message code="expedient.registre.tasca"/>: ${fn:escapeXml(tasca.nom)}</strong></c:otherwise>
												</c:choose>
												<c:if test="${tasca.perEstat && tasca.actual}"> <span class="label label-info" title="<spring:message code='expedient.registre.estada.actual.info'/>"><spring:message code="expedient.registre.estada.actual"/></span></c:if>
												<c:if test="${tasca.completada && !tasca.perUsuari && !tasca.perEstat}"> <span class="label label-success"><spring:message code="expedient.registre.tasca.completada"/></span></c:if>
												<c:if test="${tasca.error}"> <span class="label label-danger" title="<spring:message code='expedient.registre.tasca.errors.info'/>"><spring:message code="expedient.registre.tasca.errors"/></span></c:if>
											</td>
											<td>
												<c:choose>
													<c:when test="${tasca.perUsuari || tasca.perEstat}"><c:forEach var="categoria" items="${tasca.categories}" varStatus="st"><spring:message code="expedient.log.categoria.${categoria.key}"/>&nbsp;(${categoria.value})<c:if test="${!st.last}"><br/></c:if></c:forEach></c:when>
													<c:otherwise><spring:message code="expedient.log.categoria.TRAMITACIO"/></c:otherwise>
												</c:choose>
											</td>
											<td></td>
											<td class="registre-canvis"><spring:message code="expedient.registre.tasca.operacions" arguments="${fn:length(tasca.operacions)}"/></td>
											<td class="registre-accions">
												<c:set var="completar" value="${tasca.operacioCompletar}"/>
												<c:if test="${!tasca.perUsuari && !tasca.perEstat && expedient.permisLogManage && not empty completar && completar.retrocesTemporal && (completar.retrocesEstat == 'DISPONIBLE' || completar.retrocesEstat == 'REFET')}">
													<a class="icon" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" data-retroces-mode="TEMPORAL" data-retroces-op="${completar.id}" href="<c:url value="/modal/expedient/${expedient.id}/registre/${completar.id}/retroces"><c:param name="mode" value="TEMPORAL"/></c:url>" title="<spring:message code='expedient.registre.accio.temporal'/>"><span class="fa fa-reply-all"></span></a>
												</c:if>
											</td>
											<c:if test="${ambPasses}"><hel:registrePassa passa="${fila.passa}" posicio="${posicio}"/></c:if>
										</tr>
										<c:forEach var="operacio" items="${tasca.operacions}">
											<hel:registreOperacio log="${operacio}" expedient="${expedient}" nivell="${1}" grup="${grupTasca}" accions="${true}" proces="${ambCapcalera ? null : titolsProces[operacio.processInstanceId]}" ambPasses="${ambPasses}" senseLinia="${filaStatus.last}"/>
											<c:forEach var="fill" items="${operacio.fills}">
												<hel:registreOperacio log="${fill}" expedient="${expedient}" nivell="${2}" grup="${grupTasca}" ambPasses="${ambPasses}" senseLinia="${filaStatus.last}"/>
											</c:forEach>
										</c:forEach>
									</c:when>
									<c:otherwise>
										<c:set var="operacio" value="${fila.operacio}"/>
										<c:set var="grupOperacio"><c:if test="${not empty operacio.fills}">o${operacio.id}</c:if></c:set>
										<hel:registreOperacio log="${operacio}" expedient="${expedient}" desplegar="${grupOperacio}" accions="${true}" proces="${ambCapcalera ? null : titolsProces[operacio.processInstanceId]}" ambPasses="${ambPasses}" passa="${ambPasses ? fila.passa : null}" posicio="${posicio}"/>
										<c:forEach var="fill" items="${operacio.fills}">
											<hel:registreOperacio log="${fill}" expedient="${expedient}" nivell="${1}" grup="${grupOperacio}" ambPasses="${ambPasses}" senseLinia="${filaStatus.last}"/>
										</c:forEach>
									</c:otherwise>
								</c:choose>
							</c:forEach>
						</tbody>
					</table>
				</c:otherwise>
			</c:choose>
			<c:if test="${ambCapcalera}">
					</div>
				</div>
			</c:if>
		</c:forEach>
	</c:otherwise>
</c:choose>

<script type="text/javascript">
// <![CDATA[
function registreUrl(sufix) {
	return '<c:url value="/nodeco/expedient/${expedient.id}/registre"/>' + sufix + '?' + $('#registre-filtre').serialize();
}
function registreFiltrar() {
	$('#contingut-registre').load(registreUrl(''));
	return false;
}
function registreNetejar() {
	$('#registre-filtre').find('input[type=text]').val('');
	$('#registre-filtre select.registre-select').select2('val', '');
	return registreFiltrar();
}
function registreOpcio(nom, valor) {
	$('#registre-filtre input[name=' + nom + ']').val(valor);
	return registreFiltrar();
}
$(document).ready(function() {
	$('#registre-filtre select.registre-select').each(function() {
		$(this).select2({
			width: '100%',
			theme: 'bootstrap',
			placeholder: $(this).data('placeholder'),
			allowClear: true,
			minimumResultsForSearch: 10
		});
	});
	$('#registre-filtre .registre-dia')
		.mask('99/99/9999')
		.datepicker({language: 'ca', autoclose: true, format: 'dd/mm/yyyy', todayHighlight: true});
	$('#registre-filtre .input-group-addon').on('click', function() {
		$(this).prev('input').trigger('focus');
	});
	$('#registre-csv').on('click', function() {
		window.location.href = '<c:url value="/expedient/${expedient.id}/registre"/>/csv?' + $('#registre-filtre').serialize();
		return false;
	});
	$('#contingut-registre .registre-desplegar').on('click', function() {
		var grup = String($(this).data('grup'));
		$('#contingut-registre tr.registre-fill').filter(function() {
			return $(this).attr('data-grup') === grup;
		}).toggle();
		$(this).toggleClass('fa-caret-right fa-caret-down');
	});
	$('#contingut-registre .registre-proces > .panel-body')
		.on('shown.bs.collapse hidden.bs.collapse', function() {
			$(this).prev('.panel-heading').find('.icona-collapse').toggleClass('fa-chevron-down fa-chevron-up');
		});
	$('#contingut-registre a.registre-modal').heliumEvalLink({
		refrescarAlertes: false,
		refrescarPagina: false
	});
	$('#contingut-registre a.registre-veure-canvis').heliumEvalLink({
		refrescarAlertes: false,
		refrescarPagina: false
	});
	registrePassesPrevisualitzacio($('#contingut-registre table.registre-operacions'));
	$('#contingut-registre a.icon').heliumEvalLink({
		refrescarAlertes: true,
		refrescarPagina: true,
		alertesRefreshUrl: "<c:url value="/nodeco/missatges"/>"
	});
});
// ]]>
</script>
