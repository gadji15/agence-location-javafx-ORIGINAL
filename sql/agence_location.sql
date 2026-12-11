-- Agence de location de véhicules — installation et mise à niveau additive.
-- Compatible avec MySQL 8 et MariaDB 10.4+.
--
-- Ce fichier unique :
--   1. crée agence_location et les tables manquantes ;
--   2. migre les anciens statuts et les clés étrangères utiles à l'application ;
--   3. conserve les lignes existantes et ajoute des exemples seulement s'ils manquent.
--
-- Aucune table ni ligne métier n'est supprimée ou remplacée.
-- Les colonnes historiques non utilisées par le code sont conservées.
-- Les exemples sont fictifs; les comptes clients de démonstration utilisent client123.

CREATE DATABASE IF NOT EXISTS agence_location
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE agence_location;

SET NAMES utf8mb4;
SET time_zone = '+00:00';

-- =========================================================
-- Schéma final — les tables déjà présentes restent intactes
-- =========================================================

CREATE TABLE IF NOT EXISTS client (
    idClient INT NOT NULL AUTO_INCREMENT,
    nom VARCHAR(50) NOT NULL,
    prenom VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    telephone VARCHAR(20) NOT NULL,
    adresse VARCHAR(255) NULL,
    permisConduire VARCHAR(50) NULL,
    dateInscription TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (idClient),
    UNIQUE KEY uk_client_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS parking (
    idParking INT NOT NULL AUTO_INCREMENT,
    nom VARCHAR(100) NOT NULL,
    adresse VARCHAR(255) NOT NULL,
    capacite INT NOT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idParking),
    CHECK (capacite >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS vehicule (
    idVehicule INT NOT NULL AUTO_INCREMENT,
    marque VARCHAR(50) NOT NULL,
    modele VARCHAR(50) NOT NULL,
    annee INT NOT NULL,
    immatriculation VARCHAR(20) NOT NULL,
    carburant ENUM('ESSENCE','DIESEL','ELECTRIQUE','HYBRIDE','GPL') NOT NULL,
    kilometrage INT NOT NULL DEFAULT 0,
    prixJournalier DECIMAL(10,2) NOT NULL,
    statut ENUM('DISPONIBLE','LOUE','MAINTENANCE','NETTOYAGE','RESERVE')
        NOT NULL DEFAULT 'DISPONIBLE',
    idParking INT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idVehicule),
    UNIQUE KEY uk_vehicule_immatriculation (immatriculation),
    KEY idx_vehicule_parking (idParking),
    KEY idx_vehicule_statut (statut),
    KEY idx_vehicule_marque (marque),
    CONSTRAINT fk_agl_vehicule_parking
        FOREIGN KEY (idParking) REFERENCES parking (idParking) ON DELETE SET NULL,
    CHECK (annee >= 1900),
    CHECK (kilometrage >= 0),
    CHECK (prixJournalier > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS utilisateur (
    idUtilisateur INT NOT NULL AUTO_INCREMENT,
    email VARCHAR(100) NOT NULL,
    motDePasseHash VARCHAR(255) NOT NULL,
    role ENUM('ADMIN','CLIENT') NOT NULL DEFAULT 'CLIENT',
    idClient INT NULL,
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    dernierAcces TIMESTAMP NULL DEFAULT NULL,
    actif TINYINT(1) NOT NULL DEFAULT 1,
    PRIMARY KEY (idUtilisateur),
    UNIQUE KEY uk_utilisateur_email (email),
    KEY idx_utilisateur_client (idClient),
    CONSTRAINT fk_agl_utilisateur_client
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS reservation (
    idReservation INT NOT NULL AUTO_INCREMENT,
    idClient INT NOT NULL,
    idVehicule INT NOT NULL,
    dateDebut DATETIME NOT NULL,
    dateFin DATETIME NOT NULL,
    dateDemande TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    statut ENUM('EN_ATTENTE','VALIDE','REFUSEE','ANNULEE')
        NOT NULL DEFAULT 'EN_ATTENTE',
    lieuPriseEnCharge VARCHAR(255) NOT NULL,
    lieuRetour VARCHAR(255) NOT NULL,
    PRIMARY KEY (idReservation),
    KEY idx_reservation_client_date (idClient, dateDemande),
    KEY idx_reservation_vehicule_date (idVehicule, dateDebut, dateFin),
    KEY idx_reservation_statut (statut),
    CONSTRAINT fk_agl_reservation_client
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT,
    CONSTRAINT fk_agl_reservation_vehicule
        FOREIGN KEY (idVehicule) REFERENCES vehicule (idVehicule) ON DELETE RESTRICT,
    CHECK (dateFin > dateDebut)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS contratlocation (
    idContrat INT NOT NULL AUTO_INCREMENT,
    idReservation INT NOT NULL,
    dateSignature DATETIME NOT NULL,
    dateDebutEffective DATETIME NOT NULL,
    dateFinEffective DATETIME NOT NULL,
    etatRetour ENUM('BON','MOYEN','MAUVAIS') NOT NULL DEFAULT 'BON',
    kilometrageFinal INT NOT NULL DEFAULT 0,
    nombreJours INT NOT NULL DEFAULT 0,
    prixJournalier DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    sousTotal DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    fraisRetourDiffere DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    fraisCarburant DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    fraisRetard DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    fraisDegradation DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    remise DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    montantTotal DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    montantProvisoire DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    statut ENUM('EN_COURS','TERMINE','RESILIE') NOT NULL DEFAULT 'EN_COURS',
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idContrat),
    UNIQUE KEY uk_contrat_reservation (idReservation),
    KEY idx_contrat_statut_date (statut, dateFinEffective),
    CONSTRAINT fk_agl_contrat_reservation
        FOREIGN KEY (idReservation) REFERENCES reservation (idReservation) ON DELETE RESTRICT,
    CHECK (dateFinEffective > dateDebutEffective),
    CHECK (kilometrageFinal >= 0),
    CHECK (montantTotal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS facture (
    idFacture INT NOT NULL AUTO_INCREMENT,
    idContrat INT NOT NULL,
    dateEmission DATETIME NOT NULL,
    montantTotal DECIMAL(10,2) NOT NULL,
    montantPaye DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    resteAPayer DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    statut ENUM('PAYEE','NON_PAYEE') NOT NULL DEFAULT 'NON_PAYEE',
    pdfPath VARCHAR(255) NULL,
    datePaiement DATETIME NULL,
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idFacture),
    UNIQUE KEY uk_facture_contrat (idContrat),
    KEY idx_facture_statut_date (statut, dateEmission),
    CONSTRAINT fk_agl_facture_contrat
        FOREIGN KEY (idContrat) REFERENCES contratlocation (idContrat) ON DELETE RESTRICT,
    CHECK (montantTotal >= 0),
    CHECK (montantPaye >= 0),
    CHECK (resteAPayer >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS paiement (
    idPaiement INT NOT NULL AUTO_INCREMENT,
    idFacture INT NOT NULL,
    mode ENUM('ESPECE','CARTE','VIREMENT','CHEQUE','MOBILE_MONEY',
              'WAVE','ORANGE_MONEY','FREE_MONEY') NOT NULL,
    statut ENUM('EN_ATTENTE','VALIDE','ANNULEE') NOT NULL DEFAULT 'VALIDE',
    montantPaye DECIMAL(10,2) NOT NULL,
    devise VARCHAR(3) NOT NULL DEFAULT 'XOF',
    datePaiement DATETIME NOT NULL,
    referenceTransaction VARCHAR(100) NULL,
    notes TEXT NULL,
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idPaiement),
    KEY idx_paiement_facture_date (idFacture, datePaiement),
    KEY idx_paiement_statut (statut),
    CONSTRAINT fk_agl_paiement_facture
        FOREIGN KEY (idFacture) REFERENCES facture (idFacture) ON DELETE RESTRICT,
    CHECK (montantPaye > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sanction (
    idSanction INT NOT NULL AUTO_INCREMENT,
    idClient INT NOT NULL,
    idContrat INT NULL,
    idFacture INT NULL,
    type ENUM('RETARD','DEGRADATION','AUTRE') NOT NULL,
    montant DECIMAL(10,2) NOT NULL,
    description TEXT NULL,
    dateEnregistrement DATETIME NOT NULL,
    statut ENUM('ACTIVE','LEVEE','REDUITE') NOT NULL DEFAULT 'ACTIVE',
    dateCreation TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idSanction),
    KEY idx_sanction_client_date (idClient, dateEnregistrement),
    KEY idx_sanction_contrat (idContrat),
    KEY idx_sanction_facture (idFacture),
    KEY idx_sanction_statut (statut),
    CONSTRAINT fk_agl_sanction_client
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT,
    CONSTRAINT fk_agl_sanction_contrat
        FOREIGN KEY (idContrat) REFERENCES contratlocation (idContrat) ON DELETE RESTRICT,
    CONSTRAINT fk_agl_sanction_facture
        FOREIGN KEY (idFacture) REFERENCES facture (idFacture) ON DELETE RESTRICT,
    CHECK (montant >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =========================================================
-- Outils d'upgrade conditionnel pour les bases déjà créées
-- =========================================================

DROP PROCEDURE IF EXISTS _agl_ensure_column_20261206;
DROP PROCEDURE IF EXISTS _agl_ensure_fk_20261206;

DELIMITER $$

CREATE PROCEDURE _agl_ensure_column_20261206(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition TEXT
)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
    ) THEN
        SET @agl_ddl = CONCAT(
            'ALTER TABLE ', p_table,
            ' ADD COLUMN ', p_column, ' ', p_definition
        );
        PREPARE agl_stmt FROM @agl_ddl;
        EXECUTE agl_stmt;
        DEALLOCATE PREPARE agl_stmt;
    END IF;
END$$

CREATE PROCEDURE _agl_ensure_fk_20261206(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_constraint VARCHAR(64),
    IN p_ref_table VARCHAR(64),
    IN p_ref_column VARCHAR(64),
    IN p_delete_rule VARCHAR(16)
)
BEGIN
    DECLARE v_name VARCHAR(64);
    DECLARE v_rule VARCHAR(16);
    DECLARE v_ref_table VARCHAR(64);
    DECLARE v_ref_column VARCHAR(64);

    SET v_name = (
        SELECT CONSTRAINT_NAME
        FROM information_schema.KEY_COLUMN_USAGE
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND COLUMN_NAME = p_column
          AND REFERENCED_TABLE_NAME IS NOT NULL
        LIMIT 1
    );

    SET v_rule = (
        SELECT DELETE_RULE
        FROM information_schema.REFERENTIAL_CONSTRAINTS
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND CONSTRAINT_NAME = v_name
        LIMIT 1
    );

    SET v_ref_table = (
        SELECT REFERENCED_TABLE_NAME
        FROM information_schema.KEY_COLUMN_USAGE
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND CONSTRAINT_NAME = v_name
        LIMIT 1
    );

    SET v_ref_column = (
        SELECT REFERENCED_COLUMN_NAME
        FROM information_schema.KEY_COLUMN_USAGE
        WHERE CONSTRAINT_SCHEMA = DATABASE()
          AND TABLE_NAME = p_table
          AND CONSTRAINT_NAME = v_name
        LIMIT 1
    );

    IF v_name IS NULL THEN
        SET @agl_ddl = CONCAT(
            'ALTER TABLE ', p_table,
            ' ADD CONSTRAINT ', p_constraint,
            ' FOREIGN KEY (', p_column, ') REFERENCES ',
            p_ref_table, ' (', p_ref_column, ') ON DELETE ', p_delete_rule
        );
    ELSEIF v_ref_table <> p_ref_table
        OR v_ref_column <> p_ref_column
        OR NOT (
            (p_delete_rule = 'RESTRICT' AND v_rule IN ('RESTRICT','NO ACTION'))
            OR v_rule = p_delete_rule
        ) THEN
        SET @agl_ddl = CONCAT(
            'ALTER TABLE ', p_table,
            ' DROP FOREIGN KEY ', v_name,
            ', ADD CONSTRAINT ', p_constraint,
            ' FOREIGN KEY (', p_column, ') REFERENCES ',
            p_ref_table, ' (', p_ref_column, ') ON DELETE ', p_delete_rule
        );
    ELSE
        SET @agl_ddl = NULL;
    END IF;

    IF @agl_ddl IS NOT NULL THEN
        PREPARE agl_stmt FROM @agl_ddl;
        EXECUTE agl_stmt;
        DEALLOCATE PREPARE agl_stmt;
    END IF;
END$$

DELIMITER ;

-- État du schéma avant migration : utile pour convertir les anciennes colonnes
-- sans écraser les statuts ou soldes déjà enregistrés.
SET @agl_had_contract_status = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'contratlocation' AND COLUMN_NAME = 'statut'
);
SET @agl_had_contract_actif = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'contratlocation' AND COLUMN_NAME = 'actif'
);
SET @agl_had_invoice_status = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'facture' AND COLUMN_NAME = 'statut'
);
SET @agl_had_invoice_paid = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'facture' AND COLUMN_NAME = 'montantPaye'
);

CALL _agl_ensure_column_20261206('client', 'permisConduire', 'VARCHAR(50) NULL');
CALL _agl_ensure_column_20261206('client', 'actif', 'TINYINT(1) NOT NULL DEFAULT 1');
CALL _agl_ensure_column_20261206('parking', 'actif', 'TINYINT(1) NOT NULL DEFAULT 1');
CALL _agl_ensure_column_20261206('vehicule', 'idParking', 'INT NULL');
CALL _agl_ensure_column_20261206('vehicule', 'actif', 'TINYINT(1) NOT NULL DEFAULT 1');
CALL _agl_ensure_column_20261206('utilisateur', 'idClient', 'INT NULL');
CALL _agl_ensure_column_20261206('utilisateur', 'dernierAcces', 'TIMESTAMP NULL DEFAULT NULL');
CALL _agl_ensure_column_20261206('utilisateur', 'actif', 'TINYINT(1) NOT NULL DEFAULT 1');
CALL _agl_ensure_column_20261206('reservation', 'dateDemande', 'TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP');
CALL _agl_ensure_column_20261206('reservation', 'statut', 'VARCHAR(20) NULL DEFAULT ''EN_ATTENTE''');
CALL _agl_ensure_column_20261206('reservation', 'lieuPriseEnCharge', 'VARCHAR(255) NULL');
CALL _agl_ensure_column_20261206('reservation', 'lieuRetour', 'VARCHAR(255) NULL');
CALL _agl_ensure_column_20261206('contratlocation', 'montantProvisoire', 'DECIMAL(10,2) NOT NULL DEFAULT 0.00');
CALL _agl_ensure_column_20261206('contratlocation', 'statut', 'ENUM(''EN_COURS'',''TERMINE'',''RESILIE'') NOT NULL DEFAULT ''EN_COURS''');
CALL _agl_ensure_column_20261206('facture', 'montantPaye', 'DECIMAL(10,2) NOT NULL DEFAULT 0.00');
CALL _agl_ensure_column_20261206('facture', 'resteAPayer', 'DECIMAL(10,2) NOT NULL DEFAULT 0.00');
CALL _agl_ensure_column_20261206('facture', 'statut', 'ENUM(''PAYEE'',''NON_PAYEE'') NOT NULL DEFAULT ''NON_PAYEE''');
CALL _agl_ensure_column_20261206('facture', 'pdfPath', 'VARCHAR(255) NULL');
CALL _agl_ensure_column_20261206('facture', 'datePaiement', 'DATETIME NULL');
CALL _agl_ensure_column_20261206('paiement', 'statut', 'ENUM(''EN_ATTENTE'',''VALIDE'',''ANNULEE'') NOT NULL DEFAULT ''VALIDE''');
CALL _agl_ensure_column_20261206('paiement', 'devise', 'VARCHAR(3) NOT NULL DEFAULT ''XOF''');
CALL _agl_ensure_column_20261206('paiement', 'referenceTransaction', 'VARCHAR(100) NULL');
CALL _agl_ensure_column_20261206('paiement', 'notes', 'TEXT NULL');
CALL _agl_ensure_column_20261206('sanction', 'idFacture', 'INT NULL');
CALL _agl_ensure_column_20261206('sanction', 'statut', 'ENUM(''ACTIVE'',''LEVEE'',''REDUITE'') NOT NULL DEFAULT ''ACTIVE''');

-- Réservation : normalise l'ancien statut ACCEPTEE et conserve les autres états.
ALTER TABLE reservation MODIFY statut VARCHAR(20) NULL DEFAULT 'EN_ATTENTE';
UPDATE reservation
SET statut = CASE
    WHEN UPPER(COALESCE(statut, '')) IN ('ACCEPTEE','VALIDEE','APPROUVEE') THEN 'VALIDE'
    WHEN UPPER(COALESCE(statut, '')) IN ('REJETEE') THEN 'REFUSEE'
    WHEN UPPER(COALESCE(statut, '')) IN ('EN_ATTENTE','VALIDE','REFUSEE','ANNULEE')
        THEN UPPER(statut)
    ELSE 'EN_ATTENTE'
END;
ALTER TABLE reservation
    MODIFY statut ENUM('EN_ATTENTE','VALIDE','REFUSEE','ANNULEE')
    NOT NULL DEFAULT 'EN_ATTENTE';

-- Contrat : les anciennes lignes avec actif=0 deviennent terminées;
-- les réservations annulées restent associées à un contrat résilié.
ALTER TABLE contratlocation MODIFY statut VARCHAR(20) NULL DEFAULT 'EN_COURS';
SET @agl_contract_migration = IF(
    @agl_had_contract_status = 0 AND @agl_had_contract_actif > 0,
    'UPDATE contratlocation c LEFT JOIN reservation r ON r.idReservation = c.idReservation
     SET c.statut = CASE WHEN r.statut = ''ANNULEE'' THEN ''RESILIE''
                         WHEN c.actif = 1 THEN ''EN_COURS'' ELSE ''TERMINE'' END',
    IF(
        @agl_had_contract_status = 0,
        'UPDATE contratlocation c LEFT JOIN reservation r ON r.idReservation = c.idReservation
         SET c.statut = CASE WHEN r.statut = ''ANNULEE'' THEN ''RESILIE''
                             WHEN c.dateFinEffective >= CURRENT_TIMESTAMP THEN ''EN_COURS''
                             ELSE ''TERMINE'' END',
        'UPDATE contratlocation c LEFT JOIN reservation r ON r.idReservation = c.idReservation
         SET c.statut = CASE
             WHEN r.statut = ''ANNULEE'' THEN ''RESILIE''
             WHEN UPPER(COALESCE(c.statut, '''')) IN (''EN_COURS'',''TERMINE'',''RESILIE'')
                 THEN UPPER(c.statut)
             WHEN c.dateFinEffective >= CURRENT_TIMESTAMP THEN ''EN_COURS''
             ELSE ''TERMINE'' END'
    )
);
PREPARE agl_contract_stmt FROM @agl_contract_migration;
EXECUTE agl_contract_stmt;
DEALLOCATE PREPARE agl_contract_stmt;
ALTER TABLE contratlocation
    MODIFY statut ENUM('EN_COURS','TERMINE','RESILIE')
    NOT NULL DEFAULT 'EN_COURS';

-- Facture : recalcule les soldes depuis les montants conservés.
ALTER TABLE facture MODIFY statut VARCHAR(20) NULL DEFAULT 'NON_PAYEE';
UPDATE facture
SET montantPaye = CASE
    WHEN @agl_had_invoice_paid = 0 AND @agl_had_invoice_status > 0
        THEN CASE WHEN UPPER(COALESCE(statut, '')) = 'PAYEE'
                  THEN montantTotal ELSE 0 END
    ELSE COALESCE(montantPaye, 0)
END;
UPDATE facture
SET montantPaye = COALESCE(montantPaye, 0),
    resteAPayer = GREATEST(montantTotal - COALESCE(montantPaye, 0), 0);
UPDATE facture
SET statut = CASE WHEN resteAPayer = 0 THEN 'PAYEE' ELSE 'NON_PAYEE' END;
ALTER TABLE facture
    MODIFY statut ENUM('PAYEE','NON_PAYEE')
    NOT NULL DEFAULT 'NON_PAYEE';

-- Paiement : conserve les états reconnus et convertit les anciens libellés.
ALTER TABLE paiement MODIFY statut VARCHAR(20) NULL DEFAULT 'VALIDE';
UPDATE paiement
SET statut = CASE
    WHEN UPPER(COALESCE(statut, '')) IN ('EN_ATTENTE','EN ATTENTE','PENDING')
        THEN 'EN_ATTENTE'
    WHEN UPPER(COALESCE(statut, '')) IN ('ANNULEE','ANNULE','REFUSEE','REFUSE')
        THEN 'ANNULEE'
    ELSE 'VALIDE'
END;
ALTER TABLE paiement
    MODIFY statut ENUM('EN_ATTENTE','VALIDE','ANNULEE')
    NOT NULL DEFAULT 'VALIDE';

-- Sanction : garde un état compatible avec les écrans et filtres actuels.
ALTER TABLE sanction MODIFY statut VARCHAR(20) NULL DEFAULT 'ACTIVE';
UPDATE sanction
SET statut = CASE
    WHEN UPPER(COALESCE(statut, '')) IN ('LEVEE','LEVÉE','CLOTUREE','CLOTURE') THEN 'LEVEE'
    WHEN UPPER(COALESCE(statut, '')) IN ('REDUITE','REDUIT') THEN 'REDUITE'
    ELSE 'ACTIVE'
END;
ALTER TABLE sanction
    MODIFY statut ENUM('ACTIVE','LEVEE','REDUITE')
    NOT NULL DEFAULT 'ACTIVE';

-- Parking reste nullable sur un véhicule : supprimer un parking ne supprime
-- jamais le véhicule ni son historique.
ALTER TABLE vehicule MODIFY idParking INT NULL;

CALL _agl_ensure_fk_20261206(
    'vehicule','idParking','fk_agl_vehicule_parking','parking','idParking','SET NULL'
);
CALL _agl_ensure_fk_20261206(
    'utilisateur','idClient','fk_agl_utilisateur_client','client','idClient','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'reservation','idClient','fk_agl_reservation_client','client','idClient','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'reservation','idVehicule','fk_agl_reservation_vehicule','vehicule','idVehicule','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'contratlocation','idReservation','fk_agl_contrat_reservation','reservation','idReservation','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'facture','idContrat','fk_agl_facture_contrat','contratlocation','idContrat','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'paiement','idFacture','fk_agl_paiement_facture','facture','idFacture','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'sanction','idClient','fk_agl_sanction_client','client','idClient','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'sanction','idContrat','fk_agl_sanction_contrat','contratlocation','idContrat','RESTRICT'
);
CALL _agl_ensure_fk_20261206(
    'sanction','idFacture','fk_agl_sanction_facture','facture','idFacture','RESTRICT'
);

DROP PROCEDURE IF EXISTS _agl_ensure_column_20261206;
DROP PROCEDURE IF EXISTS _agl_ensure_fk_20261206;

-- =========================================================
-- Données de démonstration fictives, adaptées au Sénégal
-- =========================================================
-- Tarifs en FCFA/XOF; dates relatives au jour d'installation.
-- Les e-mails en .test et les immatriculations de ce jeu sont des exemples.

START TRANSACTION;

INSERT INTO client (nom, prenom, email, telephone, adresse, permisConduire, actif)
SELECT s.nom, s.prenom, s.email, s.telephone, s.adresse, s.permisConduire, 1
FROM (
    SELECT 'Diop' AS nom, 'Awa' AS prenom, 'client@demo.sn' AS email,
           '+221 77 000 00 01' AS telephone, 'Dakar-Plateau, Dakar' AS adresse,
           'SN-DEMO-PER-001' AS permisConduire
    UNION ALL SELECT 'Fall','Mamadou','mamadou.fall@demo.test','+221 76 000 00 02','Liberté 6, Dakar','SN-DEMO-PER-002'
    UNION ALL SELECT 'Ndiaye','Fatou','fatou.ndiaye@demo.test','+221 78 000 00 03','Grand-Yoff, Dakar','SN-DEMO-PER-003'
    UNION ALL SELECT 'Sarr','Ibrahima','ibrahima.sarr@demo.test','+221 70 000 00 04','Pikine, Dakar','SN-DEMO-PER-004'
    UNION ALL SELECT 'Ba','Aminata','aminata.ba@demo.test','+221 77 000 00 05','Thiès Centre, Thiès','SN-DEMO-PER-005'
    UNION ALL SELECT 'Gaye','Cheikh','cheikh.gaye@demo.test','+221 76 000 00 06','Médina, Dakar','SN-DEMO-PER-006'
    UNION ALL SELECT 'Diallo','Ousmane','ousmane.diallo@demo.test','+221 78 000 00 07','Saint-Louis Sor, Saint-Louis','SN-DEMO-PER-007'
    UNION ALL SELECT 'Seck','Ndeye','ndeye.seck@demo.test','+221 70 000 00 08','Kaolack Centre, Kaolack','SN-DEMO-PER-008'
    UNION ALL SELECT 'Kane','Mariama','mariama.kane@demo.test','+221 77 000 00 09','Ziguinchor Centre, Ziguinchor','SN-DEMO-PER-009'
    UNION ALL SELECT 'Faye','Boubacar','boubacar.faye@demo.test','+221 76 000 00 10','Almadies, Dakar','SN-DEMO-PER-010'
    UNION ALL SELECT 'Sy','Khady','khady.sy@demo.test','+221 78 000 00 11','Thiès Escale, Thiès','SN-DEMO-PER-011'
    UNION ALL SELECT 'Diouf','Abdoulaye','abdoulaye.diouf@demo.test','+221 70 000 00 12','Diass, Thiès','SN-DEMO-PER-012'
) AS s
WHERE NOT EXISTS (SELECT 1 FROM client c WHERE c.email = s.email);

INSERT INTO utilisateur (email, motDePasseHash, role, idClient, actif)
SELECT c.email,
       '$2a$10$3Xi3OJBPxTuyn9OvUfxJ5ez3vBW7nan35y33iujrrEh2Tq6a1KyZ.',
       'CLIENT', c.idClient, 1
FROM client c
WHERE c.email IN (
    'client@demo.sn','mamadou.fall@demo.test','fatou.ndiaye@demo.test',
    'ibrahima.sarr@demo.test','aminata.ba@demo.test','cheikh.gaye@demo.test',
    'ousmane.diallo@demo.test','ndeye.seck@demo.test','mariama.kane@demo.test',
    'boubacar.faye@demo.test','khady.sy@demo.test','abdoulaye.diouf@demo.test'
)
AND NOT EXISTS (SELECT 1 FROM utilisateur u WHERE u.email = c.email);

INSERT INTO utilisateur (email, motDePasseHash, role, idClient, actif)
SELECT 'admin@agence.com',
       '$2a$10$9gmKh4KFAJI7loilwHPrKOIjw8YEMVlfQGZ9aihueaWomJ88YlZBa',
       'ADMIN', NULL, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM utilisateur u WHERE u.email = 'admin@agence.com');

INSERT INTO parking (nom, adresse, capacite, actif)
SELECT s.nom, s.adresse, s.capacite, 1
FROM (
    SELECT 'Agence Dakar Plateau' AS nom, 'Dakar-Plateau, Dakar' AS adresse, 18 AS capacite
    UNION ALL SELECT 'Agence Dakar Almadies','Almadies, Dakar',12
    UNION ALL SELECT 'Agence AIBD - Diass','Aéroport Blaise-Diagne, Diass',10
    UNION ALL SELECT 'Agence Thiès Centre','Centre-ville, Thiès',10
    UNION ALL SELECT 'Agence Saint-Louis','Sor, Saint-Louis',8
    UNION ALL SELECT 'Agence Kaolack','Centre-ville, Kaolack',8
    UNION ALL SELECT 'Agence Ziguinchor','Centre-ville, Ziguinchor',8
) AS s
WHERE NOT EXISTS (SELECT 1 FROM parking p WHERE p.nom = s.nom);

INSERT INTO vehicule
    (marque, modele, annee, immatriculation, carburant, kilometrage,
     prixJournalier, statut, idParking, actif)
SELECT s.marque, s.modele, s.annee, s.immatriculation, s.carburant,
       s.kilometrage, s.prixJournalier, s.statut, p.idParking, s.actif
FROM (
    SELECT 'Renault' AS marque, 'Clio' AS modele, 2022 AS annee, 'AA-101-AA' AS immatriculation,
           'ESSENCE' AS carburant, 42000 AS kilometrage, 25000.00 AS prixJournalier,
           'DISPONIBLE' AS statut, 'Agence Dakar Plateau' AS parking, 1 AS actif
    UNION ALL SELECT 'Toyota','Corolla',2021,'AB-202-BA','DIESEL',78000,30000.00,'DISPONIBLE','Agence Dakar Plateau',1
    UNION ALL SELECT 'Toyota','RAV4',2023,'AC-303-CA','HYBRIDE',36000,45000.00,'LOUE','Agence Dakar Almadies',1
    UNION ALL SELECT 'Hyundai','Tucson',2021,'AD-404-DA','DIESEL',55000,50000.00,'RESERVE','Agence Dakar Almadies',1
    UNION ALL SELECT 'Kia','Picanto',2020,'AE-505-EA','ESSENCE',65000,18000.00,'DISPONIBLE','Agence AIBD - Diass',1
    UNION ALL SELECT 'Toyota','Yaris',2022,'AF-606-FA','ESSENCE',30000,22000.00,'DISPONIBLE','Agence Thiès Centre',1
    UNION ALL SELECT 'Toyota','Hilux',2021,'AG-707-GA','DIESEL',99000,65000.00,'DISPONIBLE','Agence Saint-Louis',1
    UNION ALL SELECT 'Peugeot','208',2023,'AH-808-HA','ESSENCE',48000,28000.00,'DISPONIBLE','Agence Kaolack',1
    UNION ALL SELECT 'Toyota','Land Cruiser Prado',2022,'AJ-909-JA','DIESEL',64000,95000.00,'DISPONIBLE','Agence Ziguinchor',1
    UNION ALL SELECT 'Hyundai','Kona',2024,'AK-110-KA','HYBRIDE',17000,50000.00,'DISPONIBLE','Agence Dakar Plateau',1
    UNION ALL SELECT 'Nissan','Qashqai',2020,'AL-211-LA','DIESEL',82000,40000.00,'RESERVE','Agence Thiès Centre',1
    UNION ALL SELECT 'Suzuki','Swift',2023,'AM-312-MA','ESSENCE',22000,23000.00,'RESERVE','Agence AIBD - Diass',1
    UNION ALL SELECT 'Renault','Duster',2022,'AN-413-NA','ESSENCE',93000,35000.00,'LOUE','Agence Thiès Centre',1
    UNION ALL SELECT 'Mercedes-Benz','GLC',2023,'AP-514-PA','DIESEL',12000,90000.00,'MAINTENANCE','Agence Dakar Almadies',1
    UNION ALL SELECT 'Toyota','Hiace',2020,'AQ-615-QA','DIESEL',111000,80000.00,'NETTOYAGE','Agence Kaolack',1
    UNION ALL SELECT 'Peugeot','3008',2024,'AR-716-RA','HYBRIDE',29000,48000.00,'DISPONIBLE','Agence Dakar Plateau',1
) AS s
JOIN (
    SELECT nom, MIN(idParking) AS idParking
    FROM parking
    GROUP BY nom
) p ON p.nom = s.parking
WHERE NOT EXISTS (
    SELECT 1 FROM vehicule v WHERE v.immatriculation = s.immatriculation
);

-- Les périodes sont calculées à l'import pour que le tableau de bord montre
-- à la fois des dossiers passés, en cours et à venir.
INSERT INTO reservation
    (idClient, idVehicule, dateDebut, dateFin, dateDemande, statut,
     lieuPriseEnCharge, lieuRetour)
SELECT c.idClient, v.idVehicule, s.dateDebut, s.dateFin, s.dateDemande, s.statut,
       s.lieuPriseEnCharge, s.lieuRetour
FROM (
    SELECT 'client@demo.sn' AS email, 'AA-101-AA' AS immatriculation,
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 90 DAY),'10:00:00') AS dateDebut,
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 87 DAY),'10:00:00') AS dateFin,
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 96 DAY),'09:00:00') AS dateDemande,
           'VALIDE' AS statut, 'Agence Dakar Plateau' AS lieuPriseEnCharge,
           'Agence Dakar Plateau' AS lieuRetour
    UNION ALL SELECT 'mamadou.fall@demo.test','AB-202-BA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 70 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 66 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 76 DAY),'11:00:00'),
           'VALIDE','Agence Dakar Plateau','Agence Dakar Almadies'
    UNION ALL SELECT 'fatou.ndiaye@demo.test','AC-303-CA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),'10:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 4 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 10 DAY),'10:00:00'),
           'VALIDE','Agence Dakar Almadies','Agence Dakar Almadies'
    UNION ALL SELECT 'ibrahima.sarr@demo.test','AD-404-DA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 5 DAY),'09:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 7 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 2 DAY),'14:00:00'),
           'EN_ATTENTE','Agence Dakar Almadies','Agence Dakar Almadies'
    UNION ALL SELECT 'aminata.ba@demo.test','AE-505-EA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 12 DAY),'08:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 14 DAY),'08:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 4 DAY),'12:00:00'),
           'REFUSEE','Agence AIBD - Diass','Agence AIBD - Diass'
    UNION ALL SELECT 'cheikh.gaye@demo.test','AF-606-FA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 20 DAY),'10:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 22 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),'15:00:00'),
           'ANNULEE','Agence Thiès Centre','Agence Thiès Centre'
    UNION ALL SELECT 'ousmane.diallo@demo.test','AG-707-GA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 30 DAY),'09:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 32 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 6 DAY),'10:00:00'),
           'ANNULEE','Agence Saint-Louis','Agence Saint-Louis'
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 25 DAY),'08:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 23 DAY),'08:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 31 DAY),'10:00:00'),
           'VALIDE','Agence Kaolack','Agence Kaolack'
    UNION ALL SELECT 'mariama.kane@demo.test','AJ-909-JA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 18 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 15 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 24 DAY),'09:00:00'),
           'VALIDE','Agence Ziguinchor','Agence Ziguinchor'
    UNION ALL SELECT 'boubacar.faye@demo.test','AK-110-KA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 10 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 18 DAY),'11:00:00'),
           'VALIDE','Agence Dakar Plateau','Agence Dakar Plateau'
    UNION ALL SELECT 'client@demo.sn','AL-211-LA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 8 DAY),'09:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 10 DAY),'09:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY),'12:00:00'),
           'EN_ATTENTE','Agence Thiès Centre','Agence Dakar Plateau'
    UNION ALL SELECT 'abdoulaye.diouf@demo.test','AM-312-MA',
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 6 DAY),'08:00:00'),
           TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 9 DAY),'08:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 7 DAY),'10:00:00'),
           'VALIDE','Agence AIBD - Diass','Agence AIBD - Diass'
    UNION ALL SELECT 'khady.sy@demo.test','AN-413-NA',
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 5 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 2 DAY),'10:00:00'),
           TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 12 DAY),'10:00:00'),
           'VALIDE','Agence Thiès Centre','Agence Thiès Centre'
) AS s
JOIN client c ON c.email = s.email
JOIN vehicule v ON v.immatriculation = s.immatriculation
WHERE NOT EXISTS (
    SELECT 1 FROM reservation r
    WHERE r.idClient = c.idClient
      AND r.idVehicule = v.idVehicule
      AND r.lieuPriseEnCharge = s.lieuPriseEnCharge
      AND r.lieuRetour = s.lieuRetour
);

-- Contrats : les acceptations ont un contrat; une réservation annulée après
-- acceptation conserve son contrat résilié; une échéance passée reste à clôturer.
INSERT INTO contratlocation
    (idReservation, dateSignature, dateDebutEffective, dateFinEffective, etatRetour,
     kilometrageFinal, nombreJours, prixJournalier, sousTotal, fraisRetourDiffere,
     fraisCarburant, fraisRetard, fraisDegradation, remise, montantTotal,
     montantProvisoire, statut)
SELECT r.idReservation,
       DATE_ADD(r.dateDemande, INTERVAL 1 DAY),
       r.dateDebut, r.dateFin, s.etatRetour, s.kilometrageFinal,
       GREATEST(TIMESTAMPDIFF(DAY, r.dateDebut, r.dateFin) + 1, 1),
       v.prixJournalier,
       v.prixJournalier * GREATEST(TIMESTAMPDIFF(DAY, r.dateDebut, r.dateFin) + 1, 1),
       s.fraisRetourDiffere, s.fraisCarburant, s.fraisRetard, s.fraisDegradation, s.remise,
       GREATEST(
           v.prixJournalier * GREATEST(TIMESTAMPDIFF(DAY, r.dateDebut, r.dateFin) + 1, 1)
           + s.fraisRetourDiffere + s.fraisCarburant + s.fraisRetard + s.fraisDegradation
           - s.remise, 0
       ),
       v.prixJournalier * GREATEST(TIMESTAMPDIFF(DAY, r.dateDebut, r.dateFin) + 1, 1),
       s.statut
FROM (
    SELECT 'client@demo.sn' AS email, 'AA-101-AA' AS immatriculation,
           'Agence Dakar Plateau' AS lieuPriseEnCharge,
           'Agence Dakar Plateau' AS lieuRetour,
           'BON' AS etatRetour, 40750 AS kilometrageFinal,
           0.00 AS fraisRetourDiffere, 0.00 AS fraisCarburant, 0.00 AS fraisRetard,
           0.00 AS fraisDegradation, 0.00 AS remise, 'TERMINE' AS statut
    UNION ALL SELECT 'mamadou.fall@demo.test','AB-202-BA','Agence Dakar Plateau','Agence Dakar Almadies','MAUVAIS',75800,
           0,0,0,18000,0,'TERMINE'
    UNION ALL SELECT 'fatou.ndiaye@demo.test','AC-303-CA','Agence Dakar Almadies','Agence Dakar Almadies','BON',0,
           0,0,0,0,0,'EN_COURS'
    UNION ALL SELECT 'ousmane.diallo@demo.test','AG-707-GA','Agence Saint-Louis','Agence Saint-Louis','BON',0,
           0,0,0,0,0,'RESILIE'
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA','Agence Kaolack','Agence Kaolack','MOYEN',48100,
           0,0,12000,0,0,'TERMINE'
    UNION ALL SELECT 'mariama.kane@demo.test','AJ-909-JA','Agence Ziguinchor','Agence Ziguinchor','MAUVAIS',62700,
           0,0,0,8000,0,'TERMINE'
    UNION ALL SELECT 'boubacar.faye@demo.test','AK-110-KA','Agence Dakar Plateau','Agence Dakar Plateau','BON',16800,
           0,0,0,0,0,'TERMINE'
    UNION ALL SELECT 'abdoulaye.diouf@demo.test','AM-312-MA','Agence AIBD - Diass','Agence AIBD - Diass','BON',0,
           0,0,0,0,0,'EN_COURS'
    UNION ALL SELECT 'khady.sy@demo.test','AN-413-NA','Agence Thiès Centre','Agence Thiès Centre','BON',0,
           0,0,0,0,0,'EN_COURS'
) AS s
JOIN client c ON c.email = s.email
JOIN vehicule v ON v.immatriculation = s.immatriculation
JOIN reservation r ON r.idClient = c.idClient
                 AND r.idVehicule = v.idVehicule
                 AND r.lieuPriseEnCharge = s.lieuPriseEnCharge
                 AND r.lieuRetour = s.lieuRetour
WHERE r.statut IN ('VALIDE','ANNULEE')
  AND NOT EXISTS (
      SELECT 1 FROM contratlocation existing
      WHERE existing.idReservation = r.idReservation
  );

-- Factures de clôture : total identique au contrat et paiements cohérents.
INSERT INTO facture
    (idContrat, dateEmission, montantTotal, montantPaye, resteAPayer,
     statut, datePaiement)
SELECT c.idContrat,
       DATE_ADD(c.dateFinEffective, INTERVAL 1 HOUR),
       c.montantTotal,
       CASE s.paid_kind
           WHEN 'FULL' THEN c.montantTotal
           WHEN 'PARTIAL_100000' THEN 100000.00
           WHEN 'PARTIAL_35000' THEN 35000.00
           ELSE 0.00
       END,
       CASE s.paid_kind
           WHEN 'FULL' THEN 0.00
           WHEN 'PARTIAL_100000' THEN GREATEST(c.montantTotal - 100000.00, 0)
           WHEN 'PARTIAL_35000' THEN GREATEST(c.montantTotal - 35000.00, 0)
           ELSE c.montantTotal
       END,
       CASE WHEN s.paid_kind = 'FULL' THEN 'PAYEE' ELSE 'NON_PAYEE' END,
       CASE WHEN s.paid_kind = 'FULL'
            THEN DATE_ADD(c.dateFinEffective, INTERVAL s.paid_offset_hours HOUR) ELSE NULL END
FROM (
    SELECT 'client@demo.sn' AS email, 'AA-101-AA' AS immatriculation,
           'Agence Dakar Plateau' AS lieuPriseEnCharge,
           'Agence Dakar Plateau' AS lieuRetour,
           'FULL' AS paid_kind, 49 AS paid_offset_hours
    UNION ALL SELECT 'mamadou.fall@demo.test','AB-202-BA','Agence Dakar Plateau','Agence Dakar Almadies','PARTIAL_100000',0
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA','Agence Kaolack','Agence Kaolack','NONE',0
    UNION ALL SELECT 'mariama.kane@demo.test','AJ-909-JA','Agence Ziguinchor','Agence Ziguinchor','FULL',25
    UNION ALL SELECT 'boubacar.faye@demo.test','AK-110-KA','Agence Dakar Plateau','Agence Dakar Plateau','PARTIAL_35000',0
) AS s
JOIN client cl ON cl.email = s.email
JOIN vehicule v ON v.immatriculation = s.immatriculation
JOIN reservation r ON r.idClient = cl.idClient AND r.idVehicule = v.idVehicule
                  AND r.lieuPriseEnCharge = s.lieuPriseEnCharge
                  AND r.lieuRetour = s.lieuRetour
JOIN contratlocation c ON c.idReservation = r.idReservation
WHERE c.statut = 'TERMINE'
  AND NOT EXISTS (
      SELECT 1 FROM facture f WHERE f.idContrat = c.idContrat
  );

-- Paiements : validés, en attente et annulés; seules les lignes validées
-- participent au montant réglé des factures.
INSERT INTO paiement
    (idFacture, mode, statut, montantPaye, devise, datePaiement,
     referenceTransaction, notes)
SELECT f.idFacture, s.mode, s.statut, s.montantPaye, 'XOF',
       DATE_ADD(f.dateEmission, INTERVAL s.delaiJour DAY),
       s.referenceTransaction, s.notes
FROM (
    SELECT 'client@demo.sn' AS email, 'AA-101-AA' AS immatriculation,
           'WAVE' AS mode, 'VALIDE' AS statut, 60000.00 AS montantPaye,
           1 AS delaiJour, 'DEMO-AGL-001' AS referenceTransaction,
           'Acompte Wave de démonstration' AS notes,
           'Agence Dakar Plateau' AS lieuPriseEnCharge,
           'Agence Dakar Plateau' AS lieuRetour
    UNION ALL SELECT 'client@demo.sn','AA-101-AA','ESPECE','VALIDE',40000.00,
           2,'DEMO-AGL-002','Solde réglé à l’agence','Agence Dakar Plateau','Agence Dakar Plateau'
    UNION ALL SELECT 'mamadou.fall@demo.test','AB-202-BA','ORANGE_MONEY','VALIDE',100000.00,
           1,'DEMO-AGL-003','Paiement partiel; solde restant dû','Agence Dakar Plateau','Agence Dakar Almadies'
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA','WAVE','EN_ATTENTE',20000.00,
           1,'DEMO-AGL-004','Paiement déclaré, confirmation en attente','Agence Kaolack','Agence Kaolack'
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA','ESPECE','ANNULEE',10000.00,
           2,'DEMO-AGL-005','Écriture annulée conservée dans l’historique','Agence Kaolack','Agence Kaolack'
    UNION ALL SELECT 'mariama.kane@demo.test','AJ-909-JA','WAVE','VALIDE',388000.00,
           1,'DEMO-AGL-006','Facture réglée','Agence Ziguinchor','Agence Ziguinchor'
    UNION ALL SELECT 'boubacar.faye@demo.test','AK-110-KA','VIREMENT','VALIDE',35000.00,
           1,'DEMO-AGL-007','Premier versement; solde restant dû','Agence Dakar Plateau','Agence Dakar Plateau'
) AS s
JOIN client cl ON cl.email = s.email
JOIN vehicule v ON v.immatriculation = s.immatriculation
JOIN reservation r ON r.idClient = cl.idClient AND r.idVehicule = v.idVehicule
                  AND r.lieuPriseEnCharge = s.lieuPriseEnCharge
                  AND r.lieuRetour = s.lieuRetour
JOIN contratlocation c ON c.idReservation = r.idReservation
JOIN facture f ON f.idContrat = c.idContrat
WHERE NOT EXISTS (
    SELECT 1 FROM paiement p
    WHERE p.referenceTransaction = s.referenceTransaction
);

-- Les sanctions sont rattachées au dossier et à la facture correspondants.
INSERT INTO sanction
    (idClient, idContrat, idFacture, type, montant, description,
     dateEnregistrement, statut)
SELECT cl.idClient, c.idContrat, f.idFacture, s.type, s.montant,
       s.description, DATE_ADD(c.dateFinEffective, INTERVAL 1 HOUR), s.statut
FROM (
    SELECT 'mamadou.fall@demo.test' AS email, 'AB-202-BA' AS immatriculation,
           'DEGRADATION' AS type, 18000.00 AS montant,
           'Dégât constaté au retour; montant inclus dans la facture.' AS description,
           'ACTIVE' AS statut,
           'Agence Dakar Plateau' AS lieuPriseEnCharge,
           'Agence Dakar Almadies' AS lieuRetour
    UNION ALL SELECT 'ndeye.seck@demo.test','AH-808-HA','RETARD',12000.00,
           'Retour tardif; montant inclus dans la facture.' ,'ACTIVE','Agence Kaolack','Agence Kaolack'
    UNION ALL SELECT 'mariama.kane@demo.test','AJ-909-JA','DEGRADATION',8000.00,
           'Dégradation facturée puis réglée.' ,'LEVEE','Agence Ziguinchor','Agence Ziguinchor'
) AS s
JOIN client cl ON cl.email = s.email
JOIN vehicule v ON v.immatriculation = s.immatriculation
JOIN reservation r ON r.idClient = cl.idClient AND r.idVehicule = v.idVehicule
                  AND r.lieuPriseEnCharge = s.lieuPriseEnCharge
                  AND r.lieuRetour = s.lieuRetour
JOIN contratlocation c ON c.idReservation = r.idReservation
JOIN facture f ON f.idContrat = c.idContrat
WHERE NOT EXISTS (
    SELECT 1 FROM sanction existing
    WHERE existing.idFacture = f.idFacture
      AND existing.type = s.type
      AND existing.description = s.description
);

COMMIT;

-- Correspondance avec les entités du projet :
-- Client, Parking, Vehicule, Reservation, Contrat, Facture, Paiement, Sanction.
-- utilisateur est la table technique d'authentification utilisée par SessionManager.
-- Les lieux de prise en charge/retour restent des libellés texte, comme dans le code
-- et le diagramme actuel; les références métier sont garanties par les clés étrangères.
