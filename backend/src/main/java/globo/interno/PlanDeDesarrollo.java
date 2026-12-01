package globo.interno;

import java.util.List;
import java.util.Optional;

/**
 * Listas del plan de desarrollo a las que se alinea una interacción, definidas una sola vez.
 * Objetivos, estrategias, políticas y programas son los valores del reporte de GLOBO 1.0, tal como están escritos
 * (incluidos sus errores de digitación, para que coincidan con los datos existentes). Los ODS son los 17 con su nombre
 * oficial en español. Cuando haya listas oficiales completas, se cambian aquí.
 */
public final class PlanDeDesarrollo {

    /** Un objetivo con las estrategias que le pertenecen: cada estrategia es de un solo objetivo. */
    public record Objetivo(String nombre, List<String> estrategias) {}

    public static final List<Objetivo> OBJETIVOS = List.of(
            new Objetivo("1. Bogotá avanza en su seguridad", List.of(
                    "Convivencia pacífica con confianza, cultura ciudadana y prevención y atención a violencias basadas en género",
                    "Espacio público óptimo y movilidad segura",
                    "Seguridad y justicia fortalecidas")),
            new Objetivo("2. Bogotá confía en su bien-estar", List.of(
                    "¡Bogotá, una ciudad con menos pobreza, sin hambre y sin exclusión!",
                    "¡Bogotá, una ciudad saludable con bien-estar!",
                    "¡Todas y todos con derecho a la misma ciudad!")),
            new Objetivo("3. Bogotá confía en su potencial", List.of(
                    "Estrategia de Internacionalización",
                    "La educación como derecho y pilar de desarrollo para el presente y el futuro",
                    "Transformación digital y la innovación, como motor de desarrollo económico y social de Bogotá")),
            new Objetivo("4. Bogotá ordena su territorio y avanza en su acción climática", List.of(
                    "Bogotá le apuesta a un desarrollo urbano-rural integral y sostenible",
                    "Bogotá le apuesta a un hábitat incluyente",
                    "Bogotá protege el ambiente y se compromete con la acción climática")),
            new Objetivo("5. Bogotá confía en su gobierno", List.of(
                    "¡Bogotá se fortalece con un Gobierno abierto, cercano, eficiente, transparente e íntegro!")));

    public static final List<String> POLITICAS = List.of(
            "5. Deporte, Recreación, Actividad Física, Parques y Escenarios para Bogotá.",
            "6. Economía Cultural y Creativa.",
            "8. Productividad, Competitividad y Desarrollo Socioeconómico de Bogotá D.C. 2011-2038 (Incluye Política pública de financiación y democratización del crédito en Bogotá, D.C)",
            "11. Ciencia, Tecnología e Innovación.",
            "18. Integral de Derechos Humanos",
            "19. Espacio Público",
            "22. Movilidad Motorizada de Cero y Bajas Emisiones",
            "24. Estrategia para implementación de los objetivos de desarrollo sostenible ODS",
            "30. Distrital de Convivencia y Seguridad Ciudadana",
            "Acción Climatica",
            "Afro-Palenquero",
            "BTI BOGOTA TERRITORIO INTELIGENTE",
            "Bienestar Animal",
            "CTI CIENCIA TECNOLOGIA E INNOVACION",
            "Cultura Ciudadana",
            "Derechos Humanos",
            "Economía Cultural",
            "Educación",
            "Espacio Público",
            "Hábitat",
            "LEO",
            "Migrantes",
            "Mujeres",
            "No aplica",
            "Salud Mental",
            "Seguridad",
            "Servicio a la Ciudadanía",
            "Transparencia",
            "Turismo");

    public static final List<String> PROGRAMAS = List.of(
            "1.02. Cero tolerancia a las violencias contra las mujeres y basadas en género",
            "1.03. Desmantelamiento de estructuras criminales y delincuenciales con mejores capacidades y activos tecnológicos",
            "1.05. Espacio público seguro e inclusivo",
            "1.06. Movilidad segura e inclusiva",
            "2.09. Reduccion de formas extremas de exclusion",
            "2.10. Salud Pública Integrada e Integral",
            "2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural",
            "2.15. Bogotá protege todas las formas de vida",
            "3.16. La educación como eje del potencial humano",
            "3.18. Ciencia, tecnología e innovación-CTel para desarrollar nuestro potencial y promover el de nuestros vecinos regionales",
            "3.22. Bogotá, una ciudad de puertas abiertas al mundo",
            "4.23. Ordenamiento territorial sostenible, equlibrado y participativo",
            "4.24. Revitalización y renovación urbana y rural con inclusión",
            "4.25. Aumento de la resiliencia al cambio climático y reduccion de la vulnerabilidad",
            "4.26. Movilidad Sostenible",
            "4.27. Gestión del riesgo de desastres para un territorio seguro",
            "5.35. Bogotá ciudad inteligente",
            "5.36. Innovación Pública para la generación de confianza ciudadana",
            "Bogotá territorio de paz y atención integral a las víctimas del conflicto armado",
            "Igualdad de oportunidades y desarrollo de capacidades para las mujeres",
            "No Aplica",
            "Sistema Distrital de Cuidado");

    public static final List<String> ODS = List.of(
            "1. Fin de la pobreza",
            "2. Hambre cero",
            "3. Salud y Bienestar",
            "4. Educación de calidad",
            "5. Equidad de género",
            "6. Agua limpia y saneamiento",
            "7. Energía asequible y no contaminante",
            "8. Trabajo decente y crecimiento económico",
            "9. Industria, innovación e infraestructura",
            "10. Reducción de las desigualdades",
            "11. Ciudades y comunidades sostenibles",
            "12. Producción y consumo responsables",
            "13. Acción por el clima",
            "14. Vida submarina",
            "15. Vida de ecosistemas terrestres",
            "16. Paz, justicia e instituciones sólidas",
            "17. Alianzas para lograr los objetivos");

    // Valores por defecto al registrar: la combinación más frecuente del reporte (la de la estrategia de internacionalización).
    static final String OBJETIVO_POR_DEFECTO = "3. Bogotá confía en su potencial";
    static final String ESTRATEGIA_POR_DEFECTO = "Estrategia de Internacionalización";
    static final String POLITICA_POR_DEFECTO = "No aplica";
    static final String PROGRAMA_POR_DEFECTO = "3.22. Bogotá, una ciudad de puertas abiertas al mundo";
    static final String ODS_POR_DEFECTO = "17. Alianzas para lograr los objetivos";

    private PlanDeDesarrollo() {}

    static Optional<Objetivo> objetivo(String nombre) {
        return OBJETIVOS.stream().filter(o -> o.nombre().equals(nombre)).findFirst();
    }

    static boolean esEstrategia(String nombre) {
        return OBJETIVOS.stream().anyMatch(o -> o.estrategias().contains(nombre));
    }
}
