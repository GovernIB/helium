export interface TerminiDto {
    codi: string;
    nom: string;
}

let cachedTerminis: TerminiDto[] = [];
let fetchPromise: Promise<TerminiDto[]> | null = null;

export async function fetchTerminis(): Promise<TerminiDto[]> {
    if (fetchPromise) {
        return fetchPromise;
    }
    const url = document.URL.replace(/\/editor\/?$/, '').replace(/\/new\/?$/, '') + '/list/terminis';
    fetchPromise = fetch(url)
        .then((response) => {
            if (!response.ok) {
                throw new Error(`Error fetching terminis: ${response.status}`);
            }
            return response.json();
        })
        .then((data: TerminiDto[]) => {
            cachedTerminis = data;
            return data;
        })
        .catch((error) => {
            console.error('Error fetching terminis:', error);
            fetchPromise = null;
            return [];
        });
    return fetchPromise;
}

export function getTerminisSync(): TerminiDto[] {
    return cachedTerminis;
}

/** Terminis que no venen del servidor (p. ex. els que envia l'IDE). */
export function establirTerminis(terminis: TerminiDto[]): void {
    cachedTerminis = terminis;
    fetchPromise = Promise.resolve(terminis);
}
