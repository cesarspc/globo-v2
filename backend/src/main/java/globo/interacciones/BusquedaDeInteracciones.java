package globo.interacciones;

import globo.busqueda.PatronDeBusqueda;
import jakarta.persistence.criteria.JoinType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/**
 * La búsqueda pública de interacciones. La usan el portal (por {@code /api/interacciones}) y el MCP de GLOBO, para que
 * los dos den los mismos resultados con los mismos filtros. Orden: de la más reciente a la más antigua.
 */
@Service
public class BusquedaDeInteracciones {

    /** Los filtros de la búsqueda. Todos son opcionales; un filtro en null no se aplica. */
    public record Filtros(String texto, String estado, Integer anio, String entidad, String pais, String programa,
                          String aliado, Boolean esAplicacion) {}

    private static final Sort ORDEN = Sort.by(Sort.Order.desc("fechaInicio"), Sort.Order.desc("codigo"));
    private static final Sort ORDEN_REGISTRO = Sort.by(Sort.Order.desc("fechaRegistro"), Sort.Order.desc("codigo"));

    private final InteraccionRepository repositorio;

    BusquedaDeInteracciones(InteraccionRepository repositorio) {
        this.repositorio = repositorio;
    }

    public List<Interaccion> buscar(Filtros filtros) {
        return repositorio.findAll(especificacion(filtros), ORDEN);
    }

    /** Una página de resultados. La primera página es la 0. */
    public Page<Interaccion> buscar(Filtros filtros, int pagina, int tamano) {
        return buscar(filtros, pagina, tamano, false);
    }

    Page<Interaccion> buscar(Filtros filtros, int pagina, int tamano, boolean porRegistro) {
        Sort orden = porRegistro ? ORDEN_REGISTRO : ORDEN;
        return repositorio.findAll(especificacion(filtros), PageRequest.of(pagina, tamano, orden));
    }

    public Optional<Interaccion> porCodigo(String codigo) {
        return repositorio.findByCodigo(codigo);
    }

    private static Specification<Interaccion> especificacion(Filtros f) {
        Specification<Interaccion> filtro = Specification.unrestricted();
        if (f.texto() != null) {
            String patron = PatronDeBusqueda.contiene(f.texto());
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
        if (f.estado() != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("estado"), f.estado()));
        }
        if (f.esAplicacion() != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("esAplicacion"), f.esAplicacion()));
        }
        if (f.anio() != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.between(i.<LocalDate>get("fechaInicio"),
                    LocalDate.of(f.anio(), 1, 1), LocalDate.of(f.anio(), 12, 31)));
        }
        if (f.entidad() != null) {
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.equal(i.join("entidades").get("nombre"), f.entidad());
            });
        }
        if (f.aliado() != null) {
            String patron = PatronDeBusqueda.contiene(f.aliado());
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.like(cb.lower(i.join("aliados").get("nombre")), patron, PatronDeBusqueda.ESCAPE);
            });
        }
        if (f.programa() != null) {
            filtro = filtro.and((i, consulta, cb) -> cb.equal(i.get("programa"), f.programa()));
        }
        if (f.pais() != null) {
            filtro = filtro.and((i, consulta, cb) -> {
                consulta.distinct(true);
                return cb.equal(i.join("aliados").get("nacionalidad"), f.pais());
            });
        }
        return filtro;
    }
}
