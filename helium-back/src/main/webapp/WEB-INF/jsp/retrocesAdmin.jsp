<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Administració del retrocés i de l'auditoria: darrera purga, volum i configuració efectiva per tipus d'expedient
	(paràmetres de l'aplicació, sobreescrivibles a la pipella del tipus) i purga manual.
--%>
<html>
<head>
	<title><spring:message code="retroces.admin.titol"/></title>
	<meta name="title" content="<spring:message code='retroces.admin.titol'/>"/>
	<meta name="title-icon-class" content="fa fa-history"/>
	<style type="text/css">
		.retroces-admin td.num, .retroces-admin th.num {text-align: right; white-space: nowrap;}
		.retroces-admin .panel {margin-bottom: 15px;}
	</style>
</head>
<body>
	<div class="retroces-admin">
		<div class="panel panel-default">
			<div class="panel-heading"><strong><spring:message code="retroces.admin.purga"/></strong></div>
			<div class="panel-body">
				<dl class="dl-horizontal">
					<dt><spring:message code="retroces.admin.purga.programacio"/></dt>
					<dd><code>${fn:escapeXml(estat.purgaCron)}</code></dd>
					<dt><spring:message code="retroces.admin.purga.darrera"/></dt>
					<dd>
						<c:choose>
							<c:when test="${empty estat.purgaDataInici}"><spring:message code="retroces.admin.purga.mai"/></c:when>
							<c:otherwise>
								<fmt:formatDate value="${estat.purgaDataInici}" pattern="dd/MM/yyyy HH:mm:ss"/>
								<c:choose>
									<c:when test="${empty estat.purgaDataFi}"> <span class="label label-info"><spring:message code="retroces.admin.purga.enCurs"/></span></c:when>
									<c:otherwise> → <fmt:formatDate value="${estat.purgaDataFi}" pattern="dd/MM/yyyy HH:mm:ss"/></c:otherwise>
								</c:choose>
								<small class="text-muted">(${fn:escapeXml(estat.purgaNode)})</small>
							</c:otherwise>
						</c:choose>
					</dd>
					<c:if test="${not empty estat.purgaDataFi}">
						<dt><spring:message code="retroces.admin.purga.resultat"/></dt>
						<dd><spring:message code="retroces.admin.purga.comptadors" arguments="${estat.purgaExpedients},${estat.purgaOperacions},${estat.purgaDocuments},${empty estat.purgaArxivats ? 0 : estat.purgaArxivats}"/></dd>
					</c:if>
					<c:if test="${not empty estat.purgaError}">
						<dt><spring:message code="auditoria.resultat.ERROR"/></dt>
						<dd class="text-danger">${fn:escapeXml(estat.purgaError)}</dd>
					</c:if>
				</dl>
				<form method="post" action="<c:url value="/retroces/purgar"/>" onsubmit="return webutilConfirmarEnviament(event, this, '<spring:message code="retroces.admin.purga.confirmar" javaScriptEscape="true"/>');">
					<button type="submit" class="btn btn-primary"><span class="fa fa-eraser"></span>&nbsp;<spring:message code="retroces.admin.purga.ara"/></button>
				</form>
			</div>
		</div>

		<c:if test="${estat.fitxersActiu or estat.fitxersOperacions > 0}">
		<c:set var="fitxersProblema" value="${estat.fitxersNoTrobats > 0 or (estat.fitxersOperacions > 0 and not estat.emmagatzematgeExtern)}"/>
		<div class="panel ${fitxersProblema ? 'panel-danger' : 'panel-default'}">
			<div class="panel-heading"><strong><spring:message code="retroces.admin.fitxers"/></strong></div>
			<div class="panel-body">
				<dl class="dl-horizontal">
					<c:if test="${not empty estat.emmagatzematgeDescripcio}">
						<dt><spring:message code="retroces.admin.emmagatzematge"/></dt>
						<dd>${fn:escapeXml(estat.emmagatzematgeDescripcio)}</dd>
					</c:if>
					<dt><spring:message code="retroces.admin.fitxers.mode"/></dt>
					<dd><spring:message code="${estat.fitxersActiu ? 'retroces.admin.fitxers.mode.fitxers' : 'retroces.admin.fitxers.mode.bd'}"/></dd>
					<dt><spring:message code="retroces.admin.fitxers.operacions"/></dt>
					<dd><spring:message code="retroces.admin.fitxers.operacions.valor" arguments="${estat.fitxersOperacions},${estat.fitxersBytes},${estat.fitxersReferenciats}"/></dd>
					<c:if test="${estat.fitxersOperacions > 0}">
						<dt><spring:message code="retroces.admin.fitxers.comprovacio"/></dt>
						<dd>
							<c:choose>
								<c:when test="${not estat.emmagatzematgeExtern}"><span class="text-danger"><spring:message code="retroces.admin.fitxers.senseArrel"/></span></c:when>
								<c:otherwise>
									<spring:message code="retroces.admin.fitxers.comprovacio.valor" arguments="${estat.fitxersComprovats},${estat.fitxersReferenciats},${estat.fitxersNoTrobats}"/>
									<c:if test="${estat.fitxersNoTrobats > 0}"> <span class="label label-danger"><spring:message code="retroces.admin.fitxers.noTrobats"/></span></c:if>
								</c:otherwise>
							</c:choose>
						</dd>
					</c:if>
				</dl>
				<c:if test="${not estat.fitxersActiu and estat.fitxersOperacions > 0}">
					<p class="text-muted"><small><spring:message code="retroces.admin.fitxers.mixt"/></small></p>
				</c:if>
			</div>
		</div>
		</c:if>

		<c:if test="${estat.arxiuBlocs > 0 or estat.manifests > 0}">
		<div class="panel ${not empty estat.manifestDarrerError ? 'panel-warning' : 'panel-default'}">
			<div class="panel-heading"><strong><spring:message code="retroces.admin.arxiu"/></strong></div>
			<div class="panel-body">
				<dl class="dl-horizontal">
					<dt><spring:message code="retroces.admin.arxiu.desti"/></dt>
					<dd><spring:message code="${estat.arxiuFitxers ? 'retroces.admin.arxiu.desti.fitxers' : 'retroces.admin.arxiu.desti.bd'}"/><c:if test="${estat.arxiuFitxers and not empty estat.emmagatzematgeDescripcio}"> (${fn:escapeXml(estat.emmagatzematgeDescripcio)})</c:if></dd>
					<dt><spring:message code="retroces.admin.arxiu.blocs"/></dt>
					<dd><spring:message code="retroces.admin.arxiu.blocs.valor" arguments="${estat.arxiuBlocs},${estat.arxiuBlocsBytes},${estat.arxiuSegments},${estat.arxiuBlocsSenseManifest}"/></dd>
					<dt><spring:message code="retroces.admin.arxiu.manifests"/></dt>
					<dd>
						${estat.manifests}
						<c:if test="${not empty estat.manifestDarrerDia}">
							· <spring:message code="retroces.admin.arxiu.manifests.darrer"/> <fmt:formatDate value="${estat.manifestDarrerDia}" pattern="dd/MM/yyyy"/>
						</c:if>
						<c:choose>
							<c:when test="${not estat.manifestSignar}"> <span class="label label-default" title="<spring:message code='retroces.admin.arxiu.senseSignatura.info'/>"><spring:message code="retroces.admin.arxiu.senseSignatura"/></span></c:when>
							<c:when test="${estat.manifestsSenseSignar > 0}"> <span class="label label-warning"><spring:message code="retroces.admin.arxiu.pendentsSignar" arguments="${estat.manifestsSenseSignar}"/></span></c:when>
						</c:choose>
						<form method="post" action="<c:url value="/retroces/verificarManifests"/>" style="display: inline; margin-left: 8px;">
							<button type="submit" class="btn btn-default btn-xs"><span class="fa fa-check-square-o"></span> <spring:message code="retroces.admin.arxiu.verificar"/></button>
						</form>
						<form method="post" action="<c:url value="/retroces/verificarManifests"/>" style="display: inline; margin-left: 4px;">
							<input type="hidden" name="blocs" value="true"/>
							<button type="submit" class="btn btn-default btn-xs" title="<spring:message code='retroces.admin.arxiu.verificarBlocs.info'/>"><span class="fa fa-search"></span> <spring:message code="retroces.admin.arxiu.verificarBlocs"/></button>
						</form>
					</dd>
					<c:if test="${not empty estat.manifestDarrerError}">
						<dt><spring:message code="auditoria.resultat.ERROR"/></dt>
						<dd class="text-danger">${fn:escapeXml(estat.manifestDarrerError)}</dd>
					</c:if>
				</dl>
			</div>
		</div>
		</c:if>

		<div class="panel ${estat.segellCadenesAmbErrors > 0 ? 'panel-danger' : 'panel-default'}">
			<div class="panel-heading"><strong><spring:message code="retroces.admin.integritat"/></strong></div>
			<div class="panel-body">
				<dl class="dl-horizontal">
					<dt><spring:message code="retroces.admin.integritat.algorisme"/></dt>
					<dd>
						<c:choose>
							<c:when test="${estat.segellClau}">HMAC-SHA256</c:when>
							<c:otherwise>SHA-256 <span class="label label-warning" title="<spring:message code='retroces.admin.integritat.senseClau.info'/>"><spring:message code="retroces.admin.integritat.senseClau"/></span></c:otherwise>
						</c:choose>
					</dd>
					<dt><spring:message code="retroces.admin.integritat.cadenes"/></dt>
					<dd>
						<spring:message code="retroces.admin.integritat.cadenes.valor" arguments="${estat.segellCadenes},${estat.segellCadenesPendentsVerificar},${estat.segellCadenesAmbErrors}"/>
						<form method="post" action="<c:url value="/retroces/verificarTotes"/>" style="display: inline; margin-left: 8px;" onsubmit="return webutilConfirmarEnviament(event, this, '<spring:message code="retroces.admin.integritat.verificarTotes.confirmacio" javaScriptEscape="true"/>');">
							<button type="submit" class="btn btn-default btn-xs"><span class="fa fa-check-square-o"></span> <spring:message code="retroces.admin.integritat.verificarTotes"/></button>
						</form>
					</dd>
					<dt><spring:message code="retroces.admin.integritat.pendents"/></dt>
					<dd>${estat.segellFilesPendents}</dd>
					<dt><spring:message code="retroces.admin.integritat.reverificar"/></dt>
					<dd><c:choose><c:when test="${estat.reverificarDies > 0}">${estat.reverificarDies} d</c:when><c:otherwise>—</c:otherwise></c:choose></dd>
					<dt><spring:message code="retroces.admin.purga.darrera"/></dt>
					<dd>
						<c:choose>
							<c:when test="${empty estat.segellDataInici}"><spring:message code="retroces.admin.purga.mai"/></c:when>
							<c:otherwise>
								<fmt:formatDate value="${estat.segellDataInici}" pattern="dd/MM/yyyy HH:mm:ss"/>
								<c:if test="${empty estat.segellDataFi}"> <span class="label label-info"><spring:message code="retroces.admin.purga.enCurs"/></span></c:if>
								<small class="text-muted">(${fn:escapeXml(estat.segellNode)})</small>
								<c:if test="${not empty estat.segellDataFi}">
									· <spring:message code="retroces.admin.integritat.comptadors" arguments="${estat.segellFiles},${estat.segellVerificades},${estat.segellIncidencies}"/>
								</c:if>
							</c:otherwise>
						</c:choose>
					</dd>
					<c:if test="${not empty estat.segellError}">
						<dt><spring:message code="auditoria.resultat.ERROR"/></dt>
						<dd class="text-danger">${fn:escapeXml(estat.segellError)}</dd>
					</c:if>
				</dl>
				<c:if test="${not empty estat.segellErrors}">
					<table class="table table-condensed table-bordered">
						<thead>
							<tr>
								<th><spring:message code="retroces.admin.integritat.cadena"/></th>
								<th><spring:message code="retroces.admin.integritat.verificat"/></th>
								<th><spring:message code="retroces.admin.integritat.errors"/></th>
								<th></th>
							</tr>
						</thead>
						<tbody>
							<c:forEach var="cadena" items="${estat.segellErrors}">
								<tr>
									<td>
										<c:choose>
											<c:when test="${not empty cadena.expedientId}"><a href="<c:url value="/expedient/${cadena.expedientId}"/>?pipellaActiva=registre">${fn:escapeXml(empty cadena.expedientNumero ? cadena.cadena : cadena.expedientNumero)}</a></c:when>
											<c:otherwise><code>${fn:escapeXml(cadena.cadena)}</code></c:otherwise>
										</c:choose>
									</td>
									<td><fmt:formatDate value="${cadena.data}" pattern="dd/MM/yyyy HH:mm:ss"/></td>
									<td class="text-danger"><c:forEach var="error" items="${cadena.errors}">${fn:escapeXml(error)}<br/></c:forEach></td>
									<td>
										<form method="post" action="<c:url value="/retroces/verificar"/>" style="margin: 0;">
											<input type="hidden" name="cadena" value="${fn:escapeXml(cadena.cadena)}"/>
											<button type="submit" class="btn btn-default btn-xs" title="<spring:message code='retroces.admin.integritat.verificar'/>"><span class="fa fa-refresh"></span></button>
										</form>
									</td>
								</tr>
							</c:forEach>
						</tbody>
					</table>
				</c:if>
				<p class="text-muted"><small><spring:message code="retroces.admin.integritat.peu"/></small></p>
			</div>
		</div>

		<table class="table table-striped table-bordered table-condensed">
			<thead>
				<tr>
					<th><spring:message code="auditoria.filtre.tipus"/></th>
					<th><spring:message code="retroces.admin.actiu"/></th>
					<th class="num"><spring:message code="auditoria.resum.operacions"/></th>
					<th class="num"><spring:message code="retroces.admin.mida"/></th>
					<th class="num" title="<spring:message code='retroces.admin.regles.info'/>"><spring:message code="retroces.admin.regles"/></th>
					<th><spring:message code="retroces.admin.arxivat"/></th>
					<th class="num"><spring:message code="retroces.admin.retencio"/></th>
					<th><spring:message code="retroces.admin.consultes"/></th>
					<th></th>
				</tr>
			</thead>
			<tbody>
				<c:forEach var="tipus" items="${estat.tipus}">
					<tr>
						<td>${fn:escapeXml(tipus.codi)} <small class="text-muted">${fn:escapeXml(tipus.nom)}</small></td>
						<td><c:choose><c:when test="${tipus.actiu}"><span class="fa fa-check text-success"></span></c:when><c:otherwise><span class="fa fa-times text-muted"></span></c:otherwise></c:choose></td>
						<td class="num">${tipus.operacions}</td>
						<td class="num"><fmt:formatNumber value="${tipus.bytes / 1024}" maxFractionDigits="0"/> KB</td>
						<td class="num">${tipus.purgaDies} d · ${tipus.purgaDiesFinalitzat} d · ${tipus.purgaMaxOperacions}</td>
						<td>
							<c:choose>
								<c:when test="${tipus.arxivatMode == 'DOCUMENT'}"><spring:message code="retroces.admin.arxivat.document" arguments="${tipus.arxivatDiesFinalitzat}"/></c:when>
								<c:otherwise><spring:message code="retroces.admin.arxivat.no"/></c:otherwise>
							</c:choose>
						</td>
						<td class="num">
							<c:choose><c:when test="${tipus.degradarAnys > 0}">${tipus.degradarAnys}</c:when><c:otherwise>—</c:otherwise></c:choose>
							/
							<c:choose><c:when test="${tipus.purgaAnys > 0}">${tipus.purgaAnys}</c:when><c:otherwise>—</c:otherwise></c:choose>
						</td>
						<td>
							<c:choose>
								<c:when test="${tipus.consultes}"><span class="fa fa-eye text-info"></span> <c:if test="${tipus.consultesPurgaDies > 0}">${tipus.consultesPurgaDies} d</c:if></c:when>
								<c:otherwise><span class="fa fa-times text-muted"></span></c:otherwise>
							</c:choose>
						</td>
						<td>
							<form method="post" action="<c:url value="/retroces/purgar"/>" style="margin: 0;">
								<input type="hidden" name="expedientTipusId" value="${tipus.id}"/>
								<button type="submit" class="btn btn-default btn-xs" title="<spring:message code='retroces.admin.purga.tipus'/>"><span class="fa fa-eraser"></span></button>
							</form>
						</td>
					</tr>
				</c:forEach>
				<c:if test="${empty estat.tipus}">
					<tr><td colspan="9"><spring:message code="retroces.admin.cap"/></td></tr>
				</c:if>
			</tbody>
		</table>
		<p class="text-muted">
			<small><spring:message code="retroces.admin.peu"/></small>
			<a class="btn btn-default btn-xs" data-toggle="modal" data-maximized="true" href="<c:url value="/modal/configuracio/parametres?pestanya=retroces"/>"><span class="fa fa-cog"></span>&nbsp;<spring:message code="decorators.superior.parametres"/></a>
		</p>
	</div>
</body>
</html>
