package globo.reportes;

import globo.busqueda.CondicionesSql;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Collator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Arma los reportes de interacciones: las agrupa por una característica, opcionalmente las cruza con otra, y calcula
 * una medida. Es el único lugar donde se definen las opciones y se hace la consulta; lo usan la página de Reportes
 * (por HTTP) y el chatbot (como herramienta de la Messages API), así que los dos dan siempre las mismas cifras.
 */
@Service
public class ServicioDeReportes {

    /** Por qué se puede agrupar. La expresión y la unión son constantes del código, nunca texto del usuario. */
    record Agrupacion(String clave, String etiqueta, String descripcion, String expresion, String union,
                      boolean cronologica) {}

    record Medida(String clave, String etiqueta, String descripcion) {}

    /** Un periodo de gobierno distrital. Una interacción pertenece a la administración en la que empezó. */
    record Administracion(String periodo, int desde, int hasta) {}

    public record Opcion(String clave, String etiqueta) {}

    public record Opciones(List<Opcion> agrupaciones, List<Opcion> medidas, List<Integer> anios,
                           List<String> estados, List<String> entidades, List<String> paises, List<Opcion> graficas) {}

    /** Lo que pide quien arma el reporte. Solo agrupación y medida son obligatorias. */
    public record Peticion(String agrupacion, String cruce, String medida, Integer anio, String estado,
                           String entidad, String pais, String grafica) {}

    /** Una fila del reporte: el grupo y un valor por cada columna. */
    public record Fila(String grupo, List<BigDecimal> valores) {}

    /**
     * El reporte armado. Sin cruce hay una sola columna, con el nombre de la medida; con cruce, una columna por cada
     * valor de la segunda característica. El enlace abre el mismo reporte en la página de Reportes.
     */
    public record Reporte(String agrupacion, String cruce, String medida, List<String> columnas, List<Fila> filas,
                          String enlace, String grafica, List<String> graficasDisponibles, String avisoGrafica) {}

    record Visualizacion(String tipo, List<String> disponibles, String aviso) {}

    /** La petición no se puede armar; trae los motivos en español. */
    public static class ReporteInvalido extends RuntimeException {
        private final List<String> errores;

        ReporteInvalido(List<String> errores) {
            super(String.join(" ", errores));
            this.errores = errores;
        }

        public List<String> errores() {
            return errores;
        }
    }

    static final String SIN_DATO = "Sin dato";
    static final List<Opcion> GRAFICAS = List.of(new Opcion("auto", "Automática"), new Opcion("barras", "Barras verticales"),
            new Opcion("barras-horizontales", "Barras horizontales"), new Opcion("lineas", "Líneas"),
            new Opcion("rosca", "Rosca"));
    public static final int MAX_CATEGORIAS_ROSCA = 8;

    static final List<Administracion> ADMINISTRACIONES = List.of(
            new Administracion("2016-2019", 2016, 2019),
            new Administracion("2020-2023", 2020, 2023),
            new Administracion("2024-2027", 2024, 2027));

    private static final String CON_ENTIDADES = "LEFT JOIN interaccion_entidad ie ON ie.interaccion_id = i.id "
            + "LEFT JOIN entidad e ON e.id = ie.entidad_id ";
    private static final String CON_ALIADOS = "LEFT JOIN interaccion_aliado ia ON ia.interaccion_id = i.id "
            + "LEFT JOIN aliado a ON a.id = ia.aliado_id ";

