package globo.seguridad;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class Auditoria {
    private final JdbcClient jdbc;

    public Auditoria(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void registrar(String actor, String recurso, String referencia) {
        jdbc.sql("INSERT INTO auditoria_cambio (actor, recurso, referencia) VALUES (:actor, :recurso, :referencia)")
                .param("actor", actor).param("recurso", recurso).param("referencia", referencia).update();
    }
}
