# Helium 4.0 — Retrocés de la tramitació i auditoria d'expedients

Nov 24, 2026 · @Sion Andreu

## Resum executiu

**Es demana decidir si s'implementa un sistema nou de retrocés i auditoria per a Helium 4.0.** El retrocés de la 3.x depenia del motor jBPM 3 i amb Flowable ha deixat de funcionar: avui el botó "Retrocedir" registra l'acció però no desfà res, i l'usuari no rep cap error.

La proposta té tres peces:

1. **Retrocés.** Desfer una tasca, una acció, un script o una modificació de variable o document, respectant les variables marcades com a no retrocedibles. També desfer els efectes externs dels handlers (REST, SOAP, Portafirmes…) amb una operació de retrocés opcional.
2. **Refer.** Tornar a aplicar un retrocés fet per error.
3. **Auditoria unificada.** Saber sempre qui ha fet què a cada expedient, i des d'on (pantalla, API, execució massiva, procés automàtic).

El rendiment és un requisit de disseny, no una millora posterior. A la 3.x, la informació de retrocés va créixer fins a afectar el funcionament normal. Per evitar-ho:

- cada operació escriu **una sola fila comprimida**;
- les dades de retrocés estan separades de l'auditoria;
- una **purga configurable** les elimina passat un temps.

També s'ha revisat la taula `hel_registre`. **Només s'hi escriu, mai no es llegeix, i duplica part de `hel_auditoria_accio`.** Es proposa integrar-la a la nova auditoria i deixar de fer-la servir.

**Estimació global orientativa:** 12–14 setmanes d'una persona, en 6 fases que es poden lliurar per separat. La fase 1 inclou una mesura del sobrecost de rendiment abans de seguir endavant.

