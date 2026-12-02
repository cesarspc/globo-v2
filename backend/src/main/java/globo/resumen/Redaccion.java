package globo.resumen;

import java.time.LocalDate;

/**
 * Lo que el modelo dice de un candidato: su tipo, por qué importa y, si el texto lo confirma, contacto y plazo.
 * {@code responde} es la posición (desde 0) de la referencia a la que responde, o nulo si no responde a ninguna.
 */
public record Redaccion(int indice, String tipo, String relevancia, String contacto, LocalDate plazo,
                        Integer responde) {

    public Redaccion(int indice, String tipo, String relevancia, String contacto, LocalDate plazo) {
        this(indice, tipo, relevancia, contacto, plazo, null);
    }
}
