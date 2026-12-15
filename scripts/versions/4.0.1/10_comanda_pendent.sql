-- =====================================================================================================================
-- Helium 4.0.1 · Enviament de les tasques a Comanda fora de la transacció del motor
--   Cada canvi d'una tasca es desa aquí dins la transacció (outbox) i s'envia en segon pla després de confirmar-la,
--   agrupat (POST /tasques/v1/multiple). La tasca programada enviarComanda reintenta els que han fallat.
-- =====================================================================================================================

CREATE TABLE HEL_COMANDA_PENDENT(
  ID                   NUMBER(19)               NOT NULL,
  TASCA_ID             VARCHAR2(64 CHAR)        NOT NULL,
  OPERACIO             VARCHAR2(16 CHAR)        NOT NULL,
  DADES                CLOB,
  DATA                 TIMESTAMP(6)             NOT NULL,
  VERSIO               NUMBER(10)               NOT NULL,
  INTENTS              NUMBER(10)               NOT NULL,
  PROPER_INTENT        TIMESTAMP(6)             NOT NULL,
  ERROR                VARCHAR2(2000 CHAR),
  CONSTRAINT HEL_COMANDA_PENDENT_PK PRIMARY KEY (ID)
);

CREATE INDEX HEL_COMPEND_PROPER_I ON HEL_COMANDA_PENDENT (PROPER_INTENT, ID);

CREATE SEQUENCE HEL_COMANDA_PENDENT_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_COMANDA_PENDENT TO WWW_HELIUM2;
GRANT SELECT ON HEL_COMANDA_PENDENT_SEQ TO WWW_HELIUM2;
