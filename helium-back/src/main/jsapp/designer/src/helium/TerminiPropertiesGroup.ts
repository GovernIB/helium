import { isSelectEntryEdited } from '@bpmn-io/properties-panel';
import { useService } from 'bpmn-js-properties-panel';
import { Desplegable, type ElementDesplegable } from './Desplegable';
import { getTerminisSync } from './terminis';

/**
 * Termini configurat associat a la tasca d'usuari (ha de coincidir amb
 * es.caib.helium.bpmn.handler.HeliumBpmnXml, ELEMENT_TERMINI):
 *
 *   <bpmn:userTask>
 *     <bpmn:extensionElements>
 *       <helium:termini codi="terminiResposta"/>
 *     </bpmn:extensionElements>
 *   </bpmn:userTask>
 *
 * El codi és el d'un termini de la definició de procés o del tipus d'expedient. Com a màxim un per tasca;
 * sense valor (<cap>) no hi ha cap element helium:termini al XML.
 */
export const TERMINI_TYPE = 'helium:Termini';

type BpmnElement = {
    businessObject: any;
};

type EntryProps = {
    id: string;
    element: BpmnElement;
};

type Modeling = {
    updateProperties: (element: BpmnElement, properties: Record<string, any>) => void;
    updateModdleProperties: (element: BpmnElement, moddleElement: any, properties: Record<string, any>) => void;
};

export const getTermini = (businessObject: any): any | undefined =>
    businessObject?.extensionElements?.values?.find((v: any) => v.$type === TERMINI_TYPE);

/**
 * Deixa el helium:termini de la tasca amb el codi indicat, creant-lo (amb l'extensionElements) si no existeix.
 * Amb el codi buit l'elimina, i també l'extensionElements si queda buit. Si n'hi havia més d'un (XML editat a mà),
 * es queden només el primer i la resta d'elements d'extensió.
 */
const assignarTermini = (element: BpmnElement, modeling: Modeling, codi: string) => {
    const businessObject = element.businessObject;
    const termini = getTermini(businessObject);
    if (!codi) {
        if (!termini) return;
        const extensionElements = businessObject.extensionElements;
        const values = (extensionElements?.values || []).filter((v: any) => v.$type !== TERMINI_TYPE);
        if (values.length === 0) {
            // No deixar un <bpmn:extensionElements/> buit
            modeling.updateProperties(element, { extensionElements: undefined });
        } else {
            modeling.updateModdleProperties(element, extensionElements, { values });
        }
        return;
    }
    if (termini) {
        const extensionElements = businessObject.extensionElements;
        const values = (extensionElements.values || []).filter((v: any) => v.$type !== TERMINI_TYPE || v === termini);
        if (values.length !== (extensionElements.values || []).length) {
            modeling.updateModdleProperties(element, extensionElements, { values });
        }
        if (termini.codi !== codi) {
            modeling.updateModdleProperties(element, termini, { codi });
        }
        return;
    }
    const moddle = businessObject.$model;
    let extensionElements = businessObject.extensionElements;
    if (!extensionElements) {
        extensionElements = moddle.create('bpmn:ExtensionElements', { values: [] });
        extensionElements.$parent = businessObject;
        modeling.updateProperties(element, { extensionElements });
    }
    const nou = moddle.create(TERMINI_TYPE, { codi });
    nou.$parent = extensionElements;
    modeling.updateModdleProperties(element, extensionElements, {
        values: [...(extensionElements.values || []), nou],
    });
};

/** Opcions del desplegable: els terminis configurats, i el valor actual si no hi és a la llista. */
const elementsTerminis = (valorActual: string): ElementDesplegable[] => {
    const elements: ElementDesplegable[] = getTerminisSync().map((termini) => ({
        tipus: 'opcio',
        valor: termini.codi,
        text: termini.nom || termini.codi,
        detall: termini.codi,
    }));
    // El valor actual sempre ha de ser a la llista, encara que ja no existeixi com a termini configurat
    if (valorActual && !elements.some((e) => e.tipus === 'opcio' && e.valor === valorActual)) {
        elements.unshift({ tipus: 'opcio', valor: valorActual, text: valorActual, detall: valorActual });
    }
    return [{ tipus: 'opcio', valor: '', text: '<cap>' }, ...elements];
};

const TerminiField = ({ element }: EntryProps) => {
    const modeling = useService('modeling');
    const valor: string = getTermini(element.businessObject)?.codi || '';
    // Desplegable propi en lloc del select del plafó: dins l'IDE la llista d'un select natiu queda tallada
    return Desplegable({
        id: 'helium-termini-codi',
        label: 'Termini',
        valor,
        elements: elementsTerminis(valor),
        onChange: (value: string) => assignarTermini(element, modeling, value),
    });
};

/** Grup «Termini» del plafó de propietats de la tasca d'usuari, amb el desplegable de terminis configurats. */
export const createTerminiPropertiesGroup = () => ({
    id: 'helium-termini',
    label: 'Termini',
    entries: [
        {
            id: 'helium-termini-codi',
            component: TerminiField,
            isEdited: isSelectEntryEdited,
        },
    ],
});
