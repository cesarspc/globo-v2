"""Copia y restauración de PostgreSQL para GLOBO. Ejecutar desde la raíz del proyecto."""

import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import uuid


def postgres(comando, *argumentos, **opciones):
    return subprocess.run(
        ["docker", "compose", "exec", "-T", "db", "sh", "-ec", comando, "globo", *argumentos],
        check=True, **opciones,
    )


def guardar(destino):
    # El nombre definitivo solo aparece cuando pg_dump termina con éxito.
    with tempfile.NamedTemporaryFile(dir=destino.parent, delete=False) as temporal:
        copia = Path(temporal.name)
    try:
        with copia.open("wb") as salida:
            postgres('exec pg_dump -U "$POSTGRES_USER" -d "${GLOBO_BASE_ACTIVA:-$POSTGRES_DB}" -Fc', stdout=salida)
        os.link(copia, destino)  # falla si ya existe otro respaldo con ese nombre
    finally:
        copia.unlink(missing_ok=True)


def restaurar(copia, conservar):
    destino = "globo_recuperada_" + uuid.uuid4().hex
    with copia.open("rb") as entrada:
        postgres('exec createdb -U "$POSTGRES_USER" "$1"', destino)
        completa = False
        try:
            postgres('exec pg_restore --single-transaction --no-owner --no-acl -U "$POSTGRES_USER" -d "$1"',
                     destino, stdin=entrada)
            # Comprueba que las tablas del producto y el historial de migraciones son legibles.
            sql = ("SELECT (SELECT count(*) FROM interaccion) AS interacciones, "
                   "(SELECT count(*) FROM auditoria_cambio) AS eventos, "
                   "(SELECT max(installed_rank) FROM flyway_schema_history WHERE success) AS migracion")
            postgres('exec psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$1" -c "$2"', destino, sql)
            completa = True
        finally:
            if not (completa and conservar):
                postgres('exec dropdb -U "$POSTGRES_USER" "$1"', destino)
        if conservar:
            print("Base recuperada:", destino)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("accion", choices=("guardar", "verificar", "recuperar"))
    parser.add_argument("archivo", type=Path)
    args = parser.parse_args()
    if args.accion == "guardar":
        guardar(args.archivo)
    else:
        restaurar(args.archivo, conservar=args.accion == "recuperar")
