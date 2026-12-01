package globo.indicadores;

import java.math.BigDecimal;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Indicadores públicos de la acción internacional de Bogotá. */
@RestController
public class IndicadoresController {

    record Indicadores(long totalInteracciones, long interaccionesVigentes, long aliados, long entidades,
                       BigDecimal recursosMovilizados) {}

    private record Totales(long total, long vigentes, BigDecimal recursos) {}

    private static final String VIGENTE = "VIGENTE";

    private final JdbcClient jdbc;

    IndicadoresController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/indicadores")
    Indicadores indicadores() {
        // Conteos y sumas sobre la tabla, sin consultas sin tabla (SELECT sin FROM), que no son iguales en Oracle.
        Totales totales = jdbc.sql("SELECT COUNT(*) AS total, "
                        + "COALESCE(SUM(CASE WHEN estado = :vigente THEN 1 ELSE 0 END), 0) AS vigentes, "
                        + "COALESCE(SUM(valor_total), 0) AS recursos FROM interaccion")
                .param("vigente", VIGENTE)
                .query((rs, fila) -> new Totales(rs.getLong("total"), rs.getLong("vigentes"),
                        rs.getBigDecimal("recursos")))
                .single();
        return new Indicadores(totales.total(), totales.vigentes(), contar("aliado"), contar("entidad"),
                totales.recursos());
    }

    // Los nombres de tabla son constantes del código, nunca texto del usuario.
    private long contar(String tabla) {
        return jdbc.sql("SELECT COUNT(*) FROM " + tabla).query(Long.class).single();
    }
}
