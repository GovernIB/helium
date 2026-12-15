export interface HandlerParametreDto {
    nom: string;
    codi: string;
    obligatori: boolean;
    param: string | null;
    paramDesc: string | null;
}

export interface HandlerDto {
    classe: string;
    nom: string;
    descripcio?: string;
    parametres?: HandlerParametreDto[];
    agrupacio?: string;
    /** Què passa en retrocedir: RETROCEDIBLE, SENSE_EFECTES_EXTERNS, NO_RETROCEDIBLE o res (no ho declara). */
    retroces?: string | null;
}

let cachedHandlers: HandlerDto[] = [];
let fetchPromise: Promise<HandlerDto[]> | null = null;

export async function fetchHandlers(): Promise<HandlerDto[]> {
    if (fetchPromise) {
        return fetchPromise;
    }
    // Sense la query ni el hash (p. ex. ?pipellaActiva=editor): si no, la URL dels handlers no seria vàlida
    const base = location.origin + location.pathname;
    const url = base.replace(/\/editor\/?$/, '').replace(/\/new\/?$/, '') + '/handlers';
    fetchPromise = fetch(url)
        .then((response) => {
            if (!response.ok) {
                throw new Error(`Error fetching handlers: ${response.status}`);
            }
            return response.json();
        })
        .then((data: HandlerDto[]) => {
            cachedHandlers = data;
            return data;
        })
        .catch((error) => {
            console.error('Error fetching handlers:', error);
            fetchPromise = null;
            return [];
        });
    return fetchPromise;
}

export function getHandlersSync(): HandlerDto[] {
    return cachedHandlers;
}

/** Catàleg de handlers que no ve del servidor (p. ex. el que envia l'IDE). */
export function establirHandlers(handlers: HandlerDto[]): void {
    cachedHandlers = handlers;
    fetchPromise = Promise.resolve(handlers);
}
