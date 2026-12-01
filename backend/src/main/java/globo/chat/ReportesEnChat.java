package globo.chat;

import globo.reportes.ConsultaDeReportesPublicados;
import globo.reportes.ConsultaDeReportesPublicados.Publicado;
import globo.reportes.HerramientaDeReportes;
import globo.reportes.ServicioDeReportes;
import globo.reportes.ServicioDeReportes.Fila;
import globo.reportes.ServicioDeReportes.Reporte;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
class ReportesEnChat {
    record Vista(String titulo, String origen, String categoria, LocalDate fecha, String agrupacion, String medida,
                 List<String> columnas, List<Fila> filas, int totalFilas, int totalColumnas, String enlace,
                 String grafica, String avisoGrafica) {}
    record Resultado(Vista reporte, String evidencia, List<Referencia> referencias) {}
    record Referencia(String titulo, String enlace) {}
    private record Dimension(String clave, Pattern patron) {
        Dimension(String clave, String patron) {
            this(clave, Pattern.compile("\\b(?:" + patron + ")\\b"));
        }

        int posicion(String texto) {
            var matcher = patron.matcher(texto);
            return matcher.find() ? matcher.start() : -1;
        }
    }
    private record Coincidencia(Publicado reporte, int puntaje) {}

    private static final int FILAS = 5;
    private static final int COLUMNAS = 3;
    private static final Pattern REPORTE = Pattern.compile("\\b(reportes?|informe[s]?|tablas?|grafic[oa]s?|desglos\\w*)\\b");
    private static final Pattern PUBLICADO = Pattern.compile("\\b(publicad[oa]s?|guardad[oa]s?|catalogo)\\b");
    private static final Pattern NUEVO = Pattern.compile("\\b(genera\\w*|arma\\w*|crea\\w*|nuevo|construye)\\b");
    private static final Pattern ANIO = Pattern.compile("\\b20\\d{2}\\b");
    private static final Pattern ALCANCE = Pattern.compile("\\b(por|segun|cruza\\w*|agrupa\\w*|desglos\\w*)\\b");
    private static final List<Dimension> TIPOS_GRAFICA = List.of(
            new Dimension("lineas", "lineas?|evolucion"),
            new Dimension("rosca", "rosca|dona|donut|pastel|torta|grafica circular"),
            new Dimension("barras-horizontales", "barras? horizontales?"),
            new Dimension("barras", "barras?(?! horizontales?\\b)(?: verticales?)?"));
    private static final List<Dimension> DIMENSIONES = List.of(
            new Dimension("administracion", "administracion(?:es)?|periodos? de gobierno|alcaldias"),
            new Dimension("anio", "anios?|anual(?:es)?"),
            new Dimension("estado", "estados?"),
            new Dimension("tipoColaboracion", "tipos? de colaboracion|colaboracion"),
            new Dimension("tipoAccion", "tipos? de accion"),
            new Dimension("entidad", "entidad(?:es)?(?: distrital(?:es)?)?"),
            new Dimension("sector", "sectores|sector"),
            new Dimension("pais", "pais(?:es)?(?: de los aliados?)?|nacionalidad(?:es)?"),
            new Dimension("ods", "ods|objetivos de desarrollo sostenible"));
    private static final Set<String> GENERICAS = Set.of("reporte", "reportes", "informe", "informes", "tabla",
            "muestrame", "muestra", "cual", "cuales", "busca", "buscar", "publicado", "publicados", "guardado",
            "guardados", "sobre", "quiero", "puedes", "globo", "bogota", "categoria", "categorias", "ultimo",
            "ultimos", "tiene", "resume", "cifras", "dime", "detalle", "catalogo", "consulta", "acerca", "listado",
            "enlace", "encuentra", "donde", "esta", "dame", "ver", "quieres", "disponibles", "buscarme",
            "grafica", "graficas", "grafico", "linea", "lineas", "rosca", "dona", "donut", "pastel", "torta", "circular",
            "barras", "barra", "horizontales", "horizontal", "verticales", "vertical", "con", "una");

    private final ServicioDeReportes servicio;
    private final HerramientaDeReportes herramienta;
    private final ConsultaDeReportesPublicados publicaciones;

    ReportesEnChat(ServicioDeReportes servicio, HerramientaDeReportes herramienta,
                   ConsultaDeReportesPublicados publicaciones) {
        this.servicio = servicio;
        this.herramienta = herramienta;
        this.publicaciones = publicaciones;
    }

    boolean corresponde(String pregunta) {
        String texto = EvidenciaInteracciones.normalizar(pregunta);
        return REPORTE.matcher(texto).find()
                || (ALCANCE.matcher(texto).find() && !dimensiones(texto).isEmpty())
                || (graficaPedida(texto) != null && !dimensiones(texto).isEmpty())
                || (texto.contains("compar") && DIMENSIONES.getFirst().posicion(texto) >= 0);
    }

