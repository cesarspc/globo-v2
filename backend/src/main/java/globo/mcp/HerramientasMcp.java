package globo.mcp;

import globo.interacciones.BusquedaDeInteracciones;
import globo.interacciones.BusquedaDeInteracciones.Filtros;
import globo.interacciones.Interaccion;
import globo.reportes.HerramientaDeReportes;
import globo.reportes.ServicioDeReportes;
import globo.reportes.ServicioDeReportes.Opciones;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Las herramientas del MCP de GLOBO: solo lectura y solo datos públicos. Reutilizan la búsqueda del portal y la
 * herramienta de reportes del chatbot, así que dan los mismos resultados que el portal y el chat.
 */
@Component
class HerramientasMcp {

    static final String BUSCAR = "buscar_interacciones";
    static final String CONSULTAR = "consultar_interaccion";
    static final String REPORTE = HerramientaDeReportes.NOMBRE;
    static final int TAMANO_POR_DEFECTO = 20;
    static final int TAMANO_MAXIMO = 50;

    /** Lo que devuelve una herramienta: el contenido estructurado, o los errores en español. */
    record Resultado(boolean esError, Map<String, Object> contenido) {}

    /** Se lanza cuando se pide una herramienta que el servidor no ofrece. */
    static class HerramientaDesconocida extends RuntimeException {
        HerramientaDesconocida(String nombre) {
            super("GLOBO no ofrece la herramienta «" + nombre + "». Las herramientas disponibles son "
                    + BUSCAR + ", " + CONSULTAR + " y " + REPORTE + ".");
        }
    }

    private static final Set<String> CAMPOS_BUSQUEDA =
            Set.of("texto", "estado", "anio", "entidad", "pais", "aliado", "esConvocatoria", "pagina", "tamanoPagina");

    private final BusquedaDeInteracciones busqueda;
    private final ServicioDeReportes reportes;
    private final HerramientaDeReportes herramientaDeReportes;
    private final JsonMapper json;
    private final String urlPortal;

    HerramientasMcp(BusquedaDeInteracciones busqueda, ServicioDeReportes reportes,
                    HerramientaDeReportes herramientaDeReportes, JsonMapper json,
                    @Value("${globo.url-portal}") String urlPortal) {
        this.busqueda = busqueda;
        this.reportes = reportes;
        this.herramientaDeReportes = herramientaDeReportes;
        this.json = json;
        this.urlPortal = urlPortal.replaceAll("/+$", "");
    }

    /** Las herramientas en el formato de tools/list: name, title, description, inputSchema y annotations. */
    List<Map<String, Object>> definiciones() {
        Opciones opciones = reportes.opciones();

        Map<String, Object> propiedades = new LinkedHashMap<>();
        propiedades.put("texto", Map.of("type", "string", "description",
                "Opcional. Palabras que deben aparecer en el código, el nombre, la descripción, los comentarios o el "
                        + "nombre de un aliado o una entidad. No distingue mayúsculas, pero sí tildes."));
        propiedades.put("estado", Map.of("type", "string", "enum", opciones.estados(),
                "description", "Opcional. Solo las interacciones en ese estado."));
        propiedades.put("anio", Map.of("type", "integer",
                "description", "Opcional. Solo las interacciones que empezaron ese año, por ejemplo 2025."));
        propiedades.put("entidad", Map.of("type", "string", "enum", opciones.entidades(),
                "description", "Opcional. Solo las interacciones en las que participa esa entidad distrital."));
        propiedades.put("pais", Map.of("type", "string", "enum", opciones.paises(),
                "description", "Opcional. Solo las interacciones con al menos un aliado de ese país u organismo."));
        propiedades.put("aliado", Map.of("type", "string",
                "description", "Opcional. Parte del nombre de un aliado, por ejemplo \"Unión Europea\"."));
        propiedades.put("esConvocatoria", Map.of("type", "boolean", "description",
                "Opcional. true: solo convocatorias (becas, cursos y similares); false: solo las que no lo son."));
        propiedades.put("pagina", Map.of("type", "integer", "minimum", 1, "default", 1,
                "description", "Opcional. Número de página, desde 1."));
        propiedades.put("tamanoPagina", Map.of("type", "integer", "minimum", 1, "maximum", TAMANO_MAXIMO,
                "default", TAMANO_POR_DEFECTO, "description", "Opcional. Resultados por página, hasta "
                        + TAMANO_MAXIMO + "."));

        Map<String, Object> buscar = new LinkedHashMap<>();
        buscar.put("name", BUSCAR);
        buscar.put("title", "Buscar interacciones");
        buscar.put("description", "Busca las interacciones internacionales de Bogotá registradas en GLOBO (proyectos, "
                + "convenios, convocatorias y otras acciones de las entidades distritales con aliados del mundo), de "
                + "todos los estados y años, de la más reciente a la más antigua. Devuelve una página con un resumen de "
                + "cada interacción y su enlace a GLOBO, el total de coincidencias y la página siguiente. Para ver "
                + "todos los campos de una, usa " + CONSULTAR + ". Si un filtro no es válido, devuelve los errores.");
        buscar.put("inputSchema", esquema(propiedades, List.of()));
        buscar.put("annotations", soloLectura());

        Map<String, Object> consultar = new LinkedHashMap<>();
        consultar.put("name", CONSULTAR);
        consultar.put("title", "Consultar interacción");
        consultar.put("description", "Devuelve todos los campos públicos de una interacción de GLOBO a partir de su "
                + "código (por ejemplo 2025-0012): descripción, entidades y aliados, aportes en dinero y no monetarios, "
                + "fechas, estado, alineación con el plan de desarrollo y el enlace que la abre en GLOBO.");
        consultar.put("inputSchema", esquema(Map.of("codigo", Map.of("type", "string", "pattern", "^\\d{4}-\\d{4}$",
                "description", "Código de la interacción, con el formato AAAA-NNNN.")), List.of("codigo")));
        consultar.put("annotations", soloLectura());

        // El mismo esquema que usa el chatbot: las mismas opciones y la misma validación.
        Map<String, Object> reporte = new LinkedHashMap<>();
        reporte.put("name", REPORTE);
        reporte.put("title", "Armar reporte");
        reporte.put("description", "Arma un reporte de las interacciones internacionales de Bogotá registradas en "
                + "GLOBO: las agrupa por una característica, opcionalmente las cruza con otra (por ejemplo, con "
                + "\"administracion\" para comparar administraciones) y calcula el número de interacciones o el valor "
                + "total en pesos. Úsala para cifras, conteos, totales y comparaciones; da las mismas cifras que la "
                + "página de Reportes de GLOBO. Devuelve las columnas, las filas, el tipo de gráfica sugerido y el "
                + "enlace que abre el reporte completo en GLOBO, donde se ve la gráfica y se descarga en CSV o JSON. "
                + "Una interacción con varias entidades o aliados cuenta en cada uno de sus grupos. Si la entrada no "
                + "es válida, devuelve los errores.");
        reporte.put("inputSchema", herramientaDeReportes.definicion().get("input_schema"));
        reporte.put("annotations", soloLectura());

        return List.of(buscar, consultar, reporte);
    }

