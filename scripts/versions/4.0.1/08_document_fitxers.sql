-- =====================================================================================================================
-- Helium 4.0.1 · Contingut al sistema de fitxers (MagatzemFitxers)
--   Amb la propietat es.caib.helium.fitxers.arrel (carpeta arrel), aquesta columna guarda la ruta relativa del fitxer i
--   la de contingut queda buida:
--   - HEL_RETROCES_OPERACIO: dades de retrocés de cada operació (<arrel>/retroces/<tipus>/<expedient>/...).
--   - HEL_DOCUMENT_STORE: auditoria arxivada (<arrel>/auditoria/...) i, amb es.caib.helium.fitxers.abast=TOTS, també
--     els documents dels expedients (<arrel>/documents/<tipus>/<expedient>/...).
--   Les files existents continuen amb el contingut a la base de dades.
-- =====================================================================================================================

ALTER TABLE HEL_DOCUMENT_STORE ADD FITXER VARCHAR2(512 CHAR);

ALTER TABLE HEL_RETROCES_OPERACIO ADD FITXER VARCHAR2(512 CHAR);
-- Buida quan les dades són a un fitxer (Oracle desa un BLOB buit com a NULL)
ALTER TABLE HEL_RETROCES_OPERACIO MODIFY DADES NULL;
