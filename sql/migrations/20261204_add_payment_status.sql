-- À exécuter une seule fois après sauvegarde de la base existante.
-- Les paiements déjà enregistrés restent valides et sont conservés.
ALTER TABLE paiement
    ADD COLUMN statut ENUM('EN_ATTENTE', 'VALIDE', 'ANNULEE')
    NOT NULL DEFAULT 'VALIDE' AFTER mode;
