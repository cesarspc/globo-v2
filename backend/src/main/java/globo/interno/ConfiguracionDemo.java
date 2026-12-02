package globo.interno;

import java.util.Arrays;
import java.util.stream.Stream;
import org.flywaydb.core.api.Location;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("!pruebas")
@ConditionalOnProperty(name = "globo.acceso-demo", havingValue = "true")
@Import(ActualizacionDemo.class)
class ConfiguracionDemo {
    @Bean
    FlywayConfigurationCustomizer migracionesDemo() {
        return flyway -> flyway.locations(Stream.concat(
                Arrays.stream(flyway.getLocations()), Stream.of(new Location("classpath:db/demo")))
                .distinct().toArray(Location[]::new));
    }
}
