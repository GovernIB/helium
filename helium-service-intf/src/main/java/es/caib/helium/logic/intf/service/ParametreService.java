package es.caib.helium.logic.intf.service;

import java.util.List;
import java.util.Map;

import es.caib.helium.commons.dto.PaginaDto;
import es.caib.helium.commons.dto.PaginacioParamsDto;
import es.caib.helium.commons.dto.ParametreDto;


/**
 * Declaració dels mètodes per a la gestió de paràmetres
 * 
 * @author Limit Tecnologies <limit@limit.es>
 */
public interface ParametreService {
	
	/**Paràmetre true/false per propagar l'esborrat d'expedients quan s'esborri un tipus d'expedient**/
	public static final String APP_CONFIGURACIO_PROPAGAR_ESBORRAR_EXPEDIENTS = "app.configuracio.propagar.esborrar.expedients";
	/** Codi DIR3 de la UO arrel de l'arbre d'unitats. */
	public static final String APP_CONFIGURACIO_CODI_ARREL_UO = "app.net.caib.helium.unitats.organitzatives.arrel.codi";
	/** Data de la primera sincronització de les UO's. */
	public static final String APP_CONFIGURACIO_DATA_SINCRONITZACIO_UO = "app.net.caib.helium.unitats.organitzatives.data.sincronitzacio";
	/** Data de la darrera actualització de les UO's. */
	public static final String APP_CONFIGURACIO_DATA_ACTUALITZACIO_UO = "app.net.caib.helium.unitats.organitzatives.data.actualitzacio";
	/** Mida màxima d'un fitxer que es pot pujar. */
	public static final String APP_CONFIGURACIO_FITXER_MIDA_MAXIM = "app.configuracio.fitxer.mida.maxim";
	
	
	public ParametreDto create(ParametreDto parametre);

	public ParametreDto update(ParametreDto parametre);

	public ParametreDto delete(Long id);

	public ParametreDto findById(Long id);
	
	public ParametreDto findByCodi(String codi);
	
	public List<ParametreDto> findAll();

	public PaginaDto<ParametreDto> findPaginat(PaginacioParamsDto paginacioParams);

	public Long getMidaMaximaFitxerInBytes();

	public String getMidaMaximaFitxer();

	/**
	 * Valors globals desats dels paràmetres del retrocés i l'auditoria ({@code RetrocesParametreEnumDto}).
	 *
	 * @return nom del paràmetre → valor; els que no hi són prenen el valor per defecte.
	 */
	public Map<String, String> retrocesParametresFind();

	/**
	 * Valors per defecte dels paràmetres del retrocés i l'auditoria que no surten de l'enum: els dels que abans eren
	 * propietats del sistema i encara hi tenen valor ({@code RetrocesParametreEnumDto.isPropietatInicial}).
	 *
	 * @return nom del paràmetre → valor.
	 */
	public Map<String, String> retrocesParametresDefecte();

	/**
	 * Si hi ha emmagatzematge extern configurat (plugin d'emmagatzematge): la condició per activar
	 * {@code RETROCES_FITXERS} i per arxivar l'auditoria fora de la base de dades.
	 */
	public boolean isEmmagatzematgeExtern();

	/**
	 * Desa els valors globals dels paràmetres del retrocés i l'auditoria (buit = valor per defecte). Els canvis
	 * s'apliquen sense reiniciar, i la purga programada es reprograma si en canvia la programació.
	 *
	 * @param valors
	 *            nom del paràmetre → valor. Els paràmetres que no hi són no es modifiquen.
	 * @return els errors de validació (nom del paràmetre → tipus); si n'hi ha, no es desa res.
	 */
	public Map<String, String> retrocesParametresUpdate(Map<String, String> valors);

}
