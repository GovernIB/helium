package es.caib.helium.commons.exportacio;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * DTO amb informació d'un recurs per exportar
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RecursExportacio implements Serializable {
	private String nom;
	private boolean classe;
	private boolean handler;
	private byte[] contingut;
}
