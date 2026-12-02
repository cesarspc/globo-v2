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

    private final RegistroDeReportesPublicados registro;
    private final ServicioDeReportes servicio;
    private final ConsultaDeReportesPublicados consulta;

    private final Auditoria auditoria;

    ReportesPublicadosController(RegistroDeReportesPublicados registro, ServicioDeReportes servicio, ConsultaDeReportesPublicados consulta,
                                 Auditoria auditoria) {
        this.registro = registro;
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
        int id = registro.guardar(publicacion.titulo(), publicacion.descripcion(), publicacion.categoria(),
                LocalDate.now(BOGOTA), r, foto);
        auditoria.registrar(usuario.getName(), "REPORTE", Integer.toString(id));
        return ResponseEntity.status(HttpStatus.CREATED).build();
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