    static final List<Agrupacion> AGRUPACIONES = List.of(
            new Agrupacion("anio", "Año de inicio", "Año en que empezó la interacción.",
                    "EXTRACT(YEAR FROM i.fecha_inicio)", "", true),
            new Agrupacion("administracion", "Administración",
                    "Periodo de gobierno distrital en el que empezó la interacción ("
                            + String.join(", ", ADMINISTRACIONES.stream().map(Administracion::periodo).toList())
                            + "). Sirve para comparar administraciones.",
                    expresionDeAdministracion(), "", true),
            new Agrupacion("estado", "Estado", "Estado de la interacción, por ejemplo VIGENTE o TERMINADO.",
                    "i.estado", "", false),
            new Agrupacion("tipoColaboracion", "Tipo de colaboración",
                    "Tipo de colaboración, por ejemplo ALIANZAS o ASISTENCIA TECNICA.", "i.tipo_colaboracion", "",
                    false),
            new Agrupacion("tipoAccion", "Tipo de acción", "Tipo de acción internacional.", "i.tipo_accion", "",
                    false),
            new Agrupacion("entidad", "Entidad",
                    "Entidad distrital que participa. Una interacción con varias entidades cuenta en cada una.",
                    "e.nombre", CON_ENTIDADES, false),
            new Agrupacion("sector", "Sector", "Sector administrativo de la entidad distrital que participa.",
                    "e.sector", CON_ENTIDADES, false),
            new Agrupacion("pais", "País del aliado",
                    "País u organismo de los aliados internacionales. Una interacción con aliados de varios países "
                            + "cuenta en cada uno.",
                    "a.nacionalidad", CON_ALIADOS, false),
            new Agrupacion("ods", "ODS", "Objetivo de Desarrollo Sostenible al que se alinea la interacción.",
                    "i.ods", "", false));

    static final List<Medida> MEDIDAS = List.of(
            new Medida("interacciones", "Interacciones", "Número de interacciones."),
            new Medida("valorTotal", "Valor total (COP)",
                    "Suma del valor total movilizado, en pesos colombianos enteros (aporte del aliado más contrapartida)."));

    private static final Collator ORDEN_ESPANOL = Collator.getInstance(Locale.of("es"));

    private final JdbcClient jdbc;

    ServicioDeReportes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** CASE estándar con los periodos de gobierno; lo que quede por fuera queda sin dato. */
    private static String expresionDeAdministracion() {
        StringBuilder sql = new StringBuilder("CASE");
        for (Administracion a : ADMINISTRACIONES) {
            sql.append(" WHEN i.fecha_inicio >= DATE '").append(a.desde()).append("-01-01' AND i.fecha_inicio < DATE '")
                    .append(a.hasta() + 1).append("-01-01' THEN '").append(a.periodo()).append("'");
        }
        return sql.append(" END").toString();
    }

    public Opciones opciones() {
        List<Integer> anios = jdbc.sql("SELECT DISTINCT EXTRACT(YEAR FROM fecha_inicio) FROM interaccion "
                        + "WHERE fecha_inicio IS NOT NULL")
                .query((rs, fila) -> rs.getInt(1)).list().stream().sorted().toList();
        return new Opciones(
                AGRUPACIONES.stream().map(a -> new Opcion(a.clave(), a.etiqueta())).toList(),
                MEDIDAS.stream().map(m -> new Opcion(m.clave(), m.etiqueta())).toList(),
                anios,
                distintos("SELECT DISTINCT estado FROM interaccion"),
                distintos("SELECT DISTINCT e.nombre FROM entidad e JOIN interaccion_entidad ie ON ie.entidad_id = e.id"),
                distintos("SELECT DISTINCT a.nacionalidad FROM aliado a JOIN interaccion_aliado ia ON ia.aliado_id = a.id"),
                GRAFICAS);
    }

    public Reporte armar(Peticion peticion) {
        return armarHasta(peticion, null);
    }

