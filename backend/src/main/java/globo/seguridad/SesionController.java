package globo.seguridad;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SesionController {

    record Credenciales(String usuario, String clave) {}

    record Sesion(String token, String nombre) {}

    private final JdbcClient jdbc;
    private final PasswordEncoder codificador;
    private final JwtEncoder codificadorJwt;
    private final Duration duracion;
    private final boolean accesoDemo;

    SesionController(JdbcClient jdbc, PasswordEncoder codificador, JwtEncoder codificadorJwt,
                     @Value("${jwt.duracion}") Duration duracion, @Value("${globo.acceso-demo}") boolean accesoDemo) {
        this.jdbc = jdbc;
        this.codificador = codificador;
        this.codificadorJwt = codificadorJwt;
        this.duracion = duracion;
        this.accesoDemo = accesoDemo;
    }

    record Registro(String claveHash, String nombre) {}

    @GetMapping("/api/interno/yo")
    Map<String, String> yo(@AuthenticationPrincipal Jwt token) {
        String nombre = jdbc.sql("SELECT nombre FROM usuario WHERE nombre_usuario = :usuario")
                .param("usuario", token.getSubject())
                .query(String.class)
                .single();
        return Map.of("nombre", nombre);
    }

    @PostMapping("/api/sesion")
    ResponseEntity<?> iniciar(@RequestBody Credenciales credenciales) {
        Optional<Registro> registro = jdbc
                .sql("SELECT clave_hash, nombre FROM usuario WHERE nombre_usuario = :usuario")
                .param("usuario", credenciales.usuario())
                .query((rs, fila) -> new Registro(rs.getString("clave_hash"), rs.getString("nombre")))
                .optional();
        if ((!accesoDemo && "servidor.demo".equals(credenciales.usuario())) || registro.isEmpty()
                || !codificador.matches(credenciales.clave(), registro.get().claveHash())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Usuario o contraseña incorrectos"));
        }
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(credenciales.usuario())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(duracion))
                .build();
        String token = codificadorJwt
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return ResponseEntity.ok(new Sesion(token, registro.get().nombre()));
    }
}
