package es.caib.helium.bpmn.api;

import java.util.Date;
import java.util.List;
import java.util.Map;

import es.caib.helium.bpmn.engine.WProcessInstance;
import es.caib.helium.bpmn.engine.WTaskInstance;
import es.caib.helium.bpmn.model.*;

/**
 * Serveis de Helium que pot fer servir un handler (i els scripts, on està disponible com a {@code heliumApi}).
 *
 * <p>Helium passa una instància a {@link es.caib.helium.bpmn.handler.HeliumBpmnHandler#execute(HeliumApi)} lligada a l'expedient i a la instància
 * de procés on s'executa el handler (la del subprocés, si s'executa dins un subprocés). En un expedient per estats,
 * les accions s'executen sense instància de procés: llavors les dades són les de l'expedient i els documents són els
 * de la instància de procés de l'expedient.</p>
 *
 * <p>A diferència de Helium 3 (jBPM 3), les dades de l'expedient no són variables del motor: es desen a Helium per
 * instància de procés, i és aquí on les llegeixen i les escriuen {@link #getVariable(String)} i
 * {@link #setVariable(String, Object)}. Les expressions del BPMN ({@code ${codi}}) també les resolen.</p>
 *
 * <p>Els errors que s'han de mostrar al dissenyador o a l'usuari es llancen com a
 * {@link es.caib.helium.bpmn.exception.HeliumHandlerException}. Tot el que fa un handler forma part de la transacció de
 * l'operació que l'executa: si falla, es desfà tot.</p>
 */
public interface HeliumApi {

	/*
	 * Dades de l'expedient
	 */

	/**
	 * Valor d'una dada de l'expedient a la instància de procés del handler (o de l'expedient, si és per estats).
	 *
	 * <p>Si s'executa des del botó d'una variable de tipus acció d'un formulari de tasca, primer es llegeix la dada
	 * del formulari de la tasca.</p>
	 *
	 * <p>Equival a {@code getVariable} / {@code getVariableInstanciaProces} de Helium 3.</p>
	 *
	 * @param codi codi de la dada (variable del tipus d'expedient o de la definició de procés).
	 * @return el valor, del tipus amb què es va desar (text, data, número, booleà...), o null si la dada
	 *         no té valor o no existeix. La conversió a {@code T} no es comprova: un tipus equivocat dona
	 *         {@link ClassCastException} a qui crida.
	 */
	public <T> T getVariable(String codi);

	/**
	 * Desa el valor d'una dada de l'expedient a la instància de procés del handler (o de l'expedient, si és per
	 * estats). Si no existia, es crea. Queda registrat a l'auditoria i, si el tipus té retroacció, es pot desfer.
	 *
	 * <p>Si s'executa des del botó d'una variable de tipus acció d'un formulari de tasca, es desa al formulari de la
	 * tasca (passa al procés en completar-la).</p>
	 *
	 * <p>Equival a {@code setVariable} / {@code setVariableInstanciaProces} de Helium 3.</p>
	 *
	 * @param codi codi de la dada.
	 * @param valor nou valor; null n'esborra el valor.
	 */
	public void setVariable(String codi, Object valor);

	/**
	 * Com {@link #getVariable(String)}, però retorna {@code defaultValue} si la dada no té valor o si {@code codi}
	 * és null.
	 */
	public <T> T getVariableDefaultValue(String codi, T defaultValue);

	/**
	 * Valor d'una dada com a data. Si el valor (o el per defecte) no és un {@link Date}, s'interpreta el text amb el
	 * format {@code dd/MM/yyyy}.
	 *
	 * @param codi codi de la dada (pot ser null: llavors s'usa el valor per defecte).
	 * @param defaultValue valor si la dada no en té: un {@link Date} o un text {@code dd/MM/yyyy}.
	 * @return la data, o null si no hi ha ni valor ni valor per defecte.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si el text no és una data vàlida.
	 */
	public Date getVariableDefaultValueAsDate(String codi, Object defaultValue);