    Reporte armarHasta(Peticion peticion, LocalDate fechaCorte) {
        String claveCruce = peticion.cruce() == null || peticion.cruce().isBlank() ? null : peticion.cruce();
        Agrupacion agrupacion = buscar(AGRUPACIONES, Agrupacion::clave, peticion.agrupacion());
        Agrupacion cruce = buscar(AGRUPACIONES, Agrupacion::clave, claveCruce);
        Medida medida = buscar(MEDIDAS, Medida::clave, peticion.medida());
        List<String> errores = new ArrayList<>();
        if (agrupacion == null) {
            errores.add("La agrupación «" + peticion.agrupacion() + "» no existe.");
        }
        if (claveCruce != null && cruce == null) {
            errores.add("La característica para cruzar «" + claveCruce + "» no existe.");
        }
        if (agrupacion != null && agrupacion == cruce) {
            errores.add("Para cruzar hay que elegir una característica distinta de la agrupación.");
        }
        if (medida == null) {
            errores.add("La medida «" + peticion.medida() + "» no existe.");
        }
        if (peticion.grafica() != null && !peticion.grafica().isBlank()
                && buscar(GRAFICAS, Opcion::clave, peticion.grafica()) == null) {
            errores.add("El tipo de gráfica «" + peticion.grafica() + "» no existe.");
        }
        if (!errores.isEmpty()) {
            throw new ReporteInvalido(errores);
        }

        List<Celda> celdas = consultar(agrupacion, cruce, medida, peticion, fechaCorte);
        Map<String, Map<String, BigDecimal>> tabla = new LinkedHashMap<>();
        Set<String> columnas = new LinkedHashSet<>();
        for (Celda celda : celdas) {
            String columna = cruce == null ? medida.etiqueta() : celda.columna();
            tabla.computeIfAbsent(celda.grupo(), g -> new HashMap<>()).put(columna, celda.valor());
            columnas.add(columna);
        }

        // El orden se hace aquí para que no dependa del orden de letras de cada base de datos.
        Map<String, BigDecimal> totalPorColumna = new HashMap<>();
        tabla.values().forEach(fila -> fila.forEach((c, v) -> totalPorColumna.merge(c, v, BigDecimal::add)));
        List<String> columnasOrdenadas = columnas.stream()
                .sorted(orden(cruce != null && cruce.cronologica(), totalPorColumna::get)).toList();
        List<Fila> filas = tabla.entrySet().stream()
                .map(e -> new Fila(e.getKey(), columnasOrdenadas.stream()
                        .map(c -> e.getValue().getOrDefault(c, BigDecimal.ZERO)).toList()))
                .sorted(Comparator.comparing(Fila::grupo, orden(agrupacion.cronologica(),
                        g -> total(tabla.get(g)))))
                .toList();

        Visualizacion visualizacion = visualizar(peticion, filas);
        return new Reporte(agrupacion.etiqueta(), cruce == null ? null : cruce.etiqueta(), medida.etiqueta(),
                columnasOrdenadas, filas, enlace(peticion), visualizacion.tipo(), visualizacion.disponibles(),
                visualizacion.aviso());
    }

    static Visualizacion visualizar(Peticion peticion, List<Fila> filas) {
        Agrupacion agrupacion = buscar(AGRUPACIONES, Agrupacion::clave, peticion.agrupacion());
        boolean cronologica = agrupacion != null && agrupacion.cronologica();
        String automatica = cronologica ? "barras" : "barras-horizontales";
        var disponibles = new ArrayList<>(List.of("auto", "barras", "barras-horizontales"));
        if (cronologica && filas.stream().anyMatch(fila -> !SIN_DATO.equals(fila.grupo()))) disponibles.add("lineas");
        boolean sinCruce = peticion.cruce() == null || peticion.cruce().isBlank();
        if (sinCruce && agrupacion != null && agrupacion.union().isEmpty() && filas.size() <= MAX_CATEGORIAS_ROSCA
                && filas.stream().anyMatch(fila -> fila.valores().getFirst().signum() > 0)
                && filas.stream().noneMatch(fila -> fila.valores().getFirst().signum() < 0)) {
            disponibles.add("rosca");
        }
        String pedida = peticion.grafica();
        if (pedida == null || pedida.isBlank() || pedida.equals("auto")) {
            return new Visualizacion(automatica, disponibles, null);
        }
        if (disponibles.contains(pedida)) return new Visualizacion(pedida, disponibles, null);
        String aviso = pedida.equals("lineas") ? "Para usar líneas, el reporte necesita datos agrupados por año o administración."
                : "La rosca requiere hasta ocho categorías que no se superpongan, sin cruce y con valores no negativos que sumen más de cero.";
        return new Visualizacion(automatica, disponibles, aviso + " Se muestran barras para esta selección.");
    }

    private record Celda(String grupo, String columna, BigDecimal valor) {}

