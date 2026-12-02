package globo.resumen;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** El armado diario de la edición del resumen, con las fuentes y el modelo simulados: no sale a internet. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ArmadoDeEdicionTest {

    static final LocalDate HOY = LocalDate.of(2031, 5, 4);
    static final LocalDate AYER = LocalDate.of(2031, 5, 3);

    @MockitoBean
    FuentesDeNovedades fuentes;

    @MockitoBean
    RedactorDeNovedades redactor;

    @Autowired
    ArmadoDeEdicion armado;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    static Candidato candidato(String titulo, String enlace) {
        return new Candidato(titulo, enlace, AYER, "Extracto de " + titulo, "Fuente de prueba");
    }

    static Candidato candidato(int numero) {
        return candidato("Novedad " + numero, "https://example.org/novedad-" + numero);
    }

    void fuentesEntregan(Candidato... candidatos) {
        when(fuentes.leer()).thenReturn(new Lectura(List.of(candidatos), 0, 1));
    }

    /** El modelo explica todos los candidatos como noticias, salvo que la prueba diga otra cosa. */
    void modeloExplicaTodo() {
        when(redactor.redactar(anyList(), anyList())).thenAnswer(llamada -> {
            List<Candidato> recibidos = llamada.getArgument(0);
            List<Redaccion> redacciones = new ArrayList<>();
            for (int i = 0; i < recibidos.size(); i++) {
                redacciones.add(new Redaccion(i, "NOTICIA", "Explicación " + i, null, null));
            }
            return redacciones;
        });
    }

    String token() throws Exception {
        String respuesta = mvc.perform(post("/api/sesion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"servidor.demo\",\"clave\":\"globo2026\"}"))
                .andReturn().getResponse().getContentAsString(UTF_8);
        return JsonPath.read(respuesta, "$.token");
    }

    String resumen() throws Exception {
        return mvc.perform(get("/api/interno/resumen-diario").header("Authorization", "Bearer " + token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(UTF_8);
    }

    List<String> titulosDeLaEdicion() throws Exception {
        return JsonPath.read(resumen(), "$.edicion.novedades[*].titulo");
    }

    int ediciones(LocalDate fecha) {
        return jdbc.sql("SELECT COUNT(*) FROM edicion_resumen WHERE fecha = :f").param("f", fecha)
                .query(Integer.class).single();
    }

    @Test
    void laRegeneracionPublicaConAvancesYConservaLaEdicionSiFalla() throws Exception {
        modeloExplicaTodo();
        fuentesEntregan(candidato("Primera versión", "https://example.org/primera"));
        armado.armar(HOY);
        fuentesEntregan(candidato("Edición revisada", "https://example.org/nueva"));
        var etapas = new ArrayList<ArmadoDeEdicion.Etapa>();
        armado.regenerar(HOY, etapas::add);
        assertThat(etapas).containsExactly(ArmadoDeEdicion.Etapa.FUENTES, ArmadoDeEdicion.Etapa.SELECCION,
                ArmadoDeEdicion.Etapa.REDACCION, ArmadoDeEdicion.Etapa.PUBLICACION, ArmadoDeEdicion.Etapa.LISTA);
        assertThat(ediciones(HOY)).isOne();
        assertThat(titulosDeLaEdicion()).containsExactly("Edición revisada");

        fuentesEntregan();
        armado.regenerar(HOY, etapas::add);
        assertThat(etapas.getLast()).isEqualTo(ArmadoDeEdicion.Etapa.SIN_NOVEDADES);
        doThrow(new IllegalStateException("Fuente caída")).when(fuentes).leer();
        armado.regenerar(HOY, etapas::add);
        assertThat(etapas.getLast()).isEqualTo(ArmadoDeEdicion.Etapa.ERROR);
        assertThat(titulosDeLaEdicion()).containsExactly("Edición revisada");
    }

    @Test
    void armarGuardaLaEdicionDeLaFechaConSusNovedades() throws Exception {
        fuentesEntregan(candidato("Convocatoria de prueba", "https://example.org/convocatoria"));
        when(redactor.redactar(anyList(), anyList())).thenReturn(List.of(new Redaccion(
                0, "CONVOCATORIA", "Admite gobiernos locales de Colombia.", "Oficina de prueba",
                LocalDate.of(2031, 9, 30))));

        armado.armar(HOY);

        String json = resumen();
        assertThat((String) JsonPath.read(json, "$.edicion.fecha")).isEqualTo("2031-05-04");
        assertThat((Boolean) JsonPath.read(json, "$.edicion.ejemplo")).isFalse();
        assertThat((Boolean) JsonPath.read(json, "$.actualizacionPendiente")).isFalse();
        List<Object> novedades = JsonPath.read(json, "$.edicion.novedades");
        assertThat(novedades).hasSize(1);
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].tipo")).isEqualTo("CONVOCATORIA");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].titulo")).isEqualTo("Convocatoria de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fecha")).isEqualTo("2031-05-03");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fuenteNombre")).isEqualTo("Fuente de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].fuenteUrl"))
                .isEqualTo("https://example.org/convocatoria");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].relevancia"))
                .isEqualTo("Admite gobiernos locales de Colombia.");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].contacto")).isEqualTo("Oficina de prueba");
        assertThat((String) JsonPath.read(json, "$.edicion.novedades[0].plazo")).isEqualTo("2031-09-30");
    }

    @Test
    void armarDosVecesLaMismaFechaNoCreaUnaSegundaEdicionNiDuplicaNovedades() throws Exception {
        fuentesEntregan(candidato(1), candidato(2));
        modeloExplicaTodo();

        armado.armar(HOY);
        armado.armar(HOY);

        assertThat(ediciones(HOY)).isEqualTo(1);
        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1", "Novedad 2");
        verify(redactor, times(1)).redactar(anyList(), anyList());
    }

    @Test
    void unaNovedadRepetidaPorEnlaceEntreFuentesApareceUnaSolaVez() throws Exception {
        fuentesEntregan(candidato("Primera copia", "https://example.org/misma"),
                candidato("Segunda copia", "https://example.org/misma"), candidato(3));
        modeloExplicaTodo();

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Primera copia", "Novedad 3");
    }

    @Test
    void unaConvocatoriaConElPlazoVencidoNoSeGuarda() throws Exception {
        fuentesEntregan(candidato("Vencida", "https://example.org/vencida"),
                candidato("Cierra hoy", "https://example.org/cierra-hoy"));
        when(redactor.redactar(anyList(), anyList())).thenReturn(List.of(
                new Redaccion(0, "CONVOCATORIA", "Ya cerró.", null, HOY.minusDays(1)),
                new Redaccion(1, "CONVOCATORIA", "Todavía se puede postular hoy.", null, HOY)));

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Cierra hoy");
    }

    @Test
    void unaNovedadQueYaSalioEnLaEdicionAnteriorNoSeRepite() throws Exception {
        jdbc.sql("INSERT INTO edicion_resumen (fecha, ejemplo) VALUES (DATE '2031-05-03', 0)").update();
        jdbc.sql("INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url, "
                        + "relevancia) SELECT id, 1, 'NOTICIA', 'Ya publicada', DATE '2031-05-02', 'Fuente', "
                        + "'https://example.org/ya-salio', 'Importa' FROM edicion_resumen WHERE fecha = DATE '2031-05-03'")
                .update();
        fuentesEntregan(candidato("Ya publicada", "https://example.org/ya-salio"), candidato("Nueva", "https://example.org/nueva"));
        modeloExplicaTodo();

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Nueva");
    }

    @Test
    void seGuardanComoMaximoOchoNovedades() throws Exception {
        Candidato[] doce = new Candidato[12];
        for (int i = 0; i < doce.length; i++) {
            doce[i] = candidato(i + 1);
        }
        fuentesEntregan(doce);
        modeloExplicaTodo();

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1", "Novedad 2", "Novedad 3", "Novedad 4",
                "Novedad 5", "Novedad 6", "Novedad 7", "Novedad 8");
    }

    @Test
    void unaNovedadALaQueElModeloNoLeDaExplicacionSeDescarta() throws Exception {
        fuentesEntregan(candidato(1), candidato(2), candidato(3));
        when(redactor.redactar(anyList(), anyList())).thenReturn(List.of(
                new Redaccion(0, "NOTICIA", "Explicación válida.", null, null),
                new Redaccion(1, "NOTICIA", "   ", null, null))); // la tercera ni siquiera viene en la respuesta

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1");
    }

    @Test
    void conUnaFuenteCaidaYOtraBuenaArmaLaEdicionConLaBuena() throws Exception {
        when(fuentes.leer()).thenReturn(new Lectura(List.of(candidato(1)), 1, 2));
        modeloExplicaTodo();

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1");
        assertThat((Boolean) JsonPath.read(resumen(), "$.actualizacionPendiente")).isFalse();
    }

    @Test
    void siFallanTodasLasFuentesSeConservaLaUltimaEdicionYElResumenAvisaQueLaActualizacionQuedoPendiente()
            throws Exception {
        when(fuentes.leer()).thenReturn(new Lectura(List.of(), 3, 3));

        armado.armar(HOY);

        assertThat(ediciones(HOY)).isZero();
        String json = resumen();
        assertThat((String) JsonPath.read(json, "$.edicion.fecha")).isEqualTo("2026-12-01"); // la edición inicial
        assertThat((Boolean) JsonPath.read(json, "$.actualizacionPendiente")).isTrue();
    }

    @Test
    void siElModeloFallaONoEstaHabilitadoPasaLoMismoSeConservaLaUltimaEdicionYSeAvisa() throws Exception {
        fuentesEntregan(candidato(1));
        doThrow(new RedaccionNoDisponible("sin clave")).when(redactor).redactar(anyList(), anyList());

        armado.armar(HOY);

        assertThat(ediciones(HOY)).isZero();
        assertThat((Boolean) JsonPath.read(resumen(), "$.actualizacionPendiente")).isTrue();

        doThrow(new IllegalStateException("el modelo no respondió")).when(redactor).redactar(anyList(), anyList());
        armado.armar(HOY.plusDays(1));

        assertThat(ediciones(HOY.plusDays(1))).isZero();
        assertThat((Boolean) JsonPath.read(resumen(), "$.actualizacionPendiente")).isTrue();
    }

    @Test
    void unaEdicionLogradaDespuesDeUnaFallaQuitaElAviso() throws Exception {
        when(fuentes.leer()).thenReturn(new Lectura(List.of(), 3, 3));
        armado.armar(HOY);
        assertThat((Boolean) JsonPath.read(resumen(), "$.actualizacionPendiente")).isTrue();

        fuentesEntregan(candidato(1));
        modeloExplicaTodo();
        armado.armar(HOY.plusDays(1));

        String json = resumen();
        assertThat((Boolean) JsonPath.read(json, "$.actualizacionPendiente")).isFalse();
        assertThat((String) JsonPath.read(json, "$.edicion.fecha")).isEqualTo("2031-05-05");
    }

    @Test
    void unaEdicionDeEjemploDeLaMismaFechaNoImpideArmarLaReal() throws Exception {
        jdbc.sql("INSERT INTO edicion_resumen (fecha, ejemplo) VALUES (DATE '2031-05-04', 1)").update();
        jdbc.sql("INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url, "
                        + "relevancia) SELECT id, 1, 'NOTICIA', 'Novedad ficticia', DATE '2031-05-03', 'Fuente', "
                        + "'https://example.org/ficticia', 'Importa' FROM edicion_resumen WHERE fecha = DATE '2031-05-04'")
                .update();
        fuentesEntregan(candidato(1));
        modeloExplicaTodo();

        armado.armar(HOY);

        assertThat(ediciones(HOY)).isEqualTo(1);
        String json = resumen();
        assertThat((Boolean) JsonPath.read(json, "$.edicion.ejemplo")).isFalse();
        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1");
    }

    @Test
    void conVariasFuentesElTopeSeReparteUnaNovedadDeCadaFuenteEnCadaTurno() throws Exception {
        List<Candidato> todos = new ArrayList<>();
        for (String fuente : List.of("A", "B", "C")) {
            for (int i = 1; i <= 4; i++) {
                todos.add(new Candidato(fuente + i, "https://example.org/" + fuente + i, AYER, "Extracto", fuente));
            }
        }
        when(fuentes.leer()).thenReturn(new Lectura(todos, 0, 3));
        modeloExplicaTodo();

        armado.armar(HOY);

        // Sin repartir, las 8 serían A1-A4 y B1-B4: la fuente que va primero llenaría la edición.
        assertThat(titulosDeLaEdicion()).containsExactly("A1", "B1", "C1", "A2", "B2", "C2", "A3", "B3");
    }

    // ── 17c: las novedades se ordenan según las necesidades publicadas ────────────────────────────────────────

    void necesidad(String titulo, String descripcion, String contacto) {
        jdbc.sql("INSERT INTO necesidad_distrital (titulo, descripcion, contacto) VALUES (:t, :d, :c)")
                .param("t", titulo).param("d", descripcion).param("c", contacto).update();
    }

    static Redaccion explicada(int indice, Integer responde) {
        return new Redaccion(indice, "NOTICIA", "Explicación " + indice, null, null, responde);
    }

    String respondeA(int posicion) throws Exception {
        return JsonPath.read(resumen(), "$.edicion.novedades[" + posicion + "].respondeA");
    }

    @Test
    void lasNovedadesQueRespondenAUnaNecesidadPublicadaSalenPrimeroCadaUnaConElTituloDeLaNecesidad() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        necesidad("Ampliar la red de ciclorrutas", "Se buscan experiencias de ciclorrutas seguras", "contacto@ejemplo.org");
        fuentesEntregan(candidato(1), candidato(2), candidato(3));
        when(redactor.redactar(anyList(), anyList()))
                .thenReturn(List.of(explicada(0, null), explicada(1, null), explicada(2, 0)));

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 3", "Novedad 1", "Novedad 2");
        assertThat(respondeA(0)).isEqualTo("Ampliar la red de ciclorrutas");
        assertThat(respondeA(1)).isNull();
    }

    @Test
    void lasNovedadesSinVinculoSiguenApareciendoDespuesDeLasVinculadasRepartidasEntreFuentesYSinRespondeA()
            throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        necesidad("Una necesidad", "Descripción", null);
        List<Candidato> todos = new ArrayList<>();
        for (String fuente : List.of("A", "B")) {
            for (int i = 1; i <= 2; i++) {
                todos.add(new Candidato(fuente + i, "https://example.org/" + fuente + i, AYER, "Extracto", fuente));
            }
        }
        when(fuentes.leer()).thenReturn(new Lectura(todos, 0, 2));
        // Repartidos quedan A1, B1, A2, B2; solo B2 (posición 3) responde a la necesidad.
        when(redactor.redactar(anyList(), anyList()))
                .thenReturn(List.of(explicada(0, null), explicada(1, null), explicada(2, null), explicada(3, 0)));

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("B2", "A1", "B1", "A2");
        assertThat(respondeA(0)).isEqualTo("Una necesidad");
        assertThat(respondeA(1)).isNull();
        assertThat(respondeA(3)).isNull();
    }

    @Test
    void elTopeDeOchoSeAplicaDespuesDeOrdenarUnaVinculadaQueVeniaAlFinalEntraAntesQueUnaSinVinculo() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        necesidad("Necesidad urgente", "Descripción", null);
        Candidato[] diez = new Candidato[10];
        for (int i = 0; i < diez.length; i++) {
            diez[i] = candidato(i + 1);
        }
        fuentesEntregan(diez);
        List<Redaccion> redacciones = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            redacciones.add(explicada(i, i == 9 ? 0 : null));
        }
        when(redactor.redactar(anyList(), anyList())).thenReturn(redacciones);

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 10", "Novedad 1", "Novedad 2", "Novedad 3",
                "Novedad 4", "Novedad 5", "Novedad 6", "Novedad 7");
    }

    @Test
    void sinNecesidadesNiPrioridadesLaEdicionSaleComoAntesYElModeloRecibeUnaListaDeReferenciasVacia() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        fuentesEntregan(candidato(1), candidato(2));
        modeloExplicaTodo();

        armado.armar(HOY);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Referencia>> referencias = ArgumentCaptor.forClass(List.class);
        verify(redactor).redactar(anyList(), referencias.capture());
        assertThat(referencias.getValue()).isEmpty();
        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1", "Novedad 2");
        assertThat(respondeA(0)).isNull();
    }

    @Test
    void alModeloSoloSeLeEnvianTituloYDescripcionDeLas20NecesidadesMasRecientesSinElContacto() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        for (int i = 1; i <= 25; i++) {
            necesidad("Necesidad " + i, "Descripción " + i, "contacto-reservado-" + i + "@ejemplo.org");
        }
        fuentesEntregan(candidato(1));
        modeloExplicaTodo();

        armado.armar(HOY);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Referencia>> referencias = ArgumentCaptor.forClass(List.class);
        verify(redactor).redactar(anyList(), referencias.capture());
        List<Referencia> enviadas = referencias.getValue();
        assertThat(enviadas).hasSize(20);
        assertThat(enviadas.get(0)).isEqualTo(new Referencia("Necesidad 25", "Descripción 25"));
        assertThat(enviadas.get(19)).isEqualTo(new Referencia("Necesidad 6", "Descripción 6"));
        assertThat(enviadas.toString()).doesNotContain("contacto-reservado");
    }

    @Test
    void unVinculoAUnaPosicionQueNoExisteSeIgnoraYLaNovedadQuedaSinVinculo() throws Exception {
        jdbc.sql("DELETE FROM necesidad_distrital").update();
        necesidad("Única necesidad", "Descripción", null);
        fuentesEntregan(candidato(1), candidato(2));
        when(redactor.redactar(anyList(), anyList())).thenReturn(List.of(explicada(0, 99), explicada(1, -1)));

        armado.armar(HOY);

        assertThat(titulosDeLaEdicion()).containsExactly("Novedad 1", "Novedad 2");
        assertThat(respondeA(0)).isNull();
        assertThat(respondeA(1)).isNull();
    }
}

