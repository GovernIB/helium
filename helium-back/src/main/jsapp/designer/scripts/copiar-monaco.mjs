// Copia l'editor Monaco precompilat (AMD) a dist/monaco/vs: el fan servir els editors d'scripts Groovy de les
// pantalles JSP (webapp/js/helium.scriptEditor.js). Només el nucli i el ressaltat de Java (el més proper a Groovy).
import { cpSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const arrel = join(dirname(fileURLToPath(import.meta.url)), '..');
const origen = join(arrel, 'node_modules', 'monaco-editor', 'min', 'vs');
const desti = join(arrel, 'dist', 'monaco', 'vs');

mkdirSync(desti, { recursive: true });
for (const element of ['loader.js', 'base', 'editor', join('basic-languages', 'java')]) {
	cpSync(join(origen, element), join(desti, element), { recursive: true });
}
console.log('Monaco copiat a ' + desti);
