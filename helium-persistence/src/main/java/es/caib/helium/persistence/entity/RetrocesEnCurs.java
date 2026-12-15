package es.caib.helium.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import lombok.Getter;
import lombok.Setter;

/**
 * Marca d'expedient amb un retrocés en curs: mentre s'executen les compensacions (crides externes, fora de cap
 * bloqueig de base de dades) i fins que es confirma el retrocés, no es pot tramitar l'expedient. La clau primària
 * impedeix també dos retrocessos alhora del mateix expedient (en qualsevol node). Una marca més antiga que la
 * caducitat es considera abandonada (node aturat).
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Getter
@Setter
@Entity
@Table(name = "hel_retroces_en_curs")
public class RetrocesEnCurs implements Serializable {

	@Id
	@Column(name = "expedient_id")
	private Long expedientId;

	@Column(name = "usuari", length = 255)
	private String usuari;

	@Column(name = "data_inici", nullable = false)
	@Temporal(TemporalType.TIMESTAMP)
	private Date dataInici;
}