    Resultado ejecutar(String nombre, Map<String, Object> argumentos) {
        return switch (nombre) {
            case BUSCAR -> buscar(argumentos);
            case CONSULTAR -> consultar(argumentos);
            case REPORTE -> reporte(argumentos);
            default -> throw new HerramientaDesconocida(nombre);
        };
    }

    private Resultado buscar(Map<String, Object> a) {
        List<String> errores = new ArrayList<>();
        for (String campo : a.keySet()) {
            if (!CAMPOS_BUSQUEDA.contains(campo)) errores.add("El parámetro «" + campo + "» no existe.");
        }
        Opciones opciones = reportes.opciones();
        String estado = deLista(a, "estado", opciones.estados(), "El estado", errores);
        String entidad = deLista(a, "entidad", opciones.entidades(), "La entidad", errores);
        String pais = deLista(a, "pais", opciones.paises(), "El país", errores);
        Integer anio = entero(a, "anio", "El año", errores);
        Integer pagina = entero(a, "pagina", "La página", errores);
        Integer tamano = entero(a, "tamanoPagina", "El tamaño de página", errores);
        Boolean esConvocatoria = null;
        Object convocatoria = a.get("esConvocatoria");
        if (convocatoria instanceof Boolean valor) {
            esConvocatoria = valor;
        } else if (convocatoria != null) {
            errores.add("esConvocatoria debe ser true o false.");
        }
        if (pagina == null) pagina = 1;
        if (tamano == null) tamano = TAMANO_POR_DEFECTO;
        if (pagina < 1) errores.add("La página empieza en 1.");
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            errores.add("El tamaño de página debe estar entre 1 y " + TAMANO_MAXIMO + ".");
        }
        if (!errores.isEmpty()) return error(errores);

        Filtros filtros = new Filtros(texto(a.get("texto")), estado, anio, entidad, pais, null,
                texto(a.get("aliado")), esConvocatoria);
        Page<Interaccion> resultados = busqueda.buscar(filtros, pagina - 1, tamano);
        if (resultados.getTotalElements() > 0 && pagina > resultados.getTotalPages()) {
            return error(List.of("La página " + pagina + " no existe: con estos filtros hay "
                    + resultados.getTotalPages() + (resultados.getTotalPages() == 1 ? " página." : " páginas.")));
        }

