package globo.interno;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Los datos que llegan del formulario de registro de una interacción. */
record NuevaInteraccion(String nombre, String descripcion, String tipoAccion, String tipoColaboracion,
                        Boolean esAplicacion, String estado, LocalDate fechaInicio, LocalDate fechaFinalizacion,
                        Integer aliadoId, Integer entidadId, String tipoInstrumento, String formalizacionLegal,
                        String reembolsable, Boolean acompanamientoCdri, String comentarios,
                        BigDecimal valorAporteAliado, String monedaAporteAliado,
                        BigDecimal valorContrapartida, String monedaContrapartida,
                        String objetivoPdd, String estrategiaPd, String politicaPublica, String programa,
                        String ods, Integer aliadoDosId, Integer aliadoTresId, Integer entidadDosId,
                        Integer entidadTresId, String aporteNoMonetarioAliado, String aporteNoMonetarioEntidad,
                        String enlacePostulacion) {}
