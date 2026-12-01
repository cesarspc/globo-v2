package globo.chat;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ClaudeChatTest {

    @Test
    void usaElSdkConSalidaAcotadaYAgregaLaHerramientaWebSoloCuandoSePide() throws Exception {
        var entrada = new AtomicReference<String>();
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/messages", intercambio -> {
            try (intercambio) {
                entrada.set(new String(intercambio.getRequestBody().readAllBytes(), UTF_8));
                byte[] cuerpo = """
                        {"id":"msg_demo","type":"message","role":"assistant","model":"claude-haiku-4-5-20251001",
                         "content":[{"type":"text","text":"# **Respuesta de prueba**","citations":[
                           {"type":"web_search_result_location","url":"https://example.org/",
                            "title":"Fuente de prueba","cited_text":"Fragmento","encrypted_index":"idx"}
                         ]}],"stop_reason":"end_turn","stop_sequence":null,
                         "usage":{"input_tokens":220,"output_tokens":19,"server_tool_use":{"web_search_requests":1}}}
                        """.getBytes(UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
            }
        });
        servidor.start();
        try {
            var cliente = AnthropicOkHttpClient.builder().apiKey("clave-local-de-prueba")
                    .baseUrl("http://127.0.0.1:" + servidor.getAddress().getPort()).build();
            var claude = new ClaudeChat(cliente, "claude-haiku-4-5-20251001");
            assertThat(claude.responder("¿Cuántas?", "Resultado = 16", false).fuentesWeb()).isEmpty();
            assertThat(entrada.get()).doesNotContain("web_search", "\"tools\"").contains("Resultado = 16");
            int salidaMaxima = JsonPath.read(entrada.get(), "$.max_tokens");
            assertThat(salidaMaxima).isEqualTo(350);

            var respuesta = claude.responder("Busca en la web", "Sin coincidencias", true);
            int busquedas = JsonPath.read(entrada.get(), "$.tools[0].max_uses");
            assertThat(busquedas).isEqualTo(1);
            assertThat(respuesta.texto()).isEqualTo("Respuesta de prueba");
            assertThat(respuesta.fuentesWeb()).containsExactly(
                    new ClaudeChat.FuenteWeb("Fuente de prueba", "https://example.org/"));
        } finally {
            servidor.stop(0);
        }
    }
}
