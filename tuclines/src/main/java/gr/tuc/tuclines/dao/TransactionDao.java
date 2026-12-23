package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.TxStatus;
import java.util.List;

public interface TransactionDao extends Dao<FinancialTransaction, String> {
    List<FinancialTransaction> findByBooking(String bookingId);
    List<FinancialTransaction> findByAgency(String agencyId);
    List<FinancialTransaction> findByStatus(TxStatus status);
}
