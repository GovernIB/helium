-- =====================================================================================================================
-- Helium 4.0.1 · Paràmetres del retrocés i l'auditoria a la base de dades
--   Els paràmetres que fins ara eren propietats (es.caib.helium.retroces.* i es.caib.helium.auditoria.*) s'editen a
--   Administració > Paràmetres aplicació (pestanyes Retrocés i Auditoria) i es desen a HEL_PARAMETRE, amb el mateix
--   codi que tenia la propietat. Els que es poden sobreescriure per tipus d'expedient (abans ".tipus.<codi>") es desen
--   a HEL_EXPEDIENT_TIPUS_PARAM (pipella "Retrocés i auditoria" del tipus). Sense valor s'aplica el valor per defecte.
--   Les propietats ja no es llegeixen: si se'n tenien de configurades, cal tornar-les a introduir per pantalla o amb
--   els INSERT d'exemple del final.
-- =====================================================================================================================

CREATE TABLE HEL_EXPEDIENT_TIPUS_PARAM (
	EXPEDIENT_TIPUS_ID   NUMBER(19)          NOT NULL,
	CODI                 VARCHAR2(255 CHAR)  NOT NULL,
	VALOR                VARCHAR2(255 CHAR),
	CONSTRAINT HEL_EXPTIPUS_PARAM_PK PRIMARY KEY (EXPEDIENT_TIPUS_ID, CODI),
	CONSTRAINT HEL_EXPTIPUS_PARAM_TIPUS_FK FOREIGN KEY (EXPEDIENT_TIPUS_ID) REFERENCES HEL_EXPEDIENT_TIPUS (ID)
);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_EXPEDIENT_TIPUS_PARAM TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- HEL_PARAMETRE: les files inicials (helium_07_data.sql) tenen identificadors fixos (1..4), però el generador
-- (HEL_IDGEN, taula 'hel_parametre') començava per 1, i els paràmetres nous del retrocés i l'auditoria en repetien
-- l'identificador. S'avança el generador per sobre dels identificadors existents.
-- ---------------------------------------------------------------------------------------------------------------------
MERGE INTO HEL_IDGEN G
USING (SELECT 'hel_parametre' TAULA, (SELECT NVL(MAX(ID), 0) + 1000 FROM HEL_PARAMETRE) VALOR FROM DUAL) S
ON (G.TAULA = S.TAULA)
WHEN MATCHED THEN UPDATE SET G.VALOR = GREATEST(G.VALOR, S.VALOR)
WHEN NOT MATCHED THEN INSERT (TAULA, VALOR) VALUES (S.TAULA, S.VALOR);

-- ---------------------------------------------------------------------------------------------------------------------
-- Paràmetres (codi a HEL_PARAMETRE i HEL_EXPEDIENT_TIPUS_PARAM; valor per defecte entre parèntesis; * = només global):
--   Retrocés
--     es.caib.helium.retroces.actiu *                    retrocés actiu a l'aplicació (true)
--     es.caib.helium.retroces.valor.max.bytes            mida màxima d'un valor desat per retrocedir (262144)
--     es.caib.helium.retroces.document.max.bytes         mida màxima del contingut d'un document desat (5242880)
--     es.caib.helium.retroces.limit.operacions           no administradors: darreres N operacions (0 = sense límit)
--     es.caib.helium.retroces.limit.dies                 no administradors: darrers N dies (0 = sense límit)
--     es.caib.helium.retroces.purga.dies                 purgar operacions de més de N dies (90; 0 = no)
--     es.caib.helium.retroces.purga.dies.finalitzat      purgar N dies després de finalitzar (15; -1 = no)
--     es.caib.helium.retroces.purga.max.operacions       màxim d'operacions per expedient (200; 0 = sense límit)
--     es.caib.helium.retroces.purga.cron *               programació de la purga (0 0 2 * * *)
--     es.caib.helium.retroces.purga.lot *                expedients per transacció (1000)
--     es.caib.helium.retroces.purga.durada.max.minuts *  durada màxima de cada execució (60)
--   Auditoria
--     es.caib.helium.auditoria.valors                    desar valor anterior i nou resumits (false)
--     es.caib.helium.auditoria.arxivar.mode              NO | DOCUMENT (NO)
--     es.caib.helium.auditoria.arxivar.dies.finalitzat   dies des de la finalització abans d'arxivar (30)
--     es.caib.helium.auditoria.arxivar.resum             desar l'índex resum en arxivar (true)
--     es.caib.helium.auditoria.degradar.anys             esborrar el resum de canvis de les files més antigues (0 = mai)
--     es.caib.helium.auditoria.purga.anys                esborrar definitivament l'auditoria més antiga (0 = mai)
--
-- Per a un tipus, per SQL (equivalent a la pipella del tipus):
--   INSERT INTO HEL_EXPEDIENT_TIPUS_PARAM (EXPEDIENT_TIPUS_ID, CODI, VALOR)
--     VALUES (<id del tipus>, 'es.caib.helium.retroces.purga.dies', '15');
-- Els canvis fets per SQL s'apliquen en un minut com a màxim (els fets per pantalla, a l'instant al mateix node).
-- ---------------------------------------------------------------------------------------------------------------------
