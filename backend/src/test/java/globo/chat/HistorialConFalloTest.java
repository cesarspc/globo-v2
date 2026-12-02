package globo.chat;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "chat.turnos-por-minuto=1000")
@AutoConfigureMockMvc
class HistorialConFalloTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ClaudeChat claude;

    @MockitoBean
    HistorialDelChat historial;

    @Test
    void siElGuardadoFallaElChatIgualResponde() throws Exception {
        when(claude.disponible()).thenReturn(true);
        when(claude.responder(anyString(), anyString(), anyBoolean()))
                .thenReturn(new ClaudeChat.Respuesta("Respuesta de prueba", List.of(), false));
        doThrow(new IllegalStateException("la base de datos no responde")).when(historial)
                .guardar(any(), any(), any());
        String sesion = mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andReturn().getResponse().getContentAsString(UTF_8);
        String token = JsonPath.read(sesion, "$.token");

        var llamada = mvc.perform(post("/api/chat/flujo").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"¿Cuántas interacciones están vigentes?\"}"))
                .andExpect(request().asyncStarted()).andReturn();
        String eventos = mvc.perform(asyncDispatch(llamada)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(UTF_8);

        List<String> lineas = eventos.lines().toList();
        assertThat((String) JsonPath.read(lineas.getLast(), "$.respuesta.texto")).isEqualTo("Respuesta de prueba");
        assertThat((Object) JsonPath.read(lineas.getLast(), "$.error")).isNull();
    }
}
