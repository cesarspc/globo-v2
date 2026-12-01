package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: los países con los que se relaciona Bogotá, calculados con los datos mock (V2__datos_mock.sql). */
@SpringBootTest
@AutoConfigureMockMvc
class MapaPublicoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String mapa() throws Exception {
        return mvc.perform(get("/api/mapa"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static Map<String, Object> pais(String json, String nombre) {
        List<Map<String, Object>> encontrados = JsonPath.read(json, "$.paises[?(@.pais == '" + nombre + "')]");
        assertThat(encontrados).hasSize(1);
        return encontrados.get(0);
    }

    static double numero(Map<String, Object> pais, String clave) {
        return ((Number) pais.get(clave)).doubleValue();
    }

    void insertarInteraccion(String codigo) {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio) "
                        + "VALUES (:c, DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', "
                        + "'Interaccion del mapa', 0, 'VIGENTE', DATE '2030-01-01')")
                .param("c", codigo).update();
    }

    void insertarAliado(String nombre, String pais) {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES (:n, :p, 'EMPRESA')")
                .param("n", nombre).param("p", pais).update();
    }

    void vincular(String codigo, String aliado, int orden) {
        jdbc.sql("INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, :o "
                        + "FROM interaccion i, aliado a WHERE i.codigo = :c AND a.nombre = :n")
                .param("o", orden).param("c", codigo).param("n", aliado).update();
    }

    @Test
    void entregaPorPaisLasInteraccionesLosAliadosYLasCoordenadasDeMasAMenosInteracciones() throws Exception {
        // Sin token. Valores de los 50 datos mock, calculados aparte con Python.
        String json = mapa();

        List<Map<String, Object>> paises = JsonPath.read(json, "$.paises");
        assertThat(paises).hasSize(18);
        // España y Estados Unidos empatan en 8 interacciones: se desempata por nombre.
        assertThat(paises.stream().map(p -> p.get("pais")).limit(2)).containsExactly("ESPAÑA", "ESTADOS UNIDOS");
        List<Integer> interacciones = paises.stream().map(p -> ((Number) p.get("interacciones")).intValue()).toList();
        assertThat(interacciones).isSortedAccordingTo(Comparator.reverseOrder());

        Map<String, Object> espana = pais(json, "ESPAÑA");
        assertThat(numero(espana, "interacciones")).isEqualTo(8d);
        assertThat(numero(espana, "aliados")).isEqualTo(5d);
        assertThat(numero(espana, "latitud")).isEqualTo(40d);
        assertThat(numero(espana, "longitud")).isEqualTo(-4d);
        Map<String, Object> estadosUnidos = pais(json, "ESTADOS UNIDOS");
        assertThat(numero(estadosUnidos, "interacciones")).isEqualTo(8d);
        assertThat(numero(estadosUnidos, "aliados")).isEqualTo(8d);
        assertThat(numero(estadosUnidos, "latitud")).isEqualTo(38d);
        assertThat(numero(estadosUnidos, "longitud")).isEqualTo(-97d);
        Map<String, Object> mexico = pais(json, "MEXICO");
        assertThat(numero(mexico, "interacciones")).isEqualTo(6d);
        assertThat(numero(mexico, "aliados")).isEqualTo(4d);
        assertThat(numero(mexico, "latitud")).isEqualTo(23d);
        assertThat(numero(mexico, "longitud")).isEqualTo(-102d);
        assertThat(numero(pais(json, "PERU"), "aliados")).isEqualTo(2d);
    }

    @Test
    @Transactional
    void unaInteraccionConDosAliadosDelMismoPaisCuentaUnaSolaVezEnEsePais() throws Exception {
        // En los datos mock, Argentina tiene 1 interacción y 1 aliado.
        insertarAliado("Aliado argentino uno", "ARGENTINA");
        insertarAliado("Aliado argentino dos", "ARGENTINA");
        insertarInteraccion("2099-0001");
        vincular("2099-0001", "Aliado argentino uno", 1);
        vincular("2099-0001", "Aliado argentino dos", 2);

        Map<String, Object> argentina = pais(mapa(), "ARGENTINA");

        assertThat(numero(argentina, "interacciones")).isEqualTo(2d); // la nueva cuenta una vez, no dos
        assertThat(numero(argentina, "aliados")).isEqualTo(3d);
    }

    @Test
    @Transactional
    void avisaCuantasInteraccionesNoSePuedenUbicarEnElMapa() throws Exception {
        // Los datos mock: 6 interacciones cuyos aliados son todos "ORGANISMO NO ESTATAL".
        assertThat(((Number) JsonPath.read(mapa(), "$.interaccionesSinUbicar")).intValue()).isEqualTo(6);

        insertarAliado("Aliado sin país", "ORGANISMO NO ESTATAL");
        insertarInteraccion("2099-0001");
        vincular("2099-0001", "Aliado sin país", 1);
        assertThat(((Number) JsonPath.read(mapa(), "$.interaccionesSinUbicar")).intValue()).isEqualTo(7);

        // Una interacción con un aliado sin país y otro con país sí aparece en el mapa: no cuenta como sin ubicar.
        insertarInteraccion("2099-0002");
        vincular("2099-0002", "Aliado sin país", 1);
        vincular("2099-0002", "Air Canade", 2);
        assertThat(((Number) JsonPath.read(mapa(), "$.interaccionesSinUbicar")).intValue()).isEqualTo(7);
    }
}
