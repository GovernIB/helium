package es.caib.helium.back.command;

import java.io.Serializable;
import java.util.Date;

import es.caib.helium.commons.dto.AuditoriaFiltreDto;
import es.caib.helium.commons.dto.ExpedientLogCategoriaEnumDto;
import es.caib.helium.commons.dto.OrigenOperacioEnumDto;
import lombok.Getter;
import lombok.Setter;

/**
 * Filtre de la pantalla d'auditoria transversal.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class AuditoriaFiltreCommand implements Serializable {

	private Long expedientTipusId;
	private String usuari;
	private String expedientNumero;
	private ExpedientLogCategoriaEnumDto categoria;
	private OrigenOperacioEnumDto origen;
	private String resultat;
	private Date dataInici;
	private Date dataFi;
	/** Inclou també les accions niades dins les operacions. */
	private boolean ambAccions;

	public AuditoriaFiltreDto toDto() {
		AuditoriaFiltreDto dto = new AuditoriaFiltreDto();
		dto.setExpedientTipusId(expedientTipusId);
		dto.setUsuari(usuari);
		dto.setExpedientNumero(expedientNumero);
		dto.setCategoria(categoria);
		dto.setOrigen(origen);
		dto.setResultat(resultat != null && !resultat.isEmpty() ? resultat : null);
		dto.setDataInici(dataInici);
		dto.setDataFi(dataFi);
		dto.setNomesOperacions(!ambAccions);
		return dto;
	}

	private static final long serialVersionUID = 1L;
}
