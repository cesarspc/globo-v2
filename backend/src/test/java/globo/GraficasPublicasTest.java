package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: las interacciones por año, por estado y por tipo de colaboración, con los datos mock. */
@SpringBootTest
@AutoConfigureMockMvc
class GraficasPublicasTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String graficas() throws Exception {
        return mvc.perform(get("/api/graficas"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static List<Integer> enteros(String json, String ruta) {
        List<Number> numeros = JsonPath.read(json, ruta);
        return numeros.stream().map(Number::intValue).toList();
    }

    static List<String> textos(String json, String ruta) {
        return JsonPath.read(json, ruta);
    }

    static int cuantas(String json, String serie, String campo, String valor) {
        List<Number> encontrados = JsonPath.read(json, "$." + serie + "[?(@." + campo + " == '" + valor + "')].interacciones");
        assertThat(encontrados).as(serie + " " + valor).hasSize(1);
        return encontrados.get(0).intValue();
    }

    @Test
    void entregaLasInteraccionesPorAnioDeInicioPorEstadoYPorTipoDeColaboracion() throws Exception {
        // Sin token. Valores de los 50 datos mock, calculados aparte con Python.
        String json = graficas();

        assertThat(enteros(json, "$.porAnio[*].anio")).containsExactly(2024, 2025, 2026);
        assertThat(enteros(json, "$.porAnio[*].interacciones")).containsExactly(9, 26, 15);

        assertThat(textos(json, "$.porEstado[*].estado")).containsExactly(
                "TERMINADO", "VIGENTE", "PROPUESTA APLICACION REU INTRODUCCION", "NO ACEPTADO");
        assertThat(enteros(json, "$.porEstado[*].interacciones")).containsExactly(24, 16, 6, 4);

        // De más a menos interacciones; los empates, por nombre.
        assertThat(textos(json, "$.porTipoColaboracion[*].tipoColaboracion")).containsExactly(
                "EVENTO/CAMPAÑA", "BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO", "ALIANZAS", "ASISTENCIA TECNICA",
                "CURSO/CAPACITACION", "CONVENIO DE COOPERACION", "DONACION", "PUBLICACION", "PREMIO");
        assertThat(enteros(json, "$.porTipoColaboracion[*].interacciones")).containsExactly(18, 9, 5, 5, 4, 3, 3, 2, 1);
    }

    @Test
    @Transactional
    void lasGraficasIncluyenLoQueSeRegistraDespues() throws Exception {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio) "
                        + "VALUES ('2099-0001', DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'PREMIO', "
                        + "'Interaccion de las graficas', 0, 'VIGENTE', DATE '2030-06-15')")
                .update();

        String json = graficas();

        // Un año nuevo aparece al final; el estado y el tipo que ya existían suben en uno.
        assertThat(enteros(json, "$.porAnio[*].anio")).containsExactly(2024, 2025, 2026, 2030);
        assertThat(enteros(json, "$.porAnio[*].interacciones")).containsExactly(9, 26, 15, 1);
        assertThat(cuantas(json, "porEstado", "estado", "VIGENTE")).isEqualTo(17);
        assertThat(cuantas(json, "porTipoColaboracion", "tipoColaboracion", "PREMIO")).isEqualTo(2);
    }
}
