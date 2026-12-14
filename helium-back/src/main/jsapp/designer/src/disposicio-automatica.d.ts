// Tipus mínims de les llibreries que fa servir helium/disposicioAutomatica.ts (no en porten de propis).
declare module 'bpmn-moddle' {
    export class BpmnModdle {
        constructor(paquets?: Record<string, unknown>);
        fromXML(xml: string, tipus?: string): Promise<{ rootElement: unknown; warnings: unknown[] }>;
        toXML(element: unknown, opcions?: { format?: boolean }): Promise<{ xml: string }>;
    }
}

declare module 'bpmn-auto-layout' {
    export function layoutProcess(xml: string): Promise<string>;
}
