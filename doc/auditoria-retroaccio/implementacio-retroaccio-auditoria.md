# Helium 4.0 — Retrocés i auditoria: què s'ha implementat

Document de revisió de la implementació de la proposta [`proposta-retroaccio-auditoria.md`](proposta-retroaccio-auditoria.md) (issue **#2022 Helium2. Implementar la retroacció**). Explica què s'ha fet, on s'aparta de la proposta, com es configura, què ha quedat fora i quins punts convé que decideixi el gestor del projecte. La secció 16 compara l'auditoria amb la d'altres sistemes de gestió d'expedients i descriu les millores fetes arran d'aquesta comparació (integritat verificable, cobertura completa i registre de consultes). La secció 17 explica la retroacció dels tipus d'expedient per estats. El funcionament intern, per als desenvolupadors, és a [`guia-desenvolupadors-retroaccio-auditoria.md`](guia-desenvolupadors-retroaccio-auditoria.md). L'annex final indica on es fan al codi les crides que generen l'auditoria i la informació de retrocés.

## Resum

S'han implementat **totes les fases de la proposta (0 a 6)**, amb les limitacions que es detallen més avall.

- **Auditoria.** Cada operació sobre un expedient queda registrada a `hel_auditoria_accio` amb qui, què, quan, des d'on, amb quin resultat i quins elements ha canviat, també els intents fallits i les execucions automàtiques. L'auditoria es conserva quan s'esborra l'expedient. `hel_registre` ja no s'escriu.
- **Retrocés.** Es pot desfer una operació concreta, tornar l'expedient al punt d'abans de tramitar una tasca (movent el procés Flowable) i refer un retrocés. Sempre amb una previsualització prèvia que mostra canvis, conflictes, efectes externs i bloquejos.
- **Efectes externs.** Els handlers poden declarar com es desfan els seus efectes externs (p. ex. cancel·lar la petició de Portafirmes) o que no es poden desfer.
- **Volum controlat.** Purga programada de la informació de retrocés i, opcionalment, arxivat de l'auditoria dels expedients finalitzats en un document intern, degradació i retenció final.
- **Consulta.** Pestanya Registre renovada, pantalla d'auditoria transversal, pantalla d'administració i API interna.
- **Integritat, cobertura i consultes** (secció 16). Cada fila de l'auditoria es segella encadenada amb l'anterior (HMAC-SHA256) i es verifica periòdicament. També s'auditen els interessats, l'esborrat de documents, el motiu de tots els errors i les accions d'administració (disseny, permisos i configuració). Els tipus d'expedient amb dades sensibles poden registrar qui consulta què.

**Estat del codi:** branca `feature-retroaccio`. Les fases 0, 1, 2, 3 i 5 són al commit `a2da9499b`, les fases 4 i 6 a `e4191ec06` i la configuració per paràmetres a `dfd0981b7`. Les correccions que han sortit de les proves funcionals (secció 14) i les millores de la secció 16 estan **pendents de commit**. Proves automàtiques: 189, totes correctes (52 del motor Flowable amb H2 i 137 de `helium-service`). La retroacció dels tipus per estats (secció 17) també està pendent de commit. Les millores de la secció 16 s'han provat a l'aplicació el 04/12/2026, amb l'script de BD aplicat (secció 16, "Proves funcionals de les millores"); les correccions que n'han sortit també estan pendents de commit.

**Validació:** s'han fet proves funcionals de totes les casuístiques de retrocés a l'aplicació local contra Oracle, amb l'script de BD (`06_retroces_auditoria.sql`, aleshores dividit en quatre) aplicat. El resultat és a la secció 14.

## Correspondència amb les fases de la proposta

| Fase | Abast proposat | Estat |
| --- | --- | --- |
| 0 | Desactivar el botó Retrocedir actual | Fet. L'antic botó i el seu codi s'han eliminat; el substitueixen les accions noves de la pestanya Registre |
| 1 | Context d'operació, auditoria ampliada, intents fallits, deixar d'escriure `hel_registre`, treure l'esborrat en cascada, mètriques | Fet. Sobrecost i espai mesurats a l'entorn local (secció 24); falta confirmar-ho en un entorn amb volum real |
| 2 | Captura de deltes, BLOB comprimit, esborrat lògic de documents, purga programada, configuració, pantalla d'administració | Fet. La configuració són paràmetres de l'aplicació editables per pantalla, sobreescrivibles a cada tipus d'expedient (secció 8); la pantalla d'administració mostra l'estat i permet purgar |
| 3 | Retrocés selectiu, refer, previsualització, avisos, límits per rol, pestanya Registre | Fet |
| 4 | API de retrocés dels handlers, `setDadaRetroces`, `Accio.scriptRetroces`, saga de compensacions, handlers predefinits, catàleg, manual | Fet. Sense la marca d'"expedient amb retrocés en curs" |
| 5 | Retrocés de tasques al motor, `tokenRedirect`, proves de paral·lel, subprocés i timers | Fet, amb els casos no suportats bloquejats a la previsualització |
| 6 | Pantalla d'auditoria transversal, CSV, `hel_registre`, arxivat de l'auditoria amb índex resum, eliminació del codi de jBPM 3 | Fet. `hel_registre` s'arxiva (no es migra); el document d'auditoria es desa a la base de dades (no a l'Arxiu) i no se signa |

## 1. Auditoria

### Què es registra

- **Una operació per transacció.** La primera fila d'auditoria d'un expedient dins una transacció és l'*operació*; la resta (p. ex. els handlers i les modificacions de dades que es fan en completar una tasca) són *accions incloses* que hi pengen (`operacio_pare_id`).
- **Camps nous** a `hel_auditoria_accio`: categoria, origen, resultat, error, descripció, resum de canvis, operació pare, execució massiva, i el tipus, l'entorn i el número de l'expedient desnormalitzats (perquè l'auditoria sobrevisqui a l'expedient).
- **Categories:** tramitació, dades, documents, expedient, interessats, integració, execució, terminis, retrocés, administració, disseny i permisos.
- **Origen** (detectat automàticament): pantalla, API interna, execució massiva (amb el número d'execució), Distribució o sistema. El valor `WS` existeix però encara no l'estableix cap punt d'entrada.
- **Resum de canvis:** codis de les variables, documents i camps de l'expedient modificats. Opcionalment també els valors vell i nou resumits (paràmetre "Desar els valors a l'auditoria", desactivat per defecte per protecció de dades).
- **Intents fallits:** si la transacció es desfà, se'n desa igualment una fila amb resultat ERROR i el missatge de l'excepció, en una transacció nova.
- **Execucions automàtiques:** si un timer o un job modifica l'expedient sense cap acció d'usuari, es registra "Execució automàtica del procés".
- **Accions noves auditades:** esborrar l'expedient, redirigir un token, totes les operacions sobre terminis (abans només anaven a `hel_registre`), esborrar una signatura, crear variables, refer i purgar el retrocés, afegir, modificar i esborrar interessats, i esborrar documents des de la pestanya Documents.
- **Accions d'administració** (sense expedient): canvis al disseny dels tipus d'expedient i de les definicions de procés, als permisos i a la configuració de l'entorn i de l'aplicació (secció 16).
- **Integritat:** segells encadenats per expedient, verificats en segon pla (secció 16).
- **Esborrat de l'expedient:** les files d'auditoria es conserven desvinculades (`expedient_id` a null, amb el número i el tipus desnormalitzats) i s'hi afegeix la fila de l'esborrat.
- **`hel_registre`** ja no s'escriu ni es llegeix (vegeu l'apartat de base de dades).

### Mètriques

Es publiquen mètriques del temps de captura per operació i de la mida del BLOB (global i per tipus d'expedient) al registre de mètriques existent. **Serveixen per al punt de decisió de la fase 1, però la mesura en un entorn real no s'ha fet.**

## 2. Captura per al retrocés

Només si el tipus d'expedient té marcat **"Amb retroacció"** i el retrocés està actiu globalment.

- Cada operació desa **una sola fila** a `hel_retroces_operacio`: un JSON comprimit (gzip) amb el valor anterior de cada element modificat.
- **Es capturen:** variables de l'expedient (de procés i de tasca), enllaços de documents, metadades i contingut dels documents desats a la base de dades, i els camps de l'expedient (títol, número, estat i estats anteriors, responsable, comentari, unitat organitzativa, georeferència, grup, data d'inici...).
- **Tipus per estats:** també tenen retroacció (secció 17).
- Una variable escrita N vegades dins l'operació dona un sol canvi; si torna al valor inicial, cap.
- Les variables i documents marcats **"No retrocedir valor"** no es desen.
- **Límits de mida:** un valor més gran de 256 KB o un document de més d'1 MB (`DOCUMENT_MAX_BYTES`) es marquen com a no restaurables. El contingut a l'Arxiu tampoc no es pot restaurar.
- **Completar una tasca** desa també la foto del motor: on és cada instància de procés i quines tasques hi ha obertes, amb l'assignació.
- **Esborrat lògic de documents:** amb el retrocés actiu, esborrar un document només el desenllaça; la purga l'esborra físicament quan ja no el referencia cap operació que es pugui retrocedir. Un document desat a la BD que supera `DOCUMENT_MAX_BYTES` s'esborra físicament (no es pot restaurar), perquè l'esborrat lògic no retingui fitxers grans fins a la purga.
- Per detectar conflictes es desa un hash del valor que va deixar l'operació.

Els punts del codi on es fan aquestes crides són a l'[annex](#annex-on-es-genera-lauditoria-i-la-informació-de-retrocés).

## 3. Retrocés

Sempre amb **previsualització**: operacions que es desfaran, canvis (valor actual i valor que es restaurarà), conflictes, valors que es mantenen ("No retrocedir valor"), elements no restaurables, efectes externs, moviment del procés i motius que l'impedeixen.

### Modes

| Mode | Des d'on | Què fa |
| --- | --- | --- |
| **Desfer aquesta operació** (selectiu) | Qualsevol operació amb informació de retrocés | Restaura només els canvis d'aquella operació. Si un valor ha canviat després, és un **conflicte** i només es restaura si es força |
| **Retrocedir fins aquí** (temporal) | Una operació de completar una tasca | Desfà aquella operació i totes les posteriors (per data) i torna el procés al punt d'abans de tramitar la tasca. Les tasques que es tornen a crear recuperen les seves dades, documents i assignació |
| **Refer** | Una operació de retrocés | Desfà el retrocés: torna els valors i el procés com estaven just abans. No torna a executar els handlers |

### Regles

- **Operacions bloquejants** (finalitzar l'expedient, handlers no retrocedibles): no es poden travessar si no es força, i forçar-ho requereix permís d'administració sobre l'expedient.
- **Expedient finalitzat:** si el procés principal ha arribat al seu event de fi, «Retrocedir fins aquí» el reactiva i desfà la finalització, sempre que l'expedient no estigui tancat a l'Arxiu (secció 23). Si s'ha finalitzat manualment (o és un tipus per estats), cal desfinalitzar-lo abans.
- **Límits per a no administradors** (configurables): només les darreres N operacions o les dels darrers N dies. Per defecte sense límit.
- **Permisos:** retrocedir requereix gestió del registre, supervisió o administració de l'expedient.
- **Avís:** en retrocedir s'envia una alerta al responsable de l'expedient.
- El retrocés és una operació més (auditada i capturada), i per això es pot refer.

### Motor Flowable

- El procés es mou amb el `ChangeActivityState` de Flowable a la foto desada: funciona en processos lineals, amb branques paral·leles, amb timers associats i eliminant subprocessos iniciats després.
- **Casos bloquejats a la previsualització:**
  - el procés principal de l'expedient, si ha arribat al seu event de fi i l'expedient està tancat a l'Arxiu.
- Els **subprocessos** (activitats de crida) i el **procés principal** que han arribat al seu event de fi es reactiven amb el mateix identificador (seccions 22 i 23).
- La finalització manual de l'expedient no acaba la instància (la suspèn), i `desfinalitzarExpedient` la reprèn.
- S'ha implementat `tokenRedirect`, que era un stub.

## 4. Efectes externs dels handlers (fase 4)

### Per als dissenyadors

- **`HeliumBpmnHandlerRetrocedible`** (a `helium-disseny`): el handler implementa `retrocedir(HeliumApi, DadesRetroces)`. Dins `execute` desa el que necessitarà amb `heliumApi.setDadaRetroces("clau", "valor")`.
- En retrocedir, Helium crea una **instància nova** del handler (de la mateixa versió de la definició de procés), li injecta **els mateixos paràmetres ja avaluats** i crida `retrocedir` amb una **`HeliumApi` de només lectura** (pot consultar i cancel·lar peticions, però no escriure dades).
- **`@HeliumRetroces`** per als handlers que no implementen la interfície: `SENSE_EFECTES_EXTERNS` (no cal fer res) o `NO_RETROCEDIBLE` (l'operació passa a ser bloquejant).
- **Sense declaració:** no es bloqueja, però la previsualització en mostra un avís (decisió D4).
- **Accions de tipus script:** camp nou "Script de retrocés", que rep `heliumApi` (només lectura) i `dadesRetroces`.
- Manual: [`helium-disseny/README.md`](../../helium-disseny/README.md).

### Handlers predefinits

| Handler | Comportament |
| --- | --- |
| Enviar a Portafirmes | Retrocedible: cancel·la la petició de firma |
| Alta de notificació, registre de sortida | No retrocedibles (bloquegen) |
| La resta (expedient, documents, interessats, terminis, PINBAL, alertes...) | Sense efectes externs |

El catàleg `handlersPredefinits.json` té un camp nou, `retroces`, i un test comprova que coincideix amb la implementació.

### Execució (saga)

1. Abans de tocar cap dada, s'executen les compensacions de la més recent a la més antiga.
2. L'estat de cada compensació es desa en una transacció pròpia: un reintent no repeteix les que ja s'han fet.
3. Si una falla, el retrocés s'atura **sense modificar cap dada**, l'operació queda **parcial** i es pot tornar a intentar. Un administrador la pot ometre forçant el retrocés.
4. Refer no torna a fer els efectes externs desfets: la previsualització avisa que s'han de repetir manualment.

## 5. Purga i arxivat

### Purga de la informació de retrocés

Tasca programada (per defecte cada dia a les 02:00). Per a cada expedient es purga fins a la data més restrictiva de tres regles:

- **antiguitat:** operacions de més de 90 dies;
- **finalització:** expedients finalitzats fa més de 15 dies;
- **quota:** com a màxim 200 operacions per expedient.

Es fa per lots, amb una durada màxima, i amb un bloqueig a la base de dades perquè només ho executi un node del clúster. Cada purga queda a l'auditoria.

**"Eliminar informació de registre"** (menú Eines, execució massiva i handler predefinit "Buidar els logs") ara elimina la informació de retrocés de l'expedient i **conserva l'auditoria**. Abans esborrava l'historial de Flowable.

### Auditoria: arxivat, degradació i retenció

Tot és opcional i **desactivat per defecte**. S'executa dins la mateixa tasca programada.

- **Arxivat en document** (paràmetre "Arxivat" = "Document intern"):
  - quan un expedient fa 30 dies que està finalitzat, la seva auditoria passa a un document intern comprimit;
  - el document no és de l'expedient electrònic: no surt a la llista de documents, ni a l'índex ENI ni a les exportacions;
  - el hash SHA-256 es desa a l'expedient i es verifica cada vegada que es llegeix;
  - la pestanya Registre, el detall de canvis i l'API el llegeixen de manera transparent;
  - es desa un índex resum per usuari (`hel_auditoria_resum`) per a les cerques transversals;
  - si l'expedient es desfinalitza, les operacions noves van a la taula; quan es torna a arxivar, es genera una versió nova del document amb totes;
  - si l'expedient s'esborra, l'auditoria torna a la taula (desvinculada, com la de qualsevol expedient esborrat).
- **Degradació** (`auditoria.degradar.anys`): passats X anys, s'esborra el resum de canvis i es conserva la resta de la fila.
- **Retenció final** (`auditoria.purga.anys`): passats Y anys, s'esborren definitivament les files i els documents d'auditoria.

## 6. Interfície d'usuari

### Pestanya Registre de l'expedient

- **Filtre** amb el mateix estil que la resta de llistats: usuari, categoria, origen, resultat (select2) i interval de dates (amb calendari).
- **Vista:** una taula per procés (com les altres pestanyes) o un registre únic; a la vista única, les operacions dels subprocessos porten el nom del subprocés. En els expedients per estats no hi ha aquests botons: sempre és una sola taula.
- **Agrupació:**
  - *Detallat*: totes les operacions, amb les accions incloses desplegables;
  - *Per tasques*: una fila per tasca (dates, usuaris, completada, amb errors) que desplega les seves operacions i ofereix "retrocedir fins aquí";
  - *Per estats* (només expedients per estats, en lloc de *Per tasques*): una fila per cada estada de l'expedient en un estat (dates, usuaris, operacions per categoria, amb errors, "Actual" a la darrera) que desplega les operacions fetes mentre hi era;
  - *Per usuaris*: qui ha fet què, amb el nombre d'operacions per categoria.
- **Columna de canvis:** cada element modificat com una etiqueta (color per variable, document o camp de l'expedient) i un botó de detall.
- **Modal de detall dels canvis:** tipus, codi, àmbit (procés, subprocés o tasca), valor anterior, valor posterior i observacions; efectes externs de l'operació; accions incloses; botó per copiar la taula al portaretalls (com a taula i com a text tabulat).
- **Accions:** desfer, retrocedir fins aquí i refer, amb la previsualització en una modal.
- **Exportació CSV.**

### Pantalles noves

- **Consultar → Auditoria d'expedients:** cerca a tots els expedients dels tipus que l'usuari administra (o de tot l'entorn si n'és administrador) per tipus, expedient, usuari, categoria, origen, resultat i dates, amb exportació CSV. Inclou les accions d'administració del tipus o de l'entorn (marcades "administració", amb els paràmetres resumits). A part, el registre de consultes i l'índex dels expedients amb l'auditoria arxivada. Respon preguntes com "quins expedients ha modificat l'usuari X entre dues dates" o "qui ha consultat l'expedient Y".
- **Administració → Retrocés i auditoria** (administradors de Helium): darrera purga i el seu resultat, estat de la integritat (algorisme, cadenes, files pendents de segellar, darrera execució i cadenes amb errors, amb un botó per tornar-les a verificar), volum de la informació de retrocés i configuració efectiva per tipus d'expedient (inclòs el registre de consultes), i purga manual (global o d'un tipus).
- **Pestanya Registre:** botons **Consultes** (qui ha consultat l'expedient) i **Verificar integritat** (administradors de l'expedient).
- **Tipus d'expedient → Accions:** camp "Script de retrocés" a les accions de tipus script.

## 7. API interna

`/rest/v1/auditoria`, amb els mateixos permisos que la interfície web:

| Mètode | Ruta | Funció |
| --- | --- | --- |
| GET | `/expedients/{id}/operacions` | Operacions de l'expedient (amb filtre) |
| GET | `/expedients/{id}/operacions/{accioId}/canvis` | Detall dels canvis |
| GET | `/expedients/{id}/operacions/{accioId}/retroces?mode=` | Previsualització d'un retrocés |
| POST | `/expedients/{id}/operacions/{accioId}/retroces?mode=&forcar=` | Executar el retrocés |
| GET | `/entorns/{codi}` | Consulta transversal paginada |
| POST | `/expedients/{id}/integritat` | Verifica la integritat de l'auditoria de l'expedient (administradors) |
| GET | `/expedients/{id}/consultes` | Consultes registrades de l'expedient |
| GET | `/entorns/{codi}/consultes` | Registre de consultes transversal paginat |

## 8. Configuració

Tot són **paràmetres de l'aplicació**, editables per pantalla i aplicats **sense reiniciar**. L'única propietat del fitxer de configuració és la clau dels segells, `es.caib.helium.auditoria.segell.clau` (secció 16): no és un paràmetre perquè qui pugui escriure a la base de dades no la pugui llegir.

- **Valors globals:** Administració > Paràmetres aplicació, pestanyes **Retrocés** i **Auditoria** (només `HEL_ADMIN`). Es desen a `HEL_PARAMETRE`.
- **Valors per tipus d'expedient:** pipella **"Retrocés i auditoria"** del tipus (dissenyadors administradors del tipus). Un camp buit pren el valor global, que es mostra en gris. Es desen a `HEL_EXPEDIENT_TIPUS_PARAM`.
- **Valor per defecte:** el de la taula; s'aplica si no hi ha valor global ni del tipus.
- **Propagació:** en el node on es desa, el canvi s'aplica a l'instant. La resta de nodes el recullen en un minut com a màxim.
- **Reprogramació:** si canvia la programació de la purga, la tasca en segon pla es torna a programar a cada node.
- **Validació:** els valors es validen en desar (enters amb mínim, Sí/No, opcions, expressió cron). Si n'hi ha cap d'incorrecte, no es desa res.

| Paràmetre | Pestanya | Per tipus | Per defecte | Funció |
| --- | --- | --- | --- | --- |
| Retrocés actiu | Retrocés | No | Sí | Interruptor global (a més de la marca "Amb retroacció" del tipus) |
| Mida màxima d'un valor | Retrocés | Sí | 262144 | Mida màxima d'un valor desat |
| Mida màxima d'un document | Retrocés | Sí | 5242880 | Mida màxima d'un document desat |
| Màxim d'operacions retrocedibles | Retrocés | Sí | 0 (sense límit) | No administradors: només les darreres N operacions |
| Antiguitat màxima | Retrocés | Sí | 0 (sense límit) | No administradors: només els darrers N dies |
| Conservar (dies) | Retrocés | Sí | 90 | Antiguitat màxima de la informació de retrocés |
| Conservar després de finalitzar | Retrocés | Sí | 15 | Dies després de finalitzar l'expedient (-1 = no) |
| Màxim d'operacions per expedient | Retrocés | Sí | 200 | Quota per expedient |
| Programació | Retrocés | No | `0 0 2 * * *` | Cron de la purga (i de l'arxivat) |
| Expedients per transacció | Retrocés | No | 1000 | Expedients per lot |
| Durada màxima | Retrocés | No | 60 | Minuts de cada execució |
| Desar els valors a l'auditoria | Auditoria | Sí | No | Desar valors vell i nou al resum de canvis |
| Arxivat | Auditoria | Sí | No arxivar | "Document intern" per arxivar l'auditoria dels finalitzats |
| Arxivar després de finalitzar | Auditoria | Sí | 30 | Dies després de finalitzar |
| Índex resum | Auditoria | Sí | Sí | Desar l'índex resum en arxivar |
| Esborrar el detall dels canvis | Auditoria | Sí | 0 (mai) | Anys després dels quals s'esborra el resum de canvis |
| Esborrar l'auditoria | Auditoria | Sí | 0 (mai) | Anys després dels quals s'esborra definitivament |
| Tornar a verificar les cadenes | Auditoria | No | 30 | Dies després dels quals es torna a verificar una cadena que no ha canviat (0 = només quan canvia) |
| Registrar les consultes | Auditoria | Sí | No | Registre de qui consulta la informació dels expedients |
| Esborrar les consultes | Auditoria | Sí | 0 (mai) | Dies després dels quals s'esborren les consultes registrades |

Els codis interns (`es.caib.helium.retroces.*`, `es.caib.helium.auditoria.*`) són els noms de les antigues propietats i es llisten a `06_retroces_auditoria.sql`. Les propietats ja no es llegeixen.

## 9. Base de dades

Scripts d'actualització a `scripts/versions/4.0.1/` (l'esquema complet de `scripts/bbdd/4.0/oracle/` també està actualitzat):

Un sol script, **`06_retroces_auditoria.sql`** (fases 1 a 6 i secció 16), que inclou:

- **Auditoria**: columnes noves a `HEL_AUDITORIA_ACCIO` (operació, origen, resultat, desnormalització i segell: `CADENA`, `SEGELL_ORDRE`, `SEGELL_PARE`, `SEGELL_ANTERIOR`, `SEGELL_HASH`, `SEGELL_ALGORISME`, `RESUM_HASH`), `EXPEDIENT_ID` nullable, desnormalització i cadena de les files existents, i els índexs (inclòs el de la pantalla transversal i els del segellat). Les files existents queden pendents de segellar i la tasca programada les segella per lots en segon pla.
- **Retrocés**: taules `HEL_RETROCES_OPERACIO` (amb seqüència) i `HEL_RETROCES_PURGA`, i `HEL_ACCIO.SCRIPT_RETROCES`.
- **Auditoria arxivada**: columnes a `HEL_EXPEDIENT` i taula `HEL_AUDITORIA_RESUM` (amb seqüència).
- **Integritat i consultes**: taules `HEL_AUDITORIA_CADENA` (estat de cada cadena) i `HEL_AUDITORIA_CONSULTA` (amb seqüència).
- **Paràmetres**: taula `HEL_EXPEDIENT_TIPUS_PARAM` (per tipus) i llista dels codis. Els globals van a `HEL_PARAMETRE`, sense canvis d'esquema; l'script avança el generador d'identificadors de `HEL_PARAMETRE` per sobre dels existents (error E1 de la secció 14).
- **Reanomenament de `HEL_REGISTRE` a `HEL_REGISTRE_ARXIU`**.
- Preferència d'usuari per veure el disseny amb menú lateral o amb pestanyes (`HEL_USUARI_PREFS.DISSENY_PESTANYES`; no és del retrocés, però va a la mateixa versió).

I **`07_auditoria_espai.sql`** (secció 24): treu els índexs `HEL_AUDACC_EXPID_I` (redundant amb `HEL_AUDACC_EXP_DATA_I`) i `HEL_AUDACC_SEGELL_I`, crea l'índex funcional `HEL_AUDACC_PENDENT_I` (només les files pendents de segellar) i posa `PCTFREE 50` a `HEL_AUDITORIA_ACCIO`.

## 10. Neteja de codi

S'han eliminat unes 1.600 línies de codi heretat de jBPM 3 que ja no feien res o feien coses incorrectes:

- el retrocés antic basat en els logs del motor (`AuditoriaAccioHelper`) i les pantalles associades;
- els stubs de logs del motor (`WorkflowEngineApi`: afegir i consultar logs, `retrocedirAccio`...) i els tipus `W*Log` de `helium-disseny`;
- l'escriptura a `hel_registre` (`ExpedientRegistreHelper`, entitat i repositori);
- l'esborrat de l'historial de Flowable en canviar la versió del procés d'un expedient sense retroacció.

## 11. On s'aparta de la proposta

| Tema | Proposta | Implementació | Motiu |
| --- | --- | --- | --- |
| Ordre de les operacions | Per identificador | Per data | Els identificadors de la seqüència no són cronològics entre nodes d'un clúster |
| Purga del retrocés | Marcar com a purgades | Esborrar les files | Més simple i allibera l'espai; l'auditoria ja en conserva la traça |
| Regla de degradació del retrocés (D3, 30 dies) | Incloure-la | No implementada | Contradiu el principi de la mateixa proposta que la purga talla sempre per data, sense forats. La degradació sí que s'ha fet per a l'**auditoria** |
| Finalitzar l'expedient | — | Operació bloquejant; un expedient finalitzat no es pot retrocedir | Restaurar la data de fi no reactiva el procés a Flowable |
| `hel_registre` (D6) | Migrar o arxivar | Arxivar (reanomenar) | La correspondència amb el model nou no és fidel i la taula ja no s'usa |
| Document d'auditoria arxivada | A l'Arxiu si el tipus en té; opcionalment signat | Sempre a la base de dades, sense signar | Simplicitat de la primera versió; vegeu fora de l'abast |
| "Retrocés en curs" | Marca a l'expedient durant la saga | No | La saga s'executa en una sola petició; vegeu fora de l'abast |
| Configuració | Propietats i pantalla d'administració | Paràmetres de l'aplicació (Administració > Paràmetres aplicació) i pipella "Retrocés i auditoria" del tipus | Canvis sense reiniciar i configuració per tipus per pantalla |
| "Eliminar informació de registre" | — | Purga el retrocés i conserva l'auditoria | Abans esborrava l'historial de Flowable, cosa incompatible amb l'objectiu d'auditoria |

## 12. Fora de l'abast d'aquesta implementació

**Retrocés**

- Retrocedir **interessats, relacions entre expedients i terminis**: queden a l'auditoria però no es restauren. Els interessats s'auditen des de la secció 16.
- Restaurar el **contingut de documents desats a l'Arxiu** (es mostren com a no restaurables).
- **Reactivar el procés principal d'un expedient tancat a l'Arxiu** (o en índex de remissió): l'Arxiu no permet tornar-lo a obrir. Si hi és obert (o l'expedient no hi és), sí que es reactiva (secció 23).
  - La **finalització manual** (`ExpedientHelper.finalitzar` → `finalitzarExpedient`) no hi entra: cancel·la les tasques obertes i suspèn les instàncies sense acabar-les, i `desfinalitzarExpedient` les reprèn. Un expedient finalitzat així es pot retrocedir després de desfinalitzar-lo. Travessar l'operació de finalitzar és bloquejant: només un administrador, forçant-ho.
  - **Refer** un retrocés que va reactivar el procés principal: el motor no el pot tornar a finalitzar sense tramitar-lo.
- Captura dels **`scriptTask` BPMN nadius** de Flowable (no passen per Helium; es recomana usar handlers o tasques d'expressió).
- **Marca d'"expedient amb retrocés en curs"** que impedeixi tramitar mentre s'executen les compensacions.
- **Retrocés massiu** amb execucions massives (p. ex. desfer un handler erroni a molts expedients).
- **Punts de retrocés amb nom** i **comparador** de l'estat de l'expedient entre dos moments (millores opcionals de la proposta).

**Auditoria**

- Desar el document d'auditoria arxivada **a l'Arxiu** i **signar-lo** en servidor (`arxivar.signar`); decidir si s'inclou com a annex no visible en tancar l'expedient a l'Arxiu (D9).
- **Signar** els segells o la cadena amb un certificat, o ancorar-ne periòdicament el darrer segell fora de la base de dades (segellat de temps). Ara la integritat depèn que la clau HMAC es mantingui fora de l'abast de qui pot escriure a la base de dades.
- **Enviament a un SIEM** o a un log centralitzat (secció 16, recomanació 3).
- **Retrocés de les accions d'administració** (només s'auditen).
- **Migració de dades** de `hel_registre` al model nou (només s'arxiva).
- Origen `WS`: definit però no establert per cap punt d'entrada.

**Producte i operació**

- **Mesura del sobrecost** en un entorn amb volum real (punt de decisió de la fase 1, D2). La mesura local és a la secció 24.
- **Exportar i importar** (i copiar) la configuració del retrocés i l'auditoria del tipus d'expedient amb la resta del tipus.
- Mostrar a l'**editor BPMN** (i al plugin d'IntelliJ) si un handler és retrocedible.
- **Proves automàtiques d'integració contra Oracle** (les automàtiques usen mocks i H2). Les proves funcionals manuals contra Oracle es descriuen a la secció 14.

## 13. Com provar-ho

1. Aplicar l'script `06_retroces_auditoria.sql` de `scripts/versions/4.0.1/`.
2. Marcar "Amb retroacció" en un tipus d'expedient.
3. Tramitar un expedient (modificar dades, adjuntar documents, completar tasques, executar accions) i revisar la pestanya Registre: vistes, filtres, detall de canvis i CSV.
4. Desfer una operació, retrocedir fins a una tasca i refer el retrocés, comprovant la previsualització i el resultat al procés.
5. Amb un handler de Portafirmes, retrocedir i comprovar que la petició queda cancel·lada.
6. Revisar Consultar → Auditoria d'expedients i Administració → Retrocés i auditoria.
7. Per provar l'arxivat: a la pipella "Retrocés i auditoria" del tipus, "Arxivat" = "Document intern" i "Arxivar després de finalitzar" = 0; finalitzar un expedient, executar la purga des de la pantalla d'administració i comprovar que la pestanya Registre continua mostrant l'auditoria.

Proves automàtiques: `RetrocesHelperTest`, `RetrocesExecucioHelperTest`, `AuditoriaArxiuHelperTest`, `RetrocesConfigTest`, `CatalegHandlersPredefinitsTest` (helium-service) i `HeliumRetrocesMotorFlowableTest`, `HeliumHandlerFlowableTest` (helium-flowable).

## 14. Proves funcionals realitzades

Proves fetes el 02/12/2026 a l'aplicació local (`HeliumBackBootApp`, Oracle 23ai, usuari `hel_admin` amb permís d'administració), amb el tipus **REG_FLOW** (amb retroacció) i el procés `regProces`:

`REG- Variables` → subprocés incrustat amb `REG- Tasca del subproces` → `REG- Tasca final` → fi.

- **Expedients de prova:**
  - 103 "RETRO-PROVA 1 selectiu";
  - 104 "RETRO-PROVA 2 temporal".

  Les operacions s'han fet des de les pantalles (pestanyes Dades, Documents, Tasques, Accions i Registre, la modal de previsualització i les pantalles d'administració) o amb les mateixes crides HTTP que fan aquestes pantalles.
- **Comprovació:** cada resultat s'ha verificat a la base de dades amb consultes de només lectura:
  - dades de l'expedient (`HEL_EXPEDIENT_DADES`);
  - tasques i execucions de Flowable;
  - `HEL_AUDITORIA_ACCIO` i `HEL_RETROCES_OPERACIO` (estat de cada operació).
- **Estat final:** en acabar, s'ha restaurat la configuració del tipus i dels paràmetres globals i s'han esborrat les accions de prova. Els expedients 103 i 104 es conserven.

### Resultats

| # | Casuística | Passos | Resultat esperat | Resultat |
| --- | --- | --- | --- | --- |
| 1 | Desfer una modificació de dada | `regText` "valor A" → "valor B"; *Desfer* des del Registre | La previsualització mostra B → A; la dada torna a A; l'operació queda *Retrocedida* i el retrocés és una operació nova | ✅ Correcte |
| 2 | Refer un retrocés | *Refer* el retrocés de la prova 1 | La dada torna a B; l'operació original queda *Refeta* i es pot tornar a desfer | ✅ Correcte |
| 3 | Conflicte | Modificar `regText` a "valor C" i desfer l'operació A → B | La previsualització marca el conflicte (valor actual C ≠ B). Sense forçar, es rebutja amb un missatge clar; forçant, la dada torna a A | ✅ Correcte |
| 4 | Desfer la creació d'una dada | Desfer l'operació que va crear `regText` | La variable desapareix de l'expedient | ✅ Correcte |
| 5 | Desfer l'esborrat d'una dada | Esborrar `regText` des de la pestanya Dades i desfer-ho | La variable es torna a crear amb el valor anterior | ✅ Correcte |
| 6 | Refer dues vegades | Tornar a refer un retrocés ja refet | Es rebutja: "Aquest retrocés ja s'ha desfet" | ✅ Correcte |
| 7 | Camps de l'expedient | Modificar títol i comentari (Eines > Modificar informació) i desfer-ho | Títol i comentari tornen als valors originals (el comentari, a buit) | ✅ Correcte |
| 8 | Adjuntar un document i desfer-ho | Adjuntar un fitxer de text i desfer l'operació | El document es desenllaça de l'expedient (esborrat lògic: el contingut es conserva) | ✅ Correcte |
| 9 | Esborrar un document i desfer-ho | Refer l'adjunció, esborrar el document des de la pestanya Documents i desfer l'esborrat | El document torna a estar enllaçat a l'expedient | ✅ Correcte (vegeu l'observació O1) |
| 10 | Retrocés temporal dins d'un subprocés | Completar les dues primeres tasques i retrocedir fins a la compleció de la del subprocés | El procés torna a `REG- Tasca del subproces`, amb l'execució del subprocés com a àmbit | ✅ Correcte |
| 11 | Retrocés temporal amb operacions posteriors | Retrocedir fins a la compleció de `REG- Variables` | Es desfan aquesta operació i les 3 posteriors; el procés torna a `REG- Variables` i `regText` al valor d'abans (t2 → t1) | ✅ Correcte |
| 12 | Refer un retrocés temporal | Refer el retrocés de la prova 11 | El procés torna a la tasca del subprocés i `regText` a t2 | ✅ Correcte |
| 13 | Expedient finalitzat (operació bloquejant) | Completar totes les tasques (l'expedient finalitza) i retrocedir la darrera | La previsualització explica que cal desfinalitzar-lo; es rebutja sense forçar i també forçant, i també en mode selectiu | ✅ Correcte (vegeu O2) |
| 14 | Desfer un retrocés amb un altre retrocés | Desfer en mode selectiu una operació *Refer* | Es rebutja: "feu servir l'opció de refer" | ✅ Correcte |
| 15 | Retrocés desactivat globalment | "Retrocés actiu" = No a Paràmetres aplicació; modificar una dada | L'operació queda a l'auditoria sense informació de retrocés; la previsualització no deixa retrocedir | ✅ Correcte (vegeu O3) |
| 16 | Validació dels paràmetres | Desar "Expedients per transacció" = 0 i "Programació" = "cada dia" | El navegador atura el 0; el servidor rebutja el cron, marca el camp i no desa res | ✅ Correcte, després de corregir els errors E1 i E2 |
| 17 | Paràmetre del tipus i purga manual | "Màxim d'operacions per expedient" = 3 al tipus; purga del tipus des d'Administració > Retrocés i auditoria | La pantalla mostra la configuració efectiva; cada expedient conserva 3 operacions retrocedibles (20 purgades); l'auditoria i el document encara referenciat es conserven | ✅ Correcte, després de corregir l'error E3 |
| 18 | Eliminar informació de retrocés | Eines > "Eliminar informació de retrocés" | S'esborren les operacions retrocedibles, es conserva l'auditoria i queda registrada l'acció amb els comptadors | ✅ Correcte (vegeu O4) |
| 19 | Valors a l'auditoria | "Desar els valors a l'auditoria" = Sí al tipus; modificar una dada | El resum de canvis inclou el valor anterior i el nou | ✅ Correcte |
| 20 | Arxivat de l'auditoria | "Arxivat" = Document intern i 0 dies al tipus; purga general | Les files d'auditoria dels expedients finalitzats (104 i 4) passen a un document `AUDITORIA:<id>` comprimit, amb el hash i l'índex resum; es purga el seu retrocés. La pestanya Registre i el detall de canvis continuen funcionant | ✅ Correcte (vegeu O5) |
| 21 | Pantalla d'auditoria transversal | Consultar > Auditoria d'expedients, amb el filtre per categoria | Llista paginada, enllaç a l'expedient, acció i canvis; el filtre "Retrocés" retorna només aquestes operacions; índex resum dels arxivats | ✅ Correcte, després de corregir els errors E4 i E5 |
| 22 | Canvi de la programació de la purga | "Programació" = `0 30 3 * * *` i, després, buida | El Monitor mostra la propera execució a les 03:30 a l'instant, sense reiniciar, i torna a les 02:00 | ✅ Correcte (vegeu E6) |
| 23 | Efecte extern compensable | Acció script que desa `setDadaRetroces("peticio","P-123")` i té script de retrocés; desfer-la | La previsualització mostra l'efecte extern; la compensació s'executa abans de restaurar (rep la dada) i queda "ja desfet" | ✅ Correcte |
| 24 | Compensació que falla | Acció amb un script de retrocés que llança una excepció; desfer-la | No es modifica cap dada; l'operació queda *Parcial* amb l'error; forçant com a administrador, la compensació queda "omesa" i la dada es restaura | ✅ Correcte |
| 25 | Variable "No retrocedir valor" | Marcar `regData`, modificar-la i desfer-la | L'operació queda a l'auditoria però sense informació de retrocés; la previsualització ho explica | ✅ Correcte |
| 26 | Desfer en mode selectiu la tramitació d'una tasca | Completar `REG- Variables` i *Desfer* (no *Retrocedir fins aquí*) | No s'ha de poder (el procés no tornaria enrere) | ❌ → ✅ Corregit (error E7) |

**No provat a l'aplicació** (cobert per proves automàtiques o fora del que permet l'entorn local):

| Casuística | Motiu | Cobertura |
| --- | --- | --- |
| Tipus d'expedient sense retroacció | Tots els tipus per flux de l'entorn la tenen activada | `RetrocesConfigTest` |
| Límits per a usuaris sense permís d'administració | Només hi ha l'usuari administrador | `RetrocesExecucioHelperTest` (límits) |
| Handlers retrocedibles (Portafirmes) i no retrocedibles (Notib, RegWeb) | No hi ha integracions configurades a l'entorn local | `RetrocesExecucioHelperTest`, `CatalegHandlersPredefinitsTest` |
| Retrocés de tasques amb dades de formulari, paral·lel i timers | El procés de prova no en té | `HeliumRetrocesMotorFlowableTest` |
| API interna `/rest/v1/auditoria` i execució massiva BUIDARLOG | L'API interna no s'executa a l'entorn local | — |

### Errors trobats i corregits

| # | Error | Correcció |
| --- | --- | --- |
| E1 | **Paràmetres duplicats a `HEL_PARAMETRE`.** Les files inicials tenen identificadors fixos (1–4), però el generador començava per 1: el primer paràmetre del retrocés va agafar l'identificador 1 i la pantalla de paràmetres va donar un error 500. A la base de dades local la taula no té clau primària; en un entorn amb clau, l'error seria en desar | `06_retroces_auditoria.sql` (i les dades de l'esquema complet) avancen el generador de `hel_parametre` per sobre dels identificadors existents. A la base local s'ha corregit la fila |
| E2 | Amb un error de validació, la pantalla de paràmetres quedava sense cap pestanya activa: la pestanya arribava repetida (camp ocult i URL) | Formulari amb una acció explícita i controlador que es queda amb el primer valor |
| E3 | **La purga fallava a Oracle** ("could not extract ResultSet") i es desfeia. Per dir "sense límit" usava una data de l'any ~146 milions, que Oracle no admet. Afectava la purga amb documents, "Eliminar informació de retrocés", la purga d'un expedient i l'arxivat de l'auditoria | Data límit el 31/12/9999 i prova `RetrocesPurgaHelperTest` |
| E4 | La pantalla d'auditoria no compilava: la plantilla contenia `#{{...}}`, que el JSP interpreta com una expressió | S'escapa el `#` |
| E5 | A la pantalla d'auditoria, la columna "Acció" sortia buida i tots els expedients es marcaven com a "esborrat": el datatable només envia les propietats de les columnes declarades | Columnes ocultes per a les propietats que fan servir les plantilles |
| E6 | El Monitor mostrava la clau sense traduir de la tasca de purga | Missatge afegit |
| E7 | **Desfer en mode selectiu la tramitació d'una tasca** marcava l'operació com a retrocedida però deixava el procés a la tasca següent, en un estat incoherent | En mode selectiu, les operacions que van moure el procés es bloquegen amb un missatge que remet a "Retrocedir fins aquí"; a la pestanya Registre només s'hi mostra aquesta opció. Prova nova a `RetrocesExecucioHelperTest` |
| E8 | **Els diàlegs `confirm()` natius** (iniciar expedient, desfer/refer, purga, esborrar, executar acció, completar tasca, "Eliminar informació de retrocés", finalitzar...) bloquejaven la pàgina, i amb les modals de Helium sortien dues vegades (el botó clonat al peu de la modal duplicava l'`onclick`) | Modal de confirmació pròpia (`webutilConfirmar`, `webutilConfirmarClic`, `webutilConfirmarEnviament`, `webutilAvisar`) als scripts comuns i a les pantalles del camí de les proves; els botons clonats ja no dupliquen l'`onclick` |

### Observacions pendents (no bloquejants)

| # | Observació | Proposta |
| --- | --- | --- |
| O1 | L'esborrat d'un document des de la pestanya Documents queda registrat com a "Execució automàtica del procés", en lloc d'una acció pròpia d'esborrar document | **Resolt** (secció 16): aquest camí escriu `PROCES_DOCUMENT_ESBORRAR` |
| O2 | Els motius de bloqueig de la previsualització es concatenen sense espai ("…retrocedir.El procés…") | Separar-los en una llista |
| O3 | Amb el retrocés desactivat globalment, el missatge diu "El tipus d'expedient no té el retrocés actiu" | Distingir el motiu global del del tipus |
| O4 | Després d'"Eliminar informació de retrocés", el missatge encara parla d'"informació de registre" | Actualitzar el text |
| O5 | El resultat de la purga mostra "0 expedients" quan només ha arxivat auditoria | Afegir el comptador d'expedients arxivats |
| O6 | A la pestanya Registre, la descripció dels retrocessos mostra el codi intern de l'acció desfeta (p. ex. `PROCES_VARIABLE_MODIFICAR (#469)`) | Mostrar-ne el nom traduït |
| O7 | Encara queden `confirm()` natius en pantalles fora del camí de les proves (execucions massives, alertes, errors, anul·lar, aturar, canvi de versió, reassignar, informes...) | Passar-los a `webutilConfirmar` |

## 15. Punts per decidir

| # | Pregunta | Estat a la implementació |
| --- | --- | --- |
| D2 | Sobrecost acceptable de la captura | Mesurat en local (secció 24): < 1 ms per operació i cap diferència apreciable als temps de resposta; falta un entorn amb volum real |
| D3 | Durades de purga per defecte | 90 dies, 15 dies si està finalitzat, 200 operacions; sense degradació del retrocés |
| D5 | Forçar per sobre d'operacions bloquejants | Només amb permís d'administració sobre l'expedient, amb avís |
| D6 | Destí de `hel_registre` | Arxivada com a `HEL_REGISTRE_ARXIU`; cal decidir quan s'elimina |
| D7 | Valors a l'auditoria i retenció | Per defecte només codis; retenció desactivada fins que l'organització fixi el període |
| D9 | Arxivat de l'auditoria | Implementat i desactivat (`NO`); cal decidir quan s'activa i si va a l'Arxiu |
| — | Límits de retrocés per a no administradors | Desactivats per defecte; cal decidir si s'activen |
| — | Interessats, relacions i terminis | Cal decidir si es volen retrocedir en una fase posterior |
| D8 | Registre de consultes | Implementat i desactivat per defecte; cal decidir per a quins tipus s'activa i quant de temps es conserva |
| — | Clau dels segells | Cal generar-la i desar-la a les propietats de cada entorn (secció 16); sense clau els segells són SHA-256 |
| — | Processos acabats | Els finalitzats manualment es poden retrocedir després de desfinalitzar-los. Els que han arribat a l'event de fi (subprocessos i procés principal) es reactiven (seccions 22 i 23), excepte si l'expedient està tancat a l'Arxiu |

## 16. Comparació amb altres sistemes i millores

### Comparació

En l'essencial, l'auditoria de Helium fa el mateix que les altres aplicacions de tramitació: registra qui, què, quan, sobre quin expedient i amb quin resultat. Les diferències són als extrems. En detall n'hem fet més que la majoria, sobretot pel retrocés. En protecció dels registres i en cobertura n'havíem fet menys del que s'acostuma a exigir. La comparació es fa amb la pràctica general (gestors d'expedients, gestors documentals que segueixen MoReq/ISO 15489, i el que demanen l'ENS i l'RGPD), no amb cap aplicació concreta.

**Igual que la resta**

- Una traça per expedient de les accions dels usuaris i del sistema.
- El nom de l'usuari autenticat, la data, el tipus d'acció i l'element afectat.
- Una consulta per expedient i una de transversal, filtrables i exportables a CSV.

**Més enllà del que és habitual**

- **Valors abans i després.** Normalment es registra "s'ha modificat la variable X". Helium desa el valor anterior (per al retrocés) i, opcionalment, el nou al resum. Pocs sistemes ho fan fora dels que versionen les entitats.
- **Agrupació per operació.** Completar una tasca, amb els handlers i els canvis de dades que fa, queda com una sola operació amb les accions penjant-ne. Altres sistemes en fan una llista plana d'esdeveniments.
- **Intents fallits i execucions automàtiques.** Molts sistemes només registren el que s'ha confirmat, i els timers i els jobs sovint no deixen cap rastre de negoci.
- **Origen de l'operació** (pantalla, API, execució massiva, Distribució, sistema), poc habitual a nivell d'expedient.
- **L'auditoria sobreviu a l'esborrat de l'expedient.** És el que MoReq demana quan es destrueix un expedient: queda constància que ha existit. Moltes aplicacions esborren l'historial en cascada, com feia Helium abans.
- **Retenció i degradació configurables per tipus.** Encaixa amb la minimització de l'RGPD, i és rar en aplicacions de tramitació.
- **El retrocés.** És la diferència més gran. En l'àmbit administratiu, el que és habitual és no desfer res: un error es corregeix amb una actuació nova (rectificació, revocació, nova tasca) que queda a la traça. Helium ho fa compatible perquè el retrocés és una operació auditada més i es pot refer. Tot i així, és una funcionalitat poc corrent, i convé decidir qui la pot fer servir: ara són els usuaris amb gestió del registre, supervisió o administració, sense límits per defecte.

**Per sota del que s'acostuma a exigir** (abans de les millores d'aquesta secció)

| Aspecte | Pràctica habitual o requisit | Helium abans | Helium ara |
| --- | --- | --- | --- |
| Integritat dels registres | L'ENS demana protegir els registres d'activitat contra modificació i esborrat; en nivell alt sovint s'encadenen amb hash, es segellen o s'envien a un repositori de només escriptura | Files en una taula normal, modificables sense que es detecti. Només el document arxivat tenia SHA-256 | **Fet (1):** segells encadenats amb HMAC i verificació periòdica |
| Cobertura completa | Totes les accions sobre l'expedient | Esborrar un document des de la pestanya Documents quedava com a "execució automàtica" (O1); els interessats no deixaven rastre; el motiu dels errors només es desava en dos camins | **Fet (2)** |
| Accions d'administració i configuració | Canvis de permisos, de rols, de disseny i de configuració auditats | L'auditoria era només per expedient | **Fet (2)** |
| Registre de consultes (qui ha vist què) | Habitual, i sovint exigit amb dades personals sensibles (salut, serveis socials, menors) | No es feia (D8) | **Fet (4)**, activable per tipus |
| Enviament a un SIEM o log centralitzat | Habitual per a l'ENS i les eines de correlació del CCN-CERT | No n'hi ha | Pendent (3) |
| Signatura de l'auditoria arxivada i relació amb l'expedient ENI | En alguns sistemes la traça s'incorpora a l'expedient electrònic o a l'arxiu en tancar-lo | Document intern amb SHA-256, sense signar (D9) | Pendent (5) |

**Recomanacions**, de més a menys important:

1. Fer els registres verificables (hash encadenat per expedient i verificació periòdica). **Fet.**
2. Completar la cobertura: interessats, esborrat de documents, motiu dels errors a tots els camins i accions d'administració sobre els tipus d'expedient i els permisos. **Fet.**
3. Exportar al SIEM de l'organització (syslog o JSON), si la CAIB en té un per a les aplicacions. Pendent.
4. Registre de consultes, almenys per als tipus d'expedient amb dades sensibles. **Fet.**
5. Signar el document d'auditoria arxivada i decidir si va a l'Arxiu (D9). Pendent.

### 1. Integritat verificable (segells encadenats)

**Què protegeix.** Una fila de l'auditoria modificada, esborrada (al mig o al final) o inserida fora de l'aplicació es detecta en la verificació següent. Excepció: esborrar les darreres files d'una cadena i, alhora, retocar el darrer ordre i segell de `hel_auditoria_cadena` no es detecta, perquè la referència de la cua és a la mateixa base de dades (prova I5, observació P-O1). Amb la clau HMAC fora de la base de dades, qui només té accés d'escriptura a la base de dades no pot recalcular els segells. Sense clau (SHA-256) es detecten els canvis accidentals o parcials, però algú amb accés complet podria refer tota la cadena.

**Cadenes.** Cada fila pertany a una cadena, fixada en inserir-la (`AuditoriaAccio.calcularCadena`, `@PrePersist`):

| Cadena | Files |
| --- | --- |
| `X<expedientId>` | Les de l'expedient (també quan s'esborra l'expedient: la cadena es manté) |
| `T<tipusId>` | Accions d'administració d'un tipus d'expedient |
| `N<entornId>` | Accions d'administració de l'entorn |
| `G` | Accions d'administració globals (p. ex. paràmetres de l'aplicació) |

**Segellat.** No es fa a la transacció de l'operació, perquè no l'alenteixi ni n'ordeni l'escriptura entre nodes. La tasca programada **`segellarAuditoria`** (cada minut, un sol node alhora amb el bloqueig `SEGELL` a `hel_retroces_purga`, com a màxim 45 s per execució) agafa les files confirmades sense segellar per ordre d'id i, per a cada una:

- li assigna l'ordre següent de la seva cadena (`segell_ordre`) i l'ordre de la seva operació pare (`segell_pare`, en lloc de l'id, que canvia en desarxivar);
- completa el número, el tipus i l'entorn de l'expedient si encara no els tenia;
- calcula `segell_hash = HMAC-SHA256(clau, segell_anterior + contingut)`, on el contingut són tots els camps que no canvien després de desar la fila, separats per un caràcter de control, amb una versió de format. No hi entren l'id ni l'expedient (canvien en desarxivar i en esborrar l'expedient), ni el resum de canvis, que la degradació esborra: hi entra el seu SHA-256 (`resum_hash`);
- actualitza `hel_auditoria_cadena` (darrer ordre i darrer segell).

Un fill amb l'operació pare encara sense segellar espera a la propera execució.

**Verificació.** La mateixa tasca verifica, després de segellar, les cadenes amb files noves i les que fa més de N dies que no es verifiquen (paràmetre "Tornar a verificar les cadenes", 30 per defecte). `AuditoriaSegellHelper.verificar` recalcula cada segell i comprova:

- que no hi falten ordres (forats) ni n'hi ha de repetits;
- que cada fila enllaça amb l'anterior;
- que el segell coincideix amb el contingut i, si hi ha resum de canvis, que coincideix amb el seu hash;
- que cada fill segueix penjant de la mateixa operació;
- que la cadena acaba al darrer segell de `hel_auditoria_cadena` (així es detecta que s'hagin esborrat les darreres files o se n'hagin afegit).

Inclou les files arxivades (es llegeixen del document intern). El resultat es desa a la cadena i es mostra a Administració → Retrocés i auditoria. Un error també s'escriu al log de l'aplicació amb nivell ERROR, perquè la monitorització el pugui detectar.

**Purgues legítimes.** No trenquen la cadena:

- la **retenció final** anota a `ordre_purgat` l'ordre més alt de les files que esborra (`AuditoriaCadenaRepository.marcarPurgat`), i la verificació accepta que hi faltin;
- l'**arxivat** conserva els camps del segell a les files del document i no arxiva un expedient amb files pendents de segellar;
- en esborrar el **document d'auditoria arxivada** per retenció, s'anota l'ordre màxim que contenia (`marcarCadenaPurgada`);
- la **degradació** esborra el resum de canvis, però el segell inclou el seu hash;
- **esborrar l'expedient** només en desvincula les files.

**Clau.** Propietat `es.caib.helium.auditoria.segell.clau` al fitxer de propietats de cada entorn (p. ex. `openssl rand -hex 32`). Si es canvia, les files ja segellades es continuen verificant només si la clau anterior és la configurada: **no s'ha de canviar** sense un procediment de rotació (no implementat). Cada fila desa l'algorisme amb què s'ha segellat; una fila HMAC sense clau configurada es marca com a no verificable.

**On és:** `retroces/AuditoriaSegellHelper` (segellat, verificació, estat), `AuditoriaAccio` (camps i cadena), `AuditoriaCadena`, `AuditoriaArxiuHelper` (arxivat i retenció), `TascaProgramadaConfig.segellarAuditoria`. Proves: `AuditoriaSegellHelperTest`.

### 2. Cobertura completa

- **Interessats.** `ExpedientInteressatHelper.create`, `update` i `delete` (pantalla i `HeliumApi`) escriuen `INTERESSAT_CREAR`, `INTERESSAT_MODIFICAR` i `INTERESSAT_ESBORRAR` (categoria Interessats) amb el codi i el nom o la raó social. No són retrocedibles. `delete` esborra l'interessat explícitament (`interessatRepository.delete`): treure'l de la llista de l'expedient (`orphanRemoval`) no l'esborrava (error P1).
- **Esborrar un document a la pestanya Documents** (`ExpedientDocumentServiceImpl.delete`) escriu `PROCES_DOCUMENT_ESBORRAR` abans d'esborrar-lo. Abans quedava com a "execució automàtica" (O1, resolt). La descripció d'adjuntar i esborrar un adjunt és el seu títol (un adjunt no té codi de document).
- **Executar script** (`ExpedientServiceImpl.procesScriptExec`) escriu `PROCES_SCRIPT_EXECUTAR` abans d'executar l'script, perquè un script que falla deixi la fila ERROR (error P2).
- **Motiu de tots els errors.** L'aspecte `retroces/AuditoriaAspecte` crida `RetrocesHelper.marcarError` quan qualsevol mètode públic d'un servei llança una excepció. Perquè s'executi abans que la transacció es desfaci, la gestió de transaccions té ara un ordre explícit (`config/TransaccionsConfig`, `@EnableTransactionManagement(order = LOWEST_PRECEDENCE - 100)`) i l'aspecte el de més endins.
- **Accions d'administració.** El mateix aspecte audita els mètodes que modifiquen (`create`, `update`, `delete`, `afegir`, `importar`, `desplegar`, `propagar`, `copiar`...) dels serveis de disseny (tipus d'expedient, definicions de procés, camps, documents, accions, dominis, enumeracions, terminis, validacions), de l'entorn, dels paràmetres de l'aplicació i de les àrees i els càrrecs. Només la crida més externa: importar un tipus d'expedient deixa una sola fila. `AuditoriaAdminHelper` hi desa:
  - el tipus: `ADMIN_PERMIS` si el mètode és de permisos, `ADMIN_CONFIGURACIO` per a l'entorn, els paràmetres, les àrees i els càrrecs, i `ADMIN_DISSENY` per a la resta (categories Permisos, Administració i Disseny);
  - el tipus d'expedient i l'entorn afectats, deduïts dels paràmetres (`expedientTipusId`, `entornId`, `definicioProcesId`...). Si els paràmetres no en donen cap pista (p. ex. esborrar per id), l'entorn és l'actual de la petició (`EntornActual`), perquè la fila surti a la consulta dels administradors de l'entorn (error P4);
  - el servei i el mètode com a descripció, amb el codi de l'element;
  - els paràmetres resumits: identificadors, codis, noms i, per als permisos, a qui s'atorguen i quins. Mai els continguts (fitxers, scripts).

  Es veuen a la pantalla d'auditoria transversal (amb el tipus o l'entorn), no a la pestanya Registre de cap expedient.

### 4. Registre de consultes

- **Activació:** paràmetre "Registrar les consultes", per tipus d'expedient (desactivat per defecte). Retenció amb "Esborrar les consultes (dies)", dins la purga programada.
- **Què es registra** (`AuditoriaConsultaElementEnumDto`): la fitxa de l'expedient (`ExpedientServiceImpl.findAmbIdAmbPermis`), les dades (`ExpedientDadaServiceImpl.findAmbInstanciaProces`, la vista per processos de la pestanya Dades, i `findDadesExpedient`, la vista de taula), la llista de documents i el ZIP (`ExpedientDocumentServiceImpl.findAmbInstanciaProces`, `findDocumentsExpedient`, `ExpedientServiceImpl.getZipDocumentacio`), la descàrrega d'un document, d'una versió o d'una firma (`arxiuFindAmbDocument`, `arxiuFindAmbDocumentVersio`, `getArxiuFirma`), el formulari d'una tasca (`TascaServiceImpl.findAmbIdPerTramitacio`), els interessats (`ExpedientInteressatServiceImpl.findPerDatatable`, `findOne`) i el registre (`ExpedientRegistreServiceImpl.registreFindOperacions`). Amb l'usuari, la data, l'origen, l'element i, si n'hi ha, el document o la tasca.
- **Rendiment:** les consultes no s'escriuen a la transacció de lectura. `AuditoriaConsultaHelper` les posa en una cua en memòria i les desa per lots cada 10 segons (i en aturar l'aplicació). Una consulta repetida pel mateix usuari al mateix element dins 5 minuts es registra una sola vegada. Si el node s'atura de cop, es perden les dels darrers segons; si la base de dades no respon, la cua es limita a 20.000 consultes. Un error en registrar no impedeix mai la consulta.
- **On es consulta:** pestanya Registre (botó Consultes), pantalla d'auditoria transversal (secció Registre de consultes) i API interna.
- **Taula:** `hel_auditoria_consulta`, sense clau forana: si s'esborra l'expedient, les consultes es conserven desvinculades. No forma part de la cadena de segells.

