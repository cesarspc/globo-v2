package globo.chat;

import com.anthropic.errors.AnthropicException;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import tools.jackson.databind.json.JsonMapper;

@RestController
class ChatController {
    record Pregunta(String pregunta, String anterior, Boolean buscarWeb) {}
    record Respuesta(String texto, List<EvidenciaInteracciones.Fuente> fuentesGlobo,
                     List<ClaudeChat.FuenteWeb> fuentesWeb, boolean ofrecerWeb, boolean incompleta,
                     String introduccion, ReportesEnChat.Vista reporte, List<ReportesEnChat.Referencia> reportes) {}
    record ErrorChat(String mensaje) {}
    record Evento(String etapa, Respuesta respuesta, String error) {}

    private static final Logger LOG = LoggerFactory.getLogger(ChatController.class);
    private static final int MAX_PREGUNTA = 480;
    private static final Pattern CALCULO_NO_VERIFICADO = Pattern.compile("%|\\b(?:total(?:es)?|suma[ns]?|saldo|por ciento)\\b");
    private static final Pattern SEGUIMIENTO = Pattern.compile(
            "^[¿\\s]*(?:(?:y|tambien|ahora)\\s+(?:en|para|con)\\b|(?:en|para)\\s+20\\d{2}\\b)");
    private static final Pattern ANIO = Pattern.compile("\\b20\\d{2}\\b(?!-\\d{4}\\b)");

    private final EvidenciaInteracciones datos;
    private final ClaudeChat claude;
    private final ReportesEnChat reportes;
    private final JsonMapper json;
    private final HistorialDelChat historial;
    private final int maxTurnos;
    private final Clock reloj = Clock.systemUTC();
    private long minuto;
    private int turnos;

    ChatController(EvidenciaInteracciones datos, ClaudeChat claude, ReportesEnChat reportes, JsonMapper json,
                   HistorialDelChat historial, @Value("${chat.turnos-por-minuto}") int maxTurnos) {
        this.datos = datos;
        this.claude = claude;
        this.reportes = reportes;
        this.json = json;
        this.historial = historial;
        this.maxTurnos = Math.max(1, maxTurnos);
    }

    @PostMapping("/api/chat")
    ResponseEntity<?> preguntar(@RequestBody Pregunta solicitud, @AuthenticationPrincipal Jwt token) {
        return preguntar(solicitud, token != null, etapa -> {});
    }

    @PostMapping(value = "/api/chat/flujo", produces = "application/x-ndjson")
    ResponseEntity<StreamingResponseBody> flujo(@RequestBody Pregunta solicitud, @AuthenticationPrincipal Jwt token) {
        // El usuario se toma antes del streaming: la respuesta se escribe desde otro hilo.
        String usuario = token == null ? null : token.getSubject();
        return ResponseEntity.ok().header("Cache-Control", "no-store").header("X-Accel-Buffering", "no")
                .body(salida -> {
                    try {
                        var respuesta = preguntar(solicitud, usuario != null, etapa -> escribir(salida, new Evento(etapa, null, null)));
                        if (respuesta.getBody() instanceof Respuesta bien) {
                            guardarTurno(usuario, solicitud, bien);
                            escribir(salida, new Evento(null, bien, null));
                        } else if (respuesta.getBody() instanceof ErrorChat fallo) {
                            escribir(salida, new Evento(null, null, fallo.mensaje()));
                        }
                    } catch (UncheckedIOException desconectado) {
                        throw desconectado.getCause();
                    } catch (RuntimeException fallo) {
                        LOG.warn("chat_flujo fallo={}", fallo.getClass().getSimpleName());
                        escribir(salida, new Evento(null, null, "No se pudo completar la consulta. Intenta de nuevo."));
                    }
                });
    }

    /** Solo con sesión iniciada. Si falla, el chat sigue: se registra el error y el servidor recibe su respuesta. */
    private void guardarTurno(String usuario, Pregunta solicitud, Respuesta respuesta) {
        if (usuario == null) {
            return;
        }
        try {
            historial.guardar(usuario, limpiar(solicitud.pregunta()), respuesta);
        } catch (RuntimeException fallo) {
            LOG.warn("chat_historial fallo={}", fallo.getClass().getSimpleName());
        }
    }

    private void escribir(OutputStream salida, Evento evento) {
        try {
            salida.write((json.writeValueAsString(evento) + "\n").getBytes(StandardCharsets.UTF_8));
            salida.flush();
        } catch (IOException fallo) {
            throw new UncheckedIOException(fallo);
        }
    }

