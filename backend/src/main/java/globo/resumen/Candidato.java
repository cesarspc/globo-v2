package globo.resumen;

import java.time.LocalDate;

/** Una novedad que una fuente publicó y que todavía no se ha explicado ni aceptado en la edición. */
public record Candidato(String titulo, String enlace, LocalDate fecha, String extracto, String fuente) {}
