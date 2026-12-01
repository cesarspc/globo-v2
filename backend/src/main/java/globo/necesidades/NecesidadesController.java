package globo.necesidades;

import java.sql.Types;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NecesidadesController {

    record Necesidad(int id, String titulo, String descripcion, String contacto) {}
    record Publicacion(String titulo, String descripcion, String contacto) {}
    record ErrorPublicacion(String mensaje) {}

    private final JdbcClient jdbc;

    NecesidadesController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/necesidades")
    List<Necesidad> listar() {
        return jdbc.sql("SELECT id, titulo, descripcion, contacto FROM necesidad_distrital ORDER BY id DESC")
                .query(Necesidad.class).list();
    }

    @PostMapping("/api/interno/necesidades")
    ResponseEntity<ErrorPublicacion> publicar(@RequestBody Publicacion publicacion) {
        String titulo = limpiar(publicacion.titulo());
        String descripcion = limpiar(publicacion.descripcion());
        String contacto = limpiar(publicacion.contacto());
        if (titulo.isEmpty()) {
            return error("El título es obligatorio.");
        }
        if (descripcion.isEmpty()) {
            return error("La descripción es obligatoria.");
        }
        if (titulo.length() > 250 || descripcion.length() > 2000 || contacto.length() > 250) {
            return error("El título y el contacto admiten hasta 250 caracteres y la descripción hasta 2000.");
        }
        jdbc.sql("INSERT INTO necesidad_distrital (titulo, descripcion, contacto) VALUES (:titulo, :descripcion, :contacto)")
                .param("titulo", titulo)
                .param("descripcion", descripcion)
                .param("contacto", contacto.isEmpty() ? null : contacto, Types.VARCHAR)
                .update();
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    private static String limpiar(String valor) {
        return valor == null ? "" : valor.strip();
    }

    private static ResponseEntity<ErrorPublicacion> error(String mensaje) {
        return ResponseEntity.badRequest().body(new ErrorPublicacion(mensaje));
    }
}
