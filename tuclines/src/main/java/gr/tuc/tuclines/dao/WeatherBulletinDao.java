package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.WeatherBulletin;
import java.time.LocalDateTime;
import java.util.List;

public interface WeatherBulletinDao extends Dao<WeatherBulletin, String> {
    /** Δελτία ενός λιμανιού που καλύπτουν τη στιγμή t. */
    List<WeatherBulletin> findActive(String portId, LocalDateTime t);
}
