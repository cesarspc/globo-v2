# Backlog — GLOBO 2.0

## Contexto
GLOBO 2.0 hace que la acción internacional de Bogotá deje de ser un registro interno de 61 entidades y se pueda consultar públicamente, sin registro, por ciudadanía, empresas, instituciones y socios internacionales. Además da a los servidores públicos herramientas internas, con inicio de sesión, para buscar, registrar, publicar y generar reportes.

Decisiones caras de cambiar después:
- Qué es público. Ya está decidido: todo, salvo los datos personales. Ciudadano e interno ven la misma información.
- Datos mock basados en el formulario de interacción de GLOBO 1.0.
- Sin flujo de aprobación.
- Fuente de noticias internacionales. Está por decidir y es parte del reto.
- Stack. Está por decidir.

## Backlog
1. Como equipo, quiero definir el stack, para poder construir el prototipo.
2. Como ciudadano, quiero consultar y filtrar en el portal público las interacciones internacionales del Distrito, vigentes y de años pasados, para saber cómo avanza la ciudad en lo internacional. Requiere: #1
3. Como servidor público, quiero iniciar sesión con usuario y contraseña, para entrar al área interna de GLOBO. Requiere: #1
3b. Como ciudadano o servidor público, quiero buscar por texto las interacciones, para encontrar rápido lo que me interesa y lo que ya existe antes de planear un proyecto. Requiere: #2
3c. Como ciudadano o servidor público, quiero consultar y filtrar los aliados, para saber con quién ya trabaja el Distrito. Requiere: #2
3d. Como ciudadano o servidor público, quiero consultar y filtrar las entidades distritales, para saber qué entidades ya trabajan en lo internacional. Requiere: #3c
4. Como enlace de una entidad distrital, quiero registrar una nueva interacción con sus datos básicos, para que quede disponible en GLOBO para la ciudadanía y los servidores públicos. Requiere: #3
4b. Como enlace de una entidad distrital, quiero indicar el instrumento, la formalización, si es reembolsable, el acompañamiento de la CDRI y los comentarios al registrar una interacción, para que quede con el seguimiento que tiene en GLOBO 1.0. Requiere: #4
4c. Como enlace de una entidad distrital, quiero registrar el aporte del aliado y la contrapartida con su moneda, su equivalente en pesos (calculado con la TRM del día) y el valor total, para que la interacción muestre cuánto se movilizó. Requiere: #4b
4d. Como enlace de una entidad distrital, quiero alinear la interacción con el plan de desarrollo (objetivo, estrategia, política pública, programa y ODS), para que cuente para las metas de internacionalización. Requiere: #4b
4e. Como enlace de una entidad distrital, quiero registrar hasta tres aliados y tres entidades en una interacción, para reflejar las alianzas con varios socios. Requiere: #4b
4f. Como enlace de una entidad distrital, quiero indicar el aporte no monetario del aliado y de la entidad, escrito como texto, al registrar una interacción, para que se conozca lo que aportan además de dinero. Requiere: #4b
5. Como ciudadano, quiero ver indicadores de la acción internacional de Bogotá en un resumen, para entender de un vistazo sus resultados. Requiere: #2
5b. Como ciudadano, quiero ver gráficas de las interacciones por año, por estado y por tipo de colaboración, para entender cómo se distribuye la acción internacional. Requiere: #5
6. Como ciudadano, quiero ver en un mapa con qué países se relaciona Bogotá, para entender su alcance global. Requiere: #2
7. Como empresa, quiero conocer los temas de mayor interés para la ciudad, para identificar oportunidades de negocio que beneficien a ambas partes. Requiere: #2
8. Como empresa, quiero buscar por mi nombre los convenios que he hecho con el Distrito, para proponer mejoras o nuevos proyectos. Requiere: #2
9. Como servidor público, quiero publicar las necesidades actuales del Distrito, para que países y colaboradores internacionales sepan cómo aportar al desarrollo de Bogotá. Requiere: #3
10. Como ciudadano, quiero consultar las convocatorias vigentes (becas, cursos, laboratorios) con aliados de otros países, para postularme más fácilmente. Requiere: #2
11. Como servidor público, quiero buscar noticias internacionales relevantes (por ejemplo, "Italia ganó un premio por sus ciclorrutas") dentro de GLOBO, para identificar referentes y aspectos de mejora sin salir de la herramienta. Requiere: #3
12. Como ciudadano, quiero armar mis propios reportes de forma intuitiva y descargar sus datos en formatos abiertos, para analizar y reutilizar la información. Requiere: #2
13. Como servidor público, quiero armar reportes a mi medida, por ejemplo comparando estadísticas con administraciones pasadas, para evaluar la gestión y apoyar decisiones. Requiere: #3
14. Como servidor público, quiero guardar un reporte y publicarlo en una categoría, para que los ciudadanos consulten por categorías los reportes que considero relevantes. Requiere: #13
15. Como ciudadano, quiero preguntar en lenguaje natural sobre la acción internacional de Bogotá, para encontrar respuestas sin saber filtrar ni armar reportes. Requiere: #2
16. Como servidor público, quiero preguntar en lenguaje natural sobre los datos de GLOBO, para resolver consultas de gestión rápidamente. Requiere: #3
17. Como servidor público, quiero consultar cada mañana un resumen de noticias, reconocimientos y oportunidades de cooperación internacional vinculados con necesidades de Bogotá, para identificar a quién contactar y qué alianzas explorar. Requiere: #3
17a. Como servidor público, quiero ver en el área interna la edición más reciente del resumen de cooperación internacional, con cada novedad explicada, para saber qué merece atención hoy. Requiere: #3
17b. Como servidor público, quiero que cada mañana el sistema arme solo la edición del día a partir de un catálogo de fuentes, para no buscar las novedades a mano. Requiere: #17a
17c. Como servidor público, quiero que las novedades se ordenen según las necesidades del Distrito publicadas y las prioridades de la CDRI, para ver primero las que más importan a Bogotá. Requiere: #17b
17d. Como servidor público, quiero que el chatbot conserve mi historial de conversaciones, para retomarlo al volver sin repetir mis preguntas. Requiere: #16
18. Como persona que investiga, analiza o consulta la acción internacional de Bogotá, quiero conectar GLOBO al asistente de IA que ya uso, para consultar y citar sus datos públicos desde mi propio entorno. Requiere: #2
19. Como servidor público, quiero publicar las soluciones que Bogotá puede aportar al mundo, para posicionar a la ciudad como referente. Requiere: #3

La #19 no es prioritaria.

El alcance y la propuesta técnica de las HU 17 y 18 están en [Resumen diario y MCP de GLOBO](HU-17-18.md).

## Pendiente por confirmar
- **#4d, listas del plan de desarrollo:** DESIGN.md trae solo los valores más frecuentes. Hacen falta las listas completas de objetivos, estrategias, políticas, programas y ODS; si no están, se usan las del reporte.
