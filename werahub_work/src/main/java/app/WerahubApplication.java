package app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point for Wera Hub.
 *
 * <p>The application runs on an embedded Tomcat server. The existing Jakarta servlets and the
 * {@code SecurityFilter} are registered with the container in {@link WebConfig}, and the JDBC
 * {@code DataSource} auto-configured by Spring Boot is bridged to {@code Util.Database} by
 * {@link DataSourceBridge}.
 */
@SpringBootApplication
public class WerahubApplication {
    public static void main(String[] args) {
        SpringApplication.run(WerahubApplication.class, args);
    }
}
