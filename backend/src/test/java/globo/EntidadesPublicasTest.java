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

/** Portal público: consulta de entidades contra la base con los datos mock (V2__datos_mock.sql). */
@SpringBootTest
@AutoConfigureMockMvc
class EntidadesPublicasTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String consultar(String url) throws Exception {
        return mvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    List<String> nombres(String url) throws Exception {
        return JsonPath.read(consultar(url), "$[*].nombre");
    }

    @Test
    void listaLasEntidadesConSuNombreSectorYNumeroDeInteracciones() throws Exception {
        String json = consultar("/api/entidades");

        List<Object> todas = JsonPath.read(json, "$[*]");
        assertThat(todas).hasSize(22);
        // Aparece en 6 interacciones y en las tres posiciones (1.ª, 2.ª y 3.ª).
        List<Map<String, Object>> ambiente =
                JsonPath.read(json, "$[?(@.nombre == 'Secretaría Distrital de Ambiente')]");
        assertThat(ambiente).containsExactly(Map.of(
                "nombre", "Secretaría Distrital de Ambiente",
                "sector", "Ambiente",
                "interacciones", 6));
    }

    @Test
    @Transactional
    void ordenaLasEntidadesPorNombre() throws Exception {
        // Nombres sin acentos para no depender de cómo cada motor ordena acentos y mayúsculas.
        for (String n : List.of("3", "1", "5", "2", "6", "4")) {
            jdbc.sql("INSERT INTO entidad (nombre, sector) VALUES (:n, 'Movilidad')")
                    .param("n", "Zzz Orden " + n).update();
        }

        assertThat(nombres("/api/entidades").stream().filter(n -> n.startsWith("Zzz Orden")))
                .containsExactly("Zzz Orden 1", "Zzz Orden 2", "Zzz Orden 3", "Zzz Orden 4", "Zzz Orden 5",
                        "Zzz Orden 6");
    }

    @Test
    void filtraPorSector() throws Exception {
        assertThat(nombres("/api/entidades?sector=Ambiente")).containsExactlyInAnyOrder(
                "Instituto Distrital de Protección y Bienestar Animal", "Secretaría Distrital de Ambiente");
        assertThat(nombres("/api/entidades?sector=Hacienda")).containsExactly("Secretaría Distrital de Hacienda");
    }

    @Test
    void buscaElTextoEnElNombreSinImportarLasMayusculas() throws Exception {
        assertThat(nombres("/api/entidades?texto=TURISMO")).containsExactly("Instituto Distrital de Turismo");
        assertThat(nombres("/api/entidades?texto=hacienda")).containsExactly("Secretaría Distrital de Hacienda");
    }

    @Test
    void combinaElSectorYElTexto() throws Exception {
        // El sector Ambiente tiene una secretaría y un instituto: el texto deja solo la secretaría.
        assertThat(nombres("/api/entidades?sector=Ambiente&texto=secretar"))
                .containsExactly("Secretaría Distrital de Ambiente");
        assertThat(nombres("/api/entidades?sector=Hacienda&texto=instituto")).isEmpty();
    }

    @Test
    void trataElPorcentajeYElGuionBajoComoTextoNormal() throws Exception {
        // Ninguna entidad tiene un "%" ni un "_" literal en su nombre.
        assertThat(consultar("/api/entidades?texto=%25")).isEqualTo("[]");
        assertThat(consultar("/api/entidades?texto=_")).isEqualTo("[]");
    }

    @Test
    void devuelveUnaListaVaciaCuandoNadaCoincide() throws Exception {
        assertThat(consultar("/api/entidades?texto=xyzzy-sin-coincidencias")).isEqualTo("[]");
        assertThat(consultar("/api/entidades?sector=INEXISTENTE")).isEqualTo("[]");
    }
}
