package globo.interacciones;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InteraccionRepository
        extends JpaRepository<Interaccion, Integer>, JpaSpecificationExecutor<Interaccion> {

    Optional<Interaccion> findByCodigo(String codigo);
}
