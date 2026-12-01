package globo.interacciones;

import jakarta.persistence.criteria.JoinType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InteraccionesController {

    private final InteraccionRepository repositorio;

    InteraccionesController(InteraccionRepository repositorio) {
        this.repositorio = repositorio;
    }

    @GetMapping("/api/interacciones")
    List<Interaccion> listar(@RequestParam(required = false) String estado,
                             @RequestParam(required = false) Integer anio,
                             @RequestParam(required = false) String entidad,
                             @RequestParam(required = false) String pais,
                             @RequestParam(required = false) String texto) {
        Specification<Interaccion> filtro = Specification.unrestricted();
        if (texto != null) {
            // "%" y "_" son comodines de LIKE: se escapan para buscarlos como texto normal.
            String patron = "%" + texto.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.or(
                        cb.like(cb.lower(i.get("nombre")), patron, '\\'),
                        cb.like(cb.lower(i.get("descripcion")), patron, '\\'),
                        cb.like(cb.lower(i.get("comentarios")), patron, '\\'),
                        cb.like(cb.lower(i.join("aliados", JoinType.LEFT).get("nombre")), patron, '\\'),
                        cb.like(cb.lower(i.join("entidades", JoinType.LEFT).get("nombre")), patron, '\\'));
            });
        }
        if (estado != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("estado"), estado));
        }
        if (anio != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.between(i.<LocalDate>get("fechaInicio"),
                    LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31)));
        }
        if (entidad != null) {
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.equal(i.join("entidades").get("nombre"), entidad);
            });
        }
        if (pais != null) {
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.equal(i.join("aliados").get("nacionalidad"), pais);
            });
        }
        return repositorio.findAll(filtro, Sort.by(Sort.Direction.DESC, "fechaInicio"));
    }
}
