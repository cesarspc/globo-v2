package globo.resumen;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.scheduling.support.SimpleTriggerContext;

@SpringBootTest
class ProgramadorDelResumenTest {

    @Autowired
    ScheduledTaskHolder tareas;

    @Test
    void elProgramadorDiarioCorreALas6DeLaManianaDeBogota() {
        List<CronTask> delResumen = tareas.getScheduledTasks().stream()
                .map(ScheduledTask::getTask)
                .filter(CronTask.class::isInstance).map(CronTask.class::cast)
                .filter(t -> t.getRunnable().toString().contains("ProgramadorDelResumen"))
                .toList();
        assertThat(delResumen).hasSize(1);

        // A las 5:00 a. m. de Bogotá (UTC-5) la próxima ejecución es a las 6:00 a. m. de Bogotá, es decir 11:00 UTC.
        var cincoDeLaManiana = new SimpleTriggerContext(
                Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC));
        assertThat(delResumen.get(0).getTrigger().nextExecution(cincoDeLaManiana))
                .isEqualTo(Instant.parse("2026-12-02T11:00:00Z"));

        // A las 7:00 a. m. de Bogotá ya pasó la hora de hoy: la próxima es mañana a la misma hora.
        var sieteDeLaManiana = new SimpleTriggerContext(
                Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC));
        assertThat(delResumen.get(0).getTrigger().nextExecution(sieteDeLaManiana))
                .isEqualTo(Instant.parse("2026-12-03T11:00:00Z"));
    }
}
