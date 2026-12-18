package es.caib.helium.logic.intf.service;

import es.caib.helium.commons.dto.RetrocesEstatDto;
import es.caib.helium.commons.exception.ExecucioMassivaException;
import es.caib.helium.commons.exception.NoTrobatException;

/** 
 * Servei amb els mètodes per executar tasques progamades en segon pla i gestionar-les.
 */
public interface TascaProgramadaService {
	
	public void updatePeticionsAsincronesPinbal() throws ExecucioMassivaException;
	
	public void comprovarExecucionsMassives() throws NoTrobatException, ExecucioMassivaException;
		
	/** Tasca programada per comprovar les anotacions pendents de consultar periòdicament a DISTRIBUCIO. */
	public void comprovarAnotacionsPendents();
	
	/** Tasca programada per processar les anotacions pendents de processament automàtic periòdicament a DISTRIBUCIO. */
	public void processarAnotacionsAutomatiques();
	
	/** Tasca programada per sincronitzar les unitats organitzatives i els procediments de forma automàtica segons la propietat
	 * app.unitats.procediments.sync.
	 */
	public void actualitzarUnitatsIProcediments();

	/** Tasca programada per comprovar si hi ha enviment de correus no agrupats no pendents**/
	public void comprovarEmailAnotacionsNoAgrupats();
		
	/** Mètode periòdic per enviar correus agrupats de noves anotacions
	 * segons la propietat app.anotacions.emails.agrupats.chron. Per defecte a les 20h */
	public void comprovarEmailAnotacionsAgrupats();
	
	/**
	 * Mètode periòdic per migrar expedients i documents a Arxiu
	 */
	public void migrarExpedientsDocumentsArxiu();

	/** Reinicia una tasca programada. */
	void restartSchedulledTasks(String taskCodi);

	

	/** Purga la informació de retrocés segons les regles configurades (antiguitat, finalització i quota). */
	public void purgarRetroces();

	/**
	 * Purga manual de la informació de retrocés d'un tipus d'expedient (segons les regles) o de tot un expedient.
	 */
	public void purgarRetroces(Long expedientTipusId, Long expedientId);

	/** Darrera purga, volum de la informació de retrocés i configuració per tipus d'expedient. */
	public RetrocesEstatDto retrocesEstat();

	/**
	 * Segella les files noves de l'auditoria i verifica les cadenes que ho necessiten (tasca en segon pla, cada
	 * minut).
	 */
	public void segellarAuditoria();

	/** Envia a Comanda els canvis de tasques pendents (i reintenta els que han fallat). */
	public void enviarComanda();

	/** Verifica ara la integritat de l'auditoria d'una cadena (pantalla d'administració). */
	public es.caib.helium.commons.dto.AuditoriaVerificacioDto verificarCadenaAuditoria(String cadena);

	/**
	 * Verifica ara totes les cadenes de l'auditoria (pantalla d'administració), com a màxim uns minuts.
	 *
	 * @return {cadenes verificades, cadenes amb errors, 1 si no ha acabat}.
	 */
	public long[] verificarTotesCadenesAuditoria();

	/**
	 * Verifica la cadena de manifests de l'auditoria arxivada i que els blocs tenen el hash que hi consta; amb
	 * {@code llegirBlocs}, també el contingut de cada bloc (amb una durada màxima).
	 *
	 * @return els errors trobats (buit si tot és correcte).
	 */
	public java.util.List<String> verificarManifestsAuditoria(boolean llegirBlocs);
}