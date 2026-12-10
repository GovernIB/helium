// Copia el visor BPMN precompilat de bpmn-js (UMD, global BpmnJS) i els seus estils a dist/visor-bpmn: el fa servir la
// modal "Flux" de la pestanya Registre (webapp/js/helium.registreFlux.js), una pàgina JSP fora del dissenyador.
import { cpSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const arrel = join(dirname(fileURLToPath(import.meta.url)), '..');
const origen = join(arrel, 'node_modules', 'bpmn-js', 'dist');
const desti = join(arrel, 'dist', 'visor-bpmn');

mkdirSync(desti, { recursive: true });
cpSync(join(origen, 'bpmn-navigated-viewer.production.min.js'), join(desti, 'bpmn-navigated-viewer.production.min.js'));
for (const element of ['diagram-js.css', 'bpmn-js.css', 'bpmn-font']) {
	cpSync(join(origen, 'assets', element), join(desti, element), { recursive: true });
}
console.log('Visor BPMN copiat a ' + desti);
