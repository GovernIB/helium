import { h } from '@bpmn-io/properties-panel/preact';
import { is } from 'bpmn-js/lib/util/ModelUtil';

/**
 * Ajuda de l'activitat de crida i del subprocés: en quina instància de procés s'executen i quin és l'àmbit de les
 * dades de l'expedient i de les variables del motor.
 *
 * - Les dades de l'expedient (ExpedientDades) són per instància de procés: les llegeixen i escriuen els formularis,
 *   els handlers (HeliumApi) i les expressions (HeliumDadesELResolver) de la instància on s'executen.
 * - Les variables del motor (Flowable) són per execució: la variable d'element i loopCounter d'una multiinstància són
 *   locals de cada iteració. A les expressions es resolen abans que les dades de l'expedient.
 *
 * Ha de ser coherent amb HeliumCallActivityBehavior (les expressions de les entrades s'avaluen a l'execució de
 * l'activitat de crida, per tant hi és la variable d'element d'una multiinstància).
 */

type BpmnElement = {
    businessObject: { triggeredByEvent?: boolean };
};

type Ajuda = {
    resum: string;
    punts: string[];
};

const AJUDA_CRIDA: Ajuda = {
    resum: "Crea una instància de procés nova (el subprocés), filla de la d'aquest procés i del mateix expedient.",
    punts: [
        "Dades de l'expedient: cada instància té les seves. El subprocés no veu les dades d'aquest procés, ni aquest "
            + "procés les del subprocés. Les tasques, els handlers i les expressions del subprocés treballen amb les "
            + "dades del subprocés.",
        "Per passar dades, usa les dades d'entrada (es copien quan el subprocés comença) i de sortida (es copien "
            + "quan acaba, abans que aquest procés continuï).",
        "« Heretar les variables » només copia les variables del motor (Flowable), no les dades de l'expedient.",
        "Multiinstància: cada iteració crea un subprocés propi, amb les seves dades. Amb una entrada de tipus "
            + "expressió que usi la variable d'element (p. ex. ${element}), cada subprocés rep el seu element. Les "
            + "sortides de totes les iteracions van a la mateixa dada d'aquest procés: la darrera que acaba guanya.",
    ],
};

const AJUDA_SUBPROCES: Ajuda = {
    resum: "S'executa dins la mateixa instància de procés que el procés que el conté: no en crea cap de nova.",
    punts: [
        "Dades de l'expedient: són les mateixes que les del procés. Les tasques, els handlers i les expressions de "
            + "dins el subprocés les llegeixen i les escriuen directament, i per això no té dades d'entrada ni de "
            + "sortida.",
        "Multiinstància: totes les iteracions comparteixen les mateixes dades de l'expedient. Si diverses iteracions "
            + "escriuen la mateixa dada, la darrera guanya. Les variables del motor de la multiinstància (la variable "
            + "d'element, loopCounter) sí que són pròpies de cada iteració.",
        "Si cada iteració necessita dades pròpies, usa una activitat de crida a un procés separat.",
    ],
};

const AJUDA_SUBPROCES_ESDEVENIMENT: Ajuda = {
    resum: "S'inicia quan es produeix l'esdeveniment del seu inici, dins la mateixa instància de procés que el procés "
        + "que el conté: no en crea cap de nova.",
    punts: [
        "Dades de l'expedient: són les mateixes que les del procés. Les tasques, els handlers i les expressions de "
            + "dins el subprocés les llegeixen i les escriuen directament.",
    ],
};

const ajudaDe = (element: BpmnElement): Ajuda | undefined => {
    if (is(element, 'bpmn:CallActivity')) {
        return AJUDA_CRIDA;
    }
    if (is(element, 'bpmn:SubProcess')) {
        return element.businessObject.triggeredByEvent ? AJUDA_SUBPROCES_ESDEVENIMENT : AJUDA_SUBPROCES;
    }
    return undefined;
};

const AjudaAmbit = ({ element }: { element: BpmnElement; id: string }) => {
    const ajuda = ajudaDe(element);
    if (!ajuda) {
        return null;
    }
    return h('div', { class: 'helium-ajuda bio-properties-panel-description' },
        h('p', null, ajuda.resum),
        h('ul', null, ajuda.punts.map((punt, i) => h('li', { key: i }, punt))));
};

/** Indica si l'element té ajuda d'àmbit (activitat de crida o subprocés). */
export const teAjudaAmbit = (element: BpmnElement): boolean => ajudaDe(element) !== undefined;

/** Grup plegable "Instància de procés i dades" amb l'ajuda de l'element. */
export const createAjudaAmbitGroup = () => ({
    id: 'helium-ajuda-ambit',
    label: 'Instància de procés i dades',
    entries: [
        {
            id: 'helium-ajuda-ambit-text',
            component: AjudaAmbit,
        },
    ],
});
