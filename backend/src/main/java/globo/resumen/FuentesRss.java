package globo.resumen;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Lee el catálogo de fuentes del resumen: feeds RSS 2.0 configurados como "Nombre|dirección". Cada fuente que falla
 * (no responde, da error o su XML no sirve) se cuenta como fallida y no impide leer las demás.
 */
@Component
class FuentesRss implements FuentesDeNovedades {

    private static final Logger LOG = LoggerFactory.getLogger(FuentesRss.class);
    /** Varias fuentes bloquean a los clientes anónimos: la consulta dice quién es, sin datos personales. */
    private static final String AGENTE = "GLOBO Bogota (sistema de informacion de relaciones internacionales)";
    private static final int MAX_BYTES = 3_000_000;
    private static final int MAX_EXTRACTO = 400;

    private record Fuente(String nombre, String url) {}

    private final List<Fuente> fuentes;
    private final int maxPorFuente;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    FuentesRss(@Value("${resumen.fuentes}") List<String> fuentes, @Value("${resumen.max-por-fuente}") int maxPorFuente) {
        this.fuentes = fuentes.stream().map(String::strip).filter(f -> !f.isEmpty()).map(f -> {
            int corte = f.indexOf('|');
            return new Fuente(f.substring(0, corte).strip(), f.substring(corte + 1).strip());
        }).toList();
        this.maxPorFuente = maxPorFuente;
    }

    @Override
    public Lectura leer() {
        List<Candidato> candidatos = new ArrayList<>();
        int fallidas = 0;
        for (Fuente fuente : fuentes) {
            try {
                candidatos.addAll(leer(fuente));
            } catch (Exception fallo) {
                fallidas++;
                LOG.warn("resumen_fuente_fallida fuente={} causa={}", fuente.nombre(), fallo.getClass().getSimpleName());
            }
        }
        return new Lectura(candidatos, fallidas, fuentes.size());
    }

    private List<Candidato> leer(Fuente fuente) throws Exception {
        var peticion = HttpRequest.newBuilder(URI.create(fuente.url())).timeout(Duration.ofSeconds(15))
                .header("User-Agent", AGENTE).header("Accept", "application/rss+xml, application/xml, text/xml").GET().build();
        HttpResponse<byte[]> respuesta;
        try {
            respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
            throw interrumpido;
        }
        if (respuesta.statusCode() / 100 != 2) {
            throw new IOException("estado " + respuesta.statusCode());
        }
        byte[] cuerpo = respuesta.body();
        if (cuerpo.length > MAX_BYTES) {
            throw new IOException("feed demasiado grande");
        }
        // Algunas fuentes envían el feed comprimido aunque no se lo hayamos pedido.
        boolean comprimido = cuerpo.length > 2 && (cuerpo[0] & 0xff) == 0x1f && (cuerpo[1] & 0xff) == 0x8b;
        try (InputStream entrada = comprimido ? new GZIPInputStream(new ByteArrayInputStream(cuerpo))
                : new ByteArrayInputStream(cuerpo)) {
            return elementos(fuente, entrada);
        }
    }

    private List<Candidato> elementos(Fuente fuente, InputStream entrada) throws Exception {
        var fabrica = DocumentBuilderFactory.newInstance();
        // Sin DOCTYPE no hay entidades externas: un feed no puede leer archivos ni consultar otras direcciones.
        fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        fabrica.setXIncludeAware(false);
        fabrica.setExpandEntityReferences(false);
        NodeList items = fabrica.newDocumentBuilder().parse(entrada).getElementsByTagName("item");

        List<Candidato> candidatos = new ArrayList<>();
        for (int i = 0; i < items.getLength() && candidatos.size() < maxPorFuente; i++) {
            Element item = (Element) items.item(i);
            String titulo = texto(item, "title");
            String enlace = texto(item, "link");
            if (titulo.isEmpty() || !enlace.startsWith("http")) {
                continue;
            }
            candidatos.add(new Candidato(titulo, enlace, fecha(texto(item, "pubDate")),
                    extracto(texto(item, "description")), fuente.nombre()));
        }
        return candidatos;
    }

    private static String texto(Element item, String etiqueta) {
        NodeList nodos = item.getElementsByTagName(etiqueta);
        return nodos.getLength() == 0 ? "" : nodos.item(0).getTextContent().strip();
    }

    private static LocalDate fecha(String pubDate) {
        try {
            return OffsetDateTime.parse(pubDate, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate();
        } catch (RuntimeException sinFecha) {
            return null;
        }
    }

    private static String extracto(String descripcion) {
        String limpio = descripcion.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").strip();
        return limpio.length() <= MAX_EXTRACTO ? limpio : limpio.substring(0, MAX_EXTRACTO);
    }
}
