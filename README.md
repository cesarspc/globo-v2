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

## Datos mock
Las migraciones de Flyway cargan unas 50 interacciones ficticias, basadas en la estructura y los catálogos del reporte de GLOBO 1.0.
El script `herramientas/generar_datos_mock.py` las genera a partir del reporte exportado, que **no se versiona** porque contiene datos personales:
```
python -I herramientas/generar_datos_mock.py <reporte.xlsx> backend/src/main/resources/db/migration/V2__datos_mock.sql
```
