package globo.seguridad;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
public class ConfiguracionJwt {

    @Bean
    SecretKey claveJwt(@Value("${jwt.secret}") String secreto, @Value("${globo.acceso-demo}") boolean accesoDemo) {
        if (secreto.getBytes(UTF_8).length < 32 || (!accesoDemo
                && secreto.equals("globo-prototipo-clave-jwt-de-desarrollo-0123456789"))) {
            throw new IllegalStateException("Configura JWT_SECRET con una clave aleatoria de al menos 32 bytes.");
        }
        return new SecretKeySpec(secreto.getBytes(UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey claveJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveJwt));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey claveJwt) {
        return NimbusJwtDecoder.withSecretKey(claveJwt).build();
    }
}
