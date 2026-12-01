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

/** Portal público: consulta de aliados contra la base con los datos mock (V2__datos_mock.sql). */
@SpringBootTest
@AutoConfigureMockMvc
class AliadosPublicosTest {

    @Autowired
    MockMvc mvc;

    String consultar(String url) throws Exception {
        return mvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void listaLosAliadosConSuNombrePaisNaturalezaYNumeroDeInteracciones() throws Exception {
        String json = consultar("/api/aliados");

        List<Object> todos = JsonPath.read(json, "$[*]");
        assertThat(todos).hasSize(47);
        // Aparece en dos interacciones, en posiciones distintas: 2.ª de 2024-0003 y 1.ª de 2025-0006.
        List<Map<String, Object>> india =
                JsonPath.read(json, "$[?(@.nombre == 'Representación Diplomática de India')]");
        assertThat(india).containsExactly(Map.of(
                "nombre", "Representación Diplomática de India",
                "pais", "INDIA",
                "naturaleza", "GOBIERNO NACIONAL",
                "interacciones", 2));
    }

    List<String> nombres(String url) throws Exception {
        return JsonPath.read(consultar(url), "$[*].nombre");
    }

    @Test
    void filtraPorPais() throws Exception {
        assertThat(nombres("/api/aliados?pais=JAPON")).containsExactly("JICA Oficina de Colaboración Global del Japón");
        assertThat(nombres("/api/aliados?pais=CANADA"))
                .containsExactlyInAnyOrder("Air Canade", "Representación Diplomática de Canadá");
    }

    @Test
    void filtraPorNaturaleza() throws Exception {
        assertThat(nombres("/api/aliados?naturaleza=ACADEMIA"))
                .containsExactlyInAnyOrder("Instituto Universitario Pompeu Fabra", "Instituto Universitario Tainjin China");
    }

    @Test
    void combinaPaisYNaturaleza() throws Exception {
        // Estados Unidos tiene 8 aliados; solo 2 son EMPRESA.
        assertThat(nombres("/api/aliados?pais=ESTADOS UNIDOS&naturaleza=EMPRESA"))
                .containsExactlyInAnyOrder("Clarion Events USO Inc.", "Oxpedia Group Advertising");
        assertThat(nombres("/api/aliados?pais=JAPON&naturaleza=ACADEMIA")).isEmpty();
    }

    @Test
    void buscaElTextoEnElNombreSinImportarLasMayusculas() throws Exception {
        assertThat(nombres("/api/aliados?texto=KOSOVO"))
                .containsExactly("Representación Diplomática de Kosovo en Colombia");
        assertThat(nombres("/api/aliados?texto=oxpedia")).containsExactly("Oxpedia Group Advertising");
    }

    @Test
    void trataElPorcentajeYElGuionBajoComoTextoNormal() throws Exception {
        // Ningún aliado tiene un "%" ni un "_" literal en su nombre.
        assertThat(consultar("/api/aliados?texto=%25")).isEqualTo("[]");
        assertThat(consultar("/api/aliados?texto=_")).isEqualTo("[]");
    }

    @Test
    void devuelveUnaListaVaciaCuandoNadaCoincide() throws Exception {
        assertThat(consultar("/api/aliados?texto=xyzzy-sin-coincidencias")).isEqualTo("[]");
        assertThat(consultar("/api/aliados?pais=ATLANTIDA")).isEqualTo("[]");
    }

    @Autowired
    JdbcClient jdbc;

    void insertarAliado(String nombre, String pais, String naturaleza) {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES (:n, :p, :t)")
                .param("n", nombre).param("p", pais).param("t", naturaleza).update();
    }

    @Test
    @Transactional
    void ordenaLosAliadosPorNombre() throws Exception {
        // Nombres sin acentos para no depender de cómo cada motor ordena acentos y mayúsculas.
        for (String n : List.of("3", "1", "5", "2", "6", "4")) {
            insertarAliado("Zzz Orden " + n, "PERU", "EMPRESA");
        }

        List<String> nombres = JsonPath.read(consultar("/api/aliados"), "$[*].nombre");

        assertThat(nombres.stream().filter(n -> n.startsWith("Zzz Orden")))
                .containsExactly("Zzz Orden 1", "Zzz Orden 2", "Zzz Orden 3", "Zzz Orden 4", "Zzz Orden 5",
                        "Zzz Orden 6");
    }
}
