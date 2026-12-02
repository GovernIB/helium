<%@ tag language="java" pageEncoding="UTF-8" body-content="empty"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring"%>
<%--
	Desplegable per canviar la vista de les pantalles de disseny (tipus d'expedient i definició de procés) entre menú
	lateral i pestanyes. Desa la mateixa preferència que "Navegació del disseny" d'El meu perfil i recarrega la pàgina
	(js/menu-lateral.js).
--%>
<%@ attribute name="pestanyes" required="true" type="java.lang.Boolean" description="Vista actual: pestanyes (true) o menú lateral (false)"%>
<%@ attribute name="dreta" required="false" type="java.lang.Boolean" description="Desplegable alineat a la dreta"%>
<div class="dropdown vista-disseny">
	<a href="#" class="vista-disseny-boto dropdown-toggle" data-toggle="dropdown" title="<spring:message code="disseny.vista.titol"/>"><span class="fa fa-ellipsis-v"></span></a>
	<ul class="dropdown-menu${dreta ? ' dropdown-menu-right' : ''}" data-url="<c:url value="/perfil/preferencia/dissenyPestanyes"/>">
		<li class="dropdown-header"><spring:message code="disseny.vista.titol"/></li>
		<li><a href="#" data-vista-pestanyes="false"><span class="fa fa-fw${pestanyes ? '' : ' fa-check'}"></span> <spring:message code="perfil.usuari.disseny.menu"/></a></li>
		<li><a href="#" data-vista-pestanyes="true"><span class="fa fa-fw${pestanyes ? ' fa-check' : ''}"></span> <spring:message code="perfil.usuari.disseny.pestanyes"/></a></li>
	</ul>
</div>
