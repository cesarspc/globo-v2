"""Genera la migración Flyway con datos mock de interacciones.

Lee el reporte exportado de GLOBO 1.0 (no versionado: contiene datos personales) y toma solo:
- nombres de aliados, alterados para que no sean idénticos a los reales;
- combinaciones de catálogos (sector/entidad, alineación con el plan), revueltas entre filas.
Los textos (nombre, descripción, comentarios) y el responsable son inventados: nunca se copian textos reales.

Uso: python -I herramientas/generar_datos_mock.py <reporte.xlsx> <salida.sql>
"""
import random
import re
import sys
from datetime import date, timedelta

import openpyxl

SEMILLA = 2026
HOY = date(2026, 11, 30)
TOTAL_POR_ESTADO = {
    "VIGENTE": 16,
    "TERMINADO": 24,
    "PROPUESTA APLICACION REU INTRODUCCION": 6,
    "NO ACEPTADO": 4,
}

SECTORES_VALIDOS = {
    "Desarrollo Económico Industria y Turismo", "Gestión Pública", "Movilidad", "Mujer",
    "Seguridad Convivencia y Justicia", "Ambiente", "Hábitat", "Cultura, Recreación y Deporte",
    "Educación", "Salud", "Gobierno", "Hacienda", "Planeación", "Integración social",
}
# Sectores mal digitados en el reporte -> sector correcto.
CORRECCION_SECTOR = {
    "IDRD Instituto Distrital de Recreación y Deporte": "Cultura, Recreación y Deporte",
    "IDT": "Desarrollo Económico Industria y Turismo",
    "Secretaría General de la Alcaldía de Bogotá": "Gestión Pública",
}
TIPO_COLABORACION = {
    "EVENTOCAMPAÑA": "EVENTO/CAMPAÑA",
    "CURSOCAPACITACION": "CURSO/CAPACITACION",
}
TIPOS_ACCION = ["DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO", "COOPERACION INTERNACIONAL", "MISION",
                "COOPERACION COL-COL"]
PESOS_ACCION = [45, 42, 10, 3]
TIPOS_COLABORACION = ["EVENTO/CAMPAÑA", "ALIANZAS", "BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO",
                      "ASISTENCIA TECNICA", "CURSO/CAPACITACION", "CONVENIO DE COOPERACION", "PREMIO",
                      "PUBLICACION", "DONACION"]
PESOS_COLABORACION = [35, 15, 15, 9, 8, 7, 5, 3, 3]
TASA_COP = {"USD DOLAR AMERICANO": 4000, "EURO": 4400, "PESO COLOMBIANO": 1}

# Sustituciones palabra por palabra para alterar los nombres de aliados.
SUSTITUCIONES = {
    "Agencia": "Oficina", "Internacional": "Global", "International": "Global", "Council": "Network",
    "Fundación": "Corporación", "Foundation": "Trust", "Cámara": "Asociación", "Comercio": "Negocios",
    "Universidad": "Instituto Universitario", "University": "College", "Ciudad": "Municipio",
    "City": "Metro", "Cities": "Metros", "Programa": "Iniciativa", "Program": "Initiative",
    "Red": "Alianza", "Network": "Alliance", "Embajada": "Representación Diplomática",
    "Organización": "Organismo", "Organization": "Body", "Banco": "Fondo", "Bank": "Fund",
    "Instituto": "Centro", "Institute": "Center", "Asociación": "Federación",
    "Association": "Federation", "Consejo": "Junta", "Ministerio": "Secretaría Nacional",
    "Gobierno": "Administración", "Mayors": "Leaders", "Global": "Worldwide", "Mundial": "Global",
    "Desarrollo": "Progreso", "Development": "Growth", "Cooperación": "Colaboración",
    "Cooperation": "Collaboration", "Comunidad": "Región", "Frente": "Foro", "Nacional": "Federal",
}
VOCALES = "aeiou"

