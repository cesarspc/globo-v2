# Qué le falta a GLOBO para ganar el Reto 2

## Veredicto

El portal ya cubre el mínimo visible de la ficha (páginas 4 y 8). Una persona puede explorar interacciones, hacer comparaciones, consultar el mapa y descargar un reporte. Una demo que recorra esas pantallas deja sin responder la pregunta que justifica la inversión pública. Después de ver los datos, ¿qué haría distinto mañana una entidad de Bogotá?

La **Ruta de cooperación** permite mostrar esa decisión en directo. Queda por demostrar con un enlace distrital real que la sugerencia llega a la persona adecuada y acorta una gestión. Esa validación pesa más que añadir otra pantalla. La ficha no aporta ponderaciones del jurado. La prioridad que sigue es una valoración del equipo.

| Prioridad | Qué puede decidir el jurado hoy | Qué falta para sostener la afirmación |
| --- | --- | --- |
| 1 · Utilidad | Un ODS devuelve un aliado, una entidad que ya trabajó con él y un registro comprobable. | Pedir a un enlace distrital que resuelva el mismo caso por su método habitual y con GLOBO. Medir tiempo y si acepta el primer contacto. Conservar también el motivo de descarte. |
| 2 · Credibilidad | El prototipo distingue la muestra ficticia de las cifras institucionales. Los registros accesibles son los mismos para ciudadanía, servidor público y asistente externo. | La CDRI debe autorizar una muestra desidentificada y verificar catálogos, duplicados, vigencias y relevancia de los resultados. |
| 3 · Adopción | Un tercero puede leer un contrato OpenAPI, consultar JSON o reutilizar los reportes descargables. | Probar un intercambio con Planeación o Datos Abiertos, acordar identificadores, periodicidad, licencia y responsable de publicación. |
| 4 · Operación | Hay cuentas internas, protección del MCP, validaciones y una copia que se puede restaurar en otra base. | OTIC debe definir permisos por entidad, acceso a auditoría, custodio de copias, retención, objetivos de recuperación y la prueba de carga de aceptación. |

La ficha cita **3.631 relacionamientos, 1.083 aliados, cerca de 133 instrumentos vigentes y 61 entidades** para la línea base institucional (páginas 6–7). Las cifras del prototipo corresponden a sus registros de demostración. Un conteo de registros mide actividad; el impacto sobre la ciudad requiere resultados documentados.

## Una función para el pitch

**Pregunta de apertura.** «Bogotá quiere impulsar la autonomía económica de las mujeres. ¿Qué entidad nuestra puede presentarnos a un aliado que ya conoce la ciudad?»

1. Inicia sesión y muestra **Cooperación internacional hoy**. Desde una novedad con tema reconocible se pueden abrir antecedentes. También puedes pulsar **Encontrar aliados por objetivo** y elegir **8. Trabajo decente y crecimiento económico** para ver el antecedente sobre autonomía económica y la entidad que podría hacer la presentación.
2. Abre el antecedente. El jurado puede comprobar en el portal público el código, las organizaciones, el estado y la fecha. Vuelve con el navegador para recuperar la prioridad elegida.
3. Elige **14. Vida submarina** en la muestra inicial. Si el catálogo carece de antecedentes válidos, explica por qué el sistema se abstiene. La ausencia de registros tampoco mide una carencia de Bogotá.
4. Vuelve al ODS 8 y pulsa **Preparar acercamiento**. Lee la solicitud dirigida a la entidad y copia el borrador con sus fuentes. La persona decide si lo edita y envía por su canal institucional. También puede imprimir la ficha. Cierra con «Ya sabemos quién trabajó con este aliado, dónde está la evidencia y a quién pedirle la primera reunión».

El orden usa colaboraciones registradas como vigentes o terminadas, agrupa por aliado y desempata por fecha de inicio y nombre. Enseña hasta dos fuentes por aliado. La entidad sugerida es la principal del antecedente más reciente. La ruta funciona sin claves de IA, búsquedas externas ni gasto de tokens. La fecha de inicio y el estado guardado no acreditan disponibilidad actual, financiación ni éxito futuro.

## Requisitos no funcionales y evidencia

| Lo que pide la ficha (páginas 8–10) | Control entregado o preexistente | Límite para uso institucional |
| --- | --- | --- |
| Calidad y normalización | Catálogos compartidos, ODS numérico validado de 1 a 17, conteo por interacción única y reglas visibles de inclusión. Referencia a la fuente desde cada sugerencia. | El registro manual conserva los estados históricos. La CDRI debe acordar responsable y plazo de actualización de cada fuente. |
| Privacidad y perfiles | Consulta pública común, escrituras internas autenticadas, MCP de lectura con token. La identidad del registrador se sustituye por «Enlace distrital». Se comprueban correos y cédulas explícitas en narraciones nuevas. La cuenta demo requiere habilitación expresa. | Los textos históricos, nombres propios, enlaces y canales de contacto requieren revisión de divulgación antes de importar datos reales. La validación automática cubre patrones concretos. |
| Trazabilidad y auditoría | Las tres escrituras de negocio (interacción, necesidad, reporte) guardan cuenta, instante, recurso y referencia en la misma transacción. El acceso a la bitácora queda en la base de datos. | No hay reconstrucción de eventos anteriores a la migración. Para producción se necesitan permisos de operación separados y retención aprobada. |
| Interoperabilidad | Contrato OpenAPI versionado para indicadores y ruta, JSON público, CSV de reportes y MCP autenticado. La API respeta la restricción distrital de GET y POST. | La interoperabilidad con SEGPLAN debe verificarse con su contraparte. |
| Accesibilidad e inclusión | Navegación por teclado, selector nativo con etiqueta, resultados anunciados, errores recuperables, evidencia textual, ficha imprimible y diseño adaptable al ancho. | Hace falta validación con usuarios que utilicen lectores de pantalla y evaluación formal del portal completo. |
| Respaldo y continuidad | Utilidad de copia, verificación por restauración y recuperación en base independiente. La aplicación puede apuntar a la base recuperada. | Acordar calendario, cifrado externo, custodia y ensayo periódico en infraestructura del Distrito. |
| Escalabilidad y sostenibilidad | Consulta acotada de hasta tres aliados y seis fuentes, índice de ODS y estado, ranking en la base y cero llamadas a proveedores en este recorrido. | Hacer prueba con el volumen real y concurrencia acordada. La portabilidad a Oracle 19c sigue pendiente de ejecución. |

## Cómo medir el cambio

La ficha propone cinco indicadores (página 6). Para el piloto, acordar las siguientes definiciones con la entidad dueña del dato:

| Indicador | Medición propuesta |
| --- | --- |
| Indicadores disponibles | Inventariar los indicadores publicados que tengan definición, unidad, fecha de corte y responsable. |
| Consultas ciudadanas anuales | Contar consultas públicas satisfactorias por año. Excluir robots conocidos, monitoreo y pruebas. Una petición HTTP no equivale a una persona. |
| Publicación en formato abierto | Dividir registros no reservados disponibles para descarga entre registros declarados publicables. La CDRI debe aprobar el denominador. |
| Uso en decisiones | Dividir decisiones del piloto con un antecedente de GLOBO citado entre todas las decisiones de cooperación evaluadas en ese piloto. |
| Usuarios recurrentes | Medir retornos voluntarios en un piloto con consentimiento y una ventana acordada. El portal público conserva el acceso sin registro. |

Registrar la línea base antes del piloto. Hasta contar con mediciones, conviene hablar de capacidad demostrada y dejar las cifras de ahorro, adopción e impacto para los resultados del piloto.
