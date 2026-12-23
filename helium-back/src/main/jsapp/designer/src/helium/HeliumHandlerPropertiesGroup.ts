import { ArrowIcon, CreateIcon, isSelectEntryEdited, useLayoutState } from '@bpmn-io/properties-panel';
import { h } from '@bpmn-io/properties-panel/preact';
import { useEffect, useMemo, useRef, useState } from '@bpmn-io/properties-panel/preact/hooks';
import { useService } from 'bpmn-js-properties-panel';
import { getHandlersSync } from '../flowable/handlers';
import { Desplegable, type ElementDesplegable, type Marca } from './Desplegable';
import {
    PARAMETRE_TYPE,
    assignarParametreCataleg,
    assignarTextParametre,
    carregarParametres,
    descripcioParametre,
    ensureHeliumHandler,
    esExpressio,
    getHeliumHandler,
    nomsParametres,
    textParametre,
} from './heliumHandler';

type BpmnElement = {
    businessObject: any;
};

type EntryProps = {
    id: string;
    element: BpmnElement;
};

/**
 * Tipus de handler per classe: els predefinits són els del catàleg de Helium (tenen agrupació) i els propis, els del
 * projecte o pujats com a recursos (sense agrupació).
 */
export type TipusHandler = 'predefinit' | 'propi';

export const esHandlerPredefinit = (classe: string | undefined | null): boolean =>
    !!classe && getHandlersSync().some((h) => h.classe === classe && !!h.agrupacio);

/** Entrada per triar la classe del handler. En canviar-la es carreguen els seus paràmetres. */
export const createHeliumHandlerClassEntry = (tipus: TipusHandler) => ({
    id: 'helium-handler-classe',
    // Components fixos (no una funció nova a cada crida): si no, el plafó els tornaria a muntar a cada canvi
    component: tipus === 'predefinit' ? HandlerPredefinitField : HandlerPropiField,
    isEdited: isSelectEntryEdited,
});

/** Com es comporta el handler en retrocedir l'expedient (RetrocesHelper.modeHandler). */
const RETROCES: Record<string, Marca & { descripcio: string }> = {
    RETROCEDIBLE: {
        text: 'retrocedible',
        classe: 'retroces-si',
        titol: 'Retrocedible: en retrocedir es compensen els seus efectes',
        descripcio: 'Retrocedible: en retrocedir l\'expedient, Helium en desfà els efectes externs (compensació).',
    },
    SENSE_EFECTES_EXTERNS: {
        text: 'sense efectes',
        classe: 'retroces-si',
        titol: 'Sense efectes externs: el retrocés restaura les dades',
        descripcio: 'Sense efectes externs: només modifica dades de Helium, que el retrocés restaura.',
    },
    NO_RETROCEDIBLE: {
        text: 'no retrocedible',
        classe: 'retroces-no',
        titol: 'No retrocedible: el retrocés no pot passar per sobre sense forçar-lo',
        descripcio: 'No retrocedible: té efectes externs que no es poden desfer. Retrocedir per sobre de la tasca '
            + 'demana permís d\'administració i forçar-ho.',
    },
};
const RETROCES_DESCONEGUT: Marca & { descripcio: string } = {
    text: '?',
    classe: 'retroces-desconegut',
    titol: 'No declara què passa en retrocedir',
    descripcio: 'No declara què passa en retrocedir (ni HeliumBpmnHandlerRetrocedible ni @HeliumRetroces): '
        + 'la previsualització del retrocés en mostrarà un avís.',
};

export const retrocesHandler = (handler?: { retroces?: string | null }) =>
    (handler?.retroces && RETROCES[handler.retroces]) || RETROCES_DESCONEGUT;

const marcaRetroces = (handler: { retroces?: string | null }): Marca => {
    const { text, classe, titol } = retrocesHandler(handler);
    return { text, classe, titol };
};

const HandlerPredefinitField = (props: EntryProps) => HeliumHandlerClassField({ ...props, tipus: 'predefinit' });
const HandlerPropiField = (props: EntryProps) => HeliumHandlerClassField({ ...props, tipus: 'propi' });

