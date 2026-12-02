package globo.resumen;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Lectura de feeds RSS contra un servidor local: la prueba no sale a internet. */
class FuentesRssTest {

    static final String RSS = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>Feed de prueba</title>
              <item><title>Primera noticia</title><link>https://example.org/uno</link>
                <pubDate>Thu, 26 Nov 2026 07:00:00 -0500</pubDate>
                <description>&lt;p&gt;Texto &lt;b&gt;con&lt;/b&gt; etiquetas&lt;/p&gt;</description></item>
              <item><title>Segunda noticia</title><link>https://example.org/dos</link>
                <pubDate>Fri, 27 Nov 2026 12:00:00 +0000</pubDate><description>Otro texto</description></item>
              <item><title>Tercera noticia</title><link>https://example.org/tres</link>
                <pubDate>Sat, 28 Nov 2026 12:00:00 +0000</pubDate><description>No debe entrar</description></item>
            </channel></rss>
            """;

    HttpServer servidor;
    final AtomicReference<String> agente = new AtomicReference<>();

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/bueno", i -> responder(i, 200, RSS.getBytes(UTF_8), false));
        servidor.createContext("/comprimido", i -> responder(i, 200, comprimir(RSS.getBytes(UTF_8)), false));
        servidor.createContext("/error", i -> responder(i, 503, "No disponible".getBytes(UTF_8), false));
        servidor.createContext("/roto", i -> responder(i, 200, "<rss><channel><item><title>sin cerrar".getBytes(UTF_8), false));
        servidor.createContext("/doctype", i -> responder(i, 200, ("""
                <?xml version="1.0"?><!DOCTYPE rss [<!ENTITY secreto SYSTEM "file:///etc/passwd">]>
                <rss version="2.0"><channel><item><title>&secreto;</title><link>https://example.org/x</link></item></channel></rss>
                """).getBytes(UTF_8), false));
        servidor.createContext("/agente", i -> {
            agente.set(i.getRequestHeaders().getFirst("User-Agent"));
            responder(i, 200, RSS.getBytes(UTF_8), false);
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    String url(String ruta) {
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + ruta;
    }

    static void responder(com.sun.net.httpserver.HttpExchange intercambio, int codigo, byte[] cuerpo, boolean x)
            throws java.io.IOException {
        try (intercambio) {
            intercambio.getResponseHeaders().set("Content-Type", "application/rss+xml");
            intercambio.sendResponseHeaders(codigo, cuerpo.length);
            intercambio.getResponseBody().write(cuerpo);
        }
    }

    static byte[] comprimir(byte[] datos) throws java.io.IOException {
        var salida = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(salida)) {
            gzip.write(datos);
        }
        return salida.toByteArray();
    }

    @Test
    void laFuenteRssEntregaTitularEnlaceFechaYExtractoDeCadaElemento() {
        var fuentes = new FuentesRss(List.of("Fuente de prueba|" + url("/bueno")), 2);

        Lectura lectura = fuentes.leer();

        assertThat(lectura.fallidas()).isZero();
        assertThat(lectura.total()).isEqualTo(1);
        // Solo los 2 primeros de cada fuente, el tope configurado.
        assertThat(lectura.candidatos()).containsExactly(
                new Candidato("Primera noticia", "https://example.org/uno", LocalDate.of(2026, 11, 26),
                        "Texto con etiquetas", "Fuente de prueba"),
                new Candidato("Segunda noticia", "https://example.org/dos", LocalDate.of(2026, 11, 27),
                        "Otro texto", "Fuente de prueba"));

        // Algunas fuentes (como Noticias ONU) responden el feed comprimido aunque no se lo pidamos.
        var comprimido = new FuentesRss(List.of("Comprimida|" + url("/comprimido")), 2).leer();
        assertThat(comprimido.fallidas()).isZero();
        assertThat(comprimido.candidatos()).extracting(Candidato::titulo)
                .containsExactly("Primera noticia", "Segunda noticia");
    }

    @Test
    void unaFuenteQueRespondeErrorOConXmlMalFormadoSeReportaComoFallida() {
        var fuentes = new FuentesRss(List.of(
                "Con error|" + url("/error"),
                "Mal formada|" + url("/roto"),
                "Con entidad externa|" + url("/doctype"),
                "Apagada|http://127.0.0.1:1/feed",
                "Buena|" + url("/bueno")), 10);

        Lectura lectura = fuentes.leer();

        assertThat(lectura.total()).isEqualTo(5);
        assertThat(lectura.fallidas()).isEqualTo(4);
        assertThat(lectura.candidatos()).extracting(Candidato::fuente).containsOnly("Buena");
        assertThat(lectura.candidatos()).hasSize(3);
    }

    @Test
    void laConsultaSeIdentificaComoGloboBogota() {
        new FuentesRss(List.of("Prueba|" + url("/agente")), 1).leer();

        assertThat(agente.get()).contains("GLOBO Bogota");
    }
}
