package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Portal público: consulta de interacciones contra la base con los datos mock (V2__datos_mock.sql). */
@SpringBootTest
@AutoConfigureMockMvc
class InteraccionesPublicasTest {

    @Autowired
    MockMvc mvc;

    String consultar(String url) throws Exception {
        return mvc.perform(get(url))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void devuelveInteraccionesDeTodosLosEstadosYAniosDeLaMasRecienteALaMasAntigua() throws Exception {
        String json = consultar("/api/interacciones");

        List<String> codigos = JsonPath.read(json, "$[*].codigo");
        assertThat(codigos).hasSize(50).contains(
                "2026-0011", // VIGENTE de 2026
                "2024-0001", // TERMINADO de 2024
                "2026-0006", // PROPUESTA APLICACION REU INTRODUCCION
                "2024-0004"); // NO ACEPTADO
        List<String> fechasInicio = JsonPath.read(json, "$[*].fechaInicio");
        assertThat(fechasInicio).isSortedAccordingTo(Comparator.reverseOrder());
    }

    Map<String, Object> interaccion(String json, String codigo) {
        List<Map<String, Object>> encontradas = JsonPath.read(json, "$[?(@.codigo == '" + codigo + "')]");
        assertThat(encontradas).hasSize(1);
        return encontradas.get(0);
    }

    @Test
    void cadaInteraccionTraeTodosLosCamposDelModeloConSusAliadosYEntidades() throws Exception {
        String json = consultar("/api/interacciones");

        // Campos del modelo en DESIGN.md, sin "Novedad" (pertenece al flujo de aprobación).
        Map<String, Object> conTresAliados = interaccion(json, "2025-0012");
        assertThat(conTresAliados).containsKeys(
                "codigo", "fechaRegistro", "responsable", "acompanamientoCdri", "tipoAccion", "tipoColaboracion", "nombre",
                "descripcion", "esAplicacion", "reembolsable", "tipoInstrumento", "valorAporteAliado",
                "monedaAporteAliado", "valorAporteAliadoCop", "valorContrapartida", "monedaContrapartida",
                "valorContrapartidaCop", "valorTotal", "estado", "formalizacionLegal", "fechaInicio",
                "fechaFinalizacion", "objetivoPdd", "estrategiaPd", "politicaPublica", "programa", "ods",
                "comentarios", "aliados", "entidades");
        assertThat(conTresAliados)
                .containsEntry("fechaRegistro", "2025-07-16")
                .containsEntry("responsable", "Usuario enlace 21")
                .containsEntry("acompanamientoCdri", true)
                .containsEntry("tipoColaboracion", "EVENTO/CAMPAÑA")
                .containsEntry("esAplicacion", true)
                .containsEntry("estado", "TERMINADO")
                .containsEntry("fechaFinalizacion", "2025-07-25")
                .containsEntry("ods", "3. Salud y Bienestar");
        assertThat(conTresAliados.get("aliados")).isEqualTo(List.of(
                Map.of("nombre", "Corporación ACDI VOCA", "nacionalidad", "ESTADOS UNIDOS",
                        "naturaleza", "ESAL ONG FUNDACION"),
                Map.of("nombre", "JICA Oficina de Colaboración Global del Japón", "nacionalidad", "JAPON",
                        "naturaleza", "GOBIERNO NACIONAL"),
                Map.of("nombre", "BID Fondo Interamericano de Progreso", "nacionalidad", "ORGANISMO NO ESTATAL",
                        "naturaleza", "RED ORGANISMOS MULTILATERALES")));
        assertThat(conTresAliados.get("entidades")).isEqualTo(List.of(
                Map.of("nombre", "Instituto Distrital de Recreación y Deporte",
                        "sector", "Cultura, Recreación y Deporte"),
                Map.of("nombre", "Secretaría General Alcaldía Mayor de Bogotá", "sector", "Gestión Pública")));

        Map<String, Object> conAporte = interaccion(json, "2026-0002");
        assertThat(((Number) conAporte.get("valorAporteAliado")).doubleValue()).isEqualTo(320_000_000d);
        assertThat(conAporte).containsEntry("monedaAporteAliado", "PESO COLOMBIANO");
        assertThat(((Number) conAporte.get("valorTotal")).doubleValue()).isEqualTo(320_000_000d);
    }

    List<String> codigos(String url) throws Exception {
        return JsonPath.read(consultar(url), "$[*].codigo");
    }

    @Test
    void filtraPorEstado() throws Exception {
        assertThat(codigos("/api/interacciones?estado=NO ACEPTADO"))
                .containsExactlyInAnyOrder("2024-0004", "2024-0009", "2025-0014", "2026-0003");
    }

    @Test
    void combinaElFiltroDeConvocatoriaConElEstadoVigente() throws Exception {
        String json = consultar("/api/interacciones?esAplicacion=true&estado=VIGENTE");
        List<Map<String, Object>> filas = JsonPath.read(json, "$[*]");
        assertThat(filas).isNotEmpty().allSatisfy(fila -> assertThat(fila)
                .containsEntry("esAplicacion", true)
                .containsEntry("estado", "VIGENTE"));
        assertThat(filas).extracting(fila -> fila.get("codigo"))
                .contains("2025-0006").doesNotContain("2025-0012", "2026-0011");
    }

    @Test
    void filtraPorAnioDeLaFechaDeInicio() throws Exception {
        assertThat(codigos("/api/interacciones?anio=2024")).containsExactlyInAnyOrder(
                "2024-0001", "2024-0002", "2024-0003", "2024-0004", "2024-0005",
                "2024-0006", "2024-0007", "2024-0008", "2024-0009");
    }

    @Test
    void filtraPorEntidadSeaPrincipalDosOTres() throws Exception {
        // Principal en 2025-0008 y 2026-0001; segunda entidad en 2025-0012.
        assertThat(codigos("/api/interacciones?entidad=Secretaría General Alcaldía Mayor de Bogotá"))
                .containsExactlyInAnyOrder("2025-0008", "2025-0012", "2026-0001");
    }

    @Test
    void filtraPorPaisDeCualquieraDeSusAliados() throws Exception {
        assertThat(codigos("/api/interacciones?pais=CANADA"))
                .containsExactlyInAnyOrder("2024-0009", "2025-0009", "2026-0015");
        // Japón solo es el segundo aliado de 2025-0012.
        assertThat(codigos("/api/interacciones?pais=JAPON")).containsExactly("2025-0012");
    }

    @Test
    void buscaElTextoEnElNombreSinImportarLasMayusculas() throws Exception {
        // Solo 2026-0002 menciona a Kosovo; en los datos está escrito "Kosovo".
        assertThat(codigos("/api/interacciones?texto=KOSOVO")).containsExactly("2026-0002");
    }

    @Test
    void buscaElTextoEnLaDescripcion() throws Exception {
        // La frase solo está en las descripciones de 2025-0004 y 2025-0012, no en nombres ni comentarios.
        assertThat(codigos("/api/interacciones?texto=deporte articula con"))
                .containsExactlyInAnyOrder("2025-0004", "2025-0012");
    }

    @Test
    void buscaElTextoEnLosComentarios() throws Exception {
        // La frase solo está en los comentarios de las cuatro interacciones NO ACEPTADO.
        assertThat(codigos("/api/interacciones?texto=no aceptó la propuesta"))
                .containsExactlyInAnyOrder("2024-0004", "2024-0009", "2025-0014", "2026-0003");
    }

    @Autowired
    JdbcClient jdbc;

    /** Interacción de prueba cuyo nombre, descripción y comentarios no mencionan a su aliado ni a su entidad. */
    void insertarInteraccionAislada(String codigo, String aliado, String entidad) {
        jdbc.sql("INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES (:n, 'PERU', 'EMPRESA')")
                .param("n", aliado).update();
        jdbc.sql("INSERT INTO entidad (nombre, sector) VALUES (:n, 'Movilidad')")
                .param("n", entidad).update();
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, descripcion, comentarios, es_aplicacion, estado, fecha_inicio) "
                        + "VALUES (:c, DATE '2030-01-01', 'Usuario de prueba', 1, 'MISION', 'ALIANZAS', "
                        + "'Proyecto de prueba', 'Sin menciones', 'Sin menciones', 0, 'VIGENTE', DATE '2030-01-01')")
                .param("c", codigo).update();
        jdbc.sql("INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, 1 "
                        + "FROM interaccion i, aliado a WHERE i.codigo = :c AND a.nombre = :n")
                .param("c", codigo).param("n", aliado).update();
        jdbc.sql("INSERT INTO interaccion_entidad (interaccion_id, entidad_id, orden) SELECT i.id, e.id, 1 "
                        + "FROM interaccion i, entidad e WHERE i.codigo = :c AND e.nombre = :n")
                .param("c", codigo).param("n", entidad).update();
    }

    @Test
    @Transactional
    void buscaElTextoEnLosNombresDeLosAliados() throws Exception {
        insertarInteraccionAislada("2099-0001", "Aliado Zeta Solitario", "Entidad Omega Solitaria");

        assertThat(codigos("/api/interacciones?texto=zeta solitario")).containsExactly("2099-0001");
    }

    @Test
    @Transactional
    void buscaElTextoEnLosNombresDeLasEntidades() throws Exception {
        insertarInteraccionAislada("2099-0002", "Aliado Zeta Solitario", "Entidad Omega Solitaria");

        assertThat(codigos("/api/interacciones?texto=omega solitaria")).containsExactly("2099-0002");
    }

    @Test
    void devuelveUnaListaVaciaCuandoNadaCoincide() throws Exception {
        assertThat(consultar("/api/interacciones?texto=xyzzy-sin-coincidencias")).isEqualTo("[]");
    }

    @Test
    void trataElPorcentajeYElGuionBajoComoTextoNormal() throws Exception {
        // Ninguna interacción contiene un "%" ni un "_" literal.
        assertThat(consultar("/api/interacciones?texto=%25")).isEqualTo("[]");
        assertThat(consultar("/api/interacciones?texto=_")).isEqualTo("[]");
    }

    @Test
    void combinaElTextoConLosFiltros() throws Exception {
        // Cuatro interacciones dicen "no aceptó la propuesta"; dos empiezan en 2024 y solo una tiene aliado de Canadá.
        String texto = "texto=no aceptó la propuesta";
        assertThat(codigos("/api/interacciones?" + texto + "&anio=2024"))
                .containsExactlyInAnyOrder("2024-0004", "2024-0009");
        assertThat(codigos("/api/interacciones?" + texto + "&anio=2024&pais=CANADA")).containsExactly("2024-0009");
        assertThat(codigos("/api/interacciones?" + texto + "&estado=VIGENTE")).isEmpty();
    }

    @Test
    void combinaVariosFiltros() throws Exception {
        // Canadá: 2024-0009 (NO ACEPTADO), 2025-0009 (VIGENTE) y 2026-0015 (PROPUESTA ...).
        assertThat(codigos("/api/interacciones?pais=CANADA&estado=VIGENTE&anio=2025"))
                .containsExactly("2025-0009");
        assertThat(codigos("/api/interacciones?pais=CANADA&estado=VIGENTE&anio=2024")).isEmpty();
    }
}
