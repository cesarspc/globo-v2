package globo.interno;

/** No se pudo consultar la tasa de cambio de hoy y tampoco hay una guardada. */
public class TasaNoDisponible extends RuntimeException {

    public TasaNoDisponible(Throwable causa) {
        super("No se pudo consultar la TRM de hoy. Intente de nuevo más tarde", causa);
    }
}
