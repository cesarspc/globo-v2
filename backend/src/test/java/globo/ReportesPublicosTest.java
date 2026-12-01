package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: el ciudadano arma un reporte (agrupación, medida y filtros), lo ve y descarga sus datos. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportesPublicosTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    MockHttpServletResponse pedir(String... parametros) throws Exception {
        MockHttpServletRequestBuilder peticion = get("/api/reportes");
        for (int i = 0; i < parametros.length; i += 2) {
            peticion.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(peticion).andReturn().getResponse();
    }

    String reporte(String... parametros) throws Exception {
        MockHttpServletResponse respuesta = pedir(parametros);
        assertThat(respuesta.getStatus()).isEqualTo(200);
        return respuesta.getContentAsString(StandardCharsets.UTF_8);
    }

    static List<String> grupos(String json) {
        return JsonPath.read(json, "$.filas[*].grupo");
    }

    @Test
    void lasGraficasCompartenCifrasYValidanSuCompatibilidad() throws Exception {
        String linea = reporte("grafica", "lineas");
        assertThat(JsonPath.<String>read(linea, "$.grafica")).isEqualTo("lineas");
        assertThat(JsonPath.<String>read(linea, "$.enlace")).contains("grafica=lineas");
        assertThat(valores(linea)).isEqualTo(valores(reporte()));
        assertThat(JsonPath.<String>read(reporte("agrupacion", "estado", "grafica", "rosca"), "$.grafica"))
                .isEqualTo("rosca");
        String incompatible = reporte("agrupacion", "pais", "grafica", "rosca");
        assertThat(JsonPath.<String>read(incompatible, "$.grafica")).isEqualTo("barras-horizontales");
        assertThat(JsonPath.<List<String>>read(incompatible, "$.graficasDisponibles")).doesNotContain("rosca", "lineas");
        assertThat(pedir("grafica", "inexistente").getStatus()).isEqualTo(400);
    }

    static List<Long> valores(String json) {
        List<Number> numeros = JsonPath.read(json, "$.filas[*].valores[0]");
        return numeros.stream().map(Number::longValue).toList();
    }

    void insertarInteraccion(String codigo, String estado, String ods, String valorTotal) {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio, ods, valor_total) "
                        + "VALUES (:c, DATE '2030-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', 'Del reporte', "
                        + "0, :e, DATE '2030-03-01', :o, :v)")
                .param("c", codigo).param("e", estado).param("o", ods)
                .param("v", valorTotal == null ? null : new java.math.BigDecimal(valorTotal)).update();
    }

    void insertarEntidad(String nombre, String sector) {
        jdbc.sql("INSERT INTO entidad (nombre, sector) VALUES (:n, :s)").param("n", nombre).param("s", sector).update();
    }

    void insertarAliado(String nombre, String pais) {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES (:n, :p, 'EMPRESA')")
                .param("n", nombre).param("p", pais).update();
    }

    void vincularEntidad(String codigo, String entidad, int orden) {
        jdbc.sql("INSERT INTO interaccion_entidad (interaccion_id, entidad_id, orden) SELECT i.id, e.id, :o "
                        + "FROM interaccion i, entidad e WHERE i.codigo = :c AND e.nombre = :n")
                .param("o", orden).param("c", codigo).param("n", entidad).update();
    }

    void vincularAliado(String codigo, String aliado, int orden) {
        jdbc.sql("INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, :o "
                        + "FROM interaccion i, aliado a WHERE i.codigo = :c AND a.nombre = :n")
                .param("o", orden).param("c", codigo).param("n", aliado).update();
    }

    /** Tres interacciones de 2030: la primera con dos entidades y dos aliados del mismo país. */
    void insertarEscenario() {
        insertarEntidad("Entidad zz uno", "Sector zz");
        insertarEntidad("Entidad zz dos", "Sector zz");
        insertarAliado("Aliado zz norte", "ISLANDIA");
        insertarAliado("Aliado zz sur", "ISLANDIA");
        insertarAliado("Aliado zz este", "MALTA");

        insertarInteraccion("2099-0001", "VIGENTE", "ODS zz", "1000000.40");
        vincularEntidad("2099-0001", "Entidad zz uno", 1);
        vincularEntidad("2099-0001", "Entidad zz dos", 2);
        vincularAliado("2099-0001", "Aliado zz norte", 1);
        vincularAliado("2099-0001", "Aliado zz sur", 2);

        insertarInteraccion("2099-0002", "TERMINADO", null, "250000.60");
        vincularEntidad("2099-0002", "Entidad zz uno", 1);
        vincularAliado("2099-0002", "Aliado zz este", 1);

        insertarInteraccion("2099-0003", "VIGENTE", "ODS zz", null);
        vincularEntidad("2099-0003", "Entidad zz dos", 1);
        vincularAliado("2099-0003", "Aliado zz este", 1);
    }

    @Test
    void sinElegirNadaCuentaLasInteraccionesPorAnioDeInicio() throws Exception {
        // Sin token. Los mismos valores de las gráficas del resumen con los 50 datos mock.
        String json = reporte();

        assertThat((String) JsonPath.read(json, "$.agrupacion")).isEqualTo("Año de inicio");
        assertThat((String) JsonPath.read(json, "$.medida")).isEqualTo("Interacciones");
        assertThat(grupos(json)).containsExactly("2024", "2025", "2026");
        assertThat(valores(json)).containsExactly(9L, 26L, 15L);
    }

    @Test
    void agrupaPorLaCaracteristicaElegidaDeMayorAMenor() throws Exception {
        String json = reporte("agrupacion", "estado");

        assertThat((String) JsonPath.read(json, "$.agrupacion")).isEqualTo("Estado");
        assertThat(grupos(json)).containsExactly(
                "TERMINADO", "VIGENTE", "PROPUESTA APLICACION REU INTRODUCCION", "NO ACEPTADO");
        assertThat(valores(json)).containsExactly(24L, 16L, 6L, 4L);
    }

    @Test
    void cadaAgrupacionYMedidaOfrecidaFunciona() throws Exception {
        String opciones = mvc.perform(get("/api/reportes/opciones")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        List<String> agrupaciones = JsonPath.read(opciones, "$.agrupaciones[*].clave");
        List<String> medidas = JsonPath.read(opciones, "$.medidas[*].clave");

        for (String agrupacion : agrupaciones) {
            for (String medida : medidas) {
                String json = reporte("agrupacion", agrupacion, "medida", medida);
                assertThat(grupos(json)).as(agrupacion + " " + medida).isNotEmpty();
            }
            for (String cruce : agrupaciones) {
                if (!cruce.equals(agrupacion)) {
                    String json = reporte("agrupacion", agrupacion, "cruce", cruce);
                    assertThat(grupos(json)).as(agrupacion + " por " + cruce).isNotEmpty();
                }
            }
        }
    }

    /** Una interacción de 2017 (TERMINADO) y otra de 2021 (VIGENTE), además de las 50 de 2024 a 2026. */
    void insertarDeAdministracionesPasadas() {
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio) VALUES ('2017-9001', "
                        + "DATE '2017-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', 'De 2017', 0, 'TERMINADO', "
                        + "DATE '2017-05-01')").update();
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, es_aplicacion, estado, fecha_inicio) VALUES ('2021-9001', "
                        + "DATE '2021-01-01', 'Usuario de prueba', 0, 'MISION', 'ALIANZAS', 'De 2021', 0, 'VIGENTE', "
                        + "DATE '2021-12-31')").update();
    }

    @Test
    void agruparPorAdministracionReuneLasInteraccionesDelPeriodoDeGobiernoEnQueEmpezaron() throws Exception {
        // Los 50 datos mock empiezan entre 2024 y 2026: todos son de la administración 2024-2027.
        String json = reporte("agrupacion", "administracion");

        assertThat((String) JsonPath.read(json, "$.agrupacion")).isEqualTo("Administración");
        assertThat(grupos(json)).containsExactly("2024-2027");
        assertThat(valores(json)).containsExactly(50L);
    }

    @Test
    @Transactional
    void lasAdministracionesVanEnOrdenCronologicoYCadaFechaCaeEnSuPeriodo() throws Exception {
        insertarDeAdministracionesPasadas();

        String json = reporte("agrupacion", "administracion");

        assertThat(grupos(json)).containsExactly("2016-2019", "2020-2023", "2024-2027");
        assertThat(valores(json)).containsExactly(1L, 1L, 50L);
    }

    @Test
    @Transactional
    void alCruzarConLaAdministracionHayUnaColumnaPorPeriodoYLasCombinacionesVaciasVanEnCero() throws Exception {
        insertarDeAdministracionesPasadas();

        String json = reporte("agrupacion", "estado", "cruce", "administracion");

        assertThat((String) JsonPath.read(json, "$.cruce")).isEqualTo("Administración");
        List<String> columnas = JsonPath.read(json, "$.columnas");
        assertThat(columnas).containsExactly("2016-2019", "2020-2023", "2024-2027");
        // Mock: TERMINADO 24, VIGENTE 16, PROPUESTA 6 y NO ACEPTADO 4, todos en 2024-2027; más los dos insertados.
        assertThat(grupos(json)).containsExactly(
                "TERMINADO", "VIGENTE", "PROPUESTA APLICACION REU INTRODUCCION", "NO ACEPTADO");
        List<List<Number>> valores = JsonPath.read(json, "$.filas[*].valores");
        assertThat(valores.stream().map(fila -> fila.stream().map(Number::longValue).toList()).toList())
                .containsExactly(List.of(1L, 0L, 24L), List.of(0L, 1L, 16L), List.of(0L, 0L, 6L), List.of(0L, 0L, 4L));
    }

    @Test
    @Transactional
    void alCruzarEntidadConSectorCadaEntidadQuedaSoloEnSuSector() throws Exception {
        insertarEntidad("Entidad zz uno", "Sector zz A");
        insertarEntidad("Entidad zz dos", "Sector zz B");
        insertarInteraccion("2099-0001", "VIGENTE", null, null);
        vincularEntidad("2099-0001", "Entidad zz uno", 1);
        vincularEntidad("2099-0001", "Entidad zz dos", 2);

        String json = reporte("agrupacion", "entidad", "cruce", "sector", "anio", "2030");

        List<String> columnas = JsonPath.read(json, "$.columnas");
        assertThat(columnas).containsExactly("Sector zz A", "Sector zz B");
        // Empates: por nombre.
        assertThat(grupos(json)).containsExactly("Entidad zz dos", "Entidad zz uno");
        List<List<Number>> valores = JsonPath.read(json, "$.filas[*].valores");
        assertThat(valores.stream().map(fila -> fila.stream().map(Number::longValue).toList()).toList())
                .containsExactly(List.of(0L, 1L), List.of(1L, 0L));
    }

    @Test
    void sinCruceHayUnaSolaColumnaConElNombreDeLaMedida() throws Exception {
        String json = reporte("agrupacion", "estado", "medida", "valorTotal");

        assertThat((Object) JsonPath.read(json, "$.cruce")).isNull();
        List<String> columnas = JsonPath.read(json, "$.columnas");
        assertThat(columnas).containsExactly("Valor total (COP)");
    }

    @Test
    void cruzarUnaCaracteristicaConsigoMismaSeRechaza() throws Exception {
        MockHttpServletResponse respuesta = pedir("agrupacion", "sector", "cruce", "sector");

        assertThat(respuesta.getStatus()).isEqualTo(400);
        List<String> errores = JsonPath.read(respuesta.getContentAsString(StandardCharsets.UTF_8), "$.errores");
        assertThat(errores).containsExactly("Para cruzar hay que elegir una característica distinta de la agrupación.");
    }

    @Test
    void elReporteTraeElEnlaceParaAbrirloArmadoEnLaPaginaDeReportes() throws Exception {
        String json = reporte("agrupacion", "sector", "cruce", "administracion", "medida", "valorTotal",
                "anio", "2025", "entidad", "Secretaría de Salud");

        assertThat((String) JsonPath.read(json, "$.enlace")).isEqualTo("/reportes?agrupacion=sector"
                + "&cruce=administracion&medida=valorTotal&anio=2025&entidad=Secretar%C3%ADa%20de%20Salud");
        assertThat((String) JsonPath.read(reporte(), "$.enlace"))
                .isEqualTo("/reportes?agrupacion=anio&medida=interacciones");
    }

    @Test
    @Transactional
    void elCsvDeUnReporteCruzadoTraeUnaColumnaPorCadaValor() throws Exception {
        insertarDeAdministracionesPasadas();

        MockHttpServletResponse respuesta = pedir("agrupacion", "estado", "cruce", "administracion",
                "formato", "csv");

        assertThat(respuesta.getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"reporte-interacciones-por-estado-y-administracion.csv\"");
        assertThat(new String(respuesta.getContentAsByteArray(), StandardCharsets.UTF_8)).isEqualTo("﻿"
                + "Estado;2016-2019;2020-2023;2024-2027\r\n"
                + "TERMINADO;1;0;24\r\n"
                + "VIGENTE;0;1;16\r\n"
                + "PROPUESTA APLICACION REU INTRODUCCION;0;0;6\r\n"
                + "NO ACEPTADO;0;0;4\r\n");
    }

    @Test
    @Transactional
    void unaInteraccionConVariasEntidadesCuentaEnCadaUnaYElValorTotalSeSumaEnPesosEnteros() throws Exception {
        insertarEscenario();

        String cuantas = reporte("agrupacion", "entidad", "anio", "2030");
        assertThat(grupos(cuantas)).containsExactly("Entidad zz dos", "Entidad zz uno");
        assertThat(valores(cuantas)).containsExactly(2L, 2L);

        String valor = reporte("agrupacion", "entidad", "medida", "valorTotal", "anio", "2030");
        assertThat((String) JsonPath.read(valor, "$.medida")).isEqualTo("Valor total (COP)");
        assertThat(grupos(valor)).containsExactly("Entidad zz uno", "Entidad zz dos");
        assertThat(valores(valor)).containsExactly(1250001L, 1000000L);

        // Dos aliados del mismo país en una interacción: cuenta una sola vez para ese país.
        String porPais = reporte("agrupacion", "pais", "anio", "2030");
        assertThat(grupos(porPais)).containsExactly("MALTA", "ISLANDIA");
        assertThat(valores(porPais)).containsExactly(2L, 1L);
    }

    @Test
    @Transactional
    void losFiltrosDejanSoloLasInteraccionesElegidasYLoQueNoTieneDatoVaAlFinal() throws Exception {
        insertarEscenario();

        String porOds = reporte("agrupacion", "ods", "anio", "2030");
        assertThat(grupos(porOds)).containsExactly("ODS zz", "Sin dato");
        assertThat(valores(porOds)).containsExactly(2L, 1L);

        String vigentes = reporte("agrupacion", "ods", "anio", "2030", "estado", "VIGENTE");
        assertThat(grupos(vigentes)).containsExactly("ODS zz");
        assertThat(valores(vigentes)).containsExactly(2L);

        String deUnaEntidad = reporte("agrupacion", "estado", "anio", "2030", "entidad", "Entidad zz dos");
        assertThat(grupos(deUnaEntidad)).containsExactly("VIGENTE");
        assertThat(valores(deUnaEntidad)).containsExactly(2L);

        String deUnPais = reporte("agrupacion", "estado", "anio", "2030", "pais", "MALTA");
        assertThat(grupos(deUnPais)).containsExactly("TERMINADO", "VIGENTE");
        assertThat(valores(deUnPais)).containsExactly(1L, 1L);

        assertThat(grupos(reporte("agrupacion", "estado", "anio", "1990"))).isEmpty();
    }

    @Test
    @Transactional
    void elCsvTraeLasMismasFilasConEncabezadosEnEspanolYSeAbreBienEnUnaHojaDeCalculo() throws Exception {
        insertarEntidad("Entidad zz; con \"comillas\"", "Sector ñandú");
        insertarInteraccion("2099-0001", "VIGENTE", null, "10.50");
        vincularEntidad("2099-0001", "Entidad zz; con \"comillas\"", 1);

        MockHttpServletResponse respuesta = pedir("agrupacion", "sector", "medida", "valorTotal", "anio", "2030",
                "formato", "csv");

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentType()).startsWith("text/csv");
        assertThat(respuesta.getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"reporte-valorTotal-por-sector.csv\"");
        byte[] bytes = respuesta.getContentAsByteArray();
        assertThat(new String(bytes, StandardCharsets.UTF_8))
                .isEqualTo("﻿Sector;Valor total (COP)\r\nSector ñandú;11\r\n");

        String conComillas = new String(pedir("agrupacion", "entidad", "anio", "2030", "formato", "csv")
                .getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(conComillas).isEqualTo("﻿Entidad;Interacciones\r\n\"Entidad zz; con \"\"comillas\"\"\";1\r\n");
    }

    @Test
    void elJsonSeDescargaComoArchivoConLoMismoQueSeVeEnPantalla() throws Exception {
        MockHttpServletResponse respuesta = pedir("agrupacion", "estado", "formato", "json");

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(respuesta.getContentType()).startsWith("application/json");
        assertThat(respuesta.getHeader("Content-Disposition"))
                .isEqualTo("attachment; filename=\"reporte-interacciones-por-estado.json\"");
        assertThat(respuesta.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(reporte("agrupacion", "estado"));
    }

    @Test
    void unaAgrupacionMedidaOFormatoQueNoExisteSeRechazaConUnMensajeEnEspanol() throws Exception {
        MockHttpServletResponse respuesta = pedir("agrupacion", "color", "medida", "peso", "formato", "xlsx");

        assertThat(respuesta.getStatus()).isEqualTo(400);
        List<String> errores = JsonPath.read(respuesta.getContentAsString(StandardCharsets.UTF_8), "$.errores");
        assertThat(errores).containsExactly("La agrupación «color» no existe.", "La medida «peso» no existe.",
                "El formato «xlsx» no existe. Usa csv o json.");
    }

    @Test
    void lasOpcionesTraenLasAgrupacionesLasMedidasYLosValoresDeLosFiltros() throws Exception {
        String json = mvc.perform(get("/api/reportes/opciones")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<String> agrupaciones = JsonPath.read(json, "$.agrupaciones[*].etiqueta");
        assertThat(agrupaciones).containsExactly("Año de inicio", "Administración", "Estado", "Tipo de colaboración", "Tipo de acción",
                "Entidad", "Sector", "País del aliado", "ODS");
        List<String> medidas = JsonPath.read(json, "$.medidas[*].etiqueta");
        assertThat(medidas).containsExactly("Interacciones", "Valor total (COP)");
        List<Integer> anios = JsonPath.read(json, "$.anios");
        assertThat(anios).containsExactly(2024, 2025, 2026);
        List<String> estados = JsonPath.read(json, "$.estados");
        assertThat(estados).containsExactlyInAnyOrder(
                "TERMINADO", "VIGENTE", "PROPUESTA APLICACION REU INTRODUCCION", "NO ACEPTADO");
        assertThat((List<String>) JsonPath.read(json, "$.entidades")).isNotEmpty();
        assertThat((List<String>) JsonPath.read(json, "$.paises")).contains("FRANCIA", "CANADA");
    }
}
