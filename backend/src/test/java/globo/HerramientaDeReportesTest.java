package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import globo.reportes.HerramientaDeReportes;
import globo.reportes.HerramientaDeReportes.Resultado;
import globo.reportes.ServicioDeReportes.Fila;
import globo.reportes.ServicioDeReportes.Reporte;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** El servicio de reportes como herramienta de la Messages API, para el chatbot. */
@SpringBootTest
@AutoConfigureMockMvc
class HerramientaDeReportesTest {

    @Autowired
    HerramientaDeReportes herramienta;

    @Autowired
    MockMvc mvc;

    @Test
    @SuppressWarnings("unchecked")
    void laDefinicionTieneElFormatoDeLaMessagesApiYLasMismasOpcionesDeLaPagina() throws Exception {
        Map<String, Object> definicion = herramienta.definicion();

        assertThat(definicion.get("name")).isEqualTo("armar_reporte");
        assertThat((String) definicion.get("description")).contains("Reportes");
        Map<String, Object> esquema = (Map<String, Object>) definicion.get("input_schema");
        assertThat(esquema.get("type")).isEqualTo("object");
        assertThat(esquema.get("required")).isEqualTo(List.of("agrupacion", "medida"));
        assertThat(esquema.get("additionalProperties")).isEqualTo(false);
        Map<String, Map<String, Object>> propiedades = (Map<String, Map<String, Object>>) esquema.get("properties");
        assertThat(propiedades).containsOnlyKeys("agrupacion", "cruce", "medida", "anio", "estado", "entidad", "pais", "grafica");
        assertThat(propiedades.get("grafica").get("enum")).isEqualTo(List.of("auto", "barras", "barras-horizontales", "lineas", "rosca"));
        assertThat(propiedades.get("agrupacion").get("enum")).isEqualTo(List.of("anio", "administracion", "estado",
                "tipoColaboracion", "tipoAccion", "entidad", "sector", "pais", "ods"));
        assertThat(propiedades.get("medida").get("enum")).isEqualTo(List.of("interacciones", "valorTotal"));
        assertThat(propiedades.get("anio").get("enum")).isEqualTo(List.of(2024, 2025, 2026));

        // La misma definición se publica por HTTP para un chatbot que corra fuera de este backend.
        String json = mvc.perform(get("/api/reportes/herramienta")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(json, "$.name")).isEqualTo("armar_reporte");
        List<String> agrupaciones = JsonPath.read(json, "$.input_schema.properties.agrupacion.enum");
        assertThat(agrupaciones).contains("administracion");
    }

    @Test
    void alEjecutarlaDevuelveLasMismasCifrasQueLaPaginaYElEnlaceAlReporte() {
        Resultado resultado = herramienta.ejecutar(Map.of("agrupacion", "estado", "medida", "interacciones", "grafica", "rosca"));

        assertThat(resultado.esError()).isFalse();
        Reporte reporte = (Reporte) resultado.contenido();
        assertThat(reporte.columnas()).containsExactly("Interacciones");
        // Los mismos valores que muestra la página con los 50 datos mock.
        assertThat(reporte.filas()).containsExactly(
                new Fila("TERMINADO", List.of(BigDecimal.valueOf(24))),
                new Fila("VIGENTE", List.of(BigDecimal.valueOf(16))),
                new Fila("PROPUESTA APLICACION REU INTRODUCCION", List.of(BigDecimal.valueOf(6))),
                new Fila("NO ACEPTADO", List.of(BigDecimal.valueOf(4))));
        assertThat(reporte.grafica()).isEqualTo("rosca");
        assertThat(reporte.enlace()).isEqualTo("/reportes?agrupacion=estado&medida=interacciones&grafica=rosca");
    }

    @Test
    void aceptaElAnioComoNumeroOComoTextoYElCruce() {
        Reporte comoNumero = (Reporte) herramienta.ejecutar(
                Map.of("agrupacion", "estado", "cruce", "administracion", "medida", "interacciones", "anio", 2025))
                .contenido();
        Reporte comoTexto = (Reporte) herramienta.ejecutar(
                Map.of("agrupacion", "estado", "cruce", "administracion", "medida", "interacciones", "anio", "2025"))
                .contenido();

        assertThat(comoNumero).isEqualTo(comoTexto);
        assertThat(comoNumero.cruce()).isEqualTo("Administración");
        assertThat(comoNumero.columnas()).containsExactly("2024-2027");
        assertThat(comoNumero.enlace())
                .isEqualTo("/reportes?agrupacion=estado&cruce=administracion&medida=interacciones&anio=2025");
    }

    @Test
    @SuppressWarnings("unchecked")
    void unaEntradaQueNoSirveDevuelveUnErrorEnEspanolSinCifras() {
        Resultado opcionInexistente = herramienta.ejecutar(Map.of("agrupacion", "color", "medida", "interacciones"));
        assertThat(opcionInexistente.esError()).isTrue();
        assertThat((Map<String, List<String>>) opcionInexistente.contenido())
                .containsEntry("errores", List.of("La agrupación «color» no existe."));

        Resultado incompleta = herramienta.ejecutar(Map.of("agrupacion", "estado", "anio", "dos mil"));
        assertThat(incompleta.esError()).isTrue();
        assertThat((Map<String, List<String>>) incompleta.contenido()).containsEntry("errores",
                List.of("Falta la medida.", "El año debe ser un número, por ejemplo 2025."));
    }
}
