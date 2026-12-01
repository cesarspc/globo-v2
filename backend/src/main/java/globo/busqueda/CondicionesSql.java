package globo.busqueda;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Arma el WHERE de una consulta SQL con los filtros que llegan, sin importar cuáles. Los nombres de columna deben ser
 * constantes del código (nunca texto del usuario); los valores van siempre como parámetros.
 */
public final class CondicionesSql {

    private final List<String> condiciones = new ArrayList<>();
    private final Map<String, Object> parametros = new HashMap<>();

    /** Agrega "columna = valor" si el valor llegó. */
    public CondicionesSql igual(String columna, String parametro, String valor) {
        if (valor != null) {
            condiciones.add(columna + " = :" + parametro);
            parametros.put(parametro, valor);
        }
        return this;
    }

    /** Agrega la condición, que usa ":parametro", si el valor llegó. La condición debe ser una constante del código. */
    public CondicionesSql si(String condicion, String parametro, Object valor) {
        if (valor != null) {
            condiciones.add(condicion);
            parametros.put(parametro, valor);
        }
        return this;
    }

    /** Agrega una búsqueda del texto dentro de la columna, sin importar las mayúsculas, si el texto llegó. */
    public CondicionesSql contiene(String columna, String parametro, String texto) {
        if (texto != null) {
            condiciones.add("LOWER(" + columna + ") LIKE :" + parametro + " ESCAPE '" + PatronDeBusqueda.ESCAPE + "'");
            parametros.put(parametro, PatronDeBusqueda.contiene(texto));
        }
        return this;
    }

    /** "WHERE ... " con un espacio al final, o vacío si no llegó ningún filtro. */
    public String donde() {
        return condiciones.isEmpty() ? "" : "WHERE " + String.join(" AND ", condiciones) + " ";
    }

    public Map<String, Object> parametros() {
        return parametros;
    }
}
