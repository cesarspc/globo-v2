package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: indicadores de la acción internacional, calculados con los datos mock (V2__datos_mock.sql). */
@SpringBootTest
@AutoConfigureMockMvc
class IndicadoresPublicosTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String indicadores() throws Exception {
        return mvc.perform(get("/api/indicadores"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static double numero(String json, String ruta) {
        return ((Number) JsonPath.read(json, ruta)).doubleValue();
    }

    @Test
    void entregaElTotalDeInteraccionesLasVigentesLosAliadosLasEntidadesYLosRecursosMovilizados() throws Exception {
        // Sin token. Valores de los 50 datos mock, calculados aparte con Python.
        String json = indicadores();

        assertThat(numero(json, "$.totalInteracciones")).isEqualTo(50d);
        assertThat(numero(json, "$.interaccionesVigentes")).isEqualTo(16d);
        assertThat(numero(json, "$.aliados")).isEqualTo(47d);
        assertThat(numero(json, "$.entidades")).isEqualTo(22d);
        assertThat(numero(json, "$.recursosMovilizados")).isEqualTo(4_800_800_000d);
    }

    @Test
    @Transactional
    void losIndicadoresIncluyenLoQueSeRegistraDespues() throws Exception {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES ('Aliado de indicadores', 'PERU', 'EMPRESA')")
                .update();
        jdbc.sql("INSERT INTO entidad (nombre, sector) VALUES ('Entidad de indicadores', 'Movilidad')").update();
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio, valor_total) "
                        + "VALUES ('2099-0001', DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', "
                        + "'Interaccion de indicadores', 0, 'VIGENTE', DATE '2030-01-01', 1000)")
                .update();

        String json = indicadores();

        assertThat(numero(json, "$.totalInteracciones")).isEqualTo(51d);
        assertThat(numero(json, "$.interaccionesVigentes")).isEqualTo(17d);
        assertThat(numero(json, "$.aliados")).isEqualTo(48d);
        assertThat(numero(json, "$.entidades")).isEqualTo(23d);
        assertThat(numero(json, "$.recursosMovilizados")).isEqualTo(4_800_801_000d);
    }
}
