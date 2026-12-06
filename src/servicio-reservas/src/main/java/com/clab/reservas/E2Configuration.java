package com.clab.reservas;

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
        return new JdbcTemplate(new DriverManagerDataSource(env.getRequiredProperty("RESERVAS_DB_URL"),
                env.getRequiredProperty("RESERVAS_DB_USER"), env.getRequiredProperty("RESERVAS_DB_PASSWORD")));
    }
    @Bean
    ApplicationRunner initialize(AgendaStore store) {
        return args -> store.migrar();
    }
    @Bean
    AgendaStore agenda(JdbcTemplate db, com.fasterxml.jackson.databind.ObjectMapper mapper) {
        return new AgendaStore(db, mapper);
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
            db.queryForObject("SELECT COUNT(*) FROM clab_reserva", Integer.class);
            return Map.of("estado", "UP");
        }
    }
}
