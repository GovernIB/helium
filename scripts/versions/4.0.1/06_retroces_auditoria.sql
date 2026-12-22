-- =====================================================================================================================
-- Helium 4.0.1 · Retrocés de la tramitació i auditoria unificada (docs/proposta-retroaccio-auditoria.md, fases 1 a 6,
-- i secció 16 de docs/implementacio-retroaccio-auditoria.md)
--   1. Auditoria: HEL_EXPEDIENT_LOG ampliada (una fila per operació, amb les niades enllaçades a l'operació) i
--      segellada (segells encadenats).
--   2. Informació de retrocés: una fila comprimida per operació, separada de l'auditoria i purgable.
--   3. Purga programada i segellat: bloqueig entre nodes i dades de la darrera execució.
--   4. Efectes externs: script de retrocés de les accions (els efectes externs dels handlers es desen al BLOB de
--      HEL_RETROCES_OPERACIO i no necessiten cap columna nova).
--   5. Auditoria arxivada dels expedients finalitzats en un document intern i índex resum per a les cerques.
--   6. Integritat verificable: estat de cada cadena de segells.
--   7. Registre de consultes.
--   8. Paràmetres del retrocés i l'auditoria (globals i per tipus d'expedient).
--   9. Eliminació de HEL_REGISTRE.
--  10. Preferència d'usuari de navegació del disseny (no és del retrocés, però va a la mateixa versió).
-- =====================================================================================================================

-- ---------------------------------------------------------------------------------------------------------------------
-- 1. Auditoria: HEL_EXPEDIENT_LOG
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_EXPEDIENT_LOG ADD (
	CATEGORIA				VARCHAR2(32 CHAR),
	ORIGEN					VARCHAR2(32 CHAR),
	RESULTAT				VARCHAR2(16 CHAR),
	ERROR					VARCHAR2(1024 CHAR),
	DESCRIPCIO				VARCHAR2(1024 CHAR),
	OPERACIO_PARE_ID		NUMBER(19),
	EXECUCIO_MASSIVA_ID		NUMBER(19),
	EXPEDIENT_TIPUS_ID		NUMBER(19),
	ENTORN_ID				NUMBER(19),
	EXPEDIENT_NUMERO		VARCHAR2(255 CHAR),
	-- Segell de la fila (HMAC-SHA256 amb la clau de la propietat es.caib.helium.auditoria.segell.clau, o SHA-256 sense
	-- clau), per cadenes: una per expedient (X<id>) i, per a les accions d'administració sense expedient, una per tipus
	-- (T<id>), entorn (N<id>) o global (G). La tasca programada segellarAuditoria les segella cada minut.
	CADENA					VARCHAR2(64 CHAR),
	SEGELL_ORDRE			NUMBER(19),
	SEGELL_PARE				NUMBER(19),
	SEGELL_ANTERIOR			VARCHAR2(64 CHAR),
	SEGELL_HASH				VARCHAR2(64 CHAR),
	SEGELL_ALGORISME		VARCHAR2(16 CHAR),
	RESUM_HASH				VARCHAR2(64 CHAR)
);

-- Codis (i, si es configura, valors resumits) del que ha canviat cada operació
ALTER TABLE HEL_EXPEDIENT_LOG ADD (RESUM_CANVIS CLOB)
	LOB (RESUM_CANVIS) STORE AS HEL_EXPLOG_RESUM_LOB (TABLESPACE HELIUM2_LOB);

-- L'auditoria es conserva quan s'esborra l'expedient: la fila queda sense expedient i amb el número desnormalitzat
ALTER TABLE HEL_EXPEDIENT_LOG MODIFY (EXPEDIENT_ID NULL);

-- Les files existents: tipus, entorn i número desnormalitzats i cadena de l'expedient (fins ara totes en tenien).
-- Queden pendents de segellar (SEGELL_ORDRE nul) i la tasca programada les segella per lots en segon pla.
UPDATE HEL_EXPEDIENT_LOG L SET
	(EXPEDIENT_TIPUS_ID, ENTORN_ID, EXPEDIENT_NUMERO) = (
		SELECT E.TIPUS_ID, E.ENTORN_ID, E.NUMERO FROM HEL_EXPEDIENT E WHERE E.ID = L.EXPEDIENT_ID),
	RESULTAT = 'OK',
	CADENA = 'X' || L.EXPEDIENT_ID;
