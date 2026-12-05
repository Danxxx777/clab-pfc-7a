package com.clab.laboratorios;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@Configuration
@Profile("e2")
public class E2Configuration {
    @Bean
    JdbcTemplate database(Environment env) {
        var source = new DriverManagerDataSource(env.getRequiredProperty("LABORATORIOS_DB_URL"),
                env.getRequiredProperty("LABORATORIOS_DB_USER"), env.getRequiredProperty("LABORATORIOS_DB_PASSWORD"));
        return new JdbcTemplate(source);
    }

    @Bean
    ApplicationRunner initialize(JdbcTemplate db) {
        return args -> db.execute("""
                CREATE TABLE IF NOT EXISTS clab_catalogo (
                    id BIGINT PRIMARY KEY, nombre VARCHAR(120) NOT NULL, activo BOOLEAN NOT NULL)
                """);
    }

    @Bean
    AutorizacionFilter authorization(Environment env) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(2));
        return new AutorizacionFilter(RestClient.builder()
                .baseUrl(env.getProperty("IDENTIDAD_URL", "http://127.0.0.1:8083"))
                .requestFactory(factory).build(), env.getRequiredProperty("CLAB_INTERNAL_KEY"));
    }

    @RestController
    @Profile("e2")
    static class Health {
        private final JdbcTemplate db;
        Health(JdbcTemplate db) { this.db = db; }
        @GetMapping("/health")
        Map<String, String> health() {
            db.queryForObject("SELECT COUNT(*) FROM clab_catalogo", Integer.class);
            return Map.of("estado", "UP");
        }
    }
}
