# GLOBO 2.0 — prototipo

Prototipo del Reto 2 del Hackathon de Innovación Bogotá 2026. Contexto, decisiones y stack en [CLAUDE.md](CLAUDE.md).

## Requisitos
- El [diagnóstico del reto y el recorrido para el pitch](docs/RETO-2.md) contrastan el prototipo con la ficha oficial.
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
- Resumen diario y Ruta de cooperación: desde el panel interno en http://localhost:4200/interno
- La primera vez tarda varios minutos: descarga imágenes y dependencias.
- Si el puerto local 5432 ya está ocupado, configura `GLOBO_DB_PORT` en el `.env`. Por ejemplo, `GLOBO_DB_PORT=55432`.

## Cómo correr las pruebas
```
docker compose run --rm pruebas-backend     # JUnit contra el PostgreSQL de Compose
docker compose run --rm pruebas-frontend    # Vitest
```
La base de datos debe estar arriba (`docker compose up -d db`) para las pruebas del backend. Compose ejecuta estas pruebas en el esquema `pruebas`.

## Operación y recuperación

La cuenta de prueba requiere `GLOBO_ACCESO_DEMO=true` en el entorno local. Para un despliegue con datos institucionales, usa `GLOBO_ACCESO_DEMO=false`. Configura un `JWT_SECRET` aleatorio de al menos 32 bytes y provisiona cuentas nominales con contraseña BCrypt en la tabla `usuario`. Configura también credenciales propias de PostgreSQL, HTTPS en el ingreso y el secreto independiente del MCP.

El backend sirve el contrato OpenAPI en `/contratos/cooperacion-v1.yaml`. Describe los indicadores públicos y la Ruta de cooperación, que requiere sesión institucional. Los códigos de evidencia llevan al catálogo público en `/interacciones?texto=AAAA-NNNN`.

Desde la raíz, con Python 3 y PostgreSQL de Compose activo, ejecuta:

```sh
python herramientas/respaldo.py guardar /ruta/privada/globo.dump
python herramientas/respaldo.py verificar /ruta/privada/globo.dump
python herramientas/respaldo.py recuperar /ruta/privada/globo.dump
```

Usa un nombre nuevo para cada copia. `verificar` restaura en una base temporal, comprueba las tablas y la elimina. `recuperar` conserva una base nueva e imprime su nombre. Tras una incidencia, verifica la copia, recupera en el servidor de destino, configura `GLOBO_BASE_ACTIVA` con ese nombre y ejecuta `docker compose up -d backend`. Comprueba el inicio de sesión y los indicadores antes de redirigir tráfico. Mantén el archivo cifrado fuera del servidor con acceso restringido. La copia incluye cuentas con hash y auditoría. La frecuencia y retención de las copias deben acordarse con OTIC.

## Chat de GLOBO

«Pregúntale a GLOBO» aparece en todo el portal ciudadano y en el área interna. El acceso ciudadano consulta las interacciones y reportes de GLOBO. Si una pregunta requiere fuentes externas, el chat explica que la búsqueda web está reservada a las sesiones institucionales. Con sesión, el backend decide automáticamente si conviene buscar una fuente externa sobre cooperación, GLOBO o temas de interés público. La decisión usa reglas locales y la evidencia disponible en GLOBO. Claude recibe como máximo una búsqueda por turno habilitado.

Para habilitar las respuestas en vivo, guarda tu clave de Claude en `ANTHROPIC_API_KEY` en el `.env` local y vuelve a crear el contenedor de backend. Las pruebas automatizadas usan respuestas simuladas y funcionan sin la clave.

El backend limita la evidencia enviada y la salida a 350 tokens por generación. Los registros `chat_claude` contienen los conteos de tokens y búsquedas por turno. `CHAT_TURNOS_POR_MINUTO` limita el uso compartido del chat.

Para los reportes, el chat reutiliza el servicio de GLOBO y las cifras guardadas al publicar. Claude recibe solo una vista previa compacta y redacta la explicación en una llamada. El backend registra estos turnos con `reporte=true`. La pausa visual del chat y sus estados de progreso no añaden llamadas al modelo.

El constructor y la herramienta `armar_reporte` aceptan `grafica` con `auto`, `barras`, `barras-horizontales`, `lineas` o `rosca`. El resultado incluye el tipo aplicado y las alternativas compatibles con los datos. En el chat puedes pedir «Genera un reporte por año con una gráfica de líneas».

## MCP de GLOBO (asistentes de IA externos)

