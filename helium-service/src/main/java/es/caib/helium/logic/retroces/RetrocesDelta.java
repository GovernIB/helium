package es.caib.helium.logic.retroces;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Valor anterior d'un element que ha canviat una operació. Es desa al BLOB de {@code hel_retroces_operacio}: els noms
 * dels camps són curts perquè n'hi pot haver molts.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class RetrocesDelta {

	public enum Tipus {
		/** Variable de l'expedient (una clau del JSON de hel_expedient_dades): {@code a} és el DadesValor en JSON. */
		DADA,
		/** Enllaç d'un document a un procés o una tasca (hel_expedient_document): {@code a} és l'id del document. */
		DOCUMENT,
		/** Metadades i contingut d'un document (hel_document_store): {@code a} és un JSON amb els camps. */
		DOCUMENT_CONTINGUT,
		/** Camp de l'expedient (títol, estat, responsable...): {@code a} és el valor en text. */
		EXPEDIENT
	}

	private Tipus t;
	/** Instància de procés. */
	private String p;
	/** Instància de tasca. */
	private String k;
	/** Codi de la variable o del document, nom del camp de l'expedient o id del document (DOCUMENT_CONTINGUT). */
	private String c;
	/** Valor anterior (vegeu el tipus). Null si no existia o si no es pot restaurar. */
	private String a;
	/** Existia abans de l'operació. */
	private boolean e;
	/** Hash del valor que va deixar l'operació (per detectar si ha canviat després). */
	private String h;
	/** No es pot restaurar: el valor anterior era massa gran o el contingut és a l'Arxiu. */
	private boolean nr;
	/** Document que va deixar l'operació (enllaços), per a la purga dels documents orfes. */
	private Long d;
	/** Versió de l'Arxiu que va deixar l'operació (DOCUMENT_CONTINGUT d'un document de l'Arxiu). */
	private String v;

	public RetrocesDelta(Tipus t, String p, String k, String c) {
		this.t = t;
		this.p = p;
		this.k = k;
		this.c = c;
	}

	@JsonIgnore
	public String getClau() {
		return clau(t, p, k, c);
	}

	public static String clau(Tipus t, String p, String k, String c) {
		return t + "|" + (p != null ? p : "") + "|" + (k != null ? k : "") + "|" + c;
	}

}
