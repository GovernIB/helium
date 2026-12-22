package es.caib.helium.integracio.plugins.emmagatzematge;

/**
 * Emmagatzematge fora de la base de dades del contingut de Helium: informació de retrocés, auditoria arxivada (blocs i
 * manifests) i, si l'abast ho indica, el contingut dels documents dels expedients.
 *
 * <p>Helium decideix les rutes (relatives, amb {@code /}, per exemple
 * {@code retroces/<entorn>/<tipus>/<expedient>/202612-node1.pack}) i el format del que hi desa (capçaleres, hashos,
 * compressió); el plugin només guarda i retorna bytes. Una implementació pot traduir les rutes a claus d'un servei
 * d'objectes, a fitxers, etc.</p>
 *
 * <p>Requisits:</p>
 * <ul>
 * <li>{@link #desar}: el contingut d'una ruta no es modifica mai un cop desat (Helium sempre fa servir rutes noves);
 * l'escriptura ha de ser atòmica (o tot o res).</li>
 * <li>{@link #afegir}: afegeix al final i retorna la posició on comença el que s'ha afegit; ha de ser durable en
 * retornar (Helium hi apunta des de la base de dades) i segura amb diversos fils del mateix node. Les rutes on
 * s'afegeix porten el nom del node, de manera que dos nodes no afegeixen mai a la mateixa.</li>
 * <li>{@link #llegir(String, long, int)}: retorna exactament els bytes demanats d'una ruta on s'ha afegit.</li>
 * </ul>
 * <p>Si una ruta no existeix, les lectures llancen {@link ContingutNoTrobatException}; qualsevol altre error,
 * {@link EmmagatzematgeException}.</p>
 *
 * <p>La classe es configura amb la propietat {@code es.caib.helium.plugin.emmagatzematge.class} i rep les propietats
 * amb el prefix {@code es.caib.helium.plugin.emmagatzematge.} pel constructor
 * {@code (String prefix, java.util.Properties propietats)}.</p>
 */
public interface EmmagatzematgePlugin {

	/** Desa el contingut a la ruta (nova). */
	void desar(String ruta, byte[] contingut);

	/** Afegeix el contingut al final de la ruta (la crea si no existeix) i retorna la posició on comença. */
	long afegir(String ruta, byte[] contingut);

	/** Contingut sencer de la ruta. */
	byte[] llegir(String ruta);

	/** {@code longitud} bytes de la ruta a partir de {@code posicio}. */
	byte[] llegir(String ruta, long posicio, int longitud);

	/** Si la ruta existeix. */
	boolean existeix(String ruta);

	/** Esborra la ruta, si existeix. */
	void esborrar(String ruta);

	/** Descripció per a la pantalla d'administració (per exemple, «Sistema de fitxers: /dades/helium»). */
	String getDescripcio();

}
