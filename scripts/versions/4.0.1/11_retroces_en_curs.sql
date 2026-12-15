-- =====================================================================================================================
-- Helium 4.0.1 · Marca d'expedient amb un retrocés en curs
--   Es crea (transacció pròpia) abans d'executar les compensacions del retrocés i s'esborra quan acaba. Mentre hi és,
--   no es pot tramitar l'expedient ni iniciar-ne un altre retrocés. Les marques més antigues de 30 minuts es
--   consideren abandonades.
-- =====================================================================================================================

CREATE TABLE HEL_RETROCES_EN_CURS(
  EXPEDIENT_ID         NUMBER(19)               NOT NULL,
  USUARI               VARCHAR2(255 CHAR),
  DATA_INICI           TIMESTAMP(6)             NOT NULL,
  CONSTRAINT HEL_RETROCES_EN_CURS_PK PRIMARY KEY (EXPEDIENT_ID)
);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_RETROCES_EN_CURS TO WWW_HELIUM2;
