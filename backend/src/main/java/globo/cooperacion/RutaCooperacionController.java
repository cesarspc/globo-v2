package globo.cooperacion;

import globo.interno.PlanDeDesarrollo;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RutaCooperacionController {
    record Evidencia(String codigo, String nombre, LocalDate inicio, String entidad, String estado) {}
    record Puerta(String nombre, String pais, int antecedentes, List<Evidencia> evidencias) {}
    record Ruta(List<String> objetivos, String objetivo, List<Puerta> aliados) {}

    private final JdbcClient jdbc;

    RutaCooperacionController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/interno/ruta-cooperacion")
    ResponseEntity<Ruta> consultar(@RequestParam(defaultValue = "3") int ods) {
        var objetivos = PlanDeDesarrollo.ODS;
        if (ods < 1 || ods > objetivos.size()) return ResponseEntity.badRequest().build();
        String objetivo = objetivos.get(ods - 1);
        // La entidad principal da una puerta de entrada por antecedente. Evita multiplicar filas
        // cuando varias entidades participaron en un mismo proyecto.
        var filas = jdbc.sql("""
                WITH antecedentes AS (
                    SELECT DISTINCT a.id aliado_id, a.nombre aliado, a.nacionalidad pais, i.codigo,
                           i.nombre proyecto, i.fecha_inicio, i.estado, e.nombre entidad
                    FROM interaccion i
                    JOIN interaccion_aliado ia ON ia.interaccion_id = i.id
                    JOIN aliado a ON a.id = ia.aliado_id
                    JOIN interaccion_entidad ie ON ie.interaccion_id = i.id AND ie.orden = 1
                    JOIN entidad e ON e.id = ie.entidad_id
                    WHERE i.ods = :objetivo AND i.estado IN ('VIGENTE','TERMINADO')
                ), historial AS (
                    SELECT antecedentes.*, COUNT(*) OVER (PARTITION BY aliado_id) total,
                           MAX(fecha_inicio) OVER (PARTITION BY aliado_id) ultima,
                           ROW_NUMBER() OVER (PARTITION BY aliado_id ORDER BY fecha_inicio DESC, codigo DESC) muestra
                    FROM antecedentes
                ), priorizados AS (
                    SELECT historial.*, DENSE_RANK() OVER (ORDER BY total DESC, ultima DESC, aliado, aliado_id) puesto
                    FROM historial
                )
                SELECT aliado, pais, total, codigo, proyecto, fecha_inicio, entidad, estado
                FROM priorizados WHERE puesto <= 3 AND muestra <= 2 ORDER BY puesto, muestra
                """).param("objetivo", objetivo).query((rs, n) -> new Fila(
                    rs.getString("aliado"), rs.getString("pais"), rs.getInt("total"),
                    new Evidencia(rs.getString("codigo"), rs.getString("proyecto"),
                            rs.getDate("fecha_inicio").toLocalDate(), rs.getString("entidad"), rs.getString("estado"))))
                .list();
        var aliados = new LinkedHashMap<String, Puerta>();
        for (var fila : filas) {
            aliados.computeIfAbsent(fila.aliado(), nombre -> new Puerta(nombre, fila.pais(),
                    fila.total(), new ArrayList<>())).evidencias().add(fila.evidencia());
        }
        return ResponseEntity.ok(new Ruta(objetivos, objetivo, List.copyOf(aliados.values())));
    }

    private record Fila(String aliado, String pais, int total, Evidencia evidencia) {}
}
