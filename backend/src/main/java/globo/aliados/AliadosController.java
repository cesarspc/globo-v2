package globo.aliados;

import globo.busqueda.CondicionesSql;
import java.util.List;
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
        CondicionesSql condiciones = new CondicionesSql()
                .igual("a.nacionalidad", "pais", pais)
                .igual("a.naturaleza", "naturaleza", naturaleza)
                .contiene("a.nombre", "texto", texto);
        return jdbc.sql("SELECT a.nombre, a.nacionalidad AS pais, a.naturaleza, "
                        + "COUNT(ia.interaccion_id) AS interacciones "
                        + "FROM aliado a LEFT JOIN interaccion_aliado ia ON ia.aliado_id = a.id "
                        + condiciones.donde()
                        + "GROUP BY a.id, a.nombre, a.nacionalidad, a.naturaleza "
                        + "ORDER BY a.nombre")
                .params(condiciones.parametros())
                .query((rs, fila) -> new AliadoConInteracciones(rs.getString("nombre"), rs.getString("pais"),
                        rs.getString("naturaleza"), rs.getInt("interacciones")))
                .list();
    }
}
