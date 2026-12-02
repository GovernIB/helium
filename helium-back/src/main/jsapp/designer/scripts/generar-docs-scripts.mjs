// Genera dist/script-docs.json amb el Javadoc dels tipus que fan servir els scripts Groovy (HeliumApi i
// DadesRetroces de helium-disseny), per a la documentació de l'autocompletat de webapp/js/helium.scriptEditor.js.
// Clau: nom complet del tipus → "metode/nombreDeParametres" → {descripcio, parametres, retorn} (en Markdown).
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const arrel = join(dirname(fileURLToPath(import.meta.url)), '..');
const fonts = join(arrel, '..', '..', '..', '..', '..', 'helium-disseny', 'src', 'main', 'java');
const TIPUS = ['es.caib.helium.bpmn.api.HeliumApi', 'es.caib.helium.bpmn.handler.DadesRetroces'];

/** Javadoc a Markdown: {@code x} → `x`, {@link a.b.C#m} → `C.m`, <i>x</i> → *x*. */
function markdown(text) {
	return text
		.replace(/\{@code\s+([^}]*)\}/g, '`$1`')
		.replace(/\{@link(?:plain)?\s+([^}\s]*)(?:\s+([^}]*))?\}/g, (m, ref, etiqueta) =>
			'`' + (etiqueta || ref.replace(/^.*\.(?=[A-Z])/, '').replace(/^#/, '').replace('#', '.')) + '`')
		.replace(/<\/?i>/g, '*')
		.replace(/<\/?b>/g, '**')
		.replace(/<[^>]+>/g, '')
		.replace(/\s+/g, ' ')
		.trim();
}

/** Nombre de paràmetres d'una llista (comes fora dels genèrics). */
function nombreParametres(llista) {
	if (!llista.trim()) {
		return 0;
	}
	let nivell = 0, comes = 0;
	for (const c of llista) {
		if (c === '<') nivell++;
		else if (c === '>') nivell--;
		else if (c === ',' && nivell === 0) comes++;
	}
	return comes + 1;
}

function documentar(fitxer) {
	const font = readFileSync(fitxer, 'utf-8');
	const docs = {};
	// El comentari no pot contenir */: si no, s'allargaria fins al comentari següent (p. ex. des del de la classe)
	const patro = /\/\*\*((?:(?!\*\/)[\s\S])*)\*\/\s*(?:@\w+(?:\([^)]*\))?\s*)*(?:public\s+)?(?:default\s+)?(?:<[^>]+>\s*)?[\w<>\[\],.?\s]+?\s(\w+)\s*\(([^)]*)\)/g;
	let m;
	while ((m = patro.exec(font)) !== null) {
		const linies = m[1].split('\n').map((l) => l.replace(/^\s*\*\s?/, '')).join('\n');
		const [cos, ...etiquetes] = linies.split(/\n\s*(?=@\w)/);
		const doc = { descripcio: markdown(cos), parametres: {}, retorn: null };
		for (const etiqueta of etiquetes) {
			const param = etiqueta.match(/^@param\s+(\w+)\s+([\s\S]*)/);
			if (param) {
				doc.parametres[param[1]] = markdown(param[2]);
			}
			const retorn = etiqueta.match(/^@return\s+([\s\S]*)/);
			if (retorn) {
				doc.retorn = markdown(retorn[1]);
			}
		}
		docs[m[2] + '/' + nombreParametres(m[3])] = doc;
	}
	return docs;
}

const resultat = {};
for (const tipus of TIPUS) {
	resultat[tipus] = documentar(join(fonts, ...tipus.split('.')) + '.java');
}
mkdirSync(join(arrel, 'dist'), { recursive: true });
writeFileSync(join(arrel, 'dist', 'script-docs.json'), JSON.stringify(resultat));
console.log('Documentació dels scripts: ' + TIPUS.map((t) => t + ' (' + Object.keys(resultat[t]).length + ')').join(', '));
