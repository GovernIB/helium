import { SelectEntry, TextFieldEntry, isSelectEntryEdited, isTextFieldEntryEdited } from '@bpmn-io/properties-panel';
import { useService } from 'bpmn-js-properties-panel';
import { getBusinessObject, is } from 'bpmn-js/lib/util/ModelUtil';

/**
 * Camp «ID» del senyal o del missatge global als grups «Senyal» i «Missatge» (events, tasques de recepció i
 * d'enviament). bpmn-js els posa un id aleatori (Signal_xxxx, Message_xxxx) en crear-los; el dissenyador el pot
 * canviar per un identificador controlat, p. ex. per indicar un senyal com a transició de tornada del
 * portasignatures. Les referències (signalRef/messageRef) apunten a l'objecte, per tant es desen amb l'id nou.
 */

type Tipus = { grup: string; entradaNom: string; id: string; etiqueta: string; descripcio: string;
    referencia: (element: any) => ModdleElement | undefined };

type ModdleElement = {
    get(nom: string): any;
    $model: { ids: { assigned(id: string): unknown; claim(id: string, el: unknown): void; unclaim(id: string): void } };
};

const ID_VALID = /^[A-Za-z_][\w.-]*$/;

function definicio(element: any, tipus: string) {
    const definicions = getBusinessObject(element)?.get?.('eventDefinitions') ?? [];
    return definicions.find((d: any) => is(d, tipus));
}

const SENYAL: Tipus = {
    grup: 'signal', entradaNom: 'signalName', id: 'helium-signalId', etiqueta: 'ID del senyal',
    descripcio: "Identificador del senyal (p. ex. per indicar-lo com a transició de tornada del portasignatures).",
    referencia: (element) => definicio(element, 'bpmn:SignalEventDefinition')?.get('signalRef'),
};

const MISSATGE: Tipus = {
    grup: 'message', entradaNom: 'messageName', id: 'helium-messageId', etiqueta: 'ID del missatge',
    descripcio: "Identificador del missatge.",
    referencia: (element) => {
        if (is(element, 'bpmn:ReceiveTask') || is(element, 'bpmn:SendTask')) {
            return getBusinessObject(element).get('messageRef');
        }
        return definicio(element, 'bpmn:MessageEventDefinition')?.get('messageRef');
    },
};

function IdEntry(props: { element: any; tipus: Tipus }) {
    const { element, tipus } = props;
    const commandStack = useService('commandStack');
    const debounce = useService('debounceInput');
    const ref = tipus.referencia(element);
    if (!ref) {
        return null;
    }
    return TextFieldEntry({
        element,
        id: tipus.id,
        label: tipus.etiqueta,
        description: tipus.descripcio,
        getValue: () => ref.get('id'),
        setValue: (valor: string) => {
            const anterior = ref.get('id');
            if (!valor || valor === anterior) {
                return;
            }
            const ids = ref.$model.ids;
            ids.unclaim(anterior);
            ids.claim(valor, ref);
            commandStack.execute('element.updateModdleProperties', {
                element,
                moddleElement: ref,
                properties: { id: valor },
            });
        },
        validate: (valor: string) => {
            if (!valor) {
                return "L'ID no pot estar buit.";
            }
            if (!ID_VALID.test(valor)) {
                return "L'ID ha de començar per una lletra o _ i només pot tenir lletres, xifres, _, - i punts.";
            }
            const assignat = ref.$model.ids.assigned(valor);
            if (assignat && assignat !== ref) {
                return "Ja hi ha un altre element amb aquest ID.";
            }
        },
        debounce,
    });
}

/**
 * Abast del senyal (helium:scope → flowable:scope del bpmn:signal). Sense valor, Helium hi posa «expedient» en
 * desplegar (HeliumBpmnXml.SCOPE_PER_DEFECTE, l'executa HeliumThrowSignalEventActivityBehavior): el senyal llançat
 * arriba a totes les instàncies de procés del mateix expedient.
 */
function AbastEntry(props: { element: any }) {
    const { element } = props;
    const commandStack = useService('commandStack');
    const ref = SENYAL.referencia(element);
    if (!ref) {
        return null;
    }
    return SelectEntry({
        element,
        id: 'helium-signalScope',
        label: 'Abast',
        description: "On arriba el senyal quan es llença. «Expedient»: als events que l'esperen a qualsevol "
            + "procés del mateix expedient (el principal i tots els subprocessos). «Instància de procés»: només a la "
            + "mateixa instància (i als seus subprocessos incrustats, no als cridats). «Global»: a totes les "
            + "instàncies del motor que l'esperen, també les d'altres expedients.",
        getValue: () => ref.get('helium:scope') || 'expedient',
        setValue: (valor: string) => {
            commandStack.execute('element.updateModdleProperties', {
                element,
                moddleElement: ref,
                properties: { 'helium:scope': valor === 'expedient' ? undefined : valor },
            });
        },
        getOptions: () => [
            { value: 'expedient', label: 'Expedient (per defecte)' },
            { value: 'processInstance', label: 'Instància de procés' },
            { value: 'global', label: 'Global' },
        ],
    });
}

/** Afegeix el camp d'ID als grups «Senyal» i «Missatge» (si l'element en té un d'assignat). */
export function afegirIdReferencies(element: any, groups: any[]) {
    for (const tipus of [SENYAL, MISSATGE]) {
        const grup = groups.find((g) => g.id === tipus.grup);
        if (!grup || !tipus.referencia(element)) {
            continue;
        }
        const pos = grup.entries.findIndex((e: any) => e.id === tipus.entradaNom);
        const entrades: any[] = [{
            id: tipus.id,
            component: (props: { element: any }) => IdEntry({ ...props, tipus }),
            isEdited: isTextFieldEntryEdited,
        }];
        if (tipus === SENYAL) {
            entrades.push({ id: 'helium-signalScope', component: AbastEntry, isEdited: isSelectEntryEdited });
        }
        grup.entries.splice(pos < 0 ? grup.entries.length : pos + 1, 0, ...entrades);
    }
}
