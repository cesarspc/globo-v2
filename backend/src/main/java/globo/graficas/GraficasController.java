package globo.graficas;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Las interacciones contadas por año de inicio, por estado y por tipo de colaboración, para las gráficas del resumen. */
@RestController
public class GraficasController {

    record PorAnio(int anio, long interacciones) {}

    record PorEstado(String estado, long interacciones) {}

    record PorTipoColaboracion(String tipoColaboracion, long interacciones) {}

    record Graficas(List<PorAnio> porAnio, List<PorEstado> porEstado, List<PorTipoColaboracion> porTipoColaboracion) {}

    private final JdbcClient jdbc;

    GraficasController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/graficas")
    Graficas graficas() {
        // SQL estándar: la expresión se repite en GROUP BY y ORDER BY porque Oracle no admite el alias ahí.
        List<PorAnio> porAnio = jdbc.sql("SELECT EXTRACT(YEAR FROM fecha_inicio) AS anio, COUNT(*) AS interacciones "
                        + "FROM interaccion WHERE fecha_inicio IS NOT NULL "
                        + "GROUP BY EXTRACT(YEAR FROM fecha_inicio) ORDER BY EXTRACT(YEAR FROM fecha_inicio)")
                .query((rs, fila) -> new PorAnio(rs.getInt("anio"), rs.getLong("interacciones")))
                .list();
        List<PorEstado> porEstado = jdbc.sql("SELECT estado, COUNT(*) AS interacciones FROM interaccion "
                        + "GROUP BY estado ORDER BY COUNT(*) DESC, estado")
                .query((rs, fila) -> new PorEstado(rs.getString("estado"), rs.getLong("interacciones")))
                .list();
        List<PorTipoColaboracion> porTipo = jdbc.sql("SELECT tipo_colaboracion, COUNT(*) AS interacciones "
                        + "FROM interaccion GROUP BY tipo_colaboracion ORDER BY COUNT(*) DESC, tipo_colaboracion")
                .query((rs, fila) -> new PorTipoColaboracion(rs.getString("tipo_colaboracion"),
                        rs.getLong("interacciones")))
                .list();
        return new Graficas(porAnio, porEstado, porTipo);
    }
}