    private List<Celda> consultar(Agrupacion agrupacion, Agrupacion cruce, Medida medida, Peticion p,
                                  LocalDate fechaCorte) {
        CondicionesSql donde = new CondicionesSql()
                .si("i.fecha_registro <= :fechaCorte", "fechaCorte", fechaCorte)
                .si("EXTRACT(YEAR FROM i.fecha_inicio) = :anio", "anio", p.anio())
                .igual("i.estado", "estado", p.estado())
                .si("EXISTS (SELECT 1 FROM interaccion_entidad fe JOIN entidad fen ON fen.id = fe.entidad_id "
                        + "WHERE fe.interaccion_id = i.id AND fen.nombre = :entidad)", "entidad", p.entidad())
                .si("EXISTS (SELECT 1 FROM interaccion_aliado fa JOIN aliado fal ON fal.id = fa.aliado_id "
                        + "WHERE fa.interaccion_id = i.id AND fal.nacionalidad = :pais)", "pais", p.pais());
        Set<String> uniones = new LinkedHashSet<>(List.of(agrupacion.union()));
        if (cruce != null) {
            uniones.add(cruce.union());
        }
        // Una interacción con varias entidades o aliados cuenta una vez en cada uno de sus grupos, y una sola vez
        // dentro de la misma combinación (por eso el DISTINCT). SQL estándar, igual en PostgreSQL y en Oracle 19c.
        String columna = cruce == null ? "" : cruce.expresion() + " AS columna, ";
        String porColumna = cruce == null ? "" : ", t.columna";
        String sql = "SELECT t.grupo AS grupo" + (cruce == null ? "" : ", t.columna AS columna")
                + ", COUNT(*) AS interacciones, SUM(t.valor_total) AS valor_total "
                + "FROM (SELECT DISTINCT " + agrupacion.expresion() + " AS grupo, " + columna
                + "i.id AS id, i.valor_total AS valor_total FROM interaccion i " + String.join("", uniones)
                + donde.donde() + ") t GROUP BY t.grupo" + porColumna;
        return jdbc.sql(sql).params(donde.parametros())
                .query((rs, n) -> new Celda(
                        conDato(rs.getString("grupo")),
                        cruce == null ? null : conDato(rs.getString("columna")),
                        medida.clave().equals("interacciones")
                                ? BigDecimal.valueOf(rs.getLong("interacciones"))
                                : pesos(rs.getBigDecimal("valor_total"))))
                .list();
    }

    /**
     * Lo cronológico (años, administraciones) va en su orden; lo demás, de mayor a menor total y, en empate, por
     * nombre. "Sin dato" siempre al final.
     */
    private static Comparator<String> orden(boolean cronologica, Function<String, BigDecimal> total) {
        Comparator<String> sinDatoAlFinal = Comparator.comparing(SIN_DATO::equals);
        if (cronologica) {
            return sinDatoAlFinal.thenComparing(Comparator.naturalOrder());
        }
        return sinDatoAlFinal.thenComparing(total, Comparator.reverseOrder()).thenComparing(ORDEN_ESPANOL::compare);
    }

    private static BigDecimal total(Map<String, BigDecimal> fila) {
        return fila.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** El enlace relativo a la página de Reportes con las mismas opciones. */
    static String enlace(Peticion p) {
        UriComponentsBuilder enlace = UriComponentsBuilder.fromPath("/reportes")
                .queryParam("agrupacion", p.agrupacion());
        if (p.cruce() != null && !p.cruce().isBlank()) enlace.queryParam("cruce", p.cruce());
        enlace.queryParam("medida", p.medida());
        if (p.anio() != null) enlace.queryParam("anio", p.anio());
        if (p.estado() != null) enlace.queryParam("estado", p.estado());
        if (p.entidad() != null) enlace.queryParam("entidad", p.entidad());
        if (p.pais() != null) enlace.queryParam("pais", p.pais());
        if (p.grafica() != null && !p.grafica().isBlank()) enlace.queryParam("grafica", p.grafica());
        return enlace.encode().build().toUriString();
    }

    private static String conDato(String valor) {
        return valor == null ? SIN_DATO : valor;
    }

    /** El valor total en pesos enteros; sin valores registrados, cero. */
    private static BigDecimal pesos(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor.setScale(0, RoundingMode.HALF_UP);
    }

    private static <T> T buscar(List<T> lista, Function<T, String> clave, String valor) {
        return lista.stream().filter(o -> clave.apply(o).equals(valor)).findFirst().orElse(null);
    }

    private List<String> distintos(String sql) {
        return jdbc.sql(sql).query(String.class).list().stream().sorted(ORDEN_ESPANOL).toList();
    }
}
