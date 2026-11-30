/**
 * Elements BPMN que Helium no admet i que es treuen del menú de canvi de tipus, l'únic lloc de l'editor des d'on es
 * poden crear (la paleta i el menú contextual no en tenen):
 *
 * - Subprocessos ad hoc (bpmn:AdHocSubProcess).
 * - Tasques de regla de negoci (bpmn:BusinessRuleTask): sense configurar, Flowable les executa amb Drools, que no hi
 *   és. Es tornaran a mostrar quan hi hagi suport de DMN (docs/proposta-business-rule-task-dmn.md).
 *
 * Les entrades del menú de bpmn-js tenen com a clau l'actionName de l'opció (replace-with-ad-hoc-subprocess,
 * replace-with-collapsed-ad-hoc-subprocess, replace-with-rule-task).
 */

const PRIORITAT = 500;

const noSuportada = (clau: string): boolean => clau.includes('ad-hoc') || clau === 'replace-with-rule-task';

class ElementsNoSuportatsMenuProvider {
    static $inject = ['popupMenu'];

    constructor(popupMenu: { registerProvider: (id: string, prioritat: number, provider: object) => void }) {
        popupMenu.registerProvider('bpmn-replace', PRIORITAT, this);
    }

    getPopupMenuEntries() {
        return (entries: Record<string, unknown>) => Object.fromEntries(
            Object.entries(entries).filter(([clau]) => !noSuportada(clau)));
    }
}

const ElementsNoSuportatsModule = {
    __init__: ['elementsNoSuportatsMenuProvider'],
    elementsNoSuportatsMenuProvider: ['type', ElementsNoSuportatsMenuProvider],
};

export default ElementsNoSuportatsModule;