### Proves funcionals de les millores

Proves fetes el 04/12/2026 a l'aplicació local (`HeliumBackBootApp` amb devtools, Oracle 23ai, usuari `hel_admin`), amb l'script de BD aplicat, la clau de segell configurada (HMAC-SHA256) i el tipus **test_bpmn** (102) amb retrocés i "Registrar les consultes" actius.

- **Expedient de prova:** 152 (`1068/2026`, "Prova rt01").
- **Com:** les operacions s'han fet des de les pantalles (pestanyes Interessats, Documents, Registre, Tasques; Eines > Executar script; Disseny > Enumeracions; Administració > Retrocés i auditoria; Consultar > Auditoria d'expedients) o amb les mateixes crides HTTP que fan aquestes pantalles. Cada resultat s'ha comprovat a la base de dades (`HEL_AUDITORIA_ACCIO`, `HEL_AUDITORIA_CADENA`, `HEL_AUDITORIA_CONSULTA`, `HEL_RETROCES_PURGA`).
- **Manipulacions directes a la base de dades** (proves I2–I6), amb autorització i restaurant-ho tot: abans es va copiar la cadena `X152` (5 files, de la 903 a la 907) i la seva fila de `HEL_AUDITORIA_CADENA` a taules temporals. Cada canvi es va desfer des de la còpia (`INSERT ... SELECT *` de les files originals) i es va tornar a verificar. En acabar, totes les cadenes es van verificar correctes i es van esborrar les taules temporals.
- **Dades de prova que queden:** les files d'auditoria de les proves (no es poden esborrar sense trencar la cadena, i és el comportament esperat) i el contingut dels dos documents adjuntats, desenllaçats (esborrat lògic: la purga els esborrarà). L'interessat, els documents i les enumeracions de prova s'han esborrat.

