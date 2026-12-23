package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Customer;
import java.util.Optional;

public interface CustomerDao extends Dao<Customer, String> {
    Optional<Customer> findByUsername(String username);
}
