<%@ tag language="java" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%@ taglib tagdir="/WEB-INF/tags/helium" prefix="hel"%>
<%--
	Fila d'una operació (o d'una acció niada) a la pestanya Registre.
	nivell: 0 fila principal, 1 i 2 files desplegables (sagnades). grup: files desplegables que s'amaguen juntes.
	desplegar: grup que obre aquesta fila. accions: mostrar l'estat de retrocés i les accions (només operacions arrel).
	proces: títol del subprocés de l'operació (vista única).
	ambPasses: la taula té el plafó gràfic de passes (columna final, tag registrePassa). passa: node d'aquesta fila
	(buit: només la línia). posicio i senseLinia: vegeu registrePassa.
	Les operacions arrel porten data-op-* perquè el navegador previsualitzi al plafó l'efecte de les icones de
	retrocés (data-retroces-mode, data-retroces-op).
--%>
<%@ attribute name="log" required="true" rtexprvalue="true" type="es.caib.helium.commons.dto.ExpedientLogDto"%>
<%@ attribute name="expedient" required="true" rtexprvalue="true" type="java.lang.Object"%>
<%@ attribute name="nivell" required="false" rtexprvalue="true" type="java.lang.Integer"%>
<%@ attribute name="grup" required="false" rtexprvalue="true"%>
<%@ attribute name="desplegar" required="false" rtexprvalue="true"%>
<%@ attribute name="accions" required="false" rtexprvalue="true" type="java.lang.Boolean"%>
<%@ attribute name="proces" required="false" rtexprvalue="true"%>
<%@ attribute name="ambPasses" required="false" rtexprvalue="true" type="java.lang.Boolean"%>
<%@ attribute name="passa" required="false" rtexprvalue="true" type="es.caib.helium.back.helper.RegistreVista.Passa"%>
<%@ attribute name="posicio" required="false" rtexprvalue="true"%>
<%@ attribute name="senseLinia" required="false" rtexprvalue="true" type="java.lang.Boolean"%>
<c:if test="${empty nivell}"><c:set var="nivell" value="${0}"/></c:if>
<tr class="registre-nivell-${nivell}<c:if test="${not empty grup}"> registre-fill</c:if><c:if test="${log.resultatError}"> registre-error</c:if><c:if test="${log.retrocesEstat == 'RETROCEDIT'}"> registre-retrocedit</c:if>"<c:if test="${not empty grup}"> data-grup="${fn:escapeXml(grup)}" style="display: none;"</c:if><c:if test="${accions}"> data-op-id="${log.id}" data-op-data="${log.data.time}" data-op-retroces="${log.retrocesEstat}" data-op-retroces-log="${log.retrocesLogId}"<c:if test="${log.categoria == 'RETROCES'}"> data-op-objectiu="${fn:escapeXml(log.accioParams)}"</c:if></c:if>>
	<td class="registre-data">
		<c:if test="${not empty desplegar}"><span class="fa fa-caret-right registre-desplegar" data-grup="${fn:escapeXml(desplegar)}" title="<spring:message code='expedient.registre.fills'/>"></span></c:if>
		<fmt:formatDate value="${log.data}" pattern="dd/MM/yyyy HH:mm:ss"/>
	</td>
	<td>${fn:escapeXml(log.usuari)}</td>
	<td>
		<hel:accioLog tipus="${log.accioTipus}" perEstats="${expedient.tipus.tipus == 'ESTAT'}"/>
		<c:if test="${not empty proces}"> <span class="label label-primary" title="<spring:message code='expedient.registre.proces'/>">${fn:escapeXml(proces)}</span></c:if>
		<c:if test="${not empty log.descripcio}"><br/><small>${fn:escapeXml(log.descripcio)}</small></c:if>
		<c:if test="${not empty log.tascaInicial}"><br/><small><span class="fa fa-check-square-o"></span> <spring:message code="expedient.registre.tascaInicial"/>: ${fn:escapeXml(log.tascaInicial)}</small></c:if>
		<c:if test="${not empty log.accioParams && log.accioTipus != 'PROCES_SCRIPT_EXECUTAR'}"><br/><small class="text-muted">${fn:escapeXml(log.accioParams)}</small></c:if>
		<c:if test="${log.accioTipus == 'PROCES_SCRIPT_EXECUTAR'}">
			<a class="icon" data-rdt-link-modal="true" href="<c:url value="/modal/expedient/scriptForm/${log.id}"/>"><span class="fa fa-search"></span></a>
		</c:if>
		<c:if test="${log.resultatError}"><br/><span class="label label-danger"><spring:message code="expedient.log.resultat.ERROR"/></span> <small>${fn:escapeXml(log.error)}</small></c:if>
	</td>
	<td><c:if test="${not empty log.categoria}"><spring:message code="expedient.log.categoria.${log.categoria}"/></c:if></td>
	<td><c:if test="${not empty log.origen}"><spring:message code="expedient.log.origen.${log.origen}"/></c:if><c:if test="${not empty log.execucioMassivaId}"> #${log.execucioMassivaId}</c:if></td>
	<td class="registre-canvis">
		<c:if test="${not empty log.resumCanvis}">
			<div class="registre-canvis-contingut">
				<div class="registre-canvis-elements">
					<c:forEach var="element" items="${log.elementsCanvis}">
						<c:set var="titolElement"><c:if test="${not empty element.seccio}"><spring:message code="expedient.registre.canvis.seccio.${element.seccio}"/>: </c:if>${element.codi}<c:if test="${not empty element.valors}"> (${element.valors})</c:if></c:set>
						<span class="registre-canvi registre-canvi-${empty element.seccio ? 'ALTRE' : element.seccio}" title="${fn:escapeXml(titolElement)}">${fn:escapeXml(element.codi)}</span>
					</c:forEach>
				</div>
				<a class="registre-veure-canvis" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/${log.id}/canvis"/>" title="<spring:message code='expedient.registre.canvis.veure'/>"><span class="fa fa-search-plus"></span></a>
			</div>
		</c:if>
	</td>
	<td class="registre-accions">
		<c:if test="${accions}">
			<c:choose>
				<c:when test="${log.retrocesEstat == 'RETROCEDIT'}"><span class="label label-default"><spring:message code="expedient.registre.estat.RETROCEDIT"/></span></c:when>
				<c:when test="${log.retrocesEstat == 'REFET'}"><span class="label label-info"><spring:message code="expedient.registre.estat.REFET"/></span></c:when>
				<c:when test="${log.retrocesEstat == 'PARCIAL'}"><span class="label label-warning"><spring:message code="expedient.registre.estat.PARCIAL"/></span></c:when>
			</c:choose>
			<c:if test="${log.retrocesBloquejant}"><span class="fa fa-lock text-warning" title="<spring:message code='expedient.registre.bloquejant'/>"></span></c:if>
			<c:if test="${expedient.permisLogManage && (log.retrocesEstat == 'DISPONIBLE' || log.retrocesEstat == 'REFET')}">
				<c:choose>
					<c:when test="${log.categoria == 'RETROCES'}">
						<a class="icon" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/${log.id}/retroces"><c:param name="mode" value="REFER"/></c:url>" data-retroces-mode="REFER" data-retroces-op="${log.id}" title="<spring:message code='expedient.registre.accio.refer'/>"><span class="fa fa-repeat"></span></a>
					</c:when>
					<c:when test="${log.retrocesTemporal}">
						<%-- La tramitació d'una tasca només es retrocedeix en mode temporal (torna el procés enrere) --%>
						<a class="icon" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/${log.id}/retroces"><c:param name="mode" value="TEMPORAL"/></c:url>" data-retroces-mode="TEMPORAL" data-retroces-op="${log.id}" title="<spring:message code='expedient.registre.accio.temporal'/>"><span class="fa fa-reply-all"></span></a>
					</c:when>
					<c:otherwise>
						<a class="icon" data-rdt-link-modal="true" data-rdt-link-modal-maximize="true" href="<c:url value="/modal/expedient/${expedient.id}/registre/${log.id}/retroces"><c:param name="mode" value="SELECTIU"/></c:url>" data-retroces-mode="SELECTIU" data-retroces-op="${log.id}" title="<spring:message code='expedient.registre.accio.desfer'/>"><span class="fa fa-undo"></span></a>
					</c:otherwise>
				</c:choose>
			</c:if>
		</c:if>
	</td>
	<c:if test="${ambPasses}"><hel:registrePassa passa="${passa}" posicio="${posicio}" senseLinia="${senseLinia}"/></c:if>
</tr>
