package globo.interno;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Cuántos pesos vale una unidad de cada moneda hoy. Se consulta la TRM; si no se puede, se usa la última tasa que
 * se guardó. Si tampoco hay una guardada, falla.
 */
@Service
public class TasasDeCambio {

    private final ProveedorDeTasas proveedor;
    private final JdbcClient jdbc;

    TasasDeCambio(ProveedorDeTasas proveedor, JdbcClient jdbc) {
        this.proveedor = proveedor;
        this.jdbc = jdbc;
    }

    public BigDecimal tasaEnPesos(String moneda) {
        if (Catalogos.MONEDA_LOCAL.equals(moneda)) {
            return BigDecimal.ONE;
        }
        BigDecimal tasa;
        try {
            BigDecimal trm = proveedor.trmDelDolar(LocalDate.now());
            tasa = Catalogos.DOLAR.equals(moneda) ? trm : proveedor.dolaresPorEuro().multiply(trm);
            tasa = tasa.setScale(6, RoundingMode.HALF_UP);
        } catch (RuntimeException fallo) {
            return ultimaGuardada(moneda).orElseThrow(() -> new TasaNoDisponible(fallo));
        }
        guardar(moneda, tasa);
        return tasa;
    }

    private Optional<BigDecimal> ultimaGuardada(String moneda) {
        return jdbc.sql("SELECT valor_en_pesos FROM tasa_de_cambio WHERE moneda = :moneda")
                .param("moneda", moneda)
                .query(BigDecimal.class)
                .optional();
    }

    /** Actualiza la tasa guardada de la moneda, o la crea la primera vez (sin MERGE, que no es igual en todos los motores). */
    private void guardar(String moneda, BigDecimal tasa) {
        int actualizadas = jdbc.sql("UPDATE tasa_de_cambio SET valor_en_pesos = :tasa, fecha = :hoy "
                        + "WHERE moneda = :moneda")
                .param("tasa", tasa).param("hoy", LocalDate.now()).param("moneda", moneda)
                .update();
        if (actualizadas == 0) {
            jdbc.sql("INSERT INTO tasa_de_cambio (moneda, valor_en_pesos, fecha) VALUES (:moneda, :tasa, :hoy)")
                    .param("moneda", moneda).param("tasa", tasa).param("hoy", LocalDate.now())
                    .update();
        }
    }
}
