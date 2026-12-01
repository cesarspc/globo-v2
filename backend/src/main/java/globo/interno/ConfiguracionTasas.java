package globo.interno;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
class ConfiguracionTasas {

    @Bean
    ProveedorDeTasas proveedorDeTasas(@Value("${tasas.url-trm}") String urlTrm,
                                      @Value("${tasas.url-euro}") String urlEuro) {
        // Plazos cortos: si la fuente no responde, se usa la última tasa guardada en lugar de dejar esperando.
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        return new ProveedorDeTasasPublico(RestClient.builder().requestFactory(fabrica).build(), urlTrm, urlEuro);
    }
}
