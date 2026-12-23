# Helium 4.0 — Retrocés i auditoria: guia per a desenvolupadors

Aquesta guia explica **per què** i **com** funcionen el retrocés (retroacció) i l'auditoria de Helium 4.0. És per als desenvolupadors que hagin de modificar-los o afegir-hi casuístiques noves. Per a cada cas d'ús indica què es guarda, des d'on es fa la crida, a quina taula i amb quin format, i com es fa servir després per retrocedir.

Documents relacionats:

- [`proposta-retroaccio-auditoria.md`](proposta-retroaccio-auditoria.md): la proposta original (fases 0 a 6) i els punts de decisió (D1–D9).
- [`implementacio-retroaccio-auditoria.md`](implementacio-retroaccio-auditoria.md): què s'ha implementat, on s'aparta de la proposta i quines proves funcionals s'han fet.
- [`helium-disseny/README.md`](../../helium-disseny/README.md): manual per als dissenyadors de handlers retrocedibles.

Convencions:

- Les rutes de classes són relatives a `helium-service/src/main/java/es/caib/helium/logic/`, llevat que s'indiqui un altre mòdul.
- Es citen els mètodes i no els números de línia, que canvien.
- Els noms de taula i de columna són els de la base de dades (Oracle). L'script d'actualització és `scripts/versions/4.0.1/06_retroces_auditoria.sql`, i l'esquema complet és a `scripts/bbdd/4.0/oracle/`.

---

## Índex

