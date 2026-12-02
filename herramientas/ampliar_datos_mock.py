"""Genera los datos de demostración: más interacciones mock y un mes de resúmenes diarios guardados.

No necesita el reporte de GLOBO 1.0: toma los aliados, entidades y alineaciones ya alterados de V2 y reutiliza
las reglas de generar_datos_mock.py. Escribe migraciones repetibles de Flyway en db/demo, que solo se cargan si
SPRING_FLYWAY_LOCATIONS incluye classpath:db/demo (el despliegue lo hace; las pruebas no, porque esperan los 50 de V2).
Cada INSERT se salta si la fila ya existe, para que la migración se pueda volver a aplicar.

Uso: python -I herramientas/ampliar_datos_mock.py
"""
import random
import re
import sys
from datetime import date, timedelta
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import generar_datos_mock as base  # noqa: E402

RAIZ = Path(__file__).resolve().parent.parent
MIGRACIONES = RAIZ / "backend" / "src" / "main" / "resources" / "db" / "migration"
DEMO = RAIZ / "backend" / "src" / "main" / "resources" / "db" / "demo"

SEMILLA = 2027
TOTAL_INTERACCIONES = 1000  # incluye las 50 de V2
PRIMER_DIA_RESUMEN = date(2026, 11, 1)
ULTIMO_DIA_RESUMEN = date(2026, 11, 30)  # V10 ya trae la edición de ejemplo del 2026-12-01

COLUMNAS = ("codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, tipo_colaboracion, nombre, "
            "descripcion, es_aplicacion, reembolsable, tipo_instrumento, valor_aporte_aliado, moneda_aporte_aliado, "
            "valor_aporte_aliado_cop, valor_contrapartida, moneda_contrapartida, valor_contrapartida_cop, valor_total, "
            "estado, formalizacion_legal, fecha_inicio, fecha_finalizacion, objetivo_pdd, estrategia_pd, "
            "politica_publica, programa, ods, comentarios")


def valores_sql(texto):
    """Separa los valores de un VALUES (...) de V2: textos entre comillas, DATE '...', NULL y números."""
    valores, i = [], 0
    while i < len(texto):
        c = texto[i]
        if c in " ,":
            i += 1
        elif c == "'":
            j, partes = i + 1, []
            while True:
                k = texto.index("'", j)
                partes.append(texto[j:k])
                if texto[k + 1:k + 2] == "'":
                    partes.append("'")
                    j = k + 2
                else:
                    break
            valores.append("".join(partes))
            i = k + 1
        elif texto.startswith("DATE '", i):
            valores.append(date.fromisoformat(texto[i + 6:i + 16]))
            i += 17
        else:
            m = re.match(r"[^,]+", texto[i:])
            token = m.group(0).strip()
            valores.append(None if token == "NULL" else token)
            i += len(m.group(0))
    return valores


def leer_v2():
    sql = (MIGRACIONES / "V2__datos_mock.sql").read_text(encoding="utf-8")
    aliados, entidades, alineaciones, codigos = {}, {}, [], []
    for linea in sql.splitlines():
        if linea.startswith("INSERT INTO aliado "):
            nombre, nacionalidad, naturaleza = valores_sql(linea[linea.index("VALUES (") + 8:-2])
            aliados[nombre] = (nacionalidad, naturaleza)
        elif linea.startswith("INSERT INTO entidad "):
            nombre, sector = valores_sql(linea[linea.index("VALUES (") + 8:-2])
            entidades[nombre] = sector
        elif linea.startswith("INSERT INTO interaccion ("):
            v = valores_sql(linea[linea.index("VALUES (") + 8:-2])
            codigos.append(v[0])
            alineaciones.append(tuple(v[22:27]))
    return aliados, entidades, alineaciones, codigos


