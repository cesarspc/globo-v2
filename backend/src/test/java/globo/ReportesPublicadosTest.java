package globo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Reportes publicados: el servidor público guarda un reporte en una categoría y la ciudadanía lo consulta. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReportesPublicadosTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    /**
     * Cada prueba parte sin reportes publicados, aunque la base de Compose tenga los que se publicaron al usar la
     * aplicación. Se borran dentro de la transacción de la prueba, que se revierte al terminar: esos datos no se pierden.
     */
    @BeforeEach
    void sinReportesPublicados() {
        jdbc.sql("DELETE FROM reporte_publicado_cifra").update();
        jdbc.sql("DELETE FROM reporte_publicado").update();
    }

    @Test
    void publicarSinSesionSeRechaza() throws Exception {
        mvc.perform(post("/api/interno/reportes-publicados")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titulo": "Cooperación por sector",
                                  "categoria": "Educación",
                                  "reporte": {"agrupacion": "sector", "medida": "interacciones"}
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void alPublicarConSesionApareceEnLaListaPublicaDeSuCategoria() throws Exception {
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titulo": "Cooperación educativa por administración",
                                  "categoria": "Educación",
                                  "descripcion": "Cuánto se movilizó en cada administración.",
                                  "reporte": {"agrupacion": "sector", "cruce": "administracion",
                                              "medida": "valorTotal", "anio": 2025}
                                }
                                """))
                .andExpect(status().isCreated());

        // Sin token: la lista es pública.
        assertThat(jdbc.sql("""
                SELECT c.actor FROM auditoria_cambio c JOIN reporte_publicado r
                ON c.referencia=CAST(r.id AS VARCHAR(100)) WHERE c.recurso='REPORTE'
                """).query(String.class).single()).isEqualTo("servidor.demo");
        mvc.perform(get("/api/reportes-publicados").param("categoria", "Educación"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].titulo").value("Cooperación educativa por administración"))
                .andExpect(jsonPath("$[0].categoria").value("Educación"))
                .andExpect(jsonPath("$[0].descripcion").value("Cuánto se movilizó en cada administración."))
                .andExpect(jsonPath("$[0].fecha").value(LocalDate.now(ZoneId.of("America/Bogota")).toString()))
                .andExpect(jsonPath("$[0].enlace")
                        .value("/reportes?agrupacion=sector&cruce=administracion&medida=valorTotal&anio=2025"));
    }

    @Test
    void sinTituloOSinCategoriaNoSePublicaYExplicaPorQueEnEspanol() throws Exception {
        String autorizacion = token();
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "   ", "categoria": "Educación",
                                 "reporte": {"agrupacion": "sector", "medida": "interacciones"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("El título es obligatorio."))
                .andExpect(jsonPath("$.errores.length()").value(1));

        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reporte": {"agrupacion": "sector", "medida": "interacciones"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("El título es obligatorio."))
                .andExpect(jsonPath("$.errores[1]").value("La categoría es obligatoria."))
                .andExpect(jsonPath("$.errores.length()").value(2));

        mvc.perform(get("/api/reportes-publicados").param("categoria", "Educación"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unTituloODescripcionMasLargosDeLoPermitidoSeRechazan() throws Exception {
        String autorizacion = token();
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicacion("t".repeat(251), "d".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("El título admite hasta 250 caracteres."))
                .andExpect(jsonPath("$.errores[1]").value("La descripción admite hasta 2000 caracteres."))
                .andExpect(jsonPath("$.errores.length()").value(2));

        // Justo en el límite sí se publica.
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(publicacion("t".repeat(250), "d".repeat(2000))))
                .andExpect(status().isCreated());
    }

    @Test
    void unaCategoriaQueNoEstaEnLaListaSeRechaza() throws Exception {
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "Cooperación por sector", "categoria": "Deportes extremos",
                                 "reporte": {"agrupacion": "sector", "medida": "interacciones"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("La categoría «Deportes extremos» no existe."))
                .andExpect(jsonPath("$.errores.length()").value(1));

        mvc.perform(get("/api/reportes-publicados").param("categoria", "Deportes extremos"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unReporteQueNoSePuedeArmarNoSePublica() throws Exception {
        String autorizacion = token();
        // Los mismos motivos que da la página de Reportes.
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "Cooperación por color", "categoria": "Educación",
                                 "reporte": {"agrupacion": "color", "medida": "interacciones"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("La agrupación «color» no existe."))
                .andExpect(jsonPath("$.errores.length()").value(1));

        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", autorizacion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "Sin reporte", "categoria": "Educación"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("Falta el reporte que se va a publicar."))
                .andExpect(jsonPath("$.errores.length()").value(1));

        mvc.perform(get("/api/reportes-publicados").param("categoria", "Educación"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void lasCategoriasSonLasQuinceAprobadasEnSuOrden() throws Exception {
        String json = mvc.perform(get("/api/reportes-publicados/categorias"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        List<String> categorias = JsonPath.read(json, "$");
        assertThat(categorias).containsExactly(
                "Medio ambiente y cambio climático",
                "Becas y formación",
                "Educación",
                "Salud",
                "Movilidad y transporte",
                "Desarrollo económico y empleo",
                "Turismo y promoción de ciudad",
                "Cultura, recreación y deporte",
                "Seguridad y convivencia",
                "Mujer y equidad de género",
                "Inclusión social y poblaciones vulnerables",
                "Hábitat, vivienda y urbanismo",
                "Ciencia, tecnología e innovación",
                "Gobierno abierto y transparencia",
                "Paz, víctimas y reconciliación");
    }

    @Test
    void laListaDeUnaCategoriaVaDeLaMasRecienteALaMasAntiguaYNoMezclaOtras() throws Exception {
        publicadoAntes("Publicado en enero", "Educación", "2025-01-10");
        publicadoAntes("Publicado en junio", "Salud", "2025-06-01");
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "Publicado hoy", "categoria": "Educación",
                                 "reporte": {"agrupacion": "sector", "medida": "interacciones"}}
                                """))
                .andExpect(status().isCreated());

        assertThat(titulos("Educación")).containsExactly("Publicado hoy", "Publicado en enero");
        assertThat(titulos("Salud")).containsExactly("Publicado en junio");
        // Sin elegir categoría están todos, también del más reciente al más antiguo.
        assertThat(titulos(null)).containsExactly("Publicado hoy", "Publicado en junio", "Publicado en enero");
    }

    @Test
    void alPublicarSeGuardaLaFotoDeLasCifrasDeEseDia() throws Exception {
        mvc.perform(post("/api/interno/reportes-publicados")
                        .header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo": "Estados por administración", "categoria": "Gobierno abierto y transparencia",
                                 "reporte": {"agrupacion": "estado", "cruce": "administracion",
                                             "medida": "interacciones", "grafica": "barras"}}
                                """))
                .andExpect(status().isCreated());

        int id = jdbc.sql("SELECT id FROM reporte_publicado WHERE titulo = 'Estados por administración'").query(Integer.class).single();
        mvc.perform(get("/api/reportes-publicados/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.grafica").value("barras"));
        // Cifras de los 50 datos mock, todos de la administración 2024-2027.
        List<String> celdas = jdbc.sql("SELECT c.grupo, c.columna, c.valor FROM reporte_publicado_cifra c "
                        + "JOIN reporte_publicado r ON r.id = c.reporte_publicado_id "
                        + "WHERE r.titulo = 'Estados por administración' ORDER BY c.posicion_fila, c.posicion_columna")
                .query((rs, n) -> rs.getString("grupo") + " | " + rs.getString("columna") + " | "
                        + rs.getBigDecimal("valor").stripTrailingZeros().toPlainString())
                .list();
        assertThat(celdas).containsExactly(
                "TERMINADO | 2024-2027 | 24",
                "VIGENTE | 2024-2027 | 16",
                "PROPUESTA APLICACION REU INTRODUCCION | 2024-2027 | 6",
                "NO ACEPTADO | 2024-2027 | 4");
    }

    /** Un reporte publicado en una fecha pasada, escrito directo en la tabla. */
    private void publicadoAntes(String titulo, String categoria, String fecha) {
        jdbc.sql("INSERT INTO reporte_publicado (titulo, categoria, fecha_publicacion, agrupacion, medida) "
                        + "VALUES (:titulo, :categoria, :fecha, 'estado', 'interacciones')")
                .param("titulo", titulo).param("categoria", categoria).param("fecha", LocalDate.parse(fecha))
                .update();
    }

    private List<String> titulos(String categoria) throws Exception {
        var peticion = get("/api/reportes-publicados");
        if (categoria != null) peticion.param("categoria", categoria);
        String json = mvc.perform(peticion).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(json, "$[*].titulo");
    }

    private static String publicacion(String titulo, String descripcion) {
        return """
                {"titulo": "%s", "categoria": "Educación", "descripcion": "%s",
                 "reporte": {"agrupacion": "sector", "medida": "interacciones"}}
                """.formatted(titulo, descripcion);
    }

    private String token() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"servidor.demo","clave":"globo2026"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.<String>read(respuesta, "$.token");
    }
}
