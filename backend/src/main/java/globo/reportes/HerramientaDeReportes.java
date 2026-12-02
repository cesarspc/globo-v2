package globo.reportes;

import globo.reportes.ServicioDeReportes.Agrupacion;
import globo.reportes.ServicioDeReportes.Medida;
import globo.reportes.ServicioDeReportes.Opciones;
import globo.reportes.ServicioDeReportes.Peticion;
import globo.reportes.ServicioDeReportes.ReporteInvalido;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * El servicio de reportes como herramienta ("tool") de la Messages API de Claude, para el chatbot.
 *
 * <p>Uso desde el ciclo del chatbot: registrar {@link #definicion()} en {@code tools}; cuando Claude responda con un
 * bloque {@code tool_use} de nombre {@link #NOMBRE}, pasar su {@code input} a {@link #ejecutar(Map)} y devolver el
 * contenido serializado en JSON como {@code tool_result}, con {@code is_error} igual a {@link Resultado#esError()}.
 * Las opciones salen de la misma lista que usa la página de Reportes, y las cifras, de la misma consulta.
 */
@Component
public class HerramientaDeReportes {

    public static final String NOMBRE = "armar_reporte";

    /** Lo que se le devuelve a Claude: el reporte, o los errores en español si la entrada no sirve. */
    public record Resultado(boolean esError, Object contenido) {}

    private final ServicioDeReportes servicio;

    HerramientaDeReportes(ServicioDeReportes servicio) {
        this.servicio = servicio;
    }

    /** La herramienta en el formato de la Messages API: name, description e input_schema (JSON Schema). */
    public Map<String, Object> definicion() {
        Opciones opciones = servicio.opciones();
        List<String> agrupaciones = ServicioDeReportes.AGRUPACIONES.stream().map(Agrupacion::clave).toList();

        Map<String, Object> propiedades = new LinkedHashMap<>();
        propiedades.put("agrupacion", Map.of("type", "string", "enum", agrupaciones,
                "description", "Característica por la que se agrupan las interacciones (una fila por grupo). "
                        + describirAgrupaciones()));
        propiedades.put("cruce", Map.of("type", "string", "enum", agrupaciones,
                "description", "Opcional. Segunda característica, distinta de la agrupación: una columna por cada "
                        + "valor. Para comparar administraciones usa \"administracion\"."));
        propiedades.put("medida", Map.of("type", "string",
                "enum", ServicioDeReportes.MEDIDAS.stream().map(Medida::clave).toList(),
                "description", "Qué se calcula en cada celda. " + describirMedidas()));
        propiedades.put("anio", Map.of("type", "integer", "enum", opciones.anios(),
                "description", "Opcional. Solo las interacciones que empezaron ese año."));
        propiedades.put("estado", Map.of("type", "string", "enum", opciones.estados(),
                "description", "Opcional. Solo las interacciones en ese estado."));
        propiedades.put("entidad", Map.of("type", "string", "enum", opciones.entidades(),
                "description", "Opcional. Solo las interacciones en las que participa esa entidad distrital."));
        propiedades.put("pais", Map.of("type", "string", "enum", opciones.paises(),
                "description", "Opcional. Solo las interacciones con al menos un aliado de ese país u organismo."));
        propiedades.put("grafica", Map.of("type", "string", "enum", opciones.graficas().stream()
                .map(ServicioDeReportes.Opcion::clave).toList(), "description",
                "Opcional. Líneas para año o administración. Rosca para hasta ocho grupos exclusivos, sin cruce. "
                        + "El resultado indica el tipo efectivo y avisa si se necesitan barras."));

        Map<String, Object> esquema = new LinkedHashMap<>();
        esquema.put("type", "object");
        esquema.put("properties", propiedades);
        esquema.put("required", List.of("agrupacion", "medida"));
        esquema.put("additionalProperties", false);

        Map<String, Object> definicion = new LinkedHashMap<>();
        definicion.put("name", NOMBRE);
        definicion.put("description", "Arma un reporte de las interacciones internacionales de Bogotá registradas "
                + "en GLOBO: las agrupa por una característica, opcionalmente las cruza con otra (por ejemplo, para "
                + "comparar administraciones) y calcula el número de interacciones o el valor total en pesos. "
                + "Úsala siempre que la persona pida cifras, conteos, totales, comparaciones o un reporte; no "
                + "calcules cifras por tu cuenta. Devuelve las columnas, las filas y un enlace relativo a la página "
                + "de Reportes donde la persona ve el mismo reporte con su tabla y su gráfica y lo puede descargar "
                + "en CSV o JSON. Si la entrada no es válida, devuelve los errores en español.");
        definicion.put("input_schema", esquema);
        return definicion;
    }

    /** Ejecuta la herramienta con el input de un bloque tool_use. */
    public Resultado ejecutar(Map<String, Object> entrada) {
        List<String> errores = new ArrayList<>();
        String agrupacion = texto(entrada.get("agrupacion"));
        String medida = texto(entrada.get("medida"));
        if (agrupacion == null) errores.add("Falta la agrupación.");
        if (medida == null) errores.add("Falta la medida.");
        Integer anio = null;
        Object valorAnio = entrada.get("anio");
        if (valorAnio instanceof Number numero) {
            anio = numero.intValue();
        } else if (texto(valorAnio) != null) {
            try {
                anio = Integer.valueOf(texto(valorAnio));
            } catch (NumberFormatException noEsNumero) {
                errores.add("El año debe ser un número, por ejemplo 2025.");
            }
        }
        if (!errores.isEmpty()) {
            return new Resultado(true, Map.of("errores", errores));
        }
        try {
            return new Resultado(false, servicio.armar(new Peticion(agrupacion, texto(entrada.get("cruce")), medida,
                    anio, texto(entrada.get("estado")), texto(entrada.get("entidad")), texto(entrada.get("pais")),
                    texto(entrada.get("grafica")))));
        } catch (ReporteInvalido invalido) {
            return new Resultado(true, Map.of("errores", invalido.errores()));
        }
    }

    private static String texto(Object valor) {
        if (valor == null) return null;
        String texto = valor.toString().trim();
        return texto.isEmpty() ? null : texto;
    }

    private static String describirAgrupaciones() {
        StringBuilder texto = new StringBuilder("Valores: ");
        for (Agrupacion a : ServicioDeReportes.AGRUPACIONES) {
            texto.append(a.clave()).append(" (").append(a.etiqueta()).append(": ").append(a.descripcion()).append(") ");
        }
        return texto.toString().trim();
    }

    private static String describirMedidas() {
        StringBuilder texto = new StringBuilder("Valores: ");
        for (Medida m : ServicioDeReportes.MEDIDAS) {
            texto.append(m.clave()).append(" (").append(m.descripcion()).append(") ");
        }
        return texto.toString().trim();
    }
}
