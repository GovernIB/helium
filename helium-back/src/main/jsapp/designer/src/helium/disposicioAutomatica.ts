// Disposició automàtica dels diagrames BPMN que no porten la part gràfica (bpmndi:BPMNDiagram): definicions escrites a
// mà, generades per altres eines o pensades només per al motor. Sense aquesta part, bpmn-js no pot dibuixar res ("no
// diagram to display"). La fan servir l'editor (App.tsx) i, empaquetada a part (vite.disposicio.config.ts), la modal
// "Flux" de la pestanya Registre (webapp/js/helium.registreFlux.js).
import { BpmnModdle } from 'bpmn-moddle';
import { layoutProcess } from 'bpmn-auto-layout';

// Elements del model BPMN tal com els deixa bpmn-moddle (només el que es fa servir aquí).
interface Element {
    $type: string;
    id?: string;
    flowElements?: Element[];
    sourceRef?: Element;
    targetRef?: Element;
    incoming?: Element[];
    outgoing?: Element[];
    processRef?: Element;
    participants?: Element[];
    rootElements?: Element[];
    diagrams?: { plane?: { planeElement?: unknown[] } }[];
    get(nom: string): Element[];
}

/** Si el diagrama té la part gràfica: algun pla amb algun element. */
function teDiagrama(definitions: Element): boolean {
    return (definitions.diagrams || []).some((diagrama) => (diagrama.plane?.planeElement || []).length > 0);
}

/**
 * La disposició recorre el graf per {@code incoming} / {@code outgoing}, però molts BPMN (els escrits a mà, l'estil
 * de Flowable) només indiquen {@code sourceRef} / {@code targetRef} als fluxos. Aquí es completen les referències que
 * hi falten, també dins dels subprocessos.
 */
function completarFluxos(contenidor: Element): number {
    let afegits = 0;
    const elements = contenidor.flowElements || [];
    for (const flux of elements) {
        if (flux.$type !== 'bpmn:SequenceFlow' || !flux.sourceRef || !flux.targetRef) {
            continue;
        }
        const sortides = flux.sourceRef.get('outgoing');
        if (!sortides.includes(flux)) {
            sortides.push(flux);
            afegits++;
        }
        const entrades = flux.targetRef.get('incoming');
        if (!entrades.includes(flux)) {
            entrades.push(flux);
            afegits++;
        }
    }
    for (const element of elements) {
        if (element.flowElements) {
            afegits += completarFluxos(element);
        }
    }
    return afegits;
}

/**
 * Retorna l'XML amb la part gràfica: tal com és si ja en té, o amb una disposició automàtica (bpmn-auto-layout) del
 * procés si no en té. Els subprocessos incrustats queden plegats. Els atributs i elements d'extensió (helium:*) es
 * conserven.
 */
export async function ambDiagrama(xml: string): Promise<{ xml: string; generat: boolean }> {
    const moddle = new BpmnModdle();
    const { rootElement: definitions } = await moddle.fromXML(xml) as { rootElement: Element };
    if (teDiagrama(definitions)) {
        return { xml, generat: false };
    }
    for (const element of definitions.rootElements || []) {
        if (element.$type === 'bpmn:Process') {
            completarFluxos(element);
        }
    }
    const { xml: complet } = await moddle.toXML(definitions);
    return { xml: await layoutProcess(complet), generat: true };
}
