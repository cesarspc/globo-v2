package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: los temas de interés (programas del plan de desarrollo), con los datos mock. */
@SpringBootTest
@AutoConfigureMockMvc
class TemasPublicosTest {

    static final String PUERTAS_ABIERTAS = "3.22. Bogotá, una ciudad de puertas abiertas al mundo";
    static final String DEPORTIVA = "2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural";
    static final String CUIDADO = "Sistema Distrital de Cuidado";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String temas() throws Exception {
        return mvc.perform(get("/api/temas"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static Map<String, Object> tema(String json, String programa) {
        List<Map<String, Object>> encontrados = JsonPath.read(json, "$.temas[?(@.programa == '" + programa + "')]");
        assertThat(encontrados).as(programa).hasSize(1);
        return encontrados.get(0);
    }

    static int numero(Map<String, Object> tema, String clave) {
        return ((Number) tema.get(clave)).intValue();
    }

    void insertarInteraccion(String codigo, String programa) {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio, programa) "
                        + "VALUES (:c, DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', "
                        + "'Interaccion de los temas', 0, 'VIGENTE', DATE '2030-01-01', :p)")
                .param("c", codigo).param("p", programa).update();
    }

    void insertarAliado(String nombre) {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES (:n, 'PERU', 'EMPRESA')")
                .param("n", nombre).update();
    }

    void vincular(String codigo, String aliado, int orden) {
        jdbc.sql("INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, :o "
                        + "FROM interaccion i, aliado a WHERE i.codigo = :c AND a.nombre = :n")
                .param("o", orden).param("c", codigo).param("n", aliado).update();
    }

    @Test
    void entregaLosTemasConSusInteraccionesYAliadosDeMasAMenosInteracciones() throws Exception {
        // Sin token. Valores de los 50 datos mock, calculados aparte con Python. "No Aplica" no es un tema.
        String json = temas();

        List<String> programas = JsonPath.read(json, "$.temas[*].programa");
        List<Number> interacciones = JsonPath.read(json, "$.temas[*].interacciones");
        assertThat(programas).hasSize(12).doesNotContain("No Aplica");
        assertThat(interacciones.stream().map(Number::intValue))
                .containsExactly(22, 6, 4, 4, 3, 2, 1, 1, 1, 1, 1, 1);
        assertThat(programas.subList(0, 5)).containsExactly(
                PUERTAS_ABIERTAS,
                DEPORTIVA,
                "1.06. Movilidad segura e inclusiva",
                "2.15. Bogotá protege todas las formas de vida",
                "1.03. Desmantelamiento de estructuras criminales y delincuenciales con mejores capacidades y activos tecnológicos");
        // Los empates se desempatan por nombre: el último de los de una interacción empieza con letra.
        assertThat(programas.get(11)).isEqualTo(CUIDADO);

        assertThat(numero(tema(json, PUERTAS_ABIERTAS), "aliados")).isEqualTo(23);
        assertThat(numero(tema(json, DEPORTIVA), "aliados")).isEqualTo(9);
        assertThat(numero(tema(json, "Igualdad de oportunidades y desarrollo de capacidades para las mujeres"), "aliados"))
                .isEqualTo(1);
    }

    @Test
    @Transactional
    void unaInteraccionConDosAliadosDelMismoTemaCuentaLosAliadosDistintosNoLasFilas() throws Exception {
        // Sistema Distrital de Cuidado: 1 interacción y 1 aliado en los datos mock.
        insertarAliado("Aliado del tema uno");
        insertarAliado("Aliado del tema dos");
        insertarInteraccion("2099-0001", CUIDADO);
        vincular("2099-0001", "Aliado del tema uno", 1);
        vincular("2099-0001", "Aliado del tema dos", 2);
        insertarInteraccion("2099-0002", CUIDADO);
        vincular("2099-0002", "Aliado del tema uno", 1); // el mismo aliado en otra interacción: no suma

        Map<String, Object> cuidado = tema(temas(), CUIDADO);

        assertThat(numero(cuidado, "interacciones")).isEqualTo(3);
        assertThat(numero(cuidado, "aliados")).isEqualTo(3); // 1 de antes + 2 nuevos, no 4 filas
    }

    @Test
    @Transactional
    void losTemasIncluyenLoQueSeRegistraDespues() throws Exception {
        insertarAliado("Aliado del tema nuevo");
        insertarInteraccion("2099-0001", "Tema nuevo de prueba");
        vincular("2099-0001", "Aliado del tema nuevo", 1);
        insertarInteraccion("2099-0002", DEPORTIVA);

        String json = temas();

        List<String> programas = JsonPath.read(json, "$.temas[*].programa");
        assertThat(programas).hasSize(13);
        Map<String, Object> nuevo = tema(json, "Tema nuevo de prueba");
        assertThat(numero(nuevo, "interacciones")).isEqualTo(1);
        assertThat(numero(nuevo, "aliados")).isEqualTo(1);
        assertThat(numero(tema(json, DEPORTIVA), "interacciones")).isEqualTo(7);
    }

    @Test
    void laListaDeInteraccionesSePuedeFiltrarPorPrograma() throws Exception {
        String json = mvc.perform(get("/api/interacciones").param("programa", DEPORTIVA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<String> programas = JsonPath.read(json, "$[*].programa");
        assertThat(programas).hasSize(6).containsOnly(DEPORTIVA);
    }
}