	/**
	 * Valor d'una dada com a enter. Si el valor (o el per defecte) no és un {@link Integer}, se n'interpreta el text.
	 *
	 * @param codi codi de la dada (pot ser null: llavors s'usa el valor per defecte).
	 * @param defaultValue valor per defecte: un {@link Integer} o un text numèric.
	 * @return l'enter, o null si no hi ha ni valor ni valor per defecte.
	 * @throws NumberFormatException si el text no és un enter.
	 */
	public Integer getVariableDefaultValueAsInteger(String codi, Object defaultValue);

	/**
	 * Valor d'una dada com a booleà. Si el valor (o el per defecte) no és un {@link Boolean}, s'interpreta el text
	 * ({@code "true"}, sense distingir majúscules, és cert; qualsevol altre text és fals).
	 *
	 * @param codi codi de la dada (pot ser null: llavors s'usa el valor per defecte).
	 * @param defaultValue valor si la dada no en té.
	 * @return el booleà, o null si no hi ha ni valor ni valor per defecte.
	 */
	public Boolean getVariableDefaultValueAsBoolean(String codi, Object defaultValue);

	/*
	 * Expedient i tipus d'expedient
	 */

	/**
	 * Informació de l'expedient on s'executa el handler: identificadors, número, títol, dates, estat, responsable,
	 * iniciador, interessat, georeferència, metadades NTI, Arxiu... És una còpia: modificar-la no canvia l'expedient.
	 *
	 * <p>Equival a {@code getExpedient} de Helium 3.</p>
	 */
	public ExpedientInfo getExpedientInfo();

	/**
	 * Informació del tipus de l'expedient: codi, nom, numeració, herència, retroacció i configuració de
	 * notificacions. És una còpia.
	 */
	public ExpedientTipusInfo getExpedientTipusInfo();

	/*
	 * Documents. El codi és el del document al disseny (tipus d'expedient o definició de procés). Es treballa amb els
	 * documents de la instància de procés del handler.
	 */

	/**
	 * Informació d'un document, sense el contingut. Vegeu {@link #getDocumentInfo(String, boolean)}.
	 *
	 * <p>Equival a {@code getDocument} de Helium 3.</p>
	 */
	public DocumentInfo getDocumentInfo(String documentCodi);

	/**
	 * Informació d'un document: títol, nom del fitxer, dates, firma (CSV i URL de verificació si està signat),
	 * dades de registre si s'ha registrat i UUID a l'Arxiu.
	 *
	 * @param documentCodi codi del document.
	 * @param ambContingut si cal carregar el contingut. Si el document està signat, és el contingut signat.
	 * @return la informació, o null si el document encara no s'ha adjuntat ni generat (com a Helium 3).
	 */
	public DocumentInfo getDocumentInfo(String documentCodi, boolean ambContingut);

	/**
	 * Crea el document, o en substitueix el contingut si ja existeix.
	 *
	 * <p>Equival a {@code documentGuardar} de Helium 3, amb la firma opcional.</p>
	 *
	 * @param documentCodi codi del document.
	 * @param arxiuNom nom del fitxer (l'extensió en determina el tipus MIME).
	 * @param arxiuContingut contingut del fitxer.
	 * @param dataDocument data del document.
	 * @param ambFirma si el contingut ja està signat.
	 * @param firmaSeparada si la firma va en un fitxer a part ({@code firmaContingut}) en lloc de dins el contingut.
	 * @param firmaContingut contingut de la firma separada, o null.
	 * @return la informació del document desat, sense el contingut.
	 */
	public DocumentInfo setDocument(
		String documentCodi,
		String arxiuNom,
		byte[] arxiuContingut,
		Date dataDocument,
		boolean ambFirma,
		boolean firmaSeparada,
		byte[] firmaContingut);

	/** Esborra el document de la instància de procés. */
	public void deleteDocument(String documentCodi);

