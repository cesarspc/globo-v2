package globo.chat;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * El historial del chat de los servidores públicos. Estas pruebas no son transaccionales: el chat en streaming guarda
 * desde otro hilo. Por eso usan dos usuarios propios, que crean y borran, y nunca tocan los datos de servidor.demo.
 */
@SpringBootTest(properties = "chat.turnos-por-minuto=1000")
@AutoConfigureMockMvc
class HistorialDelChatTest {

    static final String UNO = "prueba.historial.uno";
    static final String DOS = "prueba.historial.dos";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @MockitoBean
    ClaudeChat claude;

    @BeforeEach
    void preparar() {
        limpiar();
        for (String usuario : List.of(UNO, DOS)) {
            jdbc.sql("INSERT INTO usuario (nombre_usuario, clave_hash, nombre) "
                            + "SELECT :n, clave_hash, :n FROM usuario WHERE nombre_usuario = 'servidor.demo'")
                    .param("n", usuario).update();
        }
        when(claude.disponible()).thenReturn(true);
        when(claude.responder(anyString(), anyString(), anyBoolean()))
                .thenReturn(new ClaudeChat.Respuesta("Respuesta de prueba", List.of(), false));
    }

    @AfterEach
    void limpiar() {
        for (String tabla : List.of("chat_turno_archivo", "chat_turno")) {
            jdbc.sql("DELETE FROM " + tabla + " WHERE usuario_id IN (SELECT id FROM usuario WHERE nombre_usuario IN (:u))")
                    .param("u", List.of(UNO, DOS)).update();
        }
        jdbc.sql("DELETE FROM usuario WHERE nombre_usuario IN (:u)").param("u", List.of(UNO, DOS)).update();
    }

    String token(String usuario) throws Exception {
        String respuesta = mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"" + usuario + "\",\"clave\":\"globo2026\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(UTF_8);
        return JsonPath.read(respuesta, "$.token");
    }

