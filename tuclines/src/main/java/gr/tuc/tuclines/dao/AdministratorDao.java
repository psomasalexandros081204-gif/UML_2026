package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Administrator;
import java.util.Optional;

public interface AdministratorDao extends Dao<Administrator, String> {
    Optional<Administrator> findByUsername(String username);
}
