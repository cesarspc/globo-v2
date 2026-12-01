package globo.interno;

import java.math.BigDecimal;
import java.time.LocalDate;

/** De dónde salen las tasas de cambio. Lanza una excepción si no puede consultarlas. */
public interface ProveedorDeTasas {

    /** La TRM vigente en la fecha: pesos colombianos por dólar. */
    BigDecimal trmDelDolar(LocalDate fecha);

    /** Cuántos dólares vale un euro. */
    BigDecimal dolaresPorEuro();
}