    private ResponseEntity<?> preguntar(Pregunta solicitud, boolean accesoInstitucional, Consumer<String> progreso) {
        String pregunta = limpiar(solicitud.pregunta());
        String anterior = limpiar(solicitud.anterior());
        if (pregunta.isEmpty() || pregunta.length() > MAX_PREGUNTA || anterior.length() > MAX_PREGUNTA) {
            return error(HttpStatus.BAD_REQUEST, "Escribe una pregunta de 1 a 480 caracteres.");
        }
        if (!admitirTurno()) {
            return error(HttpStatus.TOO_MANY_REQUESTS, "El asistente está ocupado. Intenta de nuevo en un minuto.");
        }

        String normal = EvidenciaInteracciones.normalizar(pregunta);
        String consulta = pregunta;
        String preguntaClaude = pregunta;
        if (!anterior.isEmpty() && SEGUIMIENTO.matcher(normal).find()
                && !AlcanceDelChat.ajena(EvidenciaInteracciones.normalizar(anterior))) {
            String base = ANIO.matcher(pregunta).find() ? ANIO.matcher(anterior).replaceAll("") : anterior;
            consulta = base + " / Seguimiento: " + pregunta;
            preguntaClaude = "Referencia anterior: " + anterior + "\nPregunta actual: " + pregunta;
        }
        String alcance = EvidenciaInteracciones.normalizar(consulta);
        if (AlcanceDelChat.ajena(normal) || !AlcanceDelChat.pertinente(alcance)) {
            return orientar("Puedo ayudarte con datos de GLOBO, cooperación internacional y temas de interés público. "
                    + "Por ejemplo, pregúntame con qué países coopera Bogotá.");
        }
        ReportesEnChat.Resultado resultadoReporte = null;
        if (reportes.corresponde(consulta)) {
            resultadoReporte = reportes.consultar(consulta, progreso);
        }
        EvidenciaInteracciones.Evidencia evidencia = resultadoReporte == null
                ? datos.buscar(consulta) : null;
        boolean necesitaWeb = evidencia != null && AlcanceDelChat.buscarFuera(alcance, evidencia.suficiente());
        if (necesitaWeb && !accesoInstitucional) {
            return orientar("El chat ciudadano no realiza búsquedas web. Puedo ayudarte a explorar los datos y "
                    + "reportes de GLOBO sobre este tema.");
        }
        if (!claude.disponible()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "El asistente de GLOBO aún no está habilitado.");
        }
        boolean buscarWeb = necesitaWeb && accesoInstitucional;
        progreso.accept(buscarWeb ? "Buscando fuentes en la web…" : "Preparando la respuesta…");
        try {
            ClaudeChat.Respuesta respuesta = resultadoReporte == null
                    ? claude.responder(preguntaClaude, evidencia.contexto(), buscarWeb)
                    : claude.responderReporte(preguntaClaude, resultadoReporte.evidencia(), false);
            if (respuesta.texto().isBlank()) {
                return error(HttpStatus.BAD_GATEWAY, "No se completó la respuesta. Puedes volver a intentarlo.");
            }
            if (resultadoReporte == null) {
                return ResponseEntity.ok(new Respuesta(respuesta.texto(), evidencia.fuentes(), buscarWeb ? respuesta.fuentesWeb() : List.of(),
                        false, respuesta.incompleta(), null, null, List.of()));
            }
            var vista = resultadoReporte.reporte();
            String[] secciones = respuesta.texto().split("(?m)^\\s*===REPORTE===\\s*$", 2);
            String antes = null;
            String despues = secciones[0].strip();
            if (vista != null) {
                antes = secciones.length == 2 && !secciones[0].isBlank() ? secciones[0].strip()
                        : "publicado".equals(vista.origen()) ? "Este es el reporte publicado en GLOBO."
                        : "Generé esta vista previa con los datos de GLOBO.";
                if (secciones.length == 2) despues = secciones[1].strip();
                if (despues.isBlank() || (vista.totalFilas() > vista.filas().size()
                        || vista.totalColumnas() > vista.columnas().size())
                        && CALCULO_NO_VERIFICADO.matcher(EvidenciaInteracciones.normalizar(despues)).find()) {
                    if (!vista.filas().isEmpty() && !vista.columnas().isEmpty()) {
                        var fila = vista.filas().getFirst();
                        String cifra = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CO"))
                                .format(fila.valores().getFirst());
                        despues = "En la vista previa, " + fila.grupo() + " registra " + cifra + " en «"
                                + vista.columnas().getFirst() + "».";
                    } else {
                        despues = "El reporte no tiene cifras para los filtros seleccionados.";
                    }
                }
            }
            return ResponseEntity.ok(new Respuesta(despues, List.of(), List.of(), false,
                    respuesta.incompleta(), antes, vista, resultadoReporte.referencias()));
        } catch (AnthropicException fallo) {
            LOG.warn("chat_claude fallo={}", fallo.getClass().getSimpleName());
            return error(HttpStatus.BAD_GATEWAY, "El asistente no pudo responder. Intenta de nuevo.");
        }
    }

    private static ResponseEntity<Respuesta> orientar(String texto) {
        return ResponseEntity.ok(new Respuesta(texto, List.of(), List.of(), false, false, null, null, List.of()));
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
