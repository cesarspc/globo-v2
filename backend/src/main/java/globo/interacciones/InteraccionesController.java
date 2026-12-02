package globo.interacciones;

import globo.interacciones.BusquedaDeInteracciones.Filtros;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class InteraccionesController {
    record Pagina(List<Interaccion> filas, long total) {}

    private final BusquedaDeInteracciones busqueda;

    InteraccionesController(BusquedaDeInteracciones busqueda) {
        this.busqueda = busqueda;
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
        return busqueda.buscar(new Filtros(texto, estado, anio, entidad, pais, programa, aliado, esAplicacion));
    }

    @GetMapping("/api/interacciones/pagina")
    Pagina paginar(@ModelAttribute Filtros filtros,
                   @RequestParam(defaultValue = "0") int pagina,
                   @RequestParam(defaultValue = "10") int tamano,
                   @RequestParam(defaultValue = "false") boolean porRegistro) {
        if (pagina < 0 || tamano < 1 || tamano > 100 || pagina > Integer.MAX_VALUE / tamano) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Página o tamaño fuera de rango.");
        }
        var resultados = busqueda.buscar(filtros, pagina, tamano, porRegistro);
        return new Pagina(resultados.getContent(), resultados.getTotalElements());
    }
}
