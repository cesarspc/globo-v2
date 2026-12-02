package globo.chat;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** El historial del chat del servidor autenticado. Solo ve y borra el suyo. Borrar usa POST por el WAF. */
@RestController
class HistorialController {

    private final HistorialDelChat historial;

    HistorialController(HistorialDelChat historial) {
        this.historial = historial;
    }

    @GetMapping("/api/interno/chat/historial")
    List<HistorialDelChat.Turno> leer(@AuthenticationPrincipal Jwt token) {
        return historial.leer(token.getSubject());
    }

    @PostMapping("/api/interno/chat/historial/borrar")
    ResponseEntity<Void> borrar(@AuthenticationPrincipal Jwt token) {
        historial.borrar(token.getSubject());
        return ResponseEntity.noContent().build();
    }
}
