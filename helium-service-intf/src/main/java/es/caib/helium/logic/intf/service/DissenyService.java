/**
 *
 */
package es.caib.helium.logic.intf.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import es.caib.helium.commons.domini.FilaResultat;
import es.caib.helium.commons.domini.ParellaCodiValor;
import es.caib.helium.commons.dto.AreaDto;
import es.caib.helium.commons.dto.CampDto;
import es.caib.helium.commons.dto.ConsultaCampDto;
import es.caib.helium.commons.dto.ConsultaDto;
import es.caib.helium.commons.dto.DefinicioProcesDto;
import es.caib.helium.commons.dto.DefinicioProcesExpedientDto;
import es.caib.helium.commons.dto.DefinicioProcesVersioDto;
import es.caib.helium.commons.dto.DocumentDto;
import es.caib.helium.commons.dto.DominiDto;
import es.caib.helium.commons.dto.EntornDto;
import es.caib.helium.commons.dto.ExpedientDocumentPinbalDto;
import es.caib.helium.commons.dto.ExpedientDto;
import es.caib.helium.commons.dto.ExpedientTipusDto;
import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.ParellaCodiValorDto;
import es.caib.helium.commons.dto.handlers.HandlerDto;
import es.caib.helium.commons.exception.NoTrobatException;
import es.caib.helium.commons.exception.PermisDenegatException;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacio;
import org.springframework.security.acls.model.NotFoundException;


