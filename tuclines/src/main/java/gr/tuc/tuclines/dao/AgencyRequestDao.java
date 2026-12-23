package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.AgencyRequest;
import java.util.List;

public interface AgencyRequestDao extends Dao<AgencyRequest, String> {
    List<AgencyRequest> findByAgency(String agencyId);
}