**Integritat (segells encadenats)**

| # | Casuística | Passos | Resultat esperat | Resultat |
| --- | --- | --- | --- | --- |
| I1 | Verificar una cadena íntegra | Registre → "Verificar integritat" | Modal (no pàgina sencera) amb "L'auditoria de l'expedient és íntegra", 5 files, 0 per segellar, HMAC-SHA256 | ✅ Correcte |
| I2 | Modificar un camp d'una fila | `update` de `usuari` = 'intrus' a la fila 905 | "La fila 3 (…, intrus, TASCA_FORM_GUARDAR) s'ha modificat després de segellar-la". Restaurat → íntegra | ✅ Correcte |
| I3 | Esborrar una fila del mig | `delete` de la fila 905 | "Falten les files 3 (esborrades)". Reinserida → íntegra | ✅ Correcte |
| I4 | Esborrar la darrera fila | `delete` de la fila 907 | "Falten les darreres files 5 (esborrades)" (la cua no coincideix amb `hel_auditoria_cadena`) | ✅ Correcte |
| I5 | Esborrar la darrera fila i retocar l'estat de la cadena | I4 i, a més, `hel_auditoria_cadena` amb l'ordre 4 i el segell de la fila 906 | **No es detecta**: es pot truncar la cua si també es modifica `hel_auditoria_cadena`. És la limitació coneguda d'una cadena guardada a la mateixa base de dades; vegeu l'observació P-O1. Restaurat → íntegra | ⚠️ Limitació |
| I6 | Inserir una fila falsa al final | Fila 999001 amb l'ordre 6, enllaçada amb el segell de la 907 i un segell inventat | "La fila 6 (…, intrus, EXPEDIENT_INICIAR) s'ha modificat després de segellar-la" i "Hi ha files posteriors al darrer segell de la cadena (afegides)" | ✅ Correcte |
| I7 | Pantalla d'administració | Administració > Retrocés i auditoria amb la cadena trencada (I6) | El panell d'integritat surt en vermell amb la cadena, l'expedient i els errors. Esborrada la fila falsa, el botó de tornar a verificar mostra "La cadena és íntegra (5 files verificades)" | ✅ Correcte |
| I8 | Segellat de les files noves | Operacions de les proves C1–C6 | Totes segellades amb HMAC-SHA256 en menys d'un minut (`segellarAuditoria`), a la cadena que els toca: `X152`, `T102` i, després de P4, `N1` (cadena nova, ordre 1) | ✅ Correcte |
| I9 | Verificació de totes les cadenes | Tornar a verificar les 17 cadenes en acabar | 17 cadenes, 0 per verificar, 0 amb errors | ✅ Correcte |

