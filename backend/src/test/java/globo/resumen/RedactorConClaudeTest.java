package globo.resumen;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RedactorConClaudeTest {

    /** El texto de una respuesta del modelo, ya escapado para ir dentro del JSON de la API. */
    static String comoJson(String texto) {
        return texto.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    @Test
    void elRedactorHaceUnaSolaLlamadaAlModeloConTodosLosCandidatosYEntiendeSuRespuesta() throws Exception {
        var llamadas = new AtomicInteger();
        var entrada = new AtomicReference<String>();
        String respuestaDelModelo = """
                ```json
                [{"n":1,"tipo":"CONVOCATORIA","relevancia":"Admite gobiernos locales de Colombia.","contacto":"Secretariado de la Red","plazo":"2031-09-30"},
                 {"n":2,"tipo":"NOTICIA","relevancia":"","contacto":null,"plazo":null}]
                ```
                """;
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/messages", intercambio -> {
            try (intercambio) {
                llamadas.incrementAndGet();
                entrada.set(new String(intercambio.getRequestBody().readAllBytes(), UTF_8));
                byte[] cuerpo = ("""
                        {"id":"msg_demo","type":"message","role":"assistant","model":"claude-haiku-4-5-20251001",
                         "content":[{"type":"text","text":"%s"}],"stop_reason":"end_turn","stop_sequence":null,
                         "usage":{"input_tokens":400,"output_tokens":120}}
                        """).formatted(comoJson(respuestaDelModelo)).getBytes(UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
            }
        });
        servidor.start();
        try {
            var cliente = AnthropicOkHttpClient.builder().apiKey("clave-local-de-prueba")
                    .baseUrl("http://127.0.0.1:" + servidor.getAddress().getPort()).build();
            var redactor = new RedactorConClaude(cliente, "claude-haiku-4-5-20251001");

            List<Redaccion> redacciones = redactor.redactar(List.of(
                    new Candidato("Convocatoria de movilidad", "https://example.org/a", LocalDate.of(2031, 5, 3),
                            "Se abre la convocatoria.", "Red de prueba"),
                    new Candidato("Nota sin explicación", "https://example.org/b", LocalDate.of(2031, 5, 2),
                            "Texto general.", "Diario de prueba")), List.of());

            assertThat(llamadas.get()).isEqualTo(1);
            assertThat(entrada.get()).contains("Convocatoria de movilidad", "https://example.org/a",
                    "Nota sin explicación", "Se abre la convocatoria.");
            // Los índices del modelo empiezan en 1; el redactor los entrega desde 0.
            assertThat(redacciones).hasSize(2);
            assertThat(redacciones.get(0)).isEqualTo(new Redaccion(0, "CONVOCATORIA",
                    "Admite gobiernos locales de Colombia.", "Secretariado de la Red", LocalDate.of(2031, 9, 30)));
            assertThat(redacciones.get(1).indice()).isEqualTo(1);
            assertThat(redacciones.get(1).relevancia()).isBlank();
            assertThat(redacciones.get(1).contacto()).isNull();
            assertThat(redacciones.get(1).plazo()).isNull();
        } finally {
            servidor.stop(0);
        }
    }

    @Test
    void sinClaveElRedactorNoEstaDisponible() {
        var redactor = new RedactorConClaude("", "claude-haiku-4-5-20251001");

        assertThatThrownBy(() -> redactor.redactar(List.of(), List.of()))
                .isInstanceOf(RedaccionNoDisponible.class);
    }

    @Test
    void elRedactorEnviaLasReferenciasEnLaMismaLlamadaYEntiendeAQuienRespondeCadaNovedad() throws Exception {
        var llamadas = new AtomicInteger();
        var entrada = new AtomicReference<String>();
        String respuestaDelModelo = """
                [{"n":1,"tipo":"NOTICIA","relevancia":"Sirve para las ciclorrutas.","contacto":null,"plazo":null,"responde":2},
                 {"n":2,"tipo":"NOTICIA","relevancia":"Nota general.","contacto":null,"plazo":null,"responde":null}]
                """;
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/messages", intercambio -> {
            try (intercambio) {
                llamadas.incrementAndGet();
                entrada.set(new String(intercambio.getRequestBody().readAllBytes(), UTF_8));
                byte[] cuerpo = ("""
                        {"id":"msg_demo","type":"message","role":"assistant","model":"claude-haiku-4-5-20251001",
                         "content":[{"type":"text","text":"%s"}],"stop_reason":"end_turn","stop_sequence":null,
                         "usage":{"input_tokens":500,"output_tokens":90}}
                        """).formatted(comoJson(respuestaDelModelo)).getBytes(UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
            }
        });
        servidor.start();
        try {
            var cliente = AnthropicOkHttpClient.builder().apiKey("clave-local-de-prueba")
                    .baseUrl("http://127.0.0.1:" + servidor.getAddress().getPort()).build();
            var redactor = new RedactorConClaude(cliente, "claude-haiku-4-5-20251001");

            List<Redaccion> redacciones = redactor.redactar(List.of(
                    new Candidato("Ciclorrutas premiadas", "https://example.org/a", LocalDate.of(2031, 5, 3),
                            "Una ciudad premia sus ciclorrutas.", "Diario de prueba"),
                    new Candidato("Nota general", "https://example.org/b", LocalDate.of(2031, 5, 2),
                            "Texto general.", "Diario de prueba")),
                    List.of(new Referencia("Reducir la contaminación del aire", "Medidas de calidad del aire"),
                            new Referencia("Ampliar la red de ciclorrutas", "Experiencias de ciclorrutas seguras"),
                            new Referencia("Movilidad sostenible", null)));

            assertThat(llamadas.get()).isEqualTo(1);
            assertThat(entrada.get()).contains("Reducir la contaminación del aire", "Ampliar la red de ciclorrutas",
                    "Experiencias de ciclorrutas seguras", "Movilidad sostenible", "Ciclorrutas premiadas");
            // El modelo numera las referencias desde 1; el redactor las entrega desde 0.
            assertThat(redacciones.get(0).responde()).isEqualTo(1);
            assertThat(redacciones.get(1).responde()).isNull();
        } finally {
            servidor.stop(0);
        }
    }
}

