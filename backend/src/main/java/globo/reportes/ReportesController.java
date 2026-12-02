package globo.reportes;

import globo.reportes.ServicioDeReportes.Fila;
import globo.reportes.ServicioDeReportes.Opciones;
import globo.reportes.ServicioDeReportes.Peticion;
import globo.reportes.ServicioDeReportes.Reporte;
import globo.reportes.ServicioDeReportes.ReporteInvalido;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reportes públicos por HTTP: la página de Reportes los ve en pantalla y los descarga en CSV o JSON. El chatbot que
 * corra fuera de este backend puede pedir la definición de la herramienta y consultar esta misma ruta.
 */
@RestController
public class ReportesController {

    record Errores(List<String> errores) {}

    private final ServicioDeReportes servicio;
    private final HerramientaDeReportes herramienta;

    ReportesController(ServicioDeReportes servicio, HerramientaDeReportes herramienta) {
        this.servicio = servicio;
        this.herramienta = herramienta;
    }

    @GetMapping("/api/reportes/opciones")
    Opciones opciones() {
        return servicio.opciones();
    }

    /** La herramienta "armar_reporte" en el formato de la Messages API (name, description, input_schema). */
    @GetMapping("/api/reportes/herramienta")
    Map<String, Object> herramienta() {
        return herramienta.definicion();
    }

    /**
     * El reporte. Sin "formato" se entrega para verlo en pantalla; con "csv" o "json" se entrega como archivo para
     * descargar, con las mismas filas.
     */
    @GetMapping("/api/reportes")
    ResponseEntity<?> reporte(@RequestParam(defaultValue = "anio") String agrupacion,
                              @RequestParam(required = false) String cruce,
                              @RequestParam(defaultValue = "interacciones") String medida,
                              @RequestParam(required = false) Integer anio,
                              @RequestParam(required = false) String estado,
                              @RequestParam(required = false) String entidad,
                              @RequestParam(required = false) String pais,
                              @RequestParam(required = false) String grafica,
                              @RequestParam(required = false) String formato) {
        List<String> errores = new ArrayList<>();
        Reporte reporte = null;
        try {
            reporte = servicio.armar(new Peticion(agrupacion, cruce, medida, anio, estado, entidad, pais, grafica));
        } catch (ReporteInvalido invalido) {
            errores.addAll(invalido.errores());
        }
        if (formato != null && !formato.equals("csv") && !formato.equals("json")) {
            errores.add("El formato «" + formato + "» no existe. Usa csv o json.");
        }
        if (!errores.isEmpty()) {
            return ResponseEntity.badRequest().body(new Errores(errores));
        }

        if (formato == null) {
            return ResponseEntity.ok(reporte);
        }
        String nombre = "reporte-" + medida + "-por-" + agrupacion
                + (cruce == null || cruce.isBlank() ? "" : "-y-" + cruce) + "." + formato;
        ResponseEntity.BodyBuilder descarga = ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(nombre).build().toString());
        if (formato.equals("json")) {
            return descarga.contentType(MediaType.APPLICATION_JSON).body(reporte);
        }
        return descarga.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv(reporte).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * CSV para hojas de cálculo en español: UTF-8 con BOM (para que se vean las tildes y la ñ), punto y coma como
     * separador y números sin decimales ni separador de miles, para que se lean igual con cualquier configuración.
     * La primera columna es la agrupación; las demás, las de la tabla que se ve.
     */
    static String csv(Reporte reporte) {
        StringBuilder csv = new StringBuilder("﻿").append(celda(reporte.agrupacion()));
        reporte.columnas().forEach(c -> csv.append(';').append(celda(c)));
        csv.append("\r\n");
        for (Fila fila : reporte.filas()) {
            csv.append(celda(fila.grupo()));
            for (BigDecimal valor : fila.valores()) {
                csv.append(';').append(valor.toPlainString());
            }
            csv.append("\r\n");
        }
        return csv.toString();
    }

    private static String celda(String texto) {
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n") || texto.contains("\r")) {
            return "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }
}
