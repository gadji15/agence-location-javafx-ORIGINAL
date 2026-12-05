ALTER TABLE utilisateur
    ADD COLUMN tentativesConnexion SMALLINT UNSIGNED NOT NULL DEFAULT 0 AFTER actif,
    ADD COLUMN verrouilleJusquA DATETIME NULL AFTER tentativesConnexion;