GLOBO es también un servidor [Model Context Protocol](https://modelcontextprotocol.io) de solo lectura. Con él, un asistente compatible consulta las interacciones públicas y arma reportes, y cita el enlace a GLOBO de cada resultado. El asistente redacta la respuesta con su propio modelo; GLOBO solo entrega los datos.

- **Transporte.** Streamable HTTP sin estado en `/mcp`.
- **Autenticación.** Cada petición envía `Authorization: Bearer <token>`. El backend compara el valor con `GLOBO_MCP_TOKEN`. Una petición sin un token válido recibe `401`. Una variable vacía deja el MCP sin acceso.
- **Local.** Guarda un token aleatorio en `GLOBO_MCP_TOKEN` en el `.env` local y recrea el backend con `docker compose up -d --build backend`. La URL predeterminada es `http://localhost:8080/mcp`. Si el puerto está ocupado, configura `GLOBO_BACKEND_PORT=8081` y usa `http://localhost:8081/mcp`.
- **Despliegue.** Configura `GLOBO_MCP_TOKEN` como secreto del backend y conserva la cabecera `Authorization` al publicar `/mcp` por HTTPS. En el cliente usa la URL HTTPS del despliegue y el valor configurado en ese entorno. También configura `GLOBO_URL_PORTAL` con la URL pública del portal para que los enlaces devueltos sean accesibles.

Para conectarlo en Claude Code:
```powershell
$tokenGlobo = (Get-Content .env | Where-Object { $_ -match '^GLOBO_MCP_TOKEN=' }) -replace '^GLOBO_MCP_TOKEN=', ''
$puertoGlobo = (Get-Content .env | Where-Object { $_ -match '^GLOBO_BACKEND_PORT=' }) -replace '^GLOBO_BACKEND_PORT=', ''
if (!$puertoGlobo) { $puertoGlobo = 8080 }
claude mcp add --transport http globo "http://localhost:$puertoGlobo/mcp" --header "Authorization: Bearer $tokenGlobo"
```
En otros clientes, agrega un servidor de tipo Streamable HTTP con la URL de ese entorno y configura la misma cabecera. Para una conexión anterior creada sin credenciales, actualiza su configuración con el token.

La configuración de Codex de este proyecto usa el puerto local `8081` y lee el token de la variable de entorno. Para abrir Codex desde PowerShell con el token del `.env`, ejecuta estos comandos desde la raíz del proyecto:

```powershell
$env:GLOBO_MCP_TOKEN = (Get-Content .env | Where-Object { $_ -match '^GLOBO_MCP_TOKEN=' }) -replace '^GLOBO_MCP_TOKEN=', ''
codex
```

Para comprobar el despliegue directamente, ejecuta esta petición con `GLOBO_MCP_TOKEN` cargado en tu entorno de prueba y reemplaza la URL por la del backend:

```bash
curl --fail-with-body 'https://globo.example/mcp' \
  -H "Authorization: Bearer $GLOBO_MCP_TOKEN" \
  -H 'Accept: application/json, text/event-stream' \
  -H 'Content-Type: application/json' \
  --data '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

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

## Actualización del resumen para la demo

Con `RESUMEN_REGENERAR_DEMO=true` y sesión institucional, abre **Opciones de la edición → Volver a investigar hoy**. El panel muestra la consulta de fuentes, la selección, la redacción y la publicación. Si no hay novedades publicables o se produce un error, se conserva la edición visible. La opción está deshabilitada por defecto en despliegues que no configuren esa variable.

## Datos mock
Con `GLOBO_ACCESO_DEMO=true` en el `.env`, el backend carga una base histórica de 1.000 interacciones ficticias con aliados, entidades, aportes y estados variados.

Al arrancar y cada lunes a las 05:30 de Bogotá, la demo comprueba si debe abrir una nueva edición semanal. Publica seis convocatorias con cierres tentativos, marca como terminadas las convocatorias semanales vencidas y guarda dos cortes con cifras de GLOBO. Si el día todavía carece de resumen, publica una edición de ejemplo que conecta las convocatorias con las seis necesidades distritales cargadas al inicio. `GLOBO_DEMO_CRON` permite ajustar el horario de comprobación. Solo se genera un lote por semana.

En **Reportes publicados**, el corte más reciente cruza los ODS con el estado de las iniciativas y muestra el aporte de los aliados más la contrapartida distrital en COP. Los enlaces de ejemplo usan `example.org`.

El script `herramientas/ampliar_datos_mock.py` reconstruye la muestra histórica versionada. El script `herramientas/generar_datos_mock.py` genera la base de 50 filas de V2 a partir del reporte exportado de GLOBO 1.0, que **no se versiona** porque contiene datos personales.
```
python -I herramientas/generar_datos_mock.py <reporte.xlsx> backend/src/main/resources/db/migration/V2__datos_mock.sql
```
