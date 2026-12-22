package es.caib.helium.bpmn.api;

import java.util.Date;
import java.util.List;
import java.util.Map;

import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.bpmn.model.*;

/**
 * Serveis de Helium per als handlers i els scripts (variable {@code heliumApi}). Actua sobre l'expedient i la instància
 * de procés on s'executa el handler o l'script.
 */
public interface HeliumApi {

	/**
	 * Valor d'una dada de l'expedient a la instància de procés actual (amb una tasca, primer la dada del formulari).
	 *
	 * @param codi codi de la dada.
	 * @return el valor, o null si la dada no té valor.
	 */
	public <T> T getVariable(String codi);

	/**
	 * Modifica una dada de l'expedient a la instància de procés actual (amb una tasca, la dada del formulari).
	 *
	 * @param codi codi de la dada.
	 * @param valor valor nou (null l'esborra).
	 */
	public void setVariable(String codi, Object valor);

	/** Valor d'una dada, o {@code defaultValue} si no en té. */
	public <T> T getVariableDefaultValue(String codi, T defaultValue);

	/** Valor d'una dada com a data (accepta un text {@code dd/MM/yyyy}), o {@code defaultValue} si no en té. */
	public Date getVariableDefaultValueAsDate(String codi, Object defaultValue);

	/** Valor d'una dada com a enter, o {@code defaultValue} si no en té. */
	public Integer getVariableDefaultValueAsInteger(String codi, Object defaultValue);

	/** Valor d'una dada com a booleà, o {@code defaultValue} si no en té. */
	public Boolean getVariableDefaultValueAsBoolean(String codi, Object defaultValue);

	/** Informació de l'expedient: número, títol, dates, estat, interessat, georeferència... */
	public ExpedientInfo getExpedientInfo();

	/** Informació del tipus d'expedient. */
	public ExpedientTipusInfo getExpedientTipusInfo();

	/**
	 * Informació d'un document de l'expedient, sense el contingut.
	 *
	 * @param documentCodi codi del document.
	 * @return el document, o null si encara no s'ha adjuntat ni generat.
	 */
	public DocumentInfo getDocumentInfo(String documentCodi);

	/**
	 * Informació d'un document de l'expedient.
	 *
	 * @param documentCodi codi del document.
	 * @param ambCongingut si cal carregar-ne també el contingut ({@code getArxiuContingut()}).
	 * @return el document, o null si encara no s'ha adjuntat ni generat.
	 */
	public DocumentInfo getDocumentInfo(String documentCodi, boolean ambCongingut);

	/**
	 * Crea o substitueix un document de l'expedient amb el contingut indicat.
	 *
	 * @param documentCodi codi del document.
	 * @param arxiuNom nom del fitxer.
	 * @param arxiuContingut contingut del fitxer.
	 * @param dataDocument data del document.
	 * @param ambFirma si el document està signat.
	 * @param firmaSeparada si la signatura és en un fitxer a part ({@code firmaContingut}).
	 * @param firmaContingut contingut de la signatura separada.
	 */
	public DocumentInfo setDocument(
		String documentCodi,
		String arxiuNom,
		byte[] arxiuContingut,
		Date dataDocument,
		boolean ambFirma,
		boolean firmaSeparada,
		byte[] firmaContingut);

	/** Esborra un document de l'expedient. */
	public void deleteDocument(String documentCodi);

	/** Crea una alerta per a un usuari, vinculada a l'expedient. */
	public void alertaCrear(String usuariCodi, String text);

	/**
	 * Desa el CSV i l'URL de verificació d'un document en dues dades de l'expedient.
	 *
	 * @param documentCodi codi del document.
	 * @param varCsv codi de la dada on es desa el CSV (si és buit, no es desa).
	 * @param varUrl codi de la dada on es desa l'URL de verificació (si és buit, no es desa).
	 */
	public void documentConsultar(
		String documentCodi,
		String varCsv,
		String varUrl);

