package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class RutaCooperacionTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;

    @Test
    void lasPuertasRecomendadasTienenEvidenciaComprobableSinDuplicarInteracciones() throws Exception {
        String json = consultar(3);
        assertThat(JsonPath.<List<String>>read(json, "$.objetivos")).hasSize(17);
        List<Map<String, Object>> aliados = JsonPath.read(json, "$.aliados");
        assertThat(aliados).isNotEmpty().hasSizeLessThanOrEqualTo(3);
        int anterior = Integer.MAX_VALUE;
        for (var aliado : aliados) {
            int total = (int) aliado.get("antecedentes");
            assertThat(total).isBetween(1, anterior);
            anterior = total;
            assertThat(jdbc.sql("""
                    SELECT COUNT(DISTINCT i.id) FROM interaccion i
                    JOIN interaccion_aliado ia ON ia.interaccion_id=i.id JOIN aliado a ON a.id=ia.aliado_id
                    WHERE a.nombre=:aliado AND i.ods=:ods AND i.estado IN ('VIGENTE','TERMINADO')
                    """).param("aliado", aliado.get("nombre")).param("ods", JsonPath.<String>read(json, "$.objetivo"))
                    .query(Integer.class).single()).isEqualTo(total);
        }
        assertThat(JsonPath.<List<String>>read(json, "$.aliados[*].evidencias[*].entidad")).isNotEmpty();
    }

    @Test
    @Transactional
    void seAbstieneSiSoloHayPropuestasYRechazaObjetivosFueraDeCatalogo() throws Exception {
        jdbc.sql("UPDATE interaccion SET estado='NO ACEPTADO' WHERE ods='3. Salud y Bienestar'").update();
        assertThat(JsonPath.<List<?>>read(consultar(3), "$.aliados")).isEmpty();
        mvc.perform(get("/api/interno/ruta-cooperacion").header("Authorization", autorizacion()).param("ods","18"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void laRutaEsDeUsoInterno() throws Exception {
        mvc.perform(get("/api/interno/ruta-cooperacion")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/ruta-cooperacion")).andExpect(status().isNotFound());
    }

    private String consultar(int ods) throws Exception {
        return mvc.perform(get("/api/interno/ruta-cooperacion").header("Authorization", autorizacion())
                        .param("ods", Integer.toString(ods)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String autorizacion() throws Exception {
        String sesion = mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(sesion, "$.token");
    }
}
