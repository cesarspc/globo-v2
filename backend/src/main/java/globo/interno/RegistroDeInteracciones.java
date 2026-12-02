package globo.interno;

import globo.seguridad.Auditoria;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Guarda una interacción nueva ya validada. */
@Service
public class RegistroDeInteracciones {

    record Referencia(int id, String nombre) {}

    private final JdbcClient jdbc;
    private final TasasDeCambio tasas;

    private final Auditoria auditoria;

    RegistroDeInteracciones(JdbcClient jdbc, TasasDeCambio tasas, Auditoria auditoria) {
        this.jdbc = jdbc;
        this.tasas = tasas;
        this.auditoria = auditoria;
    }

    public List<Referencia> aliados() {
        return referencias("aliado");
    }

    public List<Referencia> entidades() {
        return referencias("entidad");
    }

    /** Guarda la interacción con su aliado y su entidad en una sola transacción y devuelve su código. */
    @Transactional
    public String registrar(NuevaInteraccion nueva, String nombreDeUsuario) {
        return registrar(nueva, nombreDeUsuario, LocalDate.now());
    }

    String registrar(NuevaInteraccion nueva, String nombreDeUsuario, LocalDate fechaRegistro) {
        String codigo = siguienteCodigo(fechaRegistro.getYear());
        String responsable = jdbc.sql("SELECT nombre FROM usuario WHERE nombre_usuario = :usuario")
                .param("usuario", nombreDeUsuario)
                .query(String.class)
                .single();
        BigDecimal copAliado = equivalenteEnPesos(nueva.valorAporteAliado(), nueva.monedaAporteAliado());
        BigDecimal copContrapartida = equivalenteEnPesos(nueva.valorContrapartida(), nueva.monedaContrapartida());
        BigDecimal total = (copAliado == null ? BigDecimal.ZERO : copAliado)
                .add(copContrapartida == null ? BigDecimal.ZERO : copContrapartida);
        String comentarios = textoONulo(nueva.comentarios());
        jdbc.sql("INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
                        + "tipo_colaboracion, nombre, descripcion, es_aplicacion, estado, fecha_inicio, "
                        + "fecha_finalizacion, tipo_instrumento, formalizacion_legal, reembolsable, comentarios, "
                        + "valor_aporte_aliado, moneda_aporte_aliado, valor_aporte_aliado_cop, valor_contrapartida, "
                        + "moneda_contrapartida, valor_contrapartida_cop, valor_total, objetivo_pdd, "
                        + "estrategia_pd, politica_publica, programa, ods, aporte_no_monetario_aliado, "
                        + "aporte_no_monetario_entidad, enlace_postulacion) "
                        + "VALUES (:codigo, :hoy, :responsable, :acompanamiento, :tipoAccion, :tipoColaboracion, "
                        + ":nombre, :descripcion, :esAplicacion, :estado, :inicio, :fin, :instrumento, "
                        + ":formalizacion, :reembolsable, :comentarios, :valorAliado, :monedaAliado, "
                        + ":copAliado, :valorContrapartida, :monedaContrapartida, :copContrapartida, :total, :objetivo, "
                        + ":estrategia, :politica, :programa, :ods, :noMonetarioAliado, :noMonetarioEntidad, :enlace)")
                .param("codigo", codigo)
                .param("hoy", fechaRegistro)
                .param("responsable", responsable)
                .param("acompanamiento", Boolean.TRUE.equals(nueva.acompanamientoCdri()) ? 1 : 0)
                .param("tipoAccion", nueva.tipoAccion())
                .param("tipoColaboracion", nueva.tipoColaboracion())
                .param("nombre", nueva.nombre().trim())
                .param("descripcion", nueva.descripcion(), Types.VARCHAR)
                .param("esAplicacion", Boolean.TRUE.equals(nueva.esAplicacion()) ? 1 : 0)
                .param("estado", nueva.estado())
                .param("inicio", nueva.fechaInicio())
                .param("fin", nueva.fechaFinalizacion(), Types.DATE)
                .param("instrumento", Catalogos.oPorDefecto(nueva.tipoInstrumento(), Catalogos.INSTRUMENTO_POR_DEFECTO))
                .param("formalizacion",
                        Catalogos.oPorDefecto(nueva.formalizacionLegal(), Catalogos.FORMALIZACION_POR_DEFECTO))
                .param("reembolsable", Catalogos.oPorDefecto(nueva.reembolsable(), Catalogos.REEMBOLSABLE_POR_DEFECTO))
                .param("comentarios", comentarios, Types.VARCHAR)
                .param("valorAliado", nueva.valorAporteAliado(), Types.NUMERIC)
                .param("monedaAliado", moneda(nueva.monedaAporteAliado()), Types.VARCHAR)
                .param("copAliado", copAliado, Types.NUMERIC)
                .param("valorContrapartida", nueva.valorContrapartida(), Types.NUMERIC)
                .param("monedaContrapartida", moneda(nueva.monedaContrapartida()), Types.VARCHAR)
                .param("copContrapartida", copContrapartida, Types.NUMERIC)
                .param("total", total)
                .param("objetivo", Catalogos.oPorDefecto(nueva.objetivoPdd(), PlanDeDesarrollo.OBJETIVO_POR_DEFECTO))
                .param("estrategia",
                        Catalogos.oPorDefecto(nueva.estrategiaPd(), PlanDeDesarrollo.ESTRATEGIA_POR_DEFECTO))
                .param("politica",
                        Catalogos.oPorDefecto(nueva.politicaPublica(), PlanDeDesarrollo.POLITICA_POR_DEFECTO))
                .param("programa", Catalogos.oPorDefecto(nueva.programa(), PlanDeDesarrollo.PROGRAMA_POR_DEFECTO))
                .param("ods", Catalogos.oPorDefecto(nueva.ods(), PlanDeDesarrollo.ODS_POR_DEFECTO))
                .param("noMonetarioAliado", textoONulo(nueva.aporteNoMonetarioAliado()), Types.VARCHAR)
                .param("noMonetarioEntidad", textoONulo(nueva.aporteNoMonetarioEntidad()), Types.VARCHAR)
                .param("enlace", textoONulo(nueva.enlacePostulacion()), Types.VARCHAR)
                .update();
        vincular("interaccion_aliado", "aliado_id", codigo,
                nueva.aliadoId(), nueva.aliadoDosId(), nueva.aliadoTresId());
        vincular("interaccion_entidad", "entidad_id", codigo,
                nueva.entidadId(), nueva.entidadDosId(), nueva.entidadTresId());
        auditoria.registrar(nombreDeUsuario, "INTERACCION", codigo);
        return codigo;
    }

