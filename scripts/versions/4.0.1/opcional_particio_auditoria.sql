-- =====================================================================================================================
-- Helium 4.0.1 · OPCIONAL: partició per mes de l'auditoria i del retrocés
--
-- NOMÉS si la base de dades té l'opció Oracle Partitioning (Enterprise Edition + llicència de l'opció; Exadata és
-- Enterprise Edition però l'opció es llicencia a part: confirmeu-ho abans). Requereix Oracle 12.2 o superior
-- (conversió en línia). L'aplicació funciona igual amb les taules particionades o sense.
--
-- Què aporta:
--   - Les files noves de cada mes van a una partició nova: la taula no es fragmenta amb els DELETE de la purga.
--   - El DBA pot eliminar o comprimir particions antigues senceres (p. ex. ALTER TABLE ... DROP PARTITION ...
--     UPDATE INDEXES) quan totes les seves files ja s'haurien de purgar, sense generar redo per fila.
--   - Les consultes per data (pantalla /auditoria, retenció) llegeixen només les particions del període.
-- Què NO canvia: la purga de l'aplicació continua esborrant per expedient (regles per tipus), amb DELETE.
--
-- Atenció: en una taula d'auditoria segellada, eliminar particions trenca les cadenes de segells dels expedients
-- afectats (la verificació ho detectarà). Feu-ho només amb files ja arxivades o dins el període de retenció
-- (AUDITORIA_PURGA_ANYS), i preferiblement amb la retenció de l'aplicació.
--
-- Els índexs es mantenen globals (UPDATE INDEXES); la conversió pot trigar en taules grans: executeu-la en una
-- finestra de manteniment.
-- =====================================================================================================================

ALTER TABLE HEL_AUDITORIA_ACCIO MODIFY
  PARTITION BY RANGE (DATA) INTERVAL (NUMTOYMINTERVAL(1, 'MONTH'))
  (PARTITION HEL_AUDACC_P0 VALUES LESS THAN (TIMESTAMP '2026-01-01 00:00:00'))
  ONLINE UPDATE INDEXES;

ALTER TABLE HEL_RETROCES_OPERACIO MODIFY
  PARTITION BY RANGE (DATA) INTERVAL (NUMTOYMINTERVAL(1, 'MONTH'))
  (PARTITION HEL_RETROP_P0 VALUES LESS THAN (TIMESTAMP '2026-01-01 00:00:00'))
  ONLINE UPDATE INDEXES;
