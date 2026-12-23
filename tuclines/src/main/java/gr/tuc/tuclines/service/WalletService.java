package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.AgencyDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.TxType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/** Λογαριασμοί πρακτορείων (ΚΠ-ΠΡΑ-2..4). Κάθε κίνηση καταγράφεται ως FinancialTransaction. */
public class WalletService {
    private final AgencyDao agencies;
    private final TransactionDao transactions;
    private final IdGenerator ids;
    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public WalletService(AgencyDao agencies, TransactionDao transactions, IdGenerator ids) {
        this.agencies = agencies; this.transactions = transactions; this.ids = ids;
    }

    public Agency agency(String id) {
        return agencies.findById(id).orElseThrow(() -> new BusinessException("Άγνωστο πρακτορείο " + id));
    }

    public <T> T withAgency(String agencyId, Supplier<T> action) {
        ReentrantLock l = locks.computeIfAbsent(agencyId, k -> new ReentrantLock());
        l.lock();
        try { return action.get(); } finally { l.unlock(); }
    }

    /** Έκδοση: αύξηση οφειλής κατά το καθαρό ποσό. */
    public FinancialTransaction debit(Agency a, BigDecimal net, String bookingId, LocalDateTime now) {
        return withAgency(a.getId(), () -> {
            a.getWallet().debit(net);
            return record(a, TxType.AGENCY_DEBIT, net, bookingId, now);
        });
    }

    /** Επιστροφή χρημάτων σε πρακτορείο: μείωση οφειλής. Η συναλλαγή την καταγράφει το RefundService. */
    public void credit(Agency a, BigDecimal amount) {
        withAgency(a.getId(), () -> {
            a.getWallet().credit(amount);
            agencies.save(a);
            return null;
        });
    }

    /** Ειδοποίηση εξόφλησης. */
    public FinancialTransaction settle(Agency a, BigDecimal amount, LocalDateTime now) {
        return withAgency(a.getId(), () -> {
            a.getWallet().settle(amount);
            return record(a, TxType.AGENCY_SETTLEMENT, amount, null, now);
        });
    }

    private FinancialTransaction record(Agency a, TxType type, BigDecimal amount, String bookingId, LocalDateTime now) {
        FinancialTransaction tx = new FinancialTransaction(ids.nextId("TX"), type, amount, bookingId, null, a.getId(), null, now);
        tx.markSuccess(null, now);
        transactions.save(tx);
        agencies.save(a);
        return tx;
    }
}