	/**
	 * Desa el CSV i l'URL de verificació de la firma d'un document en dades de l'expedient. El document ha d'existir.
	 *
	 * @param documentCodi codi del document.
	 * @param varCsv codi de la dada on desar el CSV (null o buit: no es desa).
	 * @param varUrl codi de la dada on desar l'URL de verificació (null o buit: no es desa).
	 */
	public void documentConsultar(
		String documentCodi,
		String varCsv,
		String varUrl);

	/**
	 * Crea un document adjunt (sense codi de disseny) amb una còpia del contingut d'un document de l'expedient.
	 *
	 * <p>Substitueix {@code adjuntGuardar} de Helium 3.</p>
	 *
	 * @param documentOrigen codi del document que es copia. Ha d'existir.
	 * @param titol títol de l'adjunt.
	 * @param data data de l'adjunt.
	 * @param concatenarTitol si és true, el títol de l'adjunt és el del document d'origen seguit de {@code titol}.
	 * @param esborrarDocument si és true, s'esborra el document d'origen després de copiar-lo.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si falta el document d'origen, el títol o la data.
	 */
	public void documentAdjuntar(
		String documentOrigen,
		String titol,
		Date data,
		boolean concatenarTitol,
		boolean esborrarDocument);

	/*
	 * Alertes
	 */

	/**
	 * Crea una alerta, vinculada a l'expedient, per a un usuari de l'entorn de l'expedient.
	 *
	 * @param usuariCodi codi de l'usuari destinatari.
	 * @param text text de l'alerta.
	 */
	public void alertaCrear(String usuariCodi, String text);

	/*
	 * Expedient. Totes les modificacions queden registrades a l'auditoria de l'expedient.
	 */

	/**
	 * Atura la tramitació de l'expedient i en desa el motiu (es veu a la fitxa de l'expedient). Les instàncies de
	 * procés no se suspenen.
	 */
	public void expedientAturar(String motiu);

	/**
	 * Canvia l'estat de l'expedient. No s'executen les accions d'entrada ni de sortida dels estats.
	 *
	 * @param codi codi d'un estat del tipus d'expedient.
	 * @throws javax.persistence.EntityNotFoundException si el tipus no té cap estat amb aquest codi.
	 */
	public void expedientEstatModificar(String codi);

	/** Canvia el comentari de l'expedient. */
	public void expedientComentariModificar(String comentari);

	/**
	 * Desa dades de l'expedient en dades de la instància de procés. Per a cada paràmetre, si és null o buit, aquella
	 * dada no es desa.
	 *
	 * @param varRegistreNumero codi de la dada on desar el número de registre de l'expedient.
	 * @param varTitol codi de la dada on desar el títol.
	 * @param varNumero codi de la dada on desar el número.
	 * @param varDataInici codi de la dada on desar la data d'inici.
	 */
	public void expedientConsultar(
		String varRegistreNumero,
		String varTitol,
		String varNumero,
		String varDataInici);

	/**
	 * Finalitza l'expedient: acaba totes les instàncies de procés (també els subprocessos), cancel·la les tasques
	 * pendents i en fixa la data de fi. Comprova els permisos de l'usuari actual sobre l'expedient.
	 */
	public void expedientFinalitzar();

	/**
	 * Desfà la finalització de l'expedient: reactiva les instàncies de procés i n'esborra la data de fi.
	 *
	 * @param reprendre si és true, a més es reprèn l'expedient (vegeu {@link #expedientReprendre()}).
	 * @throws RuntimeException (de validació) si l'expedient està tancat a l'Arxiu.
	 */
	public void expedientDesfinalitzar(boolean reprendre);

	/** Canvia el grup de l'expedient (codi del grup); la resta de camps es mantenen. */
	public void expedientGrupModificar(String grup);

	/** Canvia el número de l'expedient; la resta de camps es mantenen. */
	public void expedientNumeroModificar(String numero);

