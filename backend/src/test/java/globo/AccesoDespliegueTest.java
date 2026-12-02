package globo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties={"globo.acceso-demo=false", "jwt.secret=secreto-de-pruebas-para-el-perfil-sin-demo"})
@AutoConfigureMockMvc
class AccesoDespliegueTest {
    @Autowired MockMvc mvc;

    @Test
    void deshabilitaLaCuentaConocidaEnElDespliegue() throws Exception {
        mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"usuario":"servidor.demo","clave":"globo2026"}
                        """)).andExpect(status().isUnauthorized());
    }
}
