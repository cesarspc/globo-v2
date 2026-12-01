package globo.aliados;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AliadosController {

    record AliadoConInteracciones(String nombre, String pais, String naturaleza, int interacciones) {}

    private final JdbcClient jdbc;

    AliadosController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/aliados")
    List<AliadoConInteracciones> listar(@RequestParam(required = false) String pais,
                                        @RequestParam(required = false) String naturaleza,
                                        @RequestParam(required = false) String texto) {
        List<String> condiciones = new ArrayList<>();
        Map<String, Object> parametros = new HashMap<>();
        if (pais != null) {
            condiciones.add("a.nacionalidad = :pais");
            parametros.put("pais", pais);
        }
        if (naturaleza != null) {
            condiciones.add("a.naturaleza = :naturaleza");
            parametros.put("naturaleza", naturaleza);
        }
        if (texto != null) {
            // "%" y "_" son comodines de LIKE: se escapan para buscarlos como texto normal.
            condiciones.add("LOWER(a.nombre) LIKE :texto ESCAPE '\\'");
            parametros.put("texto",
                    "%" + texto.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        String donde = condiciones.isEmpty() ? "" : "WHERE " + String.join(" AND ", condiciones) + " ";
        return jdbc.sql("SELECT a.nombre, a.nacionalidad AS pais, a.naturaleza, "
                        + "COUNT(ia.interaccion_id) AS interacciones "
                        + "FROM aliado a LEFT JOIN interaccion_aliado ia ON ia.aliado_id = a.id "
                        + donde
                        + "GROUP BY a.id, a.nombre, a.nacionalidad, a.naturaleza "
                        + "ORDER BY a.nombre")
                .params(parametros)
                .query((rs, fila) -> new AliadoConInteracciones(rs.getString("nombre"), rs.getString("pais"),
                        rs.getString("naturaleza"), rs.getInt("interacciones")))
                .list();
    }
}
