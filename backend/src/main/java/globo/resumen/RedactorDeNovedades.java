package globo.resumen;

import java.util.List;

/** Explica los candidatos del resumen. Las pruebas lo reemplazan para no llamar al modelo. */
public interface RedactorDeNovedades {

    /**
     * Una redacción por cada candidato que el modelo pudo explicar; el índice es la posición en la lista recibida.
     * Las referencias son las necesidades y prioridades a las que una novedad puede responder; pueden estar vacías.
     */
    List<Redaccion> redactar(List<Candidato> candidatos, List<Referencia> referencias);
}
