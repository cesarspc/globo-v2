package globo;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Área interna: la edición más reciente del resumen diario de cooperación internacional. */
@SpringBootTest
@AutoConfigureMockMvc
class ResumenDiarioInternoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String token() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andReturn().getResponse().getContentAsString(UTF_8);
        return JsonPath.read(respuesta, "$.token");
    }

    String resumen() throws Exception {
        return mvc.perform(get("/api/interno/resumen-diario").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);
    }

    void insertarEdicion(String fecha) {
        jdbc.sql("INSERT INTO edicion_resumen (fecha, ejemplo) VALUES (DATE '" + fecha + "', 0)").update();
    }

    void insertarNovedad(String fechaEdicion, int orden, String tipo, String titulo, String contacto, String plazo) {
        jdbc.sql("INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url, "
                        + "relevancia, contacto, plazo) "
                        + "SELECT id, :orden, :tipo, :titulo, DATE '2030-01-01', 'Fuente de prueba', "
                        + "'https://example.org/prueba', 'Importa para Bogotá', :contacto, "
                        + (plazo == null ? "NULL" : "DATE '" + plazo + "'")
                        + " FROM edicion_resumen WHERE fecha = DATE '" + fechaEdicion + "'")
                .param("orden", orden).param("tipo", tipo).param("titulo", titulo)
                .param("contacto", contacto, java.sql.Types.VARCHAR)
                .update();
    }

    @Test
    void sinTokenNoEntregaElResumenDiario() throws Exception {
        mvc.perform(get("/api/interno/resumen-diario")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/interno/resumen-diario/regenerar")).andExpect(status().isUnauthorized());
    }

    @Test
    void laRegeneracionEstaDesactivadaPorDefecto() throws Exception {
        mvc.perform(post("/api/interno/resumen-diario/regenerar").header("Authorization", "Bearer " + token()))
                .andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void entregaLaEdicionMasRecienteConSusNovedadesCompletas() throws Exception {
        insertarEdicion("2030-01-01");
        insertarNovedad("2030-01-01", 1, "NOTICIA", "Novedad de la edición vieja", null, null);
        insertarEdicion("2030-01-02");
        insertarNovedad("2030-01-02", 1, "CONVOCATORIA", "Convocatoria de prueba", "Oficina de prueba", "2030-03-15");

        String json = resumen();

        assertThat((String) JsonPath.read(json, "$.edicion.fecha")).isEqualTo("2030-01-02");
        assertThat((Boolean) JsonPath.read(json, "$.edicion.ejemplo")).isFalse();
        List<String> titulos = JsonPath.read(json, "$.edicion.novedades[*].titulo");
        assertThat(titulos).containsExactly("Convocatoria de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].tipo")).isEqualTo("CONVOCATORIA");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fecha")).isEqualTo("2030-01-01");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fuenteNombre")).isEqualTo("Fuente de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fuenteUrl")).isEqualTo("https://example.org/prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].relevancia")).isEqualTo("Importa para Bogotá");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].contacto")).isEqualTo("Oficina de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].plazo")).isEqualTo("2030-03-15");
    }

    @Test
    @Transactional
    void entregaLasNovedadesEnElOrdenEnQueSeGuardaron() throws Exception {
        insertarEdicion("2030-01-01");
        insertarNovedad("2030-01-01", 3, "NOTICIA", "Tercera", null, null);
        insertarNovedad("2030-01-01", 1, "NOTICIA", "Primera", null, null);
        insertarNovedad("2030-01-01", 2, "RECONOCIMIENTO", "Segunda", null, null);

        List<String> titulos = JsonPath.read(resumen(), "$.edicion.novedades[*].titulo");

        assertThat(titulos).containsExactly("Primera", "Segunda", "Tercera");
    }

    @Test
    @Transactional
    void unaNovedadSinContactoNiPlazoLosEntregaVacios() throws Exception {
        insertarEdicion("2030-01-01");
        insertarNovedad("2030-01-01", 1, "CONVOCATORIA", "Sin contacto ni plazo", null, null);

        String json = resumen();

        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[0].contacto")).isNull();
        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[0].plazo")).isNull();
    }

    @Test
    @Transactional
    void unaEdicionSinNovedadesSeEntregaConLaListaVacia() throws Exception {
        insertarEdicion("2030-01-01");

        String json = resumen();

        assertThat((String) JsonPath.read(json, "$.edicion.fecha")).isEqualTo("2030-01-01");
        List<Object> novedades = JsonPath.read(json, "$.edicion.novedades");
        assertThat(novedades).isEmpty();
    }

    @Test
    @Transactional
    void sinNingunaEdicionGuardadaEntregaUnaRespuestaVacia() throws Exception {
        jdbc.sql("DELETE FROM novedad_resumen").update();
        jdbc.sql("DELETE FROM edicion_resumen").update();

        assertThat((Object) JsonPath.read(resumen(), "$.edicion")).isNull();
    }

    @Test
    void laEdicionInicialVieneRotuladaComoEjemploConSusCuatroNovedadesDeLosTresTipos() throws Exception {
        String json = resumen();

        assertThat((Boolean) JsonPath.read(json, "$.edicion.ejemplo")).isTrue();
        List<String> tipos = JsonPath.read(json, "$.edicion.novedades[*].tipo");
        assertThat(tipos).containsExactly("CONVOCATORIA", "CONVOCATORIA", "NOTICIA", "RECONOCIMIENTO");
        List<String> enlaces = JsonPath.read(json, "$.edicion.novedades[*].fuenteUrl");
        assertThat(enlaces).hasSize(4).allMatch(url -> url.startsWith("https://example.org/"));
        // Una convocatoria con contacto y plazo, y otra donde la fuente no los confirma.
        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[0].contacto")).isNotNull();
        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[0].plazo")).isNotNull();
        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[1].contacto")).isNull();
        assertThat((Object) JsonPath.read(json, "$.edicion.novedades[1].plazo")).isNull();
    }
}
