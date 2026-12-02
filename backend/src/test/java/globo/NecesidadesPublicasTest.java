package globo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
class NecesidadesPublicasTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    org.springframework.jdbc.core.simple.JdbcClient jdbc;

    @Test
    @Transactional
    void unaPublicacionApareceDeInmediatoEnLaConsultaSinSesion() throws Exception {
        mvc.perform(post("/api/interno/necesidades")
                        .header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titulo": " Intercambio sobre movilidad ",
                                  "descripcion": "Buscamos asistencia técnica para rutas seguras.",
                                  "contacto": "cooperacion@example.org"
                                }
                                """))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/necesidades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].titulo").value("Intercambio sobre movilidad"))
                .andExpect(jsonPath("$[0].descripcion").value("Buscamos asistencia técnica para rutas seguras."))
                .andExpect(jsonPath("$[0].contacto").value("cooperacion@example.org"));
        org.assertj.core.api.Assertions.assertThat(jdbc.sql("""
                SELECT COUNT(*) FROM auditoria_cambio c JOIN necesidad_distrital n
                ON c.referencia=CAST(n.id AS VARCHAR(100))
                WHERE c.recurso='NECESIDAD' AND c.actor='servidor.demo' AND n.titulo=:titulo
                """).param("titulo", "Intercambio sobre movilidad").query(Integer.class).single()).isOne();
    }

    @Test
    void publicarRequiereSesion() throws Exception {
        mvc.perform(post("/api/interno/necesidades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Movilidad","descripcion":"Buscamos asistencia técnica."}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void rechazaIdentificadoresEnLaNarracionAntesDePublicar() throws Exception {
        mvc.perform(post("/api/interno/necesidades").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Movilidad","descripcion":"Contacte a alguien@example.org"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(globo.seguridad.TextoPublicable.MENSAJE));
    }

    @Test
    @Transactional
    void rechazaUnaNecesidadSinTituloYPermitePublicarSinContacto() throws Exception {
        String autorizacion = token();
        mvc.perform(post("/api/interno/necesidades")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"   ","descripcion":"Buscamos asistencia técnica."}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El título es obligatorio."));

        mvc.perform(post("/api/interno/necesidades")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Movilidad","descripcion":"Buscamos asistencia técnica."}
                                """))
                .andExpect(status().isCreated());
    }

    private String token() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"servidor.demo","clave":"globo2026"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(respuesta, "$.token");
    }
}
