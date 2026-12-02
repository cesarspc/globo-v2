# GLOBO 2.0 — Hackathon de Innovación Bogotá 2026 (Reto 2)

## Contexto
Prototipo de GLOBO 2.0, el Sistema de Información Bogotá Global de la Consejería Distrital de Relaciones Internacionales (CDRI).
Hoy GLOBO 1.0 es una herramienta interna donde 61 entidades distritales registran la acción internacional de la ciudad ("interacciones" con aliados).
GLOBO 2.0 abre esa información a la ciudadanía, empresas, instituciones y socios internacionales, y da a los servidores públicos herramientas de búsqueda, análisis y comparación.

- Reto oficial: `Ficha_Reto2_Globo.pdf` (Secretaría General + Universidad Distrital).
- Referencia visual, modelo de datos y catálogos de GLOBO 1.0: [DESIGN.md](DESIGN.md).
- Backlog de historias: [docs/BACKLOG.md](docs/BACKLOG.md).
- Próximas historias sobre el resumen diario de cooperación y el acceso externo mediante MCP: [docs/HU-17-18.md](docs/HU-17-18.md).

## Decisiones tomadas
- **Idioma:** todo el prototipo en español.
- **Misma información para todos:** ciudadano y usuario interno ven exactamente los mismos datos, confirmado por los mentores. Se muestran interacciones de todos los estados y años, no solo las vigentes.
- **Qué es público:** datos de cooperación y aportes. El responsable aparece como «Enlace distrital» en los canales de consulta. La identidad de la cuenta queda en la auditoría operativa.
  - Los datos mock usan responsables ficticios ("Usuario enlace NN").
- **Acceso:**
  - Las funciones para públicos externos (ciudadanía, empresas, instituciones, países) son públicas y no piden registro.
  - Las herramientas internas (búsqueda de temas de interés y aspectos de mejora, registro de interacciones, noticias) piden usuario y contraseña. Las comparaciones entre administraciones son parte del apartado público de Reportes.
- **Datos:** no hay acceso a la base real de GLOBO 1.0. Tenemos un reporte exportado de mayo de 2026, que **no se versiona** porque contiene datos personales.
  - El prototipo usa **datos mock** con la estructura y los catálogos de ese reporte (ver DESIGN.md).
  - **Nunca se copian textos ni filas reales** a los datos mock.
