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
	private String purgaError;
	private List<Tipus> tipus = new ArrayList<>();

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
		private static final long serialVersionUID = 1L;
	}

	private static final long serialVersionUID = 1L;
}
