-- La necesidad del Distrito o la prioridad de la CDRI a la que responde una novedad. Es el texto, no una llave:
-- así la edición no cambia si la necesidad se modifica después.
ALTER TABLE novedad_resumen ADD responde_a VARCHAR(250);