const HeliumHandlerClassField = (props: EntryProps & { tipus: TipusHandler }) => {
    const { element, tipus } = props;
    const modeling = useService('modeling');
    const valor: string = getHeliumHandler(element.businessObject)?.classe || '';
    // Desplegable propi en lloc del select del plafó: la llista és llarga i dins l'IDE la d'un select queda tallada
    return Desplegable({
        id: 'helium-handler-classe',
        label: tipus === 'predefinit' ? 'Handler predefinit' : 'Handler propi',
        valor,
        elements: elementsHandlers(valor, tipus),
        descripcio: (() => {
            const handler = valor ? getHandlersSync().find((h) => h.classe === valor) : undefined;
            return handler ? retrocesHandler(handler).descripcio : null;
        })(),
        onChange: (value: string) => {
            const heliumHandler = ensureHeliumHandler(element, modeling);
            const anterior = heliumHandler.classe;
            modeling.updateModdleProperties(element, heliumHandler, { classe: value });
            if (value && value !== anterior) {
                const handler = getHandlersSync().find((h) => h.classe === value);
                if (handler) {
                    carregarParametres(element, modeling, heliumHandler, handler);
                }
            }
        },
    });
};

/** Opcions del desplegable: els predefinits per agrupació, o els propis. */
const elementsHandlers = (valorActual: string, tipus: TipusHandler): ElementDesplegable[] => {
    const elements: ElementDesplegable[] = [];
    const handlers = getHandlersSync();
    // Els predefinits arriben agrupats; els propis (del projecte o pujats com a recursos) no tenen agrupació
    if (tipus === 'predefinit') {
        let agrupacio: string | undefined | null = null;
        for (const handler of handlers.filter((h) => h.agrupacio)) {
            if (handler.agrupacio !== agrupacio) {
                agrupacio = handler.agrupacio;
                elements.push({ tipus: 'grup', text: String(agrupacio) });
            }
            elements.push({
                tipus: 'opcio',
                valor: handler.classe,
                text: handler.nom || handler.classe,
                detall: handler.classe,
                marca: marcaRetroces(handler),
            });
        }
    } else {
        const propis = handlers.filter((h) => !h.agrupacio);
        for (const handler of propis) {
            // Si dues classes de paquets diferents tenen el mateix nom es mostra el nom complet
            const repetit = propis.some((h) => h !== handler && h.nom === handler.nom);
            elements.push({
                tipus: 'opcio',
                valor: handler.classe,
                text: !handler.nom || repetit ? handler.classe : handler.nom,
                detall: handler.classe,
                marca: marcaRetroces(handler),
            });
        }
    }
    // El valor actual sempre ha de ser a la llista, encara que no sigui al catàleg
    if (valorActual && !elements.some((e) => e.tipus === 'opcio' && e.valor === valorActual)) {
        elements.unshift({ tipus: 'opcio', valor: valorActual, text: valorActual, detall: valorActual });
    }
    return [{ tipus: 'opcio', valor: '', text: '<cap>' }, ...elements];
};

/**
 * Paràmetres (helium:parametre) del handler, en una taula nom · valor. El valor pot ser un literal o una
 * expressió (${...}), que pot llegir les dades de l'expedient.
 *
 * La capçalera és com la dels ListGroup del panell (botó d'afegir, nombre de paràmetres i fletxa), però el contingut
 * és la taula en lloc d'una llista d'elements desplegables.
 */
export const createHeliumParametresGroup = () => ({
    id: 'helium-parametres',
    label: 'Paràmetres del handler',
    component: ParametresGroup,
});

type GroupProps = {
    id: string;
    label: string;
    element: BpmnElement;
};