        Map<String, Object> contenido = new LinkedHashMap<>();
        contenido.put("total", resultados.getTotalElements());
        contenido.put("pagina", pagina);
        contenido.put("tamanoPagina", tamano);
        contenido.put("totalPaginas", resultados.getTotalPages());
        contenido.put("paginaSiguiente", resultados.hasNext() ? pagina + 1 : null);
        contenido.put("interacciones", resultados.getContent().stream().map(this::resumen).toList());
        if (resultados.getTotalElements() == 0) {
            contenido.put("mensaje", "No hay interacciones en GLOBO que coincidan con estos filtros. Prueba con menos "
                    + "filtros o con otras palabras. Pocos o ningún registro solo indica lo que hay en GLOBO.");
        }
        return new Resultado(false, contenido);
    }

    private Resultado consultar(Map<String, Object> a) {
        String codigo = texto(a.get("codigo"));
        if (codigo == null) return error(List.of("Falta el código de la interacción."));
        if (!codigo.matches("\\d{4}-\\d{4}")) {
            return error(List.of("El código debe tener el formato AAAA-NNNN, por ejemplo 2025-0012."));
        }
        return busqueda.porCodigo(codigo)
                .map(i -> {
                    Map<String, Object> contenido = campos(i);
                    contenido.put("enlace", enlace(codigo));
                    return new Resultado(false, contenido);
                })
                .orElseGet(() -> error(List.of("No existe una interacción con el código " + codigo + ".")));
    }

    private Resultado reporte(Map<String, Object> a) {
        HerramientaDeReportes.Resultado resultado = herramientaDeReportes.ejecutar(a);
        Map<String, Object> contenido =
                json.convertValue(resultado.contenido(), new TypeReference<LinkedHashMap<String, Object>>() {});
        if (contenido.get("enlace") instanceof String relativo) {
            contenido.put("enlace", urlPortal + relativo);
        }
        return new Resultado(resultado.esError(), contenido);
    }

    private Map<String, Object> resumen(Interaccion interaccion) {
        Map<String, Object> todos = campos(interaccion);
        Map<String, Object> resumen = new LinkedHashMap<>();
        for (String campo : List.of("codigo", "nombre", "estado", "tipoAccion", "fechaInicio", "fechaFinalizacion",
                "esAplicacion", "valorTotal")) {
            resumen.put(campo.equals("esAplicacion") ? "esConvocatoria" : campo, todos.get(campo));
        }
        resumen.put("entidades", nombres(todos.get("entidades")));
        resumen.put("aliados", nombres(todos.get("aliados")));
        resumen.put("enlace", enlace((String) todos.get("codigo")));
        return resumen;
    }

    /** Los campos públicos, tal como los devuelve /api/interacciones. */
    private Map<String, Object> campos(Interaccion interaccion) {
        return json.convertValue(interaccion, new TypeReference<LinkedHashMap<String, Object>>() {});
    }

    private String enlace(String codigo) {
        return UriComponentsBuilder.fromUriString(urlPortal).path("/interacciones")
                .queryParam("texto", codigo).toUriString();
    }

    private static List<Object> nombres(Object lista) {
        if (!(lista instanceof List<?> elementos)) return List.of();
        return elementos.stream().map(e -> e instanceof Map<?, ?> m ? m.get("nombre") : e).toList();
    }

    private static String deLista(Map<String, Object> a, String campo, List<String> validos, String nombre,
                                  List<String> errores) {
        String valor = texto(a.get(campo));
        if (valor == null || validos.contains(valor)) return valor;
        errores.add(nombre + " «" + valor + "» no existe en GLOBO. Los valores válidos están en el esquema de "
                + BUSCAR + ".");
        return null;
    }

    private static Integer entero(Map<String, Object> a, String campo, String nombre, List<String> errores) {
        Object valor = a.get(campo);
        if (valor == null) return null;
        if (valor instanceof Integer || valor instanceof Long || valor instanceof Short) {
            return ((Number) valor).intValue();
        }
        if (valor instanceof Number numero && numero.doubleValue() == Math.rint(numero.doubleValue())) {
            return numero.intValue();
        }
        errores.add(nombre + " debe ser un número entero.");
        return null;
    }

    private static String texto(Object valor) {
        if (valor == null) return null;
        String texto = valor.toString().trim();
        return texto.isEmpty() ? null : texto;
    }

    private static Resultado error(List<String> errores) {
        return new Resultado(true, Map.of("errores", errores));
    }

    private static Map<String, Object> esquema(Map<String, Object> propiedades, List<String> obligatorios) {
        Map<String, Object> esquema = new LinkedHashMap<>();
        esquema.put("type", "object");
        esquema.put("properties", propiedades);
        if (!obligatorios.isEmpty()) esquema.put("required", obligatorios);
        esquema.put("additionalProperties", false);
        return esquema;
    }

    private static Map<String, Object> soloLectura() {
        return Map.of("readOnlyHint", true, "destructiveHint", false, "idempotentHint", true, "openWorldHint", false);
    }
}