	/** Canvia el responsable de l'expedient (codi d'usuari); la resta de camps es mantenen. */
	public void expedientResponsableModificar(String responsableCodi);

	/** Canvia el títol de l'expedient; la resta de camps es mantenen. */
	public void expedientTitolModificar(String titol);

	/*
	 * Interessats de l'expedient. A Helium 3 es passava un objecte Interessat; aquí, els camps un per un.
	 */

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
	 * Afegeix un interessat a l'expedient.
	 *
	 * @param codi codi de l'interessat dins l'expedient (el que fan servir {@code interessatModificar} i
	 *        {@code interessatEliminar}).
	 * @param nom nom, o raó social si és una persona jurídica.
	 * @param tipusDocIdent tipus de document d'identitat: {@code NIF}, {@code CIF}, {@code PASSAPORT},
	 *        {@code DOCUMENT_IDENTIFICATIU_ESTRANGERS}, {@code ALTRES_DE_PERSONA_FISICA} o {@code CODI_ORIGEN}.
	 * @param documentIdent número del document d'identitat.
	 * @param dir3Codi codi DIR3, si és una administració.
	 * @param llinatge1 primer llinatge (persones físiques).
	 * @param llinatge2 segon llinatge (persones físiques).
	 * @param tipus tipus d'interessat: {@code FISICA}, {@code JURIDICA} o {@code ADMINISTRACIO}.
	 * @param email adreça electrònica.
	 * @param telefon telèfon.
	 * @param entregaPostal si les notificacions s'han d'entregar també per correu postal.
	 * @param entregaTipus tipus d'entrega postal: {@code NACIONAL}, {@code ESTRANGER}, {@code APARTAT_CORREUS} o
	 *        {@code SENSE_NORMALITZAR}.
	 * @param linia1 primera línia de l'adreça (entrega sense normalitzar).
	 * @param linia2 segona línia de l'adreça (entrega sense normalitzar).
	 * @param entregaDeh si s'entrega a la Direcció Electrònica Habilitada.
	 * @param entregaDehObligat si l'entrega a la DEH és obligatòria.
	 * @param direccio adreça.
	 * @param pais codi del país.
	 * @param provincia codi de la província.
	 * @param municipi codi del municipi.
	 * @param canalNotif canal de notificació preferit.
	 * @param codiPostal codi postal.
	 * @throws IllegalArgumentException si un valor enumerat ({@code tipusDocIdent}, {@code tipus},
	 *         {@code entregaTipus}) no és vàlid.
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

	/**
	 * Modifica l'interessat de l'expedient amb aquest codi. Se'n substitueixen tots els camps: un paràmetre null
	 * deixa el camp buit. Els paràmetres són els de
	 * {@link #interessatCrear(String, String, String, String, String, String, String, String, String, String, Boolean, String, String, String, Boolean, Boolean, String, String, String, String, String, String)
	 * interessatCrear}.
	 *
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si l'expedient no té cap interessat amb aquest
	 *         codi.
	 */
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

	/**
	 * Elimina l'interessat de l'expedient amb aquest codi.
	 *
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si l'expedient no té cap interessat amb aquest
	 *         codi.
	 */
	public void interessatEliminar(String codi);

	/*
	 * Integracions
	 */

