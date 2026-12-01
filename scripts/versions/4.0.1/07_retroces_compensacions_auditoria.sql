-- =====================================================================================================================
-- Helium 4.0.1 · Retrocés i auditoria (fases 4 i 6 de docs/proposta-retroaccio-auditoria.md)
--   - Fase 4: script de retrocés de les accions (els efectes externs dels handlers es desen al BLOB de
--     HEL_RETROCES_OPERACIO i no necessiten cap columna nova).
--   - Fase 6: arxivat de l'auditoria dels expedients finalitzats en un document intern, índex resum per a les cerques
--     transversals, índex per a la pantalla d'auditoria i arxiu de HEL_REGISTRE.
-- =====================================================================================================================

-- ---------------------------------------------------------------------------------------------------------------------
-- Accions: script que desfà els efectes externs de l'script de l'acció en retrocedir (variable dadesRetroces)
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_ACCIO ADD (SCRIPT_RETROCES VARCHAR2(4000 CHAR));

-- ---------------------------------------------------------------------------------------------------------------------
-- Auditoria arxivada: document intern (HEL_DOCUMENT_STORE sense enllaç a l'expedient) i el seu hash SHA-256
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_EXPEDIENT ADD (
	AUDITORIA_DOCUMENT_ID   NUMBER(19),
	AUDITORIA_HASH          VARCHAR2(64 CHAR),
	AUDITORIA_DATA_ARXIVAT  TIMESTAMP(6),
	AUDITORIA_OPERACIONS    NUMBER(10)
);

-- Índex resum: una fila per expedient i usuari. Sense clau forana a l'expedient: es conserva si s'esborra.
CREATE TABLE HEL_AUDITORIA_RESUM (
	ID                   NUMBER(19)          NOT NULL,
	EXPEDIENT_ID         NUMBER(19),
	EXPEDIENT_TIPUS_ID   NUMBER(19),
	ENTORN_ID            NUMBER(19),
	EXPEDIENT_NUMERO     VARCHAR2(255 CHAR),
	USUARI               VARCHAR2(255 CHAR)  NOT NULL,
	PRIMERA_DATA         TIMESTAMP(6)        NOT NULL,
	DARRERA_DATA         TIMESTAMP(6)        NOT NULL,
	OPERACIONS           NUMBER(10)          NOT NULL,
	CATEGORIES           VARCHAR2(1024 CHAR),
	CONSTRAINT HEL_AUDITORIA_RESUM_PK PRIMARY KEY (ID)
);
CREATE INDEX HEL_AUDRESUM_EXPEDIENT_I ON HEL_AUDITORIA_RESUM (EXPEDIENT_ID);
CREATE INDEX HEL_AUDRESUM_ENTORN_USUARI_I ON HEL_AUDITORIA_RESUM (ENTORN_ID, USUARI);
CREATE SEQUENCE HEL_AUDITORIA_RESUM_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

-- Pantalla d'auditoria transversal (per entorn i data)
CREATE INDEX HEL_EXPLOG_ENTORN_DATA_I ON HEL_EXPEDIENT_LOG (ENTORN_ID, DATA);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_RESUM TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_RESUM_SEQ TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- HEL_REGISTRE (decisió D6): ja no s'escriu des de la 4.0.1 (vegeu 06_retroces_auditoria.sql) i l'aplicació ja no la
-- llegeix. S'arxiva reanomenant-la, perquè es pugui consultar per SQL si cal; es pot eliminar quan l'organització ho
-- decideixi:
--     DROP TABLE HEL_REGISTRE_ARXIU;
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_REGISTRE RENAME TO HEL_REGISTRE_ARXIU;
COMMENT ON TABLE HEL_REGISTRE_ARXIU IS 'Arxiu de l''antiga HEL_REGISTRE (fins a la 4.0.0). L''auditoria és a HEL_EXPEDIENT_LOG.';

-- ---------------------------------------------------------------------------------------------------------------------
-- Configuració de l'arxivat, la degradació i la retenció: paràmetres de l'aplicació i del tipus d'expedient (vegeu
-- 08_retroces_parametres.sql). S'executen dins la purga programada.
-- ---------------------------------------------------------------------------------------------------------------------
