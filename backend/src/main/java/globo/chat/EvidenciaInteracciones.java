package globo.chat;

import globo.busqueda.PatronDeBusqueda;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class EvidenciaInteracciones {

    record Fuente(String codigo, String titulo) {}
    record Evidencia(String contexto, List<Fuente> fuentes, boolean suficiente) {}
    private record Dato(int id, String codigo, String nombre, String descripcion, String estado,
                        LocalDate inicio, LocalDate fin, BigDecimal valor) {}
    private record Filtros(List<String> codigos, List<Integer> anios, List<String> paises,
                           String estado, List<String> terminos, boolean convocatoria, boolean rango) {}

    private static final Pattern CODIGO = Pattern.compile("\\b20\\d{2}-\\d{4}\\b");
    private static final Pattern ANIO = Pattern.compile("\\b20\\d{2}\\b");
    private static final Pattern CUENTA = Pattern.compile("\\b(cuant[oa]s?|numero de|cantidad de|conteo|total de)\\b");
    private static final Pattern RECURSOS = Pattern.compile("\\b(recursos|dinero|presupuesto|monto|inversion|pesos|movilizo|aportes|cop)\\b");
    private static final Pattern COMPARA = Pattern.compile("\\b(compara\\w*|comparacion|versus|vs)\\b");
    private static final Pattern PREGUNTA_PAISES = Pattern.compile("\\b(?:que|cuales?|cuantos?)\\s+paises?\\b");
    private static final Pattern EUROPA = Pattern.compile("\\b(?:europa|europe[oa]s?)\\b");
    private static final Set<String> PAISES_EUROPEOS = Set.of(
            "ALBANIA", "ALEMANIA", "ANDORRA", "AUSTRIA", "BELGICA", "BIELORRUSIA",
            "BOSNIA Y HERZEGOVINA", "BULGARIA", "CHEQUIA", "CHIPRE", "CROACIA", "DINAMARCA",
            "ESLOVAQUIA", "ESLOVENIA", "ESPANA", "ESTONIA", "FINLANDIA", "FRANCIA", "GRECIA",
            "HUNGRIA", "IRLANDA", "ISLANDIA", "ITALIA", "KOSOVO", "LETONIA", "LIECHTENSTEIN",
            "LITUANIA", "LUXEMBURGO", "MACEDONIA DEL NORTE", "MALTA", "MOLDAVIA", "MONACO",
            "MONTENEGRO", "NORUEGA", "PAISES BAJOS", "POLONIA", "PORTUGAL", "REINO UNIDO",
            "REPUBLICA CHECA", "RUMANIA", "RUSIA", "SAN MARINO", "SERBIA", "SUECIA", "SUIZA",
            "UCRANIA", "UNION EUROPEA", "VATICANO");
    private static final Set<String> COMUNES = Set.of(
            "para", "como", "cuales", "cual", "quiero", "dime", "muestra", "puede", "puedo",
            "explica", "cuentame", "muestrame", "informacion", "datos", "globo", "bogota", "distrito",
            "unas", "unos", "sobre", "acerca", "tiene", "tenemos", "hubo", "hay", "fueron", "hizo",
            "hacen", "hecho", "tanto", "donde", "cuando", "todas", "todos", "entre",
            "accion", "internacional", "internacionales", "interaccion", "interacciones", "proyecto",
            "proyectos", "aliado", "aliados", "entidad", "entidades", "pais", "paises", "vigente",
            "vigentes", "terminado", "terminadas", "terminados", "estado", "cuanto", "cuanta",
            "cuantos", "cuantas", "numero", "cantidad", "total", "suma", "recursos", "dinero", "monto",
            "presupuesto", "inversion", "movilizo", "movilizaron", "movilizados", "pesos", "aporte",
            "aportes", "compara", "comparacion", "versus", "registradas", "registrados", "coopera",
            "cooperacion", "trabajo", "trabajamos", "paso", "puedes", "encontrar", "convocatoria",
            "convocatorias", "dame", "conoce", "conocer", "respecto", "busca", "busqueda", "internet",
            "actual", "actuales", "favor", "podrias", "desde", "hasta", "anios", "registra",
            "registraron", "realizo", "realizaron", "seguimiento", "buscar", "consulta", "buscarme",
            "esta", "estan", "estaban", "estuvieron", "tuvo", "tuvieron", "existentes",
            "existieron", "existen", "mostrar", "obtuvieron", "indicame");

    private static final String ALIADOS = " FROM interaccion_aliado ia JOIN aliado a ON a.id=ia.aliado_id"
            + " WHERE ia.interaccion_id=i.id";
    private static final String ENTIDADES = " FROM interaccion_entidad ie JOIN entidad e ON e.id=ie.entidad_id"
            + " WHERE ie.interaccion_id=i.id";
    private static final String TERMINO = "(" + coincide("i.nombre") + " OR " + coincide("i.descripcion")
            + " OR EXISTS (SELECT 1" + ALIADOS + " AND " + coincide("a.nombre") + ")"
            + " OR EXISTS (SELECT 1" + ENTIDADES + " AND " + coincide("e.nombre") + "))";

    private final JdbcClient jdbc;

    EvidenciaInteracciones(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Evidencia buscar(String consulta) {
        String normal = normalizar(consulta);
        List<String> codigos = CODIGO.matcher(normal).results().map(r -> r.group()).distinct().limit(4).toList();
        List<Integer> anios = codigos.isEmpty()
                ? ANIO.matcher(normal).results().map(r -> Integer.valueOf(r.group())).distinct().limit(5).sorted().toList()
                : List.of();
        boolean europa = EUROPA.matcher(normal).find();
        List<String> paises = jdbc.sql("SELECT DISTINCT nacionalidad FROM aliado ORDER BY nacionalidad")
                .query(String.class).list().stream()
                .filter(pais -> contieneFrase(normal, normalizar(pais))
                        || europa && PAISES_EUROPEOS.contains(normalizar(pais).toUpperCase(Locale.ROOT)))
                .limit(europa ? PAISES_EUROPEOS.size() : 4).toList();
        if (europa && paises.isEmpty()) {
            return new Evidencia("GLOBO: no hay aliados con nacionalidad europea en el catálogo.", List.of(), true);
        }
        String sinPaises = normal;
        for (String pais : paises) {
            sinPaises = sinPaises.replace(normalizar(pais), " ");
        }
        List<String> terminos = Pattern.compile("[a-z]{4,}").matcher(sinPaises).results().map(r -> r.group())
                .filter(palabra -> !COMUNES.contains(palabra) && !palabra.startsWith("compar")
                        && !palabra.matches("europa|europe[oa]s?|paises?|relacion\\w*|colabor\\w*|vincul\\w*|trabaja\\w*|coopera\\w*"))
                .map(palabra -> palabra.length() > 5 && palabra.endsWith("s")
                        ? palabra.substring(0, palabra.length() - 1) : palabra)
                .distinct().limit(6).toList();
        String estado = normal.matches(".*\\bvigentes?\\b.*") ? "VIGENTE"
                : normal.matches(".*\\bterminad[oa]s?\\b.*") ? "TERMINADO" : null;
        boolean convocatoria = normal.matches(".*\\bconvocatorias?\\b.*");
        boolean rango = normal.matches(".*\\b(?:entre 20\\d{2} y|desde 20\\d{2} hasta) 20\\d{2}\\b.*");
        Filtros filtros = new Filtros(codigos, anios, paises, estado, terminos, convocatoria, rango);
        boolean cantidad = CUENTA.matcher(normal).find();
        boolean cuenta = cantidad && normal.matches(
                ".*\\b(interacciones?|proyectos?|convocatorias?|aliados?|pais(?:es)?|entidad(?:es)?)\\b.*");
        boolean suma = RECURSOS.matcher(normal).find() && (cantidad
                || normal.matches(".*\\b(suma|total|movilizo|movilizaron|compara\\w*)\\b.*"));
        boolean compara = COMPARA.matcher(normal).find() && (anios.size() > 1 || paises.size() > 1);
        if (cuenta || suma || compara) {
            return agregar(filtros, normal, suma, compara);
        }
        if (PREGUNTA_PAISES.matcher(normal).find()) {
            return enumerarPaises(filtros);
        }
        if (codigos.isEmpty() && anios.isEmpty() && paises.isEmpty() && estado == null
                && terminos.isEmpty() && !convocatoria
                && !normal.matches(".*\\b(interacciones|proyectos)\\b.*")) {
            return new Evidencia("Sin una referencia concreta de GLOBO.", List.of(), false);
        }
        return recuperar(filtros);
    }

    private Evidencia enumerarPaises(Filtros filtros) {
        var parametros = new LinkedHashMap<String, Object>();
        String condicion = condiciones(filtros, parametros, false);
        String sql = "SELECT DISTINCT a.nacionalidad FROM interaccion i"
                + " JOIN interaccion_aliado ia ON ia.interaccion_id=i.id JOIN aliado a ON a.id=ia.aliado_id"
                + condicion + (condicion.isEmpty() ? " WHERE " : " AND ")
                + "a.nacionalidad NOT IN ('ORGANISMO NO ESTATAL','UNION EUROPEA')"
                + limitarNacionalidades(filtros)
                + " ORDER BY a.nacionalidad";
        List<String> paises = jdbc.sql(sql).params(parametros).query(String.class).list();
        return new Evidencia("GLOBO. Países de aliados con interacciones: " + paises.size()
                + ". " + alcance(filtros) + ". " + String.join(", ", paises.stream().limit(20).toList())
                + (paises.size() > 20 ? ". Lista parcial, total calculado arriba." : ""), List.of(), true);
    }

    private static String limitarNacionalidades(Filtros filtros) {
        return filtros.paises.isEmpty() || !filtros.codigos.isEmpty() ? "" : " AND a.nacionalidad IN (:paises)";
    }

    private Evidencia agregar(Filtros filtros, String pregunta, boolean suma, boolean compara) {
        String metrica = "interacciones";
        String expresion = "COUNT(*)";
        String enlaces = "";
        if (suma) {
            metrica = "recursos movilizados (COP)";
            expresion = "SUM(i.valor_total)";
        } else if (pregunta.matches(".*\\b(cuantos?|numero de|cantidad de|total de) (aliados?|paises?)\\b.*")) {
            boolean porPais = pregunta.matches(".*\\b(cuantos?|numero de|cantidad de|total de) paises?\\b.*");
            metrica = porPais ? "países de aliados" : "aliados";
            expresion = porPais
                    ? "COUNT(DISTINCT CASE WHEN a.nacionalidad NOT IN ('ORGANISMO NO ESTATAL', 'UNION EUROPEA') "
                            + "THEN a.nacionalidad END)"
                    : "COUNT(DISTINCT a.id)";
            enlaces = " JOIN interaccion_aliado ia ON ia.interaccion_id=i.id JOIN aliado a ON a.id=ia.aliado_id";
        } else if (pregunta.matches(".*\\b(cuantas?|numero de|cantidad de|total de) entidades?\\b.*")) {
            metrica = "entidades";
            expresion = "COUNT(DISTINCT e.id)";
            enlaces = " JOIN interaccion_entidad ie ON ie.interaccion_id=i.id JOIN entidad e ON e.id=ie.entidad_id";
        }
        List<List<Integer>> periodos = compara && filtros.anios.size() > 1
                ? filtros.anios.stream().map(List::of).toList() : List.of(filtros.anios);
        List<List<String>> grupos = compara && periodos.size() == 1 && filtros.paises.size() > 1
                ? filtros.paises.stream().map(List::of).toList() : List.of(filtros.paises);
        StringBuilder contexto = new StringBuilder("GLOBO. Métrica calculada: ").append(metrica)
                .append(". El año corresponde a la fecha de inicio.\n");
        for (List<Integer> periodo : periodos) {
            for (List<String> grupo : grupos) {
                Filtros alcance = new Filtros(filtros.codigos, periodo, grupo, filtros.estado, filtros.terminos,
                        filtros.convocatoria, !compara && filtros.rango);
                var parametros = new LinkedHashMap<String, Object>();
                String sql = "SELECT " + expresion + " FROM interaccion i" + enlaces
                        + condiciones(alcance, parametros, true);
                if (enlaces.contains("JOIN aliado a")) sql += limitarNacionalidades(alcance);
                BigDecimal resultado = jdbc.sql(sql).params(parametros).query((rs, n) -> rs.getBigDecimal(1))
                        .optional().orElse(null);
                contexto.append(alcance(alcance)).append(" = ")
                        .append(resultado == null ? "sin valores reportados" : resultado.toPlainString()).append('\n');
            }
        }
        return new Evidencia(contexto.toString(), List.of(), true);
    }

    private Evidencia recuperar(Filtros filtros) {
        var parametros = new LinkedHashMap<String, Object>();
        String condiciones = condiciones(filtros, parametros, false);
        String relevancia = filtros.terminos.isEmpty() || !filtros.codigos.isEmpty() ? "0" : String.join(" + ",
                java.util.stream.IntStream.range(0, filtros.terminos.size())
                        .mapToObj(i -> "CASE WHEN " + TERMINO.replace(":termino", ":t" + i) + " THEN 1 ELSE 0 END")
                        .toList());
        String sql = "SELECT i.id, i.codigo, i.nombre, SUBSTR(i.descripcion,1,180), i.estado, i.fecha_inicio, "
                + "i.fecha_finalizacion, i.valor_total, " + relevancia + " AS relevancia FROM interaccion i" + condiciones
                + " ORDER BY relevancia DESC, i.fecha_inicio DESC, i.codigo DESC FETCH FIRST 4 ROWS ONLY";
        List<Dato> datos = jdbc.sql(sql).params(parametros).query((rs, n) -> new Dato(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getString(4), rs.getString(5), rs.getObject(6, LocalDate.class),
                rs.getObject(7, LocalDate.class), rs.getBigDecimal(8))).list();
        if (datos.isEmpty()) {
            return new Evidencia("Sin coincidencias en GLOBO. " + alcance(filtros), List.of(), false);
        }
        List<Integer> ids = datos.stream().map(Dato::id).toList();
        Map<Integer, List<String>> aliados = vinculos("SELECT ia.interaccion_id, a.nombre, a.nacionalidad"
                + " FROM interaccion_aliado ia JOIN aliado a ON a.id=ia.aliado_id"
                + " WHERE ia.interaccion_id IN (:ids) ORDER BY ia.interaccion_id, ia.orden", ids);
        Map<Integer, List<String>> entidades = vinculos("SELECT ie.interaccion_id, e.nombre, NULL"
                + " FROM interaccion_entidad ie JOIN entidad e ON e.id=ie.entidad_id"
                + " WHERE ie.interaccion_id IN (:ids) ORDER BY ie.interaccion_id, ie.orden", ids);
        StringBuilder contexto = new StringBuilder("Registros GLOBO (selección, no total). ")
                .append(alcance(filtros)).append('\n');
        List<Fuente> fuentes = new ArrayList<>();
        for (Dato dato : datos) {
            String evidencia = dato.codigo + " | " + compacto(dato.nombre, 130) + " | Estado: " + dato.estado
                    + " | Inicio: " + dato.inicio + " | Fin: " + (dato.fin == null ? "sin dato" : dato.fin)
                    + " | " + compacto(dato.descripcion, 165)
                    + " | Aliados: " + compacto(String.join(", ", aliados.getOrDefault(dato.id, List.of())), 150)
                    + " | Entidades: " + compacto(String.join(", ", entidades.getOrDefault(dato.id, List.of())), 115)
                    + (dato.valor == null ? "" : " | COP " + dato.valor.toPlainString()) + "\n";
            if (!fuentes.isEmpty() && contexto.length() + evidencia.length() > 1450) break;
            contexto.append(evidencia);
            fuentes.add(new Fuente(dato.codigo, dato.nombre));
        }
        return new Evidencia(contexto.toString(), List.copyOf(fuentes), true);
    }

    private Map<Integer, List<String>> vinculos(String sql, List<Integer> ids) {
        return jdbc.sql(sql).param("ids", ids).query(rs -> {
            var resultado = new LinkedHashMap<Integer, List<String>>();
            while (rs.next()) {
                String pais = rs.getString(3);
                resultado.computeIfAbsent(rs.getInt(1), id -> new ArrayList<>())
                        .add(rs.getString(2) + (pais == null ? "" : " (" + pais + ")"));
            }
            return resultado;
        });
    }

    private static String condiciones(Filtros filtros, Map<String, Object> parametros, boolean todos) {
        List<String> partes = new ArrayList<>();
        if (!filtros.codigos.isEmpty()) {
            parametros.put("codigos", filtros.codigos);
            return " WHERE i.codigo IN (:codigos)";
        }
        if (filtros.rango && !filtros.anios.isEmpty()) {
            parametros.put("desde", LocalDate.of(filtros.anios.getFirst(), 1, 1));
            parametros.put("hasta", LocalDate.of(filtros.anios.getLast() + 1, 1, 1));
            partes.add("i.fecha_inicio >= :desde AND i.fecha_inicio < :hasta");
        } else if (!filtros.anios.isEmpty()) {
            parametros.put("anios", filtros.anios);
            partes.add("EXTRACT(YEAR FROM i.fecha_inicio) IN (:anios)");
        }
        if (!filtros.paises.isEmpty()) {
            parametros.put("paises", filtros.paises);
            partes.add("EXISTS (SELECT 1" + ALIADOS + " AND a.nacionalidad IN (:paises))");
        }
        if (filtros.estado != null) {
            parametros.put("estado", filtros.estado);
            partes.add("i.estado = :estado");
        }
        if (filtros.convocatoria) partes.add("i.es_aplicacion = 1");
        List<String> palabras = new ArrayList<>();
        for (int i = 0; i < filtros.terminos.size(); i++) {
            String parametro = "t" + i;
            parametros.put(parametro, PatronDeBusqueda.contiene(filtros.terminos.get(i)));
            palabras.add(TERMINO.replace(":termino", ":" + parametro));
        }
        if (!palabras.isEmpty()) partes.add("(" + String.join(todos ? " AND " : " OR ", palabras) + ")");
        return partes.isEmpty() ? "" : " WHERE " + String.join(" AND ", partes);
    }

    private static String alcance(Filtros filtros) {
        if (!filtros.codigos.isEmpty()) return "Códigos: " + filtros.codigos;
        String anios = filtros.anios.isEmpty() ? "todos" : filtros.anios.toString();
        if (filtros.rango && filtros.anios.size() > 1) {
            anios = filtros.anios.getFirst() + " a " + filtros.anios.getLast();
        }
        return "Años: " + anios
                + "; países: " + (filtros.paises.isEmpty() ? "todos" : filtros.paises)
                + "; estado: " + (filtros.estado == null ? "todos" : filtros.estado)
                + (filtros.convocatoria ? "; solo convocatorias" : "")
                + (filtros.terminos.isEmpty() ? "" : "; términos: " + filtros.terminos);
    }

    private static String coincide(String campo) {
        return "TRANSLATE(LOWER(" + campo + "), 'áéíóúüñ', 'aeiouun') LIKE :termino ESCAPE '\\'";
    }

    private static boolean contieneFrase(String texto, String frase) {
        return (" " + texto.replaceAll("[^a-z0-9]+", " ") + " ").contains(" " + frase + " ");
    }

    static String normalizar(String valor) {
        return Normalizer.normalize(valor.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    private static String compacto(String valor, int maximo) {
        if (valor == null) return "";
        String limpio = valor.replaceAll("(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}", "[correo omitido]")
                .replaceAll("\\s+", " ").strip();
        if (limpio.length() <= maximo) return limpio;
        int corte = limpio.offsetByCodePoints(0, Math.min(maximo - 1, limpio.codePointCount(0, limpio.length())));
        return limpio.substring(0, corte) + "…";
    }
}
