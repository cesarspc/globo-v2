package globo.chat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * El historial del chat de cada servidor público, guardado en la base de datos y privado de cada usuario.
 * Nada se elimina: al pasar de {@value #MAXIMO} turnos, o al borrar el historial, los turnos pasan al archivo.
 */
@Component
class HistorialDelChat {

    static final int MAXIMO = 50;
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    /** Lo que se guarda de la respuesta además de su texto. No se guardan las tablas ni las gráficas de un reporte. */
    record Extra(String introduccion, List<EvidenciaInteracciones.Fuente> fuentesGlobo,
                 List<ClaudeChat.FuenteWeb> fuentesWeb, List<ReportesEnChat.Referencia> reportes, boolean incompleta) {}

    record Turno(String pregunta, ChatController.Respuesta respuesta) {}

    private record Fila(String pregunta, String texto, String extra) {}

    private final JdbcClient jdbc;
    private final TransactionTemplate transaccion;
    private final JsonMapper json;

    HistorialDelChat(JdbcClient jdbc, TransactionTemplate transaccion, JsonMapper json) {
        this.jdbc = jdbc;
        this.transaccion = transaccion;
        this.json = json;
    }

    void guardar(String usuario, String pregunta, ChatController.Respuesta respuesta) {
        String extra = json.writeValueAsString(new Extra(respuesta.introduccion(), respuesta.fuentesGlobo(),
                respuesta.fuentesWeb(), respuesta.reportes(), respuesta.incompleta()));
        LocalDateTime ahora = LocalDateTime.now(BOGOTA);
        transaccion.executeWithoutResult(estado -> {
            int usuarioId = idDe(usuario);
            jdbc.sql("INSERT INTO chat_turno (usuario_id, creado, pregunta, texto, extra) "
                            + "VALUES (:usuario, :creado, :pregunta, :texto, :extra)")
                    .param("usuario", usuarioId).param("creado", ahora)
                    .param("pregunta", recortar(pregunta, 500))
                    .param("texto", respuesta.texto() == null ? null : recortar(respuesta.texto(), 4000),
                            java.sql.Types.VARCHAR)
                    .param("extra", extra).update();
            // Los que pasan del máximo (los más viejos) se archivan: no se borran.
            List<Integer> sobrantes = jdbc.sql("SELECT id FROM chat_turno WHERE usuario_id = :usuario "
                            + "ORDER BY id DESC OFFSET " + MAXIMO + " ROWS")
                    .param("usuario", usuarioId).query(Integer.class).list();
            archivar(sobrantes, "LIMITE", ahora);
        });
    }

    List<Turno> leer(String usuario) {
        List<Fila> filas = jdbc.sql("SELECT t.pregunta, t.texto, t.extra FROM chat_turno t "
                        + "JOIN usuario u ON u.id = t.usuario_id WHERE u.nombre_usuario = :usuario ORDER BY t.id")
                .param("usuario", usuario)
                .query((rs, n) -> new Fila(rs.getString("pregunta"), rs.getString("texto"), rs.getString("extra")))
                .list();
        return filas.stream().map(this::aTurno).toList();
    }

    void borrar(String usuario) {
        LocalDateTime ahora = LocalDateTime.now(BOGOTA);
        transaccion.executeWithoutResult(estado -> {
            List<Integer> todos = jdbc.sql("SELECT id FROM chat_turno WHERE usuario_id = :usuario")
                    .param("usuario", idDe(usuario)).query(Integer.class).list();
            archivar(todos, "BORRADO", ahora);
        });
    }

    private Turno aTurno(Fila fila) {
        Extra extra = fila.extra() == null ? new Extra(null, List.of(), List.of(), List.of(), false)
                : json.readValue(fila.extra(), Extra.class);
        return new Turno(fila.pregunta(), new ChatController.Respuesta(fila.texto() == null ? "" : fila.texto(),
                extra.fuentesGlobo() == null ? List.of() : extra.fuentesGlobo(),
                extra.fuentesWeb() == null ? List.of() : extra.fuentesWeb(), false, extra.incompleta(),
                extra.introduccion(), null, extra.reportes() == null ? List.of() : extra.reportes()));
    }

    private void archivar(List<Integer> ids, String motivo, LocalDateTime ahora) {
        if (ids.isEmpty()) {
            return;
        }
        jdbc.sql("INSERT INTO chat_turno_archivo (turno_id, usuario_id, creado, pregunta, texto, extra, archivado, motivo) "
                        + "SELECT id, usuario_id, creado, pregunta, texto, extra, :ahora, :motivo "
                        + "FROM chat_turno WHERE id IN (:ids)")
                .param("ahora", ahora).param("motivo", motivo).param("ids", ids).update();
        jdbc.sql("DELETE FROM chat_turno WHERE id IN (:ids)").param("ids", ids).update();
    }

    private int idDe(String usuario) {
        return jdbc.sql("SELECT id FROM usuario WHERE nombre_usuario = :usuario").param("usuario", usuario)
                .query(Integer.class).single();
    }

    private static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
