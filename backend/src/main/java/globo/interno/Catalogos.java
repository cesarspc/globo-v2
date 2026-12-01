package globo.interno;

import java.util.List;

/** Opciones de los desplegables del formulario, definidas una sola vez (valores de DESIGN.md). */
final class Catalogos {

    static final List<String> TIPOS_ACCION = List.of(
            "DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO", "COOPERACION INTERNACIONAL", "MISION", "COOPERACION COL-COL");

    static final List<String> TIPOS_COLABORACION = List.of(
            "EVENTO/CAMPAÑA", "ALIANZAS", "BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO", "ASISTENCIA TECNICA",
            "CURSO/CAPACITACION", "CONVENIO DE COOPERACION", "PREMIO", "PUBLICACION", "DONACION");

    static final List<String> ESTADOS = List.of(
            "VIGENTE", "TERMINADO", "PROPUESTA APLICACION REU INTRODUCCION", "NO ACEPTADO");

    static final List<String> TIPOS_INSTRUMENTO = List.of(
            "Sin tipo de instrumento", "Memorando de Entendimiento", "Carta o Memorando de intención", "Convenio",
            "Acuerdo", "Protocolo");

    static final List<String> FORMALIZACIONES = List.of(
            "NO ES NECESARIA", "CON FORMALIZACION", "SIN FORMALIZACION", "EN TRAMITE");

    static final List<String> REEMBOLSABLES = List.of("N/A", "Si", "No");

    static final String MONEDA_LOCAL = "PESO COLOMBIANO";
    static final String DOLAR = "USD DOLAR AMERICANO";
    static final String EURO = "EURO";

    static final List<String> MONEDAS = List.of(DOLAR, EURO, MONEDA_LOCAL);

    // Valores por defecto al registrar: los más frecuentes del reporte de GLOBO 1.0.
    static final String INSTRUMENTO_POR_DEFECTO = "Sin tipo de instrumento";
    static final String FORMALIZACION_POR_DEFECTO = "NO ES NECESARIA";
    static final String REEMBOLSABLE_POR_DEFECTO = "N/A";

    /** El valor si llegó, o el valor por defecto si no. */
    static String oPorDefecto(String valor, String porDefecto) {
        return valor == null || valor.isBlank() ? porDefecto : valor;
    }

    private Catalogos() {}
}
