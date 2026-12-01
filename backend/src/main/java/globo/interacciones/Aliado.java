package globo.interacciones;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY)
public class Aliado {

    @Id
    @JsonIgnore
    private Integer id;
    private String nombre;
    private String nacionalidad;
    private String naturaleza;
}
