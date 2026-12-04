-- Back up the database before running this migration.
-- Run once after the workflow-status migration; it prevents parent deletes
-- from cascading through reservations, contracts, invoices and payments.

ALTER TABLE contratlocation
    DROP FOREIGN KEY contratlocation_ibfk_1,
    ADD CONSTRAINT contratlocation_ibfk_1
        FOREIGN KEY (idReservation) REFERENCES reservation (idReservation) ON DELETE RESTRICT;

ALTER TABLE facture
    DROP FOREIGN KEY facture_ibfk_1,
    ADD CONSTRAINT facture_ibfk_1
        FOREIGN KEY (idContrat) REFERENCES contratlocation (idContrat) ON DELETE RESTRICT;

ALTER TABLE paiement
    DROP FOREIGN KEY paiement_ibfk_1,
    ADD CONSTRAINT paiement_ibfk_1
        FOREIGN KEY (idFacture) REFERENCES facture (idFacture) ON DELETE RESTRICT;

ALTER TABLE reservation
    DROP FOREIGN KEY reservation_ibfk_1,
    DROP FOREIGN KEY reservation_ibfk_2,
    ADD CONSTRAINT reservation_ibfk_1
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT,
    ADD CONSTRAINT reservation_ibfk_2
        FOREIGN KEY (idVehicule) REFERENCES vehicule (idVehicule) ON DELETE RESTRICT;

ALTER TABLE sanction
    DROP FOREIGN KEY fk_sanction_facture,
    DROP FOREIGN KEY sanction_ibfk_1,
    DROP FOREIGN KEY sanction_ibfk_2,
    ADD CONSTRAINT fk_sanction_facture
        FOREIGN KEY (idFacture) REFERENCES facture (idFacture) ON DELETE RESTRICT,
    ADD CONSTRAINT sanction_ibfk_1
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT,
    ADD CONSTRAINT sanction_ibfk_2
        FOREIGN KEY (idContrat) REFERENCES contratlocation (idContrat) ON DELETE RESTRICT;

ALTER TABLE utilisateur
    DROP FOREIGN KEY utilisateur_ibfk_1,
    ADD CONSTRAINT utilisateur_ibfk_1
        FOREIGN KEY (idClient) REFERENCES client (idClient) ON DELETE RESTRICT;
