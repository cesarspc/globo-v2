package globo.mapa;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Las coordenadas de los países, leídas del archivo paises.txt. Se busca por nombre sin importar los acentos ni las
 * mayúsculas, porque así vienen escritos los países de los aliados ("ESPAÑA", "PAISES BAJOS").
 */
@Component
class PaisesDelMundo {

    record Coordenadas(double latitud, double longitud) {}

    private final Map<String, Coordenadas> porNombre = new HashMap<>();

    PaisesDelMundo() throws IOException {
        try (BufferedReader lector = new BufferedReader(
                new InputStreamReader(new ClassPathResource("paises.txt").getInputStream(), StandardCharsets.UTF_8))) {
            lector.lines().filter(linea -> !linea.isBlank() && !linea.startsWith("#")).forEach(this::leer);
        }
    }

    /** Una línea: NOMBRE|OTRO NOMBRE;latitud;longitud */
    private void leer(String linea) {
        String[] partes = linea.split(";");
        Coordenadas coordenadas = new Coordenadas(Double.parseDouble(partes[1]), Double.parseDouble(partes[2]));
        for (String nombre : partes[0].split("\\|")) {
            porNombre.put(nombre, coordenadas);
        }
    }

    Optional<Coordenadas> coordenadasDe(String nacionalidad) {
        return Optional.ofNullable(porNombre.get(normalizar(nacionalidad)));
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ")
                .trim()
                .toUpperCase(Locale.ROOT);
    }
}
