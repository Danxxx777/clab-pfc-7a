package com.clab.identidad;

import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.TreeSet;
import java.util.Arrays;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@RestController
public class IdentidadApplication {
    private final JdbcTemplate db;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final String internalKey;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final java.security.SecureRandom random = new java.security.SecureRandom();
    private final org.springframework.transaction.support.TransactionTemplate transaction;

    public IdentidadApplication(JdbcTemplate db, Environment env) {
        this.db = db;
        transaction = new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(java.util.Objects.requireNonNull(db.getDataSource())));
        transaction.setTimeout(10);
        byte[] key = Base64.getDecoder().decode(env.getRequiredProperty("CLAB_JWT_SECRET_BASE64"));
        if (key.length < 32) throw new IllegalArgumentException("La clave JWT requiere al menos 32 bytes");
        var secret = new SecretKeySpec(key, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secret));
        var jwtDecoder = NimbusJwtDecoder.withSecretKey(secret).macAlgorithm(MacAlgorithm.HS256).build();
        jwtDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("clab-identidad"));
        decoder = jwtDecoder;
        internalKey = env.getRequiredProperty("CLAB_INTERNAL_KEY");
        if (internalKey.length() < 32) throw new IllegalArgumentException("La clave interna requiere 32 caracteres");
    }

    public static void main(String[] args) { SpringApplication.run(IdentidadApplication.class, args); }

    @Bean
    org.springframework.boot.ApplicationRunner bootstrap(Environment env) {
        return args -> {
            String user = env.getRequiredProperty("CLAB_BOOTSTRAP_USER");
            String hash = env.getRequiredProperty("CLAB_BOOTSTRAP_PASSWORD_HASH");
            if (!hash.matches("\\$2[aby]\\$\\d{2}\\$.{53}"))
                throw new IllegalArgumentException("Se requiere un hash BCrypt válido");
            if (db.queryForObject("SELECT COUNT(*) FROM clab_usuario WHERE usuario=?", Integer.class, user) == 0)
                db.update("INSERT INTO clab_usuario VALUES (?, ?, TRUE)", user, hash);
            // No asigno ningún rol al usuario bootstrap de forma implícita.
            var roles = Map.of(
                    "DOCENTE", Set.of("laboratorios:leer"),
                    "COORDINADOR", Set.of("laboratorios:leer"),
                    "ADMIN_LABORATORIO", Set.of("laboratorios:leer", "laboratorios:gestionar"),
                    "ADMIN_SISTEMA", Set.of("laboratorios:leer", "laboratorios:gestionar", "laboratorios:global"));
            for (var entry : roles.entrySet()) {
                if (db.queryForObject("SELECT COUNT(*) FROM clab_rol WHERE nombre=?", Integer.class, entry.getKey()) == 0) {
                    db.update("INSERT INTO clab_rol VALUES (?)", entry.getKey());
                    for (String permission : entry.getValue())
                        db.update("INSERT INTO clab_rol_permiso VALUES (?, ?)", entry.getKey(), permission);
                }
            }
            // Migración de una sola aplicación: no repongo revocaciones al reiniciar.
            var migration = new org.springframework.transaction.support.TransactionTemplate(
                    new org.springframework.jdbc.datasource.DataSourceTransactionManager(db.getDataSource()));
            migration.executeWithoutResult(status -> {
                if (db.queryForObject("SELECT COUNT(*) FROM clab_migracion_permiso WHERE version=1", Integer.class) == 0) {
                    for (String role : roles.keySet())
                        for (String permission : Set.of("reservas:leer", "reservas:crear"))
                            if (db.queryForObject("SELECT COUNT(*) FROM clab_rol_permiso WHERE rol=? AND permiso=?",
                                    Integer.class, role, permission) == 0)
                                db.update("INSERT INTO clab_rol_permiso VALUES (?,?)", role, permission);
                    db.update("INSERT INTO clab_migracion_permiso VALUES (1)");
                }
            });
        };
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        db.queryForObject("SELECT 1", Integer.class);
        return Map.of("estado", "UP");
    }

    @PostMapping("/api/v1/auth/token")
    public Map<String, Object> token(@RequestBody Credenciales credentials, jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        if (credentials.usuario() == null || credentials.usuario().isBlank() ||
                credentials.password() == null || credentials.password().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String user = credentials.usuario() == null ? "" : credentials.usuario();
        var users = db.queryForList("SELECT password_hash FROM clab_usuario WHERE usuario=? AND activo=TRUE", user);
        if (users.isEmpty() || credentials.password() == null ||
                !passwords.matches(credentials.password(), (String) users.getFirst().get("password_hash")))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return java.util.Objects.requireNonNull(transaction.execute(status ->
                emitir(user, Instant.now().plusSeconds(86400).getEpochSecond())));
    }

    private Map<String, Object> emitir(String user, long refreshExpiry) {
        Instant now = Instant.now();
        String id = UUID.randomUUID().toString();
        db.update("INSERT INTO clab_sesion VALUES (?, ?, ?, FALSE)", id, user, now.plusSeconds(900).getEpochSecond());
        byte[] opaque = new byte[32];
        random.nextBytes(opaque);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(opaque);
        db.update("INSERT INTO clab_renovacion VALUES (?,?,?,FALSE)", hash(refresh), id, refreshExpiry);
        var claims = JwtClaimsSet.builder().issuer("clab-identidad").subject(user)
                .audience(java.util.List.of("clab-api")).issuedAt(now).expiresAt(now.plusSeconds(900))
                .id(id).claim("scope", String.join(" ", permisos(user))).build();
        String jwt = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return Map.of("access_token", jwt, "token_type", "Bearer", "expires_in", 900, "refresh_token", refresh);
    }

    @PostMapping("/api/v1/auth/renovaciones")
    public Map<String, Object> renovar(@RequestBody Map<String, Object> input,
            jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        if (!input.keySet().equals(Set.of("refresh_token")) || !(input.get("refresh_token") instanceof String value) ||
                value.isBlank() || value.length() > 8192)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        String digest = hash(value);
        return java.util.Objects.requireNonNull(transaction.execute(status -> {
            var found = db.queryForList("SELECT sesion_id FROM clab_renovacion WHERE hash=?", digest);
            if (found.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            String id = (String) found.getFirst().get("sesion_id");
            // Orden único de bloqueo compartido con cierre: sesión antes de renovación.
            var sessions = db.queryForList("SELECT usuario,revocada FROM clab_sesion WHERE id=? FOR UPDATE", id);
            if (sessions.isEmpty() || Boolean.TRUE.equals(sessions.getFirst().get("revocada")))
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            var refresh = db.queryForList("SELECT expira,consumido FROM clab_renovacion WHERE hash=? FOR UPDATE", digest);
            long expires = ((Number) refresh.getFirst().get("expira")).longValue();
            String user = (String) sessions.getFirst().get("usuario");
            if (Boolean.TRUE.equals(refresh.getFirst().get("consumido")) || expires <= Instant.now().getEpochSecond() ||
                    db.queryForObject("SELECT COUNT(*) FROM clab_usuario WHERE usuario=? AND activo=TRUE", Integer.class, user) != 1)
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            db.update("UPDATE clab_renovacion SET consumido=TRUE WHERE hash=?", digest);
            db.update("UPDATE clab_sesion SET revocada=TRUE WHERE id=?", id);
            // El plazo absoluto de 24 horas no se extiende con la rotación.
            return emitir(user, expires);
        }));
    }

    @DeleteMapping("/api/v1/auth/sesion")
    public org.springframework.http.ResponseEntity<Void> cerrar(
            @RequestHeader(value="Authorization", defaultValue="") String authorization) {
        transaction.executeWithoutResult(status -> {
            Jwt jwt = sesion(authorization, true);
            db.update("UPDATE clab_sesion SET revocada=TRUE WHERE id=?", jwt.getId());
            db.update("UPDATE clab_renovacion SET consumido=TRUE WHERE sesion_id=?", jwt.getId());
        });
        return org.springframework.http.ResponseEntity.noContent().header("Cache-Control", "no-store").build();
    }

    private static String hash(String value) {
        try {
            byte[] bytes = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(bytes);
        } catch (java.security.NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
    }

    @PostMapping("/internal/auth/verificar")
    public Map<String, Object> verificar(@RequestHeader(value="X-Clab-Internal-Key", defaultValue="") String key,
            @RequestHeader(value="Authorization", defaultValue="") String authorization) {
        if (!java.security.MessageDigest.isEqual(key.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                internalKey.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        Jwt jwt = sesion(authorization, false);
        String scope = jwt.getClaimAsString("scope");
        if (scope == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var granted = new TreeSet<>(Arrays.asList(scope.split("\\s+")));
        granted.retainAll(permisos(jwt.getSubject()));
        if (granted.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return Map.of("usuario", jwt.getSubject(), "scope", String.join(" ", granted));
    }

    private Jwt sesion(String authorization, boolean lock) {
        try {
            if (!authorization.startsWith("Bearer ")) throw new IllegalArgumentException();
            Jwt jwt = decoder.decode(authorization.substring(7));
            if (!jwt.getAudience().contains("clab-api")) throw new IllegalArgumentException();
            if (lock) {
                var rows = db.queryForList("SELECT id FROM clab_sesion WHERE id=? FOR UPDATE", jwt.getId());
                if (rows.isEmpty()) throw new IllegalArgumentException();
            }
            Integer count = db.queryForObject("""
                    SELECT COUNT(*) FROM clab_sesion s JOIN clab_usuario u ON s.usuario=u.usuario
                    WHERE s.id=? AND s.usuario=? AND s.revocada=FALSE AND u.activo=TRUE AND s.expira>?
                    """, Integer.class, jwt.getId(), jwt.getSubject(), Instant.now().getEpochSecond());
            if (count == null || count != 1) throw new IllegalArgumentException();
            return jwt;
        } catch (JwtException | IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    public record Credenciales(String usuario, String password) {}

    private Set<String> permisos(String user) {
        var permissions = new TreeSet<>(db.queryForList("""
                SELECT DISTINCT p.permiso FROM clab_usuario_rol u
                JOIN clab_rol_permiso p ON u.rol=p.rol WHERE u.usuario=?
                """, String.class, user));
        permissions.add("diagnostico:leer");
        return permissions;
    }
}
