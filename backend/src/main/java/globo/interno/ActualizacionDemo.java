package globo.interno;

import globo.reportes.RegistroDeReportesPublicados;
import globo.reportes.ServicioDeReportes.Peticion;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

/** Mantiene recientes las oportunidades y publicaciones ficticias. */
public class ActualizacionDemo {
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final String BASE_URL = "https://example.org/globo-demo/";

    private record Tema(String clave, String aliado, String entidad, int ods, String convocatoria, String actividad,
                        String necesidad, String solicitud, int plazo, long aporte, long contrapartida) {}

    private static final List<Tema> TEMAS = List.of(
            new Tema("movilidad-activa", "Municipio de Recife", "Secretaría Distrital de Movilidad", 11,
                    "Intercambio sobre corredores escolares seguros",
                    "Cuatro clínicas de diseño vial y revisión de dos corredores escolares con equipos técnicos de Bogotá y Recife.",
                    "Diseño de cruces seguros en entornos escolares",
                    "Buscamos asistencia técnica para medir velocidades y probar cruces temporales en dos corredores escolares.",
                    21, 48_000_000, 12_000_000),
            new Tema("drenaje-urbano", "AFD Oficina Francesa de Progreso", "Secretaría Distrital de Ambiente", 13,
                    "Asistencia técnica para jardines de lluvia",
                    "Acompañamiento a equipos distritales para diseñar jardines de lluvia y evaluar su capacidad de retención.",
                    "Piloto de drenaje sostenible en equipamientos públicos",
                    "Buscamos apoyo para seleccionar tres sitios, estimar la infiltración y preparar un protocolo de mantenimiento.",
                    35, 120_000_000, 30_000_000),
            new Tema("salud-territorial", "JICA Oficina de Colaboración Global del Japón", "Secretaría Distrital de Salud", 3,
                    "Becas para equipos de atención primaria",
                    "Formación de seis equipos territoriales para mejorar el seguimiento de pacientes con enfermedades crónicas.",
                    "Seguimiento comunitario en atención primaria",
                    "Buscamos formación para equipos territoriales y un método de seguimiento que pueda aplicarse en las jornadas comunitarias.",
                    28, 0, 0),
            new Tema("patrimonio", "Prolima – Iniciativa Municipal para la Recuperación del Centro Histórico de Lima",
                    "Instituto Distrital del Patrimonio Cultural", 11,
                    "Laboratorio de conservación de oficios del patrimonio",
                    "Intercambio de metodologías para documentar oficios tradicionales y vincular a aprendices en talleres barriales.",
                    "Formación para la conservación del patrimonio barrial",
                    "Buscamos una entidad aliada para diseñar un itinerario de formación con maestras y maestros de oficios tradicionales.",
                    24, 24_000_000, 6_000_000),
            new Tema("educacion-digital", "Instituto Universitario Pompeu Fabra", "Secretaría de Educación del Distrito", 4,
                    "Formación docente en accesibilidad digital",
                    "Curso para adaptar recursos digitales, con guías replicables en aulas y revisión de materiales accesibles.",
                    "Recursos educativos digitales accesibles",
                    "Buscamos apoyo para revisar materiales de aula y formar docentes en diseño accesible para estudiantes con discapacidad.",
                    32, 36_000_000, 9_000_000),
            new Tema("empleo-migrante", "OIM Organismo Global para las Migraciones",
                    "Secretaría Distrital de Desarrollo Económico", 8,
                    "Intercambio sobre inserción laboral de población migrante",
                    "Mesas técnicas para orientar a personas migrantes hacia servicios de formación y empleo en el Distrito.",
                    "Orientación laboral para población migrante",
                    "Buscamos asistencia para construir una ruta de derivación entre centros de empleo y servicios de formación.",
                    30, 60_000_000, 15_000_000));

    private final JdbcClient jdbc;
    private final RegistroDeInteracciones interacciones;
    private final RegistroDeReportesPublicados reportes;