TEMAS_POR_SECTOR = {
    "Desarrollo Económico Industria y Turismo": ["turismo sostenible", "promoción de destino", "emprendimiento"],
    "Gestión Pública": ["diplomacia de ciudad", "gobierno abierto", "redes de ciudades"],
    "Movilidad": ["movilidad eléctrica", "seguridad vial", "transporte público"],
    "Mujer": ["autonomía económica de las mujeres", "prevención de violencias de género"],
    "Seguridad Convivencia y Justicia": ["convivencia ciudadana", "prevención del delito"],
    "Ambiente": ["acción climática", "calidad del aire", "protección de humedales"],
    "Hábitat": ["renovación urbana", "vivienda incluyente"],
    "Cultura, Recreación y Deporte": ["deporte y recreación", "patrimonio cultural", "economía creativa"],
    "Educación": ["educación bilingüe", "intercambio académico"],
    "Salud": ["salud pública", "bienestar animal"],
    "Gobierno": ["participación ciudadana", "gestión local"],
    "Hacienda": ["finanzas públicas", "obras por impuestos"],
    "Planeación": ["ordenamiento territorial", "datos para la planeación"],
    "Integración social": ["inclusión social", "atención a población migrante"],
}
FORMATO_NOMBRE = {
    "EVENTO/CAMPAÑA": "Encuentro internacional sobre {tema}",
    "ALIANZAS": "Alianza para {tema}",
    "BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO": "Intercambio de buenas prácticas en {tema}",
    "ASISTENCIA TECNICA": "Asistencia técnica en {tema}",
    "CURSO/CAPACITACION": "Convocatoria de formación en {tema}",
    "CONVENIO DE COOPERACION": "Convenio de cooperación en {tema}",
    "PREMIO": "Postulación a premio internacional en {tema}",
    "PUBLICACION": "Publicación conjunta sobre {tema}",
    "DONACION": "Donación para proyectos de {tema}",
}
COMENTARIO_POR_ESTADO = {
    "VIGENTE": "La iniciativa avanza según el plan de trabajo acordado con el aliado.",
    "TERMINADO": "La interacción concluyó y sus resultados quedaron documentados por la entidad.",
    "PROPUESTA APLICACION REU INTRODUCCION": "Se presentó la propuesta y se espera respuesta del aliado.",
    "NO ACEPTADO": "El aliado no aceptó la propuesta en esta convocatoria.",
}


def limpiar(valor):
    return re.sub(r"\s+", " ", str(valor or "")).strip()


def alterar_nombre(nombre, rnd):
    palabras = nombre.split(" ")
    cambiadas = [SUSTITUCIONES.get(p, p) for p in palabras]
    if cambiadas != palabras:
        return " ".join(cambiadas)
    # Sin palabra sustituible: cambiar una vocal para que el nombre no sea idéntico.
    posiciones = [i for i, c in enumerate(nombre) if c.lower() in VOCALES]
    if not posiciones:
        return nombre + " Latam"
    i = rnd.choice(posiciones)
    otra = rnd.choice([v for v in VOCALES if v != nombre[i].lower()])
    return nombre[:i] + (otra.upper() if nombre[i].isupper() else otra) + nombre[i + 1:]


def leer_reporte(ruta):
    wb = openpyxl.load_workbook(ruta, read_only=True, data_only=True)
    filas = []
    for ws in wb.worksheets:
        datos = list(ws.iter_rows(values_only=True))
        encabezado = [limpiar(h) for h in datos[0]]
        for fila in datos[1:]:
            if any(fila):
                filas.append({h: limpiar(v) for h, v in zip(encabezado, fila)})
    return filas


def extraer_catalogos(filas, rnd):
    aliados, entidades, alineaciones = {}, {}, []
    naturalezas = {"RED ORGANISMOS MULTILATERALES", "GOBIERNO NACIONAL", "ESAL ONG FUNDACION",
                   "GOBIERNO LOCAL", "EMPRESA", "ACADEMIA"}
    for f in filas:
        for sufijo in ("Principal", "Dos", "Tres"):
            nombre = f.get(f"nombreAliado{sufijo}", "")
            nacionalidad = f.get(f"nacionalidadAliado{sufijo}", "")
            naturaleza = f.get(f"naturalezaAliado{sufijo}", "")
            if nombre and naturaleza in naturalezas and nacionalidad.isupper():
                aliados.setdefault(nombre, (nacionalidad, naturaleza))
        for sufijo in ("Principal", "Dos", "Tres"):
            entidad = f.get(f"entidad{sufijo}", "")
            sector = CORRECCION_SECTOR.get(f.get(f"sector{sufijo}", ""), f.get(f"sector{sufijo}", ""))
            if entidad and sector in SECTORES_VALIDOS:
                entidades.setdefault(entidad, sector)
        if f.get("objetivoPDD") and f.get("programas"):
            alineaciones.append((f["objetivoPDD"], f["estrategiaPD"], f["politicasPublicas"],
                                 f["programas"], f["ods"]))
    alterados = {}
    for nombre, datos in sorted(aliados.items()):
        nuevo = alterar_nombre(nombre, rnd)
        while nuevo in alterados:
            nuevo += " II"
        alterados[nuevo] = datos
    return alterados, entidades, alineaciones


def fecha_aleatoria(rnd, desde, hasta):
    return desde + timedelta(days=rnd.randint(0, (hasta - desde).days))


