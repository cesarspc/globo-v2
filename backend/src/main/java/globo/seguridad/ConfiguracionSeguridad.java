package globo.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ConfiguracionSeguridad {

    @Bean
    PasswordEncoder codificadorDeClaves() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Order(1)
    SecurityFilterChain seguridadMcp(HttpSecurity http, @Value("${globo.mcp.token}") String token) throws Exception {
        byte[] esperado = token.getBytes(StandardCharsets.UTF_8);
        return http.securityMatcher("/mcp")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.anyRequest().access((usuario, contexto) -> {
                    String header = contexto.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                    boolean valido = !token.isBlank() && header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)
                            && MessageDigest.isEqual(esperado, header.substring(7).getBytes(StandardCharsets.UTF_8));
                    return new AuthorizationDecision(valido);
                }))
                .exceptionHandling(e -> e.authenticationEntryPoint((peticion, respuesta, fallo) -> {
                    respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                    respuesta.setStatus(HttpStatus.UNAUTHORIZED.value());
                }))
                .build();
    }

    @Bean
    SecurityFilterChain cadenaDeSeguridad(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable) // sin cookies de sesión, no aplica CSRF
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/interno/**").authenticated()
                        .anyRequest().permitAll())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
                .build();
    }
}
