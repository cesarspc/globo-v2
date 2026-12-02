package globo.reportes;

import globo.reportes.ServicioDeReportes.Peticion;
import globo.reportes.ServicioDeReportes.Reporte;
import java.time.LocalDate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;

/** Persiste la configuración y las cifras de un mismo corte dentro de la transacción del publicador. */
@Service
public class RegistroDeReportesPublicados {
    private final JdbcClient jdbc;
    private final ServicioDeReportes servicio;

    RegistroDeReportesPublicados(JdbcClient jdbc, ServicioDeReportes servicio) {
        this.jdbc = jdbc;
        this.servicio = servicio;
    }

    public void guardarCorte(String titulo, String descripcion, String categoria, LocalDate fecha, Peticion peticion) {
        Reporte foto = servicio.armarHasta(peticion, fecha);
        if (!foto.filas().isEmpty()) {
            guardar(titulo, descripcion, categoria, fecha, peticion, foto);
        }
    }

    int guardar(String titulo, String descripcion, String categoria, LocalDate fecha, Peticion r, Reporte foto) {
        GeneratedKeyHolder llave = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO reporte_publicado (titulo, descripcion, categoria, fecha_publicacion, agrupacion, cruce, "
                        + "medida, anio, estado, entidad, pais, grafica) VALUES (:titulo, :descripcion, :categoria, :fecha, "
                        + ":agrupacion, :cruce, :medida, :anio, :estado, :entidad, :pais, :grafica)")
                .param("titulo", titulo)
                .param("descripcion", descripcion)
                .param("categoria", categoria)
                .param("fecha", fecha)
                .param("agrupacion", r.agrupacion())
                .param("cruce", r.cruce())
                .param("medida", r.medida())
                .param("anio", r.anio())
                .param("estado", r.estado())
                .param("entidad", r.entidad())
                .param("pais", r.pais())
                .param("grafica", r.grafica() == null || r.grafica().isBlank() ? null : foto.grafica())
                .update(llave, new String[] {"id"});
        int id = llave.getKey().intValue();
        guardarFoto(id, foto);
        return id;
    }

    /** Las cifras del reporte el día en que se publica, una fila por celda, en el orden en que se ven. */
    private void guardarFoto(int id, Reporte foto) {
        for (int fila = 0; fila < foto.filas().size(); fila++) {
            for (int columna = 0; columna < foto.columnas().size(); columna++) {
                jdbc.sql("INSERT INTO reporte_publicado_cifra (reporte_publicado_id, posicion_fila, posicion_columna, "
                                + "grupo, columna, valor) VALUES (:id, :fila, :columna, :grupo, :nombreColumna, :valor)")
                        .param("id", id)
                        .param("fila", fila)
                        .param("columna", columna)
                        .param("grupo", foto.filas().get(fila).grupo())
                        .param("nombreColumna", foto.columnas().get(columna))
                        .param("valor", foto.filas().get(fila).valores().get(columna))
                        .update();
            }
        }
    }
}
