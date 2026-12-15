/**
 * Editor Monaco per al camp "Script" de les tasques de script (bpmn:scriptTask), el mateix que fan servir els camps
 * d'script de les pantalles de Helium (webapp/js/helium.scriptEditor.js): autocompletat de heliumApi i validació al
 * servidor (context 'tasca': una variable no declarada és un avís, pot ser una dada de l'expedient).
 *
 * El textarea del panell de propietats (entrada helium-script de FlowablePropertiesProviderModule) es manté amagat: l'editor hi escriu i hi envia un esdeveniment 'input', i
 * el panell desa el valor com si s'hagués escrit. Si el valor canvia per fora (desfer, un altre element), l'editor el
 * torna a llegir. Dins l'IDE, o si la pàgina no carrega helium.scriptEditor.js, es queda el textarea.
 */

type JQueryLike = (el: Element) => { data: (clau: string) => unknown };

declare global {
    interface Window {
        heliumScriptEditor?: (textarea: Element, opcions: Record<string, unknown>) => void;
        jQuery?: JQueryLike;
    }
}

const SELECTOR = 'textarea#bio-properties-panel-helium-script';

function sincronitzar() {
    const $ = window.jQuery;
    if (!$) {
        return;
    }
    document.querySelectorAll(SELECTOR).forEach((textarea) => {
        const funcio = $(textarea).data('script-editor-sincronitzar');
        if (typeof funcio === 'function') {
            funcio();
        }
    });
}

function aplicar() {
    if (!window.heliumScriptEditor) {
        return;
    }
    document.querySelectorAll(SELECTOR).forEach((textarea) => {
        // heliumScriptEditor ignora els textareas que ja tenen editor
        window.heliumScriptEditor!(textarea, { context: 'tasca', alcada: 260 });
    });
    sincronitzar();
}

/** Activa l'editor per als scripts del panell de propietats. */
export function activarEditorScripts(eventBus: { on: (event: string, callback: () => void) => void }) {
    if (!window.heliumScriptEditor) {
        return;
    }
    let pendent = false;
    const programar = () => {
        if (pendent) {
            return;
        }
        pendent = true;
        requestAnimationFrame(() => {
            pendent = false;
            aplicar();
        });
    };
    new MutationObserver(programar).observe(document.body, { childList: true, subtree: true });
    for (const event of ['selection.changed', 'commandStack.changed', 'propertiesPanel.updated']) {
        eventBus.on(event, programar);
    }
    programar();
}