    /** Pregunta por la ruta en streaming que usa la pantalla; devuelve los eventos. Sin token, es ciudadanía. */
    String preguntar(String token, String pregunta) throws Exception {
        var peticion = post("/api/chat/flujo").contentType(MediaType.APPLICATION_JSON)
                .content("{\"pregunta\":\"" + pregunta + "\"}");
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        var llamada = mvc.perform(peticion).andExpect(request().asyncStarted()).andReturn();
        return mvc.perform(asyncDispatch(llamada)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(UTF_8);
    }

    String historial(String token) throws Exception {
        return mvc.perform(get("/api/interno/chat/historial").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(UTF_8);
    }

    List<String> preguntasDe(String token) throws Exception {
        return JsonPath.read(historial(token), "$[*].pregunta");
    }

    void sembrar(String usuario, int cantidad) {
        for (int i = 1; i <= cantidad; i++) {
            jdbc.sql("INSERT INTO chat_turno (usuario_id, creado, pregunta, texto) "
                            + "SELECT id, :creado, :pregunta, 'Texto guardado' FROM usuario WHERE nombre_usuario = :u")
                    .param("creado", LocalDateTime.of(2031, 1, 1, 8, 0).plusMinutes(i))
                    .param("pregunta", "Pregunta " + i).param("u", usuario).update();
        }
    }

    int turnos(String tabla, String usuario) {
        return jdbc.sql("SELECT COUNT(*) FROM " + tabla + " t JOIN usuario u ON u.id = t.usuario_id "
                        + "WHERE u.nombre_usuario = :u")
                .param("u", usuario).query(Integer.class).single();
    }

    @Test
    void unServidorConSesionQuePreguntaAlChatDejaElTurnoGuardadoPreguntaRespuestaYFuentes() throws Exception {
        String token = token(UNO);

        preguntar(token, "¿Qué fue la interacción 2026-0002?");

        String json = historial(token);
        assertThat((List<?>) JsonPath.read(json, "$")).hasSize(1);
        assertThat((String) JsonPath.read(json, "$[0].pregunta")).isEqualTo("¿Qué fue la interacción 2026-0002?");
        assertThat((String) JsonPath.read(json, "$[0].respuesta.texto")).isEqualTo("Respuesta de prueba");
        assertThat((String) JsonPath.read(json, "$[0].respuesta.fuentesGlobo[0].codigo")).isEqualTo("2026-0002");
    }

    @Test
    void elHistorialSeEntregaEnElOrdenEnQueOcurrioYSoloElDelUsuarioAutenticado() throws Exception {
        String uno = token(UNO);
        String dos = token(DOS);

        preguntar(uno, "¿Cuántas interacciones están vigentes?");
        preguntar(dos, "¿Cuántos aliados tiene Bogotá?");
        preguntar(uno, "¿Cuántas entidades hay?");

        assertThat(preguntasDe(uno)).containsExactly("¿Cuántas interacciones están vigentes?", "¿Cuántas entidades hay?");
        assertThat(preguntasDe(dos)).containsExactly("¿Cuántos aliados tiene Bogotá?");
    }

    @Test
    void sinSesionElChatSigueFuncionandoYNoGuardaNada() throws Exception {
        int antes = jdbc.sql("SELECT COUNT(*) FROM chat_turno").query(Integer.class).single();

        String eventos = preguntar(null, "¿Cuántas interacciones están vigentes?");

        assertThat(eventos).contains("Respuesta de prueba");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM chat_turno").query(Integer.class).single()).isEqualTo(antes);
    }

    @Test
    void unaConsultaQueTerminaEnErrorNoSeGuardaComoTurno() throws Exception {
        when(claude.disponible()).thenReturn(false);
        String token = token(UNO);

        String eventos = preguntar(token, "¿Cuántas interacciones están vigentes?");

        assertThat(eventos).contains("\"error\"").doesNotContain("Respuesta de prueba");
        assertThat(preguntasDe(token)).isEmpty();
    }

    @Test
    void alPasarDe50TurnosElMasViejoPasaAlArchivoConSuFechaYSuMotivoYNoSeBorra() throws Exception {
        String token = token(UNO);
        sembrar(UNO, 50);

        preguntar(token, "¿Cuántas interacciones están vigentes?");

        List<String> preguntas = preguntasDe(token);
        assertThat(preguntas).hasSize(50);
        assertThat(preguntas.getFirst()).isEqualTo("Pregunta 2");
        assertThat(preguntas.getLast()).isEqualTo("¿Cuántas interacciones están vigentes?");
        assertThat(turnos("chat_turno", UNO)).isEqualTo(50);
        assertThat(turnos("chat_turno_archivo", UNO)).isEqualTo(1);
        var archivado = jdbc.sql("SELECT a.pregunta, a.texto, a.motivo, a.creado, a.archivado FROM chat_turno_archivo a "
                        + "JOIN usuario u ON u.id = a.usuario_id WHERE u.nombre_usuario = :u")
                .param("u", UNO).query().singleRow();
        assertThat(archivado.get("pregunta")).isEqualTo("Pregunta 1");
        assertThat(archivado.get("texto")).isEqualTo("Texto guardado");
        assertThat(archivado.get("motivo")).isEqualTo("LIMITE");
        assertThat(archivado.get("creado")).isNotNull();
        assertThat(archivado.get("archivado")).isNotNull();
    }

    @Test
    void borrarElHistorialLoVaciaParaEseUsuarioYLoPasaEnteroAlArchivoConElMotivoBorrado() throws Exception {
        String uno = token(UNO);
        sembrar(UNO, 3);
        sembrar(DOS, 1);

        mvc.perform(post("/api/interno/chat/historial/borrar").header("Authorization", "Bearer " + uno))
                .andExpect(status().isNoContent());

        assertThat(preguntasDe(uno)).isEmpty();
        assertThat(turnos("chat_turno", UNO)).isZero();
        assertThat(turnos("chat_turno_archivo", UNO)).isEqualTo(3);
        List<String> motivos = jdbc.sql("SELECT a.motivo FROM chat_turno_archivo a JOIN usuario u ON u.id = a.usuario_id "
                        + "WHERE u.nombre_usuario = :u").param("u", UNO).query(String.class).list();
        assertThat(motivos).containsOnly("BORRADO");
        List<String> archivadas = jdbc.sql("SELECT a.pregunta FROM chat_turno_archivo a JOIN usuario u "
                        + "ON u.id = a.usuario_id WHERE u.nombre_usuario = :u ORDER BY a.turno_id")
                .param("u", UNO).query(String.class).list();
        assertThat(archivadas).containsExactly("Pregunta 1", "Pregunta 2", "Pregunta 3");
        assertThat(turnos("chat_turno", DOS)).isEqualTo(1); // el de otro usuario no se toca
    }

    @Test
    void leerOBorrarElHistorialSinTokenResponde401() throws Exception {
        mvc.perform(get("/api/interno/chat/historial")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/interno/chat/historial/borrar")).andExpect(status().isUnauthorized());
    }
}
