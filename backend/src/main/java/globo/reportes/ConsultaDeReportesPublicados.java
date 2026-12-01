package globo.reportes;

import globo.busqueda.CondicionesSql;
import globo.busqueda.PatronDeBusqueda;
import globo.reportes.ServicioDeReportes.Fila;
import globo.reportes.ServicioDeReportes.Peticion;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class ConsultaDeReportesPublicados {
    public record Publicado(int id, String titulo, String categoria, String descripcion, LocalDate fecha, String enlace) {}
    public record Foto(int id, String titulo, String categoria, LocalDate fecha, String agrupacion, String medida,
                       List<String> columnas, List<Fila> filas, String grafica, String avisoGrafica) {}
    private record Metadatos(int id, String titulo, String categoria, String descripcion, LocalDate fecha,
                             Peticion peticion) {}
    private record Celda(int fila, int columna, String grupo, String encabezado, BigDecimal valor) {}

    private static final String CONSULTAR = "SELECT id, titulo, categoria, descripcion, fecha_publicacion,"
            + " agrupacion, cruce, medida, anio, estado, entidad, pais, grafica FROM reporte_publicado ";
    private final JdbcClient jdbc;

    ConsultaDeReportesPublicados(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Publicado> listar(String categoria) {
        CondicionesSql donde = new CondicionesSql().igual("categoria", "categoria", categoria);
        return consultar(CONSULTAR + donde.donde() + "ORDER BY fecha_publicacion DESC, id DESC",
                donde.parametros()).stream().map(ConsultaDeReportesPublicados::publicado).toList();
    }

    public List<Publicado> buscar(List<String> terminos) {
        var parametros = new LinkedHashMap<String, Object>();
        List<String> coincidencias = new ArrayList<>();
        for (String termino : terminos) {
            String clave = "termino" + parametros.size();
            parametros.put(clave, PatronDeBusqueda.contiene(termino));
            coincidencias.add("TRANSLATE(LOWER(titulo || ' ' || categoria), 'áéíóúüñ', 'aeiouun') LIKE :"
                    + clave + " ESCAPE '\\'");
        }
        String filtro = coincidencias.isEmpty() ? "" : "WHERE " + String.join(" OR ", coincidencias) + " ";
        String relevancia = coincidencias.isEmpty() ? "" : String.join(" + ", coincidencias.stream()
                .map(c -> "CASE WHEN " + c + " THEN 1 ELSE 0 END").toList()) + " DESC, ";
        return consultar(CONSULTAR + filtro + "ORDER BY " + relevancia
                + "fecha_publicacion DESC, id DESC FETCH FIRST 20 ROWS ONLY", parametros)
                .stream().map(ConsultaDeReportesPublicados::publicado).toList();
    }

    public Optional<Foto> obtener(int id, String grafica) {
        return consultar(CONSULTAR + "WHERE id=:id", Map.of("id", id)).stream().findFirst()
                .map(r -> foto(r, grafica));
    }

    private List<Metadatos> consultar(String sql, Map<String, ?> parametros) {
        return jdbc.sql(sql).params(parametros).query((rs, n) -> new Metadatos(
                rs.getInt("id"), rs.getString("titulo"), rs.getString("categoria"), rs.getString("descripcion"),
                rs.getObject("fecha_publicacion", LocalDate.class), new Peticion(rs.getString("agrupacion"),
                        rs.getString("cruce"), rs.getString("medida"), rs.getObject("anio", Integer.class),
                        rs.getString("estado"), rs.getString("entidad"), rs.getString("pais"),
                        rs.getString("grafica")))).list();
    }

    private Foto foto(Metadatos r, String grafica) {
        var columnas = new LinkedHashMap<Integer, String>();
        var grupos = new LinkedHashMap<Integer, String>();
        var valores = new LinkedHashMap<Integer, List<BigDecimal>>();
        jdbc.sql("SELECT posicion_fila, posicion_columna, grupo, columna, valor FROM reporte_publicado_cifra "
                        + "WHERE reporte_publicado_id=:id ORDER BY posicion_fila, posicion_columna")
                .param("id", r.id).query((rs, n) -> new Celda(rs.getInt(1), rs.getInt(2), rs.getString(3),
                        rs.getString(4), rs.getBigDecimal(5))).list().forEach(celda -> {
                    columnas.putIfAbsent(celda.columna, celda.encabezado);
                    grupos.putIfAbsent(celda.fila, celda.grupo);
                    valores.computeIfAbsent(celda.fila, k -> new ArrayList<>()).add(celda.valor);
                });
        String agrupacion = ServicioDeReportes.AGRUPACIONES.stream().filter(a -> a.clave().equals(r.peticion.agrupacion()))
                .map(ServicioDeReportes.Agrupacion::etiqueta).findFirst().orElse(r.peticion.agrupacion());
        String medida = ServicioDeReportes.MEDIDAS.stream().filter(m -> m.clave().equals(r.peticion.medida()))
                .map(ServicioDeReportes.Medida::etiqueta).findFirst().orElse(r.peticion.medida());
        List<Fila> filas = grupos.entrySet().stream().map(grupo -> new Fila(grupo.getValue(),
                List.copyOf(valores.get(grupo.getKey())))).toList();
        Peticion p = r.peticion;
        var visualizacion = ServicioDeReportes.visualizar(grafica == null ? p : new Peticion(p.agrupacion(),
                p.cruce(), p.medida(), p.anio(), p.estado(), p.entidad(), p.pais(), grafica), filas);
        return new Foto(r.id, r.titulo, r.categoria, r.fecha, agrupacion, medida, List.copyOf(columnas.values()),
                filas, visualizacion.tipo(), visualizacion.aviso());
    }

    private static Publicado publicado(Metadatos r) {
        return new Publicado(r.id, r.titulo, r.categoria, r.descripcion, r.fecha, ServicioDeReportes.enlace(r.peticion));
    }
}
