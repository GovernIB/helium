package es.caib.helium.commons.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

/**
 * Comparació de l'estat d'un expedient entre dos moments, calculada a partir dels deltes de les operacions que hi
 * ha entre l'un i l'altre: per a cada variable, document o camp de l'expedient que hi ha canviat, el valor al
 * primer moment i al segon.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
public class RegistreComparacioDto {

	/** Moments que es poden triar (clau i text), del més antic al més recent. */
	private List<Moment> moments = new ArrayList<>();
	private String des;
	private String fins;
	/** Operacions entre els dos moments. */
	private int numOperacions;
	/** Canvis: valorAnterior = al primer moment, valorNou = al segon. */
	private List<RegistreCanvisDto.Canvi> canvis = new ArrayList<>();
	private List<String> avisos = new ArrayList<>();

	@Getter
	@Setter
	public static class Moment {
		public enum Tipus { INICI, OPERACIO, PUNT, ARA }
		/** {@code inici}, {@code ara}, {@code op:<accioId>} o {@code punt:<id>}. */
		private String clau;
		private Tipus tipus;
		private java.util.Date data;
		private String usuari;
		/** Operació: tipus d'acció (per mostrar-ne el nom). */
		private String accioTipus;
		/** Punt: nom; si és "abans", s'indica a {@code abans}. */
		private String nom;
		private boolean abans;
	}
}
