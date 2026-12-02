package globo.interacciones;

import globo.interacciones.BusquedaDeInteracciones.Filtros;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InteraccionesController {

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
}
