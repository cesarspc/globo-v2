package globo.resumen;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Arma la edición del día cada mañana. Hora y zona: 6:00 a. m. de Bogotá, configurable con RESUMEN_CRON. */
@Component
class ProgramadorDelResumen {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final ArmadoDeEdicion armado;

    ProgramadorDelResumen(ArmadoDeEdicion armado) {
        this.armado = armado;
    }

    @Scheduled(cron = "${resumen.cron}", zone = "America/Bogota")
    void armarLaEdicionDeHoy() {
        armado.armar(LocalDate.now(BOGOTA));
    }
}
