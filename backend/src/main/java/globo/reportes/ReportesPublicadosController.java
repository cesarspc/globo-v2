package globo.reportes;

import globo.seguridad.Auditoria;
import globo.seguridad.TextoPublicable;
import java.security.Principal;
import globo.reportes.ConsultaDeReportesPublicados.Foto;
import globo.reportes.ConsultaDeReportesPublicados.Publicado;
import globo.reportes.ServicioDeReportes.Peticion;
import globo.reportes.ServicioDeReportes.Reporte;
import globo.reportes.ServicioDeReportes.ReporteInvalido;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reportes publicados: el servidor público guarda un reporte en una categoría y la ciudadanía lo consulta. */
@RestController
public class ReportesPublicadosController {

    record Publicacion(String titulo, String categoria, String descripcion, Peticion reporte) {}

    record Errores(List<String> errores) {}

    /** Las categorías en las que se publican los reportes. Se definen solo aquí. */
    static final List<String> CATEGORIAS = List.of(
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

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final JdbcClient jdbc;
    private final ServicioDeReportes servicio;
    private final ConsultaDeReportesPublicados consulta;

    private final Auditoria auditoria;

    ReportesPublicadosController(JdbcClient jdbc, ServicioDeReportes servicio, ConsultaDeReportesPublicados consulta,
                                 Auditoria auditoria) {
        this.jdbc = jdbc;
        this.servicio = servicio;
        this.consulta = consulta;
        this.auditoria = auditoria;
    }

    @PostMapping("/api/interno/reportes-publicados")
    @Transactional
    ResponseEntity<Errores> publicar(@RequestBody Publicacion publicacion, Principal usuario) {
        List<String> errores = new ArrayList<>();
        if (TextoPublicable.incluyeIdentificadores(publicacion.titulo(), publicacion.descripcion())) {
            errores.add(TextoPublicable.MENSAJE);
        }
        if (enBlanco(publicacion.titulo())) errores.add("El título es obligatorio.");
        if (enBlanco(publicacion.categoria())) {
            errores.add("La categoría es obligatoria.");
        } else if (!CATEGORIAS.contains(publicacion.categoria())) {
            errores.add("La categoría «" + publicacion.categoria() + "» no existe.");
        }
        if (publicacion.titulo() != null && publicacion.titulo().length() > 250) {
            errores.add("El título admite hasta 250 caracteres.");
        }
        if (publicacion.descripcion() != null && publicacion.descripcion().length() > 2000) {
            errores.add("La descripción admite hasta 2000 caracteres.");
        }
        Peticion r = publicacion.reporte();
        Reporte foto = null;
        if (r == null) {
            errores.add("Falta el reporte que se va a publicar.");
        } else {
            try {
                foto = servicio.armar(r);
            } catch (ReporteInvalido invalido) {
                errores.addAll(invalido.errores());
            }
        }
        if (!errores.isEmpty()) {
            return ResponseEntity.badRequest().body(new Errores(errores));
        }
        GeneratedKeyHolder llave = new GeneratedKeyHolder();
        jdbc.sql("INSERT INTO reporte_publicado (titulo, descripcion, categoria, fecha_publicacion, agrupacion, cruce, "
                        + "medida, anio, estado, entidad, pais, grafica) VALUES (:titulo, :descripcion, :categoria, :fecha, "
                        + ":agrupacion, :cruce, :medida, :anio, :estado, :entidad, :pais, :grafica)")
                .param("titulo", publicacion.titulo())
                .param("descripcion", publicacion.descripcion())
                .param("categoria", publicacion.categoria())
                .param("fecha", LocalDate.now(BOGOTA))
                .param("agrupacion", r.agrupacion())
                .param("cruce", r.cruce())
                .param("medida", r.medida())
                .param("anio", r.anio())
                .param("estado", r.estado())
                .param("entidad", r.entidad())
                .param("pais", r.pais())
                .param("grafica", enBlanco(r.grafica()) ? null : foto.grafica())
                .update(llave, new String[] {"id"});
        guardarFoto(llave.getKey().intValue(), foto);
        auditoria.registrar(usuario.getName(), "REPORTE", llave.getKey().toString());
        return ResponseEntity.status(HttpStatus.CREATED).build();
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

    private static boolean enBlanco(String texto) {
        return texto == null || texto.isBlank();
    }

    @GetMapping("/api/reportes-publicados/categorias")
    List<String> categorias() {
        return CATEGORIAS;
    }

    @GetMapping("/api/reportes-publicados")
    List<Publicado> listar(@RequestParam(required = false) String categoria) {
        return consulta.listar(categoria);
    }

    @GetMapping("/api/reportes-publicados/{id}")
    ResponseEntity<Foto> obtener(@PathVariable int id, @RequestParam(required = false) String grafica) {
        if (grafica != null && ServicioDeReportes.GRAFICAS.stream().noneMatch(g -> g.clave().equals(grafica))) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.of(consulta.obtener(id, grafica));
    }
}
