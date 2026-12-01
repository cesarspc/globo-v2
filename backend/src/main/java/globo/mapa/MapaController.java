package globo.mapa;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Los países con los que se relaciona Bogotá, con sus coordenadas para dibujarlos en un mapa. */
@RestController
public class MapaController {

    record PaisEnMapa(String pais, long interacciones, long aliados, double latitud, double longitud) {}

    record Mapa(List<PaisEnMapa> paises, long interaccionesSinUbicar) {}

    private record FilaPais(String pais, long interacciones, long aliados) {}

    private final JdbcClient jdbc;
    private final PaisesDelMundo paisesDelMundo;

    MapaController(JdbcClient jdbc, PaisesDelMundo paisesDelMundo) {
        this.jdbc = jdbc;
        this.paisesDelMundo = paisesDelMundo;
    }

    @GetMapping("/api/mapa")
    Mapa mapa() {
        // Por cada país de los aliados: cuántas interacciones tienen al menos un aliado de ese país (cada una cuenta una
        // sola vez) y cuántos aliados distintos hay. SQL estándar, igual en PostgreSQL y en Oracle 19c.
        List<FilaPais> filas = jdbc.sql("SELECT a.nacionalidad AS pais, "
                        + "COUNT(DISTINCT ia.interaccion_id) AS interacciones, COUNT(DISTINCT a.id) AS aliados "
                        + "FROM aliado a JOIN interaccion_aliado ia ON ia.aliado_id = a.id "
                        + "GROUP BY a.nacionalidad")
                .query((rs, fila) -> new FilaPais(rs.getString("pais"), rs.getLong("interacciones"),
                        rs.getLong("aliados")))
                .list();

        List<PaisEnMapa> paises = new ArrayList<>();
        for (FilaPais fila : filas) {
            paisesDelMundo.coordenadasDe(fila.pais()).ifPresent(c -> paises.add(
                    new PaisEnMapa(fila.pais(), fila.interacciones(), fila.aliados(), c.latitud(), c.longitud())));
        }
        paises.sort(Comparator.comparingLong(PaisEnMapa::interacciones).reversed().thenComparing(PaisEnMapa::pais));

        return new Mapa(paises, interaccionesSinUbicar(paises));
    }

    /** Las interacciones que no tienen ningún aliado de un país que se pueda ubicar: no aparecen en el mapa. */
    private long interaccionesSinUbicar(List<PaisEnMapa> paises) {
        long total = jdbc.sql("SELECT COUNT(*) FROM interaccion").query(Long.class).single();
        if (paises.isEmpty()) {
            return total;
        }
        long ubicadas = jdbc.sql("SELECT COUNT(DISTINCT ia.interaccion_id) FROM interaccion_aliado ia "
                        + "JOIN aliado a ON a.id = ia.aliado_id WHERE a.nacionalidad IN (:paises)")
                .param("paises", paises.stream().map(PaisEnMapa::pais).toList())
                .query(Long.class)
                .single();
        return total - ubicadas;
    }
}
