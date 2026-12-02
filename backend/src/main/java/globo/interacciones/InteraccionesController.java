package globo.interacciones;

import globo.busqueda.PatronDeBusqueda;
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
                             @RequestParam(required = false) String programa,
                             @RequestParam(required = false) String aliado,
                             @RequestParam(required = false) String texto,
                             @RequestParam(required = false) Boolean esAplicacion) {
        Specification<Interaccion> filtro = Specification.unrestricted();
        if (texto != null) {
            String patron = PatronDeBusqueda.contiene(texto);
            char escape = PatronDeBusqueda.ESCAPE;
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.or(
                        cb.like(cb.lower(i.get("codigo")), patron, escape),
                        cb.like(cb.lower(i.get("nombre")), patron, escape),
                        cb.like(cb.lower(i.get("descripcion")), patron, escape),
                        cb.like(cb.lower(i.get("comentarios")), patron, escape),
                        cb.like(cb.lower(i.join("aliados", JoinType.LEFT).get("nombre")), patron, escape),
                        cb.like(cb.lower(i.join("entidades", JoinType.LEFT).get("nombre")), patron, escape));
            });
        }
        if (estado != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("estado"), estado));
        }
        if (esAplicacion != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("esAplicacion"), esAplicacion));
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
        if (aliado != null) {
            String patron = PatronDeBusqueda.contiene(aliado);
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.like(cb.lower(i.join("aliados").get("nombre")), patron, PatronDeBusqueda.ESCAPE);
            });
        }
        if (programa != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("programa"), programa));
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
