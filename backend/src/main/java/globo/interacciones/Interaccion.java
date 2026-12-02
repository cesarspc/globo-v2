package globo.interacciones;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OrderColumn;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.annotations.ListIndexBase;
import org.hibernate.type.NumericBooleanConverter;

@Entity
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public class Interaccion {

    @Id
    @JsonIgnore
    private Integer id;
    private String codigo;
    private LocalDate fechaRegistro;
    @com.fasterxml.jackson.annotation.JsonProperty("responsable")
    public String responsablePublico() {
        return "Enlace distrital";
    }
    @Convert(converter = NumericBooleanConverter.class)
    private Boolean acompanamientoCdri;
    private String tipoAccion;
    private String tipoColaboracion;
    private String nombre;
    private String descripcion;
    @Convert(converter = NumericBooleanConverter.class)
    private Boolean esAplicacion;
    private String enlacePostulacion;
    private String reembolsable;
    private String tipoInstrumento;
    private BigDecimal valorAporteAliado;
    private String monedaAporteAliado;
    private BigDecimal valorAporteAliadoCop;
    private BigDecimal valorContrapartida;
    private String monedaContrapartida;
    private BigDecimal valorContrapartidaCop;
    private BigDecimal valorTotal;
    private String estado;
    private String formalizacionLegal;
    private LocalDate fechaInicio;
    private LocalDate fechaFinalizacion;
    private String objetivoPdd;
    private String estrategiaPd;
    private String politicaPublica;
    private String programa;
    private String ods;
    private String comentarios;
    private String aporteNoMonetarioAliado;
    private String aporteNoMonetarioEntidad;

    @ManyToMany
    @JoinTable(name = "interaccion_aliado", joinColumns = @JoinColumn(name = "interaccion_id"),
            inverseJoinColumns = @JoinColumn(name = "aliado_id"))
    @OrderColumn(name = "orden")
    @ListIndexBase(1)
    private List<Aliado> aliados;

    @ManyToMany
    @JoinTable(name = "interaccion_entidad", joinColumns = @JoinColumn(name = "interaccion_id"),
            inverseJoinColumns = @JoinColumn(name = "entidad_id"))
    @OrderColumn(name = "orden")
    @ListIndexBase(1)
    private List<Entidad> entidades;
}
