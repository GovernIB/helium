# Helium BPMN per a IntelliJ

Plugin d'IntelliJ IDEA per editar les definicions de procés BPMN 2.0 de Helium amb el **mateix editor visual que
Helium** (`helium-back/src/main/jsapp/designer`: bpmn-js, plafó de propietats i extensions de Helium).

## Què fa

- Afegeix una pestanya **Disseny** als fitxers `.bpmn` i `.bpmn20.xml`, davant de la pestanya de text (XML).
- *New → Diagrama BPMN de Helium* (botó dret sobre un directori) crea un `.bpmn` amb un procés executable i
  l'esdeveniment d'inici. El nom del procés és el del fitxer i l'identificador se'n deriva sense accents ni caràcters
  especials (`Alta d'expedient` → `Alta_d_expedient`). La plantilla es pot canviar a *Settings → Editor → File and Code
  Templates* ("Helium BPMN").
- El document del fitxer és la font de veritat:
  - cada canvi del diagrama s'escriu al document;
  - si el document canvia per una altra via (pestanya de text, control de versions...), el diagrama es torna a carregar;
  - desar, desfer i refer són els de l'IDE (Ctrl+Z / Ctrl+Shift+Z dins el diagrama desfan el document).
- Amb un tema fosc, l'editor fa servir els colors de l'esquema de l'editor de l'IDE. Si canvia el tema es torna a carregar
  sol, conservant la vista. Els colors no s'escriuen al fitxer.
- Handlers de les service tasks:
  - **predefinits**: el `handlersPredefinits.json` del `helium-disseny` del projecte, o el que porta el plugin si el
    projecte no en té;
  - **propis**: les classes del projecte que implementen `es.caib.helium.bpmn.handler.HeliumBpmnHandler`, amb els seus
    camps com a paràmetres. S'actualitzen sols quan canvia el codi del projecte (un handler nou, un camp nou...), sense
    haver de tornar a obrir el diagrama.
- *New → Project → Tipus d'expedient de Helium* crea un projecte Maven per a un tipus d'expedient (vegeu *Projecte
  d'un tipus d'expedient*). Cal el plugin de Maven de l'IDE.
- *Exportar a Helium (.hpar)* (botó dret a la vista de projecte o menú *Tools*) genera un paquet per importar a Helium
  (vegeu *Paquets .hpar*).

## Projecte d'un tipus d'expedient

L'assistent demana el codi i el nom del tipus d'expedient, el paquet dels handlers (per defecte `es.caib.<codi>`; no pot
ser `es.caib.helium`, que Helium carrega sempre de l'aplicació) i la versió de `helium-disseny` (desplegable amb
les versions de `TipusExpedientProjecte.VERSIONS_DISSENY`, la més alta per defecte). Crea:

```
helium-tipus.json            codi i nom del tipus (l'exportació en pren el codi)
pom.xml                      helium-disseny (provided) i Java 11, com Helium
processos/<codi>.bpmn        primera definició de procés (nom del fitxer en minúscules; s'obre en acabar)
src/main/java/<paquet>/      handlers propis, amb dos d'exemple:
  ExempleHandler                 sense efectes externs (@HeliumRetroces(SENSE_EFECTES_EXTERNS))
  ExempleRetrocedibleHandler     amb un efecte extern que es desfà (HeliumBpmnHandlerRetrocedible)
```

En obrir-se, el `pom.xml` s'importa amb Maven. La versió de `helium-disseny` ha de ser al repositori Maven de GovernIB o
al repositori local (`~/.m2`, p. ex. després de compilar Helium).

## Paquets .hpar

Un `.hpar` és un zip amb el mateix format per als tres continguts que es poden exportar:

| Contingut | Què porta |
|---|---|
| Definició de procés | un BPMN i els handlers que fa servir |
| Tipus d'expedient | els BPMN marcats i tots els handlers propis del projecte |
| Només handlers | els handlers propis marcats, per desar al tipus d'expedient o a una definició de procés |

```
helium.json                        manifest
processos/<codi>.bpmn              definicions de procés (codi = id del procés)
processos/<codi>/paquet/X.class    classes de la definició (es versionen amb ella)
recursos/paquet/Y.class            classes del tipus d'expedient (compartides)
```

