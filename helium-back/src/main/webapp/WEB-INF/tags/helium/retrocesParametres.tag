<%@ tag language="java" pageEncoding="UTF-8" body-content="empty"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Camps d'edició dels paràmetres del retrocés i l'auditoria (RetrocesParametreEnumDto), agrupats per secció. Cada camp
	es diu valors[NOM]; buit vol dir "el valor per defecte" (globals) o "el valor global" (perTipus).
--%>
<%@ attribute name="parametres" required="true" type="java.util.List"%>
<%@ attribute name="valors" required="false" type="java.util.Map"%>
<%@ attribute name="globals" required="false" type="java.util.Map" description="Valors globals desats (només perTipus)"%>
<%@ attribute name="errors" required="false" type="java.util.Map" description="Nom del paràmetre → missatge d'error"%>
<%@ attribute name="perTipus" required="false" type="java.lang.Boolean"%>
<%@ attribute name="defectes" required="false" type="java.util.Map" description="Valors per defecte que no són els de l'enum (els de les propietats del sistema)"%>
<c:set var="seccioActual" value=""/>
<c:forEach var="p" items="${parametres}">
	<c:if test="${p.seccio != seccioActual}">
		<h4 class="retroces-parametres-seccio"><spring:message code="retroces.parametre.seccio.${p.seccio}"/></h4>
		<c:set var="seccioActual" value="${p.seccio}"/>
	</c:if>
	<c:set var="valor" value="${valors[p.nom]}"/>
	<c:set var="error" value="${errors[p.nom]}"/>
	<c:choose>
		<c:when test="${perTipus and not empty globals[p.nom]}"><c:set var="heretat" value="${globals[p.nom]}"/></c:when>
		<c:when test="${not empty defectes[p.nom]}"><c:set var="heretat" value="${defectes[p.nom]}"/></c:when>
		<c:otherwise><c:set var="heretat" value="${p.defecte}"/></c:otherwise>
	</c:choose>
	<%-- Text del valor heretat (global o per defecte) --%>
	<c:choose>
		<c:when test="${p.tipus == 'BOOLEA'}"><c:set var="heretatText"><spring:message code="retroces.parametre.valor.${heretat}"/></c:set></c:when>
		<c:when test="${p.tipus == 'OPCIONS'}"><c:set var="heretatText"><spring:message code="retroces.parametre.${p.nom}.${heretat}"/></c:set></c:when>
		<c:otherwise><c:set var="heretatText" value="${heretat}"/></c:otherwise>
	</c:choose>
	<c:set var="heretatPrefix"><spring:message code="${perTipus ? 'retroces.parametre.heretat.global' : 'retroces.parametre.heretat.defecte'}"/></c:set>
	<div class="form-group${not empty error ? ' has-error' : ''}">
		<label class="control-label col-xs-5" for="valors_${p.nom}">
			<spring:message code="retroces.parametre.${p.nom}"/>
			<c:if test="${not perTipus and not p.perTipus}"><br/><span class="label label-default"><spring:message code="retroces.parametre.nomesGlobal"/></span></c:if>
		</label>
		<div class="col-xs-7">
			<c:choose>
				<c:when test="${p.tipus == 'BOOLEA' or p.tipus == 'OPCIONS'}">
					<select id="valors_${p.nom}" name="valors[${p.nom}]" class="form-control retroces-parametre-select">
						<option value="">${fn:escapeXml(heretatPrefix)}: ${fn:escapeXml(heretatText)}</option>
						<c:choose>
							<c:when test="${p.tipus == 'BOOLEA'}">
								<option value="true"<c:if test="${valor == 'true'}"> selected</c:if>><spring:message code="retroces.parametre.valor.true"/></option>
								<option value="false"<c:if test="${valor == 'false'}"> selected</c:if>><spring:message code="retroces.parametre.valor.false"/></option>
							</c:when>
							<c:otherwise>
								<c:forEach var="opcio" items="${p.opcions}">
									<option value="${opcio}"<c:if test="${valor == opcio}"> selected</c:if>><spring:message code="retroces.parametre.${p.nom}.${opcio}"/></option>
								</c:forEach>
							</c:otherwise>
						</c:choose>
					</select>
				</c:when>
				<c:otherwise>
					<input id="valors_${p.nom}" name="valors[${p.nom}]" class="form-control"
						<c:choose><c:when test="${p.tipus == 'ENTER'}">type="number" min="${p.minim}" step="1"</c:when><c:otherwise>type="text"</c:otherwise></c:choose>
						value="${fn:escapeXml(valor)}" placeholder="${fn:escapeXml(heretatPrefix)}: ${fn:escapeXml(heretatText)}"/>
				</c:otherwise>
			</c:choose>
			<c:if test="${not empty error}"><p class="help-block">${fn:escapeXml(error)}</p></c:if>
			<p class="help-block retroces-parametre-info"><spring:message code="retroces.parametre.${p.nom}.info"/></p>
		</div>
	</div>
</c:forEach>
