<%@ tag language="java" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Nom de l'acció d'una fila d'auditoria (expedient.log.accio.<tipus>). En els expedients per estats totes les dades
	són de l'expedient (no hi ha procés ni tasques): si hi ha el text expedient.log.accio.estats.<tipus> s'usa aquest
	("Modificar variable" en lloc de "Modificar variable del procés").
--%>
<%@ attribute name="tipus" required="true" rtexprvalue="true"%>
<%@ attribute name="perEstats" required="false" rtexprvalue="true" type="java.lang.Boolean"%>
<c:set var="textAccio"><spring:message code="expedient.log.accio.${tipus}" text="${tipus}"/></c:set>
<c:if test="${perEstats}"><c:set var="textAccio"><spring:message code="expedient.log.accio.estats.${tipus}" text="${textAccio}"/></c:set></c:if>
${textAccio}
