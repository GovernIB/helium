/**
 *
 */
package es.caib.helium.logic.helper;


import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import javax.annotation.Resource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import es.caib.helium.commons.config.PropertyConfig;
import es.caib.helium.commons.dto.EmailTipusEnumDto;
import es.caib.helium.commons.dto.PermisDto;
import es.caib.helium.commons.dto.PersonaDto;
import es.caib.helium.commons.dto.UnitatOrganitzativaDto;
import es.caib.helium.commons.utils.GlobalProperties;
import es.caib.helium.commons.utils.MessageHelper;
import es.caib.helium.commons.utils.StringUtilsHelium;
import es.caib.helium.persistence.entity.Anotacio;
import es.caib.helium.persistence.entity.AnotacioEmail;
import es.caib.helium.persistence.entity.Expedient;
import es.caib.helium.persistence.entity.ExpedientTipus;
import es.caib.helium.persistence.entity.ExpedientTipusUnitatOrganitzativa;
import es.caib.helium.persistence.entity.Procediment;
import es.caib.helium.persistence.entity.UnitatOrganitzativa;
import es.caib.helium.persistence.entity.UsuariPreferencies;
import es.caib.helium.persistence.repository.AnotacioEmailRepository;
import es.caib.helium.persistence.repository.ProcedimentRepository;
import es.caib.helium.persistence.repository.UnitatOrganitzativaRepository;
import es.caib.helium.persistence.repository.UsuariPreferenciesRepository;


/**
 * Mètodes per a l'enviament de correus.
 *
 * @author Limit Tecnologies <limit@limit.es>
 */
@Component
public class EmailHelper {
	@Autowired
	private JavaMailSender mailSender;
	@Resource
	private MessageHelper messageHelper;
	@Resource
	private AnotacioEmailRepository anotacioEmailRepository;
	@Resource
	private UnitatOrganitzativaRepository unitatOrganitzativaRepository;
	@Resource
	private UsuariPreferenciesRepository usuariPreferenciesRepository;
	@Resource
	private ProcedimentRepository procedimentRepository;
	@Resource
	private PluginHelper pluginHelper;
	@Resource(name = "permisosHelperV3")
	private PermisosHelper permisosHelper;
	@Resource
	private UnitatOrganitzativaHelper unitatOrganitzativaHelper;

	/** Consulta els usuaris amb permís sobre l'anotació i l'expedient per usuari o rol i programa els enviaments.
	 * Per fer-ho primer cerca els pemisos sobre el tipus d'expedient o per tipus d'expedient i UO si és procediment comú.
	 * Seguidament cerca els usuaris assignats als permisos o els usuaris dels rols assignats en els permisos.
	 * Cerca en la configuració personal si estan configurats per enviar correus i s'envien els correus.
	 *
	 * @param anotacio
	 * @param expedient
	 * @param emailTipus
	 */
	public void createEmailsAnotacioToSend(
			Anotacio anotacio,
			Expedient expedient,
			EmailTipusEnumDto emailTipus) {

		// Llistat de destinataris
		List<PersonaDto> persones =
				this.findPersonesPermisAnotacio(anotacio, expedient, emailTipus);

		// Programa els correus
		if( persones != null && ! persones.isEmpty()) {
			for(PersonaDto persona: persones) {
				String usuariCodi = persona.getCodi();
				UsuariPreferencies usuariPreferencies = usuariPreferenciesRepository.findByCodi(usuariCodi);
				// Només s'envien a usuaris que ho indiquin en les preferències.
				if(usuariPreferencies != null
						&& (Boolean.TRUE.equals(usuariPreferencies.isCorreusBustia()) // Es fa equals perquè les propietats podrien ser null
							|| Boolean.TRUE.equals(usuariPreferencies.isCorreusBustiaAgrupatsDia())))
				{
					String email = usuariPreferencies.getEmailAlternatiu();
					if (email == null || "".equals(email)) {
						PersonaDto usuari =  pluginHelper.personaFindAmbCodi(usuariCodi);
						if (usuari != null) {
							email = usuari.getEmail();
						}
					}
					if (email != null) {
						AnotacioEmail anotacioEmail = new AnotacioEmail(
								anotacio,
								expedient,
								usuariCodi,
								"Helium",
								emailTipus,
								email,
								usuariPreferencies.isCorreusBustiaAgrupatsDia(),
								new Date(),
								0);
						anotacioEmailRepository.save(anotacioEmail);
					}
				}
			}
		}
	}

