# helium-plugin-impl

Implementacions dels plugins d'integració de Helium. Les interfícies són a `helium-plugin`
(`es.caib.helium.integracio.plugins.*`); aquí hi ha les implementacions per als serveis de la CAIB i alguns *mocks*
per a proves. Cada implantació tria la implementació de cada plugin amb una propietat `...class` i, si cap de les
d'aquí no li serveix, en pot fer una de pròpia contra la interfície de `helium-plugin`.

Les proves d'aquest mòdul estan desactivades al `pom.xml` (`skipTests`): són proves d'integració que criden els
serveis externs. La carpeta `libext/` conté jars de clients que no són a cap repositori Maven.

## Implementacions

| Paquet | Implementacions | Propietat de la classe |
|---|---|---|
| `emmagatzematge` | `EmmagatzematgePluginSistemaFitxers` | `es.caib.helium.plugin.emmagatzematge.class` (vegeu més avall) |
| `persones` | `PersonesPluginJdbc`, `PersonesPluginKeycloak`, `PersonesPluginLdap`, `PersonesPluginLdapCaib` | `es.caib.helium.plugin.persones.class` |
| `registre` | `RegistrePluginRegwebCaib`, `RegistrePluginMock` | `es.caib.helium.plugin.registre.class` |
| `notificacio` | `NotificacioPluginNotib`, `NotificacioPluginMock` | `es.caib.helium.plugin.notificacio.class` |
| `portasignatures` | `PortasignaturesPluginPortafibSimple`, `PortasignaturesAsyncPlugin`, `PortasignaturesPluginMock` | `es.caib.helium.plugin.portasignatures.class` |
| `signatura` | `SignaturaPluginAfirma` | `es.caib.helium.plugin.signatura.class` |
| `firma` | `FirmaPluginPortafib` | `es.caib.helium.plugin.firma.class` |
| `firmaweb` | `FirmaSimpleWebPluginPortafib` | `es.caib.helium.plugin.passarelafirma.class` |
| `validacio` | `ValidacioFirmaPluginApiPortafib` | `es.caib.helium.plugin.validatesignature.class` |
| `procediment` | `ProcedimentPluginRolsac`, `Rolsac2ProcedimentPlugin`, `ProcedimentPluginMock` | `es.caib.helium.plugin.procediments.class` |
| `pinbal` | `PinbalPlugin` | `es.caib.helium.plugin.pinbal.class` |
| `tramitacio` | `TramitacioPluginSistraMock` | `es.caib.helium.plugin.tramitacio.class` |
| `unitat` | `UnitatsOrganiquesPluginDir3`, `UnitatsOrganiquesPluginMock` | |
| `dadesext` | `DadesExternesPluginDir3`, `DadesExternesPluginDir3Rest` | |
| `gis` | `GisPluginSitibsa` | |

La majoria s'instancien a `PluginHelper` (helium-service), on també es poden consultar les propietats de cada un.

## Plugin d'emmagatzematge (`EmmagatzematgePlugin`)

Guarda fora de la base de dades el contingut de Helium que pot créixer molt:

- la informació de retrocés de les operacions (paquets `.pack`), si el paràmetre global `RETROCES_FITXERS` està
  activat;
- l'auditoria arxivada (blocs gzip en segments) i els seus manifests diaris, amb les signatures;
- el contingut dels documents dels expedients, només amb `es.caib.helium.fitxers.abast=TOTS`.

Sense cap plugin configurat, tot va a la base de dades.

### Contracte

Helium decideix les rutes (relatives, amb `/`) i el format del que hi desa: capçaleres, hashos i compressió. El
plugin només desa i retorna bytes, i no ha d'entendre el contingut. En llegir, Helium comprova la capçalera i el hash.

| Mètode | Què ha de fer |
|---|---|
| `desar(ruta, bytes)` | Desa un contingut nou. Helium no torna a escriure mai la mateixa ruta. L'escriptura ha de ser atòmica: o tot o res. |
| `afegir(ruta, bytes)` | Afegeix els bytes al final de la ruta (la crea si no existeix) i retorna la posició on comencen. Quan retorna, el contingut ha de ser durable, perquè la base de dades hi apunta. Ha de ser segur amb diversos fils del mateix node. Les rutes on s'afegeix porten el nom del node, de manera que dos nodes no escriuen mai a la mateixa. |
| `llegir(ruta)` | Contingut sencer. |
| `llegir(ruta, posicio, longitud)` | Exactament `longitud` bytes a partir de `posicio`. |
| `existeix(ruta)` | Si la ruta existeix (la pantalla `/retroces` ho comprova). |
| `esborrar(ruta)` | Esborra la ruta, si existeix. |
| `getDescripcio()` | Text que mostra la pantalla `/retroces`, per exemple «Sistema de fitxers: /dades/helium». |

