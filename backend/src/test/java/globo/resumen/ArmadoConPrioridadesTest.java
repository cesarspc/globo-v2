package globo.resumen;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Las prioridades de la CDRI vienen de la configuración (RESUMEN_PRIORIDADES). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "resumen.prioridades=Movilidad sostenible, Cambio climático")
class ArmadoConPrioridadesTest {

    static final LocalDate HOY = LocalDate.of(2031, 5, 4);

    @MockitoBean
    FuentesDeNovedades fuentes;

    @MockitoBean
    RedactorDeNovedades redactor;

    @Autowired
    ArmadoDeEdicion armado;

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

    @Test
    void lasQueRespondenAUnaPrioridadDeLaCdriTambienSalenPrimeroConElTextoDeLaPrioridad() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        var candidatos = List.of(
                new Candidato("Novedad 1", "https://example.org/1", HOY, "Extracto", "Fuente"),
                new Candidato("Novedad 2", "https://example.org/2", HOY, "Extracto", "Fuente"));
        when(fuentes.leer()).thenReturn(new Lectura(candidatos, 0, 1));
        // Sin necesidades, las referencias son solo las prioridades: 0 = Movilidad sostenible, 1 = Cambio climático.
        when(redactor.redactar(anyList(), anyList())).thenReturn(List.of(
                new Redaccion(0, "NOTICIA", "Explicación 0", null, null, null),
                new Redaccion(1, "NOTICIA", "Explicación 1", null, null, 1)));

        armado.armar(HOY);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Referencia>> referencias = ArgumentCaptor.forClass(List.class);
        verify(redactor).redactar(anyList(), referencias.capture());
        assertThat(referencias.getValue()).extracting(Referencia::nombre)
                .containsExactly("Movilidad sostenible", "Cambio climático");

        String json = mvc.perform(get("/api/interno/resumen-diario").header("Authorization", "Bearer " + token()))
                .andReturn().getResponse().getContentAsString(UTF_8);
        List<String> titulos = JsonPath.read(json, "$.edicion.novedades[*].titulo");
        assertThat(titulos).containsExactly("Novedad 2", "Novedad 1");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].respondeA")).isEqualTo("Cambio climático");
    }
}