const ParametresGroup = (props: GroupProps) => {
    const { id, label, element } = props;
    const modeling = useService('modeling');
    const translate = useService('translate');
    const [open, setOpen] = useLayoutState(['groups', id, 'open'], false);
    const heliumHandler = getHeliumHandler(element.businessObject);
    const informats = (heliumHandler?.parametres || []).length;
    const hasItems = filesParametres(heliumHandler).length > 0;

    const afegir = (event: any) => {
        event.stopPropagation();
        const handler = ensureHeliumHandler(element, modeling);
        // Sense valor="": el valor s'afegeix quan se n'escriu un
        const parametre = element.businessObject.$model.create(PARAMETRE_TYPE, { nom: '' });
        parametre.$parent = handler;
        modeling.updateModdleProperties(element, handler, {
            parametres: [...(handler.parametres || []), parametre],
        });
        setOpen(true);
    };

    return h('div', { class: 'bio-properties-panel-group', 'data-group-id': 'group-' + id },
        h('div', {
            class: 'bio-properties-panel-group-header' + (hasItems ? '' : ' empty') + (hasItems && open ? ' open' : ''),
            onClick: hasItems ? () => setOpen(!open) : undefined,
        },
            h('div', { class: 'bio-properties-panel-group-header-title' }, label),
            h('div', { class: 'bio-properties-panel-group-header-buttons' },
                h('button', {
                    type: 'button',
                    title: 'Afegir un paràmetre',
                    class: 'bio-properties-panel-group-header-button bio-properties-panel-add-entry',
                    onClick: afegir,
                },
                    h(CreateIcon, null),
                    !hasItems && h('span', { class: 'bio-properties-panel-add-entry-label' }, translate('Create'))),
                informats > 0 && h('div', {
                    class: 'bio-properties-panel-list-badge',
                    title: `${informats} paràmetre${informats !== 1 ? 's' : ''} configurat${informats !== 1 ? 's' : ''}`,
                }, informats),
                hasItems && h('button', {
                    type: 'button',
                    title: translate('Toggle section'),
                    class: 'bio-properties-panel-group-header-button bio-properties-panel-arrow',
                }, h(ArrowIcon, { class: open ? 'bio-properties-panel-arrow-down' : 'bio-properties-panel-arrow-right' })))),
        h('div', { class: 'bio-properties-panel-group-entries' + (open && hasItems ? ' open' : '') },
            h(ParametresTaula, { element })));
};

// Clau estable per fila: el mateix objecte helium:parametre conserva la seva fila encara que se n'eliminin d'altres
const clausFiles = new WeakMap<object, number>();
let seguentClau = 0;
const clauFila = (parametre: object): number => {
    let clau = clausFiles.get(parametre);
    if (clau === undefined) {
        clau = seguentClau++;
        clausFiles.set(parametre, clau);
    }
    return clau;
};

type FilaParametre = {
    clau: string | number;
    nom: string;
    /** El helium:parametre de l'XML, o undefined si és un paràmetre del catàleg encara no informat. */
    parametre?: any;
    cataleg: boolean;
};

/**
 * Files de la taula: primer els paràmetres del catàleg del handler, informats o no, en l'ordre del catàleg, i després
 * la resta de paràmetres de l'XML. Els paràmetres no informats no són a l'XML: la fila surt del catàleg i el
 * helium:parametre no es crea fins que se li dona un valor.
 */
const filesParametres = (heliumHandler: any): FilaParametre[] => {
    const parametres: any[] = heliumHandler?.parametres || [];
    const handlerCataleg = getHandlersSync().find((h) => h.classe === heliumHandler?.classe);
    const usats = new Set<any>();
    const files: FilaParametre[] = (handlerCataleg ? nomsParametres(handlerCataleg) : []).map((nom) => {
        const parametre = parametres.find((p) => p.nom === nom && !usats.has(p));
        if (parametre) usats.add(parametre);
        // Clau per nom: la fila (i el focus del camp) es conserva quan el paràmetre es crea o s'elimina
        return { clau: `cataleg-${nom}`, nom, parametre, cataleg: true };
    });
    for (const parametre of parametres) {
        if (!usats.has(parametre)) {
            files.push({ clau: clauFila(parametre), nom: parametre.nom || '', parametre, cataleg: false });
        }
    }
    return files;
};