	/** Mètode per trobar els destinataris per avisar per email de la nova anotació.
	 *
	 * @param anotacio
	 * @param expedient
	 * @param emailTipus
	 * @return
	 */
	public List<PersonaDto> findPersonesPermisAnotacio (Anotacio anotacio, Expedient expedient, EmailTipusEnumDto emailTipus) {

		List<PersonaDto> personesAmbPermis = new ArrayList<PersonaDto>();

		ExpedientTipus expedientTipus = anotacio.getExpedientTipus();

		// Cerca els permisos sobre el tipus d'expedient
		List<PermisDto> permisos = permisosHelper.findPermisos(expedientTipus.getId(), ExpedientTipus.class);

		// Si és un procediment comú llavors cerca tots els permisos pel tipus d'expedient i la unitat organitzativa de l'anotació o les seves superiors
		if (expedientTipus.isProcedimentComu()) {

			UnitatOrganitzativa uoAnotacio =
					expedient != null && expedient.getUnitatOrganitzativa() != null?
							expedient.getUnitatOrganitzativa()
							: unitatOrganitzativaRepository.findByCodi(anotacio.getEntitatCodi());
			if (uoAnotacio != null) {
				// Consulta totes les unitats des de la de l'expedient o anotació fins la unitat superior arrel
				List<UnitatOrganitzativaDto> unitats = unitatOrganitzativaHelper.findPath(uoAnotacio.getCodiUnitatArrel(), uoAnotacio.getCodi());
				for (UnitatOrganitzativaDto uo : unitats) {
					// Cerca la relació entre UO's i el tipus d'expedient
					ExpedientTipusUnitatOrganitzativa expedientTipusUnitatOrganitzativa =
							unitatOrganitzativaHelper.findRelacioExpTipusUnitOrg(expedientTipus.getId(), uo.getId());
					// Cerca  el permisos sobre la relació entre la UO i el tipus d'expedient.
					if (expedientTipusUnitatOrganitzativa != null) {
						permisos.addAll(permisosHelper.findPermisos(
								expedientTipusUnitatOrganitzativa.getId(),
								ExpedientTipusUnitatOrganitzativa.class));
					}
				}
			} else {
				logger.warn("No s'ha resolt la unitat organitzativa per l'anotació " + anotacio.getIdentificador() + " per poder comprovar permisos sobre UO's.");
			}
		}
		// Si s'han trobat permisos llavors comença a resoldre les persones amb permís
		if (permisos != null && !permisos.isEmpty()) {
			PersonaDto persona;
			for (PermisDto permis: permisos) {
				// Si s'ha rebut sense associar expedient llavors ha de ser un permís de relacionar per veure l'anotació
				if (EmailTipusEnumDto.REBUDA_PENDENT.equals(emailTipus)
						&& expedient == null
						&& ! permis.isRelate() && !permis.isAdministration()) {
					continue;
				}
				// Si s'ha processat llavors s'ha de ser un permís de relacionar o lectura per veure l'anotació
				if (!EmailTipusEnumDto.REBUDA_PENDENT.equals(emailTipus)
					&& ! permis.isRelate()
					&& ! permis.isRead()
					&& ! permis.isAdministration()) {
					continue;
				}

				switch (permis.getPrincipalTipus()) {
				case USUARI:
					try {
						persona = pluginHelper.personaFindAmbCodi(permis.getPrincipalNom());
						if (persona != null) {
							personesAmbPermis.add(persona);
						}
					} catch(Exception e) {
						logger.error("Error cercant les dades de la persona " + permis.getPrincipalNom(), e);
					}
					break;
				case ROL:
					try {
						String rol = permis.getPrincipalNom();
						if ("ROLE_ADMIN".equals(rol)) {
							rol = "HEL_ADMIN";
						} else if ("tothom".equals(rol.toLowerCase())) {
							continue; // NO es consulten els correus de tothom
						}

						List<PersonaDto> usuarisGrup = pluginHelper.personaFindAmbGrup(
								permis.getPrincipalNom());
						if (usuarisGrup != null) {
							for (PersonaDto usuariGrup: usuarisGrup) {
								personesAmbPermis.add(usuariGrup);
							}
						}
					} catch(Exception e) {
						logger.error("Error cercant les persones pel grup " + permis.getPrincipalNom(), e);
					}
					break;
				}
			}
		}
		return personesAmbPermis;
	}


