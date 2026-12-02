package globo.resumen;

import java.util.List;

/** Lo que entregaron las fuentes: sus candidatos, cuántas fuentes se consultaron y cuántas fallaron. */
public record Lectura(List<Candidato> candidatos, int fallidas, int total) {}
