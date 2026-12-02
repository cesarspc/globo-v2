package globo.resumen;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** La edición más reciente del resumen diario de cooperación internacional (área interna, con token). */
@RestController
public class ResumenDiarioController {

    record Novedad(String tipo, String titulo, LocalDate fecha, String fuenteNombre, String fuenteUrl,
                   String relevancia, String contacto, LocalDate plazo, String respondeA) {}

    record Edicion(LocalDate fecha, boolean ejemplo, List<Novedad> novedades) {}

    /** La edición es nula cuando todavía no hay ninguna guardada. Pendiente: el último intento de armar la edición falló. */
    record Resumen(Edicion edicion, boolean actualizacionPendiente) {}

    private record FilaEdicion(int id, LocalDate fecha, boolean ejemplo) {}

    private final JdbcClient jdbc;

    ResumenDiarioController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/interno/resumen-diario")
    Resumen resumenDiario() {
        // FETCH FIRST es SQL estándar y sirve igual en PostgreSQL y en Oracle 19c.
        return jdbc.sql("SELECT id, fecha, ejemplo FROM edicion_resumen ORDER BY fecha DESC FETCH FIRST 1 ROWS ONLY")
                .query((rs, fila) -> new FilaEdicion(rs.getInt("id"), rs.getDate("fecha").toLocalDate(),
                        rs.getInt("ejemplo") == 1))
                .optional()
                .map(edicion -> new Resumen(new Edicion(edicion.fecha(), edicion.ejemplo(), novedades(edicion.id())),
                        pendiente()))
                .orElse(new Resumen(null, pendiente()));
    }

    private boolean pendiente() {
        return jdbc.sql("SELECT exito FROM intento_resumen ORDER BY id DESC FETCH FIRST 1 ROWS ONLY")
                .query(Integer.class).optional().map(exito -> exito == 0).orElse(false);
    }

    private List<Novedad> novedades(int edicionId) {
        return jdbc.sql("SELECT tipo, titulo, fecha, fuente_nombre, fuente_url, relevancia, contacto, plazo, responde_a "
                        + "FROM novedad_resumen WHERE edicion_id = :edicion ORDER BY orden")
                .param("edicion", edicionId)
                .query((rs, fila) -> new Novedad(rs.getString("tipo"), rs.getString("titulo"),
                        rs.getDate("fecha").toLocalDate(), rs.getString("fuente_nombre"), rs.getString("fuente_url"),
                        rs.getString("relevancia"), rs.getString("contacto"),
                        rs.getDate("plazo") == null ? null : rs.getDate("plazo").toLocalDate(),
                        rs.getString("responde_a")))
                .list();
    }
}
