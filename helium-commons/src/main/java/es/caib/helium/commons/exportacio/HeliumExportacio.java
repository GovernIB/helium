package es.caib.helium.commons.exportacio;

import es.caib.helium.commons.constants.ExportacioTipusEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@AllArgsConstructor
public abstract class HeliumExportacio implements Serializable {
	private ExportacioTipusEnum exportacioTipus;
	private String versio;
}
