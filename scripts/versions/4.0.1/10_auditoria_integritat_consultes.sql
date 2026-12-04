-- =====================================================================================================================
-- Helium 4.0.1 · Auditoria: integritat verificable, cobertura completa i registre de consultes
--   - Segells encadenats (HMAC-SHA256 amb la clau de la propietat es.caib.helium.auditoria.segell.clau, o SHA-256
--     sense clau) a cada fila de HEL_EXPEDIENT_LOG, per cadenes: una per expedient (X<id>) i, per a les accions
--     d'administració sense expedient, una per tipus (T<id>), entorn (N<id>) o global (G). La tasca programada
--     segellarAuditoria les segella cada minut i verifica les cadenes.
--   - Accions d'administració (disseny, permisos, configuració) i canvis d'interessats: files noves de
--     HEL_EXPEDIENT_LOG (ACCIO_TIPUS 51 a 56), sense cap columna nova.
--   - Registre de consultes (paràmetre AUDITORIA_CONSULTES per tipus d'expedient).
-- Les files existents de HEL_EXPEDIENT_LOG queden pendents de segellar i la tasca les segella per lots en segon pla.
-- =====================================================================================================================

-- ---------------------------------------------------------------------------------------------------------------------
-- Segell de cada fila de l'auditoria
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_EXPEDIENT_LOG ADD (
	CADENA            VARCHAR2(64 CHAR),
	SEGELL_ORDRE      NUMBER(19),
	SEGELL_PARE       NUMBER(19),
	SEGELL_ANTERIOR   VARCHAR2(64 CHAR),
	SEGELL_HASH       VARCHAR2(64 CHAR),
	SEGELL_ALGORISME  VARCHAR2(16 CHAR),
	RESUM_HASH        VARCHAR2(64 CHAR));

-- Files pendents de segellar (SEGELL_ORDRE nul): amb ID a l'índex, Oracle hi indexa també les nul·les
CREATE INDEX HEL_EXPLOG_SEGELL_I ON HEL_EXPEDIENT_LOG (SEGELL_ORDRE, ID);
-- Verificació d'una cadena
CREATE INDEX HEL_EXPLOG_CADENA_I ON HEL_EXPEDIENT_LOG (CADENA, SEGELL_ORDRE);

-- Les files existents: cadena de l'expedient, o del tipus, l'entorn o global si no en tenen
UPDATE HEL_EXPEDIENT_LOG SET CADENA = CASE
	WHEN EXPEDIENT_ID IS NOT NULL THEN 'X' || EXPEDIENT_ID
	WHEN EXPEDIENT_TIPUS_ID IS NOT NULL THEN 'T' || EXPEDIENT_TIPUS_ID
	WHEN ENTORN_ID IS NOT NULL THEN 'N' || ENTORN_ID
	ELSE 'G' END
WHERE CADENA IS NULL;
COMMIT;

-- Estat de cada cadena: darrer segell (detecta que s'hagin esborrat les últimes files), ordre fins al qual s'ha
-- purgat legítimament (retenció) i resultat de la darrera verificació
CREATE TABLE HEL_AUDITORIA_CADENA (
	CADENA           VARCHAR2(64 CHAR)  NOT NULL,
	ORDRE            NUMBER(19)         DEFAULT 0 NOT NULL,
	HASH             VARCHAR2(64 CHAR),
	DATA_SEGELL      TIMESTAMP(6),
	ORDRE_PURGAT     NUMBER(19)         DEFAULT 0 NOT NULL,
	VERIFICAT_DATA   TIMESTAMP(6),
	VERIFICAT_OK     NUMBER(1),
	VERIFICAT_ERROR  VARCHAR2(1024 CHAR),
	CONSTRAINT HEL_AUDITORIA_CADENA_PK PRIMARY KEY (CADENA)
);
CREATE INDEX HEL_AUDCADENA_VERIFICAT_I ON HEL_AUDITORIA_CADENA (VERIFICAT_DATA);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_CADENA TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- Registre de consultes. Sense clau forana a l'expedient: es conserva desvinculat si s'esborra.
-- ---------------------------------------------------------------------------------------------------------------------
CREATE TABLE HEL_AUDITORIA_CONSULTA (
	ID                  NUMBER(19)          NOT NULL,
	DATA                TIMESTAMP(6)        NOT NULL,
	USUARI              VARCHAR2(255 CHAR)  NOT NULL,
	EXPEDIENT_ID        NUMBER(19),
	EXPEDIENT_TIPUS_ID  NUMBER(19),
	ENTORN_ID           NUMBER(19),
	EXPEDIENT_NUMERO    VARCHAR2(255 CHAR),
	ELEMENT             VARCHAR2(32 CHAR)   NOT NULL,
	ELEMENT_ID          VARCHAR2(255 CHAR),
	DESCRIPCIO          VARCHAR2(1024 CHAR),
	ORIGEN              VARCHAR2(32 CHAR),
	CONSTRAINT HEL_AUDITORIA_CONSULTA_PK PRIMARY KEY (ID)
);
CREATE INDEX HEL_AUDCONS_EXPEDIENT_I ON HEL_AUDITORIA_CONSULTA (EXPEDIENT_ID, DATA);
CREATE INDEX HEL_AUDCONS_ENTORN_DATA_I ON HEL_AUDITORIA_CONSULTA (ENTORN_ID, DATA);
CREATE INDEX HEL_AUDCONS_TIPUS_DATA_I ON HEL_AUDITORIA_CONSULTA (EXPEDIENT_TIPUS_ID, DATA);
CREATE SEQUENCE HEL_AUDITORIA_CONSULTA_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_CONSULTA TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_CONSULTA_SEQ TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- Configuració: paràmetres AUDITORIA_REVERIFICAR_DIES (global), AUDITORIA_CONSULTES i AUDITORIA_CONSULTES_PURGA_DIES
-- (globals i per tipus), a Administració > Paràmetres aplicació > Auditoria. La clau HMAC no és un paràmetre: va al
-- fitxer de propietats (es.caib.helium.auditoria.segell.clau) perquè qui pot escriure a la base de dades no la
-- pugui llegir.
-- ---------------------------------------------------------------------------------------------------------------------
