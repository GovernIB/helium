package net.conselldemallorca.helium.integracio.plugins.portasignatures;

import net.conselldemallorca.helium.v3.core.api.dto.PortafirmesEstatEnum;

public class PortafirmesEstatResposta {
	private PortafirmesEstatEnum estat;
	private String rejectionReason;
	public PortafirmesEstatEnum getEstat() {
		return estat;
	}
	public void setEstat(PortafirmesEstatEnum estat) {
		this.estat = estat;
	}
	public String getRejectionReason() {
		return rejectionReason;
	}
	public void setRejectionReason(String rejectionReason) {
		this.rejectionReason = rejectionReason;
	}
	public void setEstat(int estatInt) {
		switch (estatInt) {
		case 4:
			this.estat = PortafirmesEstatEnum.SIGNAT;
			break;
		case 3:
			this.estat = PortafirmesEstatEnum.REBUTJAT;
			break;
		default:
			this.estat = PortafirmesEstatEnum.PENDENT;
		}
	}
}