	/** Envia un email avisant al destinatari que ha arribat una nova anotació
	 * (ja sigui via incorporació, creació o pendent).
	 *  Es diferencia del mètode agrupat perquè només envia
	 * un email i canvia l'assumpte i el cos del missatge.
	 *
	 * @param emailDestinatari
	 * 			Email a qui s'enviarà l'email.
	 * @param contingutEmail
	 * @throws Exception
	 */
	@Transactional
	public void sendAnotacioEmailNoAgrupat(
			AnotacioEmail anotacioEmail,
			List<AnotacioEmail> anotacioEmailListNoAgrupats) throws Exception {

		logger.debug("Enviament email anotació " + anotacioEmail.getAnotacio().getIdentificador() +
				" al destinatari " + anotacioEmail.getDestinatariCodi() + " " + anotacioEmail.getDestinatariEmail() +
				". Intent " + anotacioEmail.getNumIntents());

		SimpleMailMessage missatge = new SimpleMailMessage();
		missatge.setTo(normalitzarAdreca(anotacioEmail.getDestinatariEmail()));
		String fromAddress = GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CORREU_REMITENT);
		missatge.setFrom(fromAddress != null ? fromAddress : "HELIUM");
		//Depenent del tipus tindrem un Assumpte o un altre
		String subject = this.getSubject(anotacioEmail);
		missatge.setSubject(subject);
		missatge.setText(this.getTextMissatge(subject, anotacioEmail));
		try {
			mailSender.send(missatge);
		} catch (Exception e) {
			String errMsg = "Error enviant l'email de l'anotació " + anotacioEmail.getId() + " al destinatari " + anotacioEmail.getDestinatariEmail() + ": " + e.getMessage();
			logger.error(errMsg);
			anotacioEmail.setNumIntents(anotacioEmail.getNumIntents()+1);
			List<AnotacioEmail> emailsToRemove = new ArrayList<AnotacioEmail>();
			if(anotacioEmail.getNumIntents()>2) {
				emailsToRemove.add(anotacioEmail);
				anotacioEmailRepository.delete(anotacioEmail);
			} else {
				anotacioEmailRepository.save(anotacioEmail);
			}
			if(!emailsToRemove.isEmpty()) {
				anotacioEmailListNoAgrupats.removeAll(emailsToRemove);
			}
			throw new Exception(errMsg);
		}
	}

	public void sendAnotacioEmailsPendentsAgrupats(
			String emailDestinatari,
			List<AnotacioEmail> emailPendents) throws Exception {

		SimpleMailMessage missatge = new SimpleMailMessage();

		missatge.setTo(normalitzarAdreca(emailDestinatari));
		String fromAddress = GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_CORREU_REMITENT);
		missatge.setFrom(fromAddress != null ? fromAddress : "HELIUM");
		missatge.setSubject(getPrefixHelium() + " Emails agrupats");

		// Agrupa per email tipus
		Map<EmailTipusEnumDto, List<AnotacioEmail>> emailTipusMap = new HashMap<EmailTipusEnumDto, List<AnotacioEmail>>();
		for (AnotacioEmail anotacioEmail : emailPendents) {
			if (emailTipusMap.containsKey(anotacioEmail.getEmailTipus())) {
				emailTipusMap.get(anotacioEmail.getEmailTipus()).add(anotacioEmail);
			} else {
				List<AnotacioEmail> anotacioEmailList = new ArrayList<AnotacioEmail>();
				anotacioEmailList.add(anotacioEmail);
				emailTipusMap.put(anotacioEmail.getEmailTipus(), anotacioEmailList);
			}
		}
		String text = "";
		for (Map.Entry<EmailTipusEnumDto, List<AnotacioEmail>> entry : emailTipusMap.entrySet()) {
			String header = "";
			if (entry.getKey() == EmailTipusEnumDto.REBUDA_PENDENT) {
				header = "Noves anotacions pendents";
			} else if (entry.getKey() == EmailTipusEnumDto.INCORPORADA) {
				header = "Noves anotacions incorporades a expedients";
			} else if(entry.getKey() == EmailTipusEnumDto.PROCESSADA) {
				header = "Noves anotacions processades";
			}
			text += header + "\n";
			text += "--------------------------------------------------------------------------\n\n";

			for (AnotacioEmail anotacioEmail : entry.getValue()) {
				String subject = this.getSubject(anotacioEmail);
				text += this.getTextMissatge(subject, anotacioEmail) +"\n";
			}
			text += "\n";
		}
		missatge.setText(text);
		try {
			mailSender.send(missatge);
		} catch (Exception e) {
			logger.info("Enviant el correu de " + emailPendents.size() + " anotacions agrupades al destinatari " + emailDestinatari);
			List<AnotacioEmail> emailsToRemove = new ArrayList<AnotacioEmail>();
			for (AnotacioEmail anotacioEmail : emailPendents) {
				anotacioEmail.setNumIntents(anotacioEmail.getNumIntents()+1);
				if(anotacioEmail.getNumIntents()>2) {
					emailsToRemove.add(anotacioEmail);
					anotacioEmailRepository.delete(anotacioEmail);
				} else {
					anotacioEmailRepository.save(anotacioEmail);
				}
			}
			if(!emailsToRemove.isEmpty()) {
				emailPendents.removeAll(emailsToRemove);
			}
			throw new Exception("Error enviant el correu de "  + emailPendents.size() + " anotacions agrupades al destinatari " + emailDestinatari);
		}
		for (AnotacioEmail emailPendent : emailPendents) {
			anotacioEmailRepository.delete(emailPendent);
		}
	}

	/** Construeix el text pel títol del correu depenenet de la informació de l'anotació email.
	 *
	 * @param anotacioEmail
	 * @return
	 */
	private String getSubject(AnotacioEmail anotacioEmail) {

		String subject = this.getPrefixHelium() + " Nova anotació " + anotacioEmail.getAnotacio().getIdentificador();
		if(EmailTipusEnumDto.PROCESSADA.equals(anotacioEmail.getEmailTipus())) {
			subject +=  " processada i creació de l'expedient [" + anotacioEmail.getExpedient().getNumeroIdentificador() + "]";
		}
		else if(EmailTipusEnumDto.INCORPORADA.equals(anotacioEmail.getEmailTipus())) {
			subject +=  " processada i incorporada a l'expedient [" + anotacioEmail.getExpedient().getNumeroIdentificador() + "]";
		}
		else if(EmailTipusEnumDto.REBUDA_PENDENT.equals(anotacioEmail.getEmailTipus())) {
			subject +=  " en estat pendent";
		}
		return subject;
	}

	/** Obté el text corresponent a una anotació
	 *
	 * @param subject
	 * @param anotacioEmail
	 * @return
	 */
	private String getTextMissatge(String subject, AnotacioEmail anotacioEmail) {
		StringBuilder text = new StringBuilder(subject);
		Anotacio anotacio = anotacioEmail.getAnotacio();
		if (anotacio != null) {
			text.append("\nDades de l'anotació ").append(anotacioEmail.getAnotacio().getIdentificador()).append(":")
			.append("\n\t Data: ").append(StringUtilsHelium.formatDateTime(anotacioEmail.getAnotacio().getData()))
			.append("\n\t Extracte: ").append(anotacio.getExtracte())
			.append("\n\t Òrgan destí: ").append(anotacio.getDestiCodi()).append(" ").append(anotacio.getDestiDescripcio())
			.append("\n\t Procediment: ").append(anotacio.getProcedimentCodi())
			.append("\n\t Estat anotació: ").append(messageHelper.getMessage("anotacio.email.tipus." + anotacioEmail.getEmailTipus().toString()));
			Procediment procediment = procedimentRepository.findByCodiSia(anotacio.getProcedimentCodi());
			if (procediment != null)
				text.append(" ").append(procediment.getNom());

			Expedient expedient = anotacio.getExpedient();
			if (expedient != null) {
				text.append("\nDades de l'expedient associat:")
					.append("\n\t Número: ").append(expedient.getNumeroIdentificador());
				if( expedient.getTitol() != null) {
					text.append("\n\t Títol: ").append(expedient.getTitol());
				}
				text.append("\n\t Data: ").append(StringUtilsHelium.formatDateTime(expedient.getDataInici()));
			}

			ExpedientTipus expedientTipus = anotacio.getExpedientTipus();
			if (expedientTipus != null) {
				text.append("\n\t Tipus d'expedient: ").append(expedientTipus.getCodi()).append(" - ").append(expedientTipus.getNom())
					.append("\n\t Entorn: ").append(expedientTipus.getEntorn().getNom()).append("\n");
			}
		}
		return text.toString();
	}


	private String getPrefixHelium() {
		String entorn = GlobalProperties.getInstance().getProperty(PropertyConfig.PROP_ENTORN_HELIUM);
		String prefix;
		if (entorn != null) {
			prefix = "[HELIUM-" + entorn + "]";
		}else {
			prefix = "[HELIUM]";
		}
		return prefix;
	}

	
	/** Separadors entre adreces quan un camp de correu en conté més d'una. */
	private static final Pattern SEPARADOR_ADRECES = Pattern.compile("[;,]");
	/**
	 * Format d'una adreça: nom@domini.xxx. La part local admet els caràcters de l'RFC 5322 (com la validació de l'email
	 * alternatiu de l'usuari); el domini ha de tenir almenys un punt i acabar amb un domini de primer nivell de 2 lletres
	 * o més.
	 */
	private static final Pattern FORMAT_ADRECA = Pattern.compile(
			"^[a-zA-Z0-9_!#$%&'*+/=?`{|}~^.-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*\\.[a-zA-Z]{2,}$");

	/**
	 * Normalitza els destinataris d'un correu abans d'enviar-lo: separa els camps que contenen diverses adreces (per
	 * ";" o ","), treu els espais de cada adreça i descarta les buides, les repetides i les que no tenen el format
	 * nom@domini.xxx. Les incorrectes s'avisen al log i s'afegeixen a adrecesIncorrectes.
	 *
	 * P.ex. el correu d'un usuari a LDAP "nom@domini.es, altre@gmail.com" són dues adreces: sense separar-les, JavaMail
	 * no accepta el missatge i no s'envia a cap destinatari.
	 *
	 * @param adreces adreces tal com s'han obtingut (dels usuaris o introduïdes per l'usuari).
	 * @param adrecesIncorrectes hi afegeix les adreces descartades per format incorrecte.
	 * @return les adreces vàlides, sense repetir i en l'ordre rebut.
	 */
	static List<String> normalitzarAdreces(Collection<String> adreces, List<String> adrecesIncorrectes) {
		Set<String> valides = new LinkedHashSet<>();
		if (adreces == null) {
			return new ArrayList<>(valides);
		}
		for (String camp : adreces) {
			if (camp == null) {
				continue;
			}
			for (String adreca : SEPARADOR_ADRECES.split(camp)) {
				adreca = adreca.trim();
				if (adreca.isEmpty()) {
					continue;
				}
				if (FORMAT_ADRECA.matcher(adreca).matches()) {
					valides.add(adreca);
				} else {
					logger.warn("Adreça de correu electrònic incorrecta: no s'hi envia el correu (adreça=\"{}\", camp=\"{}\")", adreca, camp);
					adrecesIncorrectes.add(adreca);
				}
			}
		}
		return new ArrayList<>(valides);
	}
	
	/** Normalitza una sola adreça i separa si el text té separadors d'adreces. */
	static String[] normalitzarAdreca(String adreca) {
		Set<String> adreces = new HashSet<>();
		adreces.add(adreca);
		List<String> adrecesIncorrectes = new ArrayList<>();
		List<String> valides = normalitzarAdreces(adreces, adrecesIncorrectes);
		if (valides.isEmpty() ) {
			// Si no hi ha cap adreça correcta directament es llença excepció
			throw new RuntimeException("No s'ha enviat el correu electrònic perquè no hi ha cap destinatari correcte. Adreces incorrectes: "
					+ String.join(", ", adrecesIncorrectes));			
		}
		return valides.toArray(new String[0]);
	}

	private static final Logger logger = LoggerFactory.getLogger(EmailHelper.class);

}
