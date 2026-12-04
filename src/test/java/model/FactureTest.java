package model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FactureTest {

    @Test
    void identifiesPartialPaymentFromAmountsWithoutThirdStatus() {
        Facture facture = new Facture();
        facture.setStatut(Facture.STATUT_NON_PAYEE);
        facture.setMontantTotal(100);
        facture.setMontantPaye(35);
        facture.setResteAPayer(65);

        assertTrue(facture.isPartiellementPayee());
    }

    @Test
    void zeroOrFullyPaidInvoicesAreNotPartial() {
        Facture facture = new Facture();
        facture.setStatut(Facture.STATUT_NON_PAYEE);
        facture.setMontantTotal(100);
        facture.setResteAPayer(100);
        assertFalse(facture.isPartiellementPayee());

        facture.setStatut(Facture.STATUT_PAYEE);
        facture.setMontantPaye(100);
        facture.setResteAPayer(0);
        assertFalse(facture.isPartiellementPayee());
    }
}
