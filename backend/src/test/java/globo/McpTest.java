package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/** HU 18a y 18b: el MCP de GLOBO (Streamable HTTP sin estado) contra los datos mock (V2__datos_mock.sql). */
@SpringBootTest(properties = "globo.mcp.token=token-mcp-para-pruebas")
@AutoConfigureMockMvc
class McpTest {
    private static final String AUTORIZACION = "Bearer token-mcp-para-pruebas";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    String enviar(String mensaje) throws Exception {
        return mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, AUTORIZACION)
                        .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM).content(mensaje))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    String llamar(String herramienta, String argumentos) throws Exception {
        return enviar("""
                {"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"%s","arguments":%s}}"""
                .formatted(herramienta, argumentos));
    }

    String portal(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void unClienteSeConectaConElTokenYDescubreLasHerramientasDeSoloLectura() throws Exception {
        String inicio = enviar("""
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",
                 "capabilities":{},"clientInfo":{"name":"prueba","version":"1"}}}""");
        assertThat((String) JsonPath.read(inicio, "$.result.protocolVersion")).isEqualTo("2025-06-18");
        assertThat((Map<String, Object>) JsonPath.read(inicio, "$.result.capabilities")).containsKey("tools");
        assertThat((String) JsonPath.read(inicio, "$.result.serverInfo.name")).isEqualTo("globo");

        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, AUTORIZACION)
                        .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
                .andExpect(status().isAccepted());

        String lista = enviar("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        List<String> nombres = JsonPath.read(lista, "$.result.tools[*].name");
        assertThat(nombres).containsExactly("buscar_interacciones", "consultar_interaccion", "armar_reporte");
        List<Boolean> soloLectura = JsonPath.read(lista, "$.result.tools[*].annotations.readOnlyHint");
        assertThat(soloLectura).containsOnly(true);
        String descripcion = JsonPath.read(lista, "$.result.tools[0].description");
        assertThat(descripcion).contains("interacciones internacionales de Bogotá");
    }

    @Test
    void sinFlujoSseNiSesionUnGetRecibe405() throws Exception {
        mvc.perform(get("/mcp").header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void rechazaElAccesoSinTokenOConUnoIncorrecto() throws Exception {
        String listar = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content(listar))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        for (String autorizacion : List.of("Bearer distinto", "Basic token-mcp-para-pruebas")) {
            mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON)
                            .header(HttpHeaders.AUTHORIZATION, autorizacion)
                            .content(listar))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        }
    }

    @Test
    void laBusquedaPaginaYDaLosMismosResultadosQueElPortal() throws Exception {
        List<String> delPortal = JsonPath.read(portal("/api/interacciones"), "$[*].codigo");

        String primera = llamar("buscar_interacciones", "{}");
        assertThat((Boolean) JsonPath.read(primera, "$.result.isError")).isFalse();
        assertThat((Integer) JsonPath.read(primera, "$.result.structuredContent.total")).isEqualTo(50);
        assertThat((Integer) JsonPath.read(primera, "$.result.structuredContent.totalPaginas")).isEqualTo(3);
        assertThat((Integer) JsonPath.read(primera, "$.result.structuredContent.paginaSiguiente")).isEqualTo(2);
        List<String> codigos = JsonPath.read(primera, "$.result.structuredContent.interacciones[*].codigo");
        assertThat(codigos).isEqualTo(delPortal.subList(0, 20));
        // El texto lleva el mismo contenido, para clientes que no leen structuredContent.
        String texto = JsonPath.read(primera, "$.result.content[0].text");
        assertThat((Integer) JsonPath.read(texto, "$.total")).isEqualTo(50);

        String ultima = llamar("buscar_interacciones", "{\"pagina\":3}");
        assertThat((List<String>) JsonPath.read(ultima, "$.result.structuredContent.interacciones[*].codigo"))
                .isEqualTo(delPortal.subList(40, 50));
        assertThat((Object) JsonPath.read(ultima, "$.result.structuredContent.paginaSiguiente")).isNull();

        String grande = llamar("buscar_interacciones", "{\"tamanoPagina\":50}");
        assertThat((List<String>) JsonPath.read(grande, "$.result.structuredContent.interacciones[*].codigo"))
                .isEqualTo(delPortal);
    }

    @Test
    void cadaResultadoTraeElResumenYElEnlaceAGlobo() throws Exception {
        String json = llamar("buscar_interacciones", "{\"texto\":\"2025-0012\"}");

        Map<String, Object> resultado = JsonPath.read(json, "$.result.structuredContent.interacciones[0]");
        assertThat(resultado).containsKeys("codigo", "nombre", "estado", "fechaInicio", "fechaFinalizacion",
                "entidades", "aliados", "valorTotal", "enlace");
        assertThat(resultado.get("codigo")).isEqualTo("2025-0012");
        assertThat((List<String>) resultado.get("aliados")).containsExactly("Corporación ACDI VOCA",
                "JICA Oficina de Colaboración Global del Japón", "BID Fondo Interamericano de Progreso");
        assertThat(resultado.get("enlace")).isEqualTo("http://localhost:4200/interacciones?texto=2025-0012");
    }

    @Test
    void losFiltrosDanLoMismoQueElPortal() throws Exception {
        List<String> delPortal = JsonPath.read(portal("/api/interacciones?estado=VIGENTE&esAplicacion=true"),
                "$[*].codigo");
        String json = llamar("buscar_interacciones",
                "{\"estado\":\"VIGENTE\",\"esConvocatoria\":true,\"tamanoPagina\":50}");
        assertThat((List<String>) JsonPath.read(json, "$.result.structuredContent.interacciones[*].codigo"))
                .isNotEmpty().isEqualTo(delPortal);

        String pais = JsonPath.read(portal("/api/interacciones"), "$[0].aliados[0].nacionalidad");
        List<String> porPais = JsonPath.read(portal("/api/interacciones?pais=" + pais + "&anio=2026"), "$[*].codigo");
        String json2 = llamar("buscar_interacciones",
                "{\"pais\":\"" + pais + "\",\"anio\":2026,\"tamanoPagina\":50}");
        assertThat((List<String>) JsonPath.read(json2, "$.result.structuredContent.interacciones[*].codigo"))
                .isEqualTo(porPais);
    }

    @Test
    void consultarPorCodigoDevuelveTodosLosCamposPublicosYElEnlace() throws Exception {
        Map<String, Object> delPortal = ((List<Map<String, Object>>) JsonPath.read(portal("/api/interacciones"),
                "$[?(@.codigo == '2025-0012')]")).get(0);

        String json = llamar("consultar_interaccion", "{\"codigo\":\"2025-0012\"}");

        assertThat((Boolean) JsonPath.read(json, "$.result.isError")).isFalse();
        Map<String, Object> interaccion = JsonPath.read(json, "$.result.structuredContent");
        assertThat(interaccion).containsAllEntriesOf(delPortal);
        assertThat(interaccion.get("enlace")).isEqualTo("http://localhost:4200/interacciones?texto=2025-0012");
    }

    @Test
    void lasEntradasInvalidasDevuelvenErroresEnEspanolSinModificarNada() throws Exception {
        long antes = jdbc.sql("SELECT COUNT(*) FROM interaccion").query(Long.class).single();

        assertThat(errores(llamar("buscar_interacciones", "{\"estado\":\"INVENTADO\"}")))
                .anyMatch(e -> e.contains("El estado «INVENTADO» no existe"));
        assertThat(errores(llamar("buscar_interacciones", "{\"pagina\":99}")))
                .containsExactly("La página 99 no existe: con estos filtros hay 3 páginas.");
        assertThat(errores(llamar("buscar_interacciones", "{\"tamanoPagina\":51}")))
                .containsExactly("El tamaño de página debe estar entre 1 y 50.");
        assertThat(errores(llamar("buscar_interacciones", "{\"anio\":\"dos mil\"}")))
                .containsExactly("El año debe ser un número entero.");
        assertThat(errores(llamar("buscar_interacciones", "{\"borrar\":true}")))
                .containsExactly("El parámetro «borrar» no existe.");
        assertThat(errores(llamar("consultar_interaccion", "{\"codigo\":\"12\"}")))
                .containsExactly("El código debe tener el formato AAAA-NNNN, por ejemplo 2025-0012.");
        assertThat(errores(llamar("consultar_interaccion", "{\"codigo\":\"1999-0001\"}")))
                .containsExactly("No existe una interacción con el código 1999-0001.");

        String herramienta = llamar("borrar_interaccion", "{\"codigo\":\"2025-0012\"}");
        assertThat((Integer) JsonPath.read(herramienta, "$.error.code")).isEqualTo(-32602);
        assertThat((String) JsonPath.read(herramienta, "$.error.message"))
                .contains("GLOBO no ofrece la herramienta «borrar_interaccion»");

        String metodo = enviar("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/list\"}");
        assertThat((Integer) JsonPath.read(metodo, "$.error.code")).isEqualTo(-32601);

        String malo = enviar("{no es json");
        assertThat((Integer) JsonPath.read(malo, "$.error.code")).isEqualTo(-32700);

        assertThat(jdbc.sql("SELECT COUNT(*) FROM interaccion").query(Long.class).single()).isEqualTo(antes);
    }

    @Test
    void unaBusquedaSinCoincidenciasNoEsUnError() throws Exception {
        String json = llamar("buscar_interacciones", "{\"texto\":\"zzz sin coincidencias zzz\"}");

        assertThat((Boolean) JsonPath.read(json, "$.result.isError")).isFalse();
        assertThat((Integer) JsonPath.read(json, "$.result.structuredContent.total")).isZero();
        assertThat((String) JsonPath.read(json, "$.result.structuredContent.mensaje"))
                .startsWith("No hay interacciones en GLOBO que coincidan");
    }

    @Test
    void elReporteTieneElMismoEsquemaQueElChatbotYLasMismasCifrasQueElPortal() throws Exception {
        String lista = enviar("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");
        Map<String, Object> esquema = JsonPath.read(lista, "$.result.tools[2].inputSchema");
        Map<String, Object> delChatbot = JsonPath.read(portal("/api/reportes/herramienta"), "$.input_schema");
        assertThat(esquema).isEqualTo(delChatbot);

        String portal = portal("/api/reportes?agrupacion=estado&cruce=administracion&medida=valorTotal&pais=ESPAÑA");
        String json = llamar("armar_reporte",
                "{\"agrupacion\":\"estado\",\"cruce\":\"administracion\",\"medida\":\"valorTotal\",\"pais\":\"ESPAÑA\"}");

        assertThat((Boolean) JsonPath.read(json, "$.result.isError")).isFalse();
        Map<String, Object> reporte = JsonPath.read(json, "$.result.structuredContent");
        Map<String, Object> delPortal = JsonPath.read(portal, "$");
        assertThat(reporte.get("filas")).isNotEqualTo(List.of()).isEqualTo(delPortal.get("filas"));
        assertThat(reporte.get("columnas")).isEqualTo(delPortal.get("columnas"));
        assertThat(reporte.get("grafica")).isEqualTo(delPortal.get("grafica"));
        assertThat(reporte.get("enlace")).isEqualTo("http://localhost:4200" + delPortal.get("enlace"));
        assertThat((String) reporte.get("enlace")).startsWith("http://localhost:4200/reportes?agrupacion=estado");
    }

    @Test
    void unReporteInvalidoDevuelveLosMismosErroresQueElPortal() throws Exception {
        String portal = mvc.perform(get("/api/reportes?agrupacion=color&medida=interacciones"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<String> errores = errores(llamar("armar_reporte", "{\"agrupacion\":\"color\",\"medida\":\"interacciones\"}"));

        assertThat(errores).isNotEmpty().isEqualTo(JsonPath.read(portal, "$.errores"));
        assertThat(errores(llamar("armar_reporte", "{}"))).contains("Falta la agrupación.", "Falta la medida.");
    }

    List<String> errores(String json) {
        assertThat((Boolean) JsonPath.read(json, "$.result.isError")).isTrue();
        return JsonPath.read(json, "$.result.structuredContent.errores");
    }
}
