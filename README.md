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

## Datos mock
Las migraciones de Flyway cargan unas 50 interacciones ficticias, basadas en la estructura y los catálogos del reporte de GLOBO 1.0.
El script `herramientas/generar_datos_mock.py` las genera a partir del reporte exportado, que **no se versiona** porque contiene datos personales:
```
python -I herramientas/generar_datos_mock.py <reporte.xlsx> backend/src/main/resources/db/migration/V2__datos_mock.sql
```