def nuevas_interacciones(aliados, entidades, alineaciones, codigos, rnd):
    faltan = TOTAL_INTERACCIONES - len(codigos)
    proporcion = sum(base.TOTAL_POR_ESTADO.values())
    reparto = {estado: faltan * n // proporcion for estado, n in base.TOTAL_POR_ESTADO.items()}
    reparto["TERMINADO"] += faltan - sum(reparto.values())
    base.TOTAL_POR_ESTADO = reparto
    interacciones = base.construir_interacciones(aliados, entidades, alineaciones, rnd)

    # Los códigos siguen el consecutivo de cada año después de los de V2.
    ultimo = {}
    for codigo in codigos:
        anio, n = codigo.split("-")
        ultimo[int(anio)] = max(ultimo.get(int(anio), 0), int(n))
    for n, i in enumerate(interacciones, start=len(codigos) + 1):
        anio = i["registro"].year
        ultimo[anio] = ultimo.get(anio, 0) + 1
        i["codigo"] = f"{anio}-{ultimo[anio]:04d}"
        i["responsable"] = f"Usuario enlace {n:02d}"
    return interacciones


def sql_interacciones(interacciones):
    t, f, num = base.sql_texto, base.sql_fecha, base.sql_numero
    lineas = ["-- Datos de demostración generados por herramientas/ampliar_datos_mock.py. No editar a mano.",
              f"-- Completa {TOTAL_INTERACCIONES} interacciones junto con las de V2. Cada fila se salta si ya existe.",
              "-- La fila del aliado principal sirve de origen de una sola fila (SQL portable a Oracle 19c, sin DUAL)."]
    for i in interacciones:
        aporte = i["aporte"] or (None, None, None)
        contra = i["contrapartida"] or (None, None, None)
        total = (aporte[2] or 0) + (contra[2] or 0)
        valores = ", ".join([
            t(i["codigo"]), f(i["registro"]), t(i["responsable"]), str(i["acompanamiento"]), t(i["tipo_accion"]),
            t(i["tipo_colaboracion"]), t(i["nombre"]), t(i["descripcion"]), str(i["es_aplicacion"]), "'N/A'",
            t(i["instrumento"]), num(aporte[0]), t(aporte[1]), num(aporte[2]), num(contra[0]), t(contra[1]),
            num(contra[2]), num(total), t(i["estado"]), t(i["formalizacion"]), f(i["inicio"]), f(i["fin"]),
            t(i["objetivo"]), t(i["estrategia"]), t(i["politica"]), t(i["programa"]), t(i["ods"]),
            t(i["comentarios"])])
        codigo = t(i["codigo"])
        lineas += ["", f"INSERT INTO interaccion ({COLUMNAS}) SELECT {valores} FROM aliado "
                       f"WHERE nombre = {t(i['aliados'][0])} "
                       f"AND NOT EXISTS (SELECT 1 FROM interaccion x WHERE x.codigo = {codigo});"]
        for orden, nombre in enumerate(i["aliados"], start=1):
            lineas.append(
                f"INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, {orden} "
                f"FROM interaccion i, aliado a WHERE i.codigo = {codigo} AND a.nombre = {t(nombre)} "
                f"AND NOT EXISTS (SELECT 1 FROM interaccion_aliado x WHERE x.interaccion_id = i.id "
                f"AND x.orden = {orden});")
        for orden, nombre in enumerate(i["entidades"], start=1):
            lineas.append(
                f"INSERT INTO interaccion_entidad (interaccion_id, entidad_id, orden) SELECT i.id, e.id, {orden} "
                f"FROM interaccion i, entidad e WHERE i.codigo = {codigo} AND e.nombre = {t(nombre)} "
                f"AND NOT EXISTS (SELECT 1 FROM interaccion_entidad x WHERE x.interaccion_id = i.id "
                f"AND x.orden = {orden});")
    return "\n".join(lineas) + "\n"


# Resúmenes diarios: todo es ficticio, como la edición de V10 (organizaciones inventadas, enlaces a example.org).
FUENTES = ["Red de Ciudades del Sur (ejemplo)", "Fondo Ejemplo", "Diario de Ejemplo", "Agencia Global de Ejemplo",
           "Observatorio Urbano de Ejemplo", "Premios Ciudad Ejemplo", "Boletín Internacional de Ejemplo"]
CONVOCATORIAS = [
    "{org} abre una convocatoria para proyectos de {tema}",
    "{org} ofrece asistencia técnica en {tema} a gobiernos locales",
    "{org} anuncia becas de formación en {tema}",
    "Nueva línea de financiación de {org} para {tema}",
]
NOTICIAS = [
    "Ciudad de Ejemplo presenta resultados de su programa de {tema}",
    "Una red de ciudades publica una guía sobre {tema}",
    "Ciudad Modelo firma un acuerdo internacional de {tema}",
    "Estudio de {org} compara políticas de {tema} en América Latina",
]
RECONOCIMIENTOS = [
    "Ciudad Modelo recibe un premio por su estrategia de {tema}",
    "{org} reconoce a tres ciudades por sus avances en {tema}",
]
RELEVANCIA = {
    "CONVOCATORIA": "Admite gobiernos locales de Colombia y podría apoyar las acciones de {tema} del Distrito.",
    "NOTICIA": "La experiencia en {tema} podría servir de referencia para las entidades distritales.",
    "RECONOCIMIENTO": "Señala un referente en {tema} para un intercambio técnico. No es una convocatoria abierta.",
}


def ediciones_resumen(rnd):
    temas = sorted({tema for lista in base.TEMAS_POR_SECTOR.values() for tema in lista})
    dia, ediciones = PRIMER_DIA_RESUMEN, []
    while dia <= ULTIMO_DIA_RESUMEN:
        novedades = []
        for orden in range(1, rnd.randint(4, 7) + 1):
            tipo = rnd.choices(["CONVOCATORIA", "NOTICIA", "RECONOCIMIENTO"], [35, 50, 15])[0]
            plantillas = {"CONVOCATORIA": CONVOCATORIAS, "NOTICIA": NOTICIAS, "RECONOCIMIENTO": RECONOCIMIENTOS}[tipo]
            org, tema = rnd.choice(FUENTES), rnd.choice(temas)
            con_contacto = tipo == "CONVOCATORIA" and rnd.random() < 0.6
            novedades.append({
                "orden": orden, "tipo": tipo,
                "titulo": rnd.choice(plantillas).format(org=org.replace(" (ejemplo)", ""), tema=tema),
                "fecha": dia - timedelta(days=rnd.randint(1, 5)), "fuente": org,
                "url": f"https://example.org/resumen/{dia.isoformat()}/{orden}",
                "relevancia": RELEVANCIA[tipo].format(tema=tema),
                "contacto": f"Secretariado de {org}" if con_contacto else None,
                "plazo": dia + timedelta(days=rnd.randint(20, 90)) if con_contacto else None,
            })
        ediciones.append((dia, novedades))
        dia += timedelta(days=1)
    return ediciones


def sql_resumenes(ediciones):
    t, f = base.sql_texto, base.sql_fecha
    lineas = ["-- Resúmenes diarios de demostración generados por herramientas/ampliar_datos_mock.py. No editar a mano.",
              "-- Ediciones de ejemplo (ejemplo = 1), ficticias: organizaciones inventadas y enlaces a example.org.",
              "-- La fila del usuario demo sirve de origen de una sola fila (SQL portable a Oracle 19c, sin DUAL)."]
    for dia, novedades in ediciones:
        fecha = f(dia)
        lineas += ["", f"INSERT INTO edicion_resumen (fecha, ejemplo) SELECT {fecha}, 1 FROM usuario "
                       f"WHERE nombre_usuario = 'servidor.demo' "
                       f"AND NOT EXISTS (SELECT 1 FROM edicion_resumen x WHERE x.fecha = {fecha});"]
        for n in novedades:
            plazo = "NULL" if n["plazo"] is None else f(n["plazo"])
            lineas.append(
                "INSERT INTO novedad_resumen (edicion_id, orden, tipo, titulo, fecha, fuente_nombre, fuente_url, "
                f"relevancia, contacto, plazo) SELECT e.id, {n['orden']}, {t(n['tipo'])}, {t(n['titulo'])}, "
                f"{f(n['fecha'])}, {t(n['fuente'])}, {t(n['url'])}, {t(n['relevancia'])}, {t(n['contacto'])}, "
                f"{plazo} FROM edicion_resumen e WHERE e.fecha = {fecha} AND e.ejemplo = 1 "
                f"AND NOT EXISTS (SELECT 1 FROM novedad_resumen x WHERE x.edicion_id = e.id "
                f"AND x.orden = {n['orden']});")
    return "\n".join(lineas) + "\n"


def main():
    rnd = random.Random(SEMILLA)
    aliados, entidades, alineaciones, codigos = leer_v2()
    interacciones = nuevas_interacciones(aliados, entidades, alineaciones, codigos, rnd)
    ediciones = ediciones_resumen(rnd)
    DEMO.mkdir(parents=True, exist_ok=True)
    for nombre, contenido in (("R__interacciones_demo.sql", sql_interacciones(interacciones)),
                              ("R__resumenes_diarios_demo.sql", sql_resumenes(ediciones))):
        with open(DEMO / nombre, "w", encoding="utf-8", newline="\n") as salida:
            salida.write(contenido)
    print(f"{len(interacciones)} interacciones nuevas ({len(codigos) + len(interacciones)} en total), "
          f"{len(ediciones)} ediciones con {sum(len(n) for _, n in ediciones)} novedades")


if __name__ == "__main__":
    main()
