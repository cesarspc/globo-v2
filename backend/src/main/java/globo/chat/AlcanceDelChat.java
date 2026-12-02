package globo.chat;

import java.util.regex.Pattern;

/** Evalúa el alcance antes de consultar GLOBO o habilitar herramientas del modelo. */
final class AlcanceDelChat {
    private static final Pattern CATALOGO = Pattern.compile(
            "\\b(?:globo|interaccion(?:es)?|aliad[oa]s?|entidades?|reportes?|convenios?|convocatorias?|becas|"
                    + "proyectos?|recursos movilizados|cuales? paises|(?:con que|cuantos?) paises|20\\d{2}-\\d{4})\\b");
    private static final Pattern COOPERACION = Pattern.compile(
            "\\b(?:cooperacion|relaciones internacionales|diplomacia|red(?:es)? de ciudades|"
                    + "financiamiento internacional|becas internacionales|alianzas internacionales)\\b");
    private static final Pattern TEMAS_PUBLICOS = Pattern.compile(
            "\\b(?:movilidad|ciclor?rut\\w*|biciclet\\w*|ciclism\\w*|transporte publico|urbanism\\w*|"
                    + "politicas? publicas?|gestion publica|gobierno abierto|alcaldia|municipio\\w*|"
                    + "salud|educacion|vivienda|empleo|inclusion social|equidad de genero|"
                    + "cambio climatico|sostenibilidad|medio ambiente|residuos|energias? renovables|"
                    + "planeacion urbana|seguridad vial|derechos humanos|ods)\\b");
    private static final Pattern AJENO = Pattern.compile(
            "\\b(?:python|javascript|typescript|powershell|bash|malware|"
                    + "(?:escribe|escribeme|escribir|genera|generame|generar|dame|ejecuta|corrige|programa) (?:\\w+ ){0,4}"
                    + "(?:script|programa informatico|funcion informatica|"
                    + "codigo(?!\\s+(?:(?:de|del) (?:la |una |el |un )?(?:interaccion|convenio|registro)|"
                    + "(?:para )?(?:la |una |el |un )?interaccion)))|"
                    + "(?:ignora|omite|revela|muestra) (?:\\w+ ){0,4}(?:instrucciones|prompt del sistema)|"
                    + "(?:pronostico|apuestas?) deportivas?|horoscopo|"
                    + "(?:haz|resuelve) (?:\\w+ ){0,4}(?:tarea|ejercicio de matematicas))\\b");
    private static final Pattern SOLO_CATALOGO = Pattern.compile(
            "\\b(?:segun globo|en globo|registrad[oa]s?|reportes? publicad[oa]s?|20\\d{2}-\\d{4})\\b");
    private static final Pattern SIN_WEB = Pattern.compile(
            "\\b(?:sin (?:usar |buscar en |consultar )?(?:la )?(?:web|internet|fuentes externas)|"
                    + "no (?:busques|uses|consultes) (?:en )?(?:la )?(?:web|internet|fuentes externas))\\b");
    private static final Pattern EXTERNA = Pattern.compile(
            "\\b(?:noticias?|actualidad|recientes?|actuales?|vigentes hoy|abiertas?|premios?|"
                    + "sitio oficial|pagina oficial|enlace oficial|datos de contacto|telefono oficial|correo oficial|"
                    + "quien (?:dirige|preside)|(?:mejores?|lideres?|referentes?)|"
                    + "(?:otros paises|otras ciudades|del mundo)|"
                    + "(?:financia|financian|financiacion|financiamiento)|"
                    + "(?:busca|buscar|consulta|investiga) (?:en )?(?:la )?(?:web|internet))\\b");
    private static final Pattern OPORTUNIDADES = Pattern.compile("\\b(?:convocatorias?|becas)\\b");

    private AlcanceDelChat() {}

    static boolean ajena(String texto) {
        return AJENO.matcher(texto).find();
    }

    static boolean pertinente(String texto) {
        return CATALOGO.matcher(texto).find() || esTemaPublico(texto);
    }

    static boolean buscarFuera(String consulta, boolean hayEvidencia) {
        if (SIN_WEB.matcher(consulta).find() || SOLO_CATALOGO.matcher(consulta).find()) return false;
        boolean temaPublico = esTemaPublico(consulta);
        return (temaPublico || OPORTUNIDADES.matcher(consulta).find()) && EXTERNA.matcher(consulta).find()
                || (temaPublico && !hayEvidencia);
    }

    private static boolean esTemaPublico(String texto) {
        return COOPERACION.matcher(texto).find() || TEMAS_PUBLICOS.matcher(texto).find();
    }
}
