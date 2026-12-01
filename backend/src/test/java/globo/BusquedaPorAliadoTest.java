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

/** Portal público: buscar las interacciones por el nombre del aliado (filtro "aliado"), con los datos mock. */
@SpringBootTest
@AutoConfigureMockMvc
class BusquedaPorAliadoTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    List<String> codigos(String nombre) throws Exception {
        String json = mvc.perform(get("/api/interacciones").param("aliado", nombre))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(json, "$[*].codigo");
    }

    void insertarInteraccion(String codigo, String nombre) {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio) "
                        + "VALUES (:c, DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', :n, 0, "
                        + "'VIGENTE', DATE '2030-01-01')")
                .param("c", codigo).param("n", nombre).update();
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
    void elFiltroAliadoEntregaLasInteraccionesCuyoAliadoContieneElNombreSinDistinguirMayusculas() throws Exception {
        // Sin token. En los datos mock, "C40 Grupi de Liderazgo Climático" está en estas 2 interacciones (calculado con Python).
        assertThat(codigos("c40")).containsExactlyInAnyOrder("2024-0002", "2024-0008");
        assertThat(codigos("C40")).containsExactlyInAnyOrder("2024-0002", "2024-0008");
        assertThat(codigos("grupi de LIDERAZGO")).containsExactlyInAnyOrder("2024-0002", "2024-0008");
    }

    @Test
    @Transactional
    void elFiltroAliadoBuscaSoloEnElNombreDelAliadoNoEnElDeLaInteraccion() throws Exception {
        insertarInteraccion("2099-0001", "Proyecto con zzmarca en el nombre"); // sin aliado que coincida
        insertarAliado("Empresa zzmarca");
        insertarInteraccion("2099-0002", "Otro proyecto");
        vincular("2099-0002", "Empresa zzmarca", 1);

        assertThat(codigos("zzmarca")).containsExactly("2099-0002");
    }

    @Test
    @Transactional
    void unaInteraccionConDosAliadosQueCoincidenConElNombreApareceUnaSolaVez() throws Exception {
        insertarAliado("Grupo zzdoble norte");
        insertarAliado("Grupo zzdoble sur");
        insertarInteraccion("2099-0001", "Interaccion con dos del mismo grupo");
        vincular("2099-0001", "Grupo zzdoble norte", 1);
        vincular("2099-0001", "Grupo zzdoble sur", 2);

        assertThat(codigos("zzdoble")).containsExactly("2099-0001");
    }

    @Test
    void unNombreSinCoincidenciasEntregaUnaListaVacia() throws Exception {
        assertThat(codigos("unicef")).isEmpty();
    }
}
