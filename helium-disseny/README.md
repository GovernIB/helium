# helium-disseny

Llibreria per als dissenyadors de processos de Helium 4: l'API dels handlers (`es.caib.helium.bpmn.*`), les interfícies dels handlers predefinits (`es.caib.helium.disseny.handler.*`) i el catàleg `handlersPredefinits.json`. No té cap dependència en temps d'execució (Lombok és `provided`), així que un handler propi es compila només contra aquest jar.

## Handlers

Un handler implementa `HeliumBpmnHandler` i rep els seus paràmetres com a propietats JavaBean (`setXxx(String)`) abans de `execute(HeliumApi)`. Es puja el jar a la pestanya Recursos de la definició de procés o del tipus d'expedient.

## Retrocés dels efectes externs

Quan es retrocedeix un expedient, Helium restaura les seves dades (variables, documents, camps de l'expedient) i torna el procés enrere. **Els efectes externs** d'un handler (crides a serveis, Portafirmes, notificacions, l'Arxiu...) no es poden desfer restaurant dades: cada handler declara què s'ha de fer amb ells.

### Handlers que es poden desfer: `HeliumBpmnHandlerRetrocedible`

```java
public class EnviarPeticioHandler implements HeliumBpmnHandlerRetrocedible {

    private String servei;   // paràmetre del BPMN

    public void setServei(String servei) { this.servei = servei; }

    @Override
    public void execute(HeliumApi api) {
        String id = client(servei).crearPeticio(...);
        // El que caldrà per desfer-ho
        api.setDadaRetroces("idPeticio", id);
    }

    @Override
    public void retrocedir(HeliumApi api, DadesRetroces dades) {
        // Idempotent: dades.getClauIdempotencia() és la mateixa en tots els reintents
        client(servei).anularPeticio(dades.get("idPeticio"));
    }
}
```

- En executar el handler, Helium desa la classe, els paràmetres ja avaluats (en text) i les dades desades amb `setDadaRetroces`.
- En retrocedir, crea una **instància nova** del handler, hi injecta **els mateixos paràmetres** i crida `retrocedir`. La classe es busca a la mateixa definició de procés (la mateixa versió dels recursos).
- La `HeliumApi` que rep `retrocedir` és de **només lectura**: pot consultar (`getVariable`, `consultaDomini`, `documentConsultar`...) i desfer efectes externs (`portasignaturesCancelar`), però no escriure dades, perquè la restauració posterior les sobreescriuria.
- Les compensacions s'executen **abans** de restaurar les dades, de l'operació més recent a la més antiga. Si una llança una excepció, el retrocés s'atura sense modificar cap dada; l'operació queda *parcial* i es pot tornar a intentar (les compensacions ja fetes no es repeteixen). Un administrador pot forçar el retrocés per ometre-la.

### Handlers que no es poden desfer o que no en tenen: `@HeliumRetroces`

```java
@HeliumRetroces(HeliumRetroces.Tipus.NO_RETROCEDIBLE)   // p. ex. una notificació o un registre de sortida
public class NotificarHandler implements HeliumBpmnHandler { ... }

@HeliumRetroces(HeliumRetroces.Tipus.SENSE_EFECTES_EXTERNS)   // només modifica dades de Helium
public class CalcularImportHandler implements HeliumBpmnHandler { ... }
```

- `NO_RETROCEDIBLE`: l'operació on s'ha executat és **bloquejant**. No es pot retrocedir per sobre seu sense forçar-ho, i forçar-ho requereix permís d'administració.
- `SENSE_EFECTES_EXTERNS`: no cal fer res; el retrocés de les dades ja ho desfà tot.
- **Sense declaració**: Helium no sap si el handler fa crides externes. La previsualització del retrocés en mostra un avís, però no el bloqueja.

### Handlers predefinits

El camp `retroces` del catàleg ho indica per a cada handler:

| Handler | Retrocés |
| --- | --- |
| Enviar a Portafirmes | `RETROCEDIBLE`: cancel·la la petició de firma |
| Alta de notificació, registre de sortida | `NO_RETROCEDIBLE` |
| La resta (expedient, documents, interessats, terminis, PINBAL...) | `SENSE_EFECTES_EXTERNS` |

### Accions de tipus script

Les accions de tipus script tenen un camp opcional **Script de retrocés**. Dins l'script de l'acció es fa servir `heliumApi.setDadaRetroces("clau", "valor")`; en retrocedir, s'executa l'script de retrocés amb `heliumApi` (només lectura) i `dadesRetroces` (`dadesRetroces.get("clau")`, `dadesRetroces.clauIdempotencia`). Les accions script sense script de retrocés es tracten com a handlers sense declaració (avís).

### Refer

Refer un retrocés restaura les dades i el procés, però **no torna a executar els handlers**: podria repetir una crida externa (p. ex. un segon enviament a Portafirmes). Si el retrocés va desfer efectes externs, la previsualització de refer avisa que s'han de repetir manualment.