	/**
	 * Adjunta a l'expedient una còpia d'un document com a annex.
	 *
	 * @param documentOrigen codi del document que es copia.
	 * @param titol títol de l'annex.
	 * @param data data de l'annex.
	 * @param concatenarTitol si el títol de l'annex és el del document seguit de {@code titol}.
	 * @param esborrarDocument si després s'esborra el document original.
	 */
	public void documentAdjuntar(
		String documentOrigen,
		String titol,
		Date data,
		boolean concatenarTitol,
		boolean esborrarDocument);

	/** Atura la tramitació de l'expedient amb el motiu indicat (es reprèn amb {@link #expedientReprendre()}). */
	public void expedientAturar(String motiu);

	/** Canvia l'estat de l'expedient (codi d'un estat del tipus d'expedient). */
	public void expedientEstatModificar(String codi);

	/** Modifica el comentari de l'expedient. */
	public void expedientComentariModificar(String comentari);

	/**
	 * Desa dades de l'expedient en dades del procés. Cada paràmetre és el codi de la dada on es desa el valor (si és
	 * buit, no es desa): número de registre, títol, número i data d'inici.
	 */
	public void expedientConsultar(
		String varRegistreNumero,
		String varTitol,
		String varNumero,
		String verDataInici);

	/** Finalitza l'expedient. */
	public void expedientFinalitzar();

	/** Desfà la finalització de l'expedient; si {@code reprendre} és true, també en reprèn la tramitació. */
	public void expedientDesfinalitzar(boolean reprendre);

	/** Modifica el grup de l'expedient. */
	public void expedientGrupModificar(String grup);

	/** Modifica el número de l'expedient. */
	public void expedientNumeroModificar(String numero);

	/** Modifica el responsable de l'expedient (codi d'usuari). */
	public void expedientResponsableModificar(String responsableCodi);

	/** Modifica el títol de l'expedient. */
	public void expedientTitolModificar(String titol);

	/** Igual que la versió amb {@code codiPostal}, sense codi postal. */
	public default void interessatCrear(
		String codi,
		String nom,
		String tipusDocIdent,
		String documentIdent,
		String dir3Codi,
		String llinatge1,
		String llinatge2,
		String tipus,
		String email,
		String telefon,
		Boolean entregaPostal,
		String entregaTipus,
		String linia1,
		String linia2,
		Boolean entregaDeh,
		Boolean entregaDehObligat,
		String direccio,
		String pais,
		String provincia,
		String municipi,
		String canalNotif) {
		interessatCrear(codi, nom, tipusDocIdent, documentIdent, dir3Codi, llinatge1, llinatge2, tipus, email, telefon, entregaPostal, entregaTipus, linia1, linia2, entregaDeh, entregaDehObligat, direccio, pais, provincia, municipi, canalNotif, null);
	}

	/**
	 * Crea un interessat de l'expedient.
	 *
	 * @param codi codi de l'interessat dins l'expedient.
	 * @param tipus tipus d'interessat (persona física, jurídica o administració).
	 * @param canalNotif canal de notificació.
	 */
	public void interessatCrear(
		String codi,
		String nom,
		String tipusDocIdent,
		String documentIdent,
		String dir3Codi,
		String llinatge1,
		String llinatge2,
		String tipus,
		String email,
		String telefon,
		Boolean entregaPostal,
		String entregaTipus,
		String linia1,
		String linia2,
		Boolean entregaDeh,
		Boolean entregaDehObligat,
		String direccio,
		String pais,
		String provincia,
		String municipi,
		String canalNotif,
		String codiPostal);

	/** Igual que la versió amb {@code codiPostal}, sense codi postal. */
	public default void interessatModificar(
		String codi,
		String nom,
		String tipusDocIdent,
		String documentIdent,
		String dir3Codi,
		String llinatge1,
		String llinatge2,
		String tipus,
		String email,
		String telefon,
		Boolean entregaPostal,
		String entregaTipus,
		String linia1,
		String linia2,
		Boolean entregaDeh,
		Boolean entregaDehObligat,
		String direccio,
		String pais,
		String provincia,
		String municipi,
		String canalNotif) {
		interessatModificar(codi, nom, tipusDocIdent, documentIdent, dir3Codi, llinatge1, llinatge2, tipus, email, telefon, entregaPostal, entregaTipus, linia1, linia2, entregaDeh, entregaDehObligat, direccio, pais, provincia, municipi, canalNotif, null);
	}

