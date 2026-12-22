package es.caib.helium.commons.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Estat de la informació de retrocés i de l'auditoria per a la pantalla d'administració: darrera purga, volum i
 * configuració efectiva per tipus d'expedient.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RetrocesEstatDto implements Serializable {

	private String purgaCron;
	private String purgaNode;
	private Date purgaDataInici;
	/** Null si s'està executant. */
	private Date purgaDataFi;
	private Long purgaExpedients;
	private Long purgaOperacions;
	private Long purgaDocuments;
	private Long purgaArxivats;
	private String purgaError;
	private List<Tipus> tipus = new ArrayList<>();

	/** Si les operacions noves desen la informació de retrocés a l'emmagatzematge extern. */
	private boolean fitxersActiu;
	/** Si hi ha plugin d'emmagatzematge configurat. */
	private boolean emmagatzematgeExtern;
	/** Descripció del plugin d'emmagatzematge (per exemple, «Sistema de fitxers: /dades/helium»), o null. */
	private String emmagatzematgeDescripcio;
	/** Operacions amb la informació de retrocés a l'emmagatzematge extern. */
	private long fitxersOperacions;
	private long fitxersBytes;
	/** Fitxers referenciats, comprovats i no trobats (la comprovació s'atura passat un temps). */
	private long fitxersReferenciats;
	private long fitxersComprovats;
	private long fitxersNoTrobats;

	// Auditoria arxivada (blocs i manifests)
	/** Blocs, bytes, segments del sistema de fitxers i blocs encara sense manifest. */
	private long arxiuBlocs;
	private long arxiuBlocsBytes;
	private long arxiuSegments;
	private long arxiuBlocsSenseManifest;
	/** Si els blocs nous van al sistema de fitxers (si no, a la base de dades). */
	private boolean arxiuFitxers;
	private long manifests;
	private long manifestsSenseSignar;
	private boolean manifestSignar;
	private java.util.Date manifestDarrerDia;
	private String manifestDarrerError;

	// Integritat de l'auditoria (segellat encadenat)
	/** Hi ha una clau HMAC configurada a les propietats (si no, els segells són SHA-256 sense clau). */
	private boolean segellClau;
	private long segellFilesPendents;
	private long segellCadenes;
	private long segellCadenesPendentsVerificar;
	private long segellCadenesAmbErrors;
	private String segellNode;
	private Date segellDataInici;
	private Date segellDataFi;
	/** Files segellades a la darrera execució. */
	private Long segellFiles;
	/** Cadenes verificades a la darrera execució. */
	private Long segellVerificades;
	/** Cadenes amb errors trobades a la darrera execució. */
	private Long segellIncidencies;
	private String segellError;
	private int reverificarDies;
	/** Cadenes amb errors de verificació (les més recents). */
	private List<AuditoriaVerificacioDto> segellErrors = new ArrayList<>();

	@Getter
	@Setter
	public static class Tipus implements Serializable {
		private Long id;
		private String codi;
		private String nom;
		/** Retrocés actiu (marca del tipus i paràmetre global). */
		private boolean actiu;
		private long operacions;
		private long bytes;
		private int purgaDies;
		private int purgaDiesFinalitzat;
		private int purgaMaxOperacions;
		private String arxivatMode;
		private int arxivatDiesFinalitzat;
		private int degradarAnys;
		private int purgaAnys;
		/** Registre de consultes actiu. */
		private boolean consultes;
		private int consultesPurgaDies;
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
