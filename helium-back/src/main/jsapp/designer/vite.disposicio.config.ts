import { defineConfig } from "vite";

// Empaqueta la disposició automàtica (src/helium/disposicioAutomatica.ts) com a script clàssic amb la global
// HeliumDisposicio, al costat del visor de bpmn-js (dist/visor-bpmn): el fa servir la modal "Flux" de la pestanya
// Registre (webapp/js/helium.registreFlux.js), que no passa per Vite.
export default defineConfig({
    build: {
        outDir: 'dist/visor-bpmn',
        emptyOutDir: false,
        copyPublicDir: false,
        lib: {
            entry: 'src/helium/disposicioAutomatica.ts',
            name: 'HeliumDisposicio',
            formats: ['iife'],
            fileName: () => 'disposicio-automatica.js'
        }
    }
});
