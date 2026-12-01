package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import globo.interno.ProveedorDeTasasPublico;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Lectura de las dos fuentes públicas de tasas, con respuestas simuladas (no sale a internet). */
class ProveedorDeTasasPublicoTest {

    final RestClient.Builder constructor = RestClient.builder();
    final MockRestServiceServer servidor = MockRestServiceServer.bindTo(constructor).build();
    final ProveedorDeTasasPublico proveedor =
            new ProveedorDeTasasPublico(constructor.build(), "https://trm.prueba/datos.json", "https://euro.prueba/latest");

    @Test
    void leeLaTrmVigenteDeLosDatosAbiertosPidiendoLaDeLaFechaDeHoy() {
        servidor.expect(peticion -> {
                    String consulta = peticion.getURI().getQuery();
                    assertThat(consulta).contains("vigenciadesde <= '2026-12-01T00:00:00.000'");
                    assertThat(consulta).contains("vigenciadesde DESC");
                    assertThat(consulta).contains("$limit=1");
                })
                .andRespond(withSuccess("[{\"valor\":\"3495.77\",\"unidad\":\"COP\","
                        + "\"vigenciadesde\":\"2026-12-01T00:00:00.000\","
                        + "\"vigenciahasta\":\"2026-12-01T00:00:00.000\"}]", MediaType.APPLICATION_JSON));

        assertThat(proveedor.trmDelDolar(LocalDate.of(2026, 12, 1))).isEqualByComparingTo("3495.77");
    }

    @Test
    void leeLaTasaEuroDolarDelBancoCentralEuropeo() {
        servidor.expect(peticion -> {
                    String consulta = peticion.getURI().getQuery();
                    assertThat(consulta).contains("base=EUR").contains("symbols=USD");
                })
                .andRespond(withSuccess("{\"amount\":1.0,\"base\":\"EUR\",\"date\":\"2026-11-30\","
                        + "\"rates\":{\"USD\":1.0894}}", MediaType.APPLICATION_JSON));

        assertThat(proveedor.dolaresPorEuro()).isEqualByComparingTo("1.0894");
    }

    @Test
    void siLaFuenteNoTrajoUnaTrmVigenteLanzaUnaExcepcion() {
        servidor.expect(peticion -> { })
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> proveedor.trmDelDolar(LocalDate.of(2026, 12, 1)))
                .isInstanceOf(IllegalStateException.class);
    }
}
