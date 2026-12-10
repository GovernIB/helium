<%@ tag language="java" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Cel·la del plafó gràfic de passes (pestanyes Registre i Estats): una línia vertical que uneix les passes de
	l'expedient, en l'ordre de la taula, i el node de la passa d'aquesta fila (RegistreVista.Passa).
	passa: node de la fila (buit: només la línia, p. ex. les files desplegables).
	posicio: primera (la línia només baixa), darrera (només puja), unica (sense línia) o buit.
	senseLinia: la fila és sota la darrera passa (no hi ha línia).
--%>
<%@ attribute name="passa" required="false" rtexprvalue="true" type="es.caib.helium.back.helper.RegistreVista.Passa"%>
<%@ attribute name="posicio" required="false" rtexprvalue="true"%>
<%@ attribute name="senseLinia" required="false" rtexprvalue="true" type="java.lang.Boolean"%>
<c:set var="classes">registre-passa<c:if test="${not empty posicio}"> passa-posicio-${posicio}</c:if><c:if test="${senseLinia}"> passa-sense-linia</c:if><c:if test="${not empty passa}"> passa-${passa.tipus}<c:if test="${passa.actual}"> passa-actual</c:if><c:if test="${passa.retrocedida}"> passa-retrocedida</c:if><c:if test="${passa.error}"> passa-error</c:if></c:if></c:set>
<c:choose>
	<c:when test="${empty passa}"><td class="${classes}"></td></c:when>
	<c:otherwise>
		<c:set var="etiqueta">
			<c:choose>
				<c:when test="${not empty passa.etiqueta}">${fn:escapeXml(passa.etiqueta)}</c:when>
				<c:when test="${passa.tipus == 'ESTAT'}"><spring:message code="expedient.registre.estada.sense"/></c:when>
				<c:when test="${passa.tipus == 'OPERACIO'}"></c:when>
				<c:otherwise><spring:message code="expedient.registre.passa.${passa.tipus}"/></c:otherwise>
			</c:choose>
		</c:set>
		<c:set var="titol"><spring:message code="expedient.registre.passa.${passa.tipus}"/><c:if test="${not empty passa.etiqueta}">: ${fn:escapeXml(passa.etiqueta)}</c:if><c:if test="${passa.actual}"> (<spring:message code="expedient.registre.passa.actual"/>)</c:if><c:if test="${passa.retrocedida}"> (<spring:message code="expedient.registre.estat.RETROCEDIT"/>)</c:if></c:set>
		<td class="${classes}" data-passa-tipus="${passa.tipus}" data-passa-ops="${passa.ops}" data-passa-obertura="${passa.obertura}">
			<span class="passa-node" title="${titol}"><c:choose><c:when test="${passa.tipus == 'INICI'}"><span class="fa fa-play"></span></c:when><c:when test="${passa.tipus == 'FI'}"><span class="fa fa-stop"></span></c:when><c:when test="${passa.tipus == 'RETROCES'}"><span class="fa fa-undo"></span></c:when></c:choose></span>
			<c:if test="${not empty fn:trim(etiqueta)}"><span class="passa-etiqueta" title="${titol}">${fn:trim(etiqueta)}</span></c:if>
		</td>
	</c:otherwise>
</c:choose>
