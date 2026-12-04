-- Back up the database before running this migration.
-- Run once on an existing agence_location database before starting the updated app.

ALTER TABLE reservation
    MODIFY statut VARCHAR(20) NULL DEFAULT 'EN_ATTENTE';

UPDATE reservation
SET statut = 'VALIDE'
WHERE statut = 'ACCEPTEE';

UPDATE reservation
SET statut = 'EN_ATTENTE'
WHERE statut IS NULL;

ALTER TABLE reservation
    MODIFY statut ENUM('EN_ATTENTE', 'VALIDE', 'REFUSEE', 'ANNULEE')
    NOT NULL DEFAULT 'EN_ATTENTE';

ALTER TABLE contratlocation
    ADD COLUMN statut ENUM('EN_COURS', 'TERMINE', 'RESILIE')
    NOT NULL DEFAULT 'EN_COURS' AFTER montantProvisoire;

UPDATE contratlocation c
LEFT JOIN reservation r ON r.idReservation = c.idReservation
SET c.statut = CASE
    WHEN r.statut = 'ANNULEE' THEN 'RESILIE'
    WHEN c.actif = 1 THEN 'EN_COURS'
    ELSE 'TERMINE'
END;

ALTER TABLE contratlocation
    DROP COLUMN actif;

ALTER TABLE facture
    MODIFY statut VARCHAR(20) NULL DEFAULT 'IMPAYEE';

UPDATE facture
SET montantPaye = COALESCE(montantPaye, 0),
    resteAPayer = GREATEST(montantTotal - COALESCE(montantPaye, 0), 0);

UPDATE facture
SET statut = CASE
    WHEN resteAPayer = 0 THEN 'PAYEE'
    ELSE 'NON_PAYEE'
END;

ALTER TABLE facture
    MODIFY statut ENUM('PAYEE', 'NON_PAYEE')
    NOT NULL DEFAULT 'NON_PAYEE';