    Resultado consultar(String pregunta, Consumer<String> progreso) {
        String texto = EvidenciaInteracciones.normalizar(pregunta);
        if (PUBLICADO.matcher(texto).find()) {
            progreso.accept("Buscando reportes publicados…");
            return publicados(texto, true);
        }
        List<String> dimensiones = dimensiones(texto);
        if (dimensiones.isEmpty() && REPORTE.matcher(texto).find() && !NUEVO.matcher(texto).find()) {
            progreso.accept("Buscando reportes publicados…");
            Resultado coincidencia = publicados(texto, false);
            if (coincidencia != null) return coincidencia;
        }
        if (dimensiones.isEmpty()) {
            return new Resultado(null, "Falta seleccionar la agrupación. Pide elegir, por ejemplo, año, "
                    + "administración, entidad, sector o país. No calcules cifras.", List.of());
        }
        if (dimensiones.size() > 2) {
            return new Resultado(null, "El servicio cruza hasta dos características por reporte. "
                    + "Pide elegir dos. No calcules cifras.", List.of());
        }

        progreso.accept("Generando el reporte en GLOBO…");
        var datos = new LinkedHashMap<String, Object>();
        datos.put("agrupacion", dimensiones.getFirst());
        String grafica = graficaPedida(texto);
        if (grafica != null) datos.put("grafica", grafica);
        if (dimensiones.size() > 1) datos.put("cruce", dimensiones.get(1));
        datos.put("medida", texto.matches(".*\\b(valor|dinero|pesos|recursos|aporte[s]?|cop|presupuesto|monto)\\b.*")
                ? "valorTotal" : "interacciones");
        List<Integer> anios = ANIO.matcher(texto).results().map(r -> Integer.valueOf(r.group())).distinct().toList();
        if (anios.size() == 1) {
            datos.put("anio", anios.getFirst());
        }
        if (anios.size() > 1 && !dimensiones.getFirst().equals("anio") && !dimensiones.contains("administracion")) {
            return new Resultado(null, "Para esos años pide agrupar primero por año, o elegir un solo año. "
                    + "No calcules cifras.", List.of());
        }
        var opciones = servicio.opciones();
        hallar(texto, opciones.paises()).ifPresent(valor -> datos.put("pais", valor));
        hallar(texto, opciones.entidades()).ifPresent(valor -> datos.put("entidad", valor));
        if (!dimensiones.contains("estado")) hallar(texto, opciones.estados()).ifPresent(valor -> datos.put("estado", valor));
        var resultado = herramienta.ejecutar(datos);
        if (resultado.esError() || !(resultado.contenido() instanceof Reporte reporte)) {
            return new Resultado(null, "El servicio no pudo armar el reporte. Pide aclarar las características o filtros.",
                    List.of());
        }
        List<Fila> filas = reporte.filas();
        if (!anios.isEmpty() && dimensiones.getFirst().equals("anio")) {
            filas = filas.stream().filter(f -> anios.stream().anyMatch(a -> a.toString().equals(f.grupo()))).toList();
        }
        Vista vista = vista("Reporte por " + reporte.agrupacion()
                        + (reporte.cruce() == null ? "" : " y " + reporte.cruce()), "generado", null, null,
                reporte.agrupacion(), reporte.medida(), reporte.columnas(), filas, reporte.enlace(),
                reporte.grafica(), reporte.avisoGrafica());
        String filtros = List.of("anio", "pais", "entidad", "estado").stream().filter(datos::containsKey)
                .map(clave -> clave + "=" + datos.get(clave)).reduce((a, b) -> a + ", " + b).orElse("sin filtros");
        if (anios.size() > 1 && dimensiones.getFirst().equals("anio")) {
            filtros += "; la vista previa usa solo los años solicitados " + anios
                    + ". El enlace abre todos los años del reporte.";
        }
        return new Resultado(vista, contexto(vista) + "\nFiltros: " + filtros, List.of());
    }