COMMIT;

CREATE INDEX HEL_EXPLOG_EXP_DATA_I ON HEL_EXPEDIENT_LOG (EXPEDIENT_ID, DATA);
CREATE INDEX HEL_EXPLOG_TIPUS_DATA_I ON HEL_EXPEDIENT_LOG (EXPEDIENT_TIPUS_ID, DATA);
CREATE INDEX HEL_EXPLOG_USUARI_DATA_I ON HEL_EXPEDIENT_LOG (USUARI, DATA);
CREATE INDEX HEL_EXPLOG_PARE_I ON HEL_EXPEDIENT_LOG (OPERACIO_PARE_ID);
-- Pantalla d'auditoria transversal (per entorn i data)
CREATE INDEX HEL_EXPLOG_ENTORN_DATA_I ON HEL_EXPEDIENT_LOG (ENTORN_ID, DATA);
-- Files pendents de segellar (SEGELL_ORDRE nul): amb ID a l'índex, Oracle hi indexa també les nul·les
CREATE INDEX HEL_EXPLOG_SEGELL_I ON HEL_EXPEDIENT_LOG (SEGELL_ORDRE, ID);
-- Verificació d'una cadena
CREATE INDEX HEL_EXPLOG_CADENA_I ON HEL_EXPEDIENT_LOG (CADENA, SEGELL_ORDRE);

-- ---------------------------------------------------------------------------------------------------------------------
-- 2. Informació de retrocés: una fila comprimida per operació, separada de l'auditoria i purgable
-- ---------------------------------------------------------------------------------------------------------------------
CREATE TABLE HEL_RETROCES_OPERACIO (
	ID						NUMBER(19)			NOT NULL,
	EXPEDIENT_ID			NUMBER(19)			NOT NULL,
	EXPEDIENT_TIPUS_ID		NUMBER(19)			NOT NULL,
	ACCIO_ID					NUMBER(19)			NOT NULL,
	DATA					TIMESTAMP(6)		NOT NULL,
	ESTAT					VARCHAR2(16 CHAR)	NOT NULL,
	BLOQUEJANT				NUMBER(1)			DEFAULT 0 NOT NULL,
	TEMPORAL				NUMBER(1)			DEFAULT 0 NOT NULL,
	TE_DOCUMENTS			NUMBER(1)			DEFAULT 0 NOT NULL,
	RETROCES_ACCIO_ID			NUMBER(19),
	MIDA					NUMBER(10)			NOT NULL,
	DADES					BLOB				NOT NULL
)
LOB (DADES) STORE AS HEL_RETROCES_OP_DADES_LOB (TABLESPACE HELIUM2_LOB);

ALTER TABLE HEL_RETROCES_OPERACIO ADD (
	CONSTRAINT HEL_RETROCES_OPERACIO_PK PRIMARY KEY (ID),
	CONSTRAINT HEL_RETROCES_OP_ACCIO_UK UNIQUE (ACCIO_ID),
	CONSTRAINT HEL_RETROCES_OP_EXPEDIENT_FK FOREIGN KEY (EXPEDIENT_ID) REFERENCES HEL_EXPEDIENT (ID)
);

CREATE INDEX HEL_RETROCES_OP_EXP_DATA_I ON HEL_RETROCES_OPERACIO (EXPEDIENT_ID, DATA);
CREATE INDEX HEL_RETROCES_OP_TIPUS_DATA_I ON HEL_RETROCES_OPERACIO (EXPEDIENT_TIPUS_ID, DATA);

