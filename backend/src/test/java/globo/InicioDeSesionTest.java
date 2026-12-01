package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Área interna: inicio de sesión del usuario mock (V3__usuarios_internos.sql, credenciales en el README). */
@SpringBootTest
@AutoConfigureMockMvc
class InicioDeSesionTest {

    @Autowired
    MockMvc mvc;

    @Test
    void iniciaSesionConLasCredencialesDelUsuarioMockYDevuelveUnTokenYSuNombre() throws Exception {
        mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.nombre").value("Servidor Demo"));
    }

    @Test
    void rechazaCredencialesIncorrectasCon401YUnMensajeEnEspanol() throws Exception {
        for (String credenciales : List.of(
                "{\"usuario\":\"servidor.demo\",\"clave\":\"otra-clave\"}",
                "{\"usuario\":\"no.existe\",\"clave\":\"globo2026\"}")) {
            mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON).content(credenciales))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value("Usuario o contraseña incorrectos"));
        }
    }

    @Test
    void noDejaEntrarAlAreaInternaSinToken() throws Exception {
        mvc.perform(get("/api/interno/yo")).andExpect(status().isUnauthorized());
    }

    @Test
    void dejaEntrarAlAreaInternaConUnTokenValidoYDevuelveElNombreDelUsuario() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(respuesta, "$.token");

        mvc.perform(get("/api/interno/yo").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Servidor Demo"));
    }

    @Autowired
    JdbcClient jdbc;

    @Test
    void guardaLaContrasenaConHashNoEnTextoPlano() {
        String guardada = jdbc.sql("SELECT clave_hash FROM usuario WHERE nombre_usuario = 'servidor.demo'")
                .query(String.class)
                .single();

        assertThat(guardada).doesNotContain("globo2026");
        assertThat(new BCryptPasswordEncoder().matches("globo2026", guardada)).isTrue();
    }
}
