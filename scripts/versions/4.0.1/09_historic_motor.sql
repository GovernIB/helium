-- =====================================================================================================================
-- Helium 4.0.1 · Purga de l'historial del motor dels expedients finalitzats
--   La purga programada (paràmetre HISTORIC_PURGA_DIES, per defecte 15 dies després de finalitzar; -1 = no) esborra
--   el detall de l'historial de Flowable (ACT_HI_ACTINST, ACT_HI_VARINST, ACT_HI_DETAIL, ACT_HI_TSK_LOG) dels
--   expedients sense informació de retrocés, i n'anota la data aquí. Desfinalitzar l'expedient la torna a null.
-- =====================================================================================================================

ALTER TABLE HEL_EXPEDIENT ADD HISTORIC_PURGAT TIMESTAMP(6);
