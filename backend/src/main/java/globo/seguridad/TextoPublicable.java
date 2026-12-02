package globo.seguridad;

import java.util.Arrays;
import java.util.regex.Pattern;

/** Detecta identificadores explícitos en la narración destinada a todos los canales públicos. */
public final class TextoPublicable {
    private static final Pattern CONTACTO = Pattern.compile(
            "[\\w.+-]+@[\\w.-]+\\.[\\p{L}]{2,}|\\b(?:cédula|cedula|c\\.c\\.)\\s*(?:de ciudadanía)?\\s*[:#]?\\s*\\d[\\d.]{4,}",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    public static final String MENSAJE = "Quita correos y números de cédula del texto que se publicará.";

    private TextoPublicable() {}

    public static boolean incluyeIdentificadores(String... textos) {
        return Arrays.stream(textos).anyMatch(texto -> texto != null && CONTACTO.matcher(texto).find());
    }
}