def fechas_para(estado, rnd):
    if estado == "VIGENTE":
        inicio = fecha_aleatoria(rnd, date(2025, 1, 1), date(2026, 10, 31))
        fin = fecha_aleatoria(rnd, date(2026, 12, 15), date(2028, 6, 30))
    elif estado == "TERMINADO":
        inicio = fecha_aleatoria(rnd, date(2024, 1, 15), date(2026, 9, 30))
        fin = min(inicio + timedelta(days=rnd.randint(1, 300)), HOY - timedelta(days=1))
    elif estado == "PROPUESTA APLICACION REU INTRODUCCION":
        inicio = fecha_aleatoria(rnd, date(2026, 6, 1), date(2026, 11, 20))
        fin = fecha_aleatoria(rnd, date(2026, 12, 31), date(2027, 12, 31))
    else:
        inicio = fecha_aleatoria(rnd, date(2024, 3, 1), date(2026, 8, 31))
        fin = inicio + timedelta(days=rnd.randint(1, 60))
    registro = inicio - timedelta(days=rnd.randint(0, 30))
    return registro, inicio, fin


def construir_interacciones(aliados, entidades, alineaciones, rnd):
    nombres_aliados = sorted(aliados)
    nombres_entidades = sorted(entidades)
    interacciones = []
    for estado, cantidad in TOTAL_POR_ESTADO.items():
        for _ in range(cantidad):
            registro, inicio, fin = fechas_para(estado, rnd)
            colaboracion = rnd.choices(TIPOS_COLABORACION, PESOS_COLABORACION)[0]
            n_aliados = rnd.choices([1, 2, 3], [80, 15, 5])[0]
            n_entidades = rnd.choices([1, 2, 3], [86, 10, 4])[0]
            sus_entidades = rnd.sample(nombres_entidades, n_entidades)
            tema = rnd.choice(TEMAS_POR_SECTOR[entidades[sus_entidades[0]]])
            sus_aliados = rnd.sample(nombres_aliados, n_aliados)
            if colaboracion in ("ALIANZAS", "CONVENIO DE COOPERACION"):
                instrumento = rnd.choice(["Memorando de Entendimiento", "Carta o Memorando de intención",
                                          "Convenio", "Acuerdo", "Protocolo"])
                formalizacion = rnd.choice(["CON FORMALIZACION", "EN TRAMITE"])
            else:
                instrumento = "Sin tipo de instrumento"
                formalizacion = rnd.choices(["NO ES NECESARIA", "SIN FORMALIZACION"], [85, 15])[0]
            aporte = contrapartida = None
            if rnd.random() < 0.3:
                moneda = rnd.choice(list(TASA_COP))
                valor = rnd.choice([5000, 12000, 25000, 40000, 80000, 150000])
                if moneda == "PESO COLOMBIANO":
                    valor *= 4000
                aporte = (valor, moneda, valor * TASA_COP[moneda])
                if rnd.random() < 0.5:
                    valor_c = rnd.choice([20, 50, 100, 250]) * 1_000_000
                    contrapartida = (valor_c, "PESO COLOMBIANO", valor_c)
            objetivo, estrategia, politica, programa, ods = rnd.choice(alineaciones)
            interacciones.append({
                "registro": registro, "inicio": inicio, "fin": fin, "estado": estado,
                "acompanamiento": 1 if rnd.random() < 0.9 else 0,
                "tipo_accion": rnd.choices(TIPOS_ACCION, PESOS_ACCION)[0],
                "tipo_colaboracion": colaboracion,
                "nombre": FORMATO_NOMBRE[colaboracion].format(tema=tema) + f" con {sus_aliados[0]}",
                "descripcion": (f"{sus_entidades[0]} articula con {', '.join(sus_aliados)} acciones de "
                                f"{tema} para fortalecer la proyección internacional de Bogotá."),
                "es_aplicacion": 1 if colaboracion in ("CURSO/CAPACITACION", "PREMIO") or rnd.random() < 0.1 else 0,
                "instrumento": instrumento, "formalizacion": formalizacion,
                "aporte": aporte, "contrapartida": contrapartida,
                "objetivo": objetivo, "estrategia": estrategia, "politica": politica,
                "programa": programa, "ods": ods,
                "comentarios": COMENTARIO_POR_ESTADO[estado],
                "aliados": sus_aliados, "entidades": sus_entidades,
            })
    interacciones.sort(key=lambda i: (i["registro"], i["nombre"]))
    consecutivo = {}
    for n, i in enumerate(interacciones, start=1):
        anio = i["registro"].year
        consecutivo[anio] = consecutivo.get(anio, 0) + 1
        i["codigo"] = f"{anio}-{consecutivo[anio]:04d}"
        i["responsable"] = f"Usuario enlace {n:02d}"
    return interacciones


