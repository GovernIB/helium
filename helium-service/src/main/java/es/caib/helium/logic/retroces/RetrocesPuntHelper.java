package es.caib.helium.logic.retroces;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import es.caib.helium.commons.dto.RegistreComparacioDto;
import es.caib.helium.commons.dto.RegistreComparacioDto.Moment;
import es.caib.helium.commons.dto.RetrocesPuntDto;
import es.caib.helium.commons.exception.ValidacioException;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.AuditoriaAccio;
import es.caib.helium.persistence.entity.RetrocesOperacio;
import es.caib.helium.persistence.entity.RetrocesPunt;
import es.caib.helium.persistence.repository.AuditoriaAccioRepository;
import es.caib.helium.persistence.repository.RetrocesOperacioRepository;
import es.caib.helium.persistence.repository.RetrocesPuntRepository;

/**
 * Punts de retrocés amb nom i moments del comparador d'estat.
 * <ul>
 * <li>Un punt marcat per un usuari és l'estat actual: s'ancora <i>després</i> de la darrera operació de
 * l'expedient. Un punt marcat per un handler ({@link RetrocesHelper#marcarPunt}) s'ancora <i>abans</i> de l'operació
 * on s'executa.</li>
 * <li>Tornar a un punt és un retrocés temporal des de la primera operació amb informació de retrocés posterior al
 * punt (la mateixa previsualització i les mateixes regles).</li>
 * <li>Els moments del comparador són l'inici, després de cada operació, cada punt i ara.</li>
 * </ul>
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class RetrocesPuntHelper {

	public static final int NOM_MAX = 255;

	@Autowired
	private RetrocesPuntRepository retrocesPuntRepository;
	@Autowired
	private RetrocesOperacioRepository retrocesOperacioRepository;
	@Autowired
	private AuditoriaAccioRepository auditoriaAccioRepository;
	@Autowired
	private RetrocesExecucioHelper retrocesExecucioHelper;

	/** Punt amb l'estat actual de l'expedient (després de la darrera operació). */
	public RetrocesPuntDto crear(Expedient expedient, String nom) {
		String net = validarNom(nom);
		List<AuditoriaAccio> operacions = auditoriaAccioRepository.findOperacionsPerData(expedient.getId());
		if (operacions.isEmpty()) {
			throw new ValidacioException("L'expedient no té cap operació a l'auditoria on ancorar el punt.");
		}
		AuditoriaAccio darrera = operacions.get(operacions.size() - 1);
		RetrocesPunt punt = new RetrocesPunt();
		punt.setExpedientId(expedient.getId());
		punt.setAccioId(darrera.getId());
		punt.setAbans(false);
		punt.setNom(net);
		punt.setUsuari(RetrocesHelper.usuariActual());
		punt.setData(new Date());
		punt.setOrigen(RetrocesPunt.Origen.USUARI);
		punt = retrocesPuntRepository.save(punt);
		return toDto(punt, Map.of(darrera.getId(), darrera), retrocesOperacioRepository.findByExpedientIdPerData(expedient.getId()));
	}

	public static String validarNom(String nom) {
		String net = nom != null ? nom.trim() : "";
		if (net.isEmpty()) {
			throw new ValidacioException("El punt de retrocés ha de tenir nom.");
		}
		return net.length() > NOM_MAX ? net.substring(0, NOM_MAX) : net;
	}

	public void esborrar(Expedient expedient, Long puntId) {
		RetrocesPunt punt = punt(expedient, puntId);
		retrocesPuntRepository.delete(punt);
	}

	/** Punts de l'expedient, del més antic al més recent, amb l'operació des d'on s'hi torna. */
	public List<RetrocesPuntDto> llistar(Expedient expedient) {
		Map<Long, AuditoriaAccio> logs = new HashMap<>();
		for (AuditoriaAccio log : auditoriaAccioRepository.findOperacionsPerData(expedient.getId())) {
			logs.put(log.getId(), log);
		}
		List<RetrocesOperacio> operacions = retrocesOperacioRepository.findByExpedientIdPerData(expedient.getId());
		List<RetrocesPuntDto> punts = new ArrayList<>();
		for (RetrocesPunt punt : retrocesPuntRepository.findByExpedientIdOrderByDataAscIdAsc(expedient.getId())) {
			punts.add(toDto(punt, logs, operacions));
		}
		return punts;
	}

	/** Operació des de la qual es fa el retrocés temporal per tornar al punt. */
	public Long operacioRetroces(Expedient expedient, Long puntId) {
		RetrocesPunt punt = punt(expedient, puntId);
		AuditoriaAccio log = auditoriaAccioRepository.findById(punt.getAccioId()).orElse(null);
		RetrocesPuntDto dto = toDto(
				punt,
				log != null ? Map.of(log.getId(), log) : Map.of(),
				retrocesOperacioRepository.findByExpedientIdPerData(expedient.getId()));
		if (dto.getRetrocesAccioId() == null) {
			throw new ValidacioException(dto.getMotiu());
		}
		return dto.getRetrocesAccioId();
	}

	/**
	 * Compara l'estat de l'expedient entre dos moments ({@code inici}, {@code op:<accioId>}, {@code punt:<id>},
	 * {@code ara}). Si el primer és posterior al segon, s'intercanvien.
	 */
	public RegistreComparacioDto comparar(Expedient expedient, String des, String fins) {
		List<Moment> moments = moments(expedient);
		String clauDes = des != null && !des.isEmpty() ? des : "inici";
		String clauFins = fins != null && !fins.isEmpty() ? fins : "ara";
		int posDes = posicio(moments, clauDes);
		int posFins = posicio(moments, clauFins);
		if (posDes > posFins) {
			String tmp = clauDes;
			clauDes = clauFins;
			clauFins = tmp;
		}
		RegistreComparacioDto comparacio = retrocesExecucioHelper.comparar(
				expedient,
				tall(expedient, clauDes, true),
				tall(expedient, clauFins, false));
		comparacio.setMoments(moments);
		comparacio.setDes(clauDes);
		comparacio.setFins(clauFins);
		return comparacio;
	}

	/** Inici, una entrada per operació i per punt (per data) i ara. */
	public List<Moment> moments(Expedient expedient) {
		List<AuditoriaAccio> operacions = auditoriaAccioRepository.findOperacionsPerData(expedient.getId());
		Map<Long, List<RetrocesPunt>> abans = new HashMap<>();
		Map<Long, List<RetrocesPunt>> despres = new HashMap<>();
		for (RetrocesPunt punt : retrocesPuntRepository.findByExpedientIdOrderByDataAscIdAsc(expedient.getId())) {
			(punt.isAbans() ? abans : despres).computeIfAbsent(punt.getAccioId(), id -> new ArrayList<>()).add(punt);
		}
		List<Moment> moments = new ArrayList<>();
		Moment inici = new Moment();
		inici.setClau("inici");
		inici.setTipus(Moment.Tipus.INICI);
		moments.add(inici);
		for (AuditoriaAccio log : operacions) {
			for (RetrocesPunt punt : abans.getOrDefault(log.getId(), List.of())) {
				moments.add(moment(punt, log));
			}
			Moment moment = new Moment();
			moment.setClau("op:" + log.getId());
			moment.setTipus(Moment.Tipus.OPERACIO);
			moment.setData(log.getData());
			moment.setUsuari(log.getUsuari());
			moment.setAccioTipus(log.getAccioTipus() != null ? log.getAccioTipus().name() : null);
			moments.add(moment);
			for (RetrocesPunt punt : despres.getOrDefault(log.getId(), List.of())) {
				moments.add(moment(punt, log));
			}
		}
		Moment ara = new Moment();
		ara.setClau("ara");
		ara.setTipus(Moment.Tipus.ARA);
		moments.add(ara);
		return moments;
	}

	private static Moment moment(RetrocesPunt punt, AuditoriaAccio log) {
		Moment moment = new Moment();
		moment.setClau("punt:" + punt.getId());
		moment.setTipus(Moment.Tipus.PUNT);
		moment.setData(log.getData());
		moment.setUsuari(punt.getUsuari());
		moment.setNom(punt.getNom());
		moment.setAbans(punt.isAbans());
		return moment;
	}

	private static int posicio(List<Moment> moments, String clau) {
		for (int i = 0; i < moments.size(); i++) {
			if (moments.get(i).getClau().equals(clau)) {
				return i;
			}
		}
		throw new ValidacioException("Moment desconegut: " + clau);
	}

	/** Tall d'un moment; null per a l'inici (primer) o ara (segon). */
	private RetrocesExecucioHelper.Tall tall(Expedient expedient, String clau, boolean primer) {
		if ("inici".equals(clau) || "ara".equals(clau)) {
			if ("ara".equals(clau) && primer) {
				return new RetrocesExecucioHelper.Tall(new Date(Long.MAX_VALUE), true);
			}
			if ("inici".equals(clau) && !primer) {
				return new RetrocesExecucioHelper.Tall(new Date(Long.MIN_VALUE), false);
			}
			return null;
		}
		Long accioId;
		boolean inclou;
		if (clau.startsWith("op:")) {
			accioId = Long.valueOf(clau.substring(3));
			inclou = true;
		} else if (clau.startsWith("punt:")) {
			RetrocesPunt punt = punt(expedient, Long.valueOf(clau.substring(5)));
			accioId = punt.getAccioId();
			inclou = !punt.isAbans();
		} else {
			throw new ValidacioException("Moment desconegut: " + clau);
		}
		AuditoriaAccio log = auditoriaAccioRepository.findById(accioId).orElse(null);
		if (log == null || log.getExpedient() == null || !expedient.getId().equals(log.getExpedient().getId())) {
			throw new ValidacioException("L'operació no és d'aquest expedient.");
		}
		return new RetrocesExecucioHelper.Tall(log.getData(), inclou);
	}

	private RetrocesPunt punt(Expedient expedient, Long puntId) {
		RetrocesPunt punt = retrocesPuntRepository.findById(puntId).orElse(null);
		if (punt == null || !expedient.getId().equals(punt.getExpedientId())) {
			throw new ValidacioException("El punt de retrocés no és d'aquest expedient.");
		}
		return punt;
	}

	private static RetrocesPuntDto toDto(RetrocesPunt punt, Map<Long, AuditoriaAccio> logs, List<RetrocesOperacio> operacions) {
		RetrocesPuntDto dto = new RetrocesPuntDto();
		dto.setId(punt.getId());
		dto.setNom(punt.getNom());
		dto.setData(punt.getData());
		dto.setUsuari(punt.getUsuari());
		dto.setOrigen(punt.getOrigen().name());
		dto.setAbans(punt.isAbans());
		dto.setAccioId(punt.getAccioId());
		AuditoriaAccio log = logs.get(punt.getAccioId());
		if (log == null) {
			dto.setMotiu("L'operació on s'ancorava el punt ja no és a l'auditoria.");
			return dto;
		}
		dto.setOperacioDescripcio(log.getAccioTipus() != null ? log.getAccioTipus().name() : null);
		dto.setOperacioData(log.getData());
		// Primera operació amb informació de retrocés que no forma part de l'estat del punt
		RetrocesExecucioHelper.Tall tall = new RetrocesExecucioHelper.Tall(log.getData(), !punt.isAbans());
		for (RetrocesOperacio operacio : operacions) {
			if (punt.isAbans() && punt.getAccioId().equals(operacio.getAccioId())) {
				dto.setRetrocesAccioId(operacio.getAccioId());
				break;
			}
			if (!tall.conte(operacio.getData()) && !punt.getAccioId().equals(operacio.getAccioId())) {
				dto.setRetrocesAccioId(operacio.getAccioId());
				break;
			}
		}
		if (dto.getRetrocesAccioId() == null) {
			dto.setMotiu("No hi ha cap operació posterior al punt amb informació de retrocés: l'expedient ja hi és "
					+ "o els canvis posteriors no es poden desfer.");
		}
		return dto;
	}
}
