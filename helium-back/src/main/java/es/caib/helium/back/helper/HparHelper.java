package es.caib.helium.back.helper;

import es.caib.helium.commons.constants.ExportacioTipusEnum;
import es.caib.helium.commons.dto.DefinicioProcesDto;
import es.caib.helium.commons.exportacio.DefinicioProcesExportacio;
import es.caib.helium.commons.exportacio.ExpedientTipusExportacio;
import es.caib.helium.commons.exportacio.RecursExportacio;
import org.springframework.boot.json.JsonParserFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public abstract class HparHelper {
	public static ExpedientTipusExportacio getExportacioFromHpar(byte[] bytes) throws IOException {
		Map<String, byte[]> entrades = new LinkedHashMap<String, byte[]>();
		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (!entry.isDirectory()) {
					ByteArrayOutputStream bos = new ByteArrayOutputStream();
					zis.transferTo(bos);
					entrades.put(entry.getName(), bos.toByteArray());
				}
			}
		}

		String nomManifest = null;
		if (entrades.containsKey("helium.json")) {
			nomManifest = "helium.json";
		} else {
			for (String nom : entrades.keySet()) {
				if (nom.endsWith(".json")) {
					nomManifest = nom;
					break;
				}
			}
		}
		if (nomManifest == null) {
			return null;
		}

		Map<String, Object> heliumJson = JsonParserFactory.getJsonParser().parseMap(
			new String(entrades.get(nomManifest), StandardCharsets.UTF_8));
		String codi = getText(heliumJson.get("expedientTipus"));
		if (codi == null) {
			return null;
		}
		String versio = getText(heliumJson.get("plugin"));

		ExpedientTipusExportacio exportacio = new ExpedientTipusExportacio(
			ExportacioTipusEnum.EXPEDIENT_TIPUS,
			versio);
		exportacio.setCodi(codi);
		exportacio.setNom(codi);

		Object processosJson = heliumJson.get("processos");
		if (processosJson instanceof List) {
			for (Object procesJson : (List<?>) processosJson) {
				if (!(procesJson instanceof Map)) {
					continue;
				}
				Map<?, ?> proces = (Map<?, ?>) procesJson;
				String procesCodi = getText(proces.get("codi"));
				if (procesCodi == null) {
					continue;
				}

				DefinicioProcesExportacio definicio = new DefinicioProcesExportacio(
					ExportacioTipusEnum.DEFINICIO,
					versio);
				DefinicioProcesDto definicioDto = new DefinicioProcesDto();
				definicioDto.setBpmKey(procesCodi);
				String procesNom = getText(proces.get("nom"));
				definicioDto.setBpmName(procesNom);
				definicioDto.setEtiqueta(procesNom);
				definicioDto.setVersio(1);
				definicio.setDefinicioProcesDto(definicioDto);

				String fitxer = getText(proces.get("fitxer"));
				if (fitxer != null && entrades.containsKey(fitxer)) {
					definicio.setNomDeploy(Paths.get(fitxer).getFileName().toString());
					definicio.setContingutDeploy(entrades.get(fitxer));
					if (exportacio.getBpmProcessDefinitionKey() == null) {
						exportacio.setBpmProcessDefinitionKey(procesCodi);
					}
				}
				afegirRecursos(definicio.getRecursos(), proces.get("recursos"), entrades);
				exportacio.getDefinicions().add(definicio);
			}
		}

		afegirRecursos(exportacio.getRecursos(), heliumJson.get("recursos"), entrades);
		return exportacio;
	}

	public static DefinicioProcesExportacio getExportacioDefinicioFromHpar(byte[] bytes) throws IOException {
		Map<String, byte[]> entrades = new LinkedHashMap<String, byte[]>();
		try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				if (!entry.isDirectory()) {
					ByteArrayOutputStream bos = new ByteArrayOutputStream();
					zis.transferTo(bos);
					entrades.put(entry.getName(), bos.toByteArray());
				}
			}
		}

		String nomManifest = null;
		if (entrades.containsKey("helium.json")) {
			nomManifest = "helium.json";
		} else {
			for (String nom : entrades.keySet()) {
				if (nom.endsWith(".json")) {
					nomManifest = nom;
					break;
				}
			}
		}
		if (nomManifest == null) {
			return null;
		}

		Map<String, Object> heliumJson = JsonParserFactory.getJsonParser().parseMap(
			new String(entrades.get(nomManifest), StandardCharsets.UTF_8));
		String contingut = getText(heliumJson.get("contingut"));
		if (contingut == null || !ExportacioTipusEnum.DEFINICIO.name().equals(contingut)) {
			return null;
		}
		String versio = getText(heliumJson.get("plugin"));

		Object processosJson = heliumJson.get("processos");
		if (processosJson instanceof List) {
			for (Object procesJson : (List<?>) processosJson) {
				if (!(procesJson instanceof Map)) {
					continue;
				}
				Map<?, ?> proces = (Map<?, ?>) procesJson;
				String procesCodi = getText(proces.get("codi"));
				if (procesCodi == null) {
					continue;
				}

				DefinicioProcesExportacio definicio = new DefinicioProcesExportacio(
					ExportacioTipusEnum.DEFINICIO,
					versio);
				DefinicioProcesDto definicioDto = new DefinicioProcesDto();
				definicioDto.setBpmKey(procesCodi);
				String procesNom = getText(proces.get("nom"));
				definicioDto.setBpmName(procesNom);
				definicioDto.setEtiqueta(procesNom);
				definicioDto.setVersio(1);
				definicio.setDefinicioProcesDto(definicioDto);

				String fitxer = getText(proces.get("fitxer"));
				if (fitxer != null && entrades.containsKey(fitxer)) {
					definicio.setNomDeploy(Paths.get(fitxer).getFileName().toString());
					definicio.setContingutDeploy(entrades.get(fitxer));
				}
				afegirRecursos(definicio.getRecursos(), proces.get("recursos"), entrades);
				return definicio;
			}
		}

		return null;
	}

	public static void afegirRecursos(
		List<RecursExportacio> desti,
		Object recursosJson,
		Map<String, byte[]> entrades) {
		if (!(recursosJson instanceof Map)) {
			return;
		}
		Map<?, ?> recursos = (Map<?, ?>) recursosJson;
		String carpeta = getText(recursos.get("carpeta"));
		if (carpeta == null || carpeta.isEmpty()) {
			return;
		}
		if (!carpeta.endsWith("/")) {
			carpeta += "/";
		}

		Set<String> handlers = new HashSet<String>();
		Object llistaJson = recursos.get("llista");
		if (llistaJson instanceof List) {
			for (Object handler : (List<?>) llistaJson) {
				String nom = getText(handler);
				if (nom != null) {
					handlers.add(normalitzarNomClasse(nom));
				}
			}
		}

		for (Map.Entry<String, byte[]> entrada : entrades.entrySet()) {
			String nom = entrada.getKey();
			if (!nom.startsWith(carpeta)) {
				continue;
			}
			String nomRecurs = nom.substring(carpeta.length());
			if (nomRecurs.isEmpty()) {
				continue;
			}
			boolean classe = nomRecurs.endsWith(".class");
			RecursExportacio recurs = new RecursExportacio();
			recurs.setNom(nomRecurs);
			recurs.setClasse(classe);
			recurs.setHandler(classe && handlers.contains(normalitzarNomClasse(nomRecurs)));
			recurs.setContingut(entrada.getValue());
			desti.add(recurs);
		}
	}

	private static String normalitzarNomClasse(String nom) {
		String normalitzat = nom;
		if (normalitzat.endsWith(".class")) {
			normalitzat = normalitzat.substring(0, normalitzat.length() - ".class".length());
		}
		return normalitzat.replace('/', '.');
	}

	private static String getText(Object valor) {
		return valor != null ? valor.toString() : null;
	}


}
