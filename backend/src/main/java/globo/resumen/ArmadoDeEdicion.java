package globo.resumen;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Arma la edición de una fecha: lee las fuentes, filtra con reglas, pide al modelo la explicación y la guarda. */
@Service
public class ArmadoDeEdicion {

    private static final Logger LOG = LoggerFactory.getLogger(ArmadoDeEdicion.class);
    private static final List<String> TIPOS = List.of("CONVOCATORIA", "NOTICIA", "RECONOCIMIENTO");

    private final FuentesDeNovedades fuentes;
    private final RedactorDeNovedades redactor;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaccion;
    private final int maxNovedades;
    private final List<String> prioridades;

    ArmadoDeEdicion(FuentesDeNovedades fuentes, RedactorDeNovedades redactor, JdbcClient jdbc,
                    TransactionTemplate transaccion, @Value("${resumen.max-novedades}") int maxNovedades,
                    @Value("${resumen.prioridades}") List<String> prioridades) {
        this.fuentes = fuentes;
        this.redactor = redactor;
        this.jdbc = jdbc;
        this.transaccion = transaccion;
        this.maxNovedades = maxNovedades;
        this.prioridades = prioridades.stream().map(String::strip).filter(p -> !p.isEmpty()).toList();
    }

    enum Etapa { FUENTES, SELECCION, REDACCION, PUBLICACION, LISTA, SIN_NOVEDADES, ERROR }

    public void armar(LocalDate fecha) {
        armar(fecha, false, etapa -> {});
    }

    void regenerar(LocalDate fecha, Consumer<Etapa> progreso) {
        armar(fecha, true, progreso);
    }

    private synchronized void armar(LocalDate fecha, boolean regenerar, Consumer<Etapa> progreso) {
        if (!regenerar && existe(fecha)) return;
        try {
            List<Novedad> novedades = novedadesDe(fecha, progreso);
            if (regenerar && novedades.isEmpty()) {
                progreso.accept(Etapa.SIN_NOVEDADES);
                return;
            }
            progreso.accept(Etapa.PUBLICACION);
            transaccion.executeWithoutResult(estado -> {
                guardar(fecha, novedades);
                registrarIntento(fecha, true);
            });
            LOG.info("resumen_edicion fecha={} novedades={}", fecha, novedades.size());
            progreso.accept(Etapa.LISTA);
        } catch (RuntimeException fallo) {
            LOG.warn("resumen_fallo fecha={} causa={}", fecha, fallo.getClass().getSimpleName() + ": " + fallo.getMessage());
            progreso.accept(Etapa.ERROR);
            if (!regenerar) registrarIntento(fecha, false);
        }
    }

    private record Novedad(Candidato candidato, Redaccion redaccion, String respondeA) {}

    private List<Novedad> novedadesDe(LocalDate fecha, Consumer<Etapa> progreso) {
        progreso.accept(Etapa.FUENTES);
        Lectura lectura = fuentes.leer();
        if (lectura.total() > 0 && lectura.fallidas() >= lectura.total()) {
            throw new IllegalStateException("fallaron todas las fuentes (" + lectura.total() + ")");
        }
        progreso.accept(Etapa.SELECCION);
        Map<String, Candidato> sinRepetir = new LinkedHashMap<>();
        for (Candidato c : lectura.candidatos()) {
            sinRepetir.putIfAbsent(c.enlace(), c);
        }
        List<String> yaPublicados = enlacesDeLaEdicionAnterior(fecha);
        List<Candidato> candidatos = intercalarFuentes(sinRepetir.values().stream()
                .filter(c -> !yaPublicados.contains(c.enlace())).toList());
        if (candidatos.isEmpty()) {
            return List.of();
        }

        List<Referencia> referencias = referencias();
        progreso.accept(Etapa.REDACCION);
        Map<Integer, Redaccion> redacciones = new LinkedHashMap<>();
        for (Redaccion r : redactor.redactar(candidatos, referencias)) {
            redacciones.putIfAbsent(r.indice(), r);
        }
        List<Novedad> vinculadas = new ArrayList<>();
        List<Novedad> sinVinculo = new ArrayList<>();
        for (int i = 0; i < candidatos.size(); i++) {
            Redaccion r = redacciones.get(i);
            boolean explicada = r != null && r.relevancia() != null && !r.relevancia().isBlank();
            boolean vencida = r != null && r.plazo() != null && r.plazo().isBefore(fecha);
            if (explicada && !vencida) {
                boolean existe = r.responde() != null && r.responde() >= 0 && r.responde() < referencias.size();
                String respondeA = existe ? referencias.get(r.responde()).nombre() : null;
                (respondeA == null ? sinVinculo : vinculadas).add(new Novedad(candidatos.get(i), r, respondeA));
            }
        }
        // Primero las que responden a una necesidad o prioridad; el tope se aplica después de ordenar.
        List<Novedad> ordenadas = new ArrayList<>(vinculadas);
        ordenadas.addAll(sinVinculo);
        return ordenadas.stream().limit(maxNovedades).toList();
    }