**Cobertura**

| # | Casuística | Passos | Resultat esperat | Resultat |
| --- | --- | --- | --- | --- |
| C1 | Crear i modificar un interessat | Pestanya Interessats: persona física "PROVA-AUD-1" i, després, el segon llinatge | `INTERESSAT_CREAR` i `INTERESSAT_MODIFICAR`, categoria Interessats, origen Pantalla, amb el codi i el nom | ✅ Correcte |
| C2 | Esborrar un interessat | Accions → Esborrar | L'interessat desapareix i queda `INTERESSAT_ESBORRAR` | ❌ → ✅ Corregit (error P1) |
| C3 | Adjuntar i esborrar un document | Nou document (adjunt de text) i esborrar-lo des de la pestanya Documents | `PROCES_DOCUMENT_ADJUNTAR` i `PROCES_DOCUMENT_ESBORRAR` (no "execució automàtica"), amb el títol del document | ✅ Correcte, després de la millora P5 |
| C4 | Motiu d'un error | Eines > Executar script amb `throw new IllegalStateException("Error de prova de l'auditoria")` | Fila `PROCES_SCRIPT_EXECUTAR` amb resultat ERROR i el missatge de l'excepció, a la pestanya Registre i a l'auditoria transversal | ❌ → ✅ Corregit (error P2) |
| C5 | Modal de confirmació | Executar script: el diàleg "Esteu segur…?" | Es pot acceptar (no queda sota la capa de "dades carregant") | ✅ Correcte |
| C6 | Accions d'administració | Disseny > Enumeracions del tipus: crear `prova_auditoria` i esborrar-la | `ADMIN_DISSENY` (categoria Disseny) amb "Enumeracio.create (prova_auditoria)" i els paràmetres resumits; a l'auditoria transversal, amb l'etiqueta "administració" | ✅ Correcte. L'esborrat, després de corregir l'error P4 |

**Registre de consultes**

| # | Casuística | Passos | Resultat esperat | Resultat |
| --- | --- | --- | --- | --- |
| Q1 | Fitxa, registre i interessats | Obrir l'expedient i les pestanyes Registre i Interessats; obrir un interessat | Una consulta per element, amb el codi de l'interessat quan s'obre | ✅ Correcte |
| Q2 | Dades i documents | Pestanyes Dades i Documents | Consultes DADES i DOCUMENTS | ❌ → ✅ Corregit (error P3) |
| Q3 | Formulari d'una tasca | Tasques → Accions → Tramitar | Consulta TASCA amb l'id i el nom de la tasca ("inici") | ✅ Correcte |
| Q4 | Repetició dins 5 minuts | Tornar a obrir la pestanya Dades i la fitxa | No es registren de nou | ✅ Correcte (vegeu P-O2) |
| Q5 | Escriptura per lots | Comprovar la taula als ~10 s | Les consultes hi són amb l'usuari, l'hora i l'origen | ✅ Correcte |
| Q6 | Consulta a la pantalla | Registre → Consultes | Modal maximitzada amb la llista (data, usuari, què, element, origen) | ✅ Correcte |