1. [Conceptes i principis de disseny](#1-conceptes-i-principis-de-disseny)
2. [Visió general](#2-visió-general)
3. [On i com es guarda la informació](#3-on-i-com-es-guarda-la-informació)
4. [Cicle de vida d'una operació](#4-cicle-de-vida-duna-operació)
5. [Casos d'ús](#5-casos-dús)
6. [Com es fa servir la informació per retrocedir](#6-com-es-fa-servir-la-informació-per-retrocedir)
7. [Integritat de l'auditoria (segells encadenats)](#7-integritat-de-lauditoria-segells-encadenats)
8. [Control del volum: purga, arxivat, degradació i retenció](#8-control-del-volum-purga-arxivat-degradació-i-retenció)
9. [Consulta de la informació](#9-consulta-de-la-informació)
10. [Com ampliar-ho](#10-com-ampliar-ho)
11. [Trampes conegudes](#11-trampes-conegudes)
12. [Proves automàtiques](#12-proves-automàtiques)
13. [Emmagatzematge: plugin, versions de documents i auditoria en blocs](#13-emmagatzematge-plugin-versions-de-documents-i-auditoria-en-blocs)
14. [Marca "retrocés en curs"](#14-marca-retrocés-en-curs)
15. [Punts de retrocés amb nom i comparador d'estat](#15-punts-de-retrocés-amb-nom-i-comparador-destat)
- [Annex A. Configuració](#annex-a-configuració)
- [Annex B. Pendent de desenvolupar o de decidir](#annex-b-pendent-de-desenvolupar-o-de-decidir)
- [Annex C. Mapa de classes](#annex-c-mapa-de-classes)

---

## 1. Conceptes i principis de disseny

### 1.1 Vocabulari

| Terme | Significat |
| --- | --- |
| **Operació** | Tot el que fa una transacció d'escriptura sobre un expedient. Pot ser completar una tasca (amb els handlers i els canvis de dades que comporta), desar un formulari, adjuntar un document... Una transacció pot tocar diversos expedients: té una operació per expedient. |
| **Fila arrel** | La primera fila de `hel_auditoria_accio` d'un expedient dins la transacció. *És* l'operació. |
| **Fila niada** (acció inclosa) | Les files d'auditoria posteriors dins la mateixa transacció. Pengen de l'arrel amb `operacio_pare_id`. |
| **Delta** | El **valor anterior** d'un element que l'operació ha modificat (variable, enllaç de document, metadades d'un document o camp de l'expedient). |
| **Foto del motor** | On era el procés (activitats, tasques obertes i assignació) just abans d'una operació que el pot moure. |
| **Compensació** | Un efecte extern (handler o script d'acció) i el que cal per desfer-lo. |
| **Retrocés** | Desfer una o més operacions. És una operació més: queda auditada i es pot refer. |
| **Cadena** | Seqüència de files d'auditoria segellades l'una amb l'anterior (una per expedient, tipus, entorn o global). |

### 1.2 Per què està fet així

Cada decisió respon a un problema concret. Conèixer-ne el motiu evita desfer-les sense voler.

| Decisió | Motiu |
| --- | --- |
| **Auditoria i retrocés separats** (`hel_auditoria_accio` i `hel_retroces_operacio`) | Tenen vides diferents. L'auditoria és un registre que s'ha de conservar anys (i sobreviure a l'expedient). La informació de retrocés és voluminosa, només és útil uns dies i es purga. Si anessin junts, purgar el retrocés destruiria auditoria. |
| **Una operació = una transacció** | És la unitat que l'usuari percep ("he completat la tasca") i la que es pot desfer de manera coherent. Els handlers i els canvis interns pengen de l'operació. Si la transacció es desfà, no hi ha res a retrocedir, però l'intent queda a l'auditoria. |
| **La captura es fa als helpers d'escriptura, no als serveis** | Hi ha molts camins que escriuen dades (pantalla, `HeliumApi` dels handlers, expressions, subprocessos, el mateix retrocés). Tots passen per `ExpedientDadaHelper`, `ExpedientDocumentHelper` i `DocumentHelper`. Capturar-hi garanteix que no se n'escapa cap. |
| **Es desa el valor anterior (delta), no una foto sencera** | Ocupa molt menys. A més, permet detectar conflictes: es desa també el hash del valor que va deixar l'operació. |
| **Una sola fila comprimida per operació** (JSON gzip en un BLOB) | Una inserció per transacció en lloc d'una per variable, i mida reduïda. No cal consultar els deltes per SQL. |
| **Camps de l'expedient per comparació** (foto en obrir l'operació, comparada en confirmar) | El codi que modifica l'entitat `Expedient` és molt dispers (setters directes). Comparar al final evita haver d'instrumentar cada `set`. |
| **Ordre per data, no per id** | La seqüència `HEL_RETROCES_OPERACIO_SEQ` té salts de 50 i cada node del clúster en reserva blocs, de manera que els ids no són cronològics entre nodes. |
| **Esborrat lògic de documents** | Per poder tornar a enllaçar un document esborrat cal que encara existeixi. La purga l'esborra quan ja cap operació retrocedible el referencia. |
| **Saga per als efectes externs** | Una crida externa (Portafirmes) no es pot desfer amb un `rollback`. Es desfà amb una crida compensatòria abans de tocar cap dada, i se'n desa l'estat perquè un reintent no la repeteixi. |
| **Segellat fora de la transacció** (tasca cada minut) | Per no alentir les operacions ni serialitzar-les entre nodes: el segell d'una fila depèn de l'anterior de la cadena. |
| **Consultes en cua** | Les lectures són molt més freqüents que les escriptures i es fan en transaccions de només lectura. |
| **Configuració per paràmetres, no per propietats** | Canviar-la no requereix reiniciar, i es pot sobreescriure per tipus d'expedient. L'única excepció és la clau HMAC (vegeu l'annex A). |

---

## 2. Visió general

```
 Servei (logic.service.*ServiceImpl)                          @Transactional
   │
   ├─ AuditoriaAccioHelper.registrarAccio*()  ─────► RetrocesHelper.desarAccio()
   │                                                         ├─ obre l'operació (OperacioContext + OperacioExpedient)
   │                                                         │    · configuració del tipus, origen, foto dels camps de l'expedient
   │                                                         ├─ INSERT hel_auditoria_accio (arrel o niada)
   │                                                         └─ si l'arrel ho requereix: foto del motor (WorkflowEngineApi.getEstatMotor)
   │
   ├─ ExpedientDadaHelper / ExpedientDocumentHelper / DocumentHelper
   │       └─ RetrocesHelper.dadaModificada / documentEnllacModificat / documentContingutModificat
   │              └─ deltes en memòria (OperacioExpedient)
   │
   ├─ Handlers al motor i accions ──► RetrocesHelper.handlerExecutat / scriptExecutat ──► compensacions en memòria
   │
   └─ commit
        ├─ beforeCommit → RetrocesHelper.tancar()
        │     · compara els camps de l'expedient, descarta deltes buits i "No retrocedir valor"
        │     · UPDATE resum_canvis a l'arrel (o crea PROCES_EXECUCIO_AUTOMATICA)
        │     · INSERT hel_retroces_operacio (BLOB gzip) si el retrocés és actiu
        └─ afterCompletion(ROLLED_BACK) → RetrocesHelper.registrarErrors()
              · INSERT hel_auditoria_accio amb resultat ERROR (transacció nova)

 Tasca segellarAuditoria (cada minut) ─► AuditoriaSegellHelper: segell de les files noves + hel_auditoria_cadena
 Tasca purgarRetroces (PURGA_CRON)    ─► RetrocesPurgaHelper + AuditoriaArxiuHelper (arxivat, degradació, retenció)
 Lectures (fitxa, dades, documents...) ─► AuditoriaConsultaHelper (cua) ─► hel_auditoria_consulta cada 10 s

 Retrocés (pestanya Registre / API) ─► ExpedientRegistreServiceImpl ─► RetrocesExecucioHelper
        previsualitzar() / executar(): compensacions → restaurar deltes → moure el motor → estats de les operacions
```

**Taules**

| Taula | Contingut | Es purga? |
| --- | --- | --- |
| `hel_auditoria_accio` | Auditoria: una fila per operació i per acció inclosa, amb el segell | Només per retenció final (opcional) o arxivat |
| `hel_retroces_operacio` | Informació de retrocés: una fila per operació, amb el BLOB | Sí (purga programada) |
| `hel_auditoria_cadena` | Estat de cada cadena de segells | No |
| `hel_auditoria_consulta` | Registre de consultes | Sí (si es configura) |
| `hel_auditoria_resum` | Índex resum de l'auditoria arxivada (expedient × usuari) | Amb la retenció final |
| `hel_expedient.auditoria_*` | Document d'auditoria arxivada i el seu hash | Amb la retenció final |
| `hel_retroces_purga` | Bloqueig entre nodes i resultat de la darrera execució (purga i segellat) | No |
| `hel_parametre`, `hel_expedient_tipus_param` | Configuració global i per tipus | No |

---

## 3. On i com es guarda la informació

### 3.1 `hel_auditoria_accio` (auditoria)

Entitat `AuditoriaAccio` (helium-persistence). Ids generats amb `hel_idgen` (`gen_auditoria_accio`).

| Columna | Contingut | Qui l'omple |
| --- | --- | --- |
| `id` | Identificador | JPA |
| `expedient_id` | Expedient. **Nullable**: les files d'administració no en tenen, i en esborrar l'expedient queda a null | `AuditoriaAccioHelper` / `ExpedientServiceImpl.delete` |
| `usuari` | Usuari autenticat, o `Sistema` (`RetrocesHelper.usuariActual`) | `AuditoriaAccioHelper` |
| `data` | Moment de la fila | Constructor |
| `accio_tipus` | `AuditoriaAccioTipus` **per ordinal** (vegeu la secció 11) | El servei |
| `accio_params` | Paràmetres de l'acció en text (màx. 2048) | El servei / `AuditoriaAdminHelper` |
| `target_id` | Id de l'element afectat (tasca, procés, expedient, codi de purga...) | El servei |
| `process_instance_id` | Instància de procés afectada | El servei |
| `categoria` | `AuditoriaCategoriaEnumDto` (TRAMITACIO, DADES, DOCUMENTS, EXPEDIENT, INTERESSATS, INTEGRACIO, EXECUCIO, TERMINIS, RETROCES, ADMINISTRACIO, DISSENY, PERMISOS) | `AuditoriaAccio.categoriaPer(accioTipus)` |
| `origen` | `OrigenOperacioEnumDto` (UI, API_INTERNA, MASSIU, DISTRIBUCIO, SISTEMA, WS) | `RetrocesHelper.omplirAuditoria` des d'`OrigenOperacio` |
| `execucio_massiva_id` | Execució massiva, si n'hi ha | Ídem |
| `resultat` | `OK` / `ERROR` | `desarAccio` (OK) / `registrarErrors` (ERROR) |
| `error` | Motiu de l'error (màx. 1024) | `RetrocesHelper.marcarError` |
| `descripcio` | Text llegible de l'element (codi del document, títol de l'adjunt, `Servei.metode (codi)`...) | El servei |
| `resum_canvis` (CLOB) | Elements modificats (format a 3.2) | `RetrocesHelper.tancar` |
| `operacio_pare_id` | Id de la fila arrel (null a les arrels) | `RetrocesHelper.desarAccio` |
| `expedient_tipus_id`, `entorn_id`, `expedient_numero` | Desnormalitzats perquè l'auditoria sobrevisqui a l'expedient i es pugui filtrar per tipus i entorn | `omplirAuditoria`, i el segellat si falten |
| `cadena`, `segell_ordre`, `segell_pare`, `segell_anterior`, `segell_hash`, `segell_algorisme`, `resum_hash` | Segell (secció 7) | `@PrePersist calcularCadena` (cadena) i `AuditoriaSegellHelper` (la resta) |

**Regla d'or:** un cop desada, una fila **no es modifica**. Només hi ha aquestes excepcions, i totes amb `update` massiu, mai carregant l'entitat i desant-la sencera:

- el segellat;
- l'update de `resum_canvis` de l'arrel dins la mateixa transacció;
- la degradació (`resum_canvis` a null);
- la desnormalització i la desvinculació en esborrar l'expedient.

### 3.2 Format de `resum_canvis`

Text pla escrit per `RetrocesHelper.resum` i llegit per `ResumCanvis.llegir` (helium-commons):

```
Dades: codi1, codi2 (valor vell → valor nou). Documents: docA, docB. Expedient: titol, comentari
```

- Les tres seccions són opcionals, separades per `". "`.
- Els codis estan ordenats alfabèticament (`TreeSet`).
- Els valors entre parèntesis només hi són si el tipus té `AUDITORIA_VALORS = true`. Es resumeixen a 200 caràcters amb `resumValorDada`.
- Els camps de l'expedient són els de `RetrocesHelper.campsExpedient` (3.4).
- El resum s'escriu **encara que el retrocés no sigui actiu**: és auditoria, no retrocés.

### 3.3 `hel_retroces_operacio` (informació de retrocés)

Entitat `RetrocesOperacio`. Seqüència `hel_retroces_operacio_seq` (`allocationSize` 50).

| Columna | Contingut |
| --- | --- |
| `expedient_id` | Expedient (FK). Per això s'esborra abans que l'expedient |
| `expedient_tipus_id` | Per a la purga per tipus i les estadístiques |
| `accio_id` | Fila arrel de `hel_auditoria_accio` (únic) |
| `data` | La de la fila arrel. **És el criteri d'ordre** |
| `estat` | `DISPONIBLE` · `RETROCEDIT` · `REFET` · `PARCIAL` (vegeu més avall) |
| `bloquejant` | Té efectes que no es poden desfer: un handler `NO_RETROCEDIBLE` o el canvi de `dataFi` (finalitzar). No es pot travessar sense forçar, i forçar requereix ADMINISTRATION |
| `temporal` | Té foto del motor i és `TASCA_COMPLETAR`: pot ser destí de "Retrocedir fins aquí" |
| `te_documents` | Té deltes de documents (perquè la purga busqui documents orfes) |
| `retroces_accio_id` | Operació de retrocés que l'ha desfet |
| `mida` | Bytes del BLOB |
| `dades` (BLOB, nullable) | `RetrocesDades` en JSON compacte comprimit amb gzip (3.4). Null si es va desar a l'emmagatzematge extern (13.2). Camp mapat `dadesBd`: `getDades`/`setDades` decideixen on llegir i escriure; no fer servir mai `dades` en JPQL |
| `fitxer`, `posicio`, `longitud`, `hash` | Ubicació a l'emmagatzematge extern (plugin, 13.0): ruta del `.pack`, posició i longitud de l'entrada i SHA-256. Sense `posicio` = fitxer antic sencer, un per operació (13.2) |

**Estats**

```
            retrocés (selectiu/temporal)              refer
DISPONIBLE ───────────────────────────► RETROCEDIT ─────────► REFET ──► (es pot tornar a retrocedir)
     │                                                           
     └── una compensació falla ──► PARCIAL (es pot reintentar; un administrador forçant omet la compensació)
```

Els estats `DISPONIBLE`, `REFET` i `PARCIAL` són "aplicats" (`RetrocesExecucioHelper.APLICADES`): l'operació encara té efecte i es pot retrocedir.

### 3.4 Contingut del BLOB: `RetrocesDades`

`retroces/RetrocesDades.java`. Es serialitza amb Jackson (`RetrocesHelper.MAPPER`) i es comprimeix amb `RetrocesHelper.comprimir`. Es llegeix amb `descomprimir`, que ignora les propietats desconegudes per compatibilitat endavant.

**Format compacte.** Per reduir el BLOB (un 26% amb les dades de prova, sobretot per la foto del motor):

- Noms curts als camps de `RetrocesDades` (`d`, `m`, `c`, `o`, `mm`, `tn`), d'`OperacioAfectada` (`e`, `r`) i de la foto del motor. Els deltes ja els tenien.
- No s'escriuen els valors per defecte (`NON_DEFAULT`): llistes buides, `false`, null i `elementDesat=true`.
- La foto del motor (`EstatMotorDto`, helium-service-intf, sense Jackson) es configura amb mix-ins a `EstatMotorJson`, registrats a `MAPPER`. Claus: estat `v`, `i`; instància `p`, `d`, `pp`, `pa`, `s`, `a`, `e`, `m`, `t`; multiinstància `a`, `e`, `s`, `b`, `n`, `c`, `i`; instància de multiinstància `x`, `a`, `e`, `el`, `ed`, `f`, `sp`; tasca `id`, `k`, `n`, `u`, `x`, `cu`, `cg`.
- Els noms llargs es continuen acceptant en llegir (`@JsonAlias`), també l'antic `retrocesLogIdAnterior`: la informació desada abans es llegeix igual (prova `RetrocesDadesJsonTest`).
- **No canviar mai un nom curt ja publicat**: les dades desades el fan servir. Un camp nou, amb un nom curt nou.
- Els valors predefinits (`DADA`, `COMPENSABLE`...) i els noms de classe es mantenen sencers: gzip ja els comprimeix i escurçar-los només estalviava un 1%.

```json
{
  "d": [
    {"t":"DADA","p":"12345","c":"import","a":"{\"v\":100,\"t\":\"INTEGER\"}","e":true,"h":"0Qm3x…"},
    {"t":"DADA","p":"12345","k":"67890","c":"observacions","h":"Zt9…"},
    {"t":"DOCUMENT","p":"12345","c":"informe","a":"5501","e":true,"h":"k2L…","d":5530},
    {"t":"DOCUMENT_CONTINGUT","c":"5501","a":"{\"arxiuNom\":\"informe.pdf\",…,\"contingut\":\"JVBERi0…\"}","e":true,"h":"9aB…"},
    {"t":"EXPEDIENT","c":"titol","a":"Títol antic","e":true,"h":"Xy…"}
  ],
  "m": {"v":3,"i":[{"p":"12345","d":"proc:3:777","a":["tascaA"],"e":["12350"],
        "t":[{"id":"67890","k":"tascaA","n":"Revisar","u":"u1","cg":["GRUP"]}]}]},
  "c": [
    {"origen":"HANDLER","mode":"COMPENSABLE","estat":"PENDENT","clau":"3f1c…","data":1733400000000,
     "classe":"es.caib.helium.disseny.handler.PortasignaturesHandler","nom":"enviarFirma","processInstanceId":"12345",
     "definicioProcesId":42,"parametres":{"documentCodi":"informe"},"dades":{"documentId":"5530"}}
  ],
  "o": [ {"id":901,"e":"DISPONIBLE"} ],
  "mm": true,
  "tn": {"67890":"70001"}
}
```

Les tres últimes propietats només hi són a les operacions de retrocés i de refer.

#### `RetrocesDelta`

Els noms són d'una lletra perquè n'hi pot haver molts. Els defineix `@JsonInclude(NON_DEFAULT)`. La clau d'un element és `t|p|k|c` (`RetrocesDelta.clau`): dins una operació, **el primer delta d'un element guanya**, perquè el que interessa és el valor d'abans de l'operació.

| Camp | Significat |
| --- | --- |
| `t` | Tipus: `DADA`, `DOCUMENT`, `DOCUMENT_CONTINGUT`, `EXPEDIENT` |
| `p` | Instància de procés (null a `DOCUMENT_CONTINGUT` i `EXPEDIENT`) |
| `k` | Instància de tasca, si l'element és de les dades o documents d'una tasca |
| `c` | Codi: variable, document, nom del camp de l'expedient o, a `DOCUMENT_CONTINGUT`, l'id del `DocumentStore` |
| `a` | Valor anterior (format segons el tipus, taula següent). Null si no existia o si no es pot restaurar |
| `e` | Existia abans de l'operació |
| `h` | Hash del valor que **va deixar** l'operació. Serveix per detectar conflictes i per saber el valor posterior al detall |
| `nr` | No restaurable: valor massa gran, o contingut a l'Arxiu o massa gran |
| `d` | Només `DOCUMENT`: `DocumentStore` que va deixar l'operació. Serveix perquè la purga trobi els documents orfes |

| Tipus | Format de `a` | Valor actual comparat amb `h` |
| --- | --- | --- |
| `DADA` | El `DadesValor` de la variable en JSON (`{"v": valor, "t": tipus}`), tal com és a `hel_expedient_dades`. `"null"` (text) si la variable hi era amb valor nul. `a` null amb `e=false` si no hi era | `ExpedientDadaHelper.getDadaJson` |
| `DOCUMENT` | Id del `DocumentStore` enllaçat abans (en text) | Id del `DocumentStore` enllaçat ara |
| `DOCUMENT_CONTINGUT` | JSON de `RetrocesHelper.metadadesDocument`: dates en ms, `adjuntTitol`, `arxiuNom`, `signat`, `documentValid`, `documentError`, camps NTI i `contingut` en Base64 si és a la base de dades | Empremta `dataModificacio\|arxiuNom\|mida\|signat` (`empremtaDocument`) |
| `EXPEDIENT` | Text: dates en ms (`dataInici`), id de l'estat (`estat`), codi de la unitat (`unitatOrganitzativa`) i la resta tal qual | `RetrocesHelper.campsExpedient` |

**Hash** (`RetrocesHelper.hash`): els 22 primers caràcters del SHA-256 en Base64. Un valor null dona `"-"`. No és un control de seguretat, només d'igualtat.

**Camps de l'expedient capturats** (`RetrocesHelper.campsExpedient`): `numero`, `titol`, `responsableCodi`, `dataInici`, `comentari`, `estat`, `estatsPrevis`, `unitatOrganitzativa`, `geoPosX`, `geoPosY`, `geoReferencia`, `grupCodi`, `infoAturat` i `dataFi`.

- `estatsPrevis` és la pila d'estats anteriors dels expedients per estats: ids separats per comes, que fa servir el botó de tornar a l'estat anterior. Es restaura amb l'`estat` perquè la pila no quedi desquadrada (cas 5.18).
- **`dataFi` no es restaura**: el seu canvi fa l'operació bloquejant (vegeu el cas 5.9).

#### `EstatMotorDto` (foto del motor)

`logic/intf/bpmn/EstatMotorDto` (helium-service-intf, neutral respecte del motor):

- una `Instancia` per instància en curs, començant per l'arrel i baixant pels subprocessos, amb:
  - `processInstanceId`, `processDefinitionId`;
  - `pareProcessInstanceId` i `pareActivitatId`, si és un subprocés;
  - `suspesa`;
  - `activitats`: les activitats on esperen els fluxos, amb repeticions;
  - `tasques`: per a cada una, `taskId`, `taskDefinitionKey`, `nom`, `assignee`, `candidatsUsuaris` i `candidatsGrups`.
- Es fa a `EstatMotorFlowable.foto` (helium-flowable). Els fluxos en espera són les fulles de l'arbre d'execucions. Les execucions d'events de frontera i d'inici de subprocessos d'event no compten (Flowable les torna a crear).

#### `RetrocesCompensacio` (efectes externs)

| Camp | Significat |
| --- | --- |
| `origen` | `HANDLER` o `SCRIPT` (acció de tipus script) |
| `mode` | `COMPENSABLE`, `NO_RETROCEDIBLE` o `DESCONEGUT` (3.4.1) |
| `estat` | `PENDENT`, `EXECUTADA`, `ERROR` o `OMESA` |
| `clau` | UUID per execució: clau d'idempotència que rep el handler i que no canvia entre reintents |
| `data` | Quan es va executar el handler |
| `classe` | Classe declarada del handler. Pot ser una interfície de helium-disseny, que es resol a la implementació |
| `nom` | Activitat BPMN o codi de l'acció |
| `processInstanceId`, `definicioProcesId` | On cercar els handlers propis: la mateixa versió de la definició |
| `accioId` | Acció de l'script de retrocés |
| `parametres` | Paràmetres del handler **ja avaluats**, en text. Només en `COMPENSABLE` |
| `dades` | El que el handler va desar amb `HeliumApi.setDadaRetroces`. Només en `COMPENSABLE` |
| `error`, `usuari`, `dataCompensacio` | Resultat del darrer intent |

##### 3.4.1 Mode d'un handler (`RetrocesHelper.modeHandler`)

| La classe del handler... | Mode | Efecte |
| --- | --- | --- |
| implementa `HeliumBpmnHandlerRetrocedible` | `COMPENSABLE` | Es desa la compensació amb paràmetres i dades |
| té `@HeliumRetroces(NO_RETROCEDIBLE)` | `NO_RETROCEDIBLE` | Es desa (per mostrar-la) i l'operació passa a ser bloquejant |
| té `@HeliumRetroces(SENSE_EFECTES_EXTERNS)` | — | No es desa res |
| no declara res (o la classe no es resol) | `DESCONEGUT` | Es desa i la previsualització en mostra un avís (decisió D4) |

Els scripts d'acció són `COMPENSABLE` si l'acció té `scriptRetroces`, i `DESCONEGUT` si no en té.

### 3.5 Altres taules

- **`hel_auditoria_cadena`** (`AuditoriaCadena`). Clau: la cadena (`X<expedient>`, `T<tipus>`, `N<entorn>`, `G`). Columnes:
  - `ordre` i `hash`: darrer segell;
  - `data_segell`;
  - `ordre_purgat`: fins on s'ha purgat legítimament;
  - `verificat_data`, `verificat_ok` i `verificat_error`.
- **`hel_auditoria_consulta`** (`AuditoriaConsulta`). Columnes: `data`, `usuari`, `expedient_id` (sense FK), `expedient_tipus_id`, `entorn_id`, `expedient_numero`, `element` (`AuditoriaConsultaElementEnumDto`: EXPEDIENT, DADES, DOCUMENTS, DOCUMENT, TASCA, INTERESSATS, REGISTRE), `element_id`, `descripcio` i `origen`. No forma part de cap cadena de segells.
- **Auditoria arxivada** (13.4). Dues formes:
  - **blocs** (actual): `hel_auditoria_bloc` (`AuditoriaBloc`): tipus (`OPERACIONS` o `CONSULTES`), expedient, tipus d'expedient, rang de dates i d'ids, nombre de files, SHA-256, `fitxer`/`posicio`/`longitud` dins un segment o `contingut` (BD), `data_arxivat` i manifest. A `hel_expedient`, `auditoria_data_arxivat` marca que l'expedient en té;
  - **document intern** (anterior, només es llegeix): un `DocumentStore` amb `processInstanceId = "AUDITORIA:<expedientId>"`, codi `__auditoria__` i nom `auditoria-<id>.jsonl.gz`, i a `hel_expedient` `auditoria_document_id`, `auditoria_hash` i `auditoria_operacions`.
  - En tots dos casos el contingut és una línia JSON per fila (`AuditoriaArxiuHelper.Fila`: tots els camps de 3.1, inclosos els del segell), comprimit amb gzip.
- **`hel_auditoria_manifest`** (`AuditoriaManifest`). Un per dia tancat (o més, fins a 1000 blocs cadascun): data, nombre de blocs, hash, hash del manifest anterior (cadena global), fitxer o contingut i signatura (13.5).
- **`hel_retroces_document`** (`RetrocesDocument`). Una fila per versió d'un document conservada per al retrocés (13.3).
- **`hel_auditoria_resum`** (`AuditoriaResum`). Una fila per expedient i usuari: primera i darrera data, nombre d'operacions i `categories` (`CATEGORIA=n,...`).
- **`hel_retroces_purga`** (`RetrocesPurga`). Una fila per tasca amb bloqueig: `RETROCES` (purga) i `SEGELL` (segellat). Columnes: node, inici, fi, comptadors i error. El bloqueig caduca: 12 h la purga i 30 min el segellat.
- **`hel_parametre`** (globals) i **`hel_expedient_tipus_param`** (per tipus: `expedient_tipus_id`, `codi`, `valor`). Codis a l'annex A.

---

## 4. Cicle de vida d'una operació

Classes: `retroces/OperacioContext`, `retroces/OperacioExpedient` i `retroces/RetrocesHelper`.

### 4.1 Obrir

#### La idea

Una acció de l'usuari (completar una tasca, modificar una dada, executar una acció…) pot provocar molts canvis petits: diverses dades, documents, camps de l'expedient, handlers executats pel motor. Per poder-la desfer després com un tot, cal agrupar tots aquests canvis sota un mateix paraigua: l'**operació**.

Helium fa servir la **transacció de base de dades** com a frontera natural d'aquest paraigua: tot el que passa a un expedient dins una mateixa transacció és una sola operació. Si la transacció es confirma, l'operació es desa; si es desfà, els canvis no han existit mai i només queda constància de l'intent fallit (4.5).

Una transacció pot tocar més d'un expedient (per exemple, una relació entre expedients o un handler que en modifica un altre). Per això el que es lliga a la transacció no és una operació sinó un **context** (`OperacioContext`) que conté **una operació per expedient** (`OperacioExpedient`, indexades per l'id de l'expedient).

#### Qui obre l'operació

Ningú no l'obre explícitament al començament del servei. S'obre **de manera mandrosa**: el primer cop que, dins la transacció, algú necessita l'operació d'un expedient, la demana a `RetrocesHelper.operacio(expedient)`. Aquest mètode retorna la que ja existeix o, si és la primera vegada, la crea.

Els punts que la demanen són precisament els que detecten que l'expedient canvia:

- `desarAccio`, quan s'escriu una fila d'auditoria (4.2);
- els avisos de captura `dadaModificada`, `documentEnllacModificat` i `documentContingutModificat` (4.3);
- `handlerExecutat` i `scriptExecutat`, quan s'ha executat codi del dissenyador;
- `obrirOperacio`, que no fa res més que cridar `operacio`. L'invoca `ExpedientHelper.crearHeliumApi` abans de donar una `HeliumApi` a un handler. Així, si el handler modifica camps de l'expedient sense passar per cap dels punts anteriors (cas típic: un timer que s'executa sense cap acció d'usuari), la foto dels camps (vegeu més avall) ja s'ha fet amb els valors d'abans.

En un flux normal, doncs, la primera crida acostuma a ser `desarAccio` (per això la fila d'auditoria s'ha d'escriure abans de fer la feina, 4.6).

#### Quan no s'obre cap operació

`operacio` retorna `null` (i, per tant, no es captura res) si:

- el tipus d'expedient té l'auditoria desactivada (`RetrocesConfig.isAuditoriaActiva`). Sense auditoria tampoc no hi pot haver retrocés;
- no hi ha cap transacció activa, o és de només lectura (`@Transactional(readOnly = true)`): una lectura no modifica res;
- el context ja està tancat: la transacció ja ha passat per `beforeCommit` (4.4) i qualsevol canvi posterior arriba massa tard per capturar-lo.

Qui crida `operacio` ha de tolerar el `null` i, simplement, no capturar.

#### Com es lliga el context a la transacció

Spring permet associar objectes a la transacció en curs a través de `TransactionSynchronizationManager`. `OperacioContext.obtenir` en fa dues coses:

1. el desa com a **recurs** de la transacció (`bindResource`), amb una clau pròpia. Qualsevol codi que s'executi dins la mateixa transacció, sigui al servei, a un helper o a un handler cridat pel motor, el troba amb `getResource`, sense haver-lo de passar com a paràmetre;
2. el registra com a **sincronització** (`registerSynchronization`). Això fa que Spring li avisi dels moments clau de la transacció:
   - `beforeCommit`: just abans de confirmar, quan encara es pot escriure a la BD. Aquí es tanca l'operació i es desa (4.4);
   - `afterCompletion`: un cop acabada, confirmada o desfeta. Aquí es desvincula el context i, si s'ha desfet, s'escriu la fila d'error (4.5).

#### Transaccions niades (REQUIRES_NEW)

Alguns mètodes obren una transacció nova mentre n'hi ha una altra en curs (`Propagation.REQUIRES_NEW`): per exemple, per desar alguna cosa que s'ha de conservar encara que la transacció de fora falli. Spring suspèn la transacció exterior i, en suspendre-la, crida `suspend()` de les seves sincronitzacions. `OperacioContext.suspend` desvincula el context; quan la transacció interior acaba, `resume` el torna a vincular.

Conseqüència: dins la transacció interior `getResource` no troba el context de fora, se'n crea un de nou, i els canvis que s'hi fan formen **una operació pròpia**, independent, que es confirma o es desfà amb la transacció interior. No penja de l'operació exterior. És el comportament correcte: si la transacció exterior es desfà, els canvis de la interior continuen a la BD i, per tant, han de tenir la seva pròpia informació de retrocés.

#### Què es guarda en crear l'operació (`crearOperacio`)

Abans de res, `crearOperacio` comprova que cap altre fil o node no estigui retrocedint aquest expedient (`RetrocesEnCursHelper.comprovar`). Si n'hi ha un, llança `ValidacioException` i la transacció de l'usuari falla: no es pot modificar un expedient mentre se'n desfà una operació.

Després crea l'`OperacioExpedient` i hi desa tot el que caldrà en confirmar-la, perquè en aquell moment el valor podria ser diferent o costós d'obtenir:

- **dades de l'expedient** que es copiaran a les files d'auditoria (tipus, entorn, número, instància de procés arrel);
- **la configuració efectiva del tipus**, fixada per a tota l'operació encara que algú la canviï mentrestant: si el retrocés és actiu, les mides màximes de valors i documents (`VALOR_MAX_BYTES`, `DOCUMENT_MAX_BYTES`) i si l'auditoria desa els valors (`AUDITORIA_VALORS`);
- **l'origen** (UI, API interna, massiu, distribució o sistema) i l'execució massiva, llegits del ThreadLocal `OrigenOperacio` (5.16);
- **la foto dels camps de l'expedient** (`campsExpedient`): número, títol, responsable, data d'inici, comentari, estat i estats previs, unitat organitzativa, georeferència, data de fi…, tal com són *abans* de cap canvi. Els camps de l'expedient no avisen quan es modifiquen (són simples `set` a l'entitat), així que en confirmar l'operació es comparen amb aquesta foto per saber què ha canviat (4.4, pas 2). Per això és tan important que l'operació s'obri abans de tocar-los.

### 4.2 Fila d'auditoria

#### Per a què serveix

Cada acció que fa algú sobre un expedient (iniciar-lo, completar una tasca, modificar una dada, adjuntar un document…) deixa una fila a `hel_auditoria_accio`. És el que després es veu a la pestanya Registre i a `/auditoria`: qui ha fet què, quan i des d'on. Els serveis no escriuen la fila directament: criden `AuditoriaAccioHelper.registrarAccioExpedient`, `registrarAccioTasca` o `registrarAccioProces`, que construeixen l'entitat `AuditoriaAccio` i la passen a `RetrocesHelper.desarAccio`. Aquest mètode és l'únic punt on es desen les files, i és on es lliguen amb l'operació.

#### Arrel i accions incloses

Dins una mateixa operació hi pot haver diverses files. Per exemple, completar una tasca escriu `TASCA_COMPLETAR`, però el handler que s'executa a continuació pot escriure'n d'altres (adjuntar un document, canviar l'estat…). Totes formen part de la mateixa acció de l'usuari, i el retrocés les ha de desfer juntes.

Per representar-ho:

- la **primera** fila que es desa per a l'expedient dins la transacció passa a ser l'**arrel** de l'operació. És la que representa l'acció de l'usuari, la que es mostra a la pestanya Registre i a la qual s'associa la informació de retrocés (`hel_retroces_operacio.accio_id`);
- les **següents** són **accions incloses**: es desen amb `operacio_pare_id` = id de l'arrel i a la pestanya Registre apareixen dins l'operació, desplegables.

Per això importa l'ordre (4.6): si un servei escrivís la seva fila *després* de cridar un helper que també n'escriu una, l'arrel seria la del helper i l'acció de l'usuari quedaria com a inclosa.

#### Què fa `desarAccio`, pas a pas

1. Si el tipus d'expedient té l'auditoria desactivada, **no desa res** i retorna la mateixa entitat sense persistir (qui crida pot continuar treballant-hi sense efecte).
2. Obté l'operació de l'expedient (`operacio`, 4.1). Si és la primera crida de la transacció, aquí és on es crea l'operació i es fa la foto dels camps.
3. Omple els camps comuns que els serveis no han de calcular:
   - la **categoria** (expedient, tasca, document…, deduïda del tipus d'acció);
   - l'**origen** i l'**execució massiva**, presos de l'operació;
   - el **resultat** `OK` (si la transacció falla, aquesta fila desapareix i se n'escriu una altra amb `ERROR`, 4.5);
   - el **tipus, l'entorn i el número de l'expedient**, copiats a la fila (desnormalitzats) perquè les consultes transversals no hagin de fer joins i perquè la fila continuï sent llegible quan l'expedient s'esborri.
4. Si l'operació ja té arrel, posa `operacio_pare_id`.
5. Desa la fila. Si era la primera, queda com a arrel; si no, s'afegeix a la llista d'accions de l'operació.
6. **Foto del motor.** Si la fila és l'arrel, el retrocés és actiu i el tipus d'acció és `TASCA_COMPLETAR`, `EXPEDIENT_RETROCEDIR_TASQUES` o `EXPEDIENT_REFER` (conjunt `AMB_FOTO_MOTOR`), demana al motor l'estat actual del procés (`WorkflowEngineApi.getEstatMotor`: activitats on és cada flux, tasques obertes, multiinstàncies, subprocessos) i el desa a l'operació. Es fa en aquest moment perquè és *abans* que el motor avanci: és el punt on caldrà tornar en un retrocés temporal (6.3). Si la foto falla, només s'escriu un avís al log; l'operació continua sense foto.

### 4.3 Captura

#### La idea: desar el valor d'abans

Per poder desfer un canvi cal saber quin valor hi havia abans. Helium no compara l'expedient sencer abans i després (seria massa car): són els helpers que modifiquen les dades els que **avisen** `RetrocesHelper` just quan fan el canvi, passant-li el valor anterior. Cada avís produeix un **delta** (`RetrocesDelta`, 3.4): «a l'element X hi havia el valor A».

Els helpers que avisen són els únics punts per on es modifiquen aquestes dades (`ExpedientDadaHelper`, `ExpedientDocumentHelper`, `DocumentHelper`). Per això **qualsevol codi nou que modifiqui dades o documents ha de passar per ells**: si escriu directament al repositori, el canvi no es captura i el retrocés no el podrà desfer.

#### Un delta per element, no per canvi

Dins una operació, el mateix element es pot modificar diverses vegades (un handler que escriu una variable tres cops). Només interessa el valor **d'abans de tota l'operació**, així que els deltes es guarden en un mapa per clau (tipus + instància de procés + tasca + codi):

- el **primer** avís d'un element crea el delta i hi desa el valor anterior (`a`) i si l'element existia (`e`);
- els avisos **següents** no toquen el valor anterior, només actualitzen el hash del valor nou (`h`).

En confirmar (4.4), si el valor final és igual a l'inicial, el delta es descarta: per a l'usuari no ha canviat res.

El hash `h` (el que deixa l'operació) serveix després per detectar **conflictes**: si en retrocedir el valor actual ja no té aquest hash, algú l'ha modificat després i desfer l'operació trepitjaria aquell canvi (6.1).

#### Retrocés inactiu: només el resum

Si el tipus no té retrocés però sí auditoria, els avisos només anoten els **codis** de les dades i documents tocats, per escriure el resum de canvis de la fila arrel (`resum_canvis`, 3.2). No es desa cap valor.

#### Els avisos, un per un

**`dadaModificada(expedient, procés, tasca, codi, anterior, nou)`**, des d'`ExpedientDadaHelper` (desar, esborrar, restaurar dades de procés o de tasca). Els valors arriben en JSON.

- Si `anterior` i `nou` són iguals, l'avís s'ignora.
- Si el valor anterior és més llarg que `VALOR_MAX_BYTES` (es compten caràcters del JSON), no es desa: el delta queda marcat `nr` (no restaurable) i en retrocedir s'avisarà que aquell valor no es pot recuperar. Amb l'emmagatzematge en fitxers (`RETROCES_FITXERS`) aquest límit no s'aplica.
- Si el paràmetre `AUDITORIA_VALORS` és actiu, també es desen els valors vell i nou resumits per mostrar-los a l'auditoria (excepte les dades «No retrocedir valor», que només hi surten pel nom).

**`documentEnllacModificat(expedient, procés, tasca, codi, idAnterior)`**, des d'`ExpedientDocumentHelper`. Un document de l'expedient té dues parts: l'**enllaç** (quin document hi ha a la posició `codi` d'un procés o tasca, `hel_expedient_document`) i el **document** pròpiament dit (metadades i contingut, `hel_document_store`). Aquest avís captura l'enllaç: s'ha de cridar **abans** d'enllaçar, substituir o desenllaçar, i rep l'id del document que hi havia (null si no n'hi havia cap). Desfer-lo vol dir tornar a enllaçar aquell document.

**`documentContingutModificat(expedient, documentStore)`**, des de `DocumentHelper.actualitzarDocument`, **abans** de modificar metadades o contingut d'un document existent. Desa l'estat anterior del document en JSON (`estatAnteriorDocument`):

- document de l'Arxiu: amb el paràmetre `ARXIU_VERSIONAT`, només la versió actual de l'Arxiu; sense, el contingut descarregat;
- document a la BD: el contingut, si no supera `DOCUMENT_MAX_BYTES` (sense límit amb `RETROCES_FITXERS`);
- documents signats, registrats o notificats: no es desen mai (el contingut ja s'ha fet servir fora de Helium) i el delta queda `nr`.

Cada versió conservada genera també una fila a `HEL_RETROCES_DOCUMENT` en confirmar (vegeu 13).

**`conservarDocumentEsborrat(expedient, documentStore)`**, des de l'esborrat d'un document, **després** de desar la fila d'auditoria de l'esborrat. Amb el retrocés actiu, esborrar un document normalment només el desenllaça (l'enllaç desapareix, però el `DocumentStore` es conserva perquè el retrocés el pugui tornar a enllaçar). Aquest mètode decideix si es pot conservar: sí si és a l'Arxiu (no ocupa espai a la BD) o el contingut no supera `DOCUMENT_MAX_BYTES`. Si no, marca `nr` el delta de l'enllaç (`OperacioExpedient.marcarDocumentNoConservat`) i el document s'esborra de debò. Els documents conservats que ja no referencia cap operació els esborra la purga (8.1).

**`handlerExecutat(...)` / `scriptExecutat(...)`**, des de l'adaptador del motor i de les accions, després d'executar codi del dissenyador. Aquest codi pot tenir **efectes fora de Helium** (enviar una notificació, registrar una entrada) que cap delta no pot desfer. Segons com estigui declarat el handler (3.4.1), s'afegeix a l'operació una `RetrocesCompensacio` (el codi que el desfarà), es marca l'operació com a **bloquejant** (`NO_RETROCEDIBLE`: no es podrà retrocedir sense forçar) o s'anota com a efecte desconegut (en retrocedir se n'avisarà).

**Camps de l'expedient** (títol, estat, responsable…): no avisen, perquè es modifiquen amb simples `set` a l'entitat. Es detecten en confirmar comparant amb la foto feta en obrir l'operació (4.1 i 4.4).

### 4.4 Confirmar (`beforeCommit` → `RetrocesHelper.tancar`)

#### Quan i per què en aquest moment

Just abans que la transacció es confirmi, Spring crida `beforeCommit` de les sincronitzacions registrades. `OperacioContext` marca el context com a **tancat** i crida `RetrocesHelper.tancar`, que desa cada operació del context.

Es fa en aquest moment per dos motius:

- és l'últim punt en què ja s'han fet tots els canvis de la transacció i encara es pot escriure a la BD **dins la mateixa transacció**. Les files d'auditoria i de retrocés es confirmen, doncs, juntament amb els canvis que descriuen: o tot o res;
- fins aquí no se sap el valor final de cada element (necessari per descartar els deltes sense canvi i per calcular els hashes).

#### Què fa per a cada operació

1. **Expedient esborrat.** Si l'expedient ja no existeix (s'ha esborrat dins la mateixa transacció), no es desa res: no té sentit retrocedir un expedient que no hi és. L'esborrat té la seva pròpia fila d'auditoria (5.15).
2. **Camps de l'expedient.** Compara els valors actuals amb la foto de l'obertura. Per a cada camp que ha canviat:
   - si és la **data de fi** (s'ha finalitzat l'expedient), no se'n fa delta: finalitzar no es desfà restaurant un camp, sinó desfinalitzant. L'operació es marca **bloquejant**, excepte quan la finalització la provoca el procés principal arribant al seu event de fi, que el retrocés temporal sí que sap desfer reactivant el procés (`finalitzacioReversible`, 5.9);
   - qualsevol altre camp, amb el retrocés actiu, genera un delta `EXPEDIENT` amb el valor anterior.
3. **Completar els deltes** (`completarDeltes`, només amb retrocés actiu):
   - per als enllaços de documents, mira quin document ha quedat enllaçat, en desa l'id (`d`, el fa servir la purga per saber quins documents són orfes) i el hash;
   - per als continguts de documents, calcula el hash del que ha quedat;
   - **descarta** els deltes en què el valor final és igual a l'inicial;
   - **descarta** els deltes de dades i documents marcats **«No retrocedir valor»** (`Camp.ignored` / `Document.ignored`, cercats a la definició de procés de la instància o, als tipus amb variables pròpies o per estats, al tipus). Aquests elements no es restauren mai.
4. **Operació sense arrel.** Si no s'ha escrit cap fila d'auditoria però hi ha canvis, és que l'expedient s'ha modificat sense cap acció d'usuari: un timer, un job asíncron, un missatge rebut pel motor. Es crea una arrel `PROCES_EXECUCIO_AUTOMATICA` perquè el canvi quedi auditat i es pugui retrocedir. Si no hi ha canvis, no es desa res.
5. **Resum de canvis.** Escriu a l'arrel el text `resum_canvis` (3.2) amb els codis de les dades, documents i camps tocats (i, amb `AUDITORIA_VALORS`, els valors). És el que es mostra a la columna de canvis de la pestanya Registre.
6. **Punts de retrocés.** Si un handler ha marcat un punt de retrocés durant l'operació (`ExpedientPuntRetrocesHandler`), ara que ja hi ha arrel es desa a `hel_retroces_punt`, ancorat a aquesta operació.
7. **Informació de retrocés.** Si el retrocés és actiu i hi ha alguna cosa a desar (deltes, foto del motor, compensacions, informació d'un retrocés o refer, o l'operació és bloquejant), s'empaqueta tot en un objecte `RetrocesDades`, es converteix a JSON compacte, es comprimeix amb gzip i s'insereix una fila a `hel_retroces_operacio` (3.3) lligada a l'arrel. Alguns camps de la fila es calculen aquí per poder filtrar sense obrir el BLOB:
   - `bloquejant`: l'operació no es pot retrocedir sense forçar;
   - `temporal`: té foto del motor i l'arrel és `TASCA_COMPLETAR`, és a dir, s'hi pot «retrocedir fins aquí»;
   - `te_documents`: té deltes de documents (la purga n'ha de revisar els orfes).

   Després es desen les versions de documents conservades (`HEL_RETROCES_DOCUMENT`).
8. **Mètriques.** El temps de tot el procés va al temporitzador `RetrocesHelper.captura`, i la mida del BLOB als histogrames `RetrocesHelper.bytes` i `RetrocesHelper.bytes.<codi del tipus>`, per vigilar quant ocupa la informació de retrocés.

#### Si falla

Qualsevol excepció d'aquest pas es captura i només s'escriu al log de l'aplicació. **No desfà la transacció de l'usuari**: és preferible que l'acció de l'usuari es completi sense informació de retrocés que no pas que falli per culpa de l'auditoria. La conseqüència és que aquella operació no es podrà retrocedir.

Un cop tancat, el context ja no accepta més canvis: si algun codi (un altre `beforeCommit` posterior, per exemple) modifiqués l'expedient, `operacio` retornaria `null` i el canvi no es capturaria.

### 4.5 Desfer (`afterCompletion(STATUS_ROLLED_BACK)` → `registrarErrors`)

#### El problema

Si la transacció de l'usuari falla i es desfà, també es desfan les files d'auditoria que s'hi havien escrit. Sense res més, un intent fallit no deixaria cap rastre. Però saber que algú ho ha intentat i ha fallat és informació d'auditoria valuosa (per exemple, un error en enviar a signar).

#### La solució

Quan la transacció acaba, Spring crida `afterCompletion`. Si l'estat és `STATUS_ROLLED_BACK`, `OperacioContext` crida `RetrocesHelper.registrarErrors`, que per a cada operació **que havia arribat a escriure la seva arrel** obre una **transacció nova** (`REQUIRES_NEW`, la de l'usuari ja no existeix) i hi desa una còpia de la fila arrel (mateix tipus d'acció, usuari, paràmetres, origen, tipus, entorn i número) amb:

- `resultat = ERROR`;
- `error`: el missatge de l'excepció que l'ha provocat, si se n'ha desat cap amb `marcarError`, o el text genèric «L'operació no s'ha pogut completar i s'han desfet els canvis.».

No es desa cap informació de retrocés: els canvis s'han desfet i no hi ha res a retrocedir. Les accions incloses tampoc no es copien. Si el registre de l'error també falla, només s'escriu un avís al log.

#### D'on surt el missatge d'error

`AuditoriaAspecte.error` és un aspecte `@AfterThrowing` sobre tots els mètodes públics dels serveis (`logic.service`). Quan un servei llança una excepció, crida `RetrocesHelper.marcarError` amb el missatge, que el desa a les operacions obertes. Com que les excepcions travessen diversos serveis niats, l'aspecte s'executa diverses vegades; es conserva **el primer** missatge, el del servei més intern, que és el més concret.

Perquè l'aspecte trobi les operacions, s'ha d'executar **dins** la transacció, és a dir, abans que la gestió de transaccions de Spring la desfaci. Ho garanteix l'ordre dels aspectes: `TransaccionsConfig` fixa el de les transaccions a `LOWEST_PRECEDENCE - 100` (més extern) i `AuditoriaAspecte` té `LOWEST_PRECEDENCE` (més intern).

### 4.6 Regles d'ordre per als serveis

Del funcionament anterior se'n desprenen tres regles que ha de complir qualsevol servei que modifiqui un expedient. Si no es compleixen, el sistema no falla, però l'auditoria o el retrocés queden malament de manera silenciosa.

1. **Escriure la fila d'auditoria abans de fer la feina.**
   - Si el servei falla abans d'escriure-la, l'operació no té arrel i, segons 4.5, l'intent fallit no queda registrat enlloc.
   - Si un helper cridat abans escriu la seva pròpia fila, aquella passa a ser l'arrel i l'acció de l'usuari queda com a inclosa (4.2).
2. **Abans de modificar camps de l'expedient.** La foto dels camps es fa quan s'obre l'operació (4.1), normalment en escriure la fila d'auditoria. Si el servei modifica un camp abans, la foto ja conté el valor nou i el canvi no es detecta. Per exemple, `ExpedientHelper.update` desa el log abans de fer els `set` a l'entitat, i `ExpedientHelper.estatCanviar` escriu `EXPEDIENT_ESTAT_CANVIAR` abans d'executar les accions i canviar l'estat.
3. **Abans de moure el motor.** La foto del motor es fa en desar l'arrel (4.2) i ha de reflectir l'estat d'abans de l'acció. Per exemple, `TascaServiceImpl.completar` desa `TASCA_COMPLETAR` abans de `mouDadesDocumentsAProcess` i `endTaskInstance`; si ho fes després, la foto ja tindria la tasca completada i el retrocés temporal tornaria a un punt equivocat.

---

## 5. Casos d'ús

La secció 4 explica el mecanisme general (obrir l'operació, capturar, confirmar). Aquesta secció el baixa a cada funcionalitat de Helium: per a cada cas, què el desencadena, des de quina classe es fa la crida, què es guarda a cada taula i com es desfà. És la secció que cal consultar quan es toca una d'aquestes funcionalitats, per saber què s'ha de mantenir perquè el retrocés i l'auditoria continuïn funcionant.

Notació:

- **Auditoria**: les files de `hel_auditoria_accio`. Sempre que el tipus tingui "Amb auditoria".
- **Retrocés**: el contingut del BLOB de `hel_retroces_operacio` (els deltes, la foto del motor i les compensacions de la secció 3.4). Només si el tipus té "Amb retroacció" i el paràmetre `ACTIU`.
- Als deltes: `e` = l'element existia abans de l'operació; `h` = hash del valor que l'operació va deixar (serveix per detectar si algú l'ha tornat a canviar); `p` = instància de procés; `k` = tasca; `d` = document que l'operació va deixar enllaçat; `nr` = no restaurable. El detall és a 3.4.

Una idea que travessa tots els casos: **el servei no ha de fer res especial per al retrocés**. Si modifica dades, documents o camps de l'expedient a través dels helpers habituals (`ExpedientDadaHelper`, `ExpedientDocumentHelper`, `DocumentHelper`, les entitats), la captura és automàtica. El que el servei sí ha de fer és escriure la seva fila d'auditoria (4.6).

### 5.1 Modificar, crear o esborrar una dada de l'expedient

- **Des d'on.** Pestanya Dades → `ExpedientDadaServiceImpl.create` / `update` / `delete`, o `AnotacioHelper.dadaCreate` / `dadaUpdate` (Distribució).
- **Crides.** El servei escriu `PROCES_VARIABLE_CREAR` / `_MODIFICAR` / `_ESBORRAR`. Després, `ExpedientDadaHelper.setDada` / `setDades` / `deleteDada` → `notificarCanvi` → `RetrocesHelper.dadaModificada`.
- **Auditoria.** Una fila arrel amb `resum_canvis = "Dades: codi"` (més els valors, si `AUDITORIA_VALORS`).
- **Retrocés.** Delta `DADA` (`p` = instància de procés, sense `k`), amb el `DadesValor` anterior. Crear → `e=false`; esborrar → `e=true` i `h="-"`.
- **Com es retrocedeix.** `ExpedientDadaHelper.restaurarDadaJson`:
  - amb `e=false`, s'elimina la variable;
  - amb `e=true`, es torna a posar el JSON (o el valor nul).

  La restauració també passa per `notificarCanvi`, de manera que el retrocés té els seus propis deltes i es pot refer.
- **Conflicte.** Si el valor actual no té el hash `h` (algú l'ha tornat a canviar), la previsualització el marca com a conflicte i només es restaura forçant.

### 5.2 Desar, validar o restaurar el formulari d'una tasca

- **Des d'on.** `TascaServiceImpl.guardar` / `validar` / `restaurar` (`TASCA_FORM_GUARDAR` / `_VALIDAR` / `_RESTAURAR`).
- **Retrocés.** Deltes `DADA` amb `k` = id de la tasca. Les dades de formulari es desen a la fila de `hel_expedient_dades` de la tasca (`task_id`).
- **Com es retrocedeix.** Com 5.1, sobre la fila de la tasca. Si la tasca ja no existeix (s'ha completat), cal un retrocés temporal (5.4), que la torna a crear i hi copia les dades.

### 5.3 Documents: adjuntar, generar, modificar i esborrar

| Acció | Des d'on | Auditoria | Retrocés |
| --- | --- | --- | --- |
| Adjuntar o afegir | `ExpedientDocumentServiceImpl.create` | `PROCES_DOCUMENT_ADJUNTAR` / `_AFEGIR`, descripció = títol de l'adjunt o codi | Delta `DOCUMENT` (anterior: cap o el document substituït; `d` = el nou) |
| Modificar (metadades o contingut) | `ExpedientDocumentServiceImpl.update` → `DocumentHelper.actualitzarDocument` | `PROCES_DOCUMENT_MODIFICAR` | Delta `DOCUMENT_CONTINGUT` amb les metadades i, el primer cop que l'operació en canvia el contingut, la versió anterior (vegeu més avall) |
| Esborrar | `ExpedientDocumentServiceImpl.delete`, `TascaServiceImpl.esborrarDocument` → `DocumentHelper.esborrarDocument` | `PROCES_DOCUMENT_ESBORRAR` / `TASCA_DOCUMENT_ESBORRAR` (escrit **abans** d'esborrar) | Delta `DOCUMENT` amb l'id esborrat. **Esborrat lògic:** amb el retrocés actiu, el `DocumentStore` no s'esborra, només el seu enllaç (`hel_expedient_document`), si és a l'Arxiu o no supera `DOCUMENT_MAX_BYTES`. Si el supera, s'esborra físicament i el delta queda `nr` (la previsualització el mostra com a no restaurable) |
| Firmar, Portafirmes, esborrar signatura | `processarFirmaClient`, `PortasignaturesServiceImpl`, `ExpedientServiceImpl.deleteSignatura` | `PROCES_DOCUMENT_FIRMAR` / `_PORTAFIRMES` / `_SIGNATURA_ESBORRAR` | Segons el que canviïn (normalment `DOCUMENT_CONTINGUT`) |
| Document de tasca | `TascaServiceImpl.guardarDocumentTasca` | `TASCA_DOCUMENT_AFEGIR` / `_MODIFICAR` | Delta `DOCUMENT` amb `k` |

- **Punts de captura:**
  - `ExpedientDocumentHelper.setDocument` (upsert), `delete`, `restaurarEnllac` i `copiarDocumentsTasca` → `documentEnllacModificat`;
  - `DocumentHelper.actualitzarDocument` i `restaurarDocument` → `documentContingutModificat`;
  - `DocumentHelper.esborrarDocument` → `documentEnllacModificat`, i consulta `isActiu` per decidir si l'esborrat és lògic.
- **Com es retrocedeix:**
  - `DOCUMENT`: `ExpedientDocumentHelper.restaurarEnllac` torna a enllaçar el `DocumentStore` anterior, o desenllaça si no n'hi havia. Si el document anterior ja no existeix (purgat), és *no restaurable*.
  - `DOCUMENT_CONTINGUT`: `DocumentHelper.restaurarDocument` torna a posar les metadades i, si es va conservar, el contingut. A la previsualització, l'usuari tria per a cada document la versió a la qual vol tornar (13.3).
- **Quina versió anterior es conserva** (`RetrocesHelper.estatAnteriorDocument`, detall a 13.3):
  - document a l'Arxiu: amb el paràmetre `ARXIU_VERSIONAT`, només el número de versió de l'Arxiu; si no, se'n descarrega el contingut. En restaurar-lo, el contingut antic es torna a pujar com una versió nova;
  - document a Helium: el contingut, si no supera `DOCUMENT_MAX_BYTES` (sense límit si la informació de retrocés va a fitxers, `RETROCES_FITXERS`);
  - document signat, registrat o notificat: mai. El seu contingut ja s'ha fet servir fora de Helium (`motiuDocumentNoRestaurable`), i el canvi surt com a no restaurable.
- **Documents orfes.** El document que deixa sense enllaç un retrocés (p. ex. el que es va adjuntar) no s'esborra en aquell moment. Queda referenciat pel `d` del delta, i la purga l'esborra físicament (`DocumentHelper.esborrarDocumentOrfe`) quan ja no el referencia cap operació. Mai s'esborra si té enviaments, PINBAL, annexos o ZIPs.

### 5.4 Completar una tasca

És el cas més complet i el que permet el retrocés temporal.

- **Des d'on.** `TascaServiceImpl.completar`.
- **Ordre de les crides:**
  1. Escriu `TASCA_COMPLETAR`. És l'arrel i dispara la **foto del motor** (`AMB_FOTO_MOTOR`).
  2. `mouDadesDocumentsAProcess` passa les dades i els documents `writeTo` de la tasca al procés. En surten deltes `DADA` i `DOCUMENT` amb `p` del procés.
  3. `endTaskInstance`: el motor continua de manera síncrona.
     - Els handlers escriuen dades amb `HeliumApi.setVariable` (més deltes) i deixen compensacions.
     - Les expressions, les entrades i sortides de subprocessos i les tasques d'expressió amb variable de resultat també passen per `ExpedientDadaHelper`.
  4. Si la tasca es completa en segon pla, la fila és `TASCA_MARCAR_FINALITZAR`.
- **Auditoria.** Una sola arrel, amb el resum de tot el que ha canviat. Les accions incloses (si n'hi ha) en pengen.
- **Retrocés.** Deltes, foto del motor i compensacions. La fila té `temporal = 1`.
- **Com es retrocedeix:**
  - *Desfer* (selectiu) **no** està permès: deixaria el procés endavant (error E7).
  - *Retrocedir fins aquí* (temporal) desfà aquesta operació i totes les posteriors, i torna el motor a la foto (6.3).

### 5.5 Handler executat dins el motor

- **Des d'on:**
  1. `HeliumHandlerJavaDelegate.execute` (helium-flowable) obté la `HeliumApi` amb `MotorHeliumService.getHeliumApi` → `ExpedientHelper.crearHeliumApi`, que fa `RetrocesHelper.obrirOperacio`. Així la foto dels camps es fa abans que el handler els toqui.
  2. Obre `ExecucioHandler` (pila per fil, helium-service-intf) i executa el handler.
  3. En acabar, crida `MotorHeliumService.handlerExecutat` → `MotorHeliumServiceImpl.handlerExecutat` → `RetrocesHelper.handlerExecutat`, amb la classe, l'activitat, els paràmetres avaluats en text i les dades de `setDadaRetroces`.
- **`HeliumApi.setDadaRetroces(clau, valor)`** (`HeliumApiImpl`) desa la dada a l'`ExecucioHandler` actual. Fora d'un handler o d'un script s'ignora amb un avís. Exemple: `PortasignaturesHandler` hi desa l'id del document.
- **Retrocés.** Una `RetrocesCompensacio` segons el mode (3.4.1), dins l'operació que ha fet córrer el motor (completar una tasca, una acció, un timer...). Només es registra si el handler acaba bé: si falla, la transacció es desfà.
- **Com es retrocedeix.** Vegeu la saga (6.5).

### 5.6 Accions de l'expedient (handler o script)

Les accions es defineixen al tipus d'expedient (pestanya Accions) i s'executen fora del motor: des d'un botó, des d'un camp de tipus acció d'un formulari o, en els tipus per estats, en entrar o sortir d'un estat.

- **Des d'on.** `ExpedientServiceImpl.accioExecutar` / `executarCampAccio` (`EXPEDIENT_ACCIO`), `TascaServiceImpl.executarAccio` (`TASCA_ACCIO_EXECUTAR`) i `ExpedientHelper.estatCanviar` (5.18). Totes porten a `ExpedientHelper.executarAccio`.
- **Handler** (`HANDLER_PROPI` / `HANDLER_PREDEFINIT`). `executarAccioHandler` fa el mateix que 5.5: `crearHeliumApi`, `ExecucioHandler` i `handlerExecutat`.
- **Script.** `executarAccio` obre `ExecucioHandler`, avalua l'script i, en acabar, crida `RetrocesHelper.scriptExecutat`. És el mateix codi per als tipus per flux i per estats. El mode és `COMPENSABLE` si l'acció té `scriptRetroces` (columna `HEL_ACCIO.SCRIPT_RETROCES`) i `DESCONEGUT` si no en té (la previsualització avisa que pot tenir efectes externs). Prova: `ExpedientHelperAccioScriptTest`.
- **Què ha de fer l'script de retrocés.** Només desfer els efectes **fora** de Helium. Les dades i documents que l'script canvia amb `heliumApi` ja són deltes i Helium els restaura sol. L'script de l'acció desa el que calgui amb `heliumApi.setDadaRetroces(clau, valor)` (p. ex. l'id d'un registre creat en un altre sistema) i el de retrocés ho llegeix amb `dadesRetroces.get(clau)`. El formulari de l'acció té una ajuda desplegable amb exemples (`expedient.tipus.accio.form.accio.scriptRetroces.ajuda`).
- **Com es retrocedeix.** Abans de restaurar les dades, s'avalua `scriptRetroces` amb `heliumApi` (només lectura: `HeliumApiNomesLectura`) i `dadesRetroces` (6.5).

### 5.7 Executar un script (Eines > Executar script)

- **Des d'on.** `ExpedientServiceImpl.procesScriptExec`. Escriu `PROCES_SCRIPT_EXECUTAR` **abans** d'avaluar l'script: si falla, queda la fila ERROR amb el motiu.
- **Retrocés.** Els deltes del que l'script modifiqui amb `heliumApi`. No hi ha compensació: un script lliure no pot declarar com es desfà.

### 5.8 Modificar camps de l'expedient

- **Des d'on.** `ExpedientHelper.update` (`EXPEDIENT_MODIFICAR`), `estatCanviar` (`EXPEDIENT_ESTAT_CANVIAR`, vegeu 5.18), `aturar` / `reprendre` (`infoAturat`), i qualsevol handler o servei que faci `set` sobre l'`Expedient`.
- **Retrocés.** Deltes `EXPEDIENT` calculats en confirmar (foto contra estat final). No cal cap crida explícita.
- **Com es retrocedeix.** `RetrocesExecucioHelper.restaurarCampExpedient` converteix el text al tipus del camp (data des de ms, `Estat` per id, `UnitatOrganitzativa` per codi...).

### 5.9 Finalitzar i desfinalitzar

Un expedient es pot finalitzar de tres maneres, i el retrocés les tracta diferent perquè no tenen les mateixes conseqüències:

| Com s'ha finalitzat | Operació bloquejant? | Com es pot tornar enrere |
| --- | --- | --- |
| Manualment (`ExpedientHelper.finalitzar`, botó Finalitzar) | Sí | Cal desfinalitzar-lo abans (`EXPEDIENT_DESFINALITZAR`). Retrocedir per sobre de l'operació només ho pot fer un administrador forçant-ho. |
| El procés principal arriba al seu event de fi | No (`RetrocesHelper.finalitzacioReversible`) | Un retrocés temporal reactiva el procés amb el mateix `processInstanceId` i posa `dataFi` a null (6.3), si l'expedient no està tancat a l'Arxiu (`RetrocesExecucioHelper.comprovarFinalitzacio`). Aquest retrocés no es pot refer. |
| Tipus per estats: arriba a un estat final (`verificarFinalitzacioExpedient`) | Sí | Com la manual: cal desfinalitzar-lo abans. |

- La finalització manual és bloquejant perquè sol anar acompanyada del tancament a l'Arxiu i d'altres efectes que el retrocés no pot desfer.
- `dataFi` no es desa com a delta: el retrocés la posa a null quan reactiva el procés.

### 5.10 Execució automàtica (timers, jobs, missatges)

- **Des d'on.** El motor executa en una transacció sense cap acció d'usuari. Els handlers obren l'operació amb `crearHeliumApi`.
- **Auditoria.** Si hi ha canvis i cap fila, `tancar` crea l'arrel **`PROCES_EXECUCIO_AUTOMATICA`** (usuari `Sistema` o l'autenticat, origen `SISTEMA`).
- **Retrocés.** Els deltes i les compensacions com en qualsevol operació. No hi ha foto del motor: no es pot retrocedir temporalment fins aquí.

### 5.11 Operació que falla

- **Auditoria.** Fila amb `resultat = ERROR` i el missatge (4.5). Es mostra a la pestanya Registre i a la pantalla d'auditoria.
- **Retrocés.** Res: la transacció s'ha desfet.

### 5.12 Interessats, relacions, terminis, tokens i Arxiu (només auditoria)

| Cas | Des d'on | Tipus |
| --- | --- | --- |
| Interessats | `ExpedientInteressatHelper.create` / `update` / `delete` (pantalla i `HeliumApi`) | `INTERESSAT_CREAR` / `_MODIFICAR` / `_ESBORRAR`, amb el codi i el nom |
| Relacions | `ExpedientHelper.relacioCrear`; `ExpedientServiceImpl.relacioCreate` / `relacioDelete` | `EXPEDIENT_RELACIO_AFEGIR` / `_ESBORRAR` |
| Terminis | `TerminiHelper.iniciar` / `pausar` / `continuar` / `cancelar`; `ExpedientTerminiServiceImpl.suspendre` / `reprendre` / `cancelar` (passen per `registrarTermini`) | `TERMINI_*` |
| Redirigir un token | `ExpedientHelper.tokenRetrocedir`; `ExpedientTokenServiceImpl.retrocedir` | `EXPEDIENT_TOKEN_REDIRIGIR` |
| Sincronitzar amb l'Arxiu | `ExpedientServiceImpl.sincronitzarArxiu` | `EXPEDIENT_MIGRAR_ARXIU` |
| Tasques | `TascaServiceImpl.agafar` / `alliberar`; `ExpedientTascaServiceImpl.reassignar` / `cancelar` / `suspendre` / `reprendre` | `TASCA_REASSIGNAR` / `_CANCELAR` / `_SUSPENDRE` / `_CONTINUAR` |

Aquestes operacions es poden incloure dins una operació retrocedible, però els seus propis canvis **no generen deltes**: no es restauren. Vegeu l'annex B.

**Excepció: handlers d'interessats.** `InteressatCrearHandler`, `InteressatModificarHandler` i `InteressatEliminarHandler` són `HeliumBpmnHandlerRetrocedible`: abans de modificar o eliminar, desen l'estat de l'interessat a les dades de retrocés (`HeliumApi.getInteressat`, claus = noms dels paràmetres de `interessatCrear`), i `retrocedir` elimina el creat, torna el modificat als valors desats o torna a crear l'eliminat (`InteressatRetroces`, idempotent: comprova si existeix). Per això `HeliumApiNomesLectura` permet `interessatCrear`/`Modificar`/`Eliminar`. Els canvis d'interessats des de la pantalla continuen sense restaurar-se. Execucions anteriors al canvi no tenen l'estat desat: modificar i eliminar no es desfan.

### 5.13 Accions d'administració (sense expedient)

- **Des d'on.** `AuditoriaAspecte.administracio` (`@Around`) sobre els serveis de disseny i configuració llistats al punt de tall: tipus d'expedient, definicions, camps, accions, documents, dominis, enumeracions, terminis, validacions, entorn, paràmetres, àrees i càrrecs.
  - Només els mètodes d'escriptura (`AuditoriaAdminHelper.ESCRIPTURA`: `create`, `update`, `delete`, `importar`, `desplegar`, `propagar`, `copiar`...).
  - Només la crida més externa (`PROFUNDITAT_ADMIN`): importar un tipus deixa una sola fila.
  - Només si acaba bé.
- **Auditoria** (`AuditoriaAdminHelper.registrar` → `desarAccio`). Fila sense expedient amb:
  - **tipus**: `ADMIN_PERMIS` si el mètode conté "permis", `ADMIN_CONFIGURACIO` per als serveis de configuració i `ADMIN_DISSENY` per a la resta;
  - `target_id` = `Servei.metode`, i `descripcio` = `Servei.metode (codi)`;
  - **`accio_params`**: els paràmetres resumits (ids, codis, noms, permisos; mai continguts), màxim 2000 caràcters;
  - **`expedient_tipus_id` i `entorn_id`**: deduïts dels paràmetres (`Ambit`: `entornId`, `expedientTipusId`, `definicioProcesId`...) o, si no n'hi ha cap pista, de l'entorn de la petició (`EntornActual`).
- **Cadena.** `T<tipus>` si té tipus, `N<entorn>` si només té entorn, `G` si no en té cap.
- **Retrocés.** No n'hi ha.

### 5.14 Consultes (qui ha vist què)

- **Des d'on.** `AuditoriaConsultaHelper.registrar(expedient, element, elementId, descripcio)` als mètodes de lectura:

  | Element | Mètodes |
  | --- | --- |
  | `EXPEDIENT` | `ExpedientServiceImpl.findAmbIdAmbPermis` |
  | `DADES` | `ExpedientDadaServiceImpl.findAmbInstanciaProces`, `findDadesExpedient` |
  | `DOCUMENTS` | `ExpedientDocumentServiceImpl.findAmbInstanciaProces`, `findDocumentsExpedient` i el ZIP (`ExpedientServiceImpl.getZipDocumentacio`) |
  | `DOCUMENT` | `arxiuFindAmbDocument`, `arxiuFindAmbDocumentVersio`, `getArxiuFirma` |
  | `TASCA` | `TascaServiceImpl.findAmbIdPerTramitacio` |
  | `INTERESSATS` | `ExpedientInteressatServiceImpl.findPerDatatable`, `findOne` |
  | `REGISTRE` | `ExpedientRegistreServiceImpl.registreFindOperacions` |

- **Condició.** Només si el tipus té `AUDITORIA_CONSULTES`.
- **Desat:**
  - la consulta es posa a una cua en memòria;
  - `escriure` (`@Scheduled` cada 10 s i a `@PreDestroy`) la desa per lots de 1000 en una transacció pròpia;
  - una consulta amb la mateixa clau (usuari, expedient, element, id) dins 5 minuts no es repeteix;
  - la cua admet com a màxim 20.000 consultes; a partir d'aquí es descarten.
  - Un error mai impedeix la consulta.

### 5.15 Esborrar l'expedient

`ExpedientServiceImpl.delete`, en aquest ordre:

1. Esborra la informació de retrocés de l'expedient (té FK).
2. Si l'auditoria estava arxivada, la torna a la taula (`AuditoriaArxiuHelper.desarxivar`). Les files reben ids nous; els segells no canvien, perquè l'id no forma part del contingut segellat.
3. Escriu `EXPEDIENT_ESBORRAR`.
4. Desnormalitza (`AuditoriaAccioRepository.desnormalitzarExpedient`) i desvincula (`desvincularExpedient`): `expedient_id` a null.

Les files es conserven a la cadena `X<id>` (la cadena es va fixar en inserir-les). Les consultes queden desvinculades (no tenen FK).

### 5.16 Origen i execucions massives

`OrigenOperacio` (helium-commons) és un ThreadLocal que llegeix `crearOperacio`:

| Origen | On s'estableix |
| --- | --- |
| `UI` | `back/config/OrigenOperacioFilter` (helium-back) |
| `API_INTERNA` | `api/config/OrigenOperacioFilter` (helium-api-interna) |
| `MASSIU` (amb l'id de l'execució) | `ExecucioMassivaServiceImpl.executarExecucioMassiva` |
| `DISTRIBUCIO` | `DistribucioHelper.processarAnotacio` |
| `SISTEMA` | Per defecte (timers, jobs, tasques programades) |
| `WS` | Definit, però no l'estableix cap punt d'entrada |

### 5.17 Eliminar la informació de retrocés d'un expedient

- **Des d'on.** Menú Eines, execució massiva `BUIDARLOG` i handler predefinit `ExpedientEliminarRetrocesHandler` → `RetrocesPurgaHelper.buidarExpedient`.
- **Què fa:**
  - esborra totes les operacions de `hel_retroces_operacio` de l'expedient, les versions de documents conservades (`hel_retroces_document`), els punts de retrocés (`hel_retroces_punt`) i els documents orfes;
  - escriu `RETROCES_PURGAR` amb els comptadors.
- **L'auditoria es conserva.** Després d'això, les operacions anteriors continuen al registre però ja no es poden desfer.
- **Per a què serveix.** És la versió manual i per a un sol expedient de la purga programada (8.1). Hereta el nom de Helium 3 ("Buidar log", d'aquí `BUIDARLOG`).

---

### 5.18 Tipologies per estats

Els tipus d'expedient per estats (`ExpedientTipusTipusEnumDto.ESTAT`) no tenen procés al motor. L'expedient té un `processInstanceId` aleatori (UUID) que no correspon a cap instància de Flowable. Les dades són a la fila principal de `hel_expedient_dades`, i la tramitació consisteix a canviar d'estat, amb les accions d'entrada i sortida de cada estat.

Com que no hi ha motor, el retrocés d'aquests tipus és més senzill: només hi ha deltes (dades, documents i camps de l'expedient, entre els quals `estat`) i compensacions de les accions. No hi ha foto del motor, de manera que es pot **desfer** i **refer**, però no **retrocedir fins aquí** (temporal).

- **Activació.** Com en els tipus per flux: la marca "Amb retroacció" del tipus, més el paràmetre `ACTIU`. (A Helium 3 no s'admetia, perquè el retrocés depenia dels logs de jBPM; el validador `ExpedientTipusValidator` ja no ho impedeix.)
- **Pestanya Registre.** També es mostra en els expedients per estats (`expedientPipelles.jsp`; a `helium-4.0` s'amaga amb `not perEstats`: en fusionar, cal mantenir-la visible). `ExpedientRegistreV3Controller.registre` no demana l'arbre de processos al motor per a aquests expedients: el `processInstanceId` no és de cap instància. Amb l'arbre buit, `RegistreVista` posa totes les operacions en una sola taula, i el JSP amaga els botons "Per processos / Registre únic".
- **Noms de les accions.** En els expedients per estats no hi ha procés ni tasques, i totes les variables i documents són de l'expedient. El tag `hel:accioAuditoria` (pestanyes Registre i Estats, modals de detall i de retrocés) i `BaseController.textAccioAuditoria` (CSV del registre i pantalla `/auditoria` amb el seu CSV, on cada fila porta `AuditoriaAccioDto.expedientPerEstats`, omplert per `ExpedientRegistreServiceImpl.auditoriaFind`) fan servir `auditoria.accio.estats.<tipus>` si existeix ("Modificar variable" en lloc de "Modificar variable del procés"). Per a un tipus d'acció nou que mencioni el procés, cal afegir-hi també aquesta variant.
- **`estatsPrevis` buit = null.** El primer canvi d'estat hi desa `""`, que Oracle guarda com a null. `campsExpedient` tracta el buit com a null perquè no surti com a canvi.
- **Files antigues.** Les files escrites abans de l'auditoria nova (sense origen, categoria ni `resum_canvis`) no mostren res a la columna de canvis. No es poden reconstruir.
- **Vista "Per estats".** Substitueix "Per tasques" (el controlador converteix l'una en l'altra segons el tipus). `RegistreVista.perEstats` recorre les operacions de la més antiga a la més recent i en fa una fila per cada **estada** en un estat:
  - comença una estada cada operació correcta amb un `EXPEDIENT_ESTAT_CANVIAR`, a l'arrel o inclòs (p. ex. dins `EXPEDIENT_INICIAR`), i l'estat és el seu `accio_params` (el nom de l'estat nou);
  - també en comença una un `EXPEDIENT_RETROCEDIR` o `EXPEDIENT_REFER` que té `estat` al resum de canvis. L'estat és el que hi havia abans de l'operació desfeta (o del retrocés que es refà), que és el seu `accio_params` (id del log);
  - l'operació que canvia d'estat va a l'estada nova. Les anteriors al primer canvi formen una estada "Abans del primer estat", i la darrera estada es marca com a actual;
  - les estades es calculen amb les operacions que retorna el filtre. Si s'hi filtra per usuari o per categoria, poden quedar barrejades.
  - La prova és a `RegistreVistaTest` (helium-back).
- **Pestanya Estats.** Abans llistava totes les files `EXPEDIENT_ESTAT_CANVIAR`, també les fallides i les desfetes. Ara, sense "detall", `ExpedientRegistreService.registreFindExpedientCanvisEstat(id, false)` retorna les mateixes operacions arrel que la pestanya Registre (`ExpedientRegistreServiceImpl.operacions`: arxivades i de la taula, amb l'estat de retrocés, de la més recent a la més antiga). El controlador en calcula les estades amb `RegistreVista.perEstats`, i `expedientEstat.jsp` en mostra una fila per estada: data i usuari de l'operació que l'obre (`Tasca.obertura`), estat i, si l'ha obert un desfer o un refer, el nom de l'acció. Les estades d'un canvi desfet surten ratllades. Amb "detall", continua mostrant totes les files.
- **Iniciar.** `ExpedientHelper.iniciar` escriu `EXPEDIENT_INICIAR` també per als expedients per estats (amb `registrarAccioExpedient`). El canvi a l'estat inicial en penja com a acció inclosa.
- **Canviar d'estat.** Des d'on: `ExpedientServiceImpl.estatCanviar` → `ExpedientHelper.estatCanviar`.
  - Ordre:
    1. escriu `EXPEDIENT_ESTAT_CANVIAR` (amb el nom de l'estat nou);
    2. executa les accions de sortida de l'estat actual;
    3. executa les accions d'entrada del nou;
    4. canvia `estat` i `estatsPrevis`.
  - La fila va **primer** perquè la foto dels camps de l'expedient es faci amb l'estat d'abans. Abans s'escrivia al final: si l'estat no tenia accions, el canvi no quedava capturat. A més, ara un error en una acció deixa l'intent a l'auditoria.
  - Amb el botó de tornar a l'estat anterior (`retrocedir = true`), no s'executen accions i es treu el darrer estat de la pila. També queda capturat.
- **Què es guarda.** Deltes `EXPEDIENT` d'`estat` (id) i `estatsPrevis` (llista d'ids). També els de les dades, els documents i els altres camps que canviïn les accions (handler o script). Els seus efectes externs es desen com a compensacions (5.6).
- **"No retrocedir valor".** Les marques es busquen als camps i documents del tipus (`RetrocesHelper.ignorat`), no a una definició de procés.
- **Com es retrocedeix:**
  - **Desfer** (selectiu) d'un canvi d'estat torna l'`estat` i la pila `estatsPrevis` als valors d'abans, i també les dades que hagin canviat les accions. **No torna a executar** les accions d'entrada ni de sortida, igual que el retrocés temporal no torna a executar les activitats del motor. Els seus efectes externs es desfan amb la saga, si són retrocedibles.
  - **Refer** funciona igual que en els tipus per flux.
  - **Retrocedir fins aquí** (temporal) no està disponible: no hi ha tasques ni foto del motor. Per desfer diversos canvis d'estat, cal desfer-los d'un en un, del més recent al més antic. Si no, els posteriors surten com a conflicte.
  - La previsualització i el detall mostren els noms dels estats (`valorCampExpedient`), i l'àmbit de les dades és "Expedient" en lloc de "Procés principal".
- **Accions script.** També s'admeten en els tipus per estats (des de la fusió de `helium-4.0`, desembre 2026). La branca de script d'`ExpedientHelper.executarAccio` és la mateixa per a tots dos tipus: obre `ExecucioHandler` i crida `retrocesHelper.scriptExecutat` (amb el `processInstanceId` de l'expedient), de manera que el `scriptRetroces` de l'acció es desa com a compensació i la saga l'executa en retrocedir (`executarCompensacio` no necessita cap instància al motor: només crea una `HeliumApi`). Prova: `ExpedientHelperAccioScriptTest`.
- **Finalitzar.** `verificarFinalitzacioExpedient` posa `dataFi` en arribar a un estat final. Com en els tipus per flux, l'operació passa a ser bloquejant, i cal desfinalitzar l'expedient per retrocedir.
- **Proves.** `RetrocesHelperTest.unCanviDEstatCapturaLEstatILaPilaDEstatsAnteriors` i `RetrocesExecucioHelperTest.unCanviDEstatEsDesfaAmbLaPilaDEstatsAnteriors`. També s'ha provat a l'aplicació el 10/12/2026 amb `REG_ESTAT` (vegeu la secció 17 del document d'implementació).


### 5.19 Plafó gràfic de passes (pestanyes Registre i Estats)

Una columna final, "Passes", amb fons i vora propis, que dibuixa les passes de l'expedient alineades amb les files: una línia vertical (en l'ordre de la taula) i un node per passa.

- **Tasca inicial.** Si la definició de procés té tasca inicial (`DefinicioProces.hasStartTask`/`startTaskName`), `ExpedientHelper.iniciar` la completa dins l'operació d'iniciar (`WorkflowEngineApi.completeTask`, que ara retorna l'id de la tasca). Abans no en quedava rastre i el registre només mostrava "Iniciar expedient". Ara, després de la fila `EXPEDIENT_INICIAR` (l'arrel), s'hi afegeix una acció inclosa `TASCA_COMPLETAR` adreçada a la tasca (`registrarAccioTasca`, amb el nom de la tasca a la descripció). Així la vista "Per tasques" agrupa l'operació d'iniciar sota la tasca inicial, completada (sense "retrocedir fins aquí": no hi ha foto del motor d'abans d'iniciar, i la foto només es fa quan `TASCA_COMPLETAR` és l'arrel); la vista detallada mostra "Tasca inicial: nom" sota "Iniciar expedient" (`AuditoriaAccioDto.getTascaInicial`), i el node d'inici del plafó en porta el nom. Els expedients iniciats abans d'aquest canvi no ho tenen. Prova: `RegistreVistaTest.laTascaInicialCompletadaEnIniciarEsMostraComATasca`.
- **Ordre.** Les dues pestanyes mostren les files de la més antiga a la més recent per defecte; un clic a la capçalera Data (l'única ordenable) ho gira. Paràmetre `ordre` (`RegistreVista.Ordre`, `ASC` per defecte) dels controladors `registre` i `estat`; a la pestanya Registre va en un camp ocult del formulari de filtre, de manera que es manté en canviar de vista o filtrar. El servei continua retornant les operacions de la més recent a la més antiga (`agrupar` i `perEstats` hi compten), i `RegistreVista.ordenar` / `ordenarFiles` giren després les files i les operacions de cada fila desplegable (les accions incloses conserven el seu ordre). La taula porta `data-ordre`, perquè la previsualització sàpiga en quin sentit van les passes. La vista detallada de la pestanya Estats ja venia ascendent del repositori i el controlador la gira si cal. Prova: `RegistreVistaTest.lOrdreAscendentGiraLesFilesILesOperacionsDeCadaFila`.

- **Quan es mostra.** A la pestanya Registre, només amb una sola taula (`fn:length(grups) == 1`: vista "Registre únic" o expedients per estats) i no a la vista per usuaris. A la vista per processos les passes quedarien repartides en taules separades. A la pestanya Estats, sempre a la taula d'estades.
- **Model.** `RegistreVista.Fila.getPassa()` → `RegistreVista.Passa` (tipus, etiqueta, operació d'obertura, ids de les operacions arrel separats per comes, actual, retrocedida, error):
  - fila de tasca: `TASCA` (actual si no està completada ni retrocedida);
  - fila d'estada: `ESTAT`, obertura = l'operació que la va obrir (`Tasca.obertura`, desada per `perEstats`). Es considera retrocedida si se n'ha desfet l'obertura, encara que hi quedin altres operacions;
  - fila d'operació (vista detallada): `INICI` (`EXPEDIENT_INICIAR`, amb l'estat inicial com a etiqueta si n'hi ha), `ESTAT` (canvi d'estat correcte), `TASCA` (completar), `FI`, `RETROCES` (desfer, refer, retrocedir tasques) o `OPERACIO` (punt petit);
  - `error` només per a l'operació fallida mateixa: un intent rebutjat dins una estada o una tasca no marca la passa.
  - Proves: `RegistreVistaTest.lesPassesDeLesEstadesPortenLObertura` i `lesPassesDeLaVistaDetalladaSegonsLOperacio`.
- **Vista.** Tag `hel:registrePassa` (la cel·la), cridat des d'`accioAuditoria.jsp`, `registreOperacio.tag` i `expedientEstat.jsp`; estils a `css/registrePasses.css`. `posicio` (primera, darrera, unica) talla la línia als extrems, i `senseLinia` l'amaga a les files desplegables de sota la darrera passa.
- **Previsualització del retrocés** (`js/helium.registrePasses.js`, `registrePassesPrevisualitzacio`). En passar per sobre d'una icona de retrocés (`a[data-retroces-mode][data-retroces-op]`) calcula, amb les dades de les files arrel (`tr[data-op-id]`: data, estat de retrocés, `data-op-retroces-accio` = `AuditoriaAccioDto.retrocesAccioId`, retrocés que l'ha desfet, i `data-op-objectiu` = operació que desfà un retrocés):
  - operacions desfetes: SELECTIU i REFER, la de la icona; TEMPORAL, aquesta i les posteriors per data (com `RetrocesExecucioHelper`). REFER, a més, refà les operacions que aquell retrocés va desfer i, si alguna era un altre retrocés, torna a desfer-ne l'objectiu;
  - una passa desapareix si se'n desfà l'obertura o, sense obertura, totes les operacions vives; reapareix si estava retrocedida i se'n refà alguna;
  - destí: TEMPORAL, la passa de l'operació (la tasca que completava torna a estar activa); REFER, la tasca o l'estat més recent que reapareix; SELECTIU d'un canvi d'estat, l'estat anterior que es manté.
  - Marca les cel·les i les files (`passa-desapareix` amb transparència, `passa-desti` en verd, `passa-reapareix` en blau) i mostra la llegenda a la capçalera, que ja té l'espai reservat perquè la taula no es mogui sota el cursor. És una aproximació a la vista; la previsualització del servidor (modal) és la que val, amb els conflictes.

### 5.20 Flux de l'expedient (modal de la pestanya Registre)

Botó "Flux" de la pestanya Registre (només expedients per flux). Obre una modal maximitzada (`expedient/registreFlux.jsp`, `/expedient/{id}/registre/flux`) amb el diagrama de cada instància de procés de l'expedient i el recorregut que hi ha fet el motor.

- **Dades** (`/registre/flux/dades`, JSON): `ExpedientRegistreService.registreFlux` (permís de consulta del registre o d'administració; es registra com a consulta del registre) → `WorkflowEngineApi.getRecorregut(rootProcessInstanceId)`. Recorre per amplada la instància arrel i els subprocessos (`superProcessInstanceId`), en curs o acabats, i en llegeix l'historial d'activitats de Flowable (`HistoricActivityInstance`: activitat, tipus, nom, assignat, tasca, subprocés cridat, inici, fi, `transactionOrder`, cancel·lada si té `deleteReason`), ordenades per data d'inici i, dins la mateixa transacció, per `transactionOrder` (les activitats d'una transacció solen compartir el mil·lisegon). Inclou les transicions (`sequenceFlow`). El servei hi afegeix el diagrama de cada definició (`getXml`, el BPMN genèric desat, una lectura per definició). DTO: `FluxExpedientDto` (helium-commons).
- **Visor.** bpmn-js `NavigatedViewer` precompilat (global `BpmnJS`), copiat pel build del dissenyador a `/designer/visor-bpmn` (`scripts/copiar-visor-bpmn.mjs`). Sense el build, la modal ho diu.
- **Vista** (`js/helium.registreFlux.js`, `css/registreFlux.css`). Una pestanya per instància (amb "En curs"/"Finalitzat"), cadascuna amb el seu visor, creat la primera vegada que es mostra. Marques de diagram-js: `flux-visitat` (recorregut, també les transicions), `flux-actiu` (en curs) i `flux-pas` (pas reproduït), i un comptador (×N) als nodes per on ha passat més d'una vegada. A l'estat actual s'enquadra el recorregut (no el diagrama sencer, que en els diagrames grans quedaria il·legible). Clic a una activitat de crida: obre el subprocés que va iniciar.
- **Plafó de passos.** Totes les activitats menys les transicions, de totes les instàncies, per ordre (data, `transactionOrder`, instància), amb icona per tipus, data, usuari assignat i, si és d'un subprocés, la instància. Reproduir/pausa, primer, anterior, següent i estat actual, amb velocitat (0,5× a 4×); clic a un pas hi salta. En un pas: recorregut fins aquell pas, el pas en taronja i, en verd, les activitats que en aquell moment estaven en curs; els passos posteriors, atenuats. Si el pas és d'una altra instància, canvia de pestanya; si el diagrama es veu massa petit o el pas queda fora de la vista, s'hi apropa.
- **Retrocés des del plafó.** A cada tasca tramitada hi ha «Retrocedir fins aquí» (temporal) i «Tornar el flux aquí» (mode `FLUX`: només mou el motor, sense tocar dades). Vegeu 6.2.1.
- Un retrocés temporal mou els fluxos amb `ChangeActivityStateBuilder`: l'historial conserva les activitats d'abans (les tasques tancades, com a cancel·lades) i les noves, de manera que la reproducció mostra també el salt enrere.
- Prova: `HeliumSubprocessosFlowableTest.elRecorregutIncloLaInstanciaArrelElsSubprocessosILesActivitatsPerOrdre` (helium-flowable).

## 6. Com es fa servir la informació per retrocedir

Les seccions 4 i 5 expliquen com es **desa** la informació. Aquesta explica com es **fa servir** per tornar enrere. Tot és a `RetrocesExecucioHelper`, i sempre en dos passos:

1. **Previsualitzar** (`previsualitzar` → `calcularPla`): calcula què es desfarà i ho mostra a l'usuari (modal), sense tocar res. Hi surten els errors que ho impedeixen, els bloquejos, els conflictes i els avisos.
2. **Executar** (`executar`): torna a calcular el mateix pla (l'expedient pot haver canviat mentrestant) i l'aplica.

**Modes** (`RetrocesModeEnumDto`). L'usuari no els tria per nom: cada botó de la pestanya Registre en fa servir un.

| Mode | Botó | Què desfà |
| --- | --- | --- |
| `SELECTIU` | «Desfer» d'una operació | Només aquella operació. Si després algú ha tornat a canviar el mateix element, és un conflicte. |
| `TEMPORAL` | «Retrocedir fins aquí» (operació que completa una tasca) | Aquella operació i totes les posteriors, i torna el motor a la foto: l'expedient queda com estava just abans de completar la tasca. |
| `REFER` | «Refer» d'un retrocés | Desfà un retrocés: torna a aplicar el que aquell retrocés havia desfet. |
| `FLUX` | «Tornar el flux aquí» (modal Flux) | Només mou el motor a una tasca ja tramitada; no toca dades (6.2.1). |
| `PUNT` | «Punts de retrocés» → tornar a un punt | Com el temporal, però des d'un punt amb nom (vegeu 15). |

Entrada: `ExpedientRegistreServiceImpl.registrePrevisualitzarRetroces` / `registreRetrocedir`, que comproven el permís `LOG_MANAGE`, `SUPERVISION` o `ADMINISTRATION` i deleguen a `RetrocesExecucioHelper.previsualitzar` / `executar`. L'usuari és "administrador" si té `ADMINISTRATION` sobre l'expedient.

### 6.1 Previsualització (`calcularPla`)

**1. Validacions generals** (errors que impedeixen el retrocés):

- la fila no és de l'expedient;
- és una acció niada (cal retrocedir l'operació sencera);
- el tipus no té el retrocés actiu;
- l'operació no té fila a `hel_retroces_operacio` (no va canviar res, el retrocés no era actiu o s'ha purgat), o la informació és en un fitxer que no es pot llegir (`FitxerNoDisponibleException`, 13.2);
- l'expedient està finalitzat (`comprovarFinalitzacio`, 5.9): si l'ha finalitzat el procés principal en arribar al seu event de fi, només els modes amb foto del motor (temporal, punt) el poden reactivar, i només si no està tancat a l'Arxiu; en qualsevol altre cas, cal desfinalitzar-lo abans.

**2. Operacions afectades, segons el mode:**

| Mode | Operacions | Validacions del mode | Foto destí |
| --- | --- | --- | --- |
| `SELECTIU` | Només aquesta | No és un retrocés (cal refer); està aplicada; **no té foto del motor** (si en té, cal temporal) | — |
| `TEMPORAL` | Aquesta i totes les posteriors (`findPosteriors`: `data` > o (= i `id` ≥), ordre **descendent**) | És `temporal` i té foto; està aplicada. No hi ha cap operació temporal en els tipus per estats (5.18) | La foto de l'operació |
| `REFER` | L'operació de retrocés | És un retrocés; estat `DISPONIBLE` o `REFET`; si va moure el motor, que no s'hagin tramitat tasques després; no es pot refer un retrocés que va reactivar el procés principal (el motor no el pot tornar a acabar) | La foto del retrocés, presa abans de moure el motor |
| `FLUX` | Cap (no es desfan dades) | Tasca tramitada; vegeu 6.2.1 | La foto de l'operació que va tramitar la tasca, o una de sintètica |
| `PUNT` | Totes les operacions des de la primera posterior al punt, també les ja retrocedides | — | La foto de la més antiga que en té; si cap en té, el motor no es mou |

**3. Límits per a no administradors** (`comprovarLimits`): antiguitat (`LIMIT_DIES`) i nombre d'operacions posteriors (`LIMIT_OPERACIONS`).

**4. Efectes externs.** Per a cada operació, les compensacions en ordre invers:

- `COMPENSABLE` → al pla, amb el seu estat ("es desfarà", "ja desfet", "error en l'intent anterior");
- `NO_RETROCEDIBLE` → al text del bloqueig;
- `DESCONEGUT` → avís.

Una operació `bloquejant` afegeix un **bloqueig**. En mode REFER s'avisa dels efectes externs que el retrocés va desfer i que refer no torna a fer.

**5. Combinació de deltes.** Es recorren les operacions de la més recent a la més antiga i es posen en un mapa per clau d'element. **Guanya el delta de l'operació més antiga**, que és el valor d'abans de la primera operació desfeta.

**6. Estat de cada canvi** (`previsualitzarCanvi`, `RetrocesCanviDto.Estat`):

| Estat | Quan |
| --- | --- |
| `MANTINGUT` | L'element és ara "No retrocedir valor" |
| `NO_RESTAURABLE` | `nr`, o el document (anterior o actual) ja no existeix |
| `CONFLICTE` | Mode `SELECTIU` o `REFER`, i el hash del valor actual ≠ `h`: algú l'ha canviat després. En `TEMPORAL` i `PUNT` no se'n comproven, perquè es desfan també les operacions posteriors |
| `RESTAURAR` | La resta |

**7. Motor.** `WorkflowEngineApi.comprovarRestauracioEstatMotor` (errors) i la descripció de l'estat actual i del de destí.

**8. Documents.** Per a cada document amb canvis de contingut, la previsualització en llista les versions conservades (`RetrocesPrevisualitzacioDto.documents`, 13.3) perquè l'usuari triï a quina torna; per defecte, la del punt de destí. La tria arriba a `executar` com a `versionsDocuments`.

### 6.2 Execució (`executar`)

**1. Comprovacions:**

- es torna a calcular el pla;
- els errors aturen el retrocés;
- els bloquejos només es poden travessar amb `forcar` i sent administrador;
- els conflictes requereixen `forcar`.

**2. Marca de retrocés en curs** (`RetrocesEnCursHelper.marcar`, en una transacció pròpia). Fins que acabi el retrocés, cap altre fil ni node pot modificar l'expedient ni començar-ne un altre retrocés (14).

**3. Saga** (`executarCompensacions`, 6.5). Si falla, s'atura **abans de tocar cap dada**.

**4. Fila del retrocés**, amb `target_id` = id de l'arrel desfeta:

| Mode | Tipus de la fila |
| --- | --- |
| `SELECTIU` | `EXPEDIENT_RETROCEDIR` |
| `TEMPORAL` | `EXPEDIENT_RETROCEDIR_TASQUES` |
| `REFER` | `EXPEDIENT_REFER` |
| `FLUX` | `EXPEDIENT_RETROCEDIR_FLUX` |
| `PUNT` | `EXPEDIENT_RETROCEDIR_TASQUES` si mou el motor; si no, `EXPEDIENT_RETROCEDIR` |

Com que és l'arrel de la transacció, quan el retrocés mou el motor, la fila en fa la foto **abans** de moure'l. Per això es pot refer.

**5. Restaurar.** Els canvis `RESTAURAR`, i els `CONFLICTE` si es força:

| Delta | Crida |
| --- | --- |
| `DADA` | `ExpedientDadaHelper.restaurarDadaJson` (elimina si no existia) |
| `DOCUMENT` | `ExpedientDocumentHelper.restaurarEnllac` |
| `DOCUMENT_CONTINGUT` | `DocumentHelper.restaurarDocument`, amb la versió triada a la previsualització |
| `EXPEDIENT` | `restaurarCampExpedient` |

Totes passen pels helpers capturats: **el retrocés genera els seus propis deltes**.

**6. Motor** (si hi ha foto destí):

- `WorkflowEngineApi.restaurarEstatMotor`, que retorna les tasques recreades (id de la foto → id nou);
- `ExpedientDadaHelper.copiarDadesTasca` i `ExpedientDocumentHelper.copiarDocumentsTasca` copien les dades i els documents de la tasca antiga a la nova;
- es desa `mouMotor` i `tasquesNoves` (al JSON, `mm` i `tn`).

**7. Estats:**

- les operacions desfetes passen a `RETROCEDIT`, amb `retroces_accio_id`;
- en REFER, les operacions que el retrocés havia desfet tornen al seu estat anterior (`DISPONIBLE` → `REFET`);
- la llista `operacions` (amb l'estat anterior de cada una) es desa al BLOB del retrocés (`setDadesRetroces`), perquè refer sàpiga què ha de reactivar.

**8. Alerta** al responsable de l'expedient, si no és qui retrocedeix.

Tot el retrocés (excepte l'estat de les compensacions i la marca de retrocés en curs) és **una transacció**. Si falla, no queda res a mitges. En acabar la transacció, la marca es treu (`afterCompletion`).

### 6.2.1 Tornar el flux (mode `FLUX`)

Equivalent al retrocés de tokens de Helium 3: torna el procés a una tasca ja tramitada sense tocar dades, documents ni efectes externs.

- **UI**: plafó de passes de la modal Flux (`helium.registreFlux.js`, `afegirAccionsRetroces`). A cada tasca tramitada i no cancel·lada hi ha «Retrocedir fins aquí» (mode TEMPORAL de l'operació) i «Tornar el flux aquí» (`/registre/flux/tasca/{taskId}/retroces`). Les omple `RetrocesExecucioHelper.marcarDestinsFlux` (`FluxExpedientDto.Activitat.retrocesAccioId` i `tornarFlux`) si l'usuari té els permisos del retrocés.
- **Amb foto** (`calcularPla`, cas `FLUX`): l'operació `TASCA_COMPLETAR` que va tramitar la tasca, temporal i aplicada. El pla no té operacions, deltes ni compensacions: només `pla.motor`. Les operacions posteriors continuen `DISPONIBLE`.
- **Sense foto** (`calcularFluxSenseFoto`): retrocés inactiu o purgat. Només si el flux és simple (`motiuFluxNoSimple`: el procés principal en curs, sense subprocessos, un sol flux, sense multiinstàncies) i la tasca és del procés principal. Es construeix una foto amb l'activitat de destí, la mateixa execució i **sense tasques**: la tasca nova té l'assignació del disseny (una foto amb llistes de candidats buides esborraria els del disseny).
- **Registre**: `EXPEDIENT_RETROCEDIR_FLUX` (categoria RETROCES, a `AMB_FOTO_MOTOR` i a `RETROCESSOS`), de manera que es pot refer i pot ser destí d'un retrocés o d'un punt posteriors.
- **Serveis**: `registrePrevisualitzarTornarFlux` / `registreTornarFlux` (per tasca); amb `accioId`, el mode `FLUX` també funciona per `registreRetrocedir` i l'API interna.

### 6.3 Moure el motor (`EstatMotorFlowable`, helium-flowable)

**La idea.** La foto del motor (`EstatMotorDto`) diu, per a cada instància de procés de l'expedient, en quines activitats esperava cada flux, quines tasques hi havia (amb assignació) i l'estat de les multiinstàncies. Tornar el motor a la foto vol dir: comparar on són ara els fluxos amb on eren, i moure només els que han canviat, amb l'API de Flowable per moure fluxos (`ChangeActivityStateBuilder`). Les activitats del mig no es tornen a executar: el retrocés no repeteix handlers ni scripts.

Els casos simples (un flux d'una tasca a una altra) són directes. La complexitat d'aquest apartat ve de tres situacions que Flowable no resol sol: diversos fluxos en paral·lel que s'han de moure alhora (moviments N→M), les multiinstàncies, i els processos o subprocessos que ja havien acabat i s'han de reactivar.

`EstatMotorFlowable.comprovar` s'executa a la previsualització (detecta el que no es pot fer) i `restaurar` a l'execució.

- **`comprovar`.** Per a cada instància de la foto:
  - si és en curs, es calcula el moviment;
  - si és un subprocés acabat, s'ha de poder reactivar (`ReactivacioProcessosFlowable.comprovar`: pare en curs o reactivable, iniciat des d'una activitat de crida, definició existent, cap activitat dins un subprocés d'event, i els subprocessos de les activitats de crida on esperava també a la foto). Si és el procés principal, no es pot;
  - es calcula el moviment: diferència de multiconjunts entre els fluxos actuals i les activitats de la foto. Els fluxos que ja són al seu lloc no es toquen.
- **Foto.** Per a cada flux en espera es desen l'activitat (`activitats`) i l'execució (`execucions`, en el mateix ordre; buida a les fotos anteriors).
- **Moviments N→M** (N > 1 fluxos cap a M > 1 activitats). Flowable no els fa en un sol pas: `aparellar` els descompon en grups 1→1, 1→k i k→1. Cada flux s'aparella amb una activitat de destí, per ordre de preferència:
  1. la mateixa execució que a la foto (és el mateix flux);
  2. l'historial del motor (`ACT_HI_ACTINST`): l'execució del flux ha passat per l'activitat de destí;
  3. el graf: mateix àmbit (procés o subprocés incrustat) i una activitat porta a l'altra (fluxos, events de frontera, entrada i sortida de subprocessos);
  4. el mateix àmbit;
  5. qualsevol.
  - L'aparellament és voraç per nivells.
  - Si N ≠ M, els que sobren s'afegeixen al grup amb què tenen més relació (k fluxos → 1 activitat, o 1 flux → k activitats).
  - Dins un mateix àmbit els fluxos són intercanviables: l'estat final és el mateix. Aparellar per àmbit evita que Flowable tanqui i torni a obrir un subprocés incrustat (perdria els seus timers i variables locals).
- **Multiinstància** (`MultiInstanciaFlowable`). A Flowable és una execució arrel amb una filla per instància (variables locals `loopCounter` i element). Les paral·leles deixen les instàncies acabades com a filles inactives (els comptadors es calculen a partir de les filles). Les seqüencials tenen una sola filla, i els comptadors són variables de l'arrel.
  - Al moviment, la multiinstància compta com un sol flux: l'execució arrel.
  - La foto (`versio` 3; la 2 només tenia les de tasques) en desa l'estat a `Instancia.multiinstancies`: `nrInstancies`, `nrCompletades` (seqüencials) i, per instància, l'índex, si és activa, l'element (si és un valor simple), les activitats on esperen els fluxos de dins (`fluxos`, subprocés incrustat) i la instància de procés del subprocés (`subprocesId`, activitat de crida). Les tasques en desen l'índex de la instància a què pertanyen, també dins un subprocés multiinstància (`Tasca.index`).
  - Si el moviment entra a una multiinstància, `Moviment.aplicar` fa el canvi d'estat dins una comanda que abans crida `HeliumFlowableEngineAgenda.crearNomesArrelMultiinstancia`: l'agenda només en crea l'arrel i els events de frontera (`CrearArrelMultiinstanciaOperation`), sense avaluar la col·lecció ni crear instàncies.
  - Després del moviment, `restaurar` deixa les instàncies com a la foto, amb una comanda de Flowable, encara que no s'hagi mogut cap flux:
    - elimina les que sobren;
    - marca com a acabades les que ho estaven: n'esborra la tasca i la deixa inactiva, sense executar-ne la sortida;
    - torna a iniciar les que estaven en curs amb el seu índex i el seu element (`planContinueMultiInstanceOperation`, sense tornar a avaluar la col·lecció);
    - subprocés incrustat: la instància és un àmbit; si s'ha de crear o el seu recorregut no és el de la foto, `crearInterior` hi crea els àmbits niats (amb events de frontera i subprocessos d'event) i una execució per activitat de la foto, que es continua des de l'activitat (`planContinueProcessOperation`). Les activitats anteriors no es tornen a executar;
    - activitat de crida: la instància es conserva si el subprocés de la foto encara és en curs (l'ajusta la seva pròpia entrada de la foto); marcar-la acabada o eliminar-la elimina el subprocés (`deleteChildExecutions`).
  - `restaurarTasques` enllaça les tasques pel `taskDefinitionKey` i l'índex.
  - Sortir-ne funciona igual que amb qualsevol activitat.
  - Per això també funciona desfer una sola instància dins la mateixa activitat: no hi ha cap flux a moure, però `restaurar` torna a crear la instància i la seva tasca.
- **Procés principal acabat** (`ReactivacioProcessosFlowable.reactivar` sense execució pare). `restaurar` el reactiva abans del bucle, amb el mateix id, a les activitats de la foto. `comprovar` exigeix que l'historial consti acabat per l'event de fi (no esborrat). Helium hi posa les condicions de l'expedient (5.9).
- **Subprocessos acabats** (`ReactivacioProcessosFlowable`). Es tornen a crear amb el **mateix `processInstanceId`** (Flowable no en genera cap si l'entitat ja en porta), de manera que les dades, els documents, les fotos i el registre hi continuen lligats.
  - El pare torna a l'activitat de crida amb el moviment; `Moviment.aplicar` registra `HeliumFlowableEngineAgenda.substituirEntradaCrida`, i l'agenda, en lloc d'executar l'activitat (subprocés nou), crida `reactivar`. Si ara hi ha un altre subprocés a l'activitat, aquell flux es compta com a sobrant (es mou a la mateixa activitat, cosa que l'elimina).
  - En una multiinstància d'activitat de crida, `MultiInstanciaFlowable.iniciarCrida` crea l'execució de la instància i reactiva el subprocés de la foto (`subprocesId`).
  - `reactivar`: instància amb la definició, la `superExecution`, l'arrel i les dades d'inici de l'historial; reobre la instància històrica (sense fi); enllaça `calledProcessInstanceId`; recupera de l'historial només l'iniciador (`restaurarIniciador`: variable `initiator` dels events d'inici; n'esborra l'entrada històrica perquè no quedi duplicada). Cap altra variable del motor: les dades es llegeixen de Helium (`ExpedientDades` de la instància, mateix id, ja restaurades pels deltes) i una variable del motor amb el valor del final les amagaria; crea els fluxos a les activitats de la foto amb `ExecucionsFlowable.crearFluxos` (àmbits dels subprocessos incrustats, events de frontera; les activitats de crida on esperava reactiven el seu subprocés, recursivament; de les multiinstàncies només l'arrel).
  - En el bucle de `restaurar`, quan arriba a l'entrada del subprocés (va després del pare), ja és en curs: no s'ha de moure, però se'n restauren les multiinstàncies, la suspensió i les tasques.
- **Moviments no admesos:**
  - crear fluxos sense que en sobri cap, o eliminar-ne sense destí;
  - refer el recorregut d'un subprocés incrustat multiinstància cap a una activitat de crida, una multiinstància niada o una activitat dins un subprocés d'event o un subprocés multiinstància niat;
  - fotos de `versio` 2 amb una multiinstància de subprocés;
  - tornar a iniciar una instància amb un element que no és un valor simple (text, número o booleà);
  - fotos anteriors (`versio` < 2) amb una activitat multiinstància.
- **`restaurar`:**
  1. Aplica el moviment de cada instància amb un sol `ChangeActivityStateBuilder` (un `moveExecutionToActivityId`, `moveSingleExecutionToActivityIds` o `moveExecutionsToSingleActivityId` per grup), començant per l'arrel. Si un flux surt d'una activitat de crida, Flowable elimina el subprocés.
  2. Restaura la suspensió.
  3. `restaurarTasques` enllaça cada tasca de la foto amb la nova pel `taskDefinitionKey` i en restaura l'`assignee` i els candidats.
- Les activitats del mig **no es tornen a executar** (no es repeteixen handlers).

### 6.4 Detall dels canvis (pestanya Registre)

`RetrocesExecucioHelper.detallCanvis` mostra, per a cada delta:

- el **valor anterior**: el del delta;
- el **valor posterior**: el valor anterior del primer delta de la mateixa clau en una operació posterior (`deltesPosteriors`) o, si no n'hi ha cap, el valor actual si el seu hash coincideix amb `h`. Si no coincideix, "no se'n coneix el valor posterior".

Els elements del resum sense delta (retrocés inactiu, purgat o "No retrocedir valor") surten amb una nota, i amb els valors resumits si `AUDITORIA_VALORS`. Per a l'auditoria arxivada, la fila es llegeix del bloc arxivat (`AuditoriaArxiuHelper.accionsArxivades`, 13.4), amb el hash comprovat.

El **comparador** (botó «Comparar») fa el mateix càlcul entre dos moments qualssevol (inici, una operació, un punt o ara): vegeu 15.

### 6.5 Saga dels efectes externs

1. Les compensacions s'executen de l'operació més recent a la més antiga i, dins de cada una, en ordre invers.
2. Es salten les que estan en estat `EXECUTADA` o `OMESA`. Una en `ERROR` es reintenta o, si un administrador força, es marca `OMESA`.
3. **`executarCompensacio`:**
   - crea una `HeliumApi` amb `crearHeliumApi` i l'embolcalla amb **`HeliumApiNomesLectura`**: només permet els mètodes `get*`, `consulta*` i `terminiCalcular*`, a més d'una llista explícita (`documentConsultar`, `expedientConsultar`, `portasignaturesCancelar` i `interessatCrear`/`Modificar`/`Eliminar`, perquè Helium no restaura els interessats);
   - per a un **script**: avalua `Accio.scriptRetroces` amb `dadesRetroces`;
   - per a un **handler**: resol la classe amb `HeliumHandlerFactory.resoldreClasse` (classpath, i si no, els recursos del tipus i de la definició `definicioProcesId`), crea una **instància nova** amb els **mateixos paràmetres** i crida `retrocedir(heliumApi, new DadesRetroces(clau, data, processInstanceId, dades))`.
4. Després de cada compensació, `desarCompensacions` reescriu el BLOB de l'operació en una **transacció pròpia** (REQUIRES_NEW, `RetrocesOperacioRepository.actualitzarDades`). Si n'hi ha una que falla, l'operació passa a `PARCIAL` i es llança una `ValidacioException`. Les compensacions ja fetes no es repeteixen en reintentar.
5. **Refer no torna a fer els efectes externs desfets**: la previsualització n'avisa.

---

## 7. Integritat de l'auditoria (segells encadenats)

**Per què.** L'auditoria ha de servir com a prova: s'ha de poder demostrar que ningú no ha modificat ni esborrat cap fila després d'escriure-la, ni tan sols algú amb accés a la base de dades. Una taula normal no ho garanteix: un `UPDATE` o un `DELETE` no deixa rastre.

**La idea.** Les files es posen en **cadenes** (una per expedient, i per a les d'administració una per tipus, per entorn o global). Cada fila rep un número d'ordre dins la seva cadena i un **segell**: un hash calculat amb el contingut de la fila **i el segell de la fila anterior**. Així:

- si algú modifica una fila, el seu segell ja no quadra amb el contingut;
- si en recalcula el segell, el de la fila següent deixa de quadrar (porta l'anterior);
- si n'esborra una, queda un forat en els números d'ordre;
- si esborra les darreres, el darrer segell desat a `hel_auditoria_cadena` ja no correspon a cap fila.

Amb la propietat `es.caib.helium.auditoria.segell.clau`, el hash és un HMAC: sense la clau (que no és a la base de dades), no es poden recalcular els segells encara que es tingui accés a la BD.

El segell no es calcula en inserir la fila, sinó al cap d'un minut, amb una tasca programada. Així no s'afegeix feina ni bloquejos a la transacció de l'usuari, i les files s'ordenen dins la cadena només quan ja estan confirmades (una transacció que es desfà no deixa forats).

Classe: `retroces/AuditoriaSegellHelper`. Tasca programada `segellarAuditoria` (`TascaProgramadaConfig`, cada minut, màxim 45 s per execució).

### 7.1 Segellat

- **Bloqueig.** Només un node alhora, amb la fila `SEGELL` de `hel_retroces_purga`.
- **Lots.** `segellarLot` agafa les files sense `segell_ordre`, per ordre d'id, en lots de 500. La consulta (`findPendentsSegellar`, `countPendentsSegellar`) filtra i ordena per `case when segellOrdre is null then id end`, la mateixa expressió de l'índex funcional `HEL_AUDACC_PENDENT_I`, que només conté les files pendents (Oracle no indexa les claus nul·les). Si es canvia l'expressió, cal canviar l'índex.
- **Cadena.** Es fixa en inserir la fila (`@PrePersist AuditoriaAccio.calcularCadena`: `X<expedient>`, `T<tipus>`, `N<entorn>` o `G`) i no canvia mai. El lot agrupa les files per cadena.
- **Espai.** El segell afegeix uns 145 bytes a una fila que n'ocupa uns 170 en inserir-la: la taula té `PCTFREE 50` perquè Oracle no l'hagi de migrar a un altre bloc (script 4.0.1/06).
- Per a cada fila:
  - `segell_ordre` = ordre següent de la cadena;
  - `segell_pare` = ordre de l'operació pare. Si el pare existeix però encara no està segellat, la cadena s'atura fins a la propera execució;
  - `resum_hash` = SHA-256 de `resum_canvis`;
  - `segell_anterior` = darrer hash de la cadena;
  - `segell_hash` = `HMAC-SHA256(clau, anterior + "\n" + contingut)`, o `SHA-256` si no hi ha clau;
  - completa el número, el tipus i l'entorn si encara no els tenia.
- **L'update és massiu** (`AuditoriaAccioRepository.segellar`, `where segellOrdre is null`). L'entitat carregada **no** es modifica: si es desés sencera, trepitjaria el segell.
- Actualitza `hel_auditoria_cadena` (ordre, hash, data).

**Contingut segellat** (`AuditoriaSegellHelper.contingut`, versió de format `1`, camps separats per `\u001f`):

```
VERSIO, cadena, ordre, pare, data(ms), usuari, accioTipus(nom), targetId, processInstanceId, accioParams,
categoria, origen, resultat, error, descripcio, resumHash, execucioMassivaId, tipusId, entornId, numero
```

No hi entren:

- l'**id**: canvia en desarxivar;
- l'**expedient**: es desvincula en esborrar-lo;
- el **resum de canvis**: la degradació l'esborra; hi entra el seu hash.

Per això desarxivar, esborrar l'expedient i degradar no trenquen la cadena. **Qualsevol altra modificació d'una fila ja desada sí que la trenca.** No s'ha de fer mai, ni tampoc carregar una fila i desar-la sencera.

> **Exemple:** el canvi del codi d'un usuari a tota l'aplicació (`AdminServiceImpl`) actualitza totes les taules amb codis d'usuari **excepte** `hel_auditoria_accio`: l'auditoria conserva el codi que tenia l'usuari en el moment de l'acció (decisió del 23/12/2026).

### 7.2 Verificació

`verificar(cadena)` recalcula cada segell i comprova:

- que no hi ha forats ni ordres repetits, tenint en compte `ordre_purgat`;
- l'enllaç amb l'anterior;
- el segell i el `resum_hash`;
- que cada fill penja del mateix pare;
- que la cadena acaba al darrer segell de `hel_auditoria_cadena`.

Inclou les files arxivades. Es verifiquen les cadenes amb files noves i les que fa més de `AUDITORIA_REVERIFICAR_DIES` que no es verifiquen. Un error es desa a la cadena i s'escriu al log amb nivell ERROR. També es pot verificar a demanda:

- des de la pestanya Registre ("Verificar integritat", `verificarExpedient`);
- des de l'API (`POST /expedients/{id}/integritat`);
- des de l'administració `/retroces`: «Verificar-les totes» (`verificarTotes`, màxim 2 minuts; si no acaba, ho diu) i una cadena concreta (`verificarIDesar`).

La verificació de les cadenes comprova les files. La dels **blocs arxivats** (que no s'han modificat ni esborrat) la fan els manifests diaris (13.5), amb el botó «Verificar els manifests» de `/retroces`.

### 7.3 Purgues legítimes

| Cas | Per què no trenca la cadena |
| --- | --- |
| Retenció final | `AuditoriaCadenaRepository.marcarPurgat` anota `ordre_purgat` |
| Arxivat en blocs | Cada fila del bloc conserva els camps del segell, i no s'arxiva cap expedient amb files pendents de segellar (`tePendents`). La verificació llegeix les files del bloc com si fossin a la taula |
| Esborrar blocs arxivats (o documents d'auditoria del format anterior) per retenció | `marcarCadenaPurgada` anota fins a quin ordre falten |
| Degradació | El segell porta el hash del resum, no el resum |
| Esborrar l'expedient | Només desvincula: la cadena es manté |

**Limitació coneguda:** qui pugui escriure a la base de dades pot truncar la cua d'una cadena si també retoca `hel_auditoria_cadena` (prova I5). Vegeu l'annex B.

---

## 8. Control del volum: purga, arxivat, degradació i retenció

**El problema.** Cada operació d'un expedient deixa una fila d'auditoria i, amb el retrocés actiu, un BLOB amb els valors anteriors (i potser documents sencers). Sense control, aquestes taules creixerien indefinidament i serien les més grans de la base de dades. Però les dues informacions tenen vides diferents:

- la **informació de retrocés** només és útil mentre algú pugui voler desfer: setmanes o mesos, i gens un cop l'expedient està tancat;
- l'**auditoria** s'ha de conservar anys, però un cop l'expedient està tancat ningú no la consulta sovint.

**Els mecanismes**, de més suau a més definitiu:

| Mecanisme | Sobre què | Què fa | Es pot tornar enrere? |
| --- | --- | --- | --- |
| Purga del retrocés (8.1) | `hel_retroces_operacio` | Esborra la informació de retrocés antiga: aquelles operacions ja no es poden desfer | No (l'auditoria es conserva) |
| Arxivat (8.2) | `hel_auditoria_accio`, `hel_auditoria_consulta` | Mou les files a blocs comprimits i immutables (BD o fitxers); les pantalles les continuen mostrant | Sí: esborrar l'expedient les torna a la taula |
| Degradació (8.2) | `hel_auditoria_accio` | Esborra el detall de canvis (`resum_canvis`) de les files antigues; la fila es conserva | No |
| Retenció final (8.2) | Auditoria (taula i blocs) | Esborra l'auditoria passats els anys configurats | No |
| Purga de l'historial del motor (8.1) | Taules `ACT_HI_*` de Flowable | Esborra l'historial dels expedients finalitzats sense informació de retrocés | No |

Tot s'executa a la mateixa tasca programada, `purgarRetroces` (paràmetre `PURGA_CRON`), en aquest ordre: purga del retrocés per tipus i expedient, arxivat de l'auditoria (amb manifests, degradació i retenció), i purga de l'historial del motor. La programa `TascaProgramadaConfig`, que es torna a programar amb l'event `PurgaCronCanviat` quan es canvia el cron. Només un node alhora: el bloqueig és la fila `RETROCES` de `hel_retroces_purga`. També es pot llançar a mà des de `/retroces`.

Totes les regles tenen paràmetres per tipus d'expedient (annex A.2), i els perfils (`MINIM`, `EQUILIBRAT`, `COMPLET`) n'omplen valors coherents.

### 8.1 Purga del retrocés (`RetrocesPurgaHelper.purgar`)

**Data de tall.** Per a cada tipus amb informació de retrocés, cada expedient té la més restrictiva de:

- **antiguitat**: operacions de més de `PURGA_DIES`;
- **finalització**: tota la informació si l'expedient fa més de `PURGA_DIES_FINALITZAT` que està finalitzat;
- **quota**: com a màxim les `PURGA_MAX_OPERACIONS` més recents. El tall és la data de la (N+1)-èsima.

Si el tipus ja no té el retrocés actiu, s'esborra tot.

**Per què per data.** La purga **sempre talla per data**: esborra tot el que hi ha fins al tall, mai operacions soltes del mig. Retrocedir fins a una operació necessita la informació de totes les posteriors: si se n'hagués esborrat una del mig, el retrocés quedaria incomplet.

**Execució:**

- per lots de `PURGA_LOT` expedients, cadascun en una transacció pròpia;
- s'atura en arribar a `PURGA_DURADA_MAX_MINUTS` i continua a la propera execució;
- **documents orfes**: els que referenciaven les operacions purgades (`a` i `d` dels deltes `DOCUMENT`) i ja no referencia cap operació que quedi s'esborren amb `esborrarDocumentOrfe`;
- "Sense límit" és el 31/12/9999 (`senseLimit()`): Oracle no admet dates posteriors.

**Fitxers i versions.** Amb les operacions s'esborren les seves files de `hel_retroces_document`; un `.pack` s'esborra quan ja no el referencia cap fila (`countByFitxer`). Si un fitxer no es pot llegir (`FitxerNoDisponibleException`), es conserven els documents (13.2).

**Historial del motor** (`HistoricMotorPurgaHelper`, després de l'arxivat de l'auditoria, paràmetre `HISTORIC_PURGA_DIES`): als expedients finalitzats fa més de N dies i **sense cap `RetrocesOperacio`**, `WorkflowEngineApi.purgarHistoric` esborra `ACT_HI_ACTINST`, `ACT_HI_VARINST`, `ACT_HI_DETAIL` (amb el seu `ACT_GE_BYTEARRAY`) i `ACT_HI_TSK_LOG` de l'arrel i dels subprocessos, només si tots han acabat; conserva `ACT_HI_PROCINST`, `ACT_HI_TASKINST` i `ACT_HI_IDENTITYLINK`. Una transacció per expedient; marca `Expedient.historicPurgat` (el treu `desfinalitzar`), i la modal Flux en mostra un avís.

**En acabar**, escriu `RETROCES_PURGAR` (sense expedient, cadena `G`) i actualitza `hel_retroces_purga`.

### 8.2 Auditoria (`AuditoriaArxiuHelper.executar`, dins la mateixa tasca)

Per a cada tipus:

- **Arxivat** (`AUDITORIA_ARXIVAR_MODE = DOCUMENT`, «Arxivar en blocs»; detall a 13.4):
  - **per finalització**: quan l'expedient fa `AUDITORIA_ARXIVAR_DIES_FINALITZAT` dies que està finalitzat, totes les seves files passen a un bloc nou, es purga la informació de retrocés que quedi i s'esborren de la taula;
  - **per antiguitat** (`AUDITORIA_ARXIVAR_DIES_ANTIGUITAT` > 0, `arxivarAntigues`): les operacions antigues d'expedients oberts que no tenen informació de retrocés, no són el retrocés d'una que en té i no tenen punt de retrocés (`AuditoriaAccioRepository.ARXIVABLE`, amb les accions incloses);
  - espera que l'expedient no tingui files pendents de segellar; si `AUDITORIA_ARXIVAR_RESUM`, actualitza l'índex resum;
  - el resultat compta els expedients arxivats per totes dues vies (`HEL_RETROCES_PURGA.ARXIVATS`).
- **Manifests** (`AuditoriaManifestHelper`): els blocs dels dies tancats (13.5).
- **Consultes** (`AUDITORIA_CONSULTES_ARXIVAR_DIES`): el detall passa a blocs `CONSULTES` i en queda una fila `RESUM_DIA` per usuari i dia (13.4).
- **Degradació** (`AUDITORIA_DEGRADAR_ANYS`): `resum_canvis` a null a les files més antigues. Només toca la taula: els blocs arxivats són immutables. No trenca els segells, perquè el segell porta el hash del resum (7.1).
- **Retenció final** (`AUDITORIA_PURGA_ANYS`, des de l'arxivat):
  - anota `ordre_purgat` a les cadenes;
  - esborra les files i els documents d'auditoria arxivada, amb el seu resum;
  - blocs (`purgarBlocs`): cada segment caduca sencer quan ho fa el seu bloc més recent (un segment no es pot retallar, perquè és un fitxer gzip on només s'afegeix).
- **Consultes** (`AUDITORIA_CONSULTES_PURGA_DIES`): `AuditoriaConsultaHelper.purgar`, i els blocs `CONSULTES` amb la mateixa retenció.
- **Files sense tipus**: s'hi apliquen els valors globals.

---

## 9. Consulta de la informació

La informació es pot consultar des de quatre llocs. Tots passen per `ExpedientRegistreService` (o pels helpers de retrocés), que comprova els permisos, llegeix igual les files de la taula i les arxivades en blocs (el desenvolupador no ha de distingir-les), i registra la consulta si el tipus té `AUDITORIA_CONSULTES` (5.14).

| On | Qui | Entrada | Lògica |
| --- | --- | --- | --- |
| Pestanya Registre de l'expedient (`accioAuditoria.jsp`, `tags/helium/registreOperacio.tag`) | Permís de consulta del registre sobre l'expedient | `ExpedientRegistreService.registreFindOperacions`, `registreDetallCanvis`, `registrePrevisualitzarRetroces`, `registreRetrocedir` | `RegistreVista` (helium-back) agrupa per procés o en una sola taula, en detall, per tasques (per estats en els expedients per estats) o per usuaris (5.18, 5.19) |
| Pestanya Estats (expedients per estats) | Igual | `registreFindExpedientCanvisEstat` | Una fila per estada en un estat (5.18) |
| Consultar > Auditoria d'expedients (`/auditoria`, `AuditoriaController`) | Administradors del tipus o de l'entorn | `ExpedientRegistreService.auditoriaFind` / `auditoriaResumFind` | Consulta transversal: totes les operacions d'un entorn o tipus, filtrades per usuari, dates, etc. Inclou les files d'administració (5.13) i les consultes, i fa servir l'índex resum per a les cerques per usuari |
| Administració > Retrocés i auditoria (`/retroces`) | `HEL_ADMIN` | `RetrocesPurgaHelper.estat`, `AuditoriaSegellHelper.omplirEstat` | Darrera purga, volum per tipus, configuració efectiva, emmagatzematge, estat de les cadenes, blocs, segments i manifests; purga manual i verificacions (7.2) |
| API interna `/rest/v1/auditoria` (`AuditoriaRestController`) | Mateixos permisos que la pantalla equivalent | Mateixos serveis | Vegeu la taula de sota |

**Botons de la pestanya Registre**, a més de les vistes:

| Botó | Què fa | On s'explica |
| --- | --- | --- |
| Lupa d'una fila | Detall dels canvis de l'operació (valor anterior i posterior) | 6.4 |
| Icones de retrocés d'una fila | Desfer, retrocedir fins aquí o refer, amb previsualització | 6 |
| Flux | Diagrama i recorregut del motor | 5.20 |
| Punts de retrocés | Crear un punt i tornar-hi | 15 |
| Comparar | Diferències entre dos moments | 15 |
| Consultes | Qui ha consultat l'expedient | 5.14 |
| Verificar integritat | Verifica la cadena de segells de l'expedient | 7.2 |
| Exportar CSV | El registre filtrat, en CSV | — |

**API interna** (`/rest/v1/auditoria`):

| Mètode i ruta | Equivalent a la pantalla |
| --- | --- |
| `GET /expedients/{expedientId}/operacions` | Pestanya Registre |
| `GET /expedients/{expedientId}/operacions/{accioId}/canvis` | Detall dels canvis |
| `GET /expedients/{expedientId}/operacions/{accioId}/retroces` | Previsualitzar un retrocés (paràmetre de mode) |
| `POST /expedients/{expedientId}/operacions/{accioId}/retroces` | Executar-lo (també `documents=<id>:<valor>` per a les versions de documents) |
| `POST /expedients/{expedientId}/integritat` | Verificar integritat |
| `GET /expedients/{expedientId}/consultes` | Consultes de l'expedient |
| `GET /entorns/{entornCodi}` | Consulta transversal (`/auditoria`) |
| `GET /entorns/{entornCodi}/consultes` | Consultes transversals |

---

## 10. Com ampliar-ho

Receptes per als canvis més habituals. Cada una diu quins llocs s'han de tocar perquè la funcionalitat nova quedi auditada i, si cal, es pugui retrocedir. Si un pas no es fa, normalment no falla res de manera visible: simplement l'operació no surt al registre o no es desfà. Per això cal afegir-ne sempre una prova (secció 12).

Dues regles generals:

- **No canviar mai el que ja està desat.** L'ordinal d'`AuditoriaAccioTipus`, els valors de `RetrocesDelta.Tipus` i els noms curts del JSON del BLOB ja són a la base de dades i als fitxers: només s'hi pot **afegir** al final.
- **Passar sempre pels helpers.** El retrocés captura els canvis als helpers (`ExpedientDadaHelper`, `ExpedientDocumentHelper`, `DocumentHelper`) i a l'entitat `Expedient`. Un `repository.save` directe o un SQL no queda capturat.

### 10.1 Afegir una operació nova sobre un expedient

1. Fer-la dins una transacció d'escriptura (`@Transactional`, no `readOnly`).
2. Afegir el tipus **al final** d'`AuditoriaAccio.AuditoriaAccioTipus` (es desa per ordinal; algunes consultes en tenen l'ordinal fix, com `ExplotacioFetsRepository` amb `EXPEDIENT_ANULAR` = 59). Afegir-hi també:
   - la categoria a `AuditoriaAccio.categoriaPer`;
   - els missatges de la pestanya Registre i del CSV (`helium-messages.properties`) i, si el text parla del procés, la variant `auditoria.accio.estats.<tipus>` per als expedients per estats (5.18).
3. Cridar `auditoriaAccioHelper.registrarAccio*` **abans** de fer la feina, de modificar camps de l'expedient i de moure el motor.
4. Modificar dades i documents **només** amb `ExpedientDadaHelper`, `ExpedientDocumentHelper` i `DocumentHelper`. Per executar handlers o scripts, obtenir la `HeliumApi` amb `ExpedientHelper.crearHeliumApi`.
5. Si l'operació mou el procés i ha de poder ser destí d'un retrocés temporal, afegir-la a `RetrocesHelper.AMB_FOTO_MOTOR`. Si cal, revisar també la condició de `temporal` a `tancar`, que ara només és `TASCA_COMPLETAR`.
6. Si té efectes que no es poden desfer, fer-la bloquejant (`RetrocesHelper.marcarBloquejant`, punt d'extensió: avui els bloquejants surten dels handlers `NO_RETROCEDIBLE` i del canvi de `dataFi`).
7. Si captura una excepció i en llança una altra amb un missatge més pobre, cridar abans `RetrocesHelper.marcarError(ex)`.

### 10.2 Fer retrocedible un element nou (p. ex. relacions o terminis)

1. Afegir un valor a `RetrocesDelta.Tipus` i decidir el format de `c` i `a`. **No reutilitzar ni canviar el significat** dels existents: hi ha BLOBs desats amb ells. Si cal un camp nou al delta o a `RetrocesDades`, donar-li un nom curt nou amb `@JsonProperty` (mai el d'un altre camp) i ampliar `RetrocesDadesJsonTest`.
2. Al helper que escriu l'element, cridar un mètode nou de `RetrocesHelper` amb el valor anterior, **abans** del canvi. Seguir el patró de `registrarEnllac`: el primer delta guanya.
3. A `RetrocesHelper.completarDeltes`, calcular el `h` del valor final i descartar-lo si no ha canviat.
4. A `RetrocesExecucioHelper`, afegir-lo a:
   - `valorActual` (mateix format que `a`);
   - `previsualitzarCanvi` (tipus, valors, `NO_RESTAURABLE`);
   - `restaurar`, amb un mètode del helper que torni a avisar el retrocés, perquè es pugui refer;
   - `canviDetall` (detall de la pestanya Registre i comparador);
   - `ambit`.
5. Si referencia fitxers o entitats que la purga ha d'esborrar, ampliar `RetrocesPurgaHelper.afegirDocuments` (o l'equivalent) i `te_documents`.
6. Afegir proves a `RetrocesHelperTest` i `RetrocesExecucioHelperTest`.

**Alternativa per a un handler concret:** si el canvi només es fa des d'un handler, es pot fer retrocedible el handler en comptes de l'element, com els d'interessats (5.12): desar l'estat anterior amb `setDadaRetroces` (cal un mètode de consulta a `HeliumApi`), desfer-lo a `retrocedir` i permetre els mètodes d'escriptura a `HeliumApiNomesLectura.PERMESOS`. No cobreix els canvis fets des de la pantalla.

### 10.3 Afegir un camp de l'expedient retrocedible

Cal tocar dos llocs: afegir-lo a `RetrocesHelper.campsExpedient` (en text) i a `RetrocesExecucioHelper.restaurarCampExpedient`, i, si és una data o una referència, també a `valorCampExpedient`.

Si el seu canvi no es pot desfer restaurant el valor (com `dataFi`), tractar-lo com a bloquejant a `tancar`.

### 10.4 Handlers

- **Predefinit nou.** Anotar la implementació (`logic/bpmn`) amb `@HeliumRetroces(...)` o implementar `HeliumBpmnHandlerRetrocedible`. Omplir el camp `retroces` de `handlersPredefinits.json`. `CatalegHandlersPredefinitsTest` comprova que coincideixen.
- **Retrocedible.** A `execute`, `heliumApi.setDadaRetroces("clau", valor)` amb el que calgui per desfer. `retrocedir` ha de ser **idempotent** (fer servir `getClauIdempotencia`) i només pot fer servir la `HeliumApi` de lectura.
- **Handler propi** (d'un dissenyador, carregat dels recursos): el mateix que un predefinit, però el mode es llegeix del bytecode (`DissenyServiceImpl.modeRetroces`). El manual per a dissenyadors és `helium-disseny/README.md`.
- **Acció script.** No cal tocar codi: el dissenyador hi posa un `scriptRetroces` (5.6). Si l'script de retrocés necessita una variable o un mètode nou, cal afegir-lo també al catàleg de l'editor (`ScriptEditorController`, context `retroces`) i documentar-lo amb Javadoc (`DadesRetroces`, `HeliumApi`), que l'editor mostra com a ajuda.
- **Si `retrocedir` necessita un mètode d'escriptura nou de `HeliumApi`** (p. ex. cancel·lar una notificació), afegir-lo a `HeliumApiNomesLectura.PERMESOS`. Només si desfà un efecte extern i no toca dades de l'expedient.

### 10.5 Afegir un paràmetre de configuració

1. Afegir una entrada a `RetrocesParametreEnumDto` (helium-commons): grup, secció, codi (`es.caib.helium.retroces.*` / `es.caib.helium.auditoria.*`), tipus, valor per defecte, si és per tipus i mínim.
2. Afegir els missatges `retroces.parametre.<NOM>` i `.info`. La UI i la validació són genèriques (`tags/helium/retrocesParametres.tag`).
3. Afegir un getter a `RetrocesConfig`.
4. Actualitzar l'annex A d'aquest document i la llista de l'script SQL.

### 10.6 Auditar un servei d'administració nou

- Afegir-lo al punt de tall `administracio` d'`AuditoriaAspecte`.
- Si els seus mètodes d'escriptura no coincideixen amb `AuditoriaAdminHelper.ESCRIPTURA`, ampliar el patró.
- Si és de configuració (no de disseny), afegir-lo a `CONFIGURACIO`.
- Perquè la fila surti al tipus correcte, els paràmetres s'han de dir `expedientTipusId`, `entornId` o `definicioProcesId`, o s'ha d'ampliar `Ambit.afegir`.

### 10.7 Registrar una consulta nova

- Cridar `auditoriaConsultaHelper.registrar(expedient, element, id, descripcio)` al mètode de lectura del servei, després de comprovar els permisos.
- Si l'element és nou, afegir-lo a `AuditoriaConsultaElementEnumDto` i als missatges.

### 10.8 Afegir una columna a `hel_auditoria_accio`

Decidir primer si **ha de formar part del segell**. Si la columna es fixa en inserir la fila i no canvia mai:

1. Afegir-la al final de `AuditoriaSegellHelper.contingut` i **pujar `VERSIO`**.
2. Fer que la verificació calculi les files antigues amb el format de la seva versió. Ara no es desa la versió per fila: caldria afegir-la.

En tots els casos, afegir-la també a:

- `AuditoriaArxiuHelper.Fila` (`de` i `aLog`), perquè no es perdi en arxivar i desarxivar. Els blocs ja arxivats no la tindran: en llegir-los, ha de quedar a null;
- `AuditoriaAccioDto` i el conversor, si s'ha de mostrar;
- l'script SQL de la versió i l'esquema complet.

---

## 11. Trampes conegudes

Errors que ja s'han comès o que és fàcil cometre. La majoria no fallen de seguida: es manifesten setmanes després, quan algú intenta retrocedir o verificar la integritat.

**Captura**

- **Escriptures directes als repositoris** (`ExpedientDadesRepository`, `ExpedientDocumentRepository`, `DocumentStoreRepository`) no es capturen: el retrocés no les desfarà. Els camps de l'expedient sí, perquè es comparen.
- **Transaccions de només lectura** no capturen res. Un mètode `readOnly` que escrigui perd la informació de retrocés.
- **REQUIRES_NEW crea una operació independent**, amb la seva arrel i la seva fila de retrocés.
- **Tasques de script BPMN** (`HeliumScriptTaskActivityBehavior`): les dades que modifiquen amb `heliumApi` es capturen, però no deixen cap compensació (no tenen script de retrocés), i per tant la previsualització no avisa de possibles efectes externs. Les tasques `flowable:class` que no són handlers de Helium no passen per cap d'aquests camins: no hi ha compensació ni foto prèvia dels camps.
- **La foto dels camps es fa en obrir l'operació.** Un `set` sobre l'expedient abans de la primera fila d'auditoria de la transacció no es detecta com a canvi d'aquella operació.
- **El context es tanca a `beforeCommit`.** Els canvis fets en *listeners* posteriors al commit no es capturen.

**Format desat**

- **`accio_tipus` es desa per ordinal.** Un valor nou sempre va al final de l'enum. Reordenar-lo o esborrar-ne un canvia el significat de totes les files existents i trenca els segells (el contingut segellat porta el nom).
- **No desar mai una `AuditoriaAccio` ja segellada carregant-la i desant-la sencera.** Trepitjaria el segell, que s'escriu amb un update massiu. Fer servir un update específic, com fan el segellat, la degradació i la desvinculació.
- **Modificar `RetrocesDelta`, `RetrocesDades`, `RetrocesCompensacio` o `EstatMotorDto`.** Hi ha BLOBs desats amb el format actual. Afegir camps és segur (`FAIL_ON_UNKNOWN_PROPERTIES = false` i `NON_EMPTY`/`NON_DEFAULT`); a `RetrocesDades` i a la foto del motor, amb un nom curt nou (`@JsonProperty`; la foto, al mix-in d'`EstatMotorJson`). Canviar-ne el significat o el nom curt, no. Per reanomenar un camp Java, mantingueu el nom JSON o afegiu l'antic a `@JsonAlias` (el canvi de `retrocesLogIdAnterior` a `retrocesAccioIdAnterior` en va ser un exemple).

**Funcionament**

- **Retrocés i auditoria estan desacoblats a propòsit.** Purgar `hel_retroces_operacio` no ha de tocar mai `hel_auditoria_accio`.
- **Mètodes cridats a través d'un proxy (`@Lazy`, CGLIB) han de ser públics.** Un mètode package-private s'executa sobre el proxy amb els camps a null (va trencar `AuditoriaArxiuHelper.executar` i `RetrocesPurgaHelper.purgarTot`).
- **No referenciar `arxiuContingut` ni `dades` en JPQL**: són accessors que decideixen entre BD i fitxer; els camps mapats són `contingutBd` i `dadesBd`.
- **Esborrats massius de `RetrocesOperacio`** han de registrar abans els seus fitxers (`findFitxersFins`/`findFitxersByExpedientId` → `esborrarEnConfirmar`), o els `.pack` queden orfes.
- **Les compensacions s'executen fora de la transacció del retrocés** (el seu estat es desa en REQUIRES_NEW). La resta del retrocés és una sola transacció.
- **Retrocés en curs.** Mentre un expedient té la marca de `hel_retroces_en_curs`, qualsevol modificació auditada des d'un altre fil o node (també timers i jobs) falla amb `ValidacioException`. Un job que falli per això el reintenta Flowable; un procés propi que modifiqui expedients en segon pla ha de preveure-ho.
- **Ordenar per data, no per id.** Les seqüències tenen salt de 50 i cada node en reserva un bloc: l'id no és cronològic entre nodes. Totes les consultes d'operacions ordenen per `data` (i per id només per desempatar).
- **Oracle desa el text buit com a null.** Un valor que passa de `""` a null (o a l'inrevés) no és un canvi real: compareu-los com a iguals (com fa `campsExpedient` amb `estatsPrevis`), o sortirà un delta fantasma.
- **Índex de files pendents de segellar.** L'expressió de `findPendentsSegellar` ha de ser exactament la de l'índex `HEL_AUDACC_PENDENT_I`; si no, Oracle recorre tota la taula cada minut.
- **Fusions amb `helium-4.0`.** Aquella branca encara no té retrocés: en fusionar, revisar que no torni a amagar la pestanya Registre dels tipus per estats, que no torni a introduir noms antics (`ExpedientLog`, `ExpedientLoggerHelper`, `hel_registre`) i que el codi nou que modifiqui expedients passi pels helpers.

---

## 12. Proves automàtiques

Hi ha tres tipus de proves, segons el que necessiten:

- **Proves de lògica amb Mockito** (helium-service, helium-back): els helpers amb els repositoris i el motor simulats. Són ràpides i són on va la majoria de casos (captura, previsualització, purga, segells).
- **Proves del motor amb H2** (helium-flowable): un Flowable real en memòria que desplega BPMN de prova i comprova que la foto i la restauració deixen el procés on toca. Qualsevol canvi a `EstatMotorFlowable`, `MultiInstanciaFlowable` o `ReactivacioProcessosFlowable` n'ha de tenir una.
- **Proves manuals contra Oracle**, a l'aplicació (vegeu el final de la secció).

Com executar-les (des de l'arrel del repositori):

```bash
./mvnw -pl helium-service -am test -Dtest='Retroces*Test,Auditoria*Test' -Dsurefire.failIfNoSpecifiedTests=false
./mvnw -pl helium-flowable -am test -Dtest='HeliumRetroces*Test,HeliumReactivacio*Test,HistoricMotor*Test' -Dsurefire.failIfNoSpecifiedTests=false
./mvnw -pl helium-service -am test -Dtest='RetrocesExecucioHelperTest#nomDelMetode' -Dsurefire.failIfNoSpecifiedTests=false   # una sola prova
```

| Prova | Mòdul | Què cobreix |
| --- | --- | --- |
| `RegistreVistaTest` | helium-back | Vista per estats de la pestanya Registre |
| `RetrocesHelperTest` | helium-service | Captura, deltes, resum, intents fallits, canvi d'estat |
| `RetrocesExecucioHelperTest` | helium-service | Previsualització, modes, conflictes, límits, saga, E7, desfer un canvi d'estat, versions de documents (`elsDocumentsEsRetrocedeixenALaVersioTriada`, `unDocumentSignatNoTornaAUnaVersioAnterior`) |
| `RetrocesPurgaHelperTest` | helium-service | Purga, data "sense límit", fitxers `.pack` i fitxers no disponibles |
| `AuditoriaArxiuHelperTest` | helium-service | Arxivat en blocs (finalització i antiguitat), lectura transparent, desarxivat, consultes resumides i detall arxivat |
| `AuditoriaManifestHelperTest` | helium-service | Manifests diaris, cadena i signatura |
| `RetrocesDadesJsonTest` | helium-service | Format compacte de `RetrocesDades` i la foto del motor: anada i tornada, sense valors per defecte, lectura del format antic |
| `MagatzemFitxersTest` | helium-service (`logic.helper`) | Fitxers de documents i `.pack` del retrocés (amb `EmmagatzematgePluginSistemaFitxers`), BD/fitxer, entrades mortes, creació del plugin per propietats (nova, antiga i classe no vàlida) |
| `RetrocesEnCursHelperTest` | helium-service | Marca de retrocés en curs |
| `HistoricMotorFlowableTest` | helium-flowable | Purga de l'historial del motor |
| `AuditoriaSegellHelperTest` | helium-service | Segellat, verificació, manipulacions |
| `AuditoriaConsultaAdminTest` | helium-service | Consultes i accions d'administració |
| `RetrocesConfigTest` | helium-service | Valors globals, per tipus i per defecte; paràmetres que eren propietats; `RETROCES_FITXERS` sense plugin d'emmagatzematge |
| `CatalegHandlersPredefinitsTest` | helium-service | El catàleg i les anotacions `@HeliumRetroces` coincideixen |
| `DissenyHandlersRetrocesTest` | helium-service | Mode de retrocés dels handlers propis llegit del bytecode (també per una base abstracta o anotació heretada) |
| `ExpedientHelperAccioScriptTest` | helium-service | Una acció script d'un expedient per estats desa el seu script de retrocés com a compensació |
| `ExpedientTipusImportacioRetrocesTest` | helium-service | Exportar/importar el tipus porta els interruptors i els paràmetres de retrocés |
| `TascaServiceImplCompletarTest` | helium-service | Les dades del formulari passen al procés abans que el motor continuï (les veuen els handlers i queden a la mateixa operació) |
| `CatalegHandlersTest` | helium-intellij-plugin | El plugin d'IntelliJ indica si els handlers propis són retrocedibles |
| `HeliumRetrocesMotorFlowableTest` | helium-flowable | Foto i restauració del motor (lineal, paral·lel, subprocés, timers, moviments N→M amb bifurcacions niades i subprocés incrustat, fotos sense execucions) amb H2 |
| `HeliumReactivacioProcessosFlowableTest` | helium-flowable | Reactivació de processos acabats: mateix id, tasca amb el responsable de les dades de Helium (sense variables del motor; només l'iniciador), historial reobert, sense tornar a executar l'inici; tornar a una crida amb un subprocés nou; niats; activitat de crida multiinstància; procés principal acabat (amb el subprocés on esperava, a una tasca) i esborrat (bloquejat) |
| `HeliumRetrocesMultiinstanciaFlowableTest` | helium-flowable | Multiinstància paral·lela i seqüencial de tasques i de subprocessos incrustats: desfer una instància o un pas dins una instància, entrar-hi des de després (sense tornar a executar el pas automàtic inicial), refer, sortir-ne; activitat de crida multiinstància (desfer dins un subprocés, subprocés acabat, sortir-ne); element no simple i foto anterior |

Les proves funcionals manuals contra Oracle són a les seccions 14 i 16 del document d'implementació ([`implementacio-retroaccio-auditoria.md`](implementacio-retroaccio-auditoria.md)). Per provar a l'aplicació local, els tipus `REG_FLOW` (per flux) i `REG_ESTAT` (per estats) tenen el retrocés activat i accions de prova.

## 13. Emmagatzematge: plugin, versions de documents i auditoria en blocs

Implementa `docs/proposta-emmagatzematge-retroces-auditoria.md`.

**Per què.** La informació de retrocés (BLOBs, documents conservats) i l'auditoria arxivada són grans, s'escriuen molt i es llegeixen poc. A la base de dades ocupen l'espai més car i fan créixer les còpies de seguretat. Aquest capítol explica com es poden treure de la BD sense que la resta de Helium se n'assabenti:

- **13.0–13.1**: la capa d'accés (un plugin i `MagatzemFitxers`), que decideix si un contingut va a la BD o fora;
- **13.2**: la informació de retrocés fora de la BD (fitxers `.pack`);
- **13.3**: les versions anteriors dels documents, perquè un retrocés pugui tornar un document a una versió concreta;
- **13.4–13.5**: l'auditoria arxivada en blocs i els manifests que en garanteixen la integritat;
- **13.6**: tres paràmetres que abans eren propietats.

Tot és opcional: sense plugin d'emmagatzematge configurat, tot continua a la base de dades i funciona igual.

### 13.0 Plugin d'emmagatzematge (`EmmagatzematgePlugin`)

Tot l'accés a l'emmagatzematge fora de la base de dades passa pel plugin `EmmagatzematgePlugin` (helium-plugin, `integracio.plugins.emmagatzematge`), perquè cada implantació pugui fer servir el seu sistema (carpeta compartida, servei d'objectes...).

- **Contracte**: operacions de bytes sobre rutes relatives que decideix Helium (amb `/`):
  - `desar(ruta, bytes)`: contingut nou, immutable, escriptura atòmica (documents, manifests, signatures);
  - `afegir(ruta, bytes) → posició`: afegeix al final, durable en retornar i segur entre fils del node (`.pack` de retrocés i segments d'auditoria; les rutes porten el node, de manera que dos nodes no afegeixen mai a la mateixa);
  - `llegir(ruta)` i `llegir(ruta, posició, longitud)`, `existeix`, `esborrar`, `getDescripcio` (per a `/retroces`);
  - errors: `ContingutNoTrobatException` (no existeix) i `EmmagatzematgeException`; Helium els converteix en `FitxerNoDisponibleException`.
- **El format és de Helium**, no del plugin: `PaquetsRetroces` munta l'entrada sencera (capçalera + JSON gzip) i la passa en una sola crida a `afegir`; en llegir en comprova capçalera i hash. `SegmentsAuditoria` fa el mateix amb els blocs gzip. Un plugin nou no ha d'entendre res d'això.
- **Configuració**:
  - `es.caib.helium.plugin.emmagatzematge.class`: classe del plugin, amb constructor `(String prefix, Properties propietats)`; rep les propietats amb el prefix `es.caib.helium.plugin.emmagatzematge.`;
  - sense classe però amb carpeta arrel (`es.caib.helium.plugin.emmagatzematge.fitxers.arrel` o l'antiga `es.caib.helium.fitxers.arrel`), la implementació per defecte `EmmagatzematgePluginSistemaFitxers` (helium-plugin-impl);
  - sense cap de les dues, no hi ha emmagatzematge extern: tot a la base de dades.
- **Implementació per defecte** (`EmmagatzematgePluginSistemaFitxers`): arbre de carpetes que una persona pot recórrer; `desar` escriu un temporal i el mou (atòmic); `afegir` escriu al final amb `fsync`, sincronitzat per fitxer; cap ruta pot sortir de l'arrel.
- **Instanciació**: `MagatzemFitxers` (helium-persistence) el crea per reflexió en arrencar; helium-persistence només depèn de la interfície. Les proves fan `MagatzemFitxers.setPlugin(new EmmagatzematgePluginSistemaFitxers(carpeta))`.
- **Capa web**: no llegeix propietats; pregunta `ParametreService.isEmmagatzematgeExtern()` (llindars de captura, validació de `RETROCES_FITXERS`). `/retroces` mostra la descripció del plugin.
- A la resta del capítol, «arrel», «fitxer» i «carpeta» volen dir una ruta dins el plugin; amb la implementació per defecte, literalment.

### 13.1 `MagatzemFitxers` (helium-persistence, `persistence.fitxers`)

- S'activa si hi ha plugin d'emmagatzematge (13.0). Estat estàtic que el component fixa en arrencar.
- `es.caib.helium.fitxers.abast`: `RETROCES_AUDITORIA` (defecte) = només l'auditoria arxivada (i el retrocés si `RETROCES_FITXERS`); `TOTS` = també els documents dels expedients (`<arrel>/documents/<tipus>/<expedient>/<nom>_<8 caràcters>.<ext>`; sense expedient, `<carpeta>/_altres/<yyyy>/<MM>/`).
- La carpeta de l'expedient la dona `CarpetaFitxersHelper` (`ResolutorCarpeta`); noms sanejats a `[A-Za-z0-9._-]`.
- Transparent: una columna `fitxer` (script 4.0.1/06) guarda el camí relatiu i la columna de contingut queda a null. `DocumentStore.getArxiuContingut/setArxiuContingut` i `RetrocesOperacio.getDades/setDades` decideixen on llegir i escriure.
- Els fitxers de documents són immutables: contingut nou = fitxer nou, que s'esborra si la transacció es desfà; el substituït, o el d'una entitat esborrada (`@PostRemove`), s'esborra en confirmar.
- Un fitxer que no es pot llegir (no existeix, sense plugin, hash diferent) llança `FitxerNoDisponibleException`.

### 13.2 Retrocés a l'emmagatzematge extern (`.pack`)

- Paràmetre global `RETROCES_FITXERS` (Paràmetres aplicació > Retrocés, apartat Emmagatzematge). Cal el plugin: el desat ho valida (`SENSE_ARREL`). `RetrocesConfig.recarregar` el passa a `MagatzemFitxers.setRetroces` (`isActiuRetroces`).
- `PaquetsRetroces` afegeix cada operació com una entrada (capçalera `HRP1` + id de l'acció + id de l'expedient + longitud + SHA-256, i després el JSON gzip) a una ruta per expedient, mes i node: `retroces/<codi entorn>/<codi tipus>/<expedient>/<yyyyMM>-<node>.pack` (`CarpetaFitxersHelper.carpetaRetroces`; node = `es.caib.helium.node`, `jboss.node.name` o el nom de l'equip), en una sola crida a `EmmagatzematgePlugin.afegir` (durable). La fila apunta a l'entrada amb `fitxer`/`posicio`/`longitud`/`hash`.
- Les dades reescrites (`desarCompensacions`) i les transaccions desfetes deixen entrades mortes. `actualitzarDades` (REQUIRES_NEW) escriu el fitxer dins aquella transacció i l'entitat exterior se sincronitza amb `sincronitzar` (sense un segon fitxer).
- Cada fila es llegeix d'on es va desar: canviar el mode no mou res (no hi ha migració).
- Amb el mode actiu, `VALOR_MAX_BYTES` i `DOCUMENT_MAX_BYTES` no s'apliquen ni es mostren (`RetrocesParametreEnumDto.isLlindarCaptura`).
- `FitxerNoDisponibleException`: la previsualització la converteix en error, el detall de canvis en avís (amb el resum de l'auditoria), el comparador en avís i la purga en "conservar els documents".
- `/retroces` mostra el plugin (`getDescripcio`), el mode, les files i fitxers a l'emmagatzematge extern i comprova amb `existeix` que els fitxers hi siguin (màxim 5 s).

### 13.3 Versions de documents per al retrocés

- El primer canvi de contingut d'un document dins una operació en desa l'estat anterior al delta (`RetrocesHelper.estatAnteriorDocument`):
  - document a l'Arxiu: amb el paràmetre global `ARXIU_VERSIONAT` només la versió de l'Arxiu (`arxiuVersio`); si no, el contingut descarregat;
  - altres documents: el contingut (fins a `DOCUMENT_MAX_BYTES`; sense límit en mode fitxers).
- Mai els signats, registrats o notificats (`motiuDocumentNoRestaurable`): el seu contingut s'ha fet servir fora de Helium.
- `RetrocesDelta.v` = la versió de l'Arxiu que va deixar l'operació (`documentArxiuActualitzat`, des de `DocumentHelper.postProcessarDocument`).
- Cada versió conservada té una fila a `hel_retroces_document` (document, log de l'operació, data, origen `ARXIU`/`HELIUM`, versió i nom de l'Arxiu). S'esborra amb les operacions (purga) i amb l'expedient: les versions només viuen mentre hi ha informació de retrocés.
- **Previsualització**: apartat «Documents» (`RetrocesPrevisualitzacioDto.documents`, `RetrocesDocumentDto`) amb un desplegable per document: `ACTUAL` o una versió conservada (valor = log de l'operació que precedeix), preseleccionada la del punt de destí. Un conflicte en un document es converteix en una tria explícita; els exclosos només ofereixen `ACTUAL` i el canvi és `NO_RESTAURABLE`; avís si la versió actual de l'Arxiu no és la que va deixar Helium. Les tries van com a `document_<id>` (UI) o `documents=<id>:<valor>` (API interna) a `registreRetrocedir(..., Map<Long,String>)` → `RetrocesExecucioHelper.executar(..., versionsDocuments)`.
- **Pestanya Documents**, modal «Historial de versions»: apartat «Versions conservades per al retrocés» (`ExpedientDocumentService.findVersionsRetroces/arxiuFindVersioRetroces/restaurarVersioRetroces`) per descarregar-ne o restaurar-ne una. Restaurar és una operació `PROCES_DOCUMENT_VERSIO_RESTAURAR` (capturada: es pot desfer). Restaurar un document de l'Arxiu hi torna a pujar el contingut antic com una versió nova (`DocumentHelper.restaurarDocument`).
- En mode fitxers, esborrar un document que no és a l'Arxiu i té el contingut a la BD el passa a la informació de retrocés (`conservarDocumentEsborrat`).

### 13.4 Auditoria arxivada en blocs

- `AuditoriaArxiuHelper` (dins la purga programada) escriu cada lot de files en un **bloc** (`AuditoriaBloc`): JSONL gzip amb SHA-256.
- Amb plugin d'emmagatzematge, el bloc és un membre gzip afegit (`EmmagatzematgePlugin.afegir`) al segment `auditoria/<tipus>/<yyyy>/<MM>-<node>.jsonl.gz` (`SegmentsAuditoria`; amb la implementació per defecte, el segment sencer es llegeix amb `zcat`). Sense plugin, a la BD (`contingut`).
- Els blocs no es reescriuen mai; un expedient en pot tenir diversos. `Expedient.auditoriaDataArxivat` marca que en té (`teArxivada`). Abans dels blocs, l'auditoria d'un expedient s'arxivava en un document intern (`Expedient.auditoriaDocumentId`/`auditoriaHash`): els expedients arxivats amb aquell format es continuen llegint igual, però ja no se n'escriuen de nous.
- `registreFindOperacions`, `detallCanvis` i la verificació de cadenes llegeixen l'arxivat de manera transparent (hash comprovat; `IllegalStateException` si falla). La pestanya Registre ordena per data (i id) les files arxivades i les de la taula.
- Esborrar l'expedient torna les files a la taula (`desarxivar`); els bytes queden morts al segment.
- **Consultes** (`AUDITORIA_CONSULTES_ARXIVAR_DIES`): el detall de cada expedient passa a un bloc `CONSULTES` (`auditoria/<tipus>/consultes/...`, retenció `AUDITORIA_CONSULTES_PURGA_DIES`) i en queda una fila `RESUM_DIA` per usuari i dia a `hel_auditoria_consulta` (`consultes` = quantes; `element_id` = id del bloc). Pantalles i paginació no canvien. El detall es pot veure des de la modal de consultes de la pestanya Registre (`registre/consultes/{id}/detall`, amb «Tornar») i des de `/auditoria` (`auditoria/consultes/{id}/detall`), via `AuditoriaArxiuHelper.consultesArxivades` (hash verificat; `ExpedientRegistreService.registreConsultesArxivades/auditoriaConsultesArxivades`).
- **Dades sensibles**: amb `AUDITORIA_VALORS`, les dades "No retrocedir valor" només surten pel nom al resum.

### 13.5 Manifests

- `AuditoriaManifestHelper`: per a cada dia tancat, llista els blocs (fins a 1000 per manifest) amb el seu hash i el hash del manifest anterior (cadena global). Es desa a `auditoria/manifests/<yyyy>/<yyyyMMdd>-<id>.json` o a la BD.
- Amb el paràmetre global `AUDITORIA_MANIFEST_SIGNAR`, es signa en servidor (`PluginHelper.firmaServidorContingut`, TD99; fitxer `.sig`); si falla, es reintenta a la propera execució.
- `/retroces` mostra blocs, segments i manifests, i «Verificar els manifests» (opcionalment també els blocs; màxim 2 min, `TascaProgramadaService.verificarManifestsAuditoria`). No es verifica la signatura (annex B).

### 13.6 Paràmetres que abans eren propietats

`RETROCES_FITXERS`, `ARXIU_VERSIONAT` i `AUDITORIA_MANIFEST_SIGNAR` eren propietats del sistema amb el mateix codi. Sense valor global desat, `RetrocesConfig` pren la propietat (`RetrocesParametreEnumDto.isPropietatInicial`, mapa `propietats` a part dels valors desats), i la pantalla la mostra com a «Per defecte» (`ParametreService.retrocesParametresDefecte`). L'arrel, l'abast, el node i la clau dels segells continuen sent propietats.

---

## 14. Marca "retrocés en curs"

**Per què.** Un retrocés pot trigar (compensacions externes, moure el motor) i, mentrestant, un altre usuari o un timer podria modificar el mateix expedient: el retrocés trepitjaria aquell canvi o el deixaria a mitges. La marca bloqueja l'expedient durant el retrocés.

`RetrocesEnCursHelper` (`logic/retroces`), taula `HEL_RETROCES_EN_CURS` (expedient, usuari, data d'inici; script `4.0.1/06`).

- **Posar-la.** `RetrocesExecucioHelper.executar`, després de validar la previsualització i abans de `executarCompensacions`: `marcar(expedientId, usuari)` en una transacció REQUIRES_NEW (visible de seguida als altres fils i nodes). Primer esborra una marca caducada del mateix expedient; si n'hi ha una de vigent, la clau primària fa fallar l'inserció i es llança `ValidacioException` ("ja té un retrocés en curs"): no hi pot haver dos retrocessos alhora del mateix expedient.
- **Treure-la.** Una sincronització de la transacció del retrocés la treu a `afterCompletion` (confirmada o desfeta, també si una compensació falla i l'operació queda `PARCIAL`), en una transacció nova. Si no es pot treure, caduca.
- **Efecte.** `RetrocesHelper.crearOperacio`, que s'executa a la primera modificació auditada de l'expedient en cada transacció (tramitació, dades, documents, tasques, accions, timers i jobs del motor), crida `comprovar`: si un altre fil o node té la marca vigent, `ValidacioException` amb l'usuari i l'hora. El fil que l'ha posada n'està exempt (ThreadLocal), perquè el mateix retrocés ha de poder modificar l'expedient. Les consultes no es bloquegen. Un job del motor que hi topi falla i Flowable el reintenta.
- **Caducitat.** 30 minuts (`CADUCITAT_MS`): una marca més antiga es considera abandonada (node aturat a mig retrocés) i no bloqueja.
- **Límit.** Una transacció que ja havia obert la seva operació abans que es posés la marca pot acabar; el retrocés ho detecta com a conflicte (hash) quan es torni a previsualitzar o, si ja s'ha executat, la tramitació posterior queda registrada com a operació normal.
- Prova: `RetrocesEnCursHelperTest`.


## 15. Punts de retrocés amb nom i comparador d'estat

**Per què.** Retrocedir «fins aquí» només es pot fer a l'operació que completa una tasca. Un punt amb nom permet marcar qualsevol moment (p. ex. «abans d'enviar a signar») i tornar-hi després; el comparador mostra què ha canviat entre dos moments sense tocar res.

**Punts** (`HEL_RETROCES_PUNT`: expedient, `log_id`, `abans`, nom, usuari, data, origen USUARI/HANDLER; script `4.0.1/06`).

- Un punt és un moment de l'expedient ancorat a una operació (fila arrel de l'auditoria): l'estat just **després** (punts dels usuaris, l'estat actual quan el marquen: darrera operació per data) o just **abans** (punts dels handlers, que s'executen dins una operació).
- Handler predefinit `ExpedientPuntRetrocesHandler` (paràmetre `nom`, catàleg `EXPEDIENTS`, `SENSE_EFECTES_EXTERNS`) → `HeliumApi.expedientPuntRetroces(nom)` (també des dels scripts) → `RetrocesHelper.marcarPunt`: afegeix el nom a `OperacioExpedient.punts` i `tancar` el desa amb l'id de l'arrel. Si l'operació no té cap altre canvi, el punt fa que es creï igualment l'operació (automàtica si no n'hi havia). Sense auditoria al tipus, no fa res. La `HeliumApi` de només lectura de les compensacions no el permet.
- **Tornar-hi**: `RetrocesPuntHelper.operacioRetroces` busca la primera operació amb informació de retrocés que no forma part de l'estat del punt i la previsualització/execució es fa amb el mode `PUNT`. Mode `PUNT` a `calcularPla`: totes les operacions des d'aquesta (`findPosteriors`, també les retrocedides i els retrocessos: desfent els deltes de la més recent a la més antiga s'arriba a l'estat d'abans), sense conflictes (com el temporal), i `pla.motor` = la foto de la més antiga que en té (tramitar una tasca, retrocedir tasques o refer); si cap en té, el motor no es mou. Si el procés principal ha finalitzat i no hi ha foto, no es pot. El log del retrocés és `EXPEDIENT_RETROCEDIR_TASQUES` si mou el motor (en desa la foto, es pot refer) i `EXPEDIENT_RETROCEDIR` si no.
- S'esborren amb l'expedient i amb "Eliminar informació de registre" (sense deltes ja no serveixen). La purga per antiguitat no els toca: si les operacions posteriors s'han purgat, "Tornar-hi" queda desactivat amb el motiu.
- UI: botó "Punts de retrocés" a la pestanya Registre (`expedient/registrePunts.jsp`: llista, comparar amb ara, tornar-hi, esborrar, marcar-ne un de nou). Crear i esborrar: LOG_MANAGE, SUPERVISION o ADMINISTRATION; consultar: LOG_READ o ADMINISTRATION.

**Comparador** (`RetrocesExecucioHelper.comparar(expedient, Tall des, Tall fins)`, botó "Comparar", `expedient/registreComparar.jsp`).

- Moments (`RetrocesPuntHelper.moments`): inici, després de cada operació, cada punt (al seu lloc) i ara. Un `Tall` és (data, inclou): les operacions amb data anterior (o igual si `inclou`) formen part de l'estat del moment. Si el primer moment és posterior al segon, s'intercanvien.
- Per a cada element modificat per les operacions de l'interval (`RetrocesOperacio` per data): valor al primer moment = anterior del primer delta; valor al segon = el que va deixar el darrer delta, calculat com a `detallCanvis` (anterior del primer delta posterior al segon moment o, si no n'hi ha, el valor actual si el hash coincideix). Es combina el primer i el darrer delta en un de sol i es reutilitza `canviDetall`. Els elements que tornen al valor inicial no surten.
- Les operacions de l'interval amb resum de canvis però sense `RetrocesOperacio` (retrocés inactiu o purgat) es compten i generen un avís.
- No modifica res. Proves: `RetrocesExecucioHelperTest.comparadorEntreDosMomentsAmbElsDeltesDEntremig`, `tornarAUnPuntDesDUnaOperacioQualsevolAmbLaFotoDeLaPrimeraQueEnTe`, `RetrocesHelperTest.unPuntMarcatPerUnHandlerSAncoraAbansDeLOperacio`.

---

## Annex A. Configuració

### A.1 Propietats del fitxer de configuració

| Propietat | Valors | Funció |
| --- | --- | --- |
| `es.caib.helium.plugin.emmagatzematge.class` | Classe | Plugin d'emmagatzematge extern (13.0). Opcional si s'indica la carpeta arrel |
| `es.caib.helium.plugin.emmagatzematge.fitxers.arrel` (abans `es.caib.helium.fitxers.arrel`) | Carpeta | Arrel de la implementació per defecte (sistema de fitxers). Sense plugin, tot va a la BD |
| `es.caib.helium.fitxers.abast` | `RETROCES_AUDITORIA` (defecte) / `TOTS` | Què va a l'emmagatzematge extern |
| `es.caib.helium.node` | Text | Nom del node als noms dels `.pack` i segments (si no, `jboss.node.name` o el nom de l'equip) |
| `es.caib.helium.auditoria.segell.clau` | Text secret (p. ex. `openssl rand -hex 32`). Buit o absent = sense clau | Clau HMAC dels segells. Sense clau es fa servir SHA-256, que detecta canvis accidentals però no un atacant que recalculi la cadena. **No és un paràmetre** perquè qui pot escriure a la base de dades no la pugui llegir. **No s'ha de canviar** sense un procediment de rotació (no implementat): les files segellades amb la clau anterior deixarien de verificar-se |

### A.2 Paràmetres (`RetrocesParametreEnumDto`)

Es desen a `hel_parametre` (globals: Administració > Paràmetres aplicació, pestanyes Retrocés i Auditoria) i, els marcats "per tipus", a `hel_expedient_tipus_param` (pipella "Retrocés i auditoria" del tipus).

- **Precedència:** tipus → global → defecte de l'enum.
- **Propagació:** s'apliquen sense reiniciar. Al node on es desen, en confirmar; a la resta, en un minut com a màxim (`RetrocesConfig.refrescar`).
- **Retrocés actiu.** A més del paràmetre `ACTIU`, el tipus d'expedient ha de tenir marcades les opcions **"Amb retroacció"** (`ExpedientTipus.ambRetroaccio`) i **"Amb auditoria"**.
- **Auditoria activa.** Marca **"Amb auditoria"** del tipus (`ExpedientTipus.ambAuditoria`, per defecte activada; `RetrocesConfig.isAuditoriaActiva`).
  - Sense auditoria, `RetrocesHelper` no obre operacions i `desarAccio` no desa la fila: no hi ha auditoria de l'expedient, informació de retrocés ni registre de consultes.
  - La retroacció necessita l'auditoria. El validador i el servei la rebutgen sense auditoria.
  - Les files d'administració (sense tipus) s'auditen sempre.
  - Les dues marques s'editen amb caselles al formulari del tipus i amb interruptors (a la dreta de la capçalera, amb tooltip) als apartats Retrocés i Auditoria de la pipella "Retrocés i auditoria" (`retrocesParametresUpdate(id, ambRetroaccio, ambAuditoria, valors)`). Amb l'interruptor apagat, els paràmetres de l'apartat es desactiven i no s'envien.

| Paràmetre (enum) | Codi | Per tipus | Defecte | Valors | Per a què serveix |
| --- | --- | --- | --- | --- | --- |
| `ACTIU` | `es.caib.helium.retroces.actiu` | No | `true` | `true` / `false` | Interruptor general del retrocés. Amb `false` no es desa informació de retrocés (l'auditoria continua) i no es pot retrocedir |
| `RETROCES_FITXERS` | `es.caib.helium.retroces.fitxers` | No | `false` (o la propietat) | `true` / `false` | Desa la informació de retrocés en paquets `.pack` a l'emmagatzematge extern (13.2). Cal el plugin |
| `ARXIU_VERSIONAT` | `es.caib.helium.arxiu.versionat` | No | `false` (o la propietat) | `true` / `false` | Per als documents de l'Arxiu, conserva només la versió de l'Arxiu en lloc del contingut (13.3) |
| `HISTORIC_PURGA_DIES` | `es.caib.helium.motor.historic.purga.dies` | Sí | `15` | Enter ≥ -1 (-1 = mai) | Purga de l'historial del motor dels expedients finalitzats sense informació de retrocés (8.1) |
| `VALOR_MAX_BYTES` | `es.caib.helium.retroces.valor.max.bytes` | Sí | `262144` | Enter ≥ 0 | Mida màxima (caràcters del JSON) del valor anterior d'una variable. Si és més gran, el delta queda *no restaurable* |
| `DOCUMENT_MAX_BYTES` | `es.caib.helium.retroces.document.max.bytes` | Sí | `1048576` | Enter ≥ 0 | Mida màxima del contingut d'un document que es conserva: es copia en modificar-lo i es manté a la BD en esborrar-lo (esborrat lògic). Si és més gran, el contingut no es pot restaurar. No s'aplica amb `RETROCES_FITXERS` ni als documents de l'Arxiu amb `ARXIU_VERSIONAT` (13.3) |
| `LIMIT_OPERACIONS` | `es.caib.helium.retroces.limit.operacions` | Sí | `0` | Enter ≥ 0 (0 = sense límit) | Els no administradors només poden retrocedir si hi ha com a màxim N operacions posteriors |
| `LIMIT_DIES` | `es.caib.helium.retroces.limit.dies` | Sí | `0` | Enter ≥ 0 (0 = sense límit) | Els no administradors només poden retrocedir operacions dels darrers N dies |
| `PURGA_DIES` | `es.caib.helium.retroces.purga.dies` | Sí | `90` | Enter ≥ 0 (0 = no) | Es purga la informació de retrocés de més de N dies |
| `PURGA_DIES_FINALITZAT` | `es.caib.helium.retroces.purga.dies.finalitzat` | Sí | `15` | Enter ≥ -1 (-1 = no) | Es purga tota la informació de retrocés N dies després de finalitzar l'expedient |
| `PURGA_MAX_OPERACIONS` | `es.caib.helium.retroces.purga.max.operacions` | Sí | `200` | Enter ≥ 0 (0 = sense límit) | Es conserven com a màxim les N operacions més recents de cada expedient |
| `PURGA_CRON` | `es.caib.helium.retroces.purga.cron` | No | `0 0 2 * * *` | Cron de 6 camps (Spring) | Programació de la purga, que inclou l'arxivat, la degradació i la retenció de l'auditoria. En canviar-la es reprograma a tots els nodes |
| `PURGA_LOT` | `es.caib.helium.retroces.purga.lot` | No | `1000` | Enter ≥ 1 | Expedients per transacció (purga i arxivat) |
| `PURGA_DURADA_MAX_MINUTS` | `es.caib.helium.retroces.purga.durada.max.minuts` | No | `60` | Enter ≥ 1 | Durada màxima d'una execució. La resta, a la propera |
| `AUDITORIA_VALORS` | `es.caib.helium.auditoria.valors` | Sí | `false` | `true` / `false` | Desa al resum de canvis el valor vell i el nou (resumits a 200 caràcters). Desactivat per protecció de dades (D7) |
| `AUDITORIA_ARXIVAR_MODE` | `es.caib.helium.auditoria.arxivar.mode` | Sí | `NO` | `NO` / `DOCUMENT` | Amb `DOCUMENT` («Arxivar en blocs»), l'auditoria passa a blocs JSONL gzip amb hash (13.4) |
| `AUDITORIA_ARXIVAR_DIES_FINALITZAT` | `es.caib.helium.auditoria.arxivar.dies.finalitzat` | Sí | `30` | Enter ≥ 0 | Dies des de la finalització abans d'arxivar |
| `AUDITORIA_ARXIVAR_DIES_ANTIGUITAT` | `es.caib.helium.auditoria.arxivar.dies.antiguitat` | Sí | `0` | Enter ≥ 0 (0 = no) | Arxiva les operacions de més de N dies d'expedients oberts que ja no tenen informació de retrocés |
| `AUDITORIA_ARXIVAR_RESUM` | `es.caib.helium.auditoria.arxivar.resum` | Sí | `true` | `true` / `false` | En arxivar, desa l'índex resum per usuari (`hel_auditoria_resum`) per a les cerques transversals |
| `AUDITORIA_DEGRADAR_ANYS` | `es.caib.helium.auditoria.degradar.anys` | Sí | `0` | Enter ≥ 0 (0 = mai) | Passats N anys s'esborra el resum de canvis (es conserva qui, quan i què) |
| `AUDITORIA_PURGA_ANYS` | `es.caib.helium.auditoria.purga.anys` | Sí | `0` | Enter ≥ 0 (0 = mai) | Passats N anys s'esborra definitivament l'auditoria (files i documents arxivats) |
| `AUDITORIA_REVERIFICAR_DIES` | `es.caib.helium.auditoria.reverificar.dies` | No | `30` | Enter ≥ 0 (0 = només quan canvien) | Cada quants dies es torna a verificar una cadena que no ha rebut files noves |
| `AUDITORIA_MANIFEST_SIGNAR` | `es.caib.helium.auditoria.manifest.signar` | No | `false` (o la propietat) | `true` / `false` | Signa els manifests diaris en servidor (13.5) |
| `AUDITORIA_CONSULTES` | `es.caib.helium.auditoria.consultes` | Sí | `false` | `true` / `false` | Registra qui consulta la informació dels expedients (pensat per a dades sensibles) |
| `AUDITORIA_CONSULTES_ARXIVAR_DIES` | `es.caib.helium.auditoria.consultes.arxivar.dies` | Sí | `0` | Enter ≥ 0 (0 = no) | Passats N dies, el detall de les consultes passa a blocs i en queda un resum per usuari i dia (13.4) |
| `AUDITORIA_CONSULTES_PURGA_DIES` | `es.caib.helium.auditoria.consultes.purga.dies` | Sí | `0` | Enter ≥ 0 (0 = mai) | Passats N dies s'esborren les consultes registrades |

**Perfils** (`RetrocesPerfilEnumDto`: `MINIM`, `EQUILIBRAT`, `COMPLET`): botons (`retrocesPerfils.tag`) a les pestanyes Retrocés i Auditoria i a la pipella del tipus que omplen els camps del formulari (al tipus, només els `perTipus`); no es desa fins que l'usuari desa. No toquen els interruptors del tipus, `ACTIU`, la programació de la purga ni `AUDITORIA_PURGA_ANYS`.

Per SQL (equivalent a la pipella del tipus):

```sql
INSERT INTO HEL_EXPEDIENT_TIPUS_PARAM (EXPEDIENT_TIPUS_ID, CODI, VALOR)
  VALUES (<id del tipus>, 'es.caib.helium.retroces.purga.dies', '15');
```

### A.3 Constants al codi (no configurables)

| Constant | Valor | On |
| --- | --- | --- |
| Interval del segellat | 1 minut, màxim 45 s per execució | `TascaProgramadaConfig`, `TascaProgramadaServiceImpl.SEGELLAT_DURADA_MAX_MS` |
| Lot de segellat / de verificació | 500 files / 20 cadenes | `AuditoriaSegellHelper.LOT`, `LOT_VERIFICAR` |
| Caducitat dels bloquejos | 12 h (purga), 30 min (segellat) | `RetrocesPurgaHelper.CADUCITAT_BLOQUEIG_HORES`, `AuditoriaSegellHelper.CADUCITAT_BLOQUEIG_MINUTS` |
| Consultes: finestra, cua, lot, interval | 5 min, 20.000, 1000, 10 s | `AuditoriaConsultaHelper` |
| Refresc de la configuració | 1 minut | `RetrocesConfig.REFRESC_MS` |
| Mida màxima dels paràmetres d'administració | 2000 caràcters | `AuditoriaAdminHelper.MAX_PARAMETRES` |

---

## Annex B. Pendent de desenvolupar o de decidir

### B.1 Decisions pendents

| # | Qüestió | Estat actual |
| --- | --- | --- |
| D2 | Sobrecost acceptable de la captura | Hi ha mètriques (`RetrocesHelper.captura`, `bytes`); falta mesurar-ho en un entorn real |
| D3 | Durades de purga per defecte | 90 dies, 15 dies si està finalitzat, 200 operacions; sense degradació del retrocés |
| D5 | Qui pot forçar per sobre d'operacions bloquejants | Només ADMINISTRATION sobre l'expedient |
| D7 | Valors a l'auditoria i retenció | Per defecte només codis; retenció desactivada fins que es fixi un període |
| D8 | Per a quins tipus s'activa el registre de consultes i quant es conserva | Implementat i desactivat per defecte |
| D9 | Arxivat de l'auditoria: quan s'activa, i si va a l'Arxiu i signat | Implementat en blocs (BD o emmagatzematge extern) amb manifests diaris que es poden signar; desactivat per defecte; no va a l'Arxiu |
| — | Límits de retrocés per a no administradors | Desactivats per defecte |
| — | Retrocedir interessats, relacions i terminis | Només s'auditen, excepte els interessats canviats pels handlers predefinits (5.12) |
| — | Processos acabats | Els finalitzats manualment es poden retrocedir després de desfinalitzar-los. Els que han arribat a l'event de fi (subprocessos i procés principal) es reactiven (6.3), excepte si l'expedient està tancat a l'Arxiu |
| — | Clau dels segells | Cal generar-la i configurar-la a cada entorn, i definir-ne la custòdia |
| — | Qui pot retrocedir | Ara, els usuaris amb `LOG_MANAGE`, `SUPERVISION` o `ADMINISTRATION`. En l'àmbit administratiu el que és habitual és corregir amb una actuació nova, no desfer |
| — | Reanomenar `RetrocesPurga` / `hel_retroces_purga` | Ara guarda els bloquejos de la purga i del segellat: un nom com `TascaBloqueig` / `hel_tasca_bloqueig` seria més precís. Implica canviar l'script de BD |

### B.2 Funcionalitat no implementada

**Retrocés**

- Retrocedir relacions entre expedients, terminis i els interessats canviats des de la pantalla (10.2 descriu com fer-ho).
- Migrar a l'emmagatzematge extern les files de retrocés i els documents existents a la BD.
- Reactivar el procés principal d'un expedient tancat a l'Arxiu, i refer el retrocés que el va reactivar.
  - Ara es reactiva amb el mateix `processInstanceId` si l'expedient no està tancat a l'Arxiu.
  - La finalització manual no hi entra: suspèn les instàncies i `desfinalitzarExpedient` les reprèn (5.9).
- Tornar a crear una instància d'una multiinstància d'activitat de crida el subprocés de la qual ja ha acabat (és el cas anterior). Les multiinstàncies de tasques i de subprocessos incrustats i els moviments N→M sí que estan implementats (6.3).
- Script de retrocés per a les tasques de script BPMN (les dades que modifiquen ja es capturen, però no poden declarar com desfer els efectes externs, 11).
- Retrocés massiu amb execucions massives.
- Retrocés de les accions d'administració (només s'auditen).

**Auditoria**

- Publicar el darrer segell de cada cadena fora de la base de dades (log, SIEM o segell de temps TSA) per detectar el truncament de la cua (I5 / P-O1).
- Enviament a un SIEM o a un log centralitzat (recomanació 3 de la secció 16 del document d'implementació).
- Verificar la signatura dels manifests (`PluginHelper.validaSignaturaObtenirDetalls`).
- Dipòsit mensual dels manifests a l'Arxiu.
- Rotació de la clau HMAC: caldria desar a cada fila (o a cada cadena) quina clau la segella.
- Versió del format del segell per fila (vegeu 10.8).
- Origen `WS`: definit però no l'estableix cap punt d'entrada.

**Producte i operació**

- Proves automàtiques d'integració contra Oracle.

### B.3 Observacions de les proves (no bloquejants)

| # | Observació | Proposta |
| --- | --- | --- |
| P-O2 | La finestra de 5 minuts de les consultes és per node i es perd en reiniciar | Acceptable |
| P-O3 | Les files d'administració per id (esborrar) no porten el tipus ni el nom de l'element | Resoldre'ls abans d'esborrar, per servei |
| P-O5 | La llista de tasques no es registra com a consulta | Decidir si cal |
| P-O6 | El registre de consultes no s'ha provat per a descàrregues, ZIP ni API | Provar-ho |
| — | Els tipus per estats no tenen retrocés temporal: desfer diversos canvis d'estat s'ha de fer d'un en un | Si cal, un mode "retrocedir fins a aquest estat" que desfaci les operacions posteriors per data |

---

## Annex C. Mapa de classes

| Classe | Mòdul / paquet | Responsabilitat |
| --- | --- | --- |
| `RetrocesHelper` | `logic/retroces` | Captura, cicle de l'operació, escriptura d'auditoria i retrocés, intents fallits |
| `OperacioContext` | `logic/retroces` | Context per transacció (`TransactionSynchronization`) |
| `OperacioExpedient` | `logic/retroces` | El que fa una operació sobre un expedient (en memòria) |
| `RetrocesDades`, `RetrocesDelta`, `RetrocesCompensacio` | `logic/retroces` | Format del BLOB |
| `EstatMotorJson` | `logic/retroces` | Format compacte de la foto del motor dins el BLOB (mix-ins de Jackson) |
| `RetrocesExecucioHelper` | `logic/retroces` | Previsualització, execució, saga, detall de canvis |
| `HeliumApiNomesLectura` | `logic/retroces` | `HeliumApi` de les compensacions |
| `RetrocesPurgaHelper` | `logic/retroces` | Purga del retrocés, "Eliminar informació de retrocés", estat |
| `RetrocesConfig` | `logic/retroces` | Configuració efectiva (còpia en memòria) |
| `AuditoriaSegellHelper` | `logic/retroces` | Segellat i verificació |
| `AuditoriaArxiuHelper` | `logic/retroces` | Arxivat en blocs, consultes arxivades, degradació, retenció |
| `AuditoriaManifestHelper` | `logic/retroces` | Manifests diaris i signatura |
| `HistoricMotorPurgaHelper` | `logic/retroces` | Purga de l'historial del motor |
| `RetrocesEnCursHelper` | `logic/retroces` | Marca de retrocés en curs (14) |
| `RetrocesPuntHelper` | `logic/retroces` | Punts de retrocés amb nom i moments del comparador (15) |
| `HeliumScriptTaskActivityBehavior` | helium-flowable | Tasques de script BPMN sobre les dades de l'expedient |
| `InteressatRetroces` | `logic/bpmn` | Retrocés dels handlers d'interessats |
| `CarpetaFitxersHelper` | `logic/helper` | Carpetes de documents i `.pack` |
| `EmmagatzematgePlugin`, `EmmagatzematgeException`, `ContingutNoTrobatException` | helium-plugin (`integracio.plugins.emmagatzematge`) | Contracte del plugin d'emmagatzematge (13.0) |
| `EmmagatzematgePluginSistemaFitxers` | helium-plugin-impl | Implementació per defecte, sobre la carpeta arrel (13.0) |
| `MagatzemFitxers`, `PaquetsRetroces`, `SegmentsAuditoria`, `FitxerNoDisponibleException` | helium-persistence (`persistence.fitxers`) | Rutes, formats i lligam amb la transacció; instancia el plugin (13) |
| `AuditoriaConsultaHelper` | `logic/retroces` | Registre de consultes |
| `AuditoriaAspecte`, `AuditoriaAdminHelper` | `logic/retroces` | Motiu dels errors i accions d'administració |
| `AuditoriaAccioHelper` | `logic/helper` | Punt d'entrada dels serveis per escriure auditoria |
| `ExpedientDadaHelper`, `ExpedientDocumentHelper`, `DocumentHelper` | `logic/helper` | Escriptura de dades i documents (punts de captura) |
| `ExpedientHelper.crearHeliumApi`, `executarAccio*` | `logic/helper` | Obre l'operació abans dels handlers; accions |
| `ExpedientRegistreServiceImpl` | `logic/service` | Servei de la pestanya Registre, auditoria i retrocés (permisos) |
| `TascaProgramadaConfig`, `TascaProgramadaServiceImpl` | `logic/config`, `logic/service` | Tasques `purgarRetroces` i `segellarAuditoria` |
| `TransaccionsConfig` | `logic/config` | Ordre de la gestió de transaccions respecte de l'aspecte |
| `EstatMotorFlowable` | helium-flowable | Foto, comprovació i restauració del motor |
| `HeliumHandlerJavaDelegate` | helium-flowable | Execució dels handlers i avís `handlerExecutat` |
| `EstatMotorDto`, `ExecucioHandler`, `MotorHeliumService` | helium-service-intf (`logic.intf.bpmn`) | Contracte neutral motor ↔ Helium |
| `HeliumBpmnHandlerRetrocedible`, `HeliumRetroces`, `DadesRetroces` | helium-disseny (`bpmn.handler`) | API per als dissenyadors |
| `AuditoriaAccio`, `RetrocesOperacio`, `AuditoriaCadena`, `AuditoriaConsulta`, `AuditoriaResum`, `RetrocesPurga`, `AuditoriaBloc`, `AuditoriaManifest`, `RetrocesDocument` | helium-persistence | Entitats |
| `RetrocesParametreEnumDto`, `OrigenOperacio`, `EntornActual`, `ResumCanvis` | helium-commons | Paràmetres, context del fil i format del resum |
| `RegistreVista`, `AuditoriaController`, `ExpedientTipusRetrocesController`, `ConfiguracioParametresController` | helium-back | Interfície d'usuari |
