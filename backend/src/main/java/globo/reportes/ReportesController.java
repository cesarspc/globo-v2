package globo.reportes;

import globo.busqueda.CondicionesSql;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reportes públicos: las interacciones agrupadas por una característica, con una medida y filtros que elige el
 * ciudadano. El mismo reporte se ve en pantalla y se descarga en CSV o JSON.
 */
@RestController
public class ReportesController {

    /** Por qué se puede agrupar. La expresión y la unión son constantes del código, nunca texto del usuario. */
    record Agrupacion(String clave, String etiqueta, String expresion, String union) {}

    record Medida(String clave, String etiqueta) {}

    record Opcion(String clave, String etiqueta) {}

    record Opciones(List<Opcion> agrupaciones, List<Opcion> medidas, List<Integer> anios, List<String> estados,
                    List<String> entidades, List<String> paises) {}

    record Fila(String grupo, BigDecimal valor) {}

    record Reporte(String agrupacion, String medida, List<Fila> filas) {}

    record Errores(List<String> errores) {}

    static final String SIN_DATO = "Sin dato";

    private static final String CON_ENTIDADES = "LEFT JOIN interaccion_entidad ie ON ie.interaccion_id = i.id "
            + "LEFT JOIN entidad e ON e.id = ie.entidad_id ";
    private static final String CON_ALIADOS = "LEFT JOIN interaccion_aliado ia ON ia.interaccion_id = i.id "
            + "LEFT JOIN aliado a ON a.id = ia.aliado_id ";

    static final List<Agrupacion> AGRUPACIONES = List.of(
            new Agrupacion("anio", "Año de inicio", "EXTRACT(YEAR FROM i.fecha_inicio)", ""),
            new Agrupacion("estado", "Estado", "i.estado", ""),
            new Agrupacion("tipoColaboracion", "Tipo de colaboración", "i.tipo_colaboracion", ""),
            new Agrupacion("tipoAccion", "Tipo de acción", "i.tipo_accion", ""),
            new Agrupacion("entidad", "Entidad", "e.nombre", CON_ENTIDADES),
            new Agrupacion("sector", "Sector", "e.sector", CON_ENTIDADES),
            new Agrupacion("pais", "País del aliado", "a.nacionalidad", CON_ALIADOS),
            new Agrupacion("ods", "ODS", "i.ods", ""));

    static final List<Medida> MEDIDAS = List.of(
            new Medida("interacciones", "Interacciones"),
            new Medida("valorTotal", "Valor total (COP)"));

    private static final Collator ORDEN_ESPANOL = Collator.getInstance(Locale.of("es"));

    private final JdbcClient jdbc;

    ReportesController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/api/reportes/opciones")
    Opciones opciones() {
        List<Integer> anios = jdbc.sql("SELECT DISTINCT EXTRACT(YEAR FROM fecha_inicio) FROM interaccion "
                        + "WHERE fecha_inicio IS NOT NULL")
                .query((rs, fila) -> rs.getInt(1)).list().stream().sorted().toList();
        return new Opciones(
                AGRUPACIONES.stream().map(a -> new Opcion(a.clave(), a.etiqueta())).toList(),
                MEDIDAS.stream().map(m -> new Opcion(m.clave(), m.etiqueta())).toList(),
                anios,
                distintos("SELECT DISTINCT estado FROM interaccion"),
                distintos("SELECT DISTINCT e.nombre FROM entidad e JOIN interaccion_entidad ie ON ie.entidad_id = e.id"),
                distintos("SELECT DISTINCT a.nacionalidad FROM aliado a JOIN interaccion_aliado ia ON ia.aliado_id = a.id"));
    }

