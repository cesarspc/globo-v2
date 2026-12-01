package globo.entidades;

import globo.busqueda.CondicionesSql;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EntidadesController {

    record EntidadConInteracciones(String nombre, String sector, int interacciones) {}

    private final JdbcClient jdbc;

    EntidadesController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/entidades")
    List<EntidadConInteracciones> listar(@RequestParam(required = false) String sector,
                                         @RequestParam(required = false) String texto) {
        CondicionesSql condiciones = new CondicionesSql()
                .igual("e.sector", "sector", sector)
                .contiene("e.nombre", "texto", texto);
        return jdbc.sql("SELECT e.nombre, e.sector, COUNT(ie.interaccion_id) AS interacciones "
                        + "FROM entidad e LEFT JOIN interaccion_entidad ie ON ie.entidad_id = e.id "
                        + condiciones.donde()
                        + "GROUP BY e.id, e.nombre, e.sector "
                        + "ORDER BY e.nombre")
                .params(condiciones.parametros())
                .query((rs, fila) -> new EntidadConInteracciones(rs.getString("nombre"), rs.getString("sector"),
                        rs.getInt("interacciones")))
                .list();
    }
}