- Amb *Desar els handlers de cada definició de procés amb la definició* (per defecte), les classes del projecte que
  referencia cada BPMN (`helium:handler classe`, `flowable:class`) van amb la seva definició (a totes, si en són
  diverses), perquè cada versió de la definició conservi el seu codi; els handlers que no fa servir cap BPMN (p. ex. els
  d'accions) van al tipus. El diàleg en mostra una taula (handler × tipus d'expedient / definició) on es pot canviar: el
  tipus i les definicions s'exclouen, i un handler sense cap casella no s'inclou. Sense l'opció, tots van al tipus.
  La taula és sota un divisor que es pot arrossegar i és la que creix en fer el diàleg més alt; la mida del diàleg i la
  posició del divisor es recorden.
- A *Només handlers* es marquen els handlers que s'exporten (per defecte, tots) i on s'han de desar: al tipus
  d'expedient (`recursos/`) o a una definició de procés (`processos/<codi>/`, amb el codi obligatori: desplegable amb
  els del projecte, editable). L'estructura és la mateixa que en els altres continguts; la definició surt al manifest
  sense `fitxer`.
- Les definicions de procés (etiqueta `codi (nom) — ruta`) i els handlers es llisten per ordre alfabètic.
- El codi del tipus d'expedient es pren del `helium-tipus.json` del projecte (projecte creat amb *New → Project*) o, si
  no n'hi ha, de l'últim que s'ha escrit.
- Amb cada handler s'hi posen les classes del projecte de què depèn (es recorre el bytecode). No s'hi posen les
  llibreries ni les classes de `es.caib.helium.*`.
- Abans de generar el paquet es compilen els mòduls; avisa si hi ha classes referenciades que no són al projecte o
  compilades per a una versió de Java posterior a l'11.
- El manifest `helium.json` indica el contingut (`DEFINICIO`, `TIPUS_EXPEDIENT`, `HANDLERS`), el codi del tipus
  d'expedient (informatiu), les versions del plugin i de `helium-disseny`, els recursos del tipus d'expedient i, per a
  cada procés, el codi, el nom, el fitxer i els seus recursos. Els recursos són `{carpeta, llista, classes}`: la carpeta
  de les classes, els handlers que s'hi han posat i totes les classes de la carpeta (els handlers i les que fan servir:
  classes abstractes, models, utilitats...).

```json
{
  "format": 1,
  "contingut": "TIPUS_EXPEDIENT",
  "expedientTipus": "LIC",
  "processos": [
    {
      "codi": "alta",
      "nom": "Alta de llicència",
      "fitxer": "processos/alta.bpmn",
      "recursos": {
        "carpeta": "processos/alta/",
        "llista": ["es.caib.lic.AltaHandler"],
        "classes": ["es.caib.lic.AltaHandler", "es.caib.lic.BaseHandler"]
      }
    }
  ],
  "recursos": {
    "carpeta": "recursos/",
    "llista": ["es.caib.lic.NotificarHandler"],
    "classes": ["es.caib.lic.NotificarHandler"]
  }
}
```

## Com funciona

| Peça | Què fa |
|---|---|
| `HeliumBpmnEditorProvider` | Registra la pestanya per als fitxers BPMN (`FitxersBpmn`). |
| `HeliumBpmnEditor` | Navegador JCEF amb l'editor; sincronitza el document i l'editor i aplica desfer/refer. |
| `RecursosEditor`, `PeticionsEditor` | Serveixen l'editor des del classpath del plugin a l'origen fictici `http://helium-designer.localhost/helium2back/designer/`, sense xarxa. La pàgina d'entrada es genera a partir del manifest de Vite. |
| `CatalegHandlers` | Catàleg de handlers predefinits i propis (PSI de Java). |
| `ExportarHparAction`, `ExportarHparDialog` | Exportació: cerca els BPMN i els handlers, compila els mòduls i genera el paquet en segon pla. |
| `PaquetHpar`, `LectorBpmn`, `DependenciesClasse` | Format del `.hpar` (sense dependències de l'IDE): processos i classes del BPMN, dependències del bytecode. |
| `TipusExpedientModuleBuilder`, `TipusExpedientProjecte` | Projecte nou de tipus d'expedient (registrat a `helium-maven.xml`, només amb el plugin de Maven). |

L'editor web sap que s'executa dins l'IDE per `window.__APP_CONFIG__.mode = 'ide'`. El protocol de missatges entre
l'editor i el plugin està descrit a `designer/src/ide.ts`.

## Compilar i provar

Cal un JDK 25 (el build el troba com a toolchain de Gradle), Node.js/npm (per compilar l'editor) i accés a Internet
per a les dependències de Gradle.

```bash
cd helium-intellij-plugin

# Contra un IntelliJ instal·lat (no el descarrega)
./gradlew buildPlugin -PplatformLocalPath=/ruta/a/intellij-idea

# Tests
./gradlew test -PplatformLocalPath=/ruta/a/intellij-idea

# IntelliJ de prova amb el plugin instal·lat
./gradlew runIde -PplatformLocalPath=/ruta/a/intellij-idea
```

- Sense `-PplatformLocalPath`, Gradle descarrega l'IntelliJ indicat a `gradle.properties` (`platformType`,
  `platformVersion`).
- `buildPlugin` compila l'editor amb `npm run build`. Amb `-PsenseBuildDesigner` es fa servir el `dist/` de l'editor
  que ja hi hagi.
- El plugin queda a `build/distributions/helium-intellij-plugin-<versió>.zip`. Per distribuir-lo, vegeu *Publicar una
  versió nova*.

## Instal·lar

El plugin es distribueix des d'un repositori de plugins propi: el directori `dist/` d'aquest mòdul publicat a la
branca `helium-4.0` de GitHub. Així IntelliJ sap d'on ve el plugin (sense l'avís *Cannot update plugin*) i n'instal·la
sol les versions noves.