def sql_texto(valor):
    return "NULL" if valor is None else "'" + str(valor).replace("'", "''") + "'"


def sql_fecha(valor):
    return f"DATE '{valor.isoformat()}'"


def sql_numero(valor):
    return "NULL" if valor is None else str(valor)


def generar_sql(aliados, entidades, interacciones):
    usados_a = sorted({a for i in interacciones for a in i["aliados"]})
    usadas_e = sorted({e for i in interacciones for e in i["entidades"]})
    lineas = ["-- Datos mock generados por herramientas/generar_datos_mock.py. No editar a mano.", ""]
    for nombre in usados_a:
        nacionalidad, naturaleza = aliados[nombre]
        lineas.append(f"INSERT INTO aliado (nombre, nacionalidad, naturaleza) VALUES "
                      f"({sql_texto(nombre)}, {sql_texto(nacionalidad)}, {sql_texto(naturaleza)});")
    lineas.append("")
    for nombre in usadas_e:
        lineas.append(f"INSERT INTO entidad (nombre, sector) VALUES "
                      f"({sql_texto(nombre)}, {sql_texto(entidades[nombre])});")
    for i in interacciones:
        aporte = i["aporte"] or (None, None, None)
        contra = i["contrapartida"] or (None, None, None)
        total = (aporte[2] or 0) + (contra[2] or 0)
        lineas += ["", (
            "INSERT INTO interaccion (codigo, fecha_registro, responsable, acompanamiento_cdri, tipo_accion, "
            "tipo_colaboracion, nombre, descripcion, es_aplicacion, reembolsable, tipo_instrumento, "
            "valor_aporte_aliado, moneda_aporte_aliado, valor_aporte_aliado_cop, valor_contrapartida, "
            "moneda_contrapartida, valor_contrapartida_cop, valor_total, estado, formalizacion_legal, "
            "fecha_inicio, fecha_finalizacion, objetivo_pdd, estrategia_pd, politica_publica, programa, ods, "
            "comentarios) VALUES ("
            + ", ".join([
                sql_texto(i["codigo"]), sql_fecha(i["registro"]), sql_texto(i["responsable"]),
                str(i["acompanamiento"]), sql_texto(i["tipo_accion"]), sql_texto(i["tipo_colaboracion"]),
                sql_texto(i["nombre"]), sql_texto(i["descripcion"]), str(i["es_aplicacion"]), "'N/A'",
                sql_texto(i["instrumento"]), sql_numero(aporte[0]), sql_texto(aporte[1]),
                sql_numero(aporte[2]), sql_numero(contra[0]), sql_texto(contra[1]), sql_numero(contra[2]),
                sql_numero(total), sql_texto(i["estado"]), sql_texto(i["formalizacion"]),
                sql_fecha(i["inicio"]), sql_fecha(i["fin"]), sql_texto(i["objetivo"]),
                sql_texto(i["estrategia"]), sql_texto(i["politica"]), sql_texto(i["programa"]),
                sql_texto(i["ods"]), sql_texto(i["comentarios"]),
            ]) + ");")]
        for orden, nombre in enumerate(i["aliados"], start=1):
            lineas.append(
                f"INSERT INTO interaccion_aliado (interaccion_id, aliado_id, orden) SELECT i.id, a.id, {orden} "
                f"FROM interaccion i, aliado a WHERE i.codigo = {sql_texto(i['codigo'])} "
                f"AND a.nombre = {sql_texto(nombre)};")
        for orden, nombre in enumerate(i["entidades"], start=1):
            lineas.append(
                f"INSERT INTO interaccion_entidad (interaccion_id, entidad_id, orden) SELECT i.id, e.id, {orden} "
                f"FROM interaccion i, entidad e WHERE i.codigo = {sql_texto(i['codigo'])} "
                f"AND e.nombre = {sql_texto(nombre)};")
    return "\n".join(lineas) + "\n"


def main():
    rnd = random.Random(SEMILLA)
    aliados, entidades, alineaciones = extraer_catalogos(leer_reporte(sys.argv[1]), rnd)
    interacciones = construir_interacciones(aliados, entidades, alineaciones, rnd)
    with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as salida:
        salida.write(generar_sql(aliados, entidades, interacciones))
    print(f"{len(interacciones)} interacciones, {len(aliados)} aliados disponibles, {len(entidades)} entidades")


if __name__ == "__main__":
    main()
