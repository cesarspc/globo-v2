package globo.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "chat.turnos-por-minuto=100")
@AutoConfigureMockMvc
class ChatTest {
    @Autowired MockMvc mvc;
    @MockitoBean ClaudeChat claude;

    @BeforeEach
    void prepararClaude() {
        when(claude.disponible()).thenReturn(true);
        when(claude.responder(anyString(), anyString(), anyBoolean())).thenReturn(
                new ClaudeChat.Respuesta("Respuesta de prueba", List.of(), false));
    }

    @Test
    void citaElRegistroPublicoYRespondeIgualConYSinSesion() throws Exception {
        String pregunta = "{\"pregunta\":\"¿Qué fue la interacción 2026-0002?\"}";
        String anonima = preguntar(pregunta)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuentesGlobo[0].codigo").value("2026-0002"))
                .andExpect(jsonPath("$.ofrecerWeb").value(false))
                .andReturn().getResponse().getContentAsString();
        String sesion = mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(sesion, "$.token");
        mvc.perform(post("/api/chat").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(pregunta))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).isEqualTo(anonima));
        mvc.perform(get("/api/interacciones").param("texto", "2026-0002"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].codigo").value("2026-0002"));
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude, times(2)).responder(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getAllValues()).allSatisfy(valor ->
                assertThat(valor).contains("Inicio: 2026-01-17", "Fin: 2026-09-25"));
    }

    @Test
    void mandaAClaudeLaCifraExactaYLosFiltrosSinCargarRegistros() throws Exception {
        preguntar("{\"pregunta\":\"¿Cuántas interacciones están vigentes?\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.fuentesGlobo").isEmpty());
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responder(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getValue()).contains("estado: VIGENTE", " = 16").doesNotContain("Usuario enlace");
    }

    @Test
    void comparaLosPeriodosEnLaBaseYEnviaUnSoloTurnoAClaude() throws Exception {
        preguntar("{\"pregunta\":\"Compara las interacciones de 2024 y 2025\"}").andExpect(status().isOk());
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responder(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getValue())
                .contains("Años: [2024]; países: todos; estado: todos = 9",
                        "Años: [2025]; países: todos; estado: todos = 26");
    }

    @Test
    void recuperaPocosRegistrosYLimitaElTextoQueSeEnvia() throws Exception {
        preguntar("{\"pregunta\":\"¿Qué proyectos tuvo Bogotá con Canadá?\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.fuentesGlobo[0].codigo").isNotEmpty());
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responder(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getValue()).contains("CANADA")
                .doesNotContain("Usuario enlace").hasSizeLessThanOrEqualTo(1450);
    }

    @Test
    void respondeElSeguimientoConElPeriodoNuevoYConservaLaReferenciaAnteriorIntacta() throws Exception {
        preguntar("""
                {"pregunta":"¿Y en 2025?","anterior":"¿Cuántas interacciones hubo en 2024?"}
                """).andExpect(status().isOk());
        var pregunta = ArgumentCaptor.forClass(String.class);
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responder(pregunta.capture(), evidencia.capture(), eq(false));
        assertThat(pregunta.getValue()).contains("Referencia anterior: ¿Cuántas interacciones hubo en 2024?",
                "Pregunta actual: ¿Y en 2025?");
        assertThat(evidencia.getValue()).contains("Años: [2025]", " = 26").doesNotContain("2024");
    }

    @Test
    void ofreceLaWebSinActivarlaYPresentaSusCitasTrasConfirmar() throws Exception {
        preguntar("{\"pregunta\":\"¿Cuál es la tasa de inflación de Marte?\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.ofrecerWeb").value(true));
        verify(claude).responder(anyString(), anyString(), eq(false));

        when(claude.responder(anyString(), anyString(), eq(true))).thenReturn(
                new ClaudeChat.Respuesta("Resultado externo", List.of(
                        new ClaudeChat.FuenteWeb("Fuente de prueba", "https://example.org/fuente")), false));
        preguntar("{\"pregunta\":\"¿Cuál es la tasa de inflación de Marte?\",\"buscarWeb\":true}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.fuentesWeb[0].url").value("https://example.org/fuente"))
                .andExpect(jsonPath("$.fuentesGlobo").isEmpty()).andExpect(jsonPath("$.ofrecerWeb").value(false));
        verify(claude).responder(anyString(), anyString(), eq(true));
    }

    @Test
    void rechazaUnaPreguntaVaciaSinInvocarAlProveedor() throws Exception {
        preguntar("{\"pregunta\":\"  \"}").andExpect(status().isBadRequest());
        verifyNoInteractions(claude);
    }

    @Test
    void informaSiElChatNoEstaConfigurado() throws Exception {
        when(claude.disponible()).thenReturn(false);
        preguntar("{\"pregunta\":\"Hola\"}").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value("El asistente de GLOBO aún no está habilitado."));
    }

    private ResultActions preguntar(String cuerpo) throws Exception {
        return mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }
}
