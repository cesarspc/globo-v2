package globo.mcp;

import globo.mcp.HerramientasMcp.HerramientaDesconocida;
import globo.mcp.HerramientasMcp.Resultado;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Servidor Model Context Protocol (MCP) de GLOBO, con transporte Streamable HTTP sin estado: cada mensaje JSON-RPC
 * llega por POST y se responde con un solo JSON. No hay sesión, ni flujo SSE (un GET recibe 405), ni DELETE, porque
 * el WAF de la Alcaldía solo deja pasar GET y POST. Consulta datos públicos de solo lectura con un token Bearer.
 */
@RestController
class McpController {

    static final List<String> VERSIONES = List.of("2025-11-25", "2025-06-18", "2025-03-26");

    private static final String INSTRUCCIONES = "GLOBO es el Sistema de Información Bogotá Global de la Consejería "
            + "Distrital de Relaciones Internacionales. Sus herramientas consultan las interacciones internacionales "
            + "públicas de Bogotá: busca con " + HerramientasMcp.BUSCAR + " y abre el detalle con "
            + HerramientasMcp.CONSULTAR + "; para cifras, conteos y comparaciones usa " + HerramientasMcp.REPORTE
            + " en vez de contar tú mismo. Cita cada dato con el enlace a GLOBO que trae el resultado.";

    private final HerramientasMcp herramientas;
    private final JsonMapper json;

    McpController(HerramientasMcp herramientas, JsonMapper json) {
        this.herramientas = herramientas;
        this.json = json;
    }

    @PostMapping("/mcp")
    ResponseEntity<Object> recibir(@RequestBody String cuerpo) {
        Object mensaje;
        try {
            mensaje = json.readValue(cuerpo, Object.class);
        } catch (JacksonException noEsJson) {
            return responder(error(null, -32700, "El mensaje no es un JSON válido."));
        }
        if (!(mensaje instanceof Map<?, ?> peticion)) {
            return responder(error(null, -32600, "Se espera un solo mensaje JSON-RPC (un objeto, no una lista)."));
        }
        Object id = peticion.get("id");
        Object metodo = peticion.get("method");
        if (!(metodo instanceof String nombreMetodo) || id == null) {
            // Notificaciones (sin id) y respuestas del cliente: se reciben sin contestar.
            return ResponseEntity.accepted().build();
        }
        Map<?, ?> parametros = peticion.get("params") instanceof Map<?, ?> p ? p : Map.of();
        return responder(switch (nombreMetodo) {
            case "initialize" -> exito(id, inicializar(parametros));
            case "ping" -> exito(id, Map.of());
            case "tools/list" -> exito(id, Map.of("tools", herramientas.definiciones()));
            case "tools/call" -> llamar(id, parametros);
            default -> error(id, -32601, "GLOBO no ofrece el método «" + nombreMetodo + "». Es un servidor de solo "
                    + "lectura con herramientas (tools/list y tools/call).");
        });
    }

    private Map<String, Object> inicializar(Map<?, ?> parametros) {
        Object pedida = parametros.get("protocolVersion");
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("protocolVersion", VERSIONES.contains(pedida) ? pedida : VERSIONES.getFirst());
        resultado.put("capabilities", Map.of("tools", Map.of("listChanged", false)));
        resultado.put("serverInfo", Map.of("name", "globo", "title", "GLOBO · Bogotá en el mundo", "version", "2.0"));
        resultado.put("instructions", INSTRUCCIONES);
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> llamar(Object id, Map<?, ?> parametros) {
        if (!(parametros.get("name") instanceof String nombre)) {
            return error(id, -32602, "Falta el nombre de la herramienta.");
        }
        Object argumentos = parametros.get("arguments");
        if (argumentos != null && !(argumentos instanceof Map)) {
            return error(id, -32602, "Los argumentos deben ser un objeto JSON.");
        }
        Resultado resultado;
        try {
            resultado = herramientas.ejecutar(nombre,
                    argumentos == null ? Map.of() : (Map<String, Object>) argumentos);
        } catch (HerramientaDesconocida desconocida) {
            return error(id, -32602, desconocida.getMessage());
        }
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("content", List.of(Map.of("type", "text", "text", json.writeValueAsString(resultado.contenido()))));
        respuesta.put("structuredContent", resultado.contenido());
        respuesta.put("isError", resultado.esError());
        return exito(id, respuesta);
    }

    private static Map<String, Object> exito(Object id, Object resultado) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("jsonrpc", "2.0");
        respuesta.put("id", id);
        respuesta.put("result", resultado);
        return respuesta;
    }

    private static Map<String, Object> error(Object id, int codigo, String mensaje) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("jsonrpc", "2.0");
        respuesta.put("id", id);
        respuesta.put("error", Map.of("code", codigo, "message", mensaje));
        return respuesta;
    }

    private static ResponseEntity<Object> responder(Map<String, Object> cuerpo) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(cuerpo);
    }
}
