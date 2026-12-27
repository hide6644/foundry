package dev.foundry.security;

import javax.sql.DataSource;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;

public class FoundryPersistentTokenRepository extends JdbcTokenRepositoryImpl {

    public FoundryPersistentTokenRepository(DataSource dataSource) {
        setDataSource(dataSource);
    }

    public void removeTokenBySeries(String series) {
        if (series == null || series.isBlank()) {
            return;
        }
        getJdbcTemplate().update("DELETE FROM persistent_logins WHERE series = ?", series);
    }
}