- **Noticias internacionales:** la búsqueda puntual (#11) y el resumen diario para el área interna (#17) son recorridos distintos. Las fuentes iniciales del resumen están por definir con la CDRI.
- **Sin flujo de aprobación:** el flujo de revisión de GLOBO 1.0 (CDRI/Admin) no entra en el prototipo. Una interacción registrada queda disponible de inmediato.
- **Convocatorias:** las becas, cursos y similares son las interacciones con `esAplicacion` = SI.
- **Reportes:**
  - Tanto ciudadanos como servidores públicos pueden armar todo tipo de reportes, de la forma más intuitiva posible.
  - El servidor público puede guardar un reporte y publicarlo en una categoría del portal, donde los ciudadanos lo consultan.
  - **Un solo apartado de Reportes (#12 y #13 juntas), público:** se agrupa por una característica (año, administración, estado, tipo de colaboración, tipo de acción, entidad, sector, país del aliado u ODS) y, opcionalmente, se cruza con una segunda. Se mide el número de interacciones o el valor total en pesos. Filtros: año, estado, entidad y país. Las combinaciones sin interacciones van en 0. Una interacción con varias entidades o aliados cuenta en cada uno de sus grupos. Comparar administraciones es cruzar con "Administración"; por eso las comparaciones quedan públicas, como el resto del reporte.
  - **Administraciones:** 2016-2019, 2020-2023 y 2024-2027, definidas una sola vez en el backend. Una interacción es de la administración en la que empezó.
  - **Un servicio, dos consumidores:** `ServicioDeReportes` es el único lugar donde se definen las opciones y se hace la consulta. Lo usan la página (por `/api/reportes`) y el chatbot, como herramienta `armar_reporte` de la Messages API (`HerramientaDeReportes`; su definición también se publica en `/api/reportes/herramienta`). El chatbot nunca escribe SQL, y la página y el chatbot dan siempre las mismas cifras. Cada reporte trae un enlace que abre la página con lo elegido.
  - **Descargas:** CSV y JSON con los mismos datos que se ven. El CSV va en UTF-8 con BOM, separado por punto y coma y con pesos enteros, para que Excel en español lo abra bien.
- **Registro de interacciones:** el servidor elige la entidad de la lista (el usuario mock no tiene una asignada) y solo puede elegir aliados y entidades que ya existen; crear nuevos queda para después. El código es `AAAA-NNNN`, consecutivo por año.
- **Opciones de los desplegables** (tipo de acción, tipo de colaboración, estado…): se definen una sola vez en el backend, con los valores de DESIGN.md, y el formulario las pide de ahí. El servidor valida contra la misma lista.
- **Valores por defecto al registrar** (los más frecuentes del reporte): instrumento "Sin tipo de instrumento", formalización "NO ES NECESARIA", reembolsable "N/A" y acompañamiento de la CDRI "No". Los comentarios quedan vacíos.
- **Aportes en dinero:** el equivalente en pesos lo calcula el backend con la **TRM del día** (la persona no lo escribe). El valor total es la suma de los dos equivalentes en pesos.
  - **Fuentes públicas, sin cuenta ni clave:** la TRM, de los datos abiertos de la Superfinanciera (datos.gov.co); y la tasa euro-dólar, del Banco Central Europeo (Frankfurter). El euro se convierte en dos pasos: euro a dólar y dólar a peso, porque no hay una tasa euro-peso oficial.
  - **Si la consulta falla** se usa la última tasa guardada (tabla `tasa_de_cambio`); si tampoco hay una, el registro se rechaza con 503 y un mensaje en español. No se guarda la tasa aplicada en cada interacción.
  - **Excepción a "todo corre local":** consultar la TRM necesita internet. Sin conexión solo se puede registrar con la última tasa guardada.
- **Alineación con el plan de desarrollo:** las listas (objetivos con sus estrategias, políticas, programas y ODS) se definen una sola vez en `PlanDeDesarrollo` (backend). Son los valores del reporte tal como están, con sus errores de digitación, para que coincidan con los datos existentes; los ODS son los 17 oficiales. Solo objetivo → estrategia están encadenados (en el reporte cada estrategia es de un solo objetivo; con los programas no pasa). Por defecto queda la combinación de la estrategia de internacionalización. Cuando haya listas oficiales completas, se cambian ahí.
- **Varios aliados y entidades:** una interacción tiene hasta 3 aliados y 3 entidades (principal, dos y tres, como en el reporte). El principal es obligatorio; no se repiten dentro de la misma interacción y no se salta ninguno (no hay tercero sin segundo). El aporte del aliado y la contrapartida siguen siendo uno por interacción. En el POST, `aliadoId` y `entidadId` son los principales y los demás son campos opcionales (`aliadoDosId`, `aliadoTresId`, `entidadDosId`, `entidadTresId`).
- **Aporte no monetario:** un texto libre por interacción para el aliado y otro para la entidad (hasta 4.000 caracteres), sin valor ni moneda y fuera del valor total. Un texto en blanco se guarda vacío. Columnas `aporte_no_monetario_aliado` y `aporte_no_monetario_entidad` (migración V5, escrita sin la palabra `COLUMN` por Oracle 19c).
- **Publican los servidores públicos internos:** las necesidades del Distrito y las soluciones que Bogotá puede aportar al mundo.

## Stack
Basado en el stack de GLOBO 1.0, actualizado a versiones vigentes y reducido a lo que pide el backlog.

| Capa | Tecnología |
|---|---|
| Frontend | Angular (última estable) con Angular Material, Chart.js (ng2-charts) y Leaflet |
| Backend | Java 25, Spring Boot 4.x con Spring Security y Spring Data JPA; build con Maven (Maven Wrapper) |
| Datos | **PostgreSQL** en el prototipo, con el esquema **portable a Oracle Database 19c**; Flyway para migraciones y datos mock |
| IA | SDK oficial de Claude para Java (Claude Platform), llamado solo desde el backend |
| Entorno | Docker Compose para todos los servicios; Node 24 LTS. El backend se compila y se prueba dentro de un contenedor con JDK 25, porque la máquina local tiene Java 21 |
| Pruebas | JUnit + Spring Boot Test contra el PostgreSQL de Docker Compose (backend); runner de pruebas por defecto de Angular (frontend) |

**Cada librería entra con la primera historia que la necesita.** No se agregan dependencias por adelantado.

### Restricciones
- **El WAF de la Alcaldía solo permite GET y POST.** El backend no expone PUT, PATCH ni DELETE.
- **Todo corre local y dockerizado.**
- **Todo en español.**
- **Portabilidad a Oracle 19c.** Hay una sola serie de migraciones SQL, válida en PostgreSQL y en Oracle 19c:

| Necesidad | Usar | Evitar |
|---|---|---|
| Texto | `VARCHAR(n)`, con n ≤ 4000 | `TEXT`, `VARCHAR2` |
| Números y dinero | `NUMERIC(p,s)`, `INTEGER` | `NUMBER`, `MONEY` |
| Sí/no | `SMALLINT` (0/1), convertido a booleano en el backend | `BOOLEAN` (no existe en Oracle 19c) |
| Fechas | `DATE` y literales `DATE '2024-01-15'` | `NOW()`, `SYSDATE` y otras funciones propias de un motor |
| Llaves | `GENERATED BY DEFAULT AS IDENTITY` | `SERIAL` |
| Inserts | Un `INSERT` por fila | `INSERT … VALUES (…), (…)` |
| Nombres | Sin comillas y sin palabras reservadas | — |

Solo si una diferencia es inevitable se usa una carpeta de migraciones por motor en Flyway.

La compatibilidad con Oracle se garantiza con estas reglas, no con pruebas. Hay que verificarla la primera vez que se ejecute contra Oracle 19c.

### Seguridad
- **Inicio de sesión con JWT**, por paridad con GLOBO 1.0. Inicio y cierre de sesión por POST, por la restricción del WAF.
- **Un solo tipo de usuario interno** en el prototipo, con un solo usuario mock. No hay roles ni gestión de usuarios.
- Las contraseñas se guardan con hash, también en los datos mock.

### Pruebas
- Las pruebas corren siempre en Docker: `docker compose run --rm pruebas-backend` y `pruebas-frontend`. No se usa el Java ni el Node de la máquina.

### Pendiente
- El reporte no trae el plan de desarrollo. Los datos mock usan los catálogos del plan 2024-2027. Comparar con administraciones pasadas (#13) requerirá catálogos del plan anterior.
