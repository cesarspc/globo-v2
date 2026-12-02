package globo.interno;

import globo.seguridad.TextoPublicable;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Comprueba los datos de una interacción nueva y devuelve los mensajes, en español, de todo lo que está mal. */
@Component
public class ValidadorDeInteraccion {

    /** Los mensajes de validación de un aporte en dinero (cada aporte los dice con sus propias palabras). */
    record TextosAporte(String incompleto, String valor, String moneda) {}

    /** Los mensajes de validación de un grupo de hasta tres aliados o tres entidades. */
    record TextosGrupo(String obligatorio, String principalNoExiste, String segundoNoExiste, String tercerNoExiste,
                       String segundoRepetido, String tercerRepetido, String saltado) {}

    private static final TextosGrupo TEXTOS_ALIADOS = new TextosGrupo(
            "El aliado es obligatorio",
            "El aliado elegido no existe",
            "El segundo aliado elegido no existe",
            "El tercer aliado elegido no existe",
            "El segundo aliado no puede repetir a otro de la interacción",
            "El tercer aliado no puede repetir a otro de la interacción",
            "Elija el segundo aliado antes del tercero");

    private static final TextosGrupo TEXTOS_ENTIDADES = new TextosGrupo(
            "La entidad es obligatoria",
            "La entidad elegida no existe",
            "La segunda entidad elegida no existe",
            "La tercera entidad elegida no existe",
            "La segunda entidad no puede repetir a otra de la interacción",
            "La tercera entidad no puede repetir a otra de la interacción",
            "Elija la segunda entidad antes de la tercera");

    private static final TextosAporte TEXTOS_ALIADO = new TextosAporte(
            "El aporte del aliado necesita su valor y su moneda",
            "El valor del aporte del aliado debe ser mayor que cero",
            "La moneda del aporte del aliado no es una opción válida");

    private static final TextosAporte TEXTOS_CONTRAPARTIDA = new TextosAporte(
            "La contrapartida necesita su valor y su moneda",
            "El valor de la contrapartida debe ser mayor que cero",
            "La moneda de la contrapartida no es una opción válida");

    private final JdbcClient jdbc;

