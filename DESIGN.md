# DESIGN — Referencia de GLOBO 1.0

## Interfaz de GLOBO 2.0

- El inicio ciudadano combina una portada editorial con una búsqueda directa y accesos a oportunidades. El menú «Explorar» agrupa los módulos de datos y cooperación y los de oportunidades. La jerarquía editorial toma como referencia la ficha local de Airbnb.org en Refero.
- El inicio de sesión institucional dispone la fotografía de Bogotá al lado del formulario en pantallas amplias. En pantallas estrechas, el formulario ocupa una sola columna y conserva el enlace al portal ciudadano.
- El panel abre con una portada editorial para la edición diaria. Usa la fotografía y la composición dividida del inicio ciudadano, con jerarquía de titulares y separadores inspirados en Linear y el marco fotográfico de Airbnb en Refero. La Ruta de cooperación es institucional y se abre desde la edición.
- El naranja `#F05A28` y el rojo `#E30613` conservan la identidad. Las acciones principales usan `#A83519` con texto blanco. Manrope se sirve localmente como fuente de la interfaz, incluidos los componentes de Angular Material.
- La fotografía del centro de Bogotá es de Maxweytv y se sirve en WebP. [Fuente y licencia CC0](https://commons.wikimedia.org/wiki/File:Centro_de_Bogot%C3%A1_desde_el_cerro_de_Guadalupe.jpg).

## Referencia histórica

Este documento resume dos fuentes de GLOBO 1.0, tomadas en noviembre de 2026:
- capturas de pantalla del sistema (`alcaldiabogota.gov.co/globo`, v1.9.0);
- el reporte exportado "matriz de cooperación" del 4 de mayo de 2026.

Sirve **solo como referencia** visual y para entender el sistema actual; GLOBO 2.0 no tiene que copiarlo.
Aquí no se reproducen nombres de personas ni textos reales.

## Identidad visual

| Elemento | Observado | Valor aproximado |
|---|---|---|
| Logo | "BOGOTÁ" en rojo con estrellas amarillas/naranjas, arriba a la izquierda | rojo `#E30613` |
| Color primario | Naranja: banner, botones principales, iconos, marcador de títulos | `#F05A28` |
| Banner de inicio | Degradado naranja–rojo con skyline de Bogotá, logo GLOBO (globo terráqueo con forma de globo aerostático) y el subtítulo "Sistema de Información Bogotá Global" | — |
| Botón secundario | Azul (Ver duplicados, Cambiar usuario de interacciones) | `#3F51B5` |
| Botón terciario | Rosado (Historial de cambios) | `#E91E63` |
| Fondo | Gris muy claro, con contenido en tarjetas blancas | `#F5F5F5` / `#FFFFFF` |
| Tipografía | Sans-serif tipo Roboto, estilo Material | — |

Los valores hex son aproximados, tomados a ojo de las capturas.

**Patrones repetidos**
- Título de sección con un cuadrado naranja a la izquierda ("Usuarios registrados", "Aliados registrados").
- Tablas con un filtro general arriba, un filtro por columna con icono de embudo y paginación "Registros por página" (5 por defecto).
- Acciones por fila: lápiz azul para editar y ojo rosado para ver.
- Chips de estado: verde para "Aprobado" y amarillo para "En revisión CDRI".
- Página índice con iconos grandes naranjas (Gestión de aliados, Gestión de entidades, Gestión de usuarios).
- Botón "Manual" con borde rosado, arriba a la derecha.

## Navegación

- **Sin sesión:** Interacciones · Iniciar sesión
- **Con sesión:** Inicio · Usuarios y roles · Interacciones · Configuración · Reportes · Cerrar sesión

## Pantallas observadas

### Inicio — "Resumen de Cooperación Internacional"
- Una barra naranja con título, "Última actualización" y un botón para refrescar.
- Dos pestañas: **Resumen General** y **Mapa por País**.
- Tarjetas de indicadores por color:

| Indicador | Color | Valor en la captura |
|---|---|---|
| Total interacciones | naranja | 4061 |
| Aprobadas | verde | 3772 |
| En diligenciamiento | amarillo | 129 |
| En revisión CDRI | turquesa | 125 |
| En revisión Admin | gris | 0 |

- Debajo, los totales de **Aliados** (1267) y **Entidades** (66).

### Interacciones (listado)
- Columnas: Fecha creación · Usuario · Estado · Periodo · Nombre interacción · Entidad · Acciones.
- Botón "Ver duplicados" y paginación (≈4027 registros).

### Usuarios y roles
- Página índice: Gestión de aliados · Gestión de entidades · Gestión de usuarios.
- **Usuarios registrados:**
  - Columnas: Documento · Rol · Nombres y apellidos · Enlace · Estado (Activo/Inactivo) · Cambiar contraseña.
  - Botones: Crear usuario · Cambiar usuario de interacciones · Historial de cambios.
- **Aliados registrados:**
  - Columnas: Nombre · Naturaleza · País · Editar.
  - Botones: Crear aliado · Ver duplicados.

## Comprensión del sistema

### Roles vistos
- **Enlace Entidad Distrital:** una o más personas por entidad que registran interacciones.
- **CDRI:** revisa las interacciones ("En revisión CDRI").
- **Admin:** hace una revisión final ("En revisión Admin").

### Flujo de una interacción
En diligenciamiento → En revisión CDRI → En revisión Admin → Aprobado

El reporte trae una hoja por etapa: "aprobadas", "CDRI" y "Diligenciamiento". Este estado de flujo es distinto del campo `estado` (por ejemplo, VIGENTE).

**GLOBO 2.0 no incluye este flujo de aprobación.**

## Modelo de una interacción (según el reporte exportado)

Una interacción tiene **de 1 a 3 aliados** (principal, dos y tres) y **de 1 a 3 entidades distritales** (principal, dos y tres), cada entidad con su sector.

| Grupo | Columna del reporte | Tipo | Notas |
|---|---|---|---|
| Identificación | `id` | texto | Formato `AAAA-NNNN` (por ejemplo, `2026-0001`) |
| | `fechaRegistro` | fecha | |
| | `responsable` | texto | Servidor que registró la interacción. En los datos mock es ficticio |
| | `Novedad` | texto | Nota de revisión de la CDRI (flujo); no entra al prototipo |
| Acompañamiento | `acompanamientoDdri` | SI/NO | Acompañamiento de la CDRI |
| Aliados (×3) | `nombreAliado{Principal,Dos,Tres}` | texto | Organizaciones, no personas |
| | `nacionalidadAliado…` | catálogo | País u "ORGANISMO NO ESTATAL" / "UNION EUROPEA" |
| | `naturalezaAliado…` | catálogo | |
| Entidades (×3) | `sector{Principal,Dos,Tres}` | catálogo | |
| | `entidad{Principal,Dos,Tres}` | catálogo | |
| Clasificación | `tipoAccion` | catálogo | |
| | `tipoColaboracion` | catálogo | |
| | `nombreInteraccion` | texto (≤ 250) | |
| | `descripcionInteraccion` | texto (≤ 2000) | Texto libre; puede mencionar personas |
| | `esAplicacion` | SI/NO | **Indica si es una convocatoria** (becas, cursos…) |
| | `reembolsable` | catálogo | Casi siempre N/A |
| | `tipoInstrumento` | catálogo | |
| Aporte del aliado | `valorAporteAliado`, `monedaAporteAliado`, `valorAporteAliadoCop` | número, catálogo, número | Uno por interacción, no por aliado |
| Contrapartida (entidad) | `valorContrapartida`, `monedaContrapartida`, `valorContrapartidaCop` | número, catálogo, número | |
| | `valorTotal` | número (COP) | Aporte del aliado + contrapartida |
| Estado | `estado` | catálogo | |
| | `formalizacionLegal` | catálogo | |
| | `fechaInicio`, `fechaFinalizacion` | fecha | |
| Alineación (plan 2024-2027) | `objetivoPDD`, `estrategiaPD`, `politicasPublicas`, `programas`, `ods` | catálogo | |
| Seguimiento | `comentarios` | texto (≤ 2000) | Equivale al "Avance" del formulario; puede mencionar personas |

**No están en el reporte**, aunque se vieron en el formulario: aporte no monetario, plan de desarrollo, periodo y documentos adjuntos.

## Catálogos (valores reales del reporte, depurados)

Se omiten los valores mal digitados. Por ejemplo, "IDT" aparece como sector y el nombre de una entidad aparece como nacionalidad. Esto confirma el problema de calidad de datos que menciona la ficha del reto.

- **estado:** VIGENTE · TERMINADO · PROPUESTA APLICACION REU INTRODUCCION · NO ACEPTADO
- **formalizacionLegal:** NO ES NECESARIA · CON FORMALIZACION · SIN FORMALIZACION · EN TRAMITE
- **tipoAccion:** DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO · COOPERACION INTERNACIONAL · MISION · COOPERACION COL-COL
- **tipoColaboracion:** EVENTO/CAMPAÑA · ALIANZAS · BUENAS PRACTICAS INTERCAMBIO DE CONOCIMIENTO · ASISTENCIA TECNICA · CURSO/CAPACITACION · CONVENIO DE COOPERACION · PREMIO · PUBLICACION · DONACION
- **tipoInstrumento:** Sin tipo de instrumento · Memorando de Entendimiento · Carta o Memorando de intención · Convenio · Acuerdo · Protocolo
- **naturalezaAliado:** RED ORGANISMOS MULTILATERALES · GOBIERNO NACIONAL · ESAL ONG FUNDACION · GOBIERNO LOCAL · EMPRESA · ACADEMIA
- **nacionalidadAliado:** ORGANISMO NO ESTATAL · UNION EUROPEA · COLOMBIA · ESTADOS UNIDOS · ESPAÑA · MEXICO · SUIZA · BRASIL · JAPON · CHINA · PERU · CANADA · COREA DEL SUR · ARGENTINA · ECUADOR · CHEQUIA · INDIA · KOSOVO · ALEMANIA · DINAMARCA · PAISES BAJOS · FRANCIA · SUECIA · REINO UNIDO
- **moneda:** USD DOLAR AMERICANO · EURO · PESO COLOMBIANO
- **reembolsable:** N/A · Si · No
- **sector:** Desarrollo Económico Industria y Turismo · Gestión Pública · Movilidad · Mujer · Seguridad Convivencia y Justicia · Ambiente · Hábitat · Cultura, Recreación y Deporte · Educación · Salud · Gobierno · Hacienda · Planeación · Integración social
- **entidad:**
  - Instituto Distrital de Turismo
  - Consejería Distrital de Relaciones Internacionales
  - Secretaría Distrital de Movilidad
  - Instituto Distrital de Recreación y Deporte
  - Secretaría Distrital de la Mujer
  - Secretaría Distrital de Seguridad, Convivencia y Justicia
  - Instituto Distrital de Protección y Bienestar Animal
  - Empresa de Renovación y Desarrollo Urbano
  - Secretaría de Educación del Distrito
  - Secretaría General Alcaldía Mayor de Bogotá
  - Secretaría Distrital de Salud
  - Unidad Administrativa Especial Cuerpo Oficial de Bomberos de Bogotá
  - Laboratorio de Innovación Pública de Bogotá IBO
  - Consejería Distrital de Paz, Víctimas y Reconciliación
  - Departamento Administrativo de la Defensoría del Espacio Público
  - Secretaría Distrital de Desarrollo Económico
  - Instituto Distrital del Patrimonio Cultural
  - Secretaría Distrital de Cultura, Recreación y Deporte
  - Secretaría Distrital de Hacienda
  - Secretaría Distrital de Ambiente
  - Subsecretaría de Servicio a la ciudadanía
  - Secretaría Distrital de Planeación
  - Consejería Distrital de Tecnologías de la Información y la Comunicación
- **objetivoPDD:**
  - 1. Bogotá avanza en su seguridad
  - 2. Bogotá confía en su bien-estar
  - 3. Bogotá confía en su potencial
  - 4. Bogotá ordena su territorio y avanza en su acción climática
  - 5. Bogotá confía en su gobierno
- **estrategiaPD:**
  - Estrategia de Internacionalización
  - ¡Bogotá, una ciudad saludable con bien-estar!
  - Espacio público óptimo y movilidad segura
  - Seguridad y justicia fortalecidas
  - Bogotá le apuesta a un hábitat incluyente
  - ¡Bogotá se fortalece con un Gobierno abierto, cercano, eficiente, transparente e íntegro!
  - La educación como derecho y pilar de desarrollo para el presente y el futuro
  - Transformación digital y la innovación, como motor de desarrollo económico y social de Bogotá
  - Bogotá protege el ambiente y se compromete con la acción climática
  - …y otras del plan
- **politicasPublicas** (más frecuentes): Turismo · No aplica · Movilidad Motorizada de Cero y Bajas Emisiones · Deporte, Recreación, Actividad Física, Parques y Escenarios · Mujeres · Migrantes · Bienestar Animal · Hábitat · Bogotá Territorio Inteligente · Acción Climática · Ciencia, Tecnología e Innovación · Cultura Ciudadana · Educación · Servicio a la Ciudadanía · Derechos Humanos · Afro-Palenquero
- **programas** (más frecuentes):
  - 3.22. Bogotá, una ciudad de puertas abiertas al mundo
  - 1.06. Movilidad segura e inclusiva
  - 2.14. Bogotá deportiva, recreativa, artística, patrimonial e intercultural
  - 2.15. Bogotá protege todas las formas de vida
  - 3.18. Ciencia, tecnología e innovación
  - 3.16. La educación como eje del potencial humano
  - 4.24. Revitalización y renovación urbana y rural con inclusión
  - 4.25. Aumento de la resiliencia al cambio climático
  - 5.35. Bogotá ciudad inteligente
  - 2.10. Salud Pública Integrada e Integral
  - No Aplica
- **ods:** los 17 ODS. Los más usados son 17 Alianzas, 9 Industria e innovación, 8 Trabajo decente, 11 Ciudades sostenibles, 3 Salud, 16 Paz y justicia, 5 Equidad de género, 4 Educación y 13 Acción por el clima.

## Reglas de publicación (GLOBO 2.0)
- Ciudadano y usuario interno ven la misma información de cooperación, incluidos los aportes. El campo público de responsable muestra «Enlace distrital». La auditoría conserva la cuenta que registró la operación.
- Los textos libres de la base real pueden mencionar personas. Los datos mock no deben hacerlo.