	/** Modifica l'interessat de l'expedient amb aquest codi. Vegeu {@link #interessatCrear}. */
	public void interessatModificar(
		String codi,
		String nom,
		String tipusDocIdent,
		String documentIdent,
		String dir3Codi,
		String llinatge1,
		String llinatge2,
		String tipus,
		String email,
		String telefon,
		Boolean entregaPostal,
		String entregaTipus,
		String linia1,
		String linia2,
		Boolean entregaDeh,
		Boolean entregaDehObligat,
		String direccio,
		String pais,
		String provincia,
		String municipi,
		String canalNotif,
		String codiPostal);

	/**
	 * Consulta un interessat de l'expedient. Les claus són els noms dels paràmetres de {@link #interessatCrear}
	 * ({@code codi}, {@code nom}, {@code tipusDocIdent}, {@code documentIdent}, {@code entregaPostal}...), amb els valors
	 * en text (enumeracions pel nom, booleans {@code true}/{@code false}); els buits no hi són.
	 *
	 * @return les dades de l'interessat, o null si l'expedient no en té cap amb aquest codi.
	 */
	public java.util.Map<String, String> getInteressat(String codi);

	/** Elimina l'interessat de l'expedient amb aquest codi. Llança HeliumHandlerException si no existeix. */
	public void interessatEliminar(String codi);

	/**
	 * Envia un document al portasignatures. El procés ha d'esperar la resposta en una <i>receive task</i> just després
	 * de la tasca del handler: quan es signa o es rebutja, es reprèn per {@code transicioOK} o {@code transicioKO}.
	 */
	public Integer portasignaturesEnviar(
		String documentCodi,
		String personaCodi,
		List<String> annexCodis,
		List<String> personaCodisPas1,
		Integer minSignatarisPas1,
		List<String> personaCodisPas2,
		Integer minSignatarisPas2,
		List<String> personaCodisPas3,
		Integer minSignatarisPas3,
		String importancia,
		Date dataLimit,
		String transicioOK,
		String transicioKO,
		String portafirmesFluxId);

	/**
	 * Cancel·la una petició enviada al portasignatures amb {@link #portasignaturesEnviar}. Es pot fer servir en el
	 * retrocés d'un handler ({@link es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible}).
	 */
	public void portasignaturesCancelar(Integer documentId);

	/** Envia una notificació (Notib) d'un document de l'expedient. */
	public void notificacioCrear(long expedientId, DadesNotificacio notificacio);

	/**
	 * Envia un correu electrònic.
	 *
	 * @param recipients destinataris.
	 * @param ccRecipients destinataris en còpia (pot ser null).
	 * @param bccRecipients destinataris en còpia oculta (pot ser null).
	 * @param subject assumpte.
	 * @param text cos del missatge.
	 * @param attachments codis dels documents de l'expedient que s'adjunten (pot ser null).
	 */
	public void enviarEmail(
		List<String> recipients,
		List<String> ccRecipients,
		List<String> bccRecipients,
		String subject,
		String text,
		List<String> attachments);

	/** Instància de procés on s'executa el handler o l'script. */
	public WProcessInstance getProcessInstance();

	/** Tasca des de la qual s'executa (p. ex. una acció d'un formulari), o null. */
	public WTaskInstance getTaskInstance();

	/**
	 * Termini iniciat amb aquest codi a la instància de procés indicada (p. ex. la del procés pare).
	 *
	 * @return el termini iniciat, o null si encara no s'ha iniciat.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si no hi ha cap termini amb aquest codi.
	 */
	public TerminiIniciatInfo getTerminiIniciatAmbProcessInstanceITerminiCodi(String processInstanceId, String codi);

