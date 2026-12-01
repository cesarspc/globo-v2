package globo.interno;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;

/**
 * Tasas de fuentes públicas, sin cuenta ni clave:
 * la TRM, de los datos abiertos de la Superfinanciera (datos.gov.co), y la tasa euro-dólar, del Banco Central Europeo
 * (por el servicio Frankfurter). El BCE no publica una tasa euro-peso, por eso el euro se convierte en dos pasos.
 */
public class ProveedorDeTasasPublico implements ProveedorDeTasas {

    private final RestClient cliente;
    private final String urlTrm;
    private final String urlEuro;

    public ProveedorDeTasasPublico(RestClient cliente, String urlTrm, String urlEuro) {
        this.cliente = cliente;
        this.urlTrm = urlTrm;
        this.urlEuro = urlEuro;
    }

    /** La TRM más reciente que ya está vigente en la fecha: cubre fines de semana y festivos. */
    @Override
    public BigDecimal trmDelDolar(LocalDate fecha) {
        List<Map<String, String>> filas = cliente.get()
                .uri(urlTrm + "?$where={filtro}&$order={orden}&$limit=1",
                        "vigenciadesde <= '" + fecha + "T00:00:00.000'", "vigenciadesde DESC")
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, String>>>() {});
        if (filas == null || filas.isEmpty()) {
            throw new IllegalStateException("La fuente no devolvió una TRM vigente para " + fecha);
        }
        return new BigDecimal(filas.get(0).get("valor"));
    }

    @Override
    @SuppressWarnings("unchecked")
    public BigDecimal dolaresPorEuro() {
        Map<String, Object> respuesta = cliente.get()
                .uri(urlEuro + "?base=EUR&symbols=USD")
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        if (respuesta == null || !(respuesta.get("rates") instanceof Map<?, ?> tasas) || tasas.get("USD") == null) {
            throw new IllegalStateException("La fuente no devolvió la tasa euro-dólar");
        }
        return new BigDecimal(tasas.get("USD").toString());
    }
}