    private Resultado publicados(String pregunta, boolean solicitado) {
        List<String> palabras = Pattern.compile("[a-z0-9]{3,}").matcher(pregunta).results().map(r -> r.group())
                .filter(p -> !GENERICAS.contains(p)).distinct().limit(8).toList();
        List<Coincidencia> mejores = publicaciones.buscar(palabras).stream().map(r -> new Coincidencia(r,
                        (int) palabras.stream().filter(p -> EvidenciaInteracciones.normalizar(r.titulo() + " "
                                + r.categoria()).contains(p)).count()))
                .filter(c -> c.puntaje > 0 || palabras.isEmpty())
                .sorted(Comparator.comparingInt(Coincidencia::puntaje).reversed()).limit(4).toList();
        if (mejores.isEmpty()) {
            return solicitado ? new Resultado(null, "No hay un reporte publicado que coincida en el catálogo.",
                    List.of(new Referencia("Consultar reportes publicados", "/reportes-publicados"))) : null;
        }
        if (!solicitado && palabras.isEmpty()) return null;
        if ((pregunta.matches(".*\\b(reportes|informes)\\b.*") && !pregunta.contains("ultimo"))
                || (mejores.size() > 1 && mejores.getFirst().puntaje == mejores.get(1).puntaje && !pregunta.contains("ultimo"))) {
            var referencias = mejores.stream().map(c -> new Referencia(c.reporte.titulo(), enlace(c.reporte.id()))).toList();
            return new Resultado(null, "Encontraste varias publicaciones. Invita a elegir entre los enlaces. "
                    + "No inventes cifras o títulos.", referencias);
        }
        Publicado seleccionado = mejores.getFirst().reporte;
        String grafica = graficaPedida(pregunta);
        return publicaciones.obtener(seleccionado.id(), grafica).map(foto -> {
            Vista vista = vista(foto.titulo(), "publicado", foto.categoria(), foto.fecha(), foto.agrupacion(),
                    foto.medida(), foto.columnas(), foto.filas(), enlace(foto.id())
                            + (grafica == null ? "" : "&grafica=" + grafica), foto.grafica(), foto.avisoGrafica());
            return new Resultado(vista, contexto(vista) + "\nUsa la fecha publicada y las cifras guardadas.", List.of());
        }).orElseGet(() -> new Resultado(null, "La publicación ya no está disponible.", List.of()));
    }

    private static java.util.Optional<String> hallar(String texto, List<String> opciones) {
        return opciones.stream().filter(valor -> Pattern.compile("\\b"
                        + Pattern.quote(EvidenciaInteracciones.normalizar(valor)) + "\\b").matcher(texto).find())
                .max(Comparator.comparingInt(String::length));
    }

    private static List<String> dimensiones(String texto) {
        return DIMENSIONES.stream().filter(d -> d.posicion(texto) >= 0)
                .sorted(Comparator.comparingInt(d -> d.posicion(texto))).map(Dimension::clave).toList();
    }

    private static Vista vista(String titulo, String origen, String categoria, LocalDate fecha, String agrupacion,
                               String medida, List<String> columnas, List<Fila> filas, String enlace,
                               String grafica, String avisoGrafica) {
        int limite = "rosca".equals(grafica) ? ServicioDeReportes.MAX_CATEGORIAS_ROSCA : FILAS;
        return new Vista(titulo, origen, categoria, fecha, agrupacion, medida, columnas.stream().limit(COLUMNAS).toList(),
                filas.stream().limit(limite).map(f -> new Fila(f.grupo(), f.valores().stream().limit(COLUMNAS).toList()))
                        .toList(), filas.size(), columnas.size(), enlace, grafica, avisoGrafica);
    }

    private static String graficaPedida(String texto) {
        return TIPOS_GRAFICA.stream().flatMap(tipo -> tipo.patron().matcher(texto).results()
                        .map(r -> new CoincidenciaGrafica(tipo.clave(), r.start())))
                .max(Comparator.comparingInt(CoincidenciaGrafica::posicion)).map(CoincidenciaGrafica::tipo).orElse(null);
    }

    private record CoincidenciaGrafica(String tipo, int posicion) {}

    private static String enlace(int id) {
        return "/reportes-publicados?publicado=" + id;
    }

    private static String contexto(Vista reporte) {
        StringBuilder texto = new StringBuilder("Reporte ").append(reporte.origen).append(": ")
                .append(recortar(reporte.titulo, 115)).append(". ").append(reporte.medida)
                .append(" por ").append(reporte.agrupacion);
        if (reporte.fecha != null) texto.append(". Publicación: ").append(reporte.fecha);
        texto.append(". Filas: ").append(reporte.totalFilas).append("; columnas: ").append(reporte.totalColumnas);
        if (reporte.filas.isEmpty()) return texto.append(". Sin cifras disponibles.").toString();
        texto.append("\nVista parcial: ").append(String.join(" | ",
                reporte.columnas.stream().map(columna -> recortar(columna, 75)).toList()));
        for (Fila fila : reporte.filas.stream().limit(FILAS).toList()) {
            String linea = "\n" + recortar(fila.grupo(), 100) + " | " + fila.valores().stream()
                    .map(valor -> valor.stripTrailingZeros().toPlainString()).toList();
            if (texto.length() + linea.length() > 850) break;
            texto.append(linea);
        }
        return texto.toString();
    }

    private static String recortar(String valor, int maximo) {
        return valor.length() <= maximo ? valor : valor.substring(0, maximo - 1) + "…";
    }
}