	/*
	 * Terminis. Els terminis es defineixen al tipus d'expedient (o a la definició de procés, si el tipus no té
	 * informació pròpia) i s'inicien a la instància de procés on s'executa el handler. Si el codi no correspon a cap
	 * termini, es llança HeliumHandlerException. Si la data és null, s'agafa la data actual.
	 */

	/**
	 * Termini iniciat amb aquest codi a la instància de procés del handler.
	 *
	 * @return el termini iniciat, o null si encara no s'ha iniciat.
	 */
	public TerminiIniciatInfo getTerminiIniciat(String terminiCodi);

	/** Definició del termini amb aquest codi (durada, laborable...). */
	public TerminiInfo getTermini(String terminiCodi);

	/**
	 * Inicia el termini amb la durada configurada (o la del termini iniciat, si ja s'havia iniciat abans). Si ja
	 * estava iniciat, es torna a iniciar.
	 *
	 * @param data data d'inici, o de fi si {@code esDataFi} és true (la d'inici es calcula a partir de la de fi).
	 */
	public void terminiIniciar(String terminiCodi, Date data, boolean esDataFi);

	/** Inicia el termini amb la durada indicada. Vegeu {@link #terminiIniciar(String, Date, boolean)}. */
	public void terminiIniciar(String terminiCodi, Date data, int anys, int mesos, int dies, boolean esDataFi);

	/** Pausa el termini iniciat. Llança HeliumHandlerException si el termini no s'ha iniciat. */
	public void terminiPausar(String terminiCodi, Date data);

	/** Continua el termini pausat. Llança HeliumHandlerException si el termini no s'ha iniciat o no està pausat. */
	public void terminiContinuar(String terminiCodi, Date data);

	/** Cancel·la el termini iniciat. Llança HeliumHandlerException si el termini no s'ha iniciat. */
	public void terminiCancelar(String terminiCodi, Date data);

	/**
	 * Calcula la data de fi d'un termini que comença a {@code inici}, tenint en compte els festius del tipus
	 * d'expedient si és laborable.
	 */
	public Date terminiCalcularDataFi(Date inici, int anys, int mesos, int dies, boolean laborable);

	/**
	 * Calcula la data d'inici d'un termini que acaba a {@code fi}, tenint en compte els festius del tipus
	 * d'expedient si és laborable.
	 */
	public Date terminiCalcularDataInici(Date fi, int anys, int mesos, int dies, boolean laborable);

	/** Modifica la georeferència de l'expedient. */
	public void expedientGeorefModificar(Double posx, Double posy, String referencia);

	/** Reprèn l'expedient aturat. */
	public void expedientReprendre();

	/**
	 * Elimina la informació de retrocés de l'expedient: ja no es podran retrocedir les operacions fetes fins ara.
	 * L'auditoria es conserva.
	 */
	public void expedientBuidarLogs();

	/**
	 * Marca un punt de retrocés amb nom ("abans d'enviar a signar") amb l'estat de l'expedient just abans de
	 * l'operació en curs. Des de la pestanya Registre s'hi pot tornar (retrocés temporal) o comparar-ne l'estat amb
	 * un altre moment. No fa res si el tipus d'expedient no desa auditoria.
	 *
	 * @param nom nom del punt (màxim 255 caràcters)
	 */
	public void expedientPuntRetroces(String nom);

	/** Modifica el títol de la instància de procés on s'executa el handler (p. ex. d'un subprocés). */
	public void procesTitolModificar(String titol);

	/**
	 * Fa que el procés pare tingui el document de la instància de procés actual (el mateix document, no una
	 * còpia). Si el document no existeix no fa res.
	 */
	public void documentEscriureProcesPare(String documentCodi);

	/** Fa que la instància de procés actual tingui el document del procés pare (el mateix document). */
	public void documentLlegirProcesPare(String documentCodi);

