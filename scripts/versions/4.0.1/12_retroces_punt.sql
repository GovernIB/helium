-- =====================================================================================================================
-- Helium 4.0.1 · Punts de retrocés amb nom
--   Un usuari (pestanya Registre) o un handler predefinit marca un moment de negoci ("abans d'enviar a signar"),
--   ancorat a una operació de l'auditoria: s'hi pot tornar (retrocés temporal) o comparar-ne l'estat amb un altre.
-- =====================================================================================================================

CREATE TABLE HEL_RETROCES_PUNT(
  ID                   NUMBER(19)               NOT NULL,
  EXPEDIENT_ID         NUMBER(19)               NOT NULL,
  LOG_ID               NUMBER(19)               NOT NULL,
  ABANS                NUMBER(1)                NOT NULL,
  NOM                  VARCHAR2(255 CHAR)       NOT NULL,
  USUARI               VARCHAR2(255 CHAR),
  DATA                 TIMESTAMP(6)             NOT NULL,
  ORIGEN               VARCHAR2(16 CHAR)        NOT NULL,
  CONSTRAINT HEL_RETROCES_PUNT_PK PRIMARY KEY (ID)
);

CREATE INDEX HEL_RETPUNT_EXPEDIENT_I ON HEL_RETROCES_PUNT (EXPEDIENT_ID);

CREATE SEQUENCE HEL_RETROCES_PUNT_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_RETROCES_PUNT TO WWW_HELIUM2;
GRANT SELECT ON HEL_RETROCES_PUNT_SEQ TO WWW_HELIUM2;
