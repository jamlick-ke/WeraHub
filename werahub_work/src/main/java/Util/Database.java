package Util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * Hands out JDBC {@link Connection}s for the application.
 *
 * <p>When Spring Boot is running, {@code app.DataSourceBridge} injects the auto-configured,
 * connection-pooled {@link DataSource} via {@link #setDataSource(DataSource)} and every connection
 * is borrowed from that pool. When no {@link DataSource} has been set (for example in unit tests or
 * a non-Spring context) the helper falls back to a direct {@link DriverManager} connection built
 * from the credentials resolved by {@link AppConfig}.
 *
 * <p>The Oracle JDBC driver bundled in {@code ojdbc11} registers itself automatically through the
 * JDBC 4 {@link java.util.ServiceLoader} mechanism, so the legacy {@code Class.forName(...)} call is
 * intentionally omitted.
 */
public final class Database {
    private static volatile DataSource dataSource;

    private Database() {
    }

    /** Installs the Spring-managed {@link DataSource}. Passing {@code null} restores the fallback. */
    public static void setDataSource(DataSource ds) {
        dataSource = ds;
    }

    public static Connection getConnection() throws SQLException {
        DataSource ds = dataSource;
        if (ds != null) {
            return ds.getConnection();
        }
        return DriverManager.getConnection(AppConfig.dbUrl(), AppConfig.dbUser(), AppConfig.dbPassword());
    }
}
