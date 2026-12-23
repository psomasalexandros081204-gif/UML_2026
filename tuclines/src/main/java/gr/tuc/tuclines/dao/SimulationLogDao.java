package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.SimulationLogEntry;
import java.util.List;

public interface SimulationLogDao extends Dao<SimulationLogEntry, String> {
    /** Οι τελευταίες n εγγραφές, παλαιότερες πρώτες. */
    List<SimulationLogEntry> latest(int n);
}