    /** Une la interacción con sus aliados (o entidades), en el orden en que llegan; los que no llegaron se saltan. */
    private void vincular(String tabla, String columna, String codigo, Integer... ids) {
        int orden = 1;
        for (Integer id : ids) {
            if (id == null) {
                continue;
            }
            jdbc.sql("INSERT INTO " + tabla + " (interaccion_id, " + columna + ", orden) "
                            + "SELECT i.id, CAST(:id AS INTEGER), CAST(:orden AS SMALLINT) FROM interaccion i "
                            + "WHERE i.codigo = :codigo")
                    .param("id", id)
                    .param("orden", orden)
                    .param("codigo", codigo)
                    .update();
            orden++;
        }
    }

    /** El texto sin espacios sobrantes, o nulo si llegó vacío o en blanco. */
    private static String textoONulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    /** El valor en pesos: el mismo valor si ya está en pesos, o el valor por la tasa de hoy si es otra moneda. */
    private BigDecimal equivalenteEnPesos(BigDecimal valor, String moneda) {
        if (valor == null) {
            return null;
        }
        return valor.multiply(tasas.tasaEnPesos(moneda)).setScale(2, RoundingMode.HALF_UP);
    }

    private static String moneda(String moneda) {
        return moneda == null || moneda.isBlank() ? null : moneda;
    }

    // Los nombres de tabla son constantes del código, nunca texto del usuario.
    private List<Referencia> referencias(String tabla) {
        return jdbc.sql("SELECT id, nombre FROM " + tabla + " ORDER BY nombre")
                .query((rs, fila) -> new Referencia(rs.getInt("id"), rs.getString("nombre")))
                .list();
    }

    /** Código AAAA-NNNN: el mayor del año en curso más uno. La restricción de unicidad evita duplicados. */
    private String siguienteCodigo(int anio) {
        String mayor = jdbc.sql("SELECT MAX(codigo) FROM interaccion WHERE codigo LIKE :patron")
                .param("patron", anio + "-%")
                .query(String.class)
                .optional()
                .orElse(null);
        int siguiente = mayor == null ? 1 : Integer.parseInt(mayor.substring(5)) + 1;
        return String.format("%d-%04d", anio, siguiente);
    }
}
