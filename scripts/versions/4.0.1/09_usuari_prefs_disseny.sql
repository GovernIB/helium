-- =====================================================================================================================
-- Helium 4.0.1 · Preferència d'usuari (El meu perfil): navegació de les pantalles de disseny (tipus d'expedient i
-- definició de procés) amb menú lateral plegable (0 o null, per defecte) o amb pestanyes (1).
-- =====================================================================================================================
ALTER TABLE HEL_USUARI_PREFS ADD (DISSENY_PESTANYES NUMBER(1));