const ParametresTaula = (props: { element: BpmnElement }) => {
    const { element } = props;
    const modeling = useService('modeling');
    const heliumHandler = getHeliumHandler(element.businessObject);
    const parametres: any[] = heliumHandler?.parametres || [];
    const handlerCataleg = getHandlersSync().find((h) => h.classe === heliumHandler?.classe);
    const nomsCataleg = handlerCataleg ? nomsParametres(handlerCataleg) : [];
    const files = filesParametres(heliumHandler);
    const idLlista = `helium-parametres-noms-${element.businessObject.id}`;

    const eliminar = (parametre: any) => {
        modeling.updateModdleProperties(element, heliumHandler, {
            parametres: parametres.filter((p) => p !== parametre),
        });
    };

    return h('div', { class: 'helium-parametres' },
        files.length > 0 && h('table', { class: 'helium-parametres-taula' },
            h('thead', null,
                h('tr', null,
                    h('th', { class: 'helium-parametres-nom' }, 'Nom'),
                    h('th', null, 'Valor'),
                    h('th', { class: 'helium-parametres-accions' }))),
            h('tbody', null,
                files.map((fila) => {
                    const { nom, parametre } = fila;
                    const descripcio = descripcioParametre(handlerCataleg, nom);
                    const text = textParametre(parametre);
                    return h('tr', { key: fila.clau },
                        h('td', { class: 'helium-parametres-nom' },
                            h(CellaText, {
                                valor: nom,
                                title: descripcio || nom,
                                list: idLlista,
                                // El nom dels paràmetres del catàleg és fix
                                readOnly: fila.cataleg,
                                onCanvi: (valor: string) => modeling.updateModdleProperties(element, parametre, { nom: valor }),
                            })),
                        h('td', null,
                            h(CellaText, {
                                valor: text,
                                placeholder: descripcio,
                                title: descripcio,
                                expressio: esExpressio(text),
                                onCanvi: (valor: string) => fila.cataleg
                                    ? assignarParametreCataleg(element, modeling, heliumHandler, handlerCataleg, nom, parametre, valor)
                                    : assignarTextParametre(element, modeling, parametre, valor),
                            }),
                            parametre?.expressio && parametre.valor && h('div', { class: 'helium-parametres-defecte' },
                                `Si l'expressió no té valor: ${parametre.valor}`)),
                        h('td', { class: 'helium-parametres-accions' },
                            parametre && h('button', {
                                type: 'button',
                                class: 'helium-parametres-eliminar',
                                title: fila.cataleg ? 'Buidar el paràmetre' : 'Eliminar el paràmetre',
                                'aria-label': `${fila.cataleg ? 'Buidar' : 'Eliminar'} el paràmetre ${nom}`,
                                onClick: () => eliminar(parametre),
                            }, '\u00d7')));
                }))),
        h('datalist', { id: idLlista }, nomsCataleg.map((nom) => h('option', { key: nom, value: nom }))),
        h('div', { class: 'helium-parametres-peu bio-properties-panel-description' },
            'El valor pot ser un literal o una expressió que llegeixi les dades de l\'expedient, p. ex. ${codiDada}.'));
};

type CellaTextProps = {
    valor: string;
    onCanvi: (valor: string) => void;
    placeholder?: string;
    title?: string;
    list?: string;
    expressio?: boolean;
    readOnly?: boolean;
};

/** Camp de text d'una cel·la: desa el valor amb debounce, com els camps del panell de propietats. */
export const CellaText = (props: CellaTextProps) => {
    const { valor, onCanvi, placeholder, title, list, expressio, readOnly } = props;
    const debounce = useService('debounceInput');
    const [text, setText] = useState(valor);
    const onCanviRef = useRef(onCanvi);
    useEffect(() => {
        onCanviRef.current = onCanvi;
    });
    const desar = useMemo(() => debounce((v: string) => onCanviRef.current(v)), [debounce]);
    useEffect(() => setText(valor), [valor]);
    return h('input', {
        type: 'text',
        class: 'bio-properties-panel-input' + (expressio || esExpressio(text) ? ' helium-parametres-expressio' : ''),
        value: text,
        placeholder: placeholder || undefined,
        title: title || undefined,
        list,
        readOnly: readOnly || undefined,
        spellcheck: false,
        autocomplete: 'off',
        onInput: (event: any) => {
            setText(event.target.value);
            desar(event.target.value);
        },
    });
};
