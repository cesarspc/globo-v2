# GLOBO 2.0 — prototipo

Prototipo del Reto 2 del Hackathon de Innovación Bogotá 2026. Contexto, decisiones y stack en [CLAUDE.md](CLAUDE.md).

## Requisitos
- Docker con Docker Compose. No hace falta instalar Java, Maven ni Node.

## Usuario de prueba (área interna)
- Usuario: `servidor.demo`
- Contraseña: `globo2026`
- Es un usuario ficticio de los datos mock. La contraseña se guarda con hash.

## Cómo correrlo
```
cp .env.example .env     # una sola vez
docker compose up --build
```
- Portal: http://localhost:4200
- API: http://localhost:8080/api/interacciones
- Área interna: http://localhost:4200/login
- La primera vez tarda varios minutos: descarga imágenes y dependencias.

## Cómo correr las pruebas
```
docker compose run --rm pruebas-backend     # JUnit contra el PostgreSQL de Compose
docker compose run --rm pruebas-frontend    # Vitest
```
La base de datos debe estar arriba (`docker compose up -d db`) para las pruebas del backend.

## Chat de GLOBO

El botón «Pregúntale a GLOBO» está disponible en el portal ciudadano y en el área interna. Ambos accesos consultan las mismas interacciones públicas. El backend habilita la búsqueda web cuando la pregunta pide información externa o actual y muestra sus fuentes por separado.

Para habilitar las respuestas en vivo, guarda tu clave de Claude en `ANTHROPIC_API_KEY` en el `.env` local y vuelve a crear el contenedor de backend. Las pruebas automatizadas usan respuestas simuladas y funcionan sin la clave.

El backend limita la evidencia enviada y la salida a 350 tokens por generación. Los registros `chat_claude` contienen los conteos de tokens y búsquedas por turno. `CHAT_TURNOS_POR_MINUTO` limita el uso compartido del chat.

Para los reportes, el chat reutiliza el servicio de GLOBO y las cifras guardadas al publicar. Claude recibe solo una vista previa compacta y redacta la explicación en una llamada. El backend registra estos turnos con `reporte=true`. La pausa visual del chat y sus estados de progreso no añaden llamadas al modelo.

El constructor y la herramienta `armar_reporte` aceptan `grafica` con `auto`, `barras`, `barras-horizontales`, `lineas` o `rosca`. El resultado incluye el tipo aplicado y las alternativas compatibles con los datos. En el chat puedes pedir «Genera un reporte por año con una gráfica de líneas».

## MCP de GLOBO (asistentes de IA externos)

GLOBO es también un servidor [Model Context Protocol](https://modelcontextprotocol.io) público y de solo lectura. Con él, un asistente compatible consulta las interacciones públicas y arma reportes, y cita el enlace a GLOBO de cada resultado. El asistente redacta la respuesta con su propio modelo; GLOBO solo entrega los datos.

- **URL:** `http://localhost:8080/mcp` (transporte Streamable HTTP sin estado: todo va por POST y no hay sesión, por el WAF que solo deja pasar GET y POST).
- **Sin usuario ni contraseña.** Por ahora solo funciona en local; exponerlo fuera (HTTPS, WAF, cuotas) es otra historia.

Para conectarlo en Claude Code:
```
claude mcp add --transport http globo http://localhost:8080/mcp
```
En otros clientes, agrega un servidor MCP remoto de tipo HTTP («Streamable HTTP») con la misma URL.

### Herramientas
| Herramienta | Qué hace |
|---|---|
| `buscar_interacciones` | Busca por `texto`, `estado`, `anio`, `entidad`, `pais`, `aliado` y `esConvocatoria`, de la más reciente a la más antigua. Devuelve `total`, `pagina`, `totalPaginas`, `paginaSiguiente` y un resumen de cada interacción con su `enlace`. Página de 20 por defecto (`tamanoPagina`, hasta 50). Da los mismos resultados que la página de Interacciones con los mismos filtros. |
| `consultar_interaccion` | Recibe un `codigo` (`AAAA-NNNN`) y devuelve todos los campos públicos de la interacción, con su `enlace`. |
| `armar_reporte` | La misma herramienta del chat, con las mismas opciones (`agrupacion`, `cruce`, `medida`, `anio`, `estado`, `entidad`, `pais`, `grafica`). Devuelve columnas, filas, tipo de gráfica y el `enlace` que abre el reporte completo en GLOBO, donde se descarga en CSV o JSON. Las cifras son las mismas del portal y del chat. |

Los valores válidos de estado, entidad y país vienen en el esquema de la herramienta. Los enlaces apuntan a `GLOBO_URL_PORTAL` (por defecto `http://localhost:4200`).

### Cómo leer los resultados y los errores
- **Sin coincidencias:** no es un error. Llega `total: 0` y un `mensaje`. Pocos o ningún registro solo dice lo que hay en GLOBO.
- **Filtro inválido, página que no existe, código mal escrito o inexistente, opción de reporte que no existe:** la herramienta responde con `isError: true` y una lista de `errores` en español, para que el asistente corrija y vuelva a intentar.
- **Herramienta que no existe:** error JSON-RPC `-32602`. **Método no ofrecido** (por ejemplo `resources/list`): `-32601`. **Mensaje que no es JSON:** `-32700`.
- Nada de lo que llega por el MCP modifica datos.

## Datos mock
Las migraciones de Flyway cargan unas 50 interacciones ficticias, basadas en la estructura y los catálogos del reporte de GLOBO 1.0.
El script `herramientas/generar_datos_mock.py` las genera a partir del reporte exportado, que **no se versiona** porque contiene datos personales:
```
python -I herramientas/generar_datos_mock.py <reporte.xlsx> backend/src/main/resources/db/migration/V2__datos_mock.sql
```
