package globo.temas;

import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Los temas de interés de la ciudad: los programas del plan de desarrollo con más interacciones. */
@RestController
public class TemasController {

    record Tema(String programa, long interacciones, long aliados) {}

    record Temas(List<Tema> temas) {}

    private final JdbcClient jdbc;

    TemasController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/temas")
    Temas temas() {
        // SQL estándar. Los aliados se cuentan distintos: una interacción con varios aliados no repite filas.
        List<Tema> temas = jdbc.sql("SELECT i.programa AS programa, COUNT(DISTINCT i.id) AS interacciones, "
                        + "COUNT(DISTINCT ia.aliado_id) AS aliados "
                        + "FROM interaccion i LEFT JOIN interaccion_aliado ia ON ia.interaccion_id = i.id "
                        + "WHERE i.programa IS NOT NULL AND i.programa <> 'No Aplica' "
                        + "GROUP BY i.programa")
                .query((rs, fila) -> new Tema(rs.getString("programa"), rs.getLong("interacciones"),
                        rs.getLong("aliados")))
                .list();
        // El orden se hace aquí para que el desempate por nombre no dependa del orden de letras de cada base de datos.
        return new Temas(temas.stream()
                .sorted(Comparator.comparingLong(Tema::interacciones).reversed().thenComparing(Tema::programa))
                .toList());
    }
}