1. *Settings → Plugins → ⚙ → Manage Plugin Repositories...*, afegir
   `https://raw.githubusercontent.com/GovernIB/helium/helium-4.0/helium-intellij-plugin/dist/updatePlugins.xml`
2. A la pestanya *Marketplace* de *Plugins*, cercar **Helium BPMN**, instal·lar-lo i reiniciar l'IDE.

Si ja estava instal·lat des del disc, n'hi ha prou amb afegir el repositori: IntelliJ hi troba el plugin en arrencar i
el fa servir com a origen de les actualitzacions.

Sense repositori també es pot instal·lar el ZIP de `dist/` amb *⚙ → Install Plugin from Disk...*, però llavors
IntelliJ avisa que no pot actualitzar-lo.

Cal IntelliJ IDEA 2026.3 o posterior amb el runtime per defecte (JetBrains Runtime, que porta JCEF) i el plugin Java
activat. No cal compilar res ni tenir Node.

## Publicar una versió nova

1. Augmentar `pluginVersion` a `gradle.properties` (no pot ser `SNAPSHOT`: IntelliJ compara versions per saber si hi
   ha una actualització).
2. `./gradlew distribuir -PplatformLocalPath=/ruta/a/intellij-idea`: compila el plugin, en copia el ZIP a `dist/`
   (esborrant l'anterior) i genera `dist/updatePlugins.xml` amb la versió i la URL de `pluginRepositoryUrl`.
3. Fer commit de `dist/` i portar-lo a la branca `helium-4.0` de GitHub. Fins llavors la URL del repositori no té la
   versió nova.

`RepositoriPluginsTest` comprova que IntelliJ pot llegir `dist/updatePlugins.xml` i que el ZIP que anuncia és a `dist/`.

## Si la pestanya Disseny es veu buida

- Si la pàgina no es carrega o l'editor no respon en 20 segons, la pestanya mostra un avís amb el motiu i accions per
  tornar-ho a provar, obrir les DevTools del navegador o obrir el registre de l'IDE.
- Cada pas de la càrrega, i els errors de la consola de JavaScript, queden al registre (*Help → Show Log in Files*,
  línies `Editor BPMN de <fitxer>`). El menú del botó dret de la pestanya té *Open DevTools*.
- Si el registre diu `editor preparat` però la pestanya continua buida, el navegador de l'IDE no pinta: la vista prèvia
  de Markdown també es veurà buida. Es resol activant `ide.browser.jcef.gpu.disable` a *Help → Find Action → Registry*
  i reiniciant l'IDE.

## Limitacions

- Requereix IntelliJ IDEA 2026.3 o posterior (`pluginSinceBuild`). Per suportar versions anteriors cal compilar contra la
  més antiga i comprovar-ho amb `verifyPlugin`.
- No es desplega a Helium des de l'IDE: el `.hpar` s'ha d'importar des de Helium (la importació encara no hi és).
- No hi ha navegació del diagrama al codi (classe del handler) ni validació o autocompleció de les expressions.