    ActualizacionDemo(JdbcClient jdbc, RegistroDeInteracciones interacciones, RegistroDeReportesPublicados reportes) {
        this.jdbc = jdbc;
        this.interacciones = interacciones;
        this.reportes = reportes;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${globo.demo.cron}", zone = "America/Bogota")
    @Transactional
    public void actualizar() {
        LocalDate hoy = LocalDate.now(BOGOTA);
        LocalDate semana = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate anterior = jdbc.sql("SELECT fecha_actualizacion FROM control_actualizacion_demo WHERE id = 1 FOR UPDATE")
                .query((rs, fila) -> Optional.ofNullable(rs.getObject(1, LocalDate.class))).single().orElse(null);
        if (anterior != null && !anterior.isBefore(semana)) return;

        if (anterior == null) TEMAS.forEach(this::publicarNecesidad);
        cerrarConvocatoriasVencidas(hoy);
        TEMAS.forEach(tema -> actualizarConvocatoria(tema, hoy));
        publicarReportes(hoy, anterior == null);
        publicarResumen(hoy);
        jdbc.sql("UPDATE control_actualizacion_demo SET fecha_actualizacion = :hoy WHERE id = 1")
                .param("hoy", hoy).update();
    }

    private void publicarNecesidad(Tema tema) {
        jdbc.sql("""
                INSERT INTO necesidad_distrital (titulo, descripcion, contacto)
                VALUES (:titulo, :descripcion, :contacto)
                """)
                .param("titulo", tema.necesidad)
                .param("descripcion", "Ejemplo de " + tema.entidad + ". " + tema.solicitud)
                .param("contacto", tema.clave + "@example.org").update();
    }

    private void cerrarConvocatoriasVencidas(LocalDate hoy) {
        jdbc.sql("""
                UPDATE interaccion SET estado = 'TERMINADO'
                WHERE estado = 'VIGENTE' AND fecha_finalizacion < :hoy
                  AND enlace_postulacion LIKE :enlace
                """).param("hoy", hoy).param("enlace", BASE_URL + "%").update();
    }

    private void actualizarConvocatoria(Tema tema, LocalDate hoy) {
        String enlace = BASE_URL + tema.clave + "/" + hoy;
        boolean monetaria = tema.aporte > 0;
        interacciones.registrar(new NuevaInteraccion(
                "" + tema.convocatoria, "Convocatoria ficticia. " + tema.actividad,
                "COOPERACION INTERNACIONAL", "CURSO/CAPACITACION", true, "VIGENTE", hoy,
                hoy.plusDays(tema.plazo), idDeAliado(tema.aliado), idDeEntidad(tema.entidad),
                null, null, null, true, "Fecha de cierre tentativa para el ejercicio de demostración.",
                monetaria ? BigDecimal.valueOf(tema.aporte) : null, monetaria ? Catalogos.MONEDA_LOCAL : null,
                monetaria ? BigDecimal.valueOf(tema.contrapartida) : null, monetaria ? Catalogos.MONEDA_LOCAL : null,
                null, null, null, null, PlanDeDesarrollo.ODS.get(tema.ods - 1), null, null, null, null,
                "Mentorías y materiales de formación", "Acompañamiento de equipos técnicos", enlace),
                "servidor.demo", hoy);
    }

    private int idDeAliado(String nombre) {
        return jdbc.sql("SELECT id FROM aliado WHERE nombre = :nombre").param("nombre", nombre)
                .query(Integer.class).single();
    }

    private int idDeEntidad(String nombre) {
        return jdbc.sql("SELECT id FROM entidad WHERE nombre = :nombre").param("nombre", nombre)
                .query(Integer.class).single();
    }

    private void publicarReportes(LocalDate hoy, boolean inicial) {
        if (inicial) {
            reportes.guardarCorte("Evolución de la cooperación por tipo de colaboración",
                    "Compara el número de interacciones iniciadas cada año según el tipo de colaboración.",
                    "Gobierno abierto y transparencia", hoy.minusDays(7),
                    new Peticion("anio", "tipoColaboracion", "interacciones", null, null, null, null, "barras"));
            reportes.guardarCorte("Redes de cooperación en movilidad",
                    "Cuenta las iniciativas en las que participa la Secretaría Distrital de Movilidad, agrupadas por país u organismo del aliado.",
                    "Movilidad y transporte", hoy.minusDays(5),
                    new Peticion("pais", "tipoColaboracion", "interacciones", null, null,
                            "Secretaría Distrital de Movilidad", null, "barras-horizontales"));
            reportes.guardarCorte("Cooperación internacional en salud",
                    "Muestra cómo ha variado el número de interacciones en las que participa la Secretaría Distrital de Salud.",
                    "Salud", hoy.minusDays(3),
                    new Peticion("anio", null, "interacciones", null, null, "Secretaría Distrital de Salud", null, "lineas"));
        }
        reportes.guardarCorte("Estado de la cartera de cooperación por sector",
                "Cuenta las iniciativas vigentes, terminadas y en trámite por sector. Una iniciativa puede aparecer en más de un sector.",
                "Gobierno abierto y transparencia", hoy,
                new Peticion("sector", "estado", "interacciones", null, null, null, null, "barras-horizontales"));
        reportes.guardarCorte("Financiación internacional por ODS y estado de avance",
                "Corte de la cartera ficticia registrada hasta la fecha de publicación. Cruza los Objetivos de Desarrollo Sostenible "
                        + "con el estado de cada iniciativa y suma el aporte de los aliados y la contrapartida distrital en COP. "
                        + "Permite ubicar dónde se concentran los recursos y distinguir los montos de las iniciativas vigentes "
                        + "o terminadas de los montos indicativos de propuestas y postulaciones. Las cifras son valores registrados.",
                "Desarrollo económico y empleo", hoy,
                new Peticion("ods", "estado", "valorTotal", null, null, null, null, "barras-horizontales"));
    }

    private void publicarResumen(LocalDate hoy) {
        int creada = jdbc.sql("""
                INSERT INTO edicion_resumen (fecha, ejemplo)
                SELECT :hoy, 1 FROM control_actualizacion_demo WHERE id = 1
                AND NOT EXISTS (SELECT 1 FROM edicion_resumen WHERE fecha = :hoy)
                """).param("hoy", hoy).update();
        if (creada == 0) return;

        int orden = 0;
        for (Tema tema : TEMAS) {
            jdbc.sql("""
                    INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url,
                                                  relevancia, contacto, plazo, responde_a)
                    SELECT id, :orden, 'CONVOCATORIA', :titulo, :hoy, :fuente, :enlace, :relevancia,
                           :contacto, :plazo, :necesidad
                    FROM edicion_resumen WHERE fecha = :hoy AND ejemplo = 1
                    """)
                    .param("orden", ++orden).param("titulo", tema.convocatoria).param("hoy", hoy)
                    .param("fuente", tema.aliado + " (ejemplo)").param("enlace", BASE_URL + tema.clave + "/" + hoy)
                    .param("relevancia", tema.actividad).param("contacto", tema.clave + "@example.org")
                    .param("plazo", hoy.plusDays(tema.plazo)).param("necesidad", tema.necesidad).update();
        }
    }
}