-- Seqüència amb salt de 50 (allocationSize de l'entitat): evita la contenció sobre HEL_IDGEN
CREATE SEQUENCE HEL_RETROCES_OPERACIO_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_RETROCES_OPERACIO TO WWW_HELIUM2;
GRANT SELECT ON HEL_RETROCES_OPERACIO_SEQ TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- 3. Tasques programades (purga i segellat): bloqueig entre nodes i dades de la darrera execució
-- ---------------------------------------------------------------------------------------------------------------------
CREATE TABLE HEL_RETROCES_PURGA (
	CODI					VARCHAR2(32 CHAR)	NOT NULL,
	NODE					VARCHAR2(255 CHAR),
	DATA_INICI				TIMESTAMP(6),
	DATA_FI					TIMESTAMP(6),
	EXPEDIENTS				NUMBER(19),
	OPERACIONS				NUMBER(19),
	DOCUMENTS				NUMBER(19),
	ERROR					VARCHAR2(1024 CHAR)
);
ALTER TABLE HEL_RETROCES_PURGA ADD (CONSTRAINT HEL_RETROCES_PURGA_PK PRIMARY KEY (CODI));
INSERT INTO HEL_RETROCES_PURGA (CODI, DATA_FI) VALUES ('RETROCES', SYSTIMESTAMP);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_RETROCES_PURGA TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- 4. Accions: script que desfà els efectes externs de l'script de l'acció en retrocedir (variable dadesRetroces)
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_ACCIO ADD (SCRIPT_RETROCES VARCHAR2(4000 CHAR));

-- ---------------------------------------------------------------------------------------------------------------------
-- 5. Auditoria arxivada: document intern (HEL_DOCUMENT_STORE sense enllaç a l'expedient) i el seu hash SHA-256
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_EXPEDIENT ADD (
	AUDITORIA_DOCUMENT_ID	NUMBER(19),
	AUDITORIA_HASH			VARCHAR2(64 CHAR),
	AUDITORIA_DATA_ARXIVAT	TIMESTAMP(6),
	AUDITORIA_OPERACIONS	NUMBER(10)
);

-- Índex resum: una fila per expedient i usuari. Sense clau forana a l'expedient: es conserva si s'esborra.
CREATE TABLE HEL_AUDITORIA_RESUM (
	ID						NUMBER(19)			NOT NULL,
	EXPEDIENT_ID			NUMBER(19),
	EXPEDIENT_TIPUS_ID		NUMBER(19),
	ENTORN_ID				NUMBER(19),
	EXPEDIENT_NUMERO		VARCHAR2(255 CHAR),
	USUARI					VARCHAR2(255 CHAR)	NOT NULL,
	PRIMERA_DATA			TIMESTAMP(6)		NOT NULL,
	DARRERA_DATA			TIMESTAMP(6)		NOT NULL,
	OPERACIONS				NUMBER(10)			NOT NULL,
	CATEGORIES				VARCHAR2(1024 CHAR),
	CONSTRAINT HEL_AUDITORIA_RESUM_PK PRIMARY KEY (ID)
);
CREATE INDEX HEL_AUDRESUM_EXPEDIENT_I ON HEL_AUDITORIA_RESUM (EXPEDIENT_ID);
CREATE INDEX HEL_AUDRESUM_ENTORN_USUARI_I ON HEL_AUDITORIA_RESUM (ENTORN_ID, USUARI);
CREATE SEQUENCE HEL_AUDITORIA_RESUM_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_RESUM TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_RESUM_SEQ TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- 6. Integritat: estat de cada cadena de segells. Darrer segell (detecta que s'hagin esborrat les últimes files), ordre
--    fins al qual s'ha purgat legítimament (retenció) i resultat de la darrera verificació.
-- ---------------------------------------------------------------------------------------------------------------------
CREATE TABLE HEL_AUDITORIA_CADENA (
	CADENA					VARCHAR2(64 CHAR)	NOT NULL,
	ORDRE					NUMBER(19)			DEFAULT 0 NOT NULL,
	HASH					VARCHAR2(64 CHAR),
	DATA_SEGELL				TIMESTAMP(6),
	ORDRE_PURGAT			NUMBER(19)			DEFAULT 0 NOT NULL,
	VERIFICAT_DATA			TIMESTAMP(6),
	VERIFICAT_OK			NUMBER(1),
	VERIFICAT_ERROR			VARCHAR2(1024 CHAR),
	CONSTRAINT HEL_AUDITORIA_CADENA_PK PRIMARY KEY (CADENA)
);
CREATE INDEX HEL_AUDCADENA_VERIFICAT_I ON HEL_AUDITORIA_CADENA (VERIFICAT_DATA);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_CADENA TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- 7. Registre de consultes. Sense clau forana a l'expedient: es conserva desvinculat si s'esborra.
-- ---------------------------------------------------------------------------------------------------------------------
CREATE TABLE HEL_AUDITORIA_CONSULTA (
	ID						NUMBER(19)			NOT NULL,
	DATA					TIMESTAMP(6)		NOT NULL,
	USUARI					VARCHAR2(255 CHAR)	NOT NULL,
	EXPEDIENT_ID			NUMBER(19),
	EXPEDIENT_TIPUS_ID		NUMBER(19),
	ENTORN_ID				NUMBER(19),
	EXPEDIENT_NUMERO		VARCHAR2(255 CHAR),
	ELEMENT					VARCHAR2(32 CHAR)	NOT NULL,
	ELEMENT_ID				VARCHAR2(255 CHAR),
	DESCRIPCIO				VARCHAR2(1024 CHAR),
	-- Files RESUM_DIA: nombre de consultes que resumeixen (null = una consulta)
	CONSULTES				NUMBER(10),
	ORIGEN					VARCHAR2(32 CHAR),
	CONSTRAINT HEL_AUDITORIA_CONSULTA_PK PRIMARY KEY (ID)
);
CREATE INDEX HEL_AUDCONS_EXPEDIENT_I ON HEL_AUDITORIA_CONSULTA (EXPEDIENT_ID, DATA);
CREATE INDEX HEL_AUDCONS_ENTORN_DATA_I ON HEL_AUDITORIA_CONSULTA (ENTORN_ID, DATA);
CREATE INDEX HEL_AUDCONS_TIPUS_DATA_I ON HEL_AUDITORIA_CONSULTA (EXPEDIENT_TIPUS_ID, DATA);
CREATE SEQUENCE HEL_AUDITORIA_CONSULTA_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_CONSULTA TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_CONSULTA_SEQ TO WWW_HELIUM2;

-- ---------------------------------------------------------------------------------------------------------------------
-- 8. Paràmetres del retrocés i l'auditoria
--   No són propietats: s'editen a Administració > Paràmetres aplicació (pestanyes Retrocés i Auditoria) i es desen a
--   HEL_PARAMETRE. Els que es poden sobreescriure per tipus d'expedient es desen a HEL_EXPEDIENT_TIPUS_PARAM (pipella
--   "Retrocés i auditoria" del tipus). Sense valor s'aplica el valor per defecte. Les antigues propietats
--   es.caib.helium.retroces.* i es.caib.helium.auditoria.* ja no es llegeixen: si se'n tenien de configurades, cal
--   tornar-les a introduir per pantalla o amb els INSERT d'exemple del final.
--   La clau HMAC dels segells no és un paràmetre: va al fitxer de propietats (es.caib.helium.auditoria.segell.clau)
--   perquè qui pot escriure a la base de dades no la pugui llegir.
-- ---------------------------------------------------------------------------------------------------------------------
-- Activació per tipus d'expedient: AMB_RETROACCIO (ja existia) i AMB_AUDITORIA (per defecte activada). Sense
-- auditoria no es desa cap fila a HEL_EXPEDIENT_LOG dels expedients del tipus ni es registren les consultes, i la
-- retroacció no es pot activar (les operacions de retrocés pengen de les files d'auditoria).
ALTER TABLE HEL_EXPEDIENT_TIPUS ADD (AMB_AUDITORIA NUMBER(1) DEFAULT 1 NOT NULL);

CREATE TABLE HEL_EXPEDIENT_TIPUS_PARAM (
	EXPEDIENT_TIPUS_ID		NUMBER(19)			NOT NULL,
	CODI					VARCHAR2(255 CHAR)	NOT NULL,
	VALOR					VARCHAR2(255 CHAR),
	CONSTRAINT HEL_EXPTIPUS_PARAM_PK PRIMARY KEY (EXPEDIENT_TIPUS_ID, CODI),
	CONSTRAINT HEL_EXPTIPUS_PARAM_TIPUS_FK FOREIGN KEY (EXPEDIENT_TIPUS_ID) REFERENCES HEL_EXPEDIENT_TIPUS (ID)
);

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_EXPEDIENT_TIPUS_PARAM TO WWW_HELIUM2;

-- HEL_PARAMETRE: les files inicials (helium_07_data.sql) tenen identificadors fixos (1..4), però el generador
-- (HEL_IDGEN, taula 'hel_parametre') començava per 1, i els paràmetres nous del retrocés i l'auditoria en repetien
-- l'identificador. S'avança el generador per sobre dels identificadors existents.
MERGE INTO HEL_IDGEN G
USING (SELECT 'hel_parametre' TAULA, (SELECT NVL(MAX(ID), 0) + 1000 FROM HEL_PARAMETRE) VALOR FROM DUAL) S
ON (G.TAULA = S.TAULA)
WHEN MATCHED THEN UPDATE SET G.VALOR = GREATEST(G.VALOR, S.VALOR)
WHEN NOT MATCHED THEN INSERT (TAULA, VALOR) VALUES (S.TAULA, S.VALOR);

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
--     es.caib.helium.auditoria.reverificar.dies *        tornar a verificar les cadenes sense canvis (30; 0 = no)
--     es.caib.helium.auditoria.consultes                 registrar les consultes (false)
--     es.caib.helium.auditoria.consultes.purga.dies      esborrar les consultes de més de N dies (0 = mai)
--
-- Per a un tipus, per SQL (equivalent a la pipella del tipus):
--   INSERT INTO HEL_EXPEDIENT_TIPUS_PARAM (EXPEDIENT_TIPUS_ID, CODI, VALOR)
--     VALUES (<id del tipus>, 'es.caib.helium.retroces.purga.dies', '15');
-- Els canvis fets per SQL s'apliquen en un minut com a màxim (els fets per pantalla, a l'instant al mateix node).

-- ---------------------------------------------------------------------------------------------------------------------
-- 9. HEL_REGISTRE (decisió D6): ja no s'escriu ni es llegeix des de la 4.0.1 (la informació és a HEL_EXPEDIENT_LOG).
--    Producció comença sense dades, així que s'elimina.
-- ---------------------------------------------------------------------------------------------------------------------
DROP TABLE HEL_REGISTRE CASCADE CONSTRAINTS PURGE;

-- ---------------------------------------------------------------------------------------------------------------------
-- 10. Preferència d'usuari (El meu perfil): navegació de les pantalles de disseny (tipus d'expedient i definició de
--     procés) amb menú lateral plegable (0 o null, per defecte) o amb pestanyes (1).
-- ---------------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_USUARI_PREFS ADD (DISSENY_PESTANYES NUMBER(1));


-- =====================================================================================================================
-- Helium 4.0.1 · Auditoria: menys espai i menys manteniment d'índexs a HEL_EXPEDIENT_LOG
--   1. HEL_EXPLOG_EXPID_I (EXPEDIENT_ID) és redundant: HEL_EXPLOG_EXP_DATA_I (EXPEDIENT_ID, DATA) comença per la
--      mateixa columna i serveix les mateixes consultes i la clau forana cap a HEL_EXPEDIENT.
--   2. Les files pendents de segellar es troben amb un índex que només conté aquestes files (l'expressió dona null a
--      les segellades i Oracle no indexa les claus nul·les), en lloc de HEL_EXPLOG_SEGELL_I, que tenia una entrada
--      per cada fila de la taula. L'expressió ha de coincidir amb la de AuditoriaAccioRepository.findPendentsSegellar.
--   3. Cada fila es desa sense segell i la tasca segellarAuditoria l'hi afegeix al cap d'un minut (uns 150 bytes, prop
--      de la meitat de la fila): amb el PCTFREE per defecte (10) no hi caben i Oracle les ha de migrar a un altre bloc
--      (mesurat: el 100% de les files noves). Una fila entra amb uns 170 bytes i en creix 145: cal un PCTFREE de com a
--      mínim 145 / (170 + 145) = 46% (amb 40 encara se'n migrava el 13%).
--      El PCTFREE nou només s'aplica als blocs nous; per als existents, el DBA pot fer un ALTER TABLE ... MOVE (i
--      reconstruir els índexs) en una finestra de manteniment.
-- =====================================================================================================================

DROP INDEX HEL_EXPLOG_EXPID_I;

DROP INDEX HEL_EXPLOG_SEGELL_I;
CREATE INDEX HEL_EXPLOG_PENDENT_I ON HEL_EXPEDIENT_LOG (CASE WHEN SEGELL_ORDRE IS NULL THEN ID END);

ALTER TABLE HEL_EXPEDIENT_LOG PCTFREE 50;


-- =====================================================================================================================
-- Helium 4.0.1 · Contingut al sistema de fitxers (MagatzemFitxers)
--   Amb la propietat es.caib.helium.fitxers.arrel (carpeta arrel), aquesta columna guarda la ruta relativa del fitxer i
--   la de contingut queda buida:
--   - HEL_RETROCES_OPERACIO: dades de retrocés de cada operació, amb es.caib.helium.retroces.fitxers=true. Van a un
--     fitxer per expedient, mes i node (<arrel>/retroces/<entorn>/<tipus>/<expedient>/<yyyyMM>-<node>.pack); POSICIO,
--     LONGITUD i HASH (SHA-256) diuen on és l'entrada de l'operació dins el fitxer. Sense POSICIO, FITXER és un fitxer
--     sencer (versions de desenvolupament anteriors, un per operació). Cada fila es llegeix d'on és: canviar el mode
--     no mou les dades ja desades.
--   - HEL_DOCUMENT_STORE: auditoria arxivada (<arrel>/auditoria/...) i, amb es.caib.helium.fitxers.abast=TOTS, també
--     els documents dels expedients (<arrel>/documents/<tipus>/<expedient>/...).
--   Les files existents continuen amb el contingut a la base de dades.
-- =====================================================================================================================

ALTER TABLE HEL_DOCUMENT_STORE ADD FITXER VARCHAR2(512 CHAR);

ALTER TABLE HEL_RETROCES_OPERACIO ADD FITXER VARCHAR2(512 CHAR);
ALTER TABLE HEL_RETROCES_OPERACIO ADD POSICIO NUMBER(19);
ALTER TABLE HEL_RETROCES_OPERACIO ADD LONGITUD NUMBER(10);
ALTER TABLE HEL_RETROCES_OPERACIO ADD HASH VARCHAR2(64 CHAR);
-- La purga compta les operacions que encara referencien un fitxer abans d'esborrar-lo
CREATE INDEX HEL_RETROCES_OP_FITXER_I ON HEL_RETROCES_OPERACIO (FITXER);
-- Buida quan les dades són a un fitxer (Oracle desa un BLOB buit com a NULL)
ALTER TABLE HEL_RETROCES_OPERACIO MODIFY DADES NULL;


-- =====================================================================================================================
-- Helium 4.0.1 · Purga de l'historial del motor dels expedients finalitzats
--   La purga programada (paràmetre HISTORIC_PURGA_DIES, per defecte 15 dies després de finalitzar; -1 = no) esborra
--   el detall de l'historial de Flowable (ACT_HI_ACTINST, ACT_HI_VARINST, ACT_HI_DETAIL, ACT_HI_TSK_LOG) dels
--   expedients sense informació de retrocés, i n'anota la data aquí. Desfinalitzar l'expedient la torna a null.
-- =====================================================================================================================

ALTER TABLE HEL_EXPEDIENT ADD HISTORIC_PURGAT TIMESTAMP(6);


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


-- =====================================================================================================================
-- Helium 4.0.1 · Punts de retrocés amb nom
--   Un usuari (pestanya Registre) o un handler predefinit marca un moment de negoci ("abans d'enviar a signar"),
--   ancorat a una operació de l'auditoria: s'hi pot tornar (retrocés temporal) o comparar-ne l'estat amb un altre.
-- =====================================================================================================================

CREATE TABLE HEL_RETROCES_PUNT(
  ID                   NUMBER(19)               NOT NULL,
  EXPEDIENT_ID         NUMBER(19)               NOT NULL,
  ACCIO_ID               NUMBER(19)               NOT NULL,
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


-- =====================================================================================================================
-- Helium 4.0.1 · Versions de documents conservades per al retrocés
--   Una fila per estat anterior d'un document modificat per una operació amb retrocés (contingut dins la informació de
--   retrocés o versió de l'Arxiu). S'esborra amb la informació de retrocés (purga) i amb l'expedient.
-- =====================================================================================================================

CREATE TABLE HEL_RETROCES_DOCUMENT(
  ID                   NUMBER(19)               NOT NULL,
  EXPEDIENT_ID         NUMBER(19)               NOT NULL,
  DOCUMENT_STORE_ID    NUMBER(19)               NOT NULL,
  ACCIO_ID               NUMBER(19)               NOT NULL,
  DATA                 TIMESTAMP(6)             NOT NULL,
  ORIGEN               VARCHAR2(16 CHAR)        NOT NULL,
  ARXIU_VERSIO         VARCHAR2(64 CHAR),
  ARXIU_NOM            VARCHAR2(255 CHAR),
  CONSTRAINT HEL_RETROCES_DOCUMENT_PK PRIMARY KEY (ID)
);

CREATE INDEX HEL_RETDOC_DOCUMENT_I ON HEL_RETROCES_DOCUMENT (DOCUMENT_STORE_ID);
CREATE INDEX HEL_RETDOC_EXPEDIENT_I ON HEL_RETROCES_DOCUMENT (EXPEDIENT_ID, DATA);

CREATE SEQUENCE HEL_RETROCES_DOCUMENT_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_RETROCES_DOCUMENT TO WWW_HELIUM2;
GRANT SELECT ON HEL_RETROCES_DOCUMENT_SEQ TO WWW_HELIUM2;


-- =====================================================================================================================
-- Helium 4.0.1 · Expedients amb l'auditoria arxivada a la darrera purga
--   La pantalla d'administració del retrocés el mostra amb els altres comptadors (abans, una purga que només arxivava
--   auditoria hi deia "0 expedients").
-- =====================================================================================================================

ALTER TABLE HEL_RETROCES_PURGA ADD (ARXIVATS NUMBER(19));


-- =====================================================================================================================
-- Helium 4.0.1 · Auditoria arxivada en blocs i manifests diaris
--   Cada arxivat (expedient finalitzat, operacions antigues d'un expedient obert, consultes resumides) escriu un bloc
--   (JSON per línia, gzip): en un segment del sistema de fitxers auditoria/<tipus>/[consultes/]<yyyy>/<MM>-<node>.jsonl.gz
--   (FITXER/POSICIO/LONGITUD) o, sense sistema de fitxers, a CONTINGUT. HASH = SHA-256 del bloc. Cada dia tancat, un
--   manifest encadenat (HASH_ANTERIOR) llista els blocs amb el seu hash i, si està configurat, es signa en servidor.
-- =====================================================================================================================

CREATE TABLE HEL_AUDITORIA_BLOC(
  ID                   NUMBER(19)               NOT NULL,
  CONTINGUT_TIPUS      VARCHAR2(16 CHAR)        NOT NULL,
  EXPEDIENT_ID         NUMBER(19),
  EXPEDIENT_TIPUS_ID   NUMBER(19),
  ENTORN_ID            NUMBER(19),
  EXPEDIENT_NUMERO     VARCHAR2(255 CHAR),
  FITXER               VARCHAR2(1024 CHAR),
  POSICIO              NUMBER(19),
  LONGITUD             NUMBER(10)               NOT NULL,
  HASH                 VARCHAR2(64 CHAR)        NOT NULL,
  CONTINGUT            BLOB,
  DATA_ARXIVAT         TIMESTAMP(6)             NOT NULL,
  DATA_INICI           TIMESTAMP(6),
  DATA_FI              TIMESTAMP(6),
  FILES                NUMBER(10)               NOT NULL,
  OPERACIONS           NUMBER(10)               NOT NULL,
  SEGELL_ORDRE_MAXIM   NUMBER(19),
  MANIFEST_ID          NUMBER(19),
  CONSTRAINT HEL_AUDITORIA_BLOC_PK PRIMARY KEY (ID)
);

CREATE INDEX HEL_AUDBLOC_EXPEDIENT_I ON HEL_AUDITORIA_BLOC (EXPEDIENT_ID, CONTINGUT_TIPUS);
CREATE INDEX HEL_AUDBLOC_FITXER_I ON HEL_AUDITORIA_BLOC (FITXER);
CREATE INDEX HEL_AUDBLOC_TIPUS_I ON HEL_AUDITORIA_BLOC (EXPEDIENT_TIPUS_ID, CONTINGUT_TIPUS, DATA_ARXIVAT);
CREATE INDEX HEL_AUDBLOC_MANIFEST_I ON HEL_AUDITORIA_BLOC (MANIFEST_ID, DATA_ARXIVAT);

CREATE TABLE HEL_AUDITORIA_MANIFEST(
  ID                   NUMBER(19)               NOT NULL,
  DIA                  DATE                     NOT NULL,
  BLOCS                NUMBER(10)               NOT NULL,
  HASH                 VARCHAR2(64 CHAR)        NOT NULL,
  HASH_ANTERIOR        VARCHAR2(64 CHAR),
  FITXER               VARCHAR2(1024 CHAR),
  CONTINGUT            BLOB,
  SIGNATURA            BLOB,
  SIGNATURA_TIPUS      VARCHAR2(64 CHAR),
  DATA_SIGNATURA       TIMESTAMP(6),
  ERROR                VARCHAR2(1024 CHAR),
  DATA_CREACIO         TIMESTAMP(6)             NOT NULL,
  CONSTRAINT HEL_AUDITORIA_MANIFEST_PK PRIMARY KEY (ID)
);

CREATE SEQUENCE HEL_AUDITORIA_BLOC_SEQ START WITH 1 INCREMENT BY 50 NOCYCLE CACHE 20;
CREATE SEQUENCE HEL_AUDITORIA_MANIFEST_SEQ START WITH 1 INCREMENT BY 1 NOCYCLE NOCACHE ORDER;

GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_BLOC TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_BLOC_SEQ TO WWW_HELIUM2;
GRANT SELECT, UPDATE, INSERT, DELETE ON HEL_AUDITORIA_MANIFEST TO WWW_HELIUM2;
GRANT SELECT ON HEL_AUDITORIA_MANIFEST_SEQ TO WWW_HELIUM2;


-- -----------------------------------------------------------------------------------------------------------------
-- Helium 4.0.1 · Noms: HEL_EXPEDIENT_LOG no és un log, sinó l'auditoria de les accions dels expedients → HEL_AUDITORIA_ACCIO
--     (entitat AuditoriaAccio). Es treuen les columnes del retrocés de jBPM 3 (ESTAT, INI_RETROCES, BPM_LOGID) i les
--     columnes que hi apunten passen de LOG_ID a ACCIO_ID. El generador d'identificadors (HEL_IDGEN) segueix el nom.
-- -----------------------------------------------------------------------------------------------------------------
ALTER TABLE HEL_EXPEDIENT_LOG RENAME TO HEL_AUDITORIA_ACCIO;
ALTER TABLE HEL_AUDITORIA_ACCIO DROP (ESTAT, INI_RETROCES, BPM_LOGID);
ALTER TABLE HEL_AUDITORIA_ACCIO RENAME CONSTRAINT HEL_EXPEDIENT_LOGS_FK TO HEL_AUDITORIA_ACCIO_EXP_FK;
ALTER INDEX HEL_EXPLOG_TARGETID_I RENAME TO HEL_AUDACC_TARGETID_I;
ALTER INDEX HEL_EXPLOG_EXP_DATA_I RENAME TO HEL_AUDACC_EXP_DATA_I;
ALTER INDEX HEL_EXPLOG_TIPUS_DATA_I RENAME TO HEL_AUDACC_TIPUS_DATA_I;
ALTER INDEX HEL_EXPLOG_USUARI_DATA_I RENAME TO HEL_AUDACC_USUARI_DATA_I;
ALTER INDEX HEL_EXPLOG_PARE_I RENAME TO HEL_AUDACC_PARE_I;
ALTER INDEX HEL_EXPLOG_ENTORN_DATA_I RENAME TO HEL_AUDACC_ENTORN_DATA_I;
ALTER INDEX HEL_EXPLOG_PENDENT_I RENAME TO HEL_AUDACC_PENDENT_I;
ALTER INDEX HEL_EXPLOG_CADENA_I RENAME TO HEL_AUDACC_CADENA_I;
UPDATE HEL_IDGEN SET TAULA = 'hel_auditoria_accio' WHERE TAULA = 'hel_expedient_log';
COMMIT;
