package gr.tuc.tuclines.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AgencyWalletTest {

    @Test
    void netAmountIsPriceMinusCommission() {
        Agency a = new Agency("AG", "Test", new BigDecimal("0.10"), new AgencyWallet(new BigDecimal("500")));
        assertEquals(new BigDecimal("90.00"), a.netAmount(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("46.80"), a.netAmount(new BigDecimal("52.00")));
    }

    @Test
    void issueOverCreditLimitIsRejected() {
        AgencyWallet w = new AgencyWallet(new BigDecimal("300.00"));
        w.debit(new BigDecimal("250.00"));
        assertFalse(w.canDebit(new BigDecimal("50.01")));
        assertTrue(w.canDebit(new BigDecimal("50.00")));
        assertThrows(IllegalStateException.class, () -> w.debit(new BigDecimal("60.00")));
        assertEquals(new BigDecimal("250.00"), w.getOwed());
    }

    @Test
    void refundAndSettlementReduceDebt() {
        AgencyWallet w = new AgencyWallet(new BigDecimal("300.00"));
        w.debit(new BigDecimal("200.00"));
        w.credit(new BigDecimal("50.00"));
        w.settle(new BigDecimal("100.00"));
        assertEquals(new BigDecimal("50.00"), w.getOwed());
        assertEquals(new BigDecimal("250.00"), w.available());
    }

    @Test
    void amountsMustBePositive() {
        AgencyWallet w = new AgencyWallet(new BigDecimal("300.00"));
        assertThrows(IllegalArgumentException.class, () -> w.settle(BigDecimal.ZERO));
    }
}