	/**
	 * Copia un document de l'expedient actual a un altre expedient del mateix entorn.
	 *
	 * @param documentCodi codi del document a copiar.
	 * @param expedientTipusCodi tipus de l'expedient destí.
	 * @param expedientNumero número de l'expedient destí.
	 * @param documentDestiCodi codi del document a l'expedient destí (si és null, el mateix codi).
	 */
	public void documentCopiarAExpedient(
			String documentCodi,
			String expedientTipusCodi,
			String expedientNumero,
			String documentDestiCodi);

	/**
	 * Copia un document d'un altre expedient del mateix entorn a l'expedient actual.
	 *
	 * @param expedientTipusCodi tipus de l'expedient origen.
	 * @param expedientNumero número de l'expedient origen.
	 * @param documentOrigenCodi codi del document a l'expedient origen (si és null, el mateix codi).
	 * @param documentCodi codi del document a l'expedient actual.
	 */
	public void documentCopiarDesDExpedient(
			String expedientTipusCodi,
			String expedientNumero,
			String documentOrigenCodi,
			String documentCodi);

	/** Genera el document a partir de la seva plantilla i el desa a la instància de procés actual. */
	public DocumentInfo documentGenerar(String documentCodi, Date data);

	/** Registra la sortida d'un document de l'expedient (RegWeb3) i desa les dades de registre al document. */
	public RespostaRegistre registreSortida(DadesRegistreSortida dades);

	/**
	 * Consulta PINBAL i desa el justificant al document indicat. Si la consulta és asíncrona, el procés ha d'esperar
	 * la resposta en una <i>receive task</i> just després de la tasca del handler: quan arriba, es reprèn per
	 * {@code transicioOK}.
	 */
	public void consultaPinbal(ConsultaPinbal consulta);

	/*
	 * Enumeracions. L'enumeració es cerca primer al tipus d'expedient i, si no hi és, entre les globals de l'entorn
	 * (com a Helium 3). Si no existeix, es llança HeliumHandlerException.
	 */

	/** Valors de l'enumeració, en l'ordre definit: el codi és el codi del valor i el valor, el seu nom. */
	public List<ParellaCodiValor> consultaEnumeracio(String codiEnumeracio);

	/** Nom del valor amb aquest codi de l'enumeració, o null si l'enumeració no el té. */
	public String enumeracioGetValor(String codiEnumeracio, String codi);

	/**
	 * Canvia el nom del valor amb aquest codi de l'enumeració. Llança HeliumHandlerException si l'enumeració no té cap
	 * valor amb aquest codi.
	 */
	public void enumeracioSetValor(String codiEnumeracio, String codi, String valor);

	/*
	 * Dominis. El domini es cerca primer al tipus d'expedient (amb herència) i, si no hi és, entre els globals de
	 * l'entorn (com a Helium 3). Si no existeix, es llança HeliumHandlerException.
	 */

	/**
	 * Consulta un domini i en retorna les files.
	 *
	 * @param codiDomini codi del domini.
	 * @param id identificador de la consulta dins el domini (p. ex. el de la consulta SQL o del servei web).
	 * @param parametres paràmetres de la consulta (pot ser null).
	 */
	public List<FilaResultat> consultaDomini(String codiDomini, String id, Map<String, Object> parametres);

	/**
	 * Consulta el domini intern de Helium (p. ex. {@code PERSONA_AMB_CODI}, {@code PERSONES_AMB_AREA},
	 * {@code UNITAT_PER_CODI}) i en retorna les files.
	 */
	public List<FilaResultat> consultaDominiIntern(String id, Map<String, Object> parametres);

	/**
	 * Desa una dada que el handler necessitarà per desfer els seus efectes externs si es retrocedeix l'expedient
	 * (vegeu {@link es.caib.helium.bpmn.handler.HeliumBpmnHandlerRetrocedible}). Només té efecte dins l'execució
	 * d'un handler o d'un script d'una acció.
	 */
	public void setDadaRetroces(String clau, String valor);

}
