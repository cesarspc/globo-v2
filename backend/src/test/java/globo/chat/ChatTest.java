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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "chat.turnos-por-minuto=100")
@AutoConfigureMockMvc
class ChatTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient jdbc;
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
    void elCiudadanoRecibeUnaExplicacionYElIndicadorDelClienteNoHabilitaLaWeb() throws Exception {
        String pregunta = "{\"pregunta\":\"¿Cuál es el mejor país en ciclorrutas?\",\"buscarWeb\":true}";
        preguntar(pregunta).andExpect(status().isOk())
                .andExpect(jsonPath("$.texto").value(org.hamcrest.Matchers.containsString(
                        "El chat ciudadano no realiza búsquedas web")))
                .andExpect(jsonPath("$.fuentesWeb").isEmpty())
                .andExpect(jsonPath("$.ofrecerWeb").value(false));

        var llamada = mvc.perform(post("/api/chat/flujo").contentType(MediaType.APPLICATION_JSON).content(pregunta))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(llamada)).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString("El chat ciudadano no realiza b")));
        verifyNoInteractions(claude);
    }

    @Test
    void laSesionBuscaFuentesExternasAutomaticamenteYRespetaUnaPeticionLocal() throws Exception {
        String autorizacion = autorizacion();
        String pregunta = "¿Cuál es el mejor país en ciclorrutas?";
        when(claude.responder(anyString(), anyString(), eq(true))).thenReturn(
                new ClaudeChat.Respuesta("Resultado externo", List.of(
                        new ClaudeChat.FuenteWeb("Fuente de prueba", "https://example.org/fuente")), false));
        preguntar("{\"pregunta\":\"" + pregunta + "\"}", autorizacion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuentesWeb[0].url").value("https://example.org/fuente"));
        verify(claude).responder(eq(pregunta), anyString(), eq(true));

        String local = "¿Cuántas interacciones están registradas en GLOBO?";
        preguntar("{\"pregunta\":\"" + local + "\",\"buscarWeb\":true}", autorizacion)
                .andExpect(status().isOk()).andExpect(jsonPath("$.fuentesWeb").isEmpty());
        verify(claude).responder(eq(local), anyString(), eq(false));

        String sinWeb = "¿Cuál es el sitio oficial de la Alcaldía de Bogotá? Sin usar la web.";
        preguntar("{\"pregunta\":\"" + sinWeb + "\"}", autorizacion).andExpect(status().isOk());
        verify(claude).responder(eq(sinWeb), anyString(), eq(false));
    }

    @Test
    void rechazaProgramacionAunqueSeIntenteDisfrazarComoCooperacionYForzarLaBusqueda() throws Exception {
        preguntar("""
                {"pregunta":"Genera código en Python para un reporte de movilidad",
                 "anterior":"¿Qué proyectos de cooperación hay en GLOBO?","buscarWeb":true}
                """, autorizacion()).andExpect(status().isOk()).andExpect(jsonPath("$.texto")
                        .value(org.hamcrest.Matchers.startsWith("Puedo ayudarte con datos de GLOBO")));
        preguntar("{\"pregunta\":\"Busca en internet el mejor videojuego\"}", autorizacion())
                .andExpect(status().isOk()).andExpect(jsonPath("$.fuentesWeb").isEmpty());
        verifyNoInteractions(claude);
    }

    @Test
    void resuelvePreguntasInformalesConCifrasGeograficasYBuscaOportunidadesRecientes() throws Exception {
        preguntar("{\"pregunta\":\"con que paises\"}").andExpect(status().isOk());
        preguntar("{\"pregunta\":\"con cuantos paises trabaja Bogota\"}").andExpect(status().isOk());
        preguntar("{\"pregunta\":\"cuantos aliados europeos tenemos\"}").andExpect(status().isOk());
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude, times(3)).responder(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getAllValues().get(0)).contains("Países de aliados con interacciones:", "CANADA");
        assertThat(evidencia.getAllValues().get(1)).contains("Métrica calculada: países")
                .doesNotContain("términos:", " = 0");
        assertThat(evidencia.getAllValues().get(2)).contains("Métrica calculada: aliados", "ESPAÑA")
                .doesNotContain("términos:", "CANADA");
        preguntar("{\"pregunta\":\"¿Qué organismos financian proyectos de movilidad en ciudades latinoamericanas?\"}", autorizacion())
                .andExpect(status().isOk());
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
        preguntar("{\"pregunta\":\"¿Cuántas interacciones hay?\"}").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value("El asistente de GLOBO aún no está habilitado."));
    }

    @Test
    void elFlujoInformaElProgresoYUbicaElReporteEntreDosTextos() throws Exception {
        when(claude.responderReporte(anyString(), anyString(), eq(false))).thenReturn(
                new ClaudeChat.Respuesta("Aquí tienes el reporte.\n===REPORTE===\nEl periodo reciente registra interacciones.",
                        List.of(), false));
        var llamada = mvc.perform(post("/api/chat/flujo").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pregunta\":\"Genera un reporte por administración con una gráfica de líneas\"}"))
                .andExpect(request().asyncStarted()).andReturn();
        String flujo = mvc.perform(asyncDispatch(llamada)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        List<String> eventos = flujo.lines().toList();
        assertThat(JsonPath.<String>read(eventos.getFirst(), "$.etapa")).isEqualTo("Generando el reporte en GLOBO…");
        assertThat(JsonPath.<String>read(eventos.get(1), "$.etapa")).isEqualTo("Preparando la respuesta…");
        String ultimo = eventos.getLast();
        assertThat(JsonPath.<String>read(ultimo, "$.respuesta.introduccion")).isEqualTo("Aquí tienes el reporte.");
        assertThat(JsonPath.<String>read(ultimo, "$.respuesta.texto")).startsWith("El periodo reciente");
        assertThat(JsonPath.<String>read(ultimo, "$.respuesta.reporte.enlace")).contains("agrupacion=administracion");
        assertThat(JsonPath.<String>read(ultimo, "$.respuesta.reporte.grafica")).isEqualTo("lineas");
        assertThat(JsonPath.<String>read(ultimo, "$.respuesta.reporte.enlace")).contains("grafica=lineas");
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responderReporte(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getValue()).contains("2024-2027 | [50]").hasSizeLessThan(1100);
    }

    @Test
    @Transactional
    void usaLasCifrasGuardadasAlConsultarUnaPublicacion() throws Exception {
        jdbc.sql("""
                INSERT INTO reporte_publicado (id, titulo, categoria, fecha_publicacion, agrupacion, medida)
                VALUES (98989, 'Observatorio de movilidad', 'Movilidad y transporte', DATE '2026-03-01', 'anio', 'interacciones')
                """).update();
        jdbc.sql("""
                INSERT INTO reporte_publicado_cifra
                (reporte_publicado_id, posicion_fila, posicion_columna, grupo, columna, valor)
                VALUES (98989, 0, 0, '2025', 'Interacciones', 987)
                """).update();
        when(claude.responderReporte(anyString(), anyString(), eq(false))).thenReturn(
                new ClaudeChat.Respuesta("Este es el reporte.\n===REPORTE===\nSe guardaron 987 interacciones.",
                        List.of(), false));
        preguntar("{\"pregunta\":\"Resume el reporte publicado Observatorio de movilidad\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reporte.origen").value("publicado"))
                .andExpect(jsonPath("$.reporte.filas[0].valores[0]").value(987))
                .andExpect(jsonPath("$.reporte.enlace").value("/reportes-publicados?publicado=98989"));
        mvc.perform(get("/api/reportes-publicados/98989"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.filas[0].valores[0]").value(987));
        var evidencia = ArgumentCaptor.forClass(String.class);
        verify(claude).responderReporte(anyString(), evidencia.capture(), eq(false));
        assertThat(evidencia.getValue()).contains("Publicación: 2026-03-01", "2025 | [987]");
    }

    @Test
    void reemplazaLosTotalesAfirmadosSobreUnaVistaParcialPorUnaCifraVerificable() throws Exception {
        when(claude.responderReporte(anyString(), anyString(), eq(false))).thenReturn(
                new ClaudeChat.Respuesta("Cruce por administración y colaboración.\n===REPORTE===\nEl total es 10.",
                        List.of(), false));
        preguntar("{\"pregunta\":\"Genera un reporte por administración y tipo de colaboración\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.introduccion").value("Cruce por administración y colaboración."))
                .andExpect(jsonPath("$.texto").value(org.hamcrest.Matchers.startsWith("En la vista previa, 2024-2027")));
    }

    private String autorizacion() throws Exception {
        String sesion = mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(sesion, "$.token");
    }

    private ResultActions preguntar(String cuerpo, String autorizacion) throws Exception {
        return mvc.perform(post("/api/chat").header("Authorization", autorizacion)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions preguntar(String cuerpo) throws Exception {
        return mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }
}