**Decisió que es demana:** aprovar la continuació i les decisions de la darrera secció (durades de purga, política d'efectes externs i destí de `hel_registre`).

## Situació actual

**El retrocés de la 4.0 és un esquelet de la 3.x sense implementació.** La pantalla, el servei i els permisos existeixen, però la lògica depenia dels logs interns de jBPM 3 i ara està comentada.

| Peça | Estat a la 4.0 |
| --- | --- |
| Pantalla Registre amb el botó Retrocedir (`accioAuditoria.jsp`) | Funciona, però no té cap efecte |
| `ExpedientRegistreService.registreRetrocedir` | Crea el log `EXPEDIENT_RETROCEDIR`, el marca `IGNORAR` i retorna com si hagués anat bé |
| `AuditoriaAccioHelper.retrocedirFinsLog` | Cos sencer comentat (\~600 línies basades en `ProcessLog` de jBPM) |
| `FlowableEngineImpl`: `getProcessInstanceLogs`, `addProcessInstanceMessageLog`, `tokenRedirect`, `retrocedirAccio` | Stubs buits (`TODO`) |
| Permisos `LOG_MANAGE`, `SUPERVISION`, `ADMINISTRATION` | Aprofitables |
| Camp "No retrocedir valor" (`Camp.ignored`, `Document.ignored`) | Aprofitable. Ja s'exporta, s'importa i es configura al formulari |
| Estats de log `RETROCEDIT`, `BLOCAR`, `RETROCEDIT_TASQUES` i camp `iniciadorRetroces` | Aprofitables |

**Per què no es pot recuperar el sistema antic.** jBPM 3 guardava al seu historial el valor anterior de cada variable i cada moviment de token. A la 4.0 les dades ja no són del motor:

- **Dades de l'expedient:** un JSON per expedient, procés i tasca a `hel_expedient_dades`, que es reescriu sencer cada vegada. Totes les escriptures passen per `ExpedientDadaHelper`, i això facilita capturar els canvis.
- **Documents:** `hel_document_store` i l'Arxiu. Quan s'esborren o se substitueixen, s'eliminen físicament.
- **Estat del procés:** taules runtime de Flowable. L'historial de Flowable (nivell *audit*) diu per quines activitats ha passat el procés, però no guarda valors de dades.
- **Log d'expedient:** `hel_auditoria_accio` diu *què* ha passat, però no el valor que hi havia *abans*. Els paràmetres es tallen a 2.048 caràcters.

Per tant, cal un mecanisme nou que guardi el valor anterior en el moment del canvi.

## La taula hel\_registre

**Resposta curta:** s'hi escriu, però no es llegeix enlloc. No té cap efecte sobre el retrocés, i com a auditoria no serveix perquè ningú no la pot consultar.

**Què és.** Un registre d'activitat heretat de versions antigues: `data, expedient_id, process_instance_id, responsable_codi, accio, entitat, entitat_id, missatge, valor_vell, valor_nou`.

- `accio`: CREAR, MODIFICAR, ESBORRAR, INICIAR, FINALITZAR…
- `entitat`: EXPEDIENT, INSTANCIA\_PROCES, TASCA, TERMINI
- `valor_vell` i `valor_nou`: fins a 4.000 caràcters cadascun

**On s'escriu.** Des de \~25 punts del codi:

- `ExpedientRegistreHelper`, amb 35 mètodes `crearRegistre*`;
- `TascaServiceImpl`, `ExpedientDadaServiceImpl`, `ExpedientDocumentServiceImpl`, `ExpedientTascaServiceImpl`, `ExpedientTerminiServiceImpl`, `TerminiHelper`, `ExpedientHelper`, `DocumentHelper` i `ExpedientTokenServiceImpl` (redirigir token).

Cobreix: iniciar tasca, documents de procés i de tasca, signatures, aturar i reprendre, terminis, modificació de dades i redirecció de tokens.

**On es llegeix.** Enlloc. L'única consulta, `RegistreRepository.findByExpedientId`, no la crida ningú. Cap pantalla ni API la mostra.

**Problemes detectats:**

- **Duplica `hel_auditoria_accio`.** La majoria d'operacions escriuen alhora a les dues taules: dues insercions per operació, sense cap benefici.
- **No té índexs** a part de la clau primària, ni clau forana cap a l'expedient.
- **Mai no es purga.** Quan s'esborra un expedient, les seves files queden orfes.
- **Creixement il·limitat** amb camps de fins a 2 × 4.000 caràcters.

**Efecte sobre el retrocés:** cap. El retrocés de la 3.x feia servir `hel_auditoria_accio` i els logs de jBPM, no `hel_registre`.

**Efecte sobre l'auditoria:** potencial, però no aprofitat. És l'única taula que guarda valor vell i valor nou, però no té interfície i només cobreix part de les operacions.

**Recomanació:**

1. **Deixar d'escriure-hi.** Els \~25 punts d'escriptura se substitueixen per la nova capa d'auditoria (secció Auditoria).
2. **Migrar o arxivar.** Si les instal·lacions provinents de la 3.x hi tenen dades històriques rellevants, es poden migrar a la nova taula d'auditoria amb un script. Si no, s'exporta i s'elimina.
3. **Eliminar** l'entitat `Registre`, el repositori, l'helper i la taula en una versió posterior.

El volum actual de la taula a producció s'ha de consultar a les instal·lacions, perquè no es pot saber des del codi.

## Objectius i requisits

| # | Requisit | Prioritat |
| --- | --- | --- |
| R1 | Retrocedir una tasca i deixar l'expedient tal com estava abans de tramitar-la (dades, documents, estat del procés i assignació) | Imprescindible |
| R2 | No restaurar les variables i documents marcats "No retrocedir valor" | Imprescindible |
| R3 | Retrocedir l'execució d'una acció | Imprescindible |
| R4 | Retrocedir l'execució d'un script | Imprescindible |
| R5 | Retrocedir una modificació de variable o document | Imprescindible |
| R6 | Desfer efectes externs dels handlers (REST, SOAP, Portafirmes…) amb una operació de retrocés opcional | Imprescindible |
| R7 | Impacte mínim en el rendiment de la tramitació normal | Imprescindible |
| R8 | Purga configurable de la informació de retrocés (per antiguitat, finalització, quota…) | Imprescindible |
| R9 | Auditoria: qui ha fet què a cada expedient, de quina tipologia i des d'on | Imprescindible |
| R10 | Refer un retrocés | Recomanat |
| R11 | Previsualitzar què es desfarà abans de confirmar | Recomanat |
| R12 | Configuració per tipus d'expedient (activar o desactivar, durades de purga) | Recomanat |

**Fora d'abast:**

- Desfer efectes externs que no tenen operació inversa: una notificació enviada o un registre de sortida. En aquests casos es bloqueja o s'avisa.
- Els `scriptTask` BPMN nadius, que no passen per l'API de Helium.

## Arquitectura proposada

**Cada operació de tramitació obre un context que recull en memòria tots els canvis que fa.** En acabar, el context escriu una fila d'auditoria i, si el tipus d'expedient té el retrocés actiu, una fila comprimida amb els valors anteriors. Tot dins la mateixa transacció.

&#91;embedded content: flux d'escriptura d'una operació · auditoria, retrocés i purga\]

L'auditoria s'escriu sempre i no es purga. La informació de retrocés només s'escriu si el tipus d'expedient la té activa, i la purga l'elimina.

### Model de dades

| Taula | Contingut | Volum |
| --- | --- | --- |
| `hel_auditoria_accio` (existent, ampliada) | Auditoria: qui, què, quan, origen i tipologia. No es purga juntament amb el retrocés | 1 fila per operació |
| `hel_retroces_operacio` (nova) | `id, expedient_id, expedient_tipus_id, log_id, data, estat, bloquejant, te_compensacions, mida, dades` (BLOB amb gzip) | 1 fila per operació amb canvis, només si el retrocés està actiu |
| `hel_retroces_compensacio` (nova) | `operacio_id, seq, tipus, classe, origen_classe, parametres, dades_retroces, estat, error, data_execucio` | Només quan un handler o script declara retrocés; poc freqüent |

Estats de `hel_retroces_operacio`:

- `DISPONIBLE`: es pot retrocedir;
- `RETROCEDIT`: ja s'ha retrocedit;
- `REFET`: s'ha refet després d'un retrocés;
- `PARCIAL`: un retrocés s'ha aturat a mitges;
- `PURGAT`: la purga n'ha esborrat les dades.

El BLOB `dades` conté:

- **Deltes:** `{tipus, àmbit (procés o tasca), codi, valorAnterior, hashNou}`. Els tipus són DADA, DOCUMENT, EXPEDIENT (títol, estat, responsable…), INTERESSAT, RELACIO i TERMINI.
- **Foto del motor:** les execucions actives, l'activitat, la tasca i l'assignació just abans de l'operació. Només es guarda quan l'operació mou el procés.

N'hi ha prou amb el hash del valor nou per detectar conflictes, i així no cal guardar el valor nou sencer.

### Captura

- **Context d'operació (`RetrocesContext`).** Lligat al fil d'execució i a la transacció. S'obre:
  - als serveis: completar tasca, executar acció o script, modificar dada o document, aturar o reprendre l'expedient…;
  - a `HeliumHandlerJavaDelegate` quan no n'hi ha cap d'obert. Així queden cobertes les tasques asíncrones, els timers i les accions programades, com a operacions d'origen "sistema".
- **Les operacions niades pengen del pare.** Per exemple, una acció executada dins una tasca forma part de l'operació de la tasca.
- **Ganxos als punts únics d'escriptura:**
  - `ExpedientDadaHelper` (`setDada`, `setDades`, `deleteDada`);
  - `ExpedientDocumentHelper` i `DocumentHelper`;
  - els camps de l'expedient a `ExpedientHelper`;
  - interessats i relacions.
- **Els handlers i els scripts no han de fer res d'especial** per als canvis interns, perquè escriuen a través d'`HeliumApi`, que crida aquests helpers.
- **Documents: esborrat lògic.** Quan se substitueix o s'esborra un document, la fila de `hel_document_store` es marca com a substituïda en lloc d'esborrar-la. El contingut no es copia mai.

### Mesures de rendiment

A la 3.x, cada variable i cada moviment del procés generava files a la mateixa taula que consultava la tramitació. El disseny nou ho evita amb aquestes mesures:

| Mesura | Efecte |
| --- | --- |
| Només deltes: la variable que canvia, no el JSON sencer de dades | El volum depèn del que es modifica, no de la mida de l'expedient |
| Si el valor nou és igual a l'anterior, no es guarda res | Desar un formulari sense canvis no genera dades de retrocés |
| Coalescència: una variable escrita N vegades en una operació dona 1 sol delta | Els handlers que reescriuen la mateixa variable no multipliquen files |
| No es capturen les variables "No retrocedir valor" | Estalvi directe, perquè no es restaurarien |
| Una sola inserció per operació, amb el BLOB comprimit | Es passa de N files a 1 |
| Valors per sobre d'un límit (p. ex. 256 KB) no es guarden; la variable queda com a no retrocedible i la previsualització ho indica | Les variables enormes no inflen la taula |
| Retrocés desactivat per tipus d'expedient | Cost zero en aquests tipus |
| Taules de retrocés separades de la d'auditoria; la pantalla de registre no fa join amb el BLOB | El llistat del registre no es veu afectat |
| Seqüència Oracle amb `allocationSize` en lloc del `@TableGenerator` sobre `hel_idgen` | S'evita la contenció en el generador d'identificadors |
| Historial de Flowable al nivell per defecte (*audit*) | El retrocés no depèn d'un historial més detallat de Flowable |
| Particionament per data (opcional, Oracle EE) | La purga per antiguitat es fa amb `DROP PARTITION`, sense cost |
| Mètriques: temps de captura, bytes per operació i per tipus | El sobrecost es detecta abans que afecti els usuaris |

La captura no es fa asíncrona expressament: les dades i la informació per desfer-les han de quedar en la mateixa transacció.

## Retrocés

**Hi ha dos modes, i abans de confirmar sempre es mostra què es farà.** Els efectes externs es desfan primer, en una seqüència que es pot reprendre si falla. Les dades internes es restauren al final, en una transacció curta.

### Modes

| Mode | Què desfà | Ús |
| --- | --- | --- |
| Retrocedir fins aquí (temporal) | L'operació triada i totes les posteriors, i torna el procés al punt d'abans | Tasques (obligatori) |
| Desfer aquesta operació (selectiu) | Només els canvis d'aquella operació. Un canvi només es reverteix si el valor actual encara és el que va deixar l'operació (es compara el hash). Si no ho és, hi ha conflicte i es demana confirmació | Accions, scripts, variables i documents |

En tots dos modes, les variables i els documents marcats "No retrocedir valor" conserven el valor actual. El mode selectiu substitueix l'actual opció "retrocedir per tasques".

### Retrocés d'una tasca al motor Flowable

El procés es torna a la foto guardada amb `runtimeService.createChangeActivityStateBuilder()`. Aquesta API ja es fa servir a `FlowableEngineImpl` i no torna a executar els service tasks que hi ha pel mig.

La tasca restaurada és una instància nova, amb un `taskId` nou. Cal tornar-hi a enllaçar:

- les dades de formulari de la tasca;
- els documents de tasca;
- `hel_expedient_tasca`;
- l'assignació original.

| Cas | Tractament |
| --- | --- |
| Branques paral·leles (fork/join) | Moure de diverses activitats a diverses activitats, segons la foto |
| Subprocés (call activity) iniciat després del punt | S'elimina la subinstància |
| Timers i events de frontera | Flowable els torna a crear en entrar al node |
| Jobs asíncrons pendents | Es cancel·len |
| Procés finalitzat | Flowable no pot reactivar una instància acabada. Es resol juntament amb `desfinalitzarExpedient`, que avui tampoc no està implementat (vegeu Riscos). *Actualització:* la finalització manual ara suspèn les instàncies i `desfinalitzarExpedient` les reprèn; queda pendent el procés que arriba al seu event de fi |

Aquesta mateixa operació del motor serveix per implementar `tokenRedirect` i el retrocés de tokens, que avui també són stubs.

### Efectes externs: operació de retrocés dels handlers

Els handlers poden cridar serveis externs (REST, SOAP, Portafirmes, Notib, l'Arxiu…), i aquests efectes no es poden desfer restaurant dades. Es proposa una **operació de retrocés opcional** que el dissenyador implementa al mateix handler.

La interfície va a `helium-disseny`, sense afegir-hi cap dependència:

```java
public interface HeliumBpmnHandlerRetrocedible extends HeliumBpmnHandler {
    /** Desfà els efectes externs d'una execució anterior.
     *  Ha de ser idempotent: dades.getClauIdempotencia() és única per execució. */
    void retrocedir(HeliumApi api, DadesRetroces dades) throws HeliumHandlerException;
}

// Dins execute(), el handler desa el que necessitarà per desfer:
api.setDadaRetroces("idPeticio", resposta.getId());
```

**Funcionament:**

- **En executar el handler.** Si la classe implementa la interfície, es guarda una compensació amb:
  - la classe i el seu origen (classpath, o el jar de la definició o del tipus d'expedient), per carregar la mateixa versió;
  - els paràmetres ja avaluats;
  - les dades de retrocés que hagi desat el handler.
- **En retrocedir.** Es crea una instància nova del handler, s'hi injecten els mateixos paràmetres i es crida `retrocedir`. El handler rep un `HeliumApi` de **només lectura**: no pot escriure dades, perquè la restauració posterior les sobreescriuria.
- **Handlers que no implementen la interfície.** No es pot saber si fan crides externes. Es proposa una anotació opcional, `@HeliumRetroces(SENSE_EFECTES_EXTERNS | NO_RETROCEDIBLE)`, també com a camp del catàleg `handlersPredefinits.json`:
  - `NO_RETROCEDIBLE` marca l'operació com a bloquejant;
  - sense anotació, la previsualització mostra un avís.
- **Handlers predefinits:**

| Handler | Retrocés |
| --- | --- |
| Enviar a Portafirmes | Cancel·lar la petició |
| Crear document a l'Arxiu | Esborrar el document |
| Notificació | No retrocedible (bloquejant) |
| Registre de sortida | No retrocedible (bloquejant) |
| Enviar correu | No retrocedible; només es mostra un avís |

- **Accions i scripts.** Camp nou `Accio.scriptRetroces`, que s'executa amb la variable `dadesRetroces`. Dins de l'script es fa servir `heliumApi.setDadaRetroces(...)`, igual que als handlers.

### Execució del retrocés (saga)

1. **Previsualització** (només lectura). Mostra els canvis que es desfaran, les variables que es mantindran, els conflictes, les compensacions i les operacions bloquejants.
2. **Marca d'expedient "retrocés en curs".** Bloqueja la tramitació de l'expedient, però no amb un bloqueig de base de dades. *Implementat: `HEL_RETROCES_EN_CURS`, `RetrocesEnCursHelper` (vegeu la guia de desenvolupadors).*
3. **Compensacions**, de la més recent a la més antiga. Cadascuna desa el seu estat en una transacció independent:
   - les que ja estan executades s'ometen, i així un reintent no les repeteix;
   - si n'hi ha una d'erroònia, el procés s'atura, l'operació queda `PARCIAL` i les dades internes no s'han tocat.
4. **Transacció curta.** Restaura deltes i documents, mou el motor i marca les operacions com a `RETROCEDIT`.
5. **Es treu la marca de l'expedient.**

Amb aquest ordre, les crides externes no ocupen connexions ni bloquejos de la base de dades. Amb permís `ADMINISTRATION`, una compensació erroònia es pot marcar com a omesa per continuar.

Una operació **bloquejant** (amb un efecte extern no reversible) no es pot travessar si no es força. Forçar-la requereix permís `ADMINISTRATION` i un avís explícit.

## Refer i altres millores

### Refer

**Un retrocés és una operació més, i registra els seus propis canvis.** Refer vol dir desfer el retrocés: es restauren els valors que hi havia just abans de retrocedir i el motor torna a la foto presa en aquell moment.

- **Disponible mentre no hi hagi tramitació posterior que hi entri en conflicte.** Es fa servir la mateixa detecció per hash que en el mode selectiu. Si algun valor ha canviat després del retrocés, es mostra el conflicte.
- **Les variables "No retrocedir valor" tampoc es toquen en refer.**
- **Efectes externs.** Refer no torna a executar els handlers automàticament, perquè podria repetir crides externes com un segon enviament a Portafirmes. Si el retrocés va executar compensacions, la previsualització avisa que caldrà repetir manualment aquelles operacions.
- **Estats.** L'operació original passa de `RETROCEDIT` a `REFET`, i l'operació de retrocés queda enllaçada amb l'operació de refer a l'auditoria.

### Altres millores proposades

| Millora | Benefici | Fase |
| --- | --- | --- |
| Previsualització abans de retrocedir o refer | Evita retrocessos a cegues; mostra conflictes, variables mantingudes i efectes externs | 3 |
| Punts de retrocés amb nom: un usuari o un handler predefinit marca un punt ("abans d'enviar a signar") *(implementat)* | Retrocedir a un punt de negoci, no a un registre tècnic | 4 |
| Comparador de l'estat de l'expedient entre dos moments, a partir dels deltes *(implementat)* | Saber què ha canviat entre dues dates sense retrocedir | 4 |
| Retrocés massiu via execucions massives (per exemple, desfer un handler erroni a 200 expedients) | Correccions d'errors de disseny en bloc | 5 |
| Avisos: s'envia una alerta al responsable i als assignats quan un expedient es retrocedeix | Transparència cap als tramitadors | 3 |
| Endpoint d'API interna per previsualitzar i retrocedir | Integració amb eines de suport | 5 |
| Límits configurables: retrocedir només les darreres N operacions o les dels darrers X dies, segons el rol | Menys risc d'errors greus fets per usuaris no administradors | 3 |
| Eliminar el codi del retrocés de jBPM 3 i els stubs de log del motor (\~1.000 línies) | Codi més simple i sense falses funcionalitats | 6 |
| Mentre no hi hagi retrocés nou, que el botó actual llanci un error o s'amagui | Avui els usuaris creuen que s'ha retrocedit | Immediat |

## Auditoria

**Objectiu: poder respondre sempre qui ha fet què, a quin expedient, quan, des d'on i amb quin resultat.** La informació de retrocés es purga i l'auditoria no. Per això cal que l'auditoria sigui completa per si mateixa, i no dependre de les dades de retrocés.

### Mancances actuals

| Mancança | Conseqüència |
| --- | --- |
| L'auditoria està repartida entre `hel_auditoria_accio` i `hel_registre`, i la segona no es pot consultar | Una part de la informació (signatures, terminis, inici de tasques, valor vell i nou) no la veu ningú |
| No es guarda l'origen: pantalla, API, execució massiva, timer o job del sistema, distribució d'anotacions | No es distingeix una acció d'un usuari d'una d'automàtica |
| El log s'escriu dins la transacció de l'operació | Si l'operació falla, el log es desfà i els intents fallits no queden registrats |
| `hel_auditoria_accio` s'esborra en cascada amb l'expedient | Quan s'esborra un expedient, se'n perd tota la traça |
| No hi ha tipologia agrupada: 39 tipus d'acció en una llista plana | Costa filtrar, per exemple, "tots els canvis de documents" |
| No hi ha cerca transversal | No es pot respondre "què ha fet l'usuari X aquesta setmana a tots els expedients del tipus Y" |
| `PROCESS_INSTANCE_ID` és `NUMBER(19)` a la base de dades i `String` a l'entitat | Funciona amb el generador numèric per defecte de Flowable, però fallaria amb identificadors UUID |

### Model proposat

Una sola taula d'auditoria, `hel_auditoria_accio` ampliada, amb **una fila per operació**. Absorbeix el que avui s'escriu a `hel_registre`.

| Camp nou | Contingut |
| --- | --- |
| `categoria` | Tipologia agrupada (taula següent) |
| `origen` | UI, API\_INTERNA, WS, MASSIU, SISTEMA (timer o job), DISTRIBUCIO |
| `execucio_massiva_id` | Enllaç a l'execució massiva, si n'hi ha |
| `operacio_pare_id` | Per a operacions niades (acció dins una tasca) i per enllaçar retrocés amb refer |
| `expedient_tipus_id`, `entorn_id`, `expedient_numero` | Desnormalitzats per a cerques transversals i per conservar la traça si s'esborra l'expedient |
| `usuari_nom` | Desnormalitzat, per si l'usuari deixa d'existir |
| `resultat`, `error` | OK o ERROR, amb un resum de l'error |
| `descripcio` | Text llegible ("Completa la tasca Revisar sol·licitud amb la sortida Acceptar") |
| `resum_canvis` | Opcional: codis de les variables i documents afectats i, si es configura, valor vell i nou resumits |

**Tipologia:**

| Categoria | Exemples (tipus actuals i nous) |
| --- | --- |
| TRAMITACIO | Iniciar, completar, reassignar, suspendre, cancel·lar tasca; redirigir token |
| DADES | Crear, modificar, esborrar variable; guardar formulari |
| DOCUMENTS | Afegir, modificar, esborrar, adjuntar, signar document |
| EXPEDIENT | Iniciar, modificar, aturar, reprendre, finalitzar, desfinalitzar, canviar estat, relacions |
| INTEGRACIO | Portafirmes, notificació, registre, Arxiu, PINBAL, crides externes dels handlers |
| EXECUCIO | Executar acció, executar script, executar handler |
| TERMINIS | Iniciar, aturar, reprendre, cancel·lar, finalitzar termini (avui només a `hel_registre`) |
| RETROCES | Retrocedir, refer, compensació executada o fallida, purga |
| ADMINISTRACIO | Canvi de versió de la definició, migració a l'Arxiu, anotacions |

### Funcionament

- **El mateix context d'operació** escriu la fila d'auditoria en tancar-se. No cal codi d'auditoria a cada servei, i els \~25 punts d'escriptura a `hel_registre` desapareixen.
- **Intents fallits.** Si l'operació falla, s'escriu la fila amb `resultat = ERROR` en una transacció independent. Només passa quan hi ha error, així que no afecta el rendiment normal.
- **Dades personals (RGPD).** Guardar valor vell i nou a l'auditoria és configurable per tipus d'expedient. Per defecte només es guarden els codis de les variables afectades. Mentre l'operació no s'hagi purgat, els valors complets es poden consultar a la informació de retrocés.
- **Retenció.** L'auditoria té una purga pròpia, molt més llarga o desactivada, independent de la del retrocés. Es treu l'esborrat en cascada, i les files d'un expedient esborrat es conserven amb el número desnormalitzat.
- **Índexs:** `(expedient_id, data)`, `(expedient_tipus_id, data)` i `(usuari, data)`.

### Consulta

- **Pestanya Registre de l'expedient** millorada:
  - filtres per usuari, categoria, origen, resultat i dates;
  - columna d'origen;
  - vista "qui ha fet què" agrupada per usuari;
  - enllaços directes a previsualitzar, retrocedir i refer;
  - exportació a CSV.
- **Pantalla nova d'auditoria transversal** (administradors del tipus o de l'entorn). Cerca per usuari, tipus d'expedient, categoria i interval de dates, i exporta a CSV. Respon preguntes com "quins expedients ha modificat l'usuari X entre dues dates".
- **API interna:** endpoint de consulta d'auditoria per expedient, per a eines de suport.

### Arxivat de l'auditoria en finalitzar l'expedient

**Val la pena, com a opció configurable per tipus d'expedient.** Es proposa que, quan un expedient porta un temps finalitzat, les seves files d'auditoria es moguin a un document intern comprimit de l'expedient. La pestanya Registre el llegiria igual que si les dades fossin a la base de dades.

Així la taula d'auditoria només conté expedients en tramitació o finalitzats fa poc. Aquesta és la part que es consulta més i la que ha de ser ràpida.

**Per què encaixa:**

- La gran majoria d'expedients d'una instal·lació madura estan finalitzats i rarament es consulten. Això cal confirmar-ho amb dades de producció.
- L'auditoria queda lligada a l'expedient: si s'exporta o es trasllada, la traça va amb ell.
- No s'ha d'esborrar informació per controlar el volum.

**Funcionament:**

1. **Generació.** Un job programat (el mateix de la purga) busca els expedients finalitzats fa més de N dies. Per a cadascun:
   - genera un document intern `auditoria.jsonl.gz`, amb una línia per operació i els mateixos camps de la taula;
   - en calcula el hash SHA-256;
   - el desa com a document de l'expedient, de tipus intern;
   - esborra les files de la taula.

   Tot es fa en una transacció per expedient.

   Els N dies de marge (per exemple, 30) eviten fer feina per als expedients que es desfinalitzen poc després de tancar-se.
2. **On queda el contingut:**
   - si el tipus té l'Arxiu actiu, el contingut va a l'Arxiu i no ocupa espai a la base de dades;
   - si no el té, va al BLOB de `hel_document_store` comprimit: una sola fila d'uns pocs KB en lloc de centenars de files indexades.
3. **Consulta transparent.** El servei d'auditoria comprova si l'expedient té auditoria arxivada. Si en té, descarrega el document, el descomprimeix, verifica el hash, aplica en memòria els mateixos filtres i la mateixa paginació, i hi afegeix les files que hi pugui haver a la taula. La pantalla, l'export CSV i l'API no noten cap diferència, només una mica més de latència.
4. **Desfinalització.** El document arxivat es manté i les operacions noves s'escriuen a la taula. Quan es torna a finalitzar i arxivar, es genera una versió nova del document amb totes les operacions.
5. **Integritat.** El hash es guarda a la fila de l'expedient i es verifica cada vegada que es llegeix el document. Opcionalment, el document es pot signar en servidor amb el plugin de signatura existent, i així l'auditoria arxivada queda protegida contra modificacions.

**Cerques transversals.** Per què l'auditoria dins documents no impedeixi respondre "què ha fet l'usuari X", en arxivar es guarda un **índex resum** a una taula petita, `hel_auditoria_resum`. Té una fila per expedient i usuari: `expedient_id, expedient_tipus_id, usuari, primera_data, darrera_data, operacions per categoria`.

La cerca transversal:

1. troba a l'índex els expedients candidats;
2. només n'obre els documents si l'usuari en demana el detall.

Es passa de centenars de files per expedient a unes poques.

**Document intern, no de l'expedient electrònic:**

- no surt a la llista de documents del tramitador;
- no s'inclou a l'índex ENI ni a les exportacions de l'expedient;
- no es pot esborrar des de la UI;
- només es veu a través de la pestanya Registre.

S'ha de decidir si, quan l'expedient es tanca a l'Arxiu, el document s'hi inclou com a annex no visible o es queda a Helium (vegeu D9).

**Configuració per tipus d'expedient**, amb un valor global per defecte:

| Propietat | Valors | Per defecte |
| --- | --- | --- |
| `es.caib.helium.auditoria.arxivar.mode` | `NO` (tot a la base de dades) · `DOCUMENT` | `NO` a la primera versió; `DOCUMENT` quan s'hagi validat |
| `es.caib.helium.auditoria.arxivar.dies.finalitzat` | Dies des de la finalització | 30 |
| `es.caib.helium.auditoria.arxivar.signar` | `true` · `false` | `false` |
| `es.caib.helium.auditoria.arxivar.resum` | `true` · `false` (sense índex no hi ha cerca transversal sobre els expedients arxivats) | `true` |

**Limitacions:**

- La consulta d'un expedient arxivat és més lenta, sobretot si el document s'ha de descarregar de l'Arxiu. Pot fer falta una memòria cau.
- Les cerques transversals amb filtres que no són a l'índex (per exemple, "canvis a la variable X") requereixen obrir els documents i només són viables sobre pocs expedients.
- Esborrar un expedient esborra també el document, i amb ell la traça, si no se'n conserva l'índex. Es proposa conservar sempre l'índex resum i la fila de l'operació d'esborrat.

### Opcional: registre de consultes

Si cal, per l'ENS o per política interna, es pot registrar qui ha *consultat* un expedient o un document, no només qui l'ha modificat. El volum és molt més alt que el de les modificacions, així que aniria a una taula separada, amb escriptura asíncrona per lots i retenció curta. Es proposa decidir-ho a part.

## Purga configurable

**La purga elimina només informació de retrocés, mai l'auditoria.** Una operació purgada es continua veient al registre, però marcada com a "no retrocedible (purgada)".

### Regles

| Regla | Propietat | Valor per defecte (a decidir) |
| --- | --- | --- |
| Antiguitat de l'operació | `es.caib.helium.retroces.purga.dies` | 90 dies |
| Expedient finalitzat | `es.caib.helium.retroces.purga.dies.finalitzat` (0 = immediat) | 15 dies |
| Quota per expedient: només les N darreres operacions | `es.caib.helium.retroces.purga.max.operacions` | 200 |
| Degradació: passat aquest temps, només es conserven els punts de retrocés de tasca | `es.caib.helium.retroces.purga.nomes.tasques.dies` | 30 dies |
| Mida màxima d'un valor capturat | `es.caib.helium.retroces.valor.max.bytes` | 256 KB |
| Retrocés actiu | `es.caib.helium.retroces.actiu` | Sí |

- **Configuració global i per tipus d'expedient.** Les propietats són globals i cada tipus d'expedient les pot sobreescriure. Per exemple, un tipus amb molt de volum pot tenir 15 dies, o el retrocés desactivat.
- **Expedient esborrat:** la seva informació de retrocés s'esborra de seguida.
- **Coherència.** El retrocés temporal necessita tota la cadena d'operacions posteriors. Per això, la purga sempre talla per una data o un identificador i esborra tot el que queda per sota, mai operacions soltes del mig.
- **Documents.** Les versions antigues dels documents, esborrades de forma lògica, s'esborren físicament quan es purga l'operació que les referencia.
- **Compensacions.** Quan es purga una operació, el seu efecte extern passa a ser irreversible, i així es mostra.

### Execució

- Job programat, amb cron configurable (`es.caib.helium.retroces.purga.cron`, per defecte cada nit a les 02:00).
- Esborra per lots en transaccions curtes (`...purga.lot = 1000`) i s'atura quan arriba a una durada màxima (`...purga.durada.max.minuts = 60`). Així no s'allarga dins l'horari laboral.
- Un bloqueig de clúster (una fila a la base de dades) evita que dos nodes JBoss la facin alhora.
- Amb particionament per data (Oracle EE), la regla d'antiguitat es resol amb `DROP PARTITION`.
- **Pantalla d'administració:**
  - espai ocupat per tipus d'expedient;
  - data, durada i files esborrades de la darrera purga;
  - purga manual per tipus d'expedient i per expedient.
- Cada purga queda a l'auditoria (categoria RETROCES).

### Purga de l'auditoria

L'auditoria es controla en tres nivells, tots configurables per tipus d'expedient. Els dos primers redueixen l'espai a la base de dades sense perdre informació:

1. **Arxivat en document** dels expedients finalitzats (vegeu Auditoria › Arxivat de l'auditoria en finalitzar l'expedient). És el mecanisme principal: buida la taula sense esborrar res.
2. **Degradació.** Passats X anys (`es.caib.helium.auditoria.degradar.anys`), s'esborra el camp `resum_canvis`, que és el que ocupa més, i es conserva la resta de la fila: qui, què, quan, origen i resultat.
3. **Retenció final.** Passats Y anys (`es.caib.helium.auditoria.purga.anys`), les files i els documents d'auditoria s'esborren definitivament. Per defecte està desactivat, i el període l'ha de fixar l'organització segons la normativa d'arxiu i protecció de dades.

Els tres nivells s'executen dins el mateix job programat que la purga del retrocés, amb els mateixos límits de lot i de durada.

## Riscos i limitacions

| Risc | Impacte | Mitigació |
| --- | --- | --- |
| El sobrecost de captura afecta la tramitació | Alt | Fase 1 amb mesura obligatòria abans de continuar; retrocés desactivable per tipus d'expedient; mètriques en producció |
| El creixement de les taules de retrocés es repeteix | Alt | Purga a la fase 2, abans de les funcionalitats; quota per expedient; límit de mida per valor |
| Flowable no pot reactivar una instància de procés finalitzada | Mitjà | No es pot retrocedir més enllà de la finalització fins que es resolgui `desfinalitzarExpedient` (crear una instància nova a l'activitat de destí). Cal un estudi tècnic a part. *Actualització:* resolt per a la finalització manual (suspèn i reprèn); pendent per al procés que arriba al seu event de fi |
| Casos complexos al motor (multiinstància, subprocessos imbricats, events) | Mitjà | Bateria de proves amb Flowable en memòria (H2), com `HeliumHandlerFlowableTest`. Els casos no suportats es bloquegen a la previsualització |
| Handlers de dissenyadors amb efectes externs i sense operació de retrocés | Mitjà | Anotació `@HeliumRetroces`, avís a la previsualització, documentació al manual de disseny |
| Compensació externa que falla a mitges | Mitjà | Saga que es pot reprendre, estat `PARCIAL` i opció d'ometre-la amb permís d'administrador |
| Dades personals a la informació de retrocés i a l'auditoria | Mitjà | Valors a l'auditoria configurables (per defecte, només codis); purga del retrocés |
| Canvi de la versió del jar d'un handler entre l'execució i el retrocés | Baix | Es guarda l'origen de la classe i es carrega la mateixa versió del recurs |
| `scriptTask` BPMN nadius no capturats | Baix | Documentar-ho; recomanar handlers o tasques d'expressió de Helium |

## Pla per fases i estimació

**Cada fase es pot lliurar per separat i aporta valor per si mateixa.** La fase 1 ja millora l'auditoria encara que el projecte s'aturés en aquell punt. Les estimacions són orientatives, en setmanes d'una persona, i inclouen les proves.

| Fase | Abast | Lliurable | Setmanes |
| --- | --- | --- | --- |
| 0 | Desactivar o fer fallar el botó Retrocedir actual | Els usuaris deixen de creure que s'ha retrocedit | 0,5 dies |
| 1 | Context d'operació, auditoria ampliada (categoria, origen, resultat, intents fallits), deixar d'escriure a `hel_registre`, treure l'esborrat en cascada, mètriques | Auditoria completa i **mesura del sobrecost**: punt de decisió per continuar | 2–3 |
| 2 | Captura de deltes, BLOB comprimit, esborrat lògic de documents, purga programada, configuració global i per tipus, pantalla d'administració | Informació de retrocés amb el creixement controlat des del primer dia | 2 |
| 3 | Retrocés selectiu (variables, documents, accions, scripts), refer, previsualització, avisos, límits per rol, UI de la pestanya Registre | Es poden desfer accions, scripts i modificacions | 2 |
| 4 | API `HeliumBpmnHandlerRetrocedible`, `setDadaRetroces`, `Accio.scriptRetroces`, saga de compensacions, implementació als handlers predefinits, catàleg, manual de disseny | Es poden desfer efectes externs | 2 |
| 5 | Retrocés de tasques al motor (`ChangeActivityState`, tornar a enllaçar el `taskId`), `tokenRedirect`, proves de paral·lel, subprocés i timers | Retrocés complet de tasques | 2–3 |
| 6 | Pantalla d'auditoria transversal, export CSV, migració o arxiu de `hel_registre`, arxivat de l'auditoria en document amb índex resum, eliminació del codi de jBPM 3 | Tancament i neteja | 2 |
|  | **Total** |  | **12–14** |

**Dependències:**

- les fases 2 a 5 depenen de la 1;
- la 3 depèn de la 2;
- la 4 i la 5 es poden fer en paral·lel si hi ha dues persones;
- la 0 es pot fer ara mateix.

**Punt de decisió a la fase 1.** Si el sobrecost mesurat és significatiu (per exemple, més d'un 5 % en el temps de completar una tasca), es revisa el disseny abans de començar la fase 2. El llindar l'ha de fixar el cap de projecte.

## Decisions pendents

**Per començar n'hi ha prou amb decidir sobre la continuïtat i la fase 0. La resta es pot concretar durant la fase 1.**

| # | Decisió | Proposta | Estat |
| --- | --- | --- | --- |
| D1 | Continuar amb el projecte | Sí, començant per les fases 0 i 1 | Pendent |
| D2 | Llindar de sobrecost acceptable a la fase 1 | 5 % en el temps de completar una tasca | Pendent |
| D3 | Durades de purga per defecte | 90 dies, 15 dies si l'expedient està finalitzat, quota de 200 operacions, degradació a 30 dies | Pendent |
| D4 | Handlers sense declaració de retrocés | Només avís, no bloquejar, per no trencar els dissenys existents | Aprovat |
| D5 | Forçar el retrocés per sobre d'una operació bloquejant | Permetre-ho només amb permís `ADMINISTRATION` i avís explícit | Pendent |
| D6 | Destí de `hel_registre` | Deixar d'escriure-hi a la fase 1; migrar-ne les dades o arxivar-la a la fase 6; eliminar-la després | Pendent |
| D7 | Valors (vell i nou) a l'auditoria i retenció | Per defecte només codis; retenció de l'auditoria fixada per l'organització | Pendent |
| D8 | Registre de consultes (qui ha vist què) | Fora d'aquest projecte; valorar-lo a part segons l'ENS | Pendent |
| D9 | Arxivat de l'auditoria en un document intern en finalitzar l'expedient | Implementar-lo configurable (mode NO per defecte al principi; DOCUMENT quan s'hagi validat), amb índex resum. Document intern que no s'inclou a l'expedient electrònic de l'Arxiu | Pendent |

**Informació que cal obtenir de les instal·lacions:**

- volum actual de `hel_registre` i `hel_auditoria_accio`;
- si l'Oracle de producció té l'opció de particionament (Enterprise Edition).
