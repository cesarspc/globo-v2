package globo;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import globo.interno.ProveedorDeTasas;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Área interna: registro de una interacción con sus datos básicos (requiere el token del usuario mock). */
@SpringBootTest
@AutoConfigureMockMvc
class RegistroDeInteraccionesTest {

    static final String ANIO = String.valueOf(LocalDate.now().getYear());

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    /** Las fuentes públicas de tasas se simulan: las pruebas no dependen de internet ni de la TRM real. */
    @MockitoBean
    ProveedorDeTasas proveedor;

    @BeforeEach
    void tasasDeHoy() {
        when(proveedor.trmDelDolar(any())).thenReturn(new BigDecimal("4000.50"));
        when(proveedor.dolaresPorEuro()).thenReturn(new BigDecimal("1.10"));
    }

    String token() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andReturn().getResponse().getContentAsString(UTF_8);
        return JsonPath.read(respuesta, "$.token");
    }

    int idDe(String tabla, String nombre) {
        return jdbc.sql("SELECT id FROM " + tabla + " WHERE nombre = :n").param("n", nombre)
                .query(Integer.class).single();
    }

    int cuantasInteracciones() {
        return jdbc.sql("SELECT COUNT(*) FROM interaccion").query(Integer.class).single();
    }

    static String texto(String valor) {
        return valor == null ? "null" : "\"" + valor + "\"";
    }

    String cuerpo(String nombre, String tipoAccion, String tipoColaboracion, String estado, String inicio, String fin,
                  Integer aliadoId, Integer entidadId) {
        return "{\"nombre\":" + texto(nombre) + ",\"descripcion\":\"Descripción de prueba\",\"tipoAccion\":"
                + texto(tipoAccion) + ",\"tipoColaboracion\":" + texto(tipoColaboracion)
                + ",\"esAplicacion\":true,\"estado\":" + texto(estado) + ",\"fechaInicio\":" + texto(inicio)
                + ",\"fechaFinalizacion\":" + texto(fin) + ",\"aliadoId\":" + aliadoId + ",\"entidadId\":" + entidadId
                + "}";
    }

    String cuerpoValido() {
        return cuerpo("Intercambio de prueba", "MISION", "ALIANZAS", "VIGENTE", "2026-12-01", "2026-12-15",
                idDe("aliado", "Air Canade"), idDe("entidad", "Instituto Distrital de Turismo"));
    }

    ResultActions registrar(String cuerpo) throws Exception {
        return mvc.perform(post("/api/interno/interacciones")
                .header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo.getBytes(UTF_8)));
    }

    String contenido(ResultActions resultado) throws Exception {
        return resultado.andReturn().getResponse().getContentAsString(UTF_8);
    }

    @Test
    @Transactional
    void registraUnaInteraccionConLosDatosBasicosYDevuelveSuCodigoNuevo() throws Exception {
        ResultActions resultado = registrar(cuerpoValido()).andExpect(status().isCreated());

        String codigo = JsonPath.read(contenido(resultado), "$.codigo");
        assertThat(codigo).matches("^" + ANIO + "-\\d{4}$");
        assertThat(jdbc.sql("SELECT actor FROM auditoria_cambio WHERE recurso='INTERACCION' AND referencia=:codigo")
                .param("codigo", codigo).query(String.class).single()).isEqualTo("servidor.demo");
    }

    @Test
    @Transactional
    void generaCodigosConsecutivosDentroDelAnio() throws Exception {
        String primero = JsonPath.read(contenido(registrar(cuerpoValido())), "$.codigo");
        String segundo = JsonPath.read(contenido(registrar(cuerpoValido())), "$.codigo");

        assertThat(segundo.substring(0, 4)).isEqualTo(ANIO);
        assertThat(Integer.parseInt(segundo.substring(5))).isEqualTo(Integer.parseInt(primero.substring(5)) + 1);
    }

    @Test
    @Transactional
    void laInteraccionRegistradaApareceEnLaListaPublicaConSuAliadoYSuEntidad() throws Exception {
        String codigo = JsonPath.read(contenido(registrar(cuerpoValido())), "$.codigo");

        // La lista pública se consulta sin token.
        String lista = mvc.perform(get("/api/interacciones"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);
        List<Map<String, Object>> encontradas = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')]");

        assertThat(encontradas).hasSize(1);
        Map<String, Object> interaccion = encontradas.get(0);
        assertThat(interaccion)
                .containsEntry("nombre", "Intercambio de prueba")
                .containsEntry("descripcion", "Descripción de prueba")
                .containsEntry("tipoAccion", "MISION")
                .containsEntry("tipoColaboracion", "ALIANZAS")
                .containsEntry("esAplicacion", true)
                .containsEntry("estado", "VIGENTE")
                .containsEntry("fechaInicio", "2026-12-01")
                .containsEntry("fechaFinalizacion", "2026-12-15")
                .containsEntry("fechaRegistro", LocalDate.now().toString())
                .containsEntry("responsable", "Enlace distrital")
                .containsEntry("acompanamientoCdri", false);
        List<Map<String, Object>> aliados = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')].aliados[*]");
        List<Map<String, Object>> entidades = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')].entidades[*]");
        assertThat(aliados).extracting(a -> a.get("nombre")).containsExactly("Air Canade");
        assertThat(entidades).extracting(e -> e.get("nombre")).containsExactly("Instituto Distrital de Turismo");
    }

    @Test
    @Transactional
    void publicaElEnlaceOpcionalDeUnaConvocatoriaYRechazaEsquemasDistintosDeHttp() throws Exception {
        String datos = cuerpoValido();
        String sinCierre = datos.substring(0, datos.length() - 1);
        registrar(sinCierre + ",\"enlacePostulacion\":\"javascript:alert(1)\"}")
                .andExpect(status().isBadRequest());
        String enlace = "https://example.org/convocatorias/curso";
        String codigo = JsonPath.read(contenido(registrar(sinCierre + ",\"enlacePostulacion\":\""
                + enlace + "\"}").andExpect(status().isCreated())), "$.codigo");
        String lista = mvc.perform(get("/api/interacciones?esAplicacion=true&estado=VIGENTE"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(UTF_8);
        List<String> enlaces = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')].enlacePostulacion");
        assertThat(enlaces).containsExactly(enlace);
    }

    @Test
    @Transactional
    void rechazaCon400LosCamposObligatoriosVaciosConMensajesEnEspanolYNoGuardaNada() throws Exception {
        int antes = cuantasInteracciones();

        ResultActions resultado = registrar("{}").andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactlyInAnyOrder(
                "El nombre es obligatorio",
                "El tipo de acción es obligatorio",
                "El tipo de colaboración es obligatorio",
                "El estado es obligatorio",
                "La fecha de inicio es obligatoria",
                "El aliado es obligatorio",
                "La entidad es obligatoria");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    @Transactional
    void rechazaCon400UnaFechaDeFinalizacionAnteriorALaDeInicio() throws Exception {
        int antes = cuantasInteracciones();
        String cuerpo = cuerpo("Intercambio de prueba", "MISION", "ALIANZAS", "VIGENTE", "2026-06-10", "2026-06-01",
                idDe("aliado", "Air Canade"), idDe("entidad", "Instituto Distrital de Turismo"));

        ResultActions resultado = registrar(cuerpo).andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactly("La fecha de finalización no puede ser anterior a la de inicio");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    @Transactional
    void rechazaCon400ValoresFueraDeLasOpcionesOUnAliadoOUnaEntidadQueNoExisten() throws Exception {
        int antes = cuantasInteracciones();
        String cuerpo = cuerpo("Intercambio de prueba", "INVENTADA", "OTRA", "QUIZAS", "2026-12-01", null, 999999, 999999);

        ResultActions resultado = registrar(cuerpo).andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactlyInAnyOrder(
                "El tipo de acción no es una opción válida",
                "El tipo de colaboración no es una opción válida",
                "El estado no es una opción válida",
                "El aliado elegido no existe",
                "La entidad elegida no existe");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    void noDejaRegistrarNiPedirLasOpcionesSinToken() throws Exception {
        mvc.perform(post("/api/interno/interacciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoValido().getBytes(UTF_8)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/interno/opciones-interaccion")).andExpect(status().isUnauthorized());
    }

    @Test
    void entregaLasOpcionesDelFormulario() throws Exception {
        String json = mvc.perform(get("/api/interno/opciones-interaccion").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);

        // Catálogos de DESIGN.md.
        List<String> tiposAccion = JsonPath.read(json, "$.tiposAccion");
        assertThat(tiposAccion).containsExactly("DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO", "COOPERACION INTERNACIONAL",
                "MISION", "COOPERACION COL-COL");
        List<String> tiposColaboracion = JsonPath.read(json, "$.tiposColaboracion");
        assertThat(tiposColaboracion).containsExactly("EVENTO/CAMPAÑA", "ALIANZAS",
                "BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO", "ASISTENCIA TECNICA", "CURSO/CAPACITACION",
                "CONVENIO DE COOPERACION", "PREMIO", "PUBLICACION", "DONACION");
        List<String> estados = JsonPath.read(json, "$.estados");
        assertThat(estados).containsExactly("VIGENTE", "TERMINADO", "PROPUESTA APLICACION REU INTRODUCCION",
                "NO ACEPTADO");
        // Los 47 aliados y las 22 entidades de los datos mock.
        List<Object> aliados = JsonPath.read(json, "$.aliados[*]");
        List<Object> entidades = JsonPath.read(json, "$.entidades[*]");
        assertThat(aliados).hasSize(47);
        assertThat(entidades).hasSize(22);
        List<Map<String, Object>> aire = JsonPath.read(json, "$.aliados[?(@.nombre == 'Air Canade')]");
        assertThat(aire).hasSize(1);
        assertThat(aire.get(0)).containsEntry("id", idDe("aliado", "Air Canade"));
    }

    // ── #4b: instrumento, formalización, reembolsable, acompañamiento de la CDRI y comentarios ──────────────────

    /** El cuerpo básico más los cinco datos adicionales. */
    String cuerpoCompleto() {
        return cuerpoValido().replaceFirst("}$", ",\"tipoInstrumento\":\"Convenio\","
                + "\"formalizacionLegal\":\"CON FORMALIZACION\",\"reembolsable\":\"Si\","
                + "\"acompanamientoCdri\":true,\"comentarios\":\"Comentarios de prueba\"}");
    }

    /** La interacción como la ve el público: se consulta la lista sin token. */
    Map<String, Object> enLaListaPublica(String codigo) throws Exception {
        String lista = mvc.perform(get("/api/interacciones"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);
        List<Map<String, Object>> encontradas = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')]");
        assertThat(encontradas).hasSize(1);
        return encontradas.get(0);
    }

    @Test
    @Transactional
    void guardaElInstrumentoLaFormalizacionElReembolsableElAcompanamientoDeLaCdriYLosComentarios() throws Exception {
        String codigo = JsonPath.read(contenido(registrar(cuerpoCompleto()).andExpect(status().isCreated())), "$.codigo");

        assertThat(enLaListaPublica(codigo))
                .containsEntry("tipoInstrumento", "Convenio")
                .containsEntry("formalizacionLegal", "CON FORMALIZACION")
                .containsEntry("reembolsable", "Si")
                .containsEntry("acompanamientoCdri", true)
                .containsEntry("comentarios", "Comentarios de prueba");
    }

    @Test
    @Transactional
    void usaLosValoresPorDefectoCuandoEsosDatosNoLlegan() throws Exception {
        String codigo = JsonPath.read(contenido(registrar(cuerpoValido()).andExpect(status().isCreated())), "$.codigo");

        assertThat(enLaListaPublica(codigo))
                .containsEntry("tipoInstrumento", "Sin tipo de instrumento")
                .containsEntry("formalizacionLegal", "NO ES NECESARIA")
                .containsEntry("reembolsable", "N/A")
                .containsEntry("acompanamientoCdri", false)
                .containsEntry("comentarios", null);
    }

    @Test
    @Transactional
    void rechazaCon400UnInstrumentoUnaFormalizacionOUnReembolsableFueraDeLasOpcionesYNoGuardaNada() throws Exception {
        int antes = cuantasInteracciones();
        String cuerpo = cuerpoValido().replaceFirst("}$", ",\"tipoInstrumento\":\"OTRO\","
                + "\"formalizacionLegal\":\"QUIZAS\",\"reembolsable\":\"TAL VEZ\"}");

        ResultActions resultado = registrar(cuerpo).andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactlyInAnyOrder(
                "El tipo de instrumento no es una opción válida",
                "La formalización legal no es una opción válida",
                "El valor de reembolsable no es una opción válida");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    void entregaLasOpcionesDeInstrumentoFormalizacionYReembolsableYSusValoresPorDefecto() throws Exception {
        String json = mvc.perform(get("/api/interno/opciones-interaccion").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);

        // Catálogos de DESIGN.md.
        List<String> instrumentos = JsonPath.read(json, "$.tiposInstrumento");
        assertThat(instrumentos).containsExactly("Sin tipo de instrumento", "Memorando de Entendimiento",
                "Carta o Memorando de intención", "Convenio", "Acuerdo", "Protocolo");
        List<String> formalizaciones = JsonPath.read(json, "$.formalizaciones");
        assertThat(formalizaciones).containsExactly("NO ES NECESARIA", "CON FORMALIZACION", "SIN FORMALIZACION",
                "EN TRAMITE");
        List<String> reembolsables = JsonPath.read(json, "$.reembolsables");
        assertThat(reembolsables).containsExactly("N/A", "Si", "No");
        Map<String, Object> porDefecto = JsonPath.read(json, "$.porDefecto");
        assertThat(porDefecto).containsOnly(
                Map.entry("tipoInstrumento", "Sin tipo de instrumento"),
                Map.entry("formalizacionLegal", "NO ES NECESARIA"),
                Map.entry("reembolsable", "N/A"));
    }

    // ── #4c: aporte del aliado y contrapartida, con su moneda, su equivalente en pesos y el valor total ──────────

    String conAportes(String extras) {
        return cuerpoValido().replaceFirst("}$", "," + extras + "}");
    }

    static double numero(Map<String, Object> interaccion, String clave) {
        return ((Number) interaccion.get(clave)).doubleValue();
    }

    @Test
    @Transactional
    void guardaElAporteDelAliadoYLaContrapartidaYLaListaPublicaLosMuestraConElValorTotal() throws Exception {
        String cuerpo = conAportes("\"valorAporteAliado\":25000,\"monedaAporteAliado\":\"USD DOLAR AMERICANO\","
                + "\"valorContrapartida\":50000000,\"monedaContrapartida\":\"PESO COLOMBIANO\"");
        String codigo = JsonPath.read(contenido(registrar(cuerpo).andExpect(status().isCreated())), "$.codigo");

        Map<String, Object> interaccion = enLaListaPublica(codigo);

        assertThat(numero(interaccion, "valorAporteAliado")).isEqualTo(25000d);
        assertThat(interaccion).containsEntry("monedaAporteAliado", "USD DOLAR AMERICANO");
        // 25.000 USD x 4.000,50 de TRM.
        assertThat(numero(interaccion, "valorAporteAliadoCop")).isEqualTo(100_012_500d);
        assertThat(numero(interaccion, "valorContrapartida")).isEqualTo(50_000_000d);
        assertThat(interaccion).containsEntry("monedaContrapartida", "PESO COLOMBIANO");
        assertThat(numero(interaccion, "valorContrapartidaCop")).isEqualTo(50_000_000d);
        // Total = equivalente del aporte del aliado + equivalente de la contrapartida.
        assertThat(numero(interaccion, "valorTotal")).isEqualTo(150_012_500d);
    }

    @Test
    @Transactional
    void unAporteEnPesosUsaSuMismoValorComoEquivalente() throws Exception {
        String cuerpo = conAportes("\"valorAporteAliado\":320000000,\"monedaAporteAliado\":\"PESO COLOMBIANO\"");
        String codigo = JsonPath.read(contenido(registrar(cuerpo).andExpect(status().isCreated())), "$.codigo");

        Map<String, Object> interaccion = enLaListaPublica(codigo);

        assertThat(numero(interaccion, "valorAporteAliado")).isEqualTo(320_000_000d);
        assertThat(numero(interaccion, "valorAporteAliadoCop")).isEqualTo(320_000_000d);
        assertThat(numero(interaccion, "valorTotal")).isEqualTo(320_000_000d);
        // Con pesos no hace falta consultar ninguna tasa.
        verifyNoInteractions(proveedor);
    }

    @Test
    @Transactional
    void sinAportesSeRegistraIgualConLosAportesVaciosYValorTotalCero() throws Exception {
        String codigo = JsonPath.read(contenido(registrar(cuerpoValido()).andExpect(status().isCreated())), "$.codigo");

        Map<String, Object> interaccion = enLaListaPublica(codigo);

        assertThat(interaccion)
                .containsEntry("valorAporteAliado", null)
                .containsEntry("monedaAporteAliado", null)
                .containsEntry("valorAporteAliadoCop", null)
                .containsEntry("valorContrapartida", null)
                .containsEntry("monedaContrapartida", null)
                .containsEntry("valorContrapartidaCop", null);
        assertThat(numero(interaccion, "valorTotal")).isEqualTo(0d);
    }

    @Test
    @Transactional
    void rechazaCon400UnAporteIncompletoUnValorQueNoSeaMayorQueCeroOUnaMonedaFueraDeLasOpciones() throws Exception {
        int antes = cuantasInteracciones();
        // Cada caso: los datos del aporte que llegan y el único mensaje que debe devolver el servidor.
        Map<String, String> casos = new java.util.LinkedHashMap<>();
        casos.put("\"valorAporteAliado\":1000", "El aporte del aliado necesita su valor y su moneda");
        casos.put("\"monedaAporteAliado\":\"EURO\"", "El aporte del aliado necesita su valor y su moneda");
        casos.put("\"valorAporteAliado\":0,\"monedaAporteAliado\":\"EURO\"",
                "El valor del aporte del aliado debe ser mayor que cero");
        casos.put("\"valorAporteAliado\":1000,\"monedaAporteAliado\":\"BITCOIN\"",
                "La moneda del aporte del aliado no es una opción válida");
        casos.put("\"valorContrapartida\":1000", "La contrapartida necesita su valor y su moneda");
        casos.put("\"valorContrapartida\":-1,\"monedaContrapartida\":\"PESO COLOMBIANO\"",
                "El valor de la contrapartida debe ser mayor que cero");
        casos.put("\"valorContrapartida\":1000,\"monedaContrapartida\":\"BITCOIN\"",
                "La moneda de la contrapartida no es una opción válida");

        for (Map.Entry<String, String> caso : casos.entrySet()) {
            ResultActions resultado = registrar(conAportes(caso.getKey())).andExpect(status().isBadRequest());

            List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
            assertThat(errores).as(caso.getKey()).containsExactly(caso.getValue());
        }
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    void entregaLasMonedasEntreLasOpcionesDelFormulario() throws Exception {
        String json = mvc.perform(get("/api/interno/opciones-interaccion").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);

        List<String> monedas = JsonPath.read(json, "$.monedas");
        assertThat(monedas).containsExactly("USD DOLAR AMERICANO", "EURO", "PESO COLOMBIANO");
        String monedaLocal = JsonPath.read(json, "$.monedaLocal");
        assertThat(monedaLocal).isEqualTo("PESO COLOMBIANO");
    }

    // ── TRM: el equivalente en pesos se calcula con la tasa del día ──────────────────────────────────────────────

    String registrarYObtenerCodigo(String cuerpo) throws Exception {
        return JsonPath.read(contenido(registrar(cuerpo).andExpect(status().isCreated())), "$.codigo");
    }

    @Test
    @Transactional
    void unAporteEnDolaresSeConvierteConLaTrmDeHoy() throws Exception {
        String codigo = registrarYObtenerCodigo(
                conAportes("\"valorAporteAliado\":1000,\"monedaAporteAliado\":\"USD DOLAR AMERICANO\""));

        verify(proveedor).trmDelDolar(LocalDate.now());
        // 1.000 USD x 4.000,50 de TRM.
        assertThat(numero(enLaListaPublica(codigo), "valorAporteAliadoCop")).isEqualTo(4_000_500d);
    }

    @Test
    @Transactional
    void unAporteEnEurosSeConvierteConLaTasaEuroDolarPorLaTrmDeHoy() throws Exception {
        String codigo = registrarYObtenerCodigo(
                conAportes("\"valorAporteAliado\":1000,\"monedaAporteAliado\":\"EURO\""));

        Map<String, Object> interaccion = enLaListaPublica(codigo);

        // 1.000 EUR x 1,10 USD por euro x 4.000,50 de TRM.
        assertThat(numero(interaccion, "valorAporteAliadoCop")).isEqualTo(4_400_550d);
        assertThat(numero(interaccion, "valorTotal")).isEqualTo(4_400_550d);
    }

    @Test
    @Transactional
    void siFallaLaConsultaDeLaTrmUsaLaUltimaTasaGuardada() throws Exception {
        // La primera vez la consulta funciona y la tasa queda guardada.
        registrarYObtenerCodigo(conAportes("\"valorAporteAliado\":1000,\"monedaAporteAliado\":\"USD DOLAR AMERICANO\""));
        when(proveedor.trmDelDolar(any())).thenThrow(new IllegalStateException("sin conexión"));

        String codigo = registrarYObtenerCodigo(
                conAportes("\"valorAporteAliado\":2000,\"monedaAporteAliado\":\"USD DOLAR AMERICANO\""));

        // 2.000 USD x 4.000,50 de la última TRM guardada.
        assertThat(numero(enLaListaPublica(codigo), "valorAporteAliadoCop")).isEqualTo(8_001_000d);
    }

    @Test
    @Transactional
    void siFallaLaConsultaYNoHayTasaGuardadaRechazaCon503YUnMensajeEnEspanolYNoGuardaNada() throws Exception {
        jdbc.sql("DELETE FROM tasa_de_cambio").update();
        when(proveedor.trmDelDolar(any())).thenThrow(new IllegalStateException("sin conexión"));
        int antes = cuantasInteracciones();

        ResultActions resultado = registrar(
                conAportes("\"valorAporteAliado\":1000,\"monedaAporteAliado\":\"USD DOLAR AMERICANO\""))
                .andExpect(status().isServiceUnavailable());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactly("No se pudo consultar la TRM de hoy. Intente de nuevo más tarde");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    // ── #4d: alineación con el plan de desarrollo ────────────────────────────────────────────────────────────────

    String conPlan(String extras) {
        return cuerpoValido().replaceFirst("}$", "," + extras + "}");
    }

    @Test
    @Transactional
    void guardaElObjetivoLaEstrategiaLaPoliticaPublicaElProgramaYElOdsYLaListaPublicaLosMuestra() throws Exception {
        String cuerpo = conPlan("\"objetivoPdd\":\"2. Bogotá confía en su bien-estar\","
                + "\"estrategiaPd\":\"¡Bogotá, una ciudad saludable con bien-estar!\","
                + "\"politicaPublica\":\"Mujeres\","
                + "\"programa\":\"2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural\","
                + "\"ods\":\"3. Salud y Bienestar\"");
        String codigo = registrarYObtenerCodigo(cuerpo);

        assertThat(enLaListaPublica(codigo))
                .containsEntry("objetivoPdd", "2. Bogotá confía en su bien-estar")
                .containsEntry("estrategiaPd", "¡Bogotá, una ciudad saludable con bien-estar!")
                .containsEntry("politicaPublica", "Mujeres")
                .containsEntry("programa", "2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural")
                .containsEntry("ods", "3. Salud y Bienestar");
    }

    @Test
    @Transactional
    void usaLosValoresPorDefectoCuandoEsosCincoDatosNoLlegan() throws Exception {
        String codigo = registrarYObtenerCodigo(cuerpoValido());

        assertThat(enLaListaPublica(codigo))
                .containsEntry("objetivoPdd", "3. Bogotá confía en su potencial")
                .containsEntry("estrategiaPd", "Estrategia de Internacionalización")
                .containsEntry("politicaPublica", "No aplica")
                .containsEntry("programa", "3.22. Bogotá, una ciudad de puertas abiertas al mundo")
                .containsEntry("ods", "17. Alianzas para lograr los objetivos");
    }

    @Test
    @Transactional
    void rechazaCon400UnObjetivoUnaPoliticaUnProgramaOUnOdsFueraDeLasOpcionesYNoGuardaNada() throws Exception {
        int antes = cuantasInteracciones();
        String cuerpo = conPlan("\"objetivoPdd\":\"9. Inventado\",\"estrategiaPd\":\"Inventada\","
                + "\"politicaPublica\":\"Inventada\",\"programa\":\"99.99 Inventado\",\"ods\":\"99. Inventado\"");

        ResultActions resultado = registrar(cuerpo).andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactlyInAnyOrder(
                "El objetivo no es una opción válida",
                "La estrategia no es una opción válida",
                "La política pública no es una opción válida",
                "El programa no es una opción válida",
                "El ODS no es una opción válida");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    @Transactional
    void rechazaCon400UnaEstrategiaQueNoEsDelObjetivoElegidoYNoGuardaNada() throws Exception {
        int antes = cuantasInteracciones();
        // "Estrategia de Internacionalización" es del objetivo 3, no del 1.
        String cuerpo = conPlan("\"objetivoPdd\":\"1. Bogotá avanza en su seguridad\","
                + "\"estrategiaPd\":\"Estrategia de Internacionalización\"");

        ResultActions resultado = registrar(cuerpo).andExpect(status().isBadRequest());

        List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
        assertThat(errores).containsExactly("La estrategia no corresponde al objetivo elegido");
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    void entregaLasListasDelPlanConLasEstrategiasDentroDeCadaObjetivoYSusValoresPorDefecto() throws Exception {
        String json = mvc.perform(get("/api/interno/opciones-interaccion").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);

        List<String> objetivos = JsonPath.read(json, "$.objetivos[*].nombre");
        assertThat(objetivos).containsExactly("1. Bogotá avanza en su seguridad", "2. Bogotá confía en su bien-estar",
                "3. Bogotá confía en su potencial", "4. Bogotá ordena su territorio y avanza en su acción climática",
                "5. Bogotá confía en su gobierno");
        List<String> delTercero = JsonPath.read(json,
                "$.objetivos[?(@.nombre == '3. Bogotá confía en su potencial')].estrategias[*]");
        assertThat(delTercero).containsExactly("Estrategia de Internacionalización",
                "La educación como derecho y pilar de desarrollo para el presente y el futuro",
                "Transformación digital y la innovación, como motor de desarrollo económico y social de Bogotá");
        // Las cantidades del reporte: 13 estrategias, 29 políticas y 22 programas; y los 17 ODS.
        List<Object> estrategias = JsonPath.read(json, "$.objetivos[*].estrategias[*]");
        List<Object> politicas = JsonPath.read(json, "$.politicas");
        List<Object> programas = JsonPath.read(json, "$.programas");
        List<String> ods = JsonPath.read(json, "$.ods");
        assertThat(estrategias).hasSize(13);
        assertThat(politicas).hasSize(29);
        assertThat(programas).hasSize(22);
        assertThat(ods).hasSize(17);
        assertThat(ods.get(0)).isEqualTo("1. Fin de la pobreza");
        assertThat(ods.get(16)).isEqualTo("17. Alianzas para lograr los objetivos");
        Map<String, Object> porDefecto = JsonPath.read(json, "$.planPorDefecto");
        assertThat(porDefecto).containsOnly(
                Map.entry("objetivoPdd", "3. Bogotá confía en su potencial"),
                Map.entry("estrategiaPd", "Estrategia de Internacionalización"),
                Map.entry("politicaPublica", "No aplica"),
                Map.entry("programa", "3.22. Bogotá, una ciudad de puertas abiertas al mundo"),
                Map.entry("ods", "17. Alianzas para lograr los objetivos"));
    }

    // ── #4e: hasta tres aliados y tres entidades ─────────────────────────────────────────────────────────────────

    /** Un cuerpo con los aliados y las entidades indicados (los que sean null no se envían). */
    String conGrupos(Integer aliado, Integer aliadoDos, Integer aliadoTres, Integer entidad, Integer entidadDos,
                     Integer entidadTres) {
        String base = cuerpo("Intercambio de prueba", "MISION", "ALIANZAS", "VIGENTE", "2026-12-01", "2026-12-15",
                aliado, entidad);
        StringBuilder extras = new StringBuilder();
        if (aliadoDos != null) extras.append(",\"aliadoDosId\":").append(aliadoDos);
        if (aliadoTres != null) extras.append(",\"aliadoTresId\":").append(aliadoTres);
        if (entidadDos != null) extras.append(",\"entidadDosId\":").append(entidadDos);
        if (entidadTres != null) extras.append(",\"entidadTresId\":").append(entidadTres);
        return base.replaceFirst("}$", extras + "}");
    }

    @Test
    @Transactional
    void guardaVariosAliadosYEntidadesEnElOrdenElegidoYLaListaPublicaLosMuestraEnEseOrden() throws Exception {
        // Elegidos en un orden que no es alfabético, para comprobar que se respeta lo elegido.
        String cuerpo = conGrupos(idDe("aliado", "Corporación ACDI VOCA"), idDe("aliado", "Air Canade"),
                idDe("aliado", "BID Fondo Interamericano de Progreso"),
                idDe("entidad", "Instituto Distrital de Turismo"), idDe("entidad", "Secretaría Distrital de Ambiente"),
                null);
        String codigo = registrarYObtenerCodigo(cuerpo);

        String lista = mvc.perform(get("/api/interacciones"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);
        List<String> aliados = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')].aliados[*].nombre");
        List<String> entidades = JsonPath.read(lista, "$[?(@.codigo == '" + codigo + "')].entidades[*].nombre");

        assertThat(aliados).containsExactly("Corporación ACDI VOCA", "Air Canade", "BID Fondo Interamericano de Progreso");
        assertThat(entidades).containsExactly("Instituto Distrital de Turismo", "Secretaría Distrital de Ambiente");
    }

    /** Cada caso: un cuerpo y el único mensaje que debe devolver el servidor. */
    void comprobarQueSeRechaza(List<Map.Entry<String, String>> casos) throws Exception {
        int antes = cuantasInteracciones();
        for (Map.Entry<String, String> caso : casos) {
            ResultActions resultado = registrar(caso.getKey()).andExpect(status().isBadRequest());

            List<String> errores = JsonPath.read(contenido(resultado), "$.errores");
            assertThat(errores).as(caso.getKey()).containsExactly(caso.getValue());
        }
        assertThat(cuantasInteracciones()).isEqualTo(antes);
    }

    @Test
    @Transactional
    void rechazaCon400UnAliadoOUnaEntidadRepetidosYNoGuardaNada() throws Exception {
        int a = idDe("aliado", "Air Canade"), b = idDe("aliado", "Corporación ACDI VOCA");
        int x = idDe("entidad", "Instituto Distrital de Turismo"), y = idDe("entidad", "Secretaría Distrital de Ambiente");

        comprobarQueSeRechaza(List.of(
                Map.entry(conGrupos(a, a, null, x, null, null), "El segundo aliado no puede repetir a otro de la interacción"),
                Map.entry(conGrupos(a, b, a, x, null, null), "El tercer aliado no puede repetir a otro de la interacción"),
                Map.entry(conGrupos(a, b, b, x, null, null), "El tercer aliado no puede repetir a otro de la interacción"),
                Map.entry(conGrupos(a, null, null, x, x, null), "La segunda entidad no puede repetir a otra de la interacción"),
                Map.entry(conGrupos(a, null, null, x, y, x), "La tercera entidad no puede repetir a otra de la interacción"),
                Map.entry(conGrupos(a, null, null, x, y, y), "La tercera entidad no puede repetir a otra de la interacción")));
    }

    @Test
    @Transactional
    void rechazaCon400UnSegundoOUnTercerAliadoOEntidadQueNoExistenYNoGuardaNada() throws Exception {
        int a = idDe("aliado", "Air Canade"), b = idDe("aliado", "Corporación ACDI VOCA");
        int x = idDe("entidad", "Instituto Distrital de Turismo"), y = idDe("entidad", "Secretaría Distrital de Ambiente");

        comprobarQueSeRechaza(List.of(
                Map.entry(conGrupos(a, 999999, null, x, null, null), "El segundo aliado elegido no existe"),
                Map.entry(conGrupos(a, b, 999999, x, null, null), "El tercer aliado elegido no existe"),
                Map.entry(conGrupos(a, null, null, x, 999999, null), "La segunda entidad elegida no existe"),
                Map.entry(conGrupos(a, null, null, x, y, 999999), "La tercera entidad elegida no existe")));
    }

    @Test
    @Transactional
    void rechazaCon400UnTercerAliadoOUnaTerceraEntidadElegidosSinElSegundoYNoGuardaNada() throws Exception {
        int a = idDe("aliado", "Air Canade"), b = idDe("aliado", "Corporación ACDI VOCA");
        int x = idDe("entidad", "Instituto Distrital de Turismo"), y = idDe("entidad", "Secretaría Distrital de Ambiente");

        comprobarQueSeRechaza(List.of(
                Map.entry(conGrupos(a, null, b, x, null, null), "Elija el segundo aliado antes del tercero"),
                Map.entry(conGrupos(a, null, null, x, null, y), "Elija la segunda entidad antes de la tercera")));
    }

    // ── #4f: aporte no monetario del aliado y de la entidad ──────────────────────────────────────────────────────

    @Test
    @Transactional
    void guardaElAporteNoMonetarioDelAliadoYDeLaEntidadYLaListaPublicaLosMuestra() throws Exception {
        String cuerpo = cuerpoValido().replaceFirst("}$", ",\"aporteNoMonetarioAliado\":\"Asistencia técnica de dos expertos\","
                + "\"aporteNoMonetarioEntidad\":\"Espacio y logística para el evento\"}");
        String codigo = registrarYObtenerCodigo(cuerpo);

        assertThat(enLaListaPublica(codigo))
                .containsEntry("aporteNoMonetarioAliado", "Asistencia técnica de dos expertos")
                .containsEntry("aporteNoMonetarioEntidad", "Espacio y logística para el evento");
    }

    @Test
    @Transactional
    void sinEsosTextosOConEllosEnBlancoSeRegistraIgualYQuedanVacios() throws Exception {
        String sinTextos = registrarYObtenerCodigo(cuerpoValido());
        String enBlanco = registrarYObtenerCodigo(cuerpoValido().replaceFirst("}$",
                ",\"aporteNoMonetarioAliado\":\"   \",\"aporteNoMonetarioEntidad\":\"\"}"));

        for (String codigo : List.of(sinTextos, enBlanco)) {
            assertThat(enLaListaPublica(codigo))
                    .containsEntry("aporteNoMonetarioAliado", null)
                    .containsEntry("aporteNoMonetarioEntidad", null);
        }
    }

    @Test
    void lasInteraccionesQueYaExistenDevuelvenLosDosCamposVacios() throws Exception {
        // 2024-0001 es una de las 50 interacciones de los datos mock, anteriores a estos campos.
        assertThat(enLaListaPublica("2024-0001"))
                .containsEntry("aporteNoMonetarioAliado", null)
                .containsEntry("aporteNoMonetarioEntidad", null);
    }
}