/**
 * Servei que proporciona la funcionalitat de disseny d'expedients.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface DissenyService {

	/**
	 * Retorna els tipus d'expedient per als quals l'usuari actual
	 * te permisos de lectura.
	 *
	 * @param entornId
	 * @return
	 * @throws EntornNotFoundException
	 */
	public List<ExpedientTipusDto> findExpedientTipusAmbPermisReadUsuariActual(
			Long entornId) throws NoTrobatException;

	/**
	 * Retorna els tipus d'expedient per als quals l'usuari actual
	 * te permisos de disseny.
	 *
	 * @param entornId
	 * @return
	 * @throws EntornNotFoundException
	 */
	public List<ExpedientTipusDto> findExpedientTipusAmbPermisDissenyUsuariActual(
			Long entornId) throws NoTrobatException;

	/**
	 * Retorna els tipus d'expedient per als quals l'usuari actual
	 * te permisos de gestió.
	 *
	 * @param entornId
	 * @return
	 * @throws EntornNotFoundException
	 */
	public List<ExpedientTipusDto> findExpedientTipusAmbPermisGestioUsuariActual(
			Long entornId) throws NoTrobatException;

	/**
	 * Retorna els tipus d'expedient per als quals l'usuari actual
	 * te permisos de creació.
	 *
	 * @param entornId
	 * @return
	 * @throws EntornNotFoundException
	 */
	public List<ExpedientTipusDto> findExpedientTipusAmbPermisCrearUsuariActual(
			Long entornId) throws NoTrobatException;

	/**
	 * Retorna un tipus d'expedient comprovant el permís read per a
	 * l'usuari actual.
	 *
	 * @param entornId
	 *            L'atribut id del entorn.
	 * @param expedientTipusId
	 *            L'atribut id del tipus d'expedient.
	 * @return
	 *            El tipus d'expedient.
	 * @throws NotFoundException
	 *             Si algun dels ids especificats no s'ha trobat.
	 * @throws NotAllowedException
	 *             Si no es tenen els permisos adequats.
	 */
	public ExpedientTipusDto findExpedientTipusAmbPermisReadUsuariActual(
			Long entornId,
			Long expedientTipusId) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retorna les definicions de procés no utilitzades amb paginació
	 *
	 * @param entornId
	 *            Atribut id de l'entorn.
	 * @param expedientTipusId
	 *            Atribut id del tipus d'expedient.
	 * @return les definiciones de procés no utilitzades per aquell
	 * 			tipus d'expedient
	 * @throws NoTrobatException
	 *             Si no s'ha trobat el registre amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos necessaris.
	 */
	public PaginaDto<DefinicioProcesDto> findDefinicionsProcesNoUtilitzadesExpedientTipus(
			Long entornId,
			Long expedientTipusId,
			String filtre,
			PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retorna els ids de totes les definicions de procés no utilitzades per
	 * a un tipus d'expedient.
	 *
	 * @param entornId
	 *            Atribut id de l'entorn.
	 * @param expedientTipusId
	 *            Atribut id del tipus d'expedient.
	 * @return ids de les definiciones de procés no utilitzades per aquell
	 * 			tipus d'expedient
	 * @throws NoTrobatException
	 *             Si no s'ha trobat el registre amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos necessaris.
	 */
	public List<Long> findIdsDefinicionsProcesNoUtilitzadesExpedientTipus(
			Long entornId,
			Long expedientTipusId) throws NoTrobatException, PermisDenegatException;


	/**
	 * Retorna les consultes d'un tipus d'expedient per les quals l'usuari actual
	 * te permisos de lectura.
	 *
	 * @param entornId
	 * @param expedientTipusId
	 * @return
	 * @throws EntornNotFoundException
	 */
	public List<ConsultaDto> findConsultesActivesAmbEntornIExpedientTipusOrdenat(
			Long entornId,
			Long expedientTipusId) throws NoTrobatException;

	public byte[] getDeploymentResource(Long id, String recursForm) throws NoTrobatException, IOException;

	public ExpedientTipusDto getExpedientTipusById(Long id) throws NoTrobatException;

	public DefinicioProcesDto getById(Long id);

	/** Troba la darrera versió de la definició de procés inicial tenint en compte l'herència. */
	public DefinicioProcesDto findDarreraDefinicioProcesForExpedientTipus(Long expedientTipusId) throws NoTrobatException;

	public List<DefinicioProcesDto> findByEntornAndExpedientTipusOpcional(Long entornId, Long expedientTipusId);

	/** Troba la darrera versió de la definició de procés amb expedient tipus id i codi de la definició de procés tenint en compte l'herència. */
	public DefinicioProcesDto findDarreraVersioForExpedientTipusIDefProcCodi(Long expedientTipusId, String defProcCodi) throws NoTrobatException;

	public List<ExpedientTipusDto> findExpedientTipusAmbEntorn(EntornDto entorn) throws NoTrobatException;

	/**
	 * Consulta les tasques disponibles per entorn i expedient tipus per emplenar
	 * el camp de selecció del filtre de tasques.
	 *
	 * @param entornId
	 *            L'atribut id del entorn.
	 * @param expedientTipusId
	 *            L'atribut id del tipus d'expedient.
	 * @return La llista de tasques
	 */
	public List<ParellaCodiValorDto> findTasquesAmbEntornIExpedientTipusPerSeleccio(
			Long entornId,
			Long expedientTipusId);

	public ConsultaDto findConsulteById(Long id) throws NoTrobatException;

	/** Retorna la llista de camps definits al tius d'expedient si està informat i està cofigurat amb informació pròpia o
	 * la llista de camps de la definició de procés si està informat. El resultat està ordentat per codi.
	 * @param expedientTipusId
	 * @param definicioProcesId
	 * @return
	 */
	public List<CampDto> findCampsOrdenatsPerCodi(
			Long expedientTipusId,
			Long definicioProcesId,
			boolean herencia);

	/** Retorna la llista de documents definits al tius d'expedient si està informat i està cofigurat amb informació pròpia o
	 * la llista de documents de la definició de procés si està informat. El resultat està ordentat per codi.
	 * @param expedientTipusId
	 * @param definicioProcesId
	 * @return
	 */
	public List<DocumentDto> findDocumentsOrdenatsPerCodi(
			Long expedientTipusId,
			Long definicioProcesId,
			boolean herencia);

	/** Retorna la informació de disseny d'una definició de procés donat l'identificador de l'entorn i l'id de
	 * la definició de procés. */
	public DefinicioProcesExpedientDto getDefinicioProcesByEntorIdAndProcesId(Long entornId, Long procesId);

 	public DefinicioProcesExpedientDto getDefinicioProcesByTipusExpedientById(Long expedientTipusId);

	public List<DefinicioProcesExpedientDto> getSubprocessosByProces(Long expedientTipusId, String bpmId) throws NoTrobatException;

	public AreaDto findAreaById(Long areaId) throws NoTrobatException;

	public DefinicioProcesVersioDto getByVersionsInstanciaProcesById(String processInstanceId) throws NoTrobatException;

	public List<FilaResultat> consultaDominiIntern(String id, List<ParellaCodiValor> parametres) throws Exception;

	public List<FilaResultat> consultaDomini(Long id, String codiDomini, Map<String, Object> parametres);

	public DocumentDto documentFindOne(Long documentId) throws NoTrobatException;

	public List<DocumentDto> documentFindAmbDefinicioProces(Long definicioProcesId) throws NoTrobatException;

	/** Retorna la llista de recursos per a una definició de procés específica. */
	public Set<String> getRecursosNom(Long definicioProcesId);

	/** Retorna els noms dels recursos emmagatzemats a la taula de recursos per a una definició
	 * de procés específica. Són els únics que es poden esborrar; la resta pertanyen al
	 * desplegament del motor de workflow.
	 */
	public Set<String> getRecursosPropisNom(Long definicioProcesId);

	/** Esborra un recurs emmagatzemat a la taula de recursos per a una definició de procés.
	 * @param definicioProcesId Id de la definició de procés.
	 * @param nom Nom del recurs.
	 * @throws NoTrobatException Si no s'ha trobat el recurs per a la definició de procés.
	 */
	public void recursDelete(Long definicioProcesId, String nom) throws NoTrobatException;

	/**
	 *  Métode per rebre un arxiu .jar/.zip o .class i desplegar els recursos a la taula de
	 * recursos per a una definició de procés.
	 *
	 * @param definicioProcesId Id de la definició de procés.
	 * @param nomArxiu Nom per comprovar que acabi amb jar, zip o class.
	 * @param contingut Contingut del fitxer amb els recursos a desplegar.
	 * @return Retorna la llista de noms de recursos desplegats o actualitzats.
	 * @throws NoTrobatException Si no s'ha trobat la definició de procés.
	 */
	public List<String> recursDesplegar(
			Long definicioProcesId,
			String nomArxiu,
			byte[] contingut) throws NoTrobatException;

	/** Retorna el contingut d'un recurs de la definició de procés. */
	public byte[] getRecursContingut(
			Long definicioProcesId,
			String nom) throws IOException;

	/** Retorna el contingut del .par de la definició de procés. */
	public byte[] getParContingut(Long definicioProcesId);

	/**
	 * Retorna els exepdients relacionats amb la definició de procés no utilitzada
	 *
	 * @param entornId
	 *            Atribut id de l'entorn.
	 * @param expedientTipusId
	 *            Atribut id del tipus d'expedient.
	 * @param bpmId
	 *            Atribut bpmId de la definició de procés.
	 * @return expedients relacionats amb la definició de procés no utilitzada
	 * @throws NoTrobatException
	 *             Si no s'ha trobat el registre amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos necessaris.
	 */
	public PaginaDto<ExpedientDto> findExpedientsAfectatsPerDefinicionsProcesNoUtilitzada(
			Long entornId,
			Long expedientTipusId,
			Long bpmId,
			PaginacioParamsDto paginacioParams) throws NoTrobatException, PermisDenegatException;

	/**
	 * Retorna les ids dels exepdients relacionats amb la definició de procés no utilitzada
	 *
	 * @param entornId
	 *            Atribut id de l'entorn.
	 * @param expedientTipusId
	 *            Atribut id del tipus d'expedient.
	 * @param bpmId
	 *            Atribut bpmId de la definició de procés.
	 * @return ids dels expedients relacionats amb la definició de procés no utilitzada
	 * @throws NoTrobatException
	 *             Si no s'ha trobat el registre amb l'id especificat.
	 * @throws PermisDenegatException
	 *             Si no es tenen els permisos necessaris.
	 */
	public List<Long> findIdsExpedientsAfectatsPerDefinicionsProcesNoUtilitzada(
			Long entornId,
			Long expedientTipusId,
			Long bpmId) throws NoTrobatException, PermisDenegatException;

	/** Cerca el domini global dins l'entorn. Retorna null si no hi és. */
	public DominiDto dominiFindAmbCodi(
			Long entornId,
			String codiDomini);

	/** Mètode per rebre un arxiu .par i actualitzar els handlers de la darrera versió d'una definició
	 * de procés existent a l'entorn amb la informació dels handlers continguda a l'arxiu .par.
	 * @param entornId
	 * @param nomArxiu Nom per comprovar que acabi amb ar.
	 * @param contingut Contingut del fitxe d'exportació bpm que conté entre altra informació els handlers
	 * per actualitzar.
	 * @return La definició de procés actualitzada si tot ha anat bé.
	 */
	public DefinicioProcesDto updateHandlers(
			Long entornId,
			Long expedientTipusId,
			Long processDefinitionId,
			String nomArxiu,
			byte[] contingut);

	/** Mètode per propagar els handlers d'una definició de procés origen a una definició de procés destí.
	 * S'utilitza per propagar els handlers de la darrera versió a les versions anteriors.
	 *
	 * @param idDefinicioProcesOrignen
	 * @param idsDefinicioProcesDesti
	 */
	public void propagarHandlers(
			Long idDefinicioProcesOrignen,
			List<Long> idsDefinicioProcesDesti);

	/**
	 *  Métode per rebre un arxiu .jar i actualitzar els handlers del tipus d'expedient per estats
	 *
	 * @param expedientTipusId
	 * @param nomArxiu Nom per comprovar que acabi amb jar.
	 * @param contingut Contingut del fitxer jar que conté els handlers a desplegar.
	 * @return Retorna la llista de noms de handlers desplegats o actualitzats.
	 */
	public List<String> updateHandlersAccions(
			Long expedientTipusId,
			String nomArxiu,
			byte[] contingut);

	/** Obté el contingut d'una exportació donat el nom del fitxer amb la extensió i el contingut del mateix.
	 *
	 * @param fitxer Nom del fitxer. Si acaba amb .*ar o .xml és una exportació BPM i si acaba en .exp és una
	 * exportació d'Helium.
	 * @param contingut
	 * Contingut del fitxer exportat.
	 * @return Retorna un objecte de la classe {@link DefinicioProcesExportacio} que s'utilitzarà per a la importació
	 * o actualització d'una definició de procés.
	 */
	public DefinicioProcesExportacio getDefinicioProcesExportacioFromContingut(
			String fitxer,
			byte[] contingut);

	/** Retorna el nom de les accions BPM de la definició de procés ordenades alfabèticament.
	 * Serveix per tenir una lllista dels noms dels seus handlers.
	 */
	public List<String> findAccionsBpmOrdenades(Long definicioProcesId);

	/**
	 * Retorna la llista de noms de recursos de la definició de process que son classes i handlers.
	 *
	 * @param definicioProcesId L'id de la definició de process.
	 * @return la llista de noms de classe dels handlers.
	 */
	public List<String> findNomHandlersBpmOrdenats(Long definicioProcesId);

	/**
	 * Retorna la llista de recursos de la definició de process que son classes i handlers.
	 *
	 * @param definicioProcesId L'id de la definició de process.
	 * @return la llista de handlers.
	 */
	public List<HandlerDto> findHandlersBpmOrdenats(Long definicioProcesId);

	public List<ParellaCodiValorDto> findHandlerParams(Long definicioProcesId, String handler);

	/**
	 * Retorna la llista de noms de recursos del tipus d'expedient que son classes i handlers.
	 *
	 * @param expedientTipusId L'id del tipus d'expedient.
	 * @return la llista de noms de classe dels handlers.
	 */
	public List<String> findNomHandlersRecursos(Long expedientTipusId);

	/**
	 * Retorna la llista de recursos del tipus d'expedient que son classes i handlers.
	 *
	 * @param expedientTipusId L'id del tipus d'expedient.
	 * @return la llista de handlers.
	 */
	public List<HandlerDto> findHandlersRecursos(Long expedientTipusId);

	/**
	 * Retorna la llista de paràmetres d'un recurs que és un handler.
	 *
	 * @param expedientTipusId L'id del tipus d'expedient.
	 * @param nomClasse El nom de la classe del recurs.
	 * @return la llista de paràmetres.
	 */
	public List<ParellaCodiValorDto> findHandlerRecursParams(Long expedientTipusId, String nomClasse);

	public ConsultaDto getConsultaById(Long id);

	public List<ConsultaCampDto> findCampsInformePerCampsConsulta(
			ConsultaDto consulta,
			boolean filtrarValorsPredefinits);

	public List<DocumentDto> findDocumentsAmbDefinicioProcesOrdenatsPerCodi(Long definicioProcesId) throws NoTrobatException;

	/** Retorna una llista amb tots els handlers predefinits a partir del document JSON handlersPredefinits.json. */
	public List<HandlerDto> getHandlersPredefinits();

	public ExpedientDocumentPinbalDto findDocumentPinbalByExpedient(Long expedientId, Long documentId);

	public List<ExpedientTipusDto> findExpedientTipusBySistraTramitCodi(String sistraTramitCodi);

	/**
	 * Comprova un script Groovy sense executar-lo (editor d'scripts): sintaxi, variables no definides i mètodes
	 * inexistents.
	 *
	 * @param variables variables que rep l'script (nom → nom complet de la classe).
	 * @return els errors; buida si és correcte.
	 */
	public List<es.caib.helium.commons.dto.ScriptErrorDto> validarScript(String script, java.util.Map<String, String> variables);

}