	/**
	 * Envia un document al portasignatures (PortaFIB). El procés ha d'esperar la resposta en una <i>receive task</i>
	 * just després de la tasca del handler: quan es signa o es rebutja, es reprèn per {@code transicioOK} o
	 * {@code transicioKO}. Si s'executa fora del motor (una acció), no hi ha cap execució per reprendre.
	 *
	 * <p>Els signataris es poden indicar en fins a tres passes, que se signen en sèrie; dins una passa, tots els
	 * signataris són obligatoris. També es pot fer servir un flux de firma ja definit al portasignatures.</p>
	 *
	 * @param documentCodi codi del document a signar. Ha d'existir.
	 * @param personaCodi codi de l'usuari signatari (si no s'indiquen passes).
	 * @param annexCodis codis dels documents que s'hi adjunten com a annexos (pot ser null).
	 * @param personaCodisPas1 signataris de la primera passa (pot ser null).
	 * @param minSignatarisPas1 nombre mínim de signatures de la primera passa (null: 0).
	 * @param personaCodisPas2 signataris de la segona passa (pot ser null).
	 * @param minSignatarisPas2 nombre mínim de signatures de la segona passa.
	 * @param personaCodisPas3 signataris de la tercera passa (pot ser null).
	 * @param minSignatarisPas3 nombre mínim de signatures de la tercera passa.
	 * @param importancia importància de la petició de firma.
	 * @param dataLimit data límit per signar.
	 * @param transicioOK flux de seqüència (id, o id de l'activitat destí) per on continua el procés si es signa. També
	 *        pot ser l'id o el nom d'un senyal que esperi algun event de l'expedient: llavors es dispara el senyal.
	 * @param transicioKO el mateix, si es rebutja.
	 * @param portafirmesFluxId identificador d'un flux de firma del portasignatures, en lloc de les passes.
	 * @return l'identificador del document al portasignatures.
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

	/**
	 * Crea una notificació electrònica (Notib) de l'expedient.
	 *
	 * <p>Equival a {@code altaNotificacio} de Helium 3.</p>
	 *
	 * @param expedientId identificador de l'expedient (el de {@code getExpedientInfo().getId()}).
	 * @param notificacio dades de la notificació: documents, enviaments i titulars.
	 * @throws RuntimeException (error de sistema extern) si Notib retorna un error.
	 */
	public void notificacioCrear(long expedientId, DadesNotificacio notificacio);

	/**
	 * Envia un correu electrònic, amb documents de l'expedient com a adjunts.
	 *
	 * @param recipients destinataris.
	 * @param ccRecipients destinataris en còpia (pot ser null).
	 * @param bccRecipients destinataris en còpia oculta (pot ser null).
	 * @param subject assumpte.
	 * @param text cos del missatge.
	 * @param attachments codis dels documents a adjuntar (pot ser null).
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si no es pot enviar el correu o no es troba algun
	 *         document adjunt.
	 */
	public void enviarEmail(
		List<String> recipients,
		List<String> ccRecipients,
		List<String> bccRecipients,
		String subject,
		String text,
		List<String> attachments);

	/*
	 * Motor
	 */

	/**
	 * Instància de procés on s'executa el handler, o null si s'executa sense instància de procés (accions d'un
	 * expedient per estats).
	 */
	public WProcessInstance getProcessInstance();

	/** Instància de tasca on s'executa el handler, o null si no s'executa en el context d'una tasca. */
	public WTaskInstance getTaskInstance();

	/*
	 * Terminis. Els terminis es defineixen al tipus d'expedient (o a la definició de procés, si el tipus no té
	 * informació pròpia) i s'inicien a la instància de procés on s'executa el handler. Si el codi no correspon a cap
	 * termini, es llança HeliumHandlerException. Si la data és null, s'agafa la data actual.
	 */

	/**
	 * Termini iniciat amb aquest codi a la instància de procés indicada (p. ex. la del procés pare).
	 *
	 * @return el termini iniciat, o null si encara no s'ha iniciat.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si no hi ha cap termini amb aquest codi.
	 */
	public TerminiIniciatInfo getTerminiIniciatAmbProcessInstanceITerminiCodi(String processInstanceId, String codi);

	/**
	 * Termini iniciat amb aquest codi a la instància de procés del handler.
	 *
	 * @return el termini iniciat, o null si encara no s'ha iniciat.
	 */
	public TerminiIniciatInfo getTerminiIniciat(String terminiCodi);

	/** Definició del termini amb aquest codi: durada, si és en dies laborables, alertes... */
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