    /**
     * El reporte. Sin "formato" se entrega para verlo en pantalla; con "csv" o "json" se entrega como archivo para
     * descargar, con las mismas filas.
     */
    @GetMapping("/api/reportes")
    ResponseEntity<?> reporte(@RequestParam(defaultValue = "anio") String agrupacion,
                              @RequestParam(defaultValue = "interacciones") String medida,
                              @RequestParam(required = false) Integer anio,
                              @RequestParam(required = false) String estado,
                              @RequestParam(required = false) String entidad,
                              @RequestParam(required = false) String pais,
                              @RequestParam(required = false) String formato) {
        Agrupacion porQue = AGRUPACIONES.stream().filter(a -> a.clave().equals(agrupacion)).findFirst().orElse(null);
        Medida cuanto = MEDIDAS.stream().filter(m -> m.clave().equals(medida)).findFirst().orElse(null);
        List<String> errores = new ArrayList<>();
        if (porQue == null) {
            errores.add("La agrupación «" + agrupacion + "» no existe.");
        }
        if (cuanto == null) {
            errores.add("La medida «" + medida + "» no existe.");
        }
        if (formato != null && !formato.equals("csv") && !formato.equals("json")) {
            errores.add("El formato «" + formato + "» no existe. Usa csv o json.");
        }
        if (!errores.isEmpty()) {
            return ResponseEntity.badRequest().body(new Errores(errores));
        }

        Reporte reporte = new Reporte(porQue.etiqueta(), cuanto.etiqueta(),
                filas(porQue, cuanto, anio, estado, entidad, pais));
        if (formato == null) {
            return ResponseEntity.ok(reporte);
        }
        String nombre = "reporte-" + cuanto.clave() + "-por-" + porQue.clave() + "." + formato;
        ResponseEntity.BodyBuilder descarga = ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(nombre).build().toString());
        if (formato.equals("json")) {
            return descarga.contentType(MediaType.APPLICATION_JSON).body(reporte);
        }
        return descarga.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv(reporte).getBytes(StandardCharsets.UTF_8));
    }

    private List<Fila> filas(Agrupacion agrupacion, Medida medida, Integer anio, String estado, String entidad,
                             String pais) {
        CondicionesSql donde = new CondicionesSql()
                .si("EXTRACT(YEAR FROM i.fecha_inicio) = :anio", "anio", anio)
                .igual("i.estado", "estado", estado)
                .si("EXISTS (SELECT 1 FROM interaccion_entidad fe JOIN entidad fen ON fen.id = fe.entidad_id "
                        + "WHERE fe.interaccion_id = i.id AND fen.nombre = :entidad)", "entidad", entidad)
                .si("EXISTS (SELECT 1 FROM interaccion_aliado fa JOIN aliado fal ON fal.id = fa.aliado_id "
                        + "WHERE fa.interaccion_id = i.id AND fal.nacionalidad = :pais)", "pais", pais);
        // Una interacción con varias entidades o aliados cuenta una vez en cada uno de sus grupos, y una sola vez
        // dentro del mismo grupo (por eso el DISTINCT). SQL estándar, igual en PostgreSQL y en Oracle 19c.
        String sql = "SELECT t.grupo AS grupo, COUNT(*) AS interacciones, SUM(t.valor_total) AS valor_total "
                + "FROM (SELECT DISTINCT " + agrupacion.expresion() + " AS grupo, i.id AS id, "
                + "i.valor_total AS valor_total FROM interaccion i " + agrupacion.union() + donde.donde() + ") t "
                + "GROUP BY t.grupo";
        List<Fila> filas = jdbc.sql(sql).params(donde.parametros())
                .query((rs, n) -> {
                    String grupo = rs.getString("grupo");
                    BigDecimal valor = medida.clave().equals("interacciones")
                            ? BigDecimal.valueOf(rs.getLong("interacciones"))
                            : pesos(rs.getBigDecimal("valor_total"));
                    return new Fila(grupo == null ? SIN_DATO : grupo, valor);
                })
                .list();
        // El orden se hace aquí para que no dependa del orden de letras de cada base de datos.
        Comparator<Fila> sinDatoAlFinal = Comparator.comparing(f -> f.grupo().equals(SIN_DATO));
        Comparator<Fila> orden = agrupacion.clave().equals("anio")
                ? sinDatoAlFinal.thenComparing(f -> Integer.parseInt(f.grupo()))
                : sinDatoAlFinal.thenComparing(Fila::valor, Comparator.reverseOrder())
                        .thenComparing(Fila::grupo, ORDEN_ESPANOL);
        return filas.stream().sorted(orden).toList();
    }

    /** El valor total en pesos enteros; sin valores registrados, cero. */
    private static BigDecimal pesos(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor.setScale(0, RoundingMode.HALF_UP);
    }

    /**
     * CSV para hojas de cálculo en español: UTF-8 con BOM (para que se vean las tildes y la ñ), punto y coma como
     * separador y números sin decimales ni separador de miles, para que se lean igual con cualquier configuración.
     */
    static String csv(Reporte reporte) {
        StringBuilder csv = new StringBuilder("﻿");
        csv.append(celda(reporte.agrupacion())).append(';').append(celda(reporte.medida())).append("\r\n");
        for (Fila fila : reporte.filas()) {
            csv.append(celda(fila.grupo())).append(';').append(fila.valor().toPlainString()).append("\r\n");
        }
        return csv.toString();
    }

    private static String celda(String texto) {
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n") || texto.contains("\r")) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }

    private List<String> distintos(String sql) {
        return jdbc.sql(sql).query(String.class).list().stream().sorted(ORDEN_ESPANOL).toList();
    }
}
