import { is } from 'bpmn-js/lib/util/ModelUtil';
import { getTermini } from './TerminiPropertiesGroup';
import { getTerminisSync } from './terminis';

/**
 * Icona de rellotge a dins la cantonada inferior dreta de les tasques d'usuari amb un termini configurat
 * (<helium:termini codi="..."/> a l'extensionElements; vegeu TerminiPropertiesGroup).
 *
 * És un overlay de bpmn-js: es mou i escala amb l'element, s'amaga quan s'entra a un subprocés que no el
 * conté i es treu en eliminar l'element. El text de l'atribut title («Termini: nom (codi)») el mostren els
 * tooltips propis (Tooltips.ts), també dins l'IDE.
 *
 * La icona es sincronitza amb el diagrama als esdeveniments que el poden canviar: importar-lo, desfer/refer
 * o qualsevol canvi via la pila de comandes (p. ex. triar el termini al plafó), i quan arriba el catàleg de
 * terminis (perquè el nom del tooltip pot canviar). Només es tornen a crear les overlays que falten o que
 * han canviat de text.
 */
const TIPUS_OVERLAY = 'helium-termini';

const escapaHtml = (text: string): string =>
    text.replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

/** Text del tooltip segons el codi i el nom del catàleg de terminis. */
const textTermini = (codi: string): string => {
    const termini = getTerminisSync().find((t) => t.codi === codi);
    const nom = termini?.nom;
    return nom && nom !== codi ? `Termini: ${nom} (${codi})` : `Termini: ${codi}`;
};

const htmlIcona = (text: string): string =>
    '<div class="helium-termini-icona" title="' + escapaHtml(text) + '" role="img" aria-label="'
    + escapaHtml(text) + '">'
    + '<svg width="13" height="13" viewBox="0 0 14 14" aria-hidden="true">'
    + '<circle cx="7" cy="7" r="5.6" fill="none" stroke="currentColor" stroke-width="1.6"/>'
    + '<path d="M7 4.2 V7 l2.1 1.4" fill="none" stroke="currentColor" stroke-width="1.6" '
    + 'stroke-linecap="round" stroke-linejoin="round"/>'
    + '</svg></div>';

type Overlay = {
    id: string;
    element: any;
};

type Overlays = {
    get: (search: { type: string }) => Overlay[];
    add: (element: any, type: string, overlay: { position: { bottom: number; right: number }; html: string }) => string;
    remove: (id: string) => void;
};

type ElementRegistry = {
    getAll: () => any[];
};

type EventBus = {
    on: (event: string, callback: () => void) => void;
};

class IconaTermini {
    static $inject = ['overlays', 'elementRegistry', 'eventBus'];

    private _overlays: Overlays;
    private _elementRegistry: ElementRegistry;
    /** Signatura de la icona de cada element (el text del tooltip), per recrear-la només si canvia. */
    private _signatures = new Map<string, string>();

    constructor(overlays: Overlays, elementRegistry: ElementRegistry, eventBus: EventBus) {
        this._overlays = overlays;
        this._elementRegistry = elementRegistry;
        const sincronitza = () => this._sincronitza();
        eventBus.on('import.done', sincronitza);
        eventBus.on('commandStack.changed', sincronitza);
        eventBus.on('propertiesPanel.providersChanged', sincronitza);
        // El servei d'overlays es buida tot sol amb el diagrama; les signatures s'han de reiniciar
        eventBus.on('diagram.clear', () => this._signatures.clear());
    }

    private _sincronitza() {
        const desitjades = new Map<string, string>();
        for (const element of this._elementRegistry.getAll()) {
            // id == businessObject.id descarta les etiquetes dels elements
            if (!element.businessObject || element.id !== element.businessObject.id || !is(element, 'bpmn:UserTask')) {
                continue;
            }
            const codi = getTermini(element.businessObject)?.codi;
            if (codi) {
                desitjades.set(element.id, textTermini(codi));
            }
        }

        const existents = new Map<string, Overlay>();
        for (const overlay of this._overlays.get({ type: TIPUS_OVERLAY })) {
            existents.set(overlay.element.id, overlay);
        }

        for (const [id, overlay] of existents) {
            if (!desitjades.has(id) || this._signatures.get(id) !== desitjades.get(id)) {
                this._overlays.remove(overlay.id);
                existents.delete(id);
                this._signatures.delete(id);
            }
        }

        for (const [id, text] of desitjades) {
            if (!existents.has(id)) {
                this._overlays.add(id, TIPUS_OVERLAY, {
                    // A 6 px de la vora inferior i dreta; el CSS desplaça la insígnia -100%, -100% perquè
                    // aquest punt sigui la seva cantonada inferior dreta i quedi dins la caixa
                    position: { bottom: 6, right: 6 },
                    html: htmlIcona(text),
                });
                this._signatures.set(id, text);
            }
        }
    }
}

const IconaTerminiModule = {
    __init__: ['iconaTermini'],
    iconaTermini: ['type', IconaTermini],
};

export default IconaTerminiModule;