	/** Modifica la georeferència de l'expedient (coordenades i referència); la resta de camps es mantenen. */
	public void expedientGeorefModificar(Double posx, Double posy, String referencia);

	/** Reprèn l'expedient aturat (n'esborra el motiu d'aturada). Si no estava aturat, no dona error. */
	public void expedientReprendre();

	/**
	 * Modifica el títol de la instància de procés on s'executa el handler (p. ex. d'un subprocés).
	 *
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si s'executa sense instància de procés.
	 */
	public void procesTitolModificar(String titol);

	/**
	 * Fa que el procés pare tingui el document de la instància de procés actual (el mateix document, no una
	 * còpia). Si el document no existeix no fa res.
	 *
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si la instància de procés no té pare.
	 */
	public void documentEscriureProcesPare(String documentCodi);

	/**
	 * Fa que la instància de procés actual tingui el document del procés pare (el mateix document).
	 *
	 * <p>Substitueix {@code crearReferenciaDocumentInstanciaProcesPare} de Helium 3, amb una diferència: si el
	 * procés pare no té el document, es llança una excepció.</p>
	 *
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si la instància de procés no té pare o el procés
	 *         pare no té el document.
	 */
	public void documentLlegirProcesPare(String documentCodi);

	/**
	 * Copia un document de l'expedient actual a un altre expedient del mateix entorn.
	 *
	 * @param documentCodi codi del document a copiar.
	 * @param expedientTipusCodi tipus de l'expedient destí (si és null, el de l'expedient actual).
	 * @param expedientNumero número de l'expedient destí.
	 * @param documentDestiCodi codi del document a l'expedient destí (si és null, el mateix codi).
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si no es troba el tipus o l'expedient destí.
	 */
	public void documentCopiarAExpedient(
			String documentCodi,
			String expedientTipusCodi,
			String expedientNumero,
			String documentDestiCodi);

	/**
	 * Copia un document d'un altre expedient del mateix entorn a l'expedient actual.
	 *
	 * @param expedientTipusCodi tipus de l'expedient origen (si és null, el de l'expedient actual).
	 * @param expedientNumero número de l'expedient origen.
	 * @param documentOrigenCodi codi del document a l'expedient origen (si és null, el mateix codi).
	 * @param documentCodi codi del document a l'expedient actual.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si no es troba el tipus, l'expedient origen o el
	 *         document.
	 */
	public void documentCopiarDesDExpedient(
			String expedientTipusCodi,
			String expedientNumero,
			String documentOrigenCodi,
			String documentCodi);

	/**
	 * Genera el document a partir de la seva plantilla i el desa a la instància de procés actual.
	 *
	 * @param data data del document (null: la data actual).
	 * @return la informació del document generat, sense el contingut.
	 * @throws es.caib.helium.bpmn.exception.HeliumHandlerException si el document no existeix al disseny o no té
	 *         plantilla.
	 */
	public DocumentInfo documentGenerar(String documentCodi, Date data);

	/**
	 * Registra la sortida d'un document de l'expedient (RegWeb3) i desa les dades de registre al document.
	 *
	 * <p>A diferència de Helium 3, es registra un sol document ({@code dades.documentCodi}). Si no s'indica
	 * l'extracte, és {@code [número] títol: document}; si no s'indica l'usuari, l'actual; si no s'indica l'idioma,
	 * {@code ca}.</p>
	 *
	 * @return el número i la data de registre.
	 */
	public RespostaRegistre registreSortida(DadesRegistreSortida dades);

	/**
	 * Consulta PINBAL i desa el justificant al document indicat. Si la consulta és asíncrona, el procés ha d'esperar
	 * la resposta en una <i>receive task</i> just després de la tasca del handler: quan arriba, es reprèn per
	 * {@code transicioOK}.
	 *
	 * <p>Substitueix {@code consultaPinbal} i els mètodes per servei específic de Helium 3: el servei s'indica a
	 * {@code consulta.serveiCodi}.</p>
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

}
