/**
 * Lupa del diagrama: mentre és activa, un cercle que segueix el cursor mostra ampliat el que hi ha al voltant, per
 * poder llegir els textos dels nodes i les transicions amb el diagrama allunyat. És una còpia de l'SVG del canvas
 * (es refà quan el diagrama o la selecció canvien) amb una transformació pròpia; no captura el ratolí, de manera que el diagrama es
 * pot continuar editant. El fons és translúcid: a sota s'hi veu el diagrama a mida real, per situar el que s'amplia.
 */

/** Diàmetre de la lupa, en píxels. */
const MIDA = 280;
/** Augment respecte del zoom actual; mai per sota de l'escala real (1), on els textos ja es llegeixen. */
const AUGMENT = 2.5;
const ESCALA_MINIMA = 1.2;

type Viewbox = { x: number; y: number; scale: number };
type Modeler = { get<T = unknown>(nom: string): T };
type EventBus = { on(event: string, cb: () => void): void; off(event: string, cb: () => void): void };

export function activarLupa(modeler: Modeler): () => void {
    const canvas = modeler.get<{ getContainer(): HTMLElement; viewbox(): Viewbox }>('canvas');
    const eventBus = modeler.get<EventBus>('eventBus');
    const contenidor = canvas.getContainer();
    const svgOriginal = contenidor.querySelector('svg');
    if (!svgOriginal) {
        return () => undefined;
    }

    const lupa = document.createElement('div');
    lupa.className = 'helium-lupa';
    lupa.style.width = lupa.style.height = MIDA + 'px';
    contenidor.appendChild(lupa);
    contenidor.classList.add('helium-lupa-activa');

    let viewport: SVGGElement | null = null;
    let ultim: { x: number; y: number } | null = null;

    const copiar = () => {
        const copia = svgOriginal.cloneNode(true) as SVGSVGElement;
        copia.removeAttribute('id');
        copia.setAttribute('width', String(MIDA));
        copia.setAttribute('height', String(MIDA));
        // Es conserven els contorns de selecció; es treuen les nanses d'edició i les zones de clic (.djs-hit tenen
        // pointer-events propis: capturarien els clics, que han d'arribar al diagrama real de sota)
        copia.querySelectorAll('.djs-hit, .djs-bendpoints, .djs-segment-dragger, .djs-resizer').forEach((e) => e.remove());
        copia.setAttribute('aria-hidden', 'true');
        viewport = copia.querySelector('.viewport');
        lupa.replaceChildren(copia);
        if (ultim) {
            situar(ultim.x, ultim.y);
        }
    };

    const situar = (x: number, y: number) => {
        ultim = { x, y };
        const vb = canvas.viewbox();
        const escala = Math.max(vb.scale * AUGMENT, ESCALA_MINIMA);
        // Punt del diagrama sota el cursor, al centre de la lupa
        const px = vb.x + x / vb.scale;
        const py = vb.y + y / vb.scale;
        viewport?.setAttribute('transform',
            `matrix(${escala} 0 0 ${escala} ${MIDA / 2 - px * escala} ${MIDA / 2 - py * escala})`);
        lupa.style.left = x - MIDA / 2 + 'px';
        lupa.style.top = y - MIDA / 2 + 'px';
    };

    const moure = (event: MouseEvent) => {
        const rect = contenidor.getBoundingClientRect();
        const x = event.clientX - rect.left;
        const y = event.clientY - rect.top;
        const dins = x >= 0 && y >= 0 && x <= rect.width && y <= rect.height;
        lupa.style.display = dins ? 'block' : 'none';
        if (dins) {
            situar(x, y);
        }
    };
    const sortir = () => {
        lupa.style.display = 'none';
    };

    let pendent = 0;
    const canviat = () => {
        // Un sol refresc per fotograma, encara que arribin molts canvis seguits
        if (!pendent) {
            pendent = requestAnimationFrame(() => {
                pendent = 0;
                copiar();
            });
        }
    };

    // En desplaçar o fer zoom n'hi ha prou de recalcular la transformació
    const reposicionar = () => {
        if (ultim) {
            situar(ultim.x, ultim.y);
        }
    };

    copiar();
    lupa.style.display = 'none';
    contenidor.addEventListener('mousemove', moure);
    contenidor.addEventListener('mouseleave', sortir);
    eventBus.on('elements.changed', canviat);
    eventBus.on('import.done', canviat);
    eventBus.on('selection.changed', canviat);
    eventBus.on('element.marker.changed', canviat);
    eventBus.on('canvas.viewbox.changed', reposicionar);

    return () => {
        cancelAnimationFrame(pendent);
        contenidor.removeEventListener('mousemove', moure);
        contenidor.removeEventListener('mouseleave', sortir);
        eventBus.off('elements.changed', canviat);
        eventBus.off('import.done', canviat);
        eventBus.off('selection.changed', canviat);
        eventBus.off('element.marker.changed', canviat);
        eventBus.off('canvas.viewbox.changed', reposicionar);
        contenidor.classList.remove('helium-lupa-activa');
        lupa.remove();
    };
}
