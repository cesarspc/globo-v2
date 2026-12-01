package globo.busqueda;

/**
 * Patrón para buscar un texto con LIKE: en minúsculas y con los comodines "%" y "_" escapados, de modo que se
 * busquen como texto normal. No ignora los acentos, para ser portable a Oracle 19c.
 */
public final class PatronDeBusqueda {

    /** Carácter de escape que hay que declarar en el LIKE (ESCAPE '\'). */
    public static final char ESCAPE = '\\';

    private PatronDeBusqueda() {}

    public static String contiene(String texto) {
        String escapado = texto.toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
