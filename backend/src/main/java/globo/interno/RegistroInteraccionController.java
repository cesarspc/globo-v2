package globo.interno;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Registro de interacciones desde el área interna (todas las rutas exigen el token del usuario). */
@RestController
public class RegistroInteraccionController {

    record PorDefecto(String tipoInstrumento, String formalizacionLegal, String reembolsable) {}

    record PlanPorDefecto(String objetivoPdd, String estrategiaPd, String politicaPublica, String programa,
                          String ods) {}

    record Opciones(List<String> tiposAccion, List<String> tiposColaboracion, List<String> estados,
                    List<String> tiposInstrumento, List<String> formalizaciones, List<String> reembolsables,
                    List<String> monedas, String monedaLocal, PorDefecto porDefecto,
                    List<PlanDeDesarrollo.Objetivo> objetivos, List<String> politicas, List<String> programas,
                    List<String> ods, PlanPorDefecto planPorDefecto,
                    List<RegistroDeInteracciones.Referencia> aliados,
                    List<RegistroDeInteracciones.Referencia> entidades) {}

    record Registrada(String codigo) {}

    record Errores(List<String> errores) {}

    private final ValidadorDeInteraccion validador;
    private final RegistroDeInteracciones registro;

    RegistroInteraccionController(ValidadorDeInteraccion validador, RegistroDeInteracciones registro) {
        this.validador = validador;
        this.registro = registro;
    }

    @GetMapping("/api/interno/opciones-interaccion")
    Opciones opciones() {
        return new Opciones(Catalogos.TIPOS_ACCION, Catalogos.TIPOS_COLABORACION, Catalogos.ESTADOS,
                Catalogos.TIPOS_INSTRUMENTO, Catalogos.FORMALIZACIONES, Catalogos.REEMBOLSABLES,
                Catalogos.MONEDAS, Catalogos.MONEDA_LOCAL,
                new PorDefecto(Catalogos.INSTRUMENTO_POR_DEFECTO, Catalogos.FORMALIZACION_POR_DEFECTO,
                        Catalogos.REEMBOLSABLE_POR_DEFECTO),
                PlanDeDesarrollo.OBJETIVOS, PlanDeDesarrollo.POLITICAS, PlanDeDesarrollo.PROGRAMAS,
                PlanDeDesarrollo.ODS,
                new PlanPorDefecto(PlanDeDesarrollo.OBJETIVO_POR_DEFECTO, PlanDeDesarrollo.ESTRATEGIA_POR_DEFECTO,
                        PlanDeDesarrollo.POLITICA_POR_DEFECTO, PlanDeDesarrollo.PROGRAMA_POR_DEFECTO,
                        PlanDeDesarrollo.ODS_POR_DEFECTO),
                registro.aliados(), registro.entidades());
    }

    @PostMapping("/api/interno/interacciones")
    ResponseEntity<?> registrar(@RequestBody NuevaInteraccion nueva, @AuthenticationPrincipal Jwt token) {
        List<String> errores = validador.validar(nueva);
        if (!errores.isEmpty()) {
            return ResponseEntity.badRequest().body(new Errores(errores));
        }
        try {
            String codigo = registro.registrar(nueva, token.getSubject());
            return ResponseEntity.status(HttpStatus.CREATED).body(new Registrada(codigo));
        } catch (TasaNoDisponible sinTasa) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new Errores(List.of(sinTasa.getMessage())));
        }
    }
}
