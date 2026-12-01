package globo.chat;

import com.anthropic.errors.AnthropicException;
import java.time.Clock;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ChatController {
    record Pregunta(String pregunta, String anterior, Boolean buscarWeb) {}
    record Respuesta(String texto, List<EvidenciaInteracciones.Fuente> fuentesGlobo,
                     List<ClaudeChat.FuenteWeb> fuentesWeb, boolean ofrecerWeb, boolean incompleta) {}
    record ErrorChat(String mensaje) {}

    private static final Logger LOG = LoggerFactory.getLogger(ChatController.class);
    private static final int MAX_PREGUNTA = 480;
    private static final Pattern PETICION_WEB = Pattern.compile(
            "^[¿¡\\s]*(?:(?:por favor|puedes|podrias|quiero que)\\s+)?"
                    + "(?:busca(?:r)?|busques|busqueda|consulta(?:r)?|investiga(?:r)?)\\s+"
                    + "(?:en\\s+)?(?:la\\s+)?(?:web|internet|en linea)\\b");
    private static final Pattern SEGUIMIENTO = Pattern.compile("^[¿\\s]*(?:y\\b|tambien\\b|ahora\\b)");
    private static final Pattern ANIO = Pattern.compile("\\b20\\d{2}\\b(?!-\\d{4}\\b)");

    private final EvidenciaInteracciones datos;
    private final ClaudeChat claude;
    private final int maxTurnos;
    private final Clock reloj = Clock.systemUTC();
    private long minuto;
    private int turnos;

    ChatController(EvidenciaInteracciones datos, ClaudeChat claude,
                   @Value("${chat.turnos-por-minuto}") int maxTurnos) {
        this.datos = datos;
        this.claude = claude;
        this.maxTurnos = Math.max(1, maxTurnos);
    }

    @PostMapping("/api/chat")
    ResponseEntity<?> preguntar(@RequestBody Pregunta solicitud) {
        String pregunta = limpiar(solicitud.pregunta());
        String anterior = limpiar(solicitud.anterior());
        if (pregunta.isEmpty() || pregunta.length() > MAX_PREGUNTA || anterior.length() > MAX_PREGUNTA) {
            return error(HttpStatus.BAD_REQUEST, "Escribe una pregunta de 1 a 480 caracteres.");
        }
        if (!claude.disponible()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "El asistente de GLOBO aún no está habilitado.");
        }
        if (!admitirTurno()) {
            return error(HttpStatus.TOO_MANY_REQUESTS, "El asistente está ocupado. Intenta de nuevo en un minuto.");
        }

        String normal = EvidenciaInteracciones.normalizar(pregunta);
        boolean buscarWeb = Boolean.TRUE.equals(solicitud.buscarWeb()) || (PETICION_WEB.matcher(normal).find()
                && !normal.matches(".*\\b(?:no|sin)\\b.*\\b(?:web|internet|en linea)\\b.*"));
        String consulta = pregunta;
        String preguntaClaude = pregunta;
        if (!anterior.isEmpty() && SEGUIMIENTO.matcher(normal).find()) {
            String base = ANIO.matcher(pregunta).find() ? ANIO.matcher(anterior).replaceAll("") : anterior;
            consulta = base + " / Seguimiento: " + pregunta;
            preguntaClaude = "Referencia anterior: " + anterior + "\nPregunta actual: " + pregunta;
        }
        EvidenciaInteracciones.Evidencia evidencia = datos.buscar(consulta);
        try {
            ClaudeChat.Respuesta respuesta = claude.responder(preguntaClaude, evidencia.contexto(), buscarWeb);
            if (respuesta.texto().isBlank()) {
                return error(HttpStatus.BAD_GATEWAY, "No se completó la respuesta. Puedes volver a intentarlo.");
            }
            return ResponseEntity.ok(new Respuesta(respuesta.texto(), evidencia.fuentes(),
                    respuesta.fuentesWeb(), !buscarWeb && !evidencia.suficiente(), respuesta.incompleta()));
        } catch (AnthropicException fallo) {
            LOG.warn("chat_claude fallo={}", fallo.getClass().getSimpleName());
            return error(HttpStatus.BAD_GATEWAY, "El asistente no pudo responder. Intenta de nuevo.");
        }
    }

    private synchronized boolean admitirTurno() {
        long actual = reloj.instant().getEpochSecond() / 60;
        if (minuto != actual) {
            minuto = actual;
            turnos = 0;
        }
        if (turnos >= maxTurnos) return false;
        turnos++;
        return true;
    }

    private static String limpiar(String valor) {
        return valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
    }

    private static ResponseEntity<ErrorChat> error(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado).body(new ErrorChat(mensaje));
    }
}