Errors: `ContingutNoTrobatException` quan la ruta no existeix, i `EmmagatzematgeException` en qualsevol altre cas.
Helium els converteix en un avís a l'usuari (no es pot previsualitzar el retrocés, el detall de canvis surt del resum
de l'auditoria...). No fan fallar la tramitació.

### Configuració

```properties
# Implementació (opcional si s'indica la carpeta arrel: llavors s'usa EmmagatzematgePluginSistemaFitxers)
es.caib.helium.plugin.emmagatzematge.class=es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePluginSistemaFitxers
# Carpeta arrel de la implementació sobre el sistema de fitxers
es.caib.helium.plugin.emmagatzematge.fitxers.arrel=/app/helium/fitxers
```

- La classe ha de tenir un constructor `(String prefix, java.util.Properties propietats)`. Rep el prefix
  `es.caib.helium.plugin.emmagatzematge.` i totes les propietats que comencen per aquest prefix, amb el nom sencer.
- Sense classe però amb la carpeta arrel, s'usa `EmmagatzematgePluginSistemaFitxers`. També s'accepta el nom antic
  de la propietat de la carpeta, `es.caib.helium.fitxers.arrel`.
- `es.caib.helium.node` dona el nom del node que porten les rutes on s'afegeix. Per defecte és `jboss.node.name` o,
  si no n'hi ha, el nom de la màquina.

El plugin el crea `MagatzemFitxers` (helium-persistence) per reflexió en arrencar l'aplicació. Si la classe no es pot
crear, l'aplicació no arrenca.

### Implementació sobre el sistema de fitxers (`EmmagatzematgePluginSistemaFitxers`)

Desa cada ruta com un fitxer dins la carpeta arrel, en un arbre que una persona pot recórrer:

```
<arrel>/retroces/<entorn>/<tipus>/<expedient>/<yyyyMM>-<node>.pack
<arrel>/auditoria/<tipus>/<yyyy>/<MM>-<node>.jsonl.gz        (es pot llegir sencer amb zcat)
<arrel>/auditoria/<tipus>/consultes/<yyyy>/<MM>-<node>.jsonl.gz
<arrel>/auditoria/manifests/<yyyy>/<yyyyMMdd>-<id>.json      (i .json.sig, si es signa)
<arrel>/documents/<tipus>/<expedient>/<nom>_<id curt>.<ext>   (només amb l'abast TOTS)
```

- `desar` escriu un fitxer temporal i el mou al nom definitiu, amb un moviment atòmic quan el sistema el permet.
- `afegir` escriu al final del fitxer i força l'escriptura a disc (`fsync`) abans de retornar; dins el node, només un
  fil alhora escriu a cada fitxer.
- No accepta rutes que surtin de la carpeta arrel.
- La carpeta ha d'existir o s'ha de poder crear, i s'hi ha de poder escriure. Si l'aplicació té diversos nodes, tots
  han de veure la mateixa carpeta (per exemple, un volum compartit).

### Fer-ne una implementació pròpia

1. Implementa `es.caib.helium.integracio.plugins.emmagatzematge.EmmagatzematgePlugin` (dependència de
   `helium-plugin`), amb el constructor `(String prefix, Properties propietats)`.
2. Fes que `afegir` compleixi els requisits de la taula. En un servei d'objectes que no permet afegir a un objecte
   existent, es pot guardar cada crida com un objecte propi i retornar una posició que el plugin sàpiga traduir després
   a `llegir(ruta, posicio, longitud)`. Helium només desa la posició i la torna a passar.
3. Posa el jar al classpath de l'aplicació i indica la classe a `es.caib.helium.plugin.emmagatzematge.class`.

La informació ja desada es llegeix sempre amb la ruta que es va guardar. Si es canvia de plugin, cal copiar el
contingut al nou emmagatzematge amb les mateixes rutes.
