<%@ tag language="java" pageEncoding="UTF-8" body-content="empty"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Botons dels perfils recomanats (RetrocesPerfilEnumDto). Omplen els camps valors_<NOM> de la pàgina (els que no hi
	són, p. ex. els només globals a la pipella del tipus, s'ignoren); no desen res.
--%>
<%@ attribute name="perfils" required="true" type="java.lang.Object[]"%>
<%@ attribute name="info" required="false" type="java.lang.String" description="Codi del missatge d'ajuda"%>
<div class="well well-sm retroces-perfils">
	<strong><spring:message code="retroces.perfil.titol"/></strong>
	<c:forEach var="perfil" items="${perfils}">
		<c:set var="json" value=""/>
		<c:forEach var="v" items="${perfil.valors}" varStatus="st"><c:set var="json" value='${json}"${v.key.nom}":"${v.value}"${st.last ? "" : ","}'/></c:forEach>
		<button type="button" class="btn btn-default btn-sm retroces-perfil" data-valors='{${json}}'
			title="<spring:message code='retroces.perfil.${perfil.nom}.info'/>"><spring:message code="retroces.perfil.${perfil.nom}"/></button>
	</c:forEach>
	<span class="text-muted retroces-perfils-info"><spring:message code="${empty info ? 'retroces.perfil.info' : info}"/></span>
	<div class="alert alert-info retroces-perfil-aplicat hidden"></div>
</div>
<style>
	.retroces-perfils .btn {margin-left: 6px;}
	.retroces-perfils-info {margin-left: 10px; font-size: 90%;}
	.retroces-perfil-aplicat {margin: 8px 0 0; padding: 6px 10px;}
</style>
<script type="text/javascript">
if (!window.heliumRetrocesPerfils) {
	window.heliumRetrocesPerfils = true;
	$(document).on('click', '.retroces-perfil', function() {
		$.each($(this).data('valors'), function(nom, valor) {
			var $camp = $('#valors_' + nom);
			$camp.val(valor);
			if ($camp.is('select')) {
				$camp.trigger('change');
			}
		});
		var text = '<spring:message code="retroces.perfil.aplicat" javaScriptEscape="true"/>'.replace('{0}', $(this).text());
		$('.retroces-perfil-aplicat').text(text).removeClass('hidden');
	});
}
</script>
