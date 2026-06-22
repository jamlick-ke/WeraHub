package app;

import Util.Database;
import javax.sql.DataSource;
import org.springframework.stereotype.Component;

/**
 * Hands the Spring-managed (HikariCP) {@link DataSource} to the static {@code Util.Database} helper
 * so the existing servlets obtain pooled connections without being rewritten. When the application
 * runs outside Spring (e.g. unit tests) the helper falls back to a direct {@code DriverManager}
 * connection built from {@code Util.AppConfig}.
 */
@Component
public class DataSourceBridge {
    public DataSourceBridge(DataSource dataSource) {
        Database.setDataSource(dataSource);
    }
}