**Proves automàtiques:** les 135 de `helium-service` correctes (inclosa la nova `AuditoriaConsultaAdminTest.senseTipusNiEntornAlsParametresAgafaLEntornActual`).

#### Errors trobats i corregits

| # | Error | Correcció |
| --- | --- | --- |
| P1 | **Esborrar un interessat no l'esborrava.** El missatge deia que s'havia esborrat, però continuava a la llista i a `hel_interessat`. L'esborrat es confiava a l'`orphanRemoval` de `Expedient.interessats`, que no actuava. Es va comprovar que l'error ja hi era abans de l'auditoria (traient la crida d'auditoria, tampoc s'esborrava). La primera prova va deixar una fila `INTERESSAT_ESBORRAR` (la 954) d'un esborrat que no es va fer; es conserva perquè forma part de la cadena | `ExpedientInteressatHelper.delete` crida `interessatRepository.delete` |
| P2 | **Un script que fallava no deixava cap fila d'auditoria.** `procesScriptExec` escrivia `PROCES_SCRIPT_EXECUTAR` després d'executar l'script; si fallava, no hi havia operació oberta i `registrarErrors` no tenia cap fila arrel per copiar | La fila s'escriu abans d'executar l'script (com fan les accions). Documentat a A.6 |
| P3 | **No es registraven les consultes de les pestanyes Dades i Documents.** La pestanya les carrega per processos (`findAmbInstanciaProces`), i el registre era només a la vista de taula (`findDadesExpedient`, `findDocumentsExpedient`) | Registre també a `ExpedientDadaServiceImpl.findAmbInstanciaProces` i `ExpedientDocumentServiceImpl.findAmbInstanciaProces` |
| P4 | **Les accions d'administració per id no sortien enlloc.** "Enumeracio.delete" només rep l'id: la fila quedava sense tipus ni entorn, a la cadena `G`, i la consulta d'auditoria (que filtra per entorn) no la mostrava | Si no es dedueix l'entorn dels paràmetres, s'agafa el de la petició (`EntornActual`): la fila va a la cadena `N<entorn>` i la veuen els administradors de l'entorn. Prova automàtica nova |
| P5 | En adjuntar un document la descripció quedava buida, i en esborrar-lo mostrava el codi intern (`1796395679219`) | Per als adjunts, la descripció és el títol |

#### Observacions (no bloquejants)