    ValidadorDeInteraccion(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<String> validar(NuevaInteraccion n) {
        List<String> errores = new ArrayList<>();
        if (TextoPublicable.incluyeIdentificadores(n.nombre(), n.descripcion(), n.comentarios(),
                n.aporteNoMonetarioAliado(), n.aporteNoMonetarioEntidad())) {
            errores.add(TextoPublicable.MENSAJE);
        }
        if (n.nombre() == null || n.nombre().isBlank()) {
            errores.add("El nombre es obligatorio");
        }
        validarOpcion(errores, n.tipoAccion(), Catalogos.TIPOS_ACCION, "El tipo de acción");
        validarOpcion(errores, n.tipoColaboracion(), Catalogos.TIPOS_COLABORACION, "El tipo de colaboración");
        validarOpcion(errores, n.estado(), Catalogos.ESTADOS, "El estado");
        validarEnlace(errores, n);
        validarOpcionOpcional(errores, n.tipoInstrumento(), Catalogos.TIPOS_INSTRUMENTO, "El tipo de instrumento");
        validarOpcionOpcional(errores, n.formalizacionLegal(), Catalogos.FORMALIZACIONES, "La formalización legal");
        validarOpcionOpcional(errores, n.reembolsable(), Catalogos.REEMBOLSABLES, "El valor de reembolsable");
        validarPlan(errores, n);
        validarAporte(errores, n.valorAporteAliado(), n.monedaAporteAliado(), TEXTOS_ALIADO);
        validarAporte(errores, n.valorContrapartida(), n.monedaContrapartida(), TEXTOS_CONTRAPARTIDA);
        if (n.fechaInicio() == null) {
            errores.add("La fecha de inicio es obligatoria");
        } else if (n.fechaFinalizacion() != null && n.fechaFinalizacion().isBefore(n.fechaInicio())) {
            errores.add("La fecha de finalización no puede ser anterior a la de inicio");
        }
        validarGrupo(errores, "aliado", n.aliadoId(), n.aliadoDosId(), n.aliadoTresId(), TEXTOS_ALIADOS);
        validarGrupo(errores, "entidad", n.entidadId(), n.entidadDosId(), n.entidadTresId(), TEXTOS_ENTIDADES);
        return errores;
    }

    private void validarEnlace(List<String> errores, NuevaInteraccion interaccion) {
        String enlace = interaccion.enlacePostulacion();
        if (enlace == null || enlace.isBlank()) {
            return;
        }
        if (!Boolean.TRUE.equals(interaccion.esAplicacion())) {
            errores.add("El enlace de postulación solo se permite en convocatorias");
        } else if (!esEnlaceWeb(enlace.trim())) {
            errores.add("El enlace de postulación debe ser una URL http o https de hasta 2000 caracteres");
        }
    }

    private boolean esEnlaceWeb(String enlace) {
        if (enlace.length() > 2000) {
            return false;
        }
        try {
            URI uri = new URI(enlace);
            return uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (URISyntaxException invalida) {
            return false;
        }
    }

    private void validarOpcion(List<String> errores, String valor, List<String> permitidos, String campo) {
        if (valor == null || valor.isBlank()) {
            errores.add(campo + " es obligatorio");
        } else if (!permitidos.contains(valor)) {
            errores.add(campo + " no es una opción válida");
        }
    }

    /** Un dato que puede no llegar (se usa el valor por defecto), pero si llega debe ser una opción. */
    private void validarOpcionOpcional(List<String> errores, String valor, List<String> permitidos, String campo) {
        if (valor != null && !valor.isBlank() && !permitidos.contains(valor)) {
            errores.add(campo + " no es una opción válida");
        }
    }

    /** Un aporte es opcional; si llega, necesita valor y moneda. El equivalente en pesos lo calcula el servidor. */
    private void validarAporte(List<String> errores, BigDecimal valor, String moneda, TextosAporte textos) {
        boolean hayValor = valor != null;
        boolean hayMoneda = moneda != null && !moneda.isBlank();
        if (!hayValor && !hayMoneda) {
            return;
        }
        if (hayValor != hayMoneda) {
            errores.add(textos.incompleto());
            return;
        }
        if (valor.signum() <= 0) {
            errores.add(textos.valor());
        }
        if (!Catalogos.MONEDAS.contains(moneda)) {
            errores.add(textos.moneda());
        }
    }

    /**
     * Los cinco datos del plan de desarrollo son opcionales (se usa el valor por defecto); si llegan deben ser
     * opciones, y la estrategia debe ser del objetivo elegido.
     */
    private void validarPlan(List<String> errores, NuevaInteraccion n) {
        String objetivo = Catalogos.oPorDefecto(n.objetivoPdd(), PlanDeDesarrollo.OBJETIVO_POR_DEFECTO);
        String estrategia = Catalogos.oPorDefecto(n.estrategiaPd(), PlanDeDesarrollo.ESTRATEGIA_POR_DEFECTO);
        Optional<PlanDeDesarrollo.Objetivo> delPlan = PlanDeDesarrollo.objetivo(objetivo);
        if (delPlan.isEmpty()) {
            errores.add("El objetivo no es una opción válida");
        }
        if (!PlanDeDesarrollo.esEstrategia(estrategia)) {
            errores.add("La estrategia no es una opción válida");
        } else if (delPlan.isPresent() && !delPlan.get().estrategias().contains(estrategia)) {
            errores.add("La estrategia no corresponde al objetivo elegido");
        }
        validarOpcionOpcional(errores, n.politicaPublica(), PlanDeDesarrollo.POLITICAS, "La política pública");
        validarOpcionOpcional(errores, n.programa(), PlanDeDesarrollo.PROGRAMAS, "El programa");
        validarOpcionOpcional(errores, n.ods(), PlanDeDesarrollo.ODS, "El ODS");
    }

    /**
     * Hasta tres aliados (o entidades): el principal es obligatorio; el segundo y el tercero son opcionales, no se
     * repiten dentro de la interacción, existen, y no se elige el tercero sin el segundo.
     */
    private void validarGrupo(List<String> errores, String tabla, Integer principal, Integer dos, Integer tres,
                              TextosGrupo textos) {
        if (principal == null) {
            errores.add(textos.obligatorio());
        } else if (!existe(tabla, principal)) {
            errores.add(textos.principalNoExiste());
        }
        if (dos == null && tres != null) {
            errores.add(textos.saltado());
        }
        if (dos != null) {
            if (dos.equals(principal)) {
                errores.add(textos.segundoRepetido());
            } else if (!existe(tabla, dos)) {
                errores.add(textos.segundoNoExiste());
            }
        }
        if (tres != null) {
            if (tres.equals(principal) || tres.equals(dos)) {
                errores.add(textos.tercerRepetido());
            } else if (!existe(tabla, tres)) {
                errores.add(textos.tercerNoExiste());
            }
        }
    }

    // Los nombres de tabla son constantes del código, nunca texto del usuario.
    private boolean existe(String tabla, int id) {
        return jdbc.sql("SELECT COUNT(*) FROM " + tabla + " WHERE id = :id").param("id", id)
                .query(Integer.class).single() > 0;
    }
}
