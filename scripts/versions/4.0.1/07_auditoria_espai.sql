-- =====================================================================================================================
-- Helium 4.0.1 · Auditoria: menys espai i menys manteniment d'índexs a HEL_EXPEDIENT_LOG
--   1. HEL_EXPLOG_EXPID_I (EXPEDIENT_ID) és redundant: HEL_EXPLOG_EXP_DATA_I (EXPEDIENT_ID, DATA) comença per la
--      mateixa columna i serveix les mateixes consultes i la clau forana cap a HEL_EXPEDIENT.
--   2. Les files pendents de segellar es troben amb un índex que només conté aquestes files (l'expressió dona null a
--      les segellades i Oracle no indexa les claus nul·les), en lloc de HEL_EXPLOG_SEGELL_I, que tenia una entrada
--      per cada fila de la taula. L'expressió ha de coincidir amb la de ExpedientLoggerRepository.findPendentsSegellar.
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