| # | Observació | Proposta |
| --- | --- | --- |
| P-O1 | Qui pot escriure a la base de dades pot truncar la cua d'una cadena si també retoca `hel_auditoria_cadena` (prova I5). Les modificacions, els forats i les insercions sí que es detecten | Publicar periòdicament el darrer segell de cada cadena fora de la base de dades (log de l'aplicació, SIEM, punt 3) o segellar-lo amb temps (TSA). Amb el punt 3 fet, n'hi hauria prou de comparar |
| P-O2 | La finestra de 5 minuts de les consultes repetides és en memòria i per node: en reiniciar l'aplicació es torna a registrar la mateixa consulta (s'ha vist en les proves, amb els reinicis de devtools) | Acceptable: és només per reduir volum |
| P-O3 | Les files d'administració per id (esborrar) no porten el tipus d'expedient ni el nom de l'element, només l'id | Si cal, resoldre el tipus i el codi de l'element abans d'esborrar-lo (per servei) |
| P-O4 | No hi ha cap botó per verificar totes les cadenes a demanda: la verificació és la de la tasca programada (cadenes noves i cada 30 dies) i el botó de tornar a verificar només surt a les cadenes amb errors | Afegir "Verificar-les totes" al panell d'integritat |
| P-O5 | La llista de tasques de la pestanya Tasques no es registra com a consulta (sí el formulari d'una tasca) | Decidir si cal |
| P-O6 | El registre de consultes no s'ha provat per a la descàrrega d'un document, el ZIP ni l'API interna | Provar-ho en un entorn amb l'API interna |

## 17. Retroacció dels tipus d'expedient per estats

Fins ara els tipus d'expedient per estats no podien tenir retroacció. En triar "Estats", el formulari del tipus desmarcava "Amb retroacció" i el validador ho rebutjava. Era una herència de Helium 3, on el retrocés es basava en els logs de jBPM i un tipus sense procés no en tenia. L'auditoria sí que hi funcionava. Ara la retroacció també s'hi pot activar.

**Canvis**

| Canvi | On | Motiu |
| --- | --- | --- |
| "Amb retroacció" es pot marcar en els tipus per estats | `expedientTipusForm.jsp`, `ExpedientTipusValidator` (i el missatge `expedient.tipus.validacio.ambRetroaccio`, eliminat) | Permetre-ho |
| El canvi d'estat escriu la fila d'auditoria **abans** de les accions de sortida i d'entrada i del canvi | `ExpedientHelper.estatCanviar` | La fila s'escrivia al final. Si l'estat no tenia accions, l'operació s'obria quan l'estat ja havia canviat i el canvi no quedava capturat. Ara també queda l'intent si una acció falla |
| `estatsPrevis` (pila del botó de tornar a l'estat anterior) es captura i es restaura | `RetrocesHelper.campsExpedient`, `RetrocesExecucioHelper.restaurarCampExpedient` | Sense això, desfer un canvi d'estat tornava l'estat però deixava la pila desquadrada |
| `EXPEDIENT_INICIAR` també en els expedients per estats | `ExpedientHelper.iniciar` | Abans només s'escrivia en els de flux. La primera fila era el canvi a l'estat inicial |
| La previsualització i el detall mostren els noms dels estats anteriors, i l'àmbit de les dades és "Expedient" | `RetrocesExecucioHelper.valorCampExpedient`, `ambit` | Llegibilitat |
| La pestanya Registre també es mostra en els expedients per estats | `expedientPipelles.jsp`, `ExpedientRegistreV3Controller.registre` (no demana l'arbre de processos al motor) | S'amagava: no es podia consultar l'auditoria ni retrocedir des de la interfície |
| Noms d'acció sense "del procés" ni "de la tasca" ("Modificar variable", "Afegir document"...) | Tag `hel:accioAuditoria`, textos `auditoria.accio.estats.*`, CSV del registre, pantalla `/auditoria` i el seu CSV (`BaseController.textAccioAuditoria`, `AuditoriaAccioDto.expedientPerEstats`) | Totes les dades dels expedients per estats són de l'expedient |
| `estatsPrevis` buit es tracta com a null | `RetrocesHelper.campsExpedient` | L'inici d'un expedient mostrava `estatsPrevis` com a canvi sense ser-ho |
| Vistes "Detallat / Per estats / Per usuaris" en lloc de "Detallat / Per tasques / Per usuaris", i sense els botons de vista per processos | `RegistreVista.perEstats`, `accioAuditoria.jsp` | Els expedients per estats no tenen tasques ni processos |

**Com funciona**

- **Modes:**
  - *Desfer* torna l'estat, la pila d'estats anteriors i les dades i documents que hagin canviat les accions d'entrada i de sortida. No torna a executar aquestes accions. Els efectes externs dels seus handlers es desfan com en qualsevol acció, si són retrocedibles.
  - *Refer* funciona igual que en els tipus per flux.
  - *Retrocedir fins aquí* no hi és, perquè no hi ha tasques ni motor. Diversos canvis d'estat es desfan d'un en un, del més recent al més antic. Si no, els posteriors surten com a conflicte.
- **Finalitzar:** arribar a un estat final finalitza l'expedient. L'operació és bloquejant i cal desfinalitzar-lo per retrocedir, com en els tipus per flux.
- **"No retrocedir valor"** es llegeix dels camps i documents del tipus.
- **Accions script:** els tipus per estats encara no les admeten (error en executar-les). Està previst corregir-ho. Quan es faci, cal capturar-ne el `scriptRetroces` com a compensació, igual que en els tipus per flux (vegeu la guia, cas 5.18).

**Proves:**

- Proves automàtiques noves: `RetrocesHelperTest.unCanviDEstatCapturaLEstatILaPilaDEstatsAnteriors` (captura) i `RetrocesExecucioHelperTest.unCanviDEstatEsDesfaAmbLaPilaDEstatsAnteriors` (previsualització i restauració). Les 137 de `helium-service` passen.
- **Proves funcionals (10/12/2026, `REG_ESTAT` a l'entorn local):**

  | Prova | Resultat |
  | --- | --- |
  | Marcar "Amb retroacció" al formulari del tipus per estats | Es desa sense error (`amb_retroaccio = 1`) |
  | Canviar a un estat amb una acció d'entrada script | Falla (limitació existent: script no admès) i l'intent queda a l'auditoria amb `resultat = ERROR`, el nom de l'estat i el missatge; l'expedient no canvia |
  | Canviar d'estat (sense l'acció script; queda l'acció handler que canvia el títol) | Una operació amb canvis "titol, estat, estatsPrevis" i l'acció com a fila filla; fila de retrocés `DISPONIBLE` |
  | Pestanya Registre | No es mostrava en els expedients per estats: corregit. Mostra l'operació i l'intent fallit |
  | Desfer | La previsualització mostra els noms dels estats i l'àmbit "Expedient". Torna el títol, l'estat i la pila; el botó "Retrocedir a l'estat" desapareix |
  | Refer | Torna a l'estat, el títol i la pila d'abans del retrocés |
  | Botó "Retrocedir a l'estat" (sense accions) | Operació capturada amb "estat, estatsPrevis" |

  | Iniciar un expedient nou (202) | Operació "Iniciar expedient" amb el canvi a l'estat inicial com a acció inclosa i "estat" a la columna de canvis |
  | Crear una variable a l'expedient nou | "Crear variable" amb la variable a la columna de canvis; el detall mostra l'àmbit "Expedient" i els valors |

  Per a la prova es va treure temporalment l'acció script de l'estat "REG- En revisio (mod)". Després s'hi ha tornat a posar.

  Les tres files del 01/12 de l'expedient 2 (canvi a l'estat inicial i dues modificacions de variables) no mostren canvis. Es van escriure abans que l'aplicació local tingués l'auditoria nova: no tenen origen, categoria ni resum de canvis, i no es poden reconstruir.

## 18. Plafó gràfic de passes

Les pestanyes Registre i Estats tenen una columna a la dreta, "Passes", que dibuixa el camí de l'expedient alineat amb les files: tasques o estats, inici, retrocessos i finalització, units per una línia (la passa més recent a dalt). La passa actual es remarca i les retrocedides surten amb línia discontínua i ratllades. En passar per sobre d'una icona de retrocés, el plafó mostra com quedaria: les passes que desapareixerien, amb transparència, la passa on tornaria l'expedient, en verd, i les que reapareixerien (refer), en blau.

| Canvi | On |
| --- | --- |
| Model de passa per fila | `RegistreVista.Passa`, `Fila.getPassa()`, `Tasca.obertura` (helium-back) |
| Retrocés que ha desfet cada operació, per a la previsualització | `AuditoriaAccioDto.retrocesAccioId`, `RetrocesExecucioHelper.toDto` |
| La pestanya Estats mostra una fila per estada (no totes les files de canvi d'estat, fallides i desfetes incloses) | `ExpedientRegistreServiceImpl.registreFindExpedientCanvisEstat` (amb `operacions`, compartit amb `registreFindOperacions`), `ExpedientRegistreV3Controller.estat`, `expedientEstat.jsp` |
| Cel·la del plafó i dades per a la previsualització | `tags/helium/registrePassa.tag` (nou), `registreOperacio.tag`, `accioAuditoria.jsp` |
| Estils i previsualització | `css/registrePasses.css`, `js/helium.registrePasses.js` (nous) |

A la pestanya Registre només es mostra amb una sola taula (vista "Registre únic" o expedients per estats) i no a la vista per usuaris. Detall de funcionament: secció 5.19 de la guia de desenvolupadors.

**Flux de l'expedient.** Botó "Flux" a la pestanya Registre (expedients per flux): modal amb el diagrama de cada instància de procés (principal i subprocessos, una pestanya per instància), el recorregut del motor en blau, els nodes en curs en verd i un comptador als nodes repetits, i un plafó a la dreta amb els passos per ordre que es poden reproduir (reproduir/pausa, pas a pas, velocitat; clic a un pas). Dades de l'historial de Flowable (`WorkflowEngineApi.getRecorregut`, `ExpedientRegistreService.registreFlux`); visor bpmn-js copiat pel build del dissenyador (`/designer/visor-bpmn`). Detall: secció 5.20 de la guia. Provat a l'aplicació (10/12/2026) amb els expedients 152 (procés principal i subprocés en curs: la reproducció canvia de pestanya quan el pas és del subprocés) i 252 (recorregut fins a "Tasca final", en curs).

**Tasca inicial.** Quan la definició de procés té tasca inicial, l'operació d'iniciar l'expedient la completa. Ara hi queda com a acció inclosa (`TASCA_COMPLETAR`, `ExpedientHelper.iniciar`, `WorkflowEngineApi.completeTask` retorna l'id de la tasca), i el registre mostra la tasca: a "Per tasques", una fila de la tasca inicial completada amb l'operació d'iniciar; a la vista detallada, "Tasca inicial: nom" sota "Iniciar expedient"; al plafó, el nom al node d'inici. Només per als expedients iniciats a partir d'ara.

Provat a l'aplicació (10/12/2026): expedient 252 nou de `test_bpmn` (definició `test` v1, tasca inicial `inici`). Queden la fila `EXPEDIENT_INICIAR` i, penjant-ne, `TASCA_COMPLETAR` amb la descripció "inici". A la vista detallada surt "Iniciar expedient · Tasca inicial: inici", amb el node d'inici "inici" al plafó; a "Per tasques", "Tasca: inici", completada, que desplega l'operació d'iniciar.

**Ordre per data.** Les pestanyes Registre i Estats (resum i detall) mostren les files de la més antiga a la més recent per defecte, i la capçalera Data permet girar-ho (paràmetre `ordre`, `RegistreVista.ordenar`/`ordenarFiles`). A la pestanya Registre l'ordre es manté en canviar de vista, d'agrupació o de filtre.

**Proves:** `RegistreVistaTest` (passes de les estades i de la vista detallada). Provat a l'aplicació (10/12/2026, expedient 2 de `REG_ESTAT` i 152, per flux):

| Prova | Resultat |
| --- | --- |
| Pestanya Registre, vista detallada | Nodes d'inici, estats, retrocessos i operacions; l'intent fallit, punt vermell |
| Icona de desfer del darrer canvi d'estat | El canvi s'aclareix i es remarca en verd l'estat anterior ("REG- En revisio (mod)") com a destí |
| Icona de refer (desfer un refer) | El refer s'aclareix; el desfer que havia desfet reapareix; el canvi d'estat que tornaria a quedar desfet s'aclareix |
| Pestanya Estats | Una fila per estada; l'actual en negreta; la del canvi desfet, ratllada |
| Expedient per flux (152), "Registre únic" → "Per tasques", icona "Retrocedir fins aquí" de la tasca Inici | Totes les operacions posteriors s'aclareixen i la tasca Inici es remarca en verd com a destí |
| Estada amb un intent de canvi d'estat fallit | El node de l'estada no surt en vermell (només la fila de l'operació fallida) |
| Ordre per defecte i clic a la capçalera Data (Registre detallat i per estats; Estats, resum i detall) | Per defecte de la més antiga a la més recent; el clic ho gira i l'ordre es manté en canviar de vista. La previsualització dona el mateix resultat en tots dos ordres |

## 19. Activació de l'auditoria per tipus d'expedient

El tipus d'expedient té, a més de "Amb retroacció", la marca **"Amb auditoria"** (`ExpedientTipus.ambAuditoria`, columna `HEL_EXPEDIENT_TIPUS.AMB_AUDITORIA`, `NUMBER(1) DEFAULT 1 NOT NULL`, script `4.0.1/06_retroces_auditoria.sql`). Per defecte, activada: els tipus existents i les importacions anteriors (sense el camp a l'exportació, `Boolean` nul) continuen auditant.

| Peça | Canvi |
| --- | --- |
| `RetrocesConfig.isAuditoriaActiva(tipus)` | `true` si no hi ha tipus (files d'administració) o si el tipus la té marcada |
| `RetrocesConfig.isActiu` | També exigeix `ambAuditoria`: la informació de retrocés penja de la fila de l'operació |
| `RetrocesConfig.isAuditoriaConsultes` | Sense auditoria no es registren consultes |
| `RetrocesHelper.operacio` / `desarAccio` | Sense auditoria no s'obre cap operació i `desarAccio` retorna la fila sense desar-la (els que la criden hi poden continuar escrivint sense efecte) |
| `ExpedientTipusServiceImpl` (crear, modificar, importar) | `ambRetroaccio` només es desa si també hi ha auditoria |
| `ExpedientTipusValidator` | Retroacció sense auditoria: error a `ambRetroaccio` (`expedient.tipus.validacio.ambRetroaccio.auditoria`) |
| `ExpedientTipusService.retrocesParametresUpdate(id, ambRetroaccio, ambAuditoria, valors)` | La pipella "Retrocés i auditoria" desa les dues marques amb els paràmetres; retroacció sense auditoria torna l'error `ambRetroaccio → auditoria` |

**Interfície.**

- Al formulari del tipus, les dues marques són caselles normals (amb icona d'informació).
- A la pipella "Retrocés i auditoria", cada apartat en té un interruptor (estil iOS, classe `.hel-interruptor` d'`estils-v3.css`) a la dreta de la capçalera, sense text i amb tooltip d'ajuda. La pipella es carrega per ajax, així que n'inicialitza ella mateixa el tooltip.
- Són els mateixos camps: es desen amb el botó Guardar de la pipella o del formulari.
- Amb l'interruptor apagat, els paràmetres de l'apartat queden desactivats i no s'envien, de manera que conserven el valor.
- Apagar l'auditoria apaga i bloqueja la retroacció.
- La pàgina d'informació del tipus també mostra "Amb auditoria".

L'auditoria de les accions d'administració (`ADMIN_*`, sense expedient) no depèn d'aquesta marca.

Proves:

- `RetrocesHelperTest.senseAuditoriaNoSEscriuCapFilaNiInformacioDeRetroces`
- `RetrocesConfigTest.senseAuditoriaNoHiHaRetrocesNiRegistreDeConsultes`

## 20. Moviments N→M del motor

Fins ara el retrocés temporal (i refer) es bloquejava quan N > 1 fluxos s'havien de moure a M > 1 activitats. Per exemple, dues branques paral·leles que han avançat una passa cadascuna i tornen a la passa anterior. Ara `EstatMotorFlowable.aparellar` descompon el moviment en grups 1→1, 1→k i k→1, i els aplica en un sol `ChangeActivityStateBuilder` per instància.

**Aparellament.** Cada flux s'aparella amb l'activitat de destí amb què té una relació més forta:

1. la mateixa execució que a la foto;
2. l'historial d'activitats del motor (`ACT_HI_ACTINST`): l'execució del flux ha passat per l'activitat de destí;
3. el mateix àmbit i el graf;
4. el mateix àmbit;
5. qualsevol.

Si N ≠ M, els que sobren s'afegeixen al grup amb més relació.

**Per què importa.** Dins un mateix àmbit, qualsevol aparellament dona el mateix estat final. Entre àmbits no: un aparellament creuat faria que Flowable tanqués i tornés a obrir un subprocés incrustat.

**Canvis:**

- `EstatMotorDto.Instancia.execucions`: execució de cada activitat de la foto, en el mateix ordre que `activitats`. És compatible amb les fotos anteriors (JSON; llista buida): s'aparellen per l'historial i el graf.
- `EstatMotorFlowable`: `calcularMoviment` → grups (`Grup`), `aparellar`, `activitatsExecutades`, `ambit` i `abast`.

**Proves** (`HeliumRetrocesMotorFlowableTest`):

- `duesBranquesQueHanAvancatTornenCadaUnaASaPassa`: 2→2 amb un flux que espera al join, i el join compta bé les arribades.
- `tresFluxosTornenADuesActivitatsIRefer`: 3→2 amb bifurcació niada i 2→3, com en refer.
- `unaFotoSenseExecucionsTambeSAparella`.
- `cadaFluxTornaDinsElSeuAmbitSenseTancarElSubprocesIncrustat`: comprova que l'execució del subprocés incrustat es manté. Amb l'aparellament invers, la prova falla.

Continuen bloquejats els moviments sense origen o sense destí (crear o eliminar fluxos). La multiinstància, a la secció 21.

## 21. Multiinstància al motor

Abans, el retrocés temporal es bloquejava quan s'havia d'entrar o sortir d'una activitat multiinstància. A més, desfer una instància dins la mateixa activitat no feia res al motor: el flux no es movia i la tasca no es tornava a crear, encara que les dades es restauraven. Per exemple, desfer la revisió de "biel" quan "anna" i "cesc" encara revisaven.

**Com és a Flowable.** Una execució arrel amb una filla per instància, amb les variables locals `loopCounter` i element (p. ex. `revisor`).

- **Paral·leles:** les instàncies acabades queden com a filles inactives fins que acaba l'activitat. `nrOfCompletedInstances` i `nrOfActiveInstances` es calculen a partir de les filles.
- **Seqüencials:** una sola filla, i els comptadors són variables de l'arrel.

**Solució** (`MultiInstanciaFlowable`, helium-flowable):

- **Foto** (`EstatMotorDto.versio` = 3; 2 = només les de tasques): la multiinstància compta com un sol flux (l'arrel), i `Instancia.multiinstancies` en desa l'estat:
  - nombre d'instàncies i acabades (seqüencials);
  - per instància: índex, activa o acabada, execució i element (si és un text, un número o un booleà);
  - subprocés incrustat: les activitats on esperen els fluxos de dins cada instància en curs (`InstanciaMultiinstancia.fluxos`);
  - activitat de crida: la instància de procés del subprocés de cada instància (`subprocesId`); els subprocessos tenen la seva pròpia entrada a la foto, com qualsevol activitat de crida;
  - les tasques desen l'índex de la instància a què pertanyen, també si són dins un subprocés multiinstància (`Tasca.index`).
- **Moviment:** com amb qualsevol activitat (N→M inclòs). Si s'hi ha d'entrar, l'agenda de Helium només en crea l'execució arrel i els events de frontera (`HeliumFlowableEngineAgenda.crearNomesArrelMultiinstancia`, dins la mateixa comanda que el canvi d'estat): les instàncies les crea l'ajust, sense avaluar la col·lecció ni executar res.
- **Ajust:** una comanda de Flowable que s'executa sempre, també quan no s'ha mogut cap flux.
  - **Paral·leles:**
    - elimina les instàncies que no eren a la foto;
    - marca com a acabades, sense executar-ne la sortida, les que ho estaven: esborra la tasca (amb events, perquè Helium hi vegi la cancel·lació) i deixa la filla inactiva;
    - crea com a filles inactives les acabades que no hi són;
    - torna a iniciar les que estaven en curs amb el seu índex i el seu element (`planContinueMultiInstanceOperation`), sense tornar a avaluar la col·lecció. Les expressions de la tasca (p. ex. `assignee="${revisor}"`) donen el mateix resultat.
  - **Seqüencials:** si la instància en curs o els comptadors són diferents, se'n crea una de nova amb l'índex i l'element de la foto, i es restauren `nrOfInstances`, `nrOfCompletedInstances` i `nrOfActiveInstances`.
  - **Subprocessos incrustats:** cada instància és l'àmbit (execució *scope*) d'on penja el seu recorregut. Una instància en curs que es conserva però amb el recorregut canviat, o una que s'ha de tornar a crear, es refà directament a les activitats de la foto: es creen l'àmbit (amb els objectes de dades i els subprocessos d'event), els àmbits dels subprocessos incrustats niats (amb els seus events de frontera) i una execució per activitat, que s'executa des del principi (crea la tasca, els timers...). Les activitats anteriors (p. ex. un handler a l'inici del subprocés) no es tornen a executar. Marcar-ne una com a acabada n'elimina el recorregut intern.
  - **Activitats de crida:** cada subprocés es restaura com a instància pròpia (és una entrada més de la foto). Una instància en curs es conserva si el seu subprocés encara és en curs; marcar-ne una com a acabada n'elimina el subprocés; les que sobren s'eliminen amb el subprocés.
- **Tasques:** s'enllacen pel `taskDefinitionKey` i l'índex de la instància. Així la tasca de "biel" de la foto s'enllaça amb la nova tasca de "biel", i les dades del formulari hi passen.
- **Previsualització:** la descripció del motor indica l'estat de la multiinstància, p. ex. `revisar (multiinstància: 1 de 3 acabades)`.

**Limitacions (bloquejades a la previsualització):**

- **Activitats de crida:** una instància en curs a la foto el subprocés de la qual ja ha acabat (o s'ha eliminat) es torna a crear i el subprocés es reactiva amb el mateix identificador (secció 22). Igualment en entrar-hi des de fora.
- **Recorregut intern d'un subprocés incrustat** que s'hagi de refer: no s'admet que una activitat de la foto sigui una activitat de crida (en tornaria a iniciar el subprocés), una multiinstància niada o dins un subprocés d'event o un subprocés multiinstància niat.
- **Fotos de `versio` 2** amb una multiinstància de subprocés: no tenen el recorregut de les instàncies.
- **Elements que no són valors simples** (llistes, mapes, objectes): no es desen. No es pot tornar a iniciar una instància en curs que ja no hi és.
- **Fotos anteriors** (sense `versio`) amb una activitat multiinstància: no en tenen l'estat de les instàncies.
- **Si s'entra a la multiinstància i la col·lecció és buida**, Flowable no la crea, i el retrocés falla sencer (és una transacció). Les dades es restauren abans de moure el motor, i per tant la col·lecció s'avalua amb els valors de l'operació.

**Proves** (`HeliumRetrocesMultiinstanciaFlowableTest`, H2):

- paral·lela: desfer una revisió dins la mateixa activitat (amb l'enllaç de la tasca), tornar-hi des de després, refer (marcar acabada sense executar) i sortir cap a la tasca anterior;
- seqüencial: tornar a la instància anterior i tornar-hi des de després;
- element no simple;
- foto anterior;
- subprocés incrustat paral·lel: desfer un pas dins una instància (sense tornar a executar el pas automàtic de l'inici ni tocar les altres instàncies), tornar-hi des de després, refer (marcar acabada) i sortir cap a la tasca anterior;
- subprocés incrustat seqüencial: tornar-hi des de després;
- activitat de crida: desfer un pas dins un subprocés, reactivar el subprocés acabat d'una instància i sortir cap a la tasca anterior (els subprocessos s'eliminen).

## 22. Reactivació de subprocessos acabats

Abans, el retrocés es bloquejava si un subprocés (activitat de crida) de la foto havia arribat al seu event de fi: Flowable n'esborra les dades d'execució (`ACT_RU_*`) i no té cap API per reobrir una instància. Ara es reactiva.

**Idea:** es torna a crear la instància del subprocés amb el **mateix `processInstanceId`**. Flowable només en genera un si l'entitat no en porta cap en inserir-la. Així no cal canviar res a Helium: les dades (`ExpedientDades`), els documents, les tasques, les fotos del motor i el registre del subprocés hi continuen lligats.

**Com** (`ReactivacioProcessosFlowable`, helium-flowable):

- **Quan:** el flux del procés pare torna a l'activitat de crida (moviment del retrocés), una instància d'una multiinstància d'activitat de crida s'ha de tornar a crear (`MultiInstanciaFlowable`), o el subprocés que es reactiva esperava en una altra activitat de crida (subprocessos niats, recursivament).
- **Entrada a l'activitat de crida sense iniciar-ne un subprocés nou:** dins la comanda del canvi d'estat, `HeliumFlowableEngineAgenda.substituirEntradaCrida` fa que, quan el flux hi entra, l'agenda no executi l'activitat (que crearia un subprocés nou amb un altre id i n'executaria l'inici) i en lloc d'això reactivi el de la foto.
- **Si ara hi ha un altre subprocés a l'activitat** (p. ex. s'hi ha tornat a entrar després), aquell flux no compta com a ja situat: es mou a la mateixa activitat, cosa que elimina el subprocés nou, i s'hi reactiva el de la foto.
- **La instància:** mateixa definició, execució pare (`superExecution`), arrel, dades d'inici i clau de negoci (de l'historial). Es tornen a crear els subprocessos d'event.
- **Historial:** la instància històrica es torna a obrir (sense data de fi, durada ni motiu) en lloc d'inserir-ne una altra, que tindria la mateixa clau. L'activitat de crida del pare hi queda enllaçada (`calledProcessInstanceId`).
- **Dades:** es llegeixen sempre de Helium. Les files d'`ExpedientDades` del subprocés no s'esborren quan acaba i, com que es reactiva amb el mateix id, hi tornen a ser seves; el retrocés temporal ja les ha deixat com eren al punt de retorn (els deltes porten la instància on es van escriure, i es restauren abans de moure el motor). No es tornen a copiar les entrades (la crida no s'executa) ni les sortides (el subprocés no torna a acabar).
- **Variables del motor:** només es recupera de l'historial l'iniciador (`initiator` dels events d'inici), que no canvia. Cap altra: tindria el valor del final i, com que el motor resol les variables abans que les dades de Helium, les amagaria en les expressions. Se n'esborra l'entrada històrica perquè en tornar-la a crear se'n crea una de nova (amb un altre id).
- **Fluxos:** directament a les activitats de la foto, amb els àmbits dels subprocessos incrustats que les contenen (`ExecucionsFlowable.crearFluxos`, compartit amb la multiinstància). Cada activitat s'executa des del principi (crea la tasca, els timers...), però no les anteriors: no es torna a executar l'inici del subprocés (handlers, entrades). De les multiinstàncies només se'n crea l'arrel, i `MultiInstanciaFlowable` en restaura les instàncies després.
- **Tasques:** són noves (id nou) i s'enllacen amb les de la foto (`restaurarTasques`), de manera que Helium hi copia les dades i els documents.
- **Previsualització:** el subprocés surt com a `Subprocés (crida, finalitzat: es reactiva): …`.
- Quan el subprocés reactivat torni a acabar, el pare continua com sempre (i les sortides es tornen a copiar).

**Comprovació** (`comprovar`, abans de tocar res): el procés pare ha de ser en curs o reactivable (la foto va de pares a fills); el subprocés s'ha d'haver iniciat des d'una activitat de crida; la definició ha d'existir; cap activitat de la foto pot ser dins un subprocés d'event; i, si espera en una altra activitat de crida, el subprocés d'aquesta ha de ser a la foto.

**Límits:**

- El **procés principal** també es reactiva (secció 23).
- Les variables del motor no es recuperen (excepte l'iniciador): un disseny que guardi informació en variables del motor (p. ex. `flowable:class` que fa `setVariable`) la perd en reactivar. Les dades s'han de desar a Helium (`HeliumApi.setVariable`).
- Les activitats on es reactiven els fluxos es tornen a executar des del principi, com en qualsevol moviment del retrocés.

**Proves** (`HeliumReactivacioProcessosFlowableTest`, H2): reactivar amb el mateix id (tasca, variables, historial obert, sense tornar a executar l'inici, sense variables històriques duplicades i dues vegades seguides), tornar a una activitat de crida amb un subprocés nou, subprocessos niats en dos nivells, instàncies d'una activitat de crida multiinstància (una d'acabada, i totes després de sortir-ne) i el procés principal acabat (bloquejat). També `HeliumRetrocesMotorFlowableTest.esPotTornarAUnSubprocesFinalitzat` i `HeliumRetrocesMultiinstanciaFlowableTest.cridaUnaInstanciaAmbElSubprocesAcabatEsReactiva`.

## 23. Reactivació del procés principal

Quan el procés principal arriba al seu event de fi, Helium finalitza l'expedient (`verificarFinalitzacioExpedient`): posa la data de fi, cancel·la els terminis actius i, si l'expedient té l'Arxiu actiu, el tanca a l'Arxiu (o l'hi esborra si no té documents). Abans, l'operació quedava bloquejant i la previsualització demanava desfinalitzar-lo, però desfinalitzar no reactiva un procés acabat. Ara «Retrocedir fins aquí» el reactiva, **sempre que l'expedient no estigui tancat a l'Arxiu**.

**Motor** (`ReactivacioProcessosFlowable`, abans `ReactivacioSubprocessosFlowable`): el mateix mecanisme que els subprocessos (secció 22), sense execució pare. La instància es torna a crear amb el mateix id (`Expedient.processInstanceId`), amb l'arrel a ella mateixa, la clau de negoci, l'usuari i la data d'inici de l'historial; es reobre l'historial i només es recupera l'iniciador de les variables del motor (les dades, de Helium, ja són les del punt de retorn). `EstatMotorFlowable.restaurar` la reactiva abans del bucle (directament a les activitats de la foto; si hi esperava cap activitat de crida, també en reactiva el subprocés). `comprovar` exigeix que l'historial consti acabat per l'event de fi (sense motiu d'esborrat): un procés esborrat no es reactiva.

**Helium** (`RetrocesExecucioHelper.comprovarFinalitzacio`), si l'expedient té data de fi:

- procés principal no acabat (finalització manual: les instàncies estan suspeses) o tipus per estats → «cal desfinalitzar-lo», com abans;
- mode selectiu → error: només el retrocés temporal mou el motor;
- tancat a l'Arxiu (`ExpedientHelper.estatArxiuNoObert`: qualsevol estat que no sigui obert, com `potDesfinalitzar`) → error amb l'estat; si no es pot consultar, també error;
- si no, avís («el retrocés el reactivarà i desfarà la finalització de l'expedient») i, després de restaurar el motor, `dataFi` = null. La previsualització mostra `Procés de l'expedient (finalitzat: es reactiva): …`.

**Captura** (`RetrocesHelper.tancar`): el canvi de `dataFi` ja no fa bloquejant l'operació quan el procés principal ha arribat al seu event de fi (`finalitzacioReversible`), ni quan el retrocés temporal la desfà. La finalització i la desfinalització manuals continuen sent bloquejants. Les operacions desades abans d'aquest canvi continuen marcades com a bloquejants (només un administrador, forçant-ho).

**Refer** el retrocés que va reactivar el procés no es pot: la seva foto del motor és nul·la (el procés havia acabat) i el motor no el pot tornar a finalitzar sense tramitar-lo. La previsualització ho explica.

**Límits:** els terminis que la finalització va cancel·lar no es reprenen; si l'expedient no tenia documents i se'n va esborrar l'expedient de l'Arxiu (`arxiuUuid` a null), continua sense.

**Proves:** `HeliumReactivacioProcessosFlowableTest` (procés principal acabat amb el subprocés on esperava, a una tasca, i esborrat: bloquejat), `HeliumRetrocesMotorFlowableTest.esPotReactivarUnProcesFinalitzat`, `RetrocesExecucioHelperTest` (reactivar i desfer la finalització, tancat a l'Arxiu, finalització manual, no es pot refer) i `RetrocesHelperTest.laFinalitzacioPerLEventDeFiDelProcesNoEsBloquejant`.

## 24. Mesura del sobrecost i de l'espai (D2)

Feta el 14/12/2026 a l'entorn local (aplicació `-Pide`, Oracle en contenidor, un sol usuari), perquè no hi ha cap altre entorn amb la retroacció i l'auditoria. Els temps absoluts no són representatius de producció; les diferències entre configuracions i l'espai per fila, sí.

**Càrrega.** Tipus `REG_FLOW` (flux: tasca de formulari, subprocés incrustat amb una tasca, tasca final). Per expedient: crear-lo, crear 3 variables, completar la tasca 1, modificar les 3 variables, completar les tasques 2 i 3. Són 10 operacions. Peticions HTTP reals des del navegador, sense seguir la redirecció. Rondes alternades de 10 expedients, dues per configuració, després d'una ronda d'escalfament.

**Temps de resposta** (mediana / p95, ms):

| Operació | Retroacció + auditoria | Només auditoria | Cap | Retroacció + auditoria, punts 3 i 4 |
| --- | --- | --- | --- | --- |
| Crear expedient | 2016 / 2089 | 2006 / 2079 | 2001 / 2097 | 2034 / 2224 |
| Crear variable | 64 / 102 | 60 / 97 | 57 / 97 | 65 / 129 |
| Modificar variable | 76 / 137 | 66 / 126 | 63 / 117 | 75 / 147 |
| Completar tasca 1 | 1753 / 1875 | 1701 / 1862 | 1740 / 1896 | 1786 / 1920 |
| Completar tasca 2 | 1724 / 1821 | 1730 / 1850 | 1764 / 1958 | 1737 / 1917 |
| Completar tasca 3 (fi) | 169 / 331 | 251 / 316 | 199 / 372 | 204 / 306 |

- **Sobrecost:** de 7 a 13 ms per operació petita (variables) amb retroacció i auditoria. A crear i completar tasques no es distingeix del soroll.
- **Captura** (temporitzador `RetrocesHelper.captura`, tancament de l'operació): mitjana 0,7–1,1 ms, p95 2,3–3 ms, màxim 18 ms.
- **Els ~2 s fixos de crear i completar no són de l'auditoria** (són iguals amb tot desactivat): `FlowableTaskEventListener` → `MotorHeliumServiceImpl.tascaEstatModificat` → `ComandaHelper.upsertTasca` fa crides HTTP síncrones a Comanda (`getTasca`, `updateTasca`) dins la transacció del motor, a cada tasca creada o completada. És el coll d'ampolla real d'aquestes operacions i manté la transacció (i els bloquejos) oberta mentre dura.

**Espai per expedient** (mateixa càrrega, 10 operacions):

| On | Files | Bytes |
| --- | --- | --- |
| Auditoria (`HEL_AUDITORIA_ACCIO`) | 10 | ~3.100 (314 per fila, segell inclòs) |
| Retrocés (`HEL_RETROCES_OPERACIO`) | 9 | ~2.300 (38 de fila + 217 de BLOB, que es desa dins la fila) |
| Historial de Flowable (`ACT_HI_*`) | 20 | ~7.600 (5.600 d'`ACT_HI_ACTINST`) |
| Dades de l'expedient (`HEL_EXPEDIENT_DADES`) | 1 | ~160 |

Més els índexs. L'auditoria i el retrocés junts ocupen menys que l'historial del motor, que no es purga mai. El BLOB fa de 135 a 354 bytes (histograma `RetrocesHelper.bytes`); les fotos del motor (completar tasques) són les més grans.

**Migració de files.** El segell (uns 145 bytes) s'escriu al cap d'un minut sobre una fila inserida amb uns 170 bytes. Amb el `PCTFREE` per defecte (10), `ANALYZE ... COMPUTE STATISTICS` va donar `CHAIN_CNT` = 400 de 1.021 files: el **100% de les files noves** s'havien migrat (cada lectura d'una fila migrada fa dues lectures de bloc). Amb `PCTFREE 40`, el 13% (27 de 200); amb `PCTFREE 50`, cap (0 de 200). El mínim teòric és 145 / (170 + 145) = 46%.

**Canvis fets arran de la mesura** (script `07_auditoria_espai.sql`):

- `PCTFREE 50` a `HEL_AUDITORIA_ACCIO`. Només afecta els blocs nous; per als existents, `ALTER TABLE ... MOVE` i reconstruir els índexs en una finestra de manteniment.
- Índex funcional `HEL_AUDACC_PENDENT_I` (`CASE WHEN SEGELL_ORDRE IS NULL THEN ID END`), que només conté les files pendents de segellar, en lloc de `HEL_AUDACC_SEGELL_I (SEGELL_ORDRE, ID)`, que tenia una entrada per fila. El pla de `findPendentsSegellar` el fa servir (`INDEX FULL SCAN` d'un índex gairebé buit).
- Fora `HEL_AUDACC_EXPID_I`, redundant amb `HEL_AUDACC_EXP_DATA_I (EXPEDIENT_ID, DATA)`.
- `DOCUMENT_MAX_BYTES` passa de 5 MB a 1 MB i també limita l'esborrat lògic: un document a la BD més gran s'esborra físicament (no restaurable) en lloc de quedar retingut fins a la purga.

## 25. Contingut al sistema de fitxers

Punt 2 de la proposta d'espai: treure de la base de dades el que fa créixer la retroacció i l'auditoria i, opcionalment, tots els documents.

- **Propietats:**
  - `es.caib.helium.fitxers.arrel`: carpeta arrel (es crea si no existeix; amb diversos nodes, ha de ser compartida). Sense valor, tot continua a la base de dades.
  - `es.caib.helium.fitxers.abast`: `RETROCES_AUDITORIA` (per defecte) desa a fitxer només les dades de retrocés de cada operació i l'auditoria arxivada; els documents dels expedients continuen a la base de dades com fins ara. `TOTS` hi desa també els documents.
- **Estructura**, pensada perquè una persona la pugui recórrer:
  - `<arrel>/retroces/<codi tipus>/<número expedient>/<data>_<8 caràcters>.gz`: dades de retrocés (`HEL_RETROCES_OPERACIO`);
  - `<arrel>/auditoria/<codi tipus>/<número expedient>/...`: auditoria arxivada;
  - `<arrel>/documents/<codi tipus>/<número expedient>/<nom original>_<8 caràcters>.<ext>`: documents (només amb `TOTS`);
  - `id-<id>` si l'expedient no té número (una `/` del número passa a `-`); `<carpeta>/_altres/<any>/<mes>/` si no se'n troba l'expedient. Noms netejats a `[A-Za-z0-9._-]`. La carpeta la calcula `CarpetaFitxersHelper`. Canviar el número de l'expedient no mou els fitxers ja desats.
- **Base de dades:** columna `FITXER` a `HEL_DOCUMENT_STORE` i `HEL_RETROCES_OPERACIO` amb la ruta relativa (l'arrel es pot moure); la columna de contingut queda buida (`HEL_RETROCES_OPERACIO.DADES` passa a admetre nuls). Script `08_document_fitxers.sql`.
- **Transparent per al codi:** les entitats llegeixen el fitxer o la BD (`DocumentStore.getArxiuContingut()`, `RetrocesOperacio.getDades()`).
- **Transaccions:** els fitxers no es modifiquen mai. Un contingut nou és un fitxer nou, que s'esborra si la transacció es desfà; el substituït, o el d'un registre esborrat (també amb els esborrats massius de la purga i en esborrar l'expedient), s'esborra quan es confirma. Una fallada entre la confirmació i l'esborrat només deixa un fitxer orfe.
- **Files existents:** continuen a la base de dades i s'hi llegeixen. No hi ha migració: decidit que no cal, perquè el desplegament parteix sense documents ni operacions de retrocés.
- **No inclou** les plantilles (`HEL_DOCUMENT`). Amb `RETROCES_AUDITORIA`, els documents esborrats lògicament (retrocés) continuen a la BD, com tots els documents.
- **Provat en local:** amb `TOTS`, pujar, descarregar, esborrar amb retrocés i purgar (fitxer esborrat); amb `RETROCES_AUDITORIA`, el document va a la BD i les dades de retrocés a fitxer, i un retrocés selectiu les llegeix del fitxer i desa el seu en un altre fitxer.

## 26. Purga de l'historial del motor (punt 6)

- **Paràmetre** `HISTORIC_PURGA_DIES` (pestanya Retrocés, secció "Historial del motor", també per tipus): dies després de finalitzar l'expedient. Per defecte 15; -1 = no es purga.
- **Quan:** dins la purga programada (i la manual global de `/retroces`), després de l'arxivat de l'auditoria, per lots i amb la mateixa durada màxima. Només expedients **sense cap operació de retrocés** pendent: així no es perd cap retrocés temporal possible (amb els valors per defecte, la informació de retrocés d'un expedient finalitzat també es purga als 15 dies).
- **Què s'esborra:** `ACT_HI_ACTINST` (el 74% de l'historial a la mesura de la secció 24), `ACT_HI_VARINST`, `ACT_HI_DETAIL` (i els seus `ACT_GE_BYTEARRAY`) i `ACT_HI_TSK_LOG`, del procés principal i dels subprocessos de crida, només si tots han acabat.
- **Què es conserva:** `ACT_HI_PROCINST` (Helium hi troba la definició de procés d'un expedient finalitzat per mostrar-ne les dades), `ACT_HI_TASKINST` i `ACT_HI_IDENTITYLINK` (pestanya de tasques acabades).
- **Efecte visible:** la pantalla Flux mostra el diagrama amb un avís i sense recorregut. La resta de pestanyes de l'expedient (dades, tasques, registre) es veuen igual.
- **Marca:** `HEL_EXPEDIENT.HISTORIC_PURGAT` (script `09_historic_motor.sql`); desfinalitzar l'expedient la treu. Un expedient finalitzat amb el procés suspès (no acabat) es marca sense tocar-ne l'historial.
- **Provat en local:** 42 expedients purgats (560 files d'`ACT_HI_ACTINST` dels de prova), els que tenien retrocés intactes; fitxa, dades, tasques i registre correctes i avís a Flux.
- **Error corregit:** la purga programada fallava en arribar a l'arxivat de l'auditoria (`AuditoriaArxiuHelper.executar` no era públic i es cridava pel proxy `@Lazy`, amb els camps a null).

## 27. Partició (opcional) i perfils de configuració (punt 5)

- **Partició:** `scripts/versions/4.0.1/opcional_particio_auditoria.sql` converteix en línia `HEL_AUDITORIA_ACCIO` i `HEL_RETROCES_OPERACIO` en taules particionades per mes (`INTERVAL`). Requereix l'opció Oracle Partitioning (Exadata és Enterprise Edition, però l'opció es llicencia a part: cal confirmar-ho) i Oracle 12.2+. Provat sobre una còpia a l'Oracle 23ai local. L'aplicació no en depèn: la purga continua esborrant per expedient; la partició evita la fragmentació i permet al DBA eliminar particions antigues (amb compte amb els segells, vegeu l'script).
- **Perfils** (`RetrocesPerfilEnumDto`, tag `retrocesPerfils.tag`): botons a les pestanyes Retrocés i Auditoria de la pantalla de paràmetres i a la pipella "Retrocés i auditoria" del tipus d'expedient (aquí només omplen els paràmetres que es poden sobreescriure per tipus, i no toquen els interruptors). Omplen el formulari; cal desar. No toquen l'activació, la programació de la purga ni la retenció final de l'auditoria (decisió legal).

| Paràmetre | Mínim | Equilibrat (recomanat) | Complet |
| --- | --- | --- | --- |
| Mida màxima d'un valor | 64 KB | 256 KB | 1 MB |
| Mida màxima d'un document | 256 KB | 1 MB | 5 MB |
| Retrocés: conservar (dies) | 30 | 90 | 365 |
| Retrocés: després de finalitzar (dies) | 0 | 15 | 90 |
| Retrocés: màxim d'operacions per expedient | 50 | 200 | 1000 |
| Historial del motor després de finalitzar (dies) | 0 | 15 | 180 |
| Valors a l'auditoria | No | No | Sí |
| Arxivat de l'auditoria | Document, 7 dies | Document, 30 dies | Document, 90 dies |
| Degradar l'auditoria (anys) | 2 | 5 | No |
| Registre de consultes | No | No | Sí, 365 dies |

## Annex. On es genera l'auditoria i la informació de retrocés

Aquest annex és per als desenvolupadors. Indica on es fan les crides que generen les files d'auditoria (`hel_auditoria_accio`) i la informació de retrocés (`hel_retroces_operacio`). Les rutes són relatives a `helium-service/src/main/java/es/caib/helium/logic/` llevat que s'indiqui un altre mòdul. Es citen els mètodes i no els números de línia, que canvien.

Tot passa per **`RetrocesHelper`** (`retroces/`). Cap servei escriu directament a les dues taules. El procés té tres passos:

1. el servei declara l'operació amb `AuditoriaAccioHelper`;
2. els helpers que modifiquen dades i documents n'avisen amb el valor anterior;
3. en confirmar la transacció, `RetrocesHelper` ho escriu tot de cop.

### A.1 Cicle d'una operació

| Moment | Crida | Què fa |
| --- | --- | --- |
| **Obrir** (primera fila d'auditoria o primer canvi d'un expedient dins la transacció) | `RetrocesHelper.operacio(expedient)`, cridat des de `desarAccio`, `dadaModificada`, `obrirOperacio`... | `OperacioContext.obtenir` lliga un context a la transacció (recurs de `TransactionSynchronizationManager` i `registerSynchronization`). `crearOperacio` desa en un `OperacioExpedient`:<br>• la configuració del tipus (retrocés actiu, límits de mida, valors a l'auditoria);<br>• l'origen i l'execució massiva (`OrigenOperacio`);<br>• la **foto dels camps de l'expedient** (`campsExpedient`).<br>Sense transacció, o amb una de només lectura, no es captura res. Una transacció niada (REQUIRES_NEW) té el seu propi context (`suspend`/`resume`). |
| **Fila d'auditoria** | `AuditoriaAccioHelper.registrarAccio`, `registrarAccioExpedient`, `registrarAccioProces` i `registrarAccioTasca` → `RetrocesHelper.desarAccio` | Omple la categoria (`AuditoriaAccio.categoriaPer`), l'origen, el resultat OK i el tipus, l'entorn i el número de l'expedient desnormalitzats.<br>La primera fila de l'expedient a la transacció és l'**arrel** de l'operació; les següents porten `operacio_pare_id`.<br>Si l'arrel és `TASCA_COMPLETAR`, `EXPEDIENT_RETROCEDIR_TASQUES` o `EXPEDIENT_REFER` i el retrocés és actiu, fa la **foto del motor** (`capturarMotor` → `WorkflowEngineApi.getEstatMotor`). |
| **Canvis** | `dadaModificada`, `documentEnllacModificat`, `documentContingutModificat`, `handlerExecutat`, `scriptExecutat` | Acumulen en memòria els deltes (valor anterior i hash del nou) i les compensacions (A.4 i A.5). |
| **Confirmar** | `OperacioContext.beforeCommit` → `RetrocesHelper.tancar` | • Compara els camps de l'expedient amb la foto. Si ha canviat `dataFi`, l'operació és bloquejant.<br>• Descarta els deltes que no canvien res i els "No retrocedir valor" (`completarDeltes`).<br>• Si hi ha canvis però cap fila d'auditoria, crea l'arrel `PROCES_EXECUCIO_AUTOMATICA`.<br>• Escriu `resum_canvis` a l'arrel.<br>• Si el retrocés és actiu i hi ha alguna cosa a desar, escriu una fila a `hel_retroces_operacio` amb el BLOB gzip (`RetrocesDades`).<br>• Publica les mètriques `captura` i `bytes`.<br>Si en aquest pas es produeix un error, només s'escriu al log de l'aplicació: no desfà la transacció. |
| **Desfer** | `OperacioContext.afterCompletion(STATUS_ROLLED_BACK)` → `RetrocesHelper.registrarErrors` | Per a cada operació que tenia arrel, escriu en una transacció nova una fila amb resultat ERROR i el missatge de `marcarError` (A.6) o un de genèric. |

**L'ordre importa:**

- **Camps de l'expedient.** La foto es fa quan s'obre l'operació. Per tant, l'operació s'ha d'obrir *abans* de modificar els camps de l'expedient. Per exemple, `ExpedientHelper.update` desa el log abans de cridar els `set`.
- **Foto del motor.** S'ha de fer abans de moure el procés. Per això `TascaServiceImpl.completar` desa el log `TASCA_COMPLETAR` abans de `mouDadesDocumentsAProcess` i `endTaskInstance`, i `RetrocesExecucioHelper.executar` desa el del retrocés abans de restaurar res.

### A.2 Origen de l'operació

`OrigenOperacio` (helium-commons) és un ThreadLocal. `obrir` retorna un `Ambit` que el restaura en tancar-se.

| Origen | On s'estableix |
| --- | --- |
| `UI` | `back/config/OrigenOperacioFilter` (helium-back) |
| `API_INTERNA` | `api/config/OrigenOperacioFilter` (helium-api-interna) |
| `MASSIU` (amb l'id de l'execució) | `ExecucioMassivaServiceImpl.executarExecucioMassiva` |
| `DISTRIBUCIO` | `DistribucioHelper.processarAnotacio` |
| `SISTEMA` | Per defecte: timers i jobs del motor, tasques programades |
| `WS` | Definit, però cap punt d'entrada l'estableix |

### A.3 Operacions (files d'auditoria)

Totes passen per `AuditoriaAccioHelper` → `RetrocesHelper.desarAccio`.

| Àmbit | Mètode | Tipus d'acció |
| --- | --- | --- |
| Expedient | `ExpedientHelper.iniciar` (flux i estats) | `EXPEDIENT_INICIAR` |
| | `ExpedientHelper.update` | `EXPEDIENT_MODIFICAR` |
| | `ExpedientHelper.aturar` / `reprendre`; `ExpedientServiceImpl.desanular` | `EXPEDIENT_ATURAR` / `EXPEDIENT_REPRENDRE` |
| | `ExpedientHelper.finalitzar` / `desfinalitzar`; `ExpedientServiceImpl.update` (en finalitzar des de modificar) | `EXPEDIENT_FINALITZAR` / `EXPEDIENT_DESFINALITZAR` |
| | `ExpedientHelper.estatCanviar` (escrit abans de les accions i del canvi; secció 17) | `EXPEDIENT_ESTAT_CANVIAR` |
| | `ExpedientHelper.relacioCrear`; `ExpedientServiceImpl.relacioCreate` / `relacioDelete` | `EXPEDIENT_RELACIO_AFEGIR` / `EXPEDIENT_RELACIO_ESBORRAR` |
| | `ExpedientHelper.tokenRetrocedir`; `ExpedientTokenServiceImpl.retrocedir` | `EXPEDIENT_TOKEN_REDIRIGIR` |
| | `ExpedientServiceImpl.sincronitzarArxiu` | `EXPEDIENT_MIGRAR_ARXIU` |
| | `ExpedientServiceImpl.delete` | `EXPEDIENT_ESBORRAR` (vegeu A.7) |
| Dades | `ExpedientDadaServiceImpl.create` / `update` / `delete`; `AnotacioHelper.dadaCreate` / `dadaUpdate` | `PROCES_VARIABLE_CREAR` / `_MODIFICAR` / `_ESBORRAR` |
| | `AnotacioHelper.incorporarReprocessarExpedient` | `ANOTACIO_RELACIONAR` |
| Documents | `ExpedientDocumentServiceImpl.create` | `PROCES_DOCUMENT_ADJUNTAR` / `PROCES_DOCUMENT_AFEGIR` |
| | `ExpedientDocumentServiceImpl.update` | `PROCES_DOCUMENT_MODIFICAR` |
| | `ExpedientDocumentServiceImpl.processarFirmaClient` | `PROCES_DOCUMENT_FIRMAR` |
| | `ExpedientServiceImpl.deleteSignatura` | `PROCES_DOCUMENT_SIGNATURA_ESBORRAR` |
| | `PortasignaturesServiceImpl.processarDocumentPendentPortasignatures` | `PROCES_DOCUMENT_PORTAFIRMES` |
| Tasques | `TascaServiceImpl.agafar` / `alliberar`; `ExpedientTascaServiceImpl.reassignar` | `TASCA_REASSIGNAR` |
| | `TascaServiceImpl.guardar` / `validar` / `restaurar` | `TASCA_FORM_GUARDAR` / `_VALIDAR` / `_RESTAURAR` |
| | `TascaServiceImpl.guardarDocumentTasca` | `TASCA_DOCUMENT_AFEGIR` / `TASCA_DOCUMENT_MODIFICAR` |
| | `TascaServiceImpl.esborrarDocument` | `TASCA_DOCUMENT_ESBORRAR` / `PROCES_DOCUMENT_ESBORRAR` |
| | `TascaServiceImpl.completar` | `TASCA_COMPLETAR` (amb foto del motor), o `TASCA_MARCAR_FINALITZAR` si es completa en segon pla |
| | `TascaServiceImpl.executarAccio` | `TASCA_ACCIO_EXECUTAR` |
| | `ExpedientTascaServiceImpl.cancelar` / `suspendre` / `reprendre` | `TASCA_CANCELAR` / `TASCA_SUSPENDRE` / `TASCA_CONTINUAR` |
| Accions i scripts | `ExpedientServiceImpl.accioExecutar` / `executarCampAccio` | `EXPEDIENT_ACCIO` |
| | `ExpedientServiceImpl.procesScriptExec` | `PROCES_SCRIPT_EXECUTAR` |
| Terminis | `TerminiHelper.iniciar` / `pausar` / `continuar` / `cancelar` (des de `HeliumApi`); `ExpedientTerminiServiceImpl.suspendre` / `reprendre` / `cancelar` (des de la pantalla). Totes passen per `registrarTermini` | `TERMINI_INICIAR` / `_PAUSAR` / `_CONTINUAR` / `_CANCELAR` |
| Retrocés | `RetrocesExecucioHelper.executar` | `EXPEDIENT_RETROCEDIR` / `EXPEDIENT_RETROCEDIR_TASQUES` / `EXPEDIENT_REFER` |
| | `RetrocesPurgaHelper.buidarExpedient` ("Eliminar informació de retrocés", BUIDARLOG, `ExpedientEliminarRetrocesHandler`) | `RETROCES_PURGAR` |
| Motor sense acció d'usuari | `RetrocesHelper.tancar` (timers, jobs asíncrons, missatges) | `PROCES_EXECUCIO_AUTOMATICA` |
| Interessats | `ExpedientInteressatHelper.create` / `update` / `delete` | `INTERESSAT_CREAR` / `_MODIFICAR` / `_ESBORRAR` |
| Documents (pestanya Documents) | `ExpedientDocumentServiceImpl.delete` | `PROCES_DOCUMENT_ESBORRAR` |
| Administració (sense expedient) | `AuditoriaAspecte.administracio` → `AuditoriaAdminHelper.registrar` | `ADMIN_DISSENY` / `ADMIN_PERMIS` / `ADMIN_CONFIGURACIO` |

Els handlers i les modificacions fetes dins d'una operació no tenen fila pròpia: els seus canvis van al resum de l'operació. Per exemple, els handlers que s'executen en completar una tasca.

### A.4 Captura de canvis per al retrocés

| Element | Mètodes que el modifiquen | Avís a `RetrocesHelper` |
| --- | --- | --- |
| Variables (de procés i de tasca) | `ExpedientDadaHelper.setDada`, `setDades`, `deleteDada`, `restaurarDadaJson` i `copiarDadesTasca` (via `restaurarDadaJson`) | `notificarCanvi` → `dadaModificada(anterior, nou)`, amb els valors en JSON. Hi passen totes les escriptures de dades: formularis, `HeliumApi.setVariable` dels handlers, tasques d'expressió amb variable de resultat, entrades i sortides de subprocessos i el mateix retrocés |
| Enllaços de documents | `ExpedientDocumentHelper.setDocument` (`upsert`), `delete`, `restaurarEnllac`, `copiarDocumentsTasca`; `DocumentHelper.esborrarDocument` | `documentEnllacModificat(documentStoreAnterior)`, **abans** del canvi |
| Metadades i contingut de documents | `DocumentHelper.actualitzarDocument`, `restaurarDocument` | `documentContingutModificat(documentStore)`, **abans** del canvi. Sense retrocés actiu, només s'anota el codi per al resum d'auditoria |
| Camps de l'expedient | Qualsevol `set` sobre `Expedient` | Cap crida: es comparen amb la foto en `tancar` |
| Estat del motor | — | Foto a `desarAccio` (A.1) |
| Esborrat lògic de documents | `DocumentHelper.esborrarDocument` | Consulta `RetrocesHelper.isActiu`: si el retrocés és actiu, no esborra el `DocumentStore` |

### A.5 Efectes externs (handlers i scripts)

- **Handlers al motor.** El flux és el següent:
  1. `HeliumHandlerJavaDelegate.execute` (helium-flowable) obté la `HeliumApi` amb `MotorHeliumService.getHeliumApi`, que crida `ExpedientHelper.crearHeliumApi`.
  2. `crearHeliumApi` crida `RetrocesHelper.obrirOperacio`. Així la foto dels camps de l'expedient es fa abans que el handler els toqui.
  3. El delegate obre `ExecucioHandler` (helium-service-intf) i executa el handler.
  4. En acabar, crida `MotorHeliumService.handlerExecutat`, que porta a `MotorHeliumServiceImpl.handlerExecutat` i d'aquí a `RetrocesHelper.handlerExecutat`. Li passa la classe, els paràmetres avaluats en text i les dades de retrocés.
- **Accions de tipus handler.** `ExpedientHelper.executarAccioHandler` segueix el mateix camí, amb `crearHeliumApi`, `ExecucioHandler` i `RetrocesHelper.handlerExecutat`.
- **Accions de tipus script.** `ExpedientHelper.executarAccio` crida `RetrocesHelper.scriptExecutat`. La compensació és COMPENSABLE si l'acció té `scriptRetroces`, i DESCONEGUT si no en té.
- **Dades per desfer l'efecte.** `HeliumApi.setDadaRetroces` crida `HeliumApiImpl.setDadaRetroces`, que les desa a `ExecucioHandler.setDadaRetroces`. Fora d'un handler o d'un script la crida s'ignora amb un avís. Per exemple, `PortasignaturesHandler` hi desa l'id del document.
- **Què es desa per a cada handler.** Ho decideix `RetrocesHelper.modeHandler`:

  | Handler | Mode | Efecte |
  | --- | --- | --- |
  | Implementa `HeliumBpmnHandlerRetrocedible` | COMPENSABLE | Es desa la compensació amb els paràmetres i les dades |
  | `@HeliumRetroces(NO_RETROCEDIBLE)` | NO_RETROCEDIBLE | L'operació passa a ser bloquejant |
  | `@HeliumRetroces(SENSE_EFECTES_EXTERNS)` | — | No es desa res |
  | Sense declaració | DESCONEGUT | La previsualització en mostra un avís |

  Només es registra si el handler acaba sense error. Si falla, la transacció es desfà.
- **`RetrocesHelper.marcarBloquejant`** és públic, però ara no el crida ningú. Finalitzar l'expedient es detecta com a bloquejant pel canvi de `dataFi`.

### A.6 Missatge dels intents fallits

`RetrocesHelper.marcarError(ex)` desa el motiu a les operacions en curs. El crida `AuditoriaAspecte.error` quan qualsevol mètode públic d'un servei (`logic.service`) llança una excepció, dins la transacció (vegeu l'ordre a `TransaccionsConfig`). Es conserva el primer missatge, el del servei més intern. També el criden explícitament `TascaServiceImpl.completar` i `ExpedientRegistreServiceImpl.registreRetrocedir`. Només si l'excepció es produeix fora de cap servei (p. ex. en confirmar la transacció) la fila ERROR porta el missatge genèric "L'operació no s'ha pogut completar i s'han desfet els canvis."

La fila ERROR copia la fila arrel de l'operació. Si el servei falla abans d'escriure'n cap (no hi ha operació oberta), no en queda rastre: per això cada operació ha d'escriure la seva fila **abans** de fer la feina (A.9, punt 3). Executar script ho feia al final (error P2).

### A.7 Escriptures fora d'una operació

| Cas | On | Què fa |
| --- | --- | --- |
| Esborrar l'expedient | `ExpedientServiceImpl.delete` | En aquest ordre:<br>1. esborra la informació de retrocés de l'expedient a `hel_retroces_operacio`;<br>2. torna l'auditoria arxivada a la taula (`AuditoriaArxiuHelper.desarxivar`);<br>3. escriu `EXPEDIENT_ESBORRAR`;<br>4. desnormalitza i desvincula les files (`AuditoriaAccioRepository.desnormalitzarExpedient` i `desvincularExpedient`). |
| Purga programada | `RetrocesPurgaHelper.alliberarBloqueig` | Fila `RETROCES_PURGAR` sense expedient, en una transacció nova i amb resultat ERROR si la purga ha fallat |
| Arxivat de l'auditoria | `AuditoriaArxiuHelper.arxivar` / `desarxivar` | Mou les files entre la taula i el document intern, amb els camps del segell. No genera files noves. No arxiva si l'expedient té files pendents de segellar |
| Accions d'administració | `AuditoriaAdminHelper.registrar` → `RetrocesHelper.desarAccio` | Fila sense expedient, amb el tipus i l'entorn, dins la transacció del servei |
| Segellat | `AuditoriaSegellHelper.segellarLot` (tasca `segellarAuditoria`) | Actualitza els camps del segell de les files confirmades (`AuditoriaAccioRepository.segellar`, només si encara no en tenen) i `hel_auditoria_cadena`. És l'única modificació d'una fila després de desar-la, a part de la degradació, la desvinculació i la desnormalització |
| Consultes | `AuditoriaConsultaHelper.registrar` → cua → `escriure` | `hel_auditoria_consulta`, en una transacció pròpia cada 10 segons |

### A.8 Què no es captura

- **Escriptures directes als repositoris** (`ExpedientDadesRepository`, `ExpedientDocumentRepository`, `DocumentStoreRepository`) sense passar pels helpers d'A.4. Els camps de l'expedient sí que es capturen, perquè es comparen amb la foto.
- **`scriptTask` BPMN nadius** i classes `flowable:class` que no són handlers de Helium: no passen per `HeliumHandlerJavaDelegate`, de manera que no hi ha compensació, ni foto prèvia dels camps.
- **Relacions, terminis i interessats:** queden a l'auditoria (A.3), però no generen deltes de retrocés.
- **Accions d'administració fora dels serveis llistats a `AuditoriaAspecte`** (p. ex. canvis directes a repositoris des d'altres serveis) no s'auditen. Per auditar un servei d'administració nou, afegir-lo al punt de tall `administracio`.

### A.9 Afegir una operació nova

1. Fer-la dins una transacció d'escriptura (`@Transactional`).
2. Afegir el tipus a `AuditoriaAccio.AuditoriaAccioTipus`, amb la categoria a `AuditoriaAccio.categoriaPer` i els missatges de la pestanya Registre.
3. Cridar `auditoriaAccioHelper.registrarAccio*` **abans** de modificar camps de l'expedient o de moure el motor. Si l'operació ha de poder ser destí d'un retrocés temporal, afegir-la també a `RetrocesHelper.AMB_FOTO_MOTOR`.
4. Modificar les dades i els documents només amb `ExpedientDadaHelper`, `ExpedientDocumentHelper` i `DocumentHelper`. Per executar handlers o scripts, obtenir la `HeliumApi` amb `ExpedientHelper.crearHeliumApi`.
5. El motiu dels errors es desa sol si l'excepció surt d'un mètode públic d'un servei (A.6). Si es captura i se'n llança una altra amb un missatge més pobre, cridar `RetrocesHelper.marcarError(ex)` abans.
6. Si l'operació mostra informació de l'expedient i no es fa amb cap dels mètodes de consulta de la secció 16, afegir-hi `AuditoriaConsultaHelper.registrar`.


## Notificacions de tasques a Comanda (cua)

Les crides a Comanda en crear, assignar o completar tasques es feien una a una al fil de la petició (després del commit del motor, una transacció nova per esdeveniment), i alentien iniciar expedients. Ara `ComandaCuaHelper` les desa a `HEL_COMANDA_PENDENT` (script `4.0.1/06`) i un fil en segon pla (`helium-comanda`) les envia en confirmar-se la transacció: la darrera versió de cada tasca, en lots de 50 a `POST tasques/v1/multiple` (crea o actualitza), i els esborrats un a un. Els errors es reintenten amb espera exponencial (1 min fins a 1 h) des de la tasca programada `enviarComanda` (cada minut). Prova local amb Comanda de dev (15/12/2026): `POST /multiple` crea i actualitza (Comanda el processa amb una cua pròpia, uns segons de retard). Temps (mitjana sense la primera petició): iniciar expedient amb tasca 2,3 s → 0,2 s; agafar tasca 0,83 s → 0,07–0,15 s; alliberar 0,7 s → 0,1 s.