    /** Las 20 necesidades publicadas más recientes (sin su contacto) y las prioridades de la CDRI configuradas. */
    private List<Referencia> referencias() {
        List<Referencia> referencias = new ArrayList<>(jdbc.sql("SELECT titulo, descripcion FROM necesidad_distrital "
                        + "ORDER BY id DESC FETCH FIRST 20 ROWS ONLY")
                .query((rs, fila) -> new Referencia(rs.getString("titulo"), rs.getString("descripcion"))).list());
        prioridades.forEach(prioridad -> referencias.add(new Referencia(prioridad, null)));
        return referencias;
    }

    /** Una novedad de cada fuente por turno, para que la primera fuente del catálogo no llene sola el tope. */
    private static List<Candidato> intercalarFuentes(List<Candidato> candidatos) {
        Map<String, List<Candidato>> porFuente = new LinkedHashMap<>();
        for (Candidato c : candidatos) {
            porFuente.computeIfAbsent(c.fuente(), fuente -> new ArrayList<>()).add(c);
        }
        List<Candidato> intercalados = new ArrayList<>();
        for (int turno = 0; intercalados.size() < candidatos.size(); turno++) {
            for (List<Candidato> deLaFuente : porFuente.values()) {
                if (turno < deLaFuente.size()) {
                    intercalados.add(deLaFuente.get(turno));
                }
            }
        }
        return intercalados;
    }

    private boolean existe(LocalDate fecha) {
        return jdbc.sql("SELECT COUNT(*) FROM edicion_resumen WHERE fecha = :fecha AND ejemplo = 0").param("fecha", fecha)
                .query(Integer.class).single() > 0;
    }

    private List<String> enlacesDeLaEdicionAnterior(LocalDate fecha) {
        return jdbc.sql("SELECT n.fuente_url FROM novedad_resumen n JOIN edicion_resumen e ON e.id = n.edicion_id "
                        + "WHERE e.fecha = (SELECT MAX(fecha) FROM edicion_resumen WHERE fecha < :fecha)")
                .param("fecha", fecha).query(String.class).list();
    }

    private void guardar(LocalDate fecha, List<Novedad> novedades) {
        // Mantiene el identificador de la edición al actualizarla en una sola transacción.
        int actualizadas = jdbc.sql("UPDATE edicion_resumen SET ejemplo = 0 WHERE fecha = :fecha")
                .param("fecha", fecha).update();
        if (actualizadas == 0) {
            jdbc.sql("INSERT INTO edicion_resumen (fecha, ejemplo) VALUES (:fecha, 0)").param("fecha", fecha).update();
        } else {
            jdbc.sql("DELETE FROM novedad_resumen WHERE edicion_id IN "
                    + "(SELECT id FROM edicion_resumen WHERE fecha = :fecha)").param("fecha", fecha).update();
        }
        int orden = 1;
        for (Novedad n : novedades) {
            Candidato c = n.candidato();
            Redaccion r = n.redaccion();
            String tipo = r.tipo() != null && TIPOS.contains(r.tipo()) ? r.tipo() : "NOTICIA";
            jdbc.sql("INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url, "
                            + "relevancia, contacto, plazo, responde_a) "
                            + "SELECT id, :orden, :tipo, :titulo, :fechaNovedad, :fuente, :url, :relevancia, :contacto, "
                            + ":plazo, :respondeA FROM edicion_resumen WHERE fecha = :fecha")
                    .param("orden", orden++).param("tipo", tipo)
                    .param("titulo", recortar(c.titulo(), 250))
                    .param("fechaNovedad", c.fecha() == null ? fecha : c.fecha())
                    .param("fuente", recortar(c.fuente(), 250))
                    .param("url", recortar(c.enlace(), 1000))
                    .param("relevancia", recortar(r.relevancia().strip(), 1000))
                    .param("contacto", r.contacto() == null || r.contacto().isBlank() ? null : recortar(r.contacto(), 250),
                            java.sql.Types.VARCHAR)
                    .param("plazo", r.plazo(), java.sql.Types.DATE)
                    .param("respondeA", n.respondeA() == null ? null : recortar(n.respondeA(), 250), java.sql.Types.VARCHAR)
                    .param("fecha", fecha)
                    .update();
        }
    }

    private void registrarIntento(LocalDate fecha, boolean exito) {
        jdbc.sql("INSERT INTO intento_resumen (fecha, exito) VALUES (:fecha, :exito)")
                .param("fecha", fecha).param("exito", exito ? 1 : 0).update();
    }

    private static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
