import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { RegistrarInteraccion } from './registrar-interaccion';

describe('RegistrarInteraccion', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RegistrarInteraccion],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const opciones = {
    tiposAccion: ['DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO', 'MISION'],
    tiposColaboracion: ['ALIANZAS', 'PREMIO'],
    estados: ['VIGENTE', 'TERMINADO'],
    tiposInstrumento: ['Sin tipo de instrumento', 'Convenio'],
    formalizaciones: ['NO ES NECESARIA', 'CON FORMALIZACION'],
    reembolsables: ['N/A', 'Si'],
    monedas: ['USD DOLAR AMERICANO', 'EURO', 'PESO COLOMBIANO'],
    monedaLocal: 'PESO COLOMBIANO',
    objetivos: [
      {
        nombre: '1. Bogotá avanza en su seguridad',
        estrategias: ['Seguridad y justicia fortalecidas', 'Espacio público óptimo y movilidad segura'],
      },
      {
        nombre: '3. Bogotá confía en su potencial',
        estrategias: [
          'Estrategia de Internacionalización',
          'La educación como derecho y pilar de desarrollo para el presente y el futuro',
        ],
      },
    ],
    politicas: ['No aplica', 'Turismo'],
    programas: ['3.22. Bogotá, una ciudad de puertas abiertas al mundo', '1.06. Movilidad segura e inclusiva'],
    ods: ['17. Alianzas para lograr los objetivos', '9. Industria, innovación e infraestructura'],
    planPorDefecto: {
      objetivoPdd: '3. Bogotá confía en su potencial',
      estrategiaPd: 'Estrategia de Internacionalización',
      politicaPublica: 'No aplica',
      programa: '3.22. Bogotá, una ciudad de puertas abiertas al mundo',
      ods: '17. Alianzas para lograr los objetivos',
    },
    porDefecto: {
      tipoInstrumento: 'Sin tipo de instrumento',
      formalizacionLegal: 'NO ES NECESARIA',
      reembolsable: 'N/A',
    },
    aliados: [{ id: 7, nombre: 'Air Canade' }],
    entidades: [{ id: 3, nombre: 'Instituto Distrital de Turismo' }],
  };

  async function abrir(datos: typeof opciones = opciones) {
    const fixture = TestBed.createComponent(RegistrarInteraccion);
    http.expectOne('/api/interno/opciones-interaccion').flush(datos);
    await fixture.whenStable();
    return fixture;
  }

  const campo = (el: HTMLElement, nombre: string) => el.querySelector<HTMLInputElement & HTMLSelectElement>(`[name=${nombre}]`)!;

  function escribir(el: HTMLElement, nombre: string, valor: string) {
    const c = campo(el, nombre);
    c.value = valor;
    c.dispatchEvent(new Event(c.tagName === 'SELECT' ? 'change' : 'input'));
  }

  function completarFormulario(el: HTMLElement, inicio = '2026-12-01', fin = '2026-12-15') {
    escribir(el, 'nombre', 'Intercambio de prueba');
    escribir(el, 'descripcion', 'Descripción de prueba');
    escribir(el, 'tipoAccion', 'MISION');
    escribir(el, 'tipoColaboracion', 'ALIANZAS');
    const aplicacion = campo(el, 'esAplicacion');
    aplicacion.checked = true;
    aplicacion.dispatchEvent(new Event('change'));
    escribir(el, 'estado', 'VIGENTE');
    escribir(el, 'fechaInicio', inicio);
    escribir(el, 'fechaFinalizacion', fin);
    escribir(el, 'aliadoId', '7');
    escribir(el, 'entidadId', '3');
  }

  const enviar = (el: HTMLElement) => el.querySelector('form')!.dispatchEvent(new Event('submit'));

  const textoDeLosErrores = (el: HTMLElement) => el.querySelector('.error')?.textContent ?? '';

  it('el formulario muestra los desplegables con las opciones que entrega el servidor', async () => {
    const el: HTMLElement = (await abrir()).nativeElement;
    const opcionesDe = (nombre: string) =>
      Array.from(el.querySelectorAll<HTMLOptionElement>(`select[name=${nombre}] option`)).map((o) => o.textContent!.trim());

    expect(opcionesDe('tipoAccion')).toEqual(['Seleccione…', 'DIPLOMACIA DE CIUDAD Y POSICIONAMIENTO', 'MISION']);
    expect(opcionesDe('tipoColaboracion')).toEqual(['Seleccione…', 'ALIANZAS', 'PREMIO']);
    expect(opcionesDe('estado')).toEqual(['Seleccione…', 'VIGENTE', 'TERMINADO']);
    expect(opcionesDe('aliadoId')).toEqual(['Seleccione…', 'Air Canade']);
    expect(opcionesDe('entidadId')).toEqual(['Seleccione…', 'Instituto Distrital de Turismo']);
  });

  it('al enviar el formulario completo, manda los datos y muestra el código registrado', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });
    expect(peticion.request.body).toEqual({
      nombre: 'Intercambio de prueba',
      descripcion: 'Descripción de prueba',
      tipoAccion: 'MISION',
      tipoColaboracion: 'ALIANZAS',
      esAplicacion: true,
      estado: 'VIGENTE',
      fechaInicio: '2026-12-01',
      fechaFinalizacion: '2026-12-15',
      aliadoId: 7,
      entidadId: 3,
      tipoInstrumento: 'Sin tipo de instrumento',
      formalizacionLegal: 'NO ES NECESARIA',
      reembolsable: 'N/A',
      acompanamientoCdri: false,
      comentarios: null,
      valorAporteAliado: null,
      monedaAporteAliado: null,
      valorContrapartida: null,
      monedaContrapartida: null,
      objetivoPdd: '3. Bogotá confía en su potencial',
      estrategiaPd: 'Estrategia de Internacionalización',
      politicaPublica: 'No aplica',
      programa: '3.22. Bogotá, una ciudad de puertas abiertas al mundo',
      ods: '17. Alianzas para lograr los objetivos',
    });
    peticion.flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(el.textContent).toContain('Interacción registrada con el código 2026-0016');
  });

  it('con campos obligatorios vacíos o fechas invertidas, muestra mensajes en español y no envía nada', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;

    enviar(el);
    await fixture.whenStable();
    for (const mensaje of [
      'El nombre es obligatorio',
      'El tipo de acción es obligatorio',
      'El tipo de colaboración es obligatorio',
      'El estado es obligatorio',
      'La fecha de inicio es obligatoria',
      'El aliado es obligatorio',
      'La entidad es obligatoria',
    ]) {
      expect(textoDeLosErrores(el)).toContain(mensaje);
    }

    completarFormulario(el, '2026-12-15', '2026-12-01');
    enviar(el);
    await fixture.whenStable();
    expect(textoDeLosErrores(el)).toContain('La fecha de finalización no puede ser anterior a la de inicio');
    http.expectNone('/api/interno/interacciones');
  });

  it('si el servidor rechaza los datos (400), muestra sus mensajes', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ errores: ['El aliado elegido no existe'] }, { status: 400, statusText: 'Bad Request' });
    await fixture.whenStable();

    expect(textoDeLosErrores(el)).toContain('El aliado elegido no existe');
  });

  // ── #4b: instrumento, formalización, reembolsable, acompañamiento de la CDRI y comentarios ──────────────────

  const opcionesDe = (el: HTMLElement, nombre: string) =>
    Array.from(el.querySelectorAll<HTMLOptionElement>(`select[name=${nombre}] option`)).map((o) => o.textContent!.trim());

  it('el formulario muestra los desplegables nuevos con sus opciones y los valores por defecto ya elegidos', async () => {
    const el: HTMLElement = (await abrir()).nativeElement;

    expect(opcionesDe(el, 'tipoInstrumento')).toEqual(['Sin tipo de instrumento', 'Convenio']);
    expect(opcionesDe(el, 'formalizacionLegal')).toEqual(['NO ES NECESARIA', 'CON FORMALIZACION']);
    expect(opcionesDe(el, 'reembolsable')).toEqual(['N/A', 'Si']);
    expect(campo(el, 'tipoInstrumento').value).toBe('Sin tipo de instrumento');
    expect(campo(el, 'formalizacionLegal').value).toBe('NO ES NECESARIA');
    expect(campo(el, 'reembolsable').value).toBe('N/A');
    expect(campo(el, 'acompanamientoCdri').checked).toBe(false);
  });

  function completarDatosAdicionales(el: HTMLElement) {
    escribir(el, 'tipoInstrumento', 'Convenio');
    escribir(el, 'formalizacionLegal', 'CON FORMALIZACION');
    escribir(el, 'reembolsable', 'Si');
    const acompanamiento = campo(el, 'acompanamientoCdri');
    acompanamiento.checked = true;
    acompanamiento.dispatchEvent(new Event('change'));
    escribir(el, 'comentarios', 'Comentarios de prueba');
  }

  it('al enviar, manda también el instrumento, la formalización, el reembolsable, el acompañamiento de la CDRI y los comentarios', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    completarDatosAdicionales(el);

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });

    expect(peticion.request.body).toMatchObject({
      tipoInstrumento: 'Convenio',
      formalizacionLegal: 'CON FORMALIZACION',
      reembolsable: 'Si',
      acompanamientoCdri: true,
      comentarios: 'Comentarios de prueba',
    });
  });

  it('después de registrar, el formulario vuelve a los valores por defecto', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    completarDatosAdicionales(el);

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(campo(el, 'nombre').value).toBe('');
    expect(campo(el, 'comentarios').value).toBe('');
    expect(campo(el, 'tipoInstrumento').value).toBe('Sin tipo de instrumento');
    expect(campo(el, 'formalizacionLegal').value).toBe('NO ES NECESARIA');
    expect(campo(el, 'reembolsable').value).toBe('N/A');
    expect(campo(el, 'acompanamientoCdri').checked).toBe(false);
  });

  // ── #4c: aporte del aliado y contrapartida, con su moneda y el valor total (el equivalente lo calcula el servidor) ──

  const existe = (el: HTMLElement, nombre: string) => el.querySelector(`[name=${nombre}]`) !== null;
  const notas = (el: HTMLElement) => Array.from(el.querySelectorAll('.nota')).map((n) => n.textContent!.trim());

  it('el formulario muestra los bloques del aporte del aliado y de la contrapartida, con las monedas como opciones', async () => {
    const el: HTMLElement = (await abrir()).nativeElement;

    const subtitulos = Array.from(el.querySelectorAll('h3')).map((h) => h.textContent!.trim());
    expect(subtitulos).toContain('Aporte del aliado');
    expect(subtitulos).toContain('Contrapartida de la entidad');
    const monedas = ['Seleccione…', 'USD DOLAR AMERICANO', 'EURO', 'PESO COLOMBIANO'];
    expect(opcionesDe(el, 'monedaAporteAliado')).toEqual(monedas);
    expect(opcionesDe(el, 'monedaContrapartida')).toEqual(monedas);
    expect(existe(el, 'valorAporteAliado')).toBe(true);
    expect(existe(el, 'valorContrapartida')).toBe(true);
  });

  it('al elegir una moneda distinta del peso avisa que el equivalente se calcula con la TRM de hoy, y no lo pide', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    expect(notas(el)).toEqual([]);

    escribir(el, 'monedaAporteAliado', 'USD DOLAR AMERICANO');
    await fixture.whenStable();
    expect(notas(el)).toEqual(['El equivalente en pesos se calcula con la TRM de hoy.']);
    expect(existe(el, 'valorAporteAliadoCop')).toBe(false);

    escribir(el, 'monedaAporteAliado', 'PESO COLOMBIANO');
    await fixture.whenStable();
    expect(notas(el)).toEqual([]);

    escribir(el, 'monedaContrapartida', 'EURO');
    await fixture.whenStable();
    expect(notas(el)).toHaveLength(1);
    expect(existe(el, 'valorContrapartidaCop')).toBe(false);
  });

  async function completarAportes(fixture: Awaited<ReturnType<typeof abrir>>) {
    const el: HTMLElement = fixture.nativeElement;
    escribir(el, 'valorAporteAliado', '25000');
    escribir(el, 'monedaAporteAliado', 'USD DOLAR AMERICANO');
    escribir(el, 'valorContrapartida', '50000000');
    escribir(el, 'monedaContrapartida', 'PESO COLOMBIANO');
    await fixture.whenStable();
  }

  it('al enviar con aportes, manda el valor y la moneda de cada uno, sin equivalente en pesos', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    await completarAportes(fixture);

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });

    expect(peticion.request.body).toMatchObject({
      valorAporteAliado: 25000,
      monedaAporteAliado: 'USD DOLAR AMERICANO',
      valorContrapartida: 50000000,
      monedaContrapartida: 'PESO COLOMBIANO',
    });
    expect(peticion.request.body).not.toHaveProperty('valorAporteAliadoCop');
    expect(peticion.request.body).not.toHaveProperty('valorContrapartidaCop');
  });

  it('con un aporte incompleto, muestra mensajes en español y no envía nada', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);

    escribir(el, 'valorAporteAliado', '1000');
    enviar(el);
    await fixture.whenStable();
    expect(textoDeLosErrores(el)).toContain('El aporte del aliado necesita su valor y su moneda');

    escribir(el, 'valorAporteAliado', '0');
    escribir(el, 'monedaAporteAliado', 'EURO');
    enviar(el);
    await fixture.whenStable();
    expect(textoDeLosErrores(el)).toContain('El valor del aporte del aliado debe ser mayor que cero');

    escribir(el, 'valorAporteAliado', '1000');
    escribir(el, 'monedaContrapartida', 'PESO COLOMBIANO');
    enviar(el);
    await fixture.whenStable();
    expect(textoDeLosErrores(el)).toContain('La contrapartida necesita su valor y su moneda');

    escribir(el, 'valorContrapartida', '-1');
    enviar(el);
    await fixture.whenStable();
    expect(textoDeLosErrores(el)).toContain('El valor de la contrapartida debe ser mayor que cero');
    http.expectNone('/api/interno/interacciones');
  });

  it('después de registrar, los aportes quedan vacíos', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    await completarAportes(fixture);

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(campo(el, 'valorAporteAliado').value).toBe('');
    expect(campo(el, 'monedaAporteAliado').value).toBe('');
    expect(campo(el, 'valorContrapartida').value).toBe('');
    expect(campo(el, 'monedaContrapartida').value).toBe('');
    expect(notas(el)).toEqual([]);
  });

  it('si el servidor no puede consultar la TRM (503), muestra su mensaje y no registra', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    await completarAportes(fixture);

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush(
        { errores: ['No se pudo consultar la TRM de hoy. Intente de nuevo más tarde'] },
        { status: 503, statusText: 'Service Unavailable' },
      );
    await fixture.whenStable();

    expect(textoDeLosErrores(el)).toContain('No se pudo consultar la TRM de hoy');
    expect(el.textContent).not.toContain('Interacción registrada');
  });

  // ── #4d: alineación con el plan de desarrollo ────────────────────────────────────────────────────────────────

  const OBJETIVO_3 = '3. Bogotá confía en su potencial';
  const OBJETIVO_1 = '1. Bogotá avanza en su seguridad';

  it('el formulario muestra los cinco desplegables del plan con los valores por defecto ya elegidos', async () => {
    const el: HTMLElement = (await abrir()).nativeElement;

    expect(opcionesDe(el, 'objetivoPdd')).toEqual([OBJETIVO_1, OBJETIVO_3]);
    expect(opcionesDe(el, 'estrategiaPd')).toEqual([
      'Estrategia de Internacionalización',
      'La educación como derecho y pilar de desarrollo para el presente y el futuro',
    ]);
    expect(opcionesDe(el, 'politicaPublica')).toEqual(['No aplica', 'Turismo']);
    expect(opcionesDe(el, 'programa')).toEqual([
      '3.22. Bogotá, una ciudad de puertas abiertas al mundo',
      '1.06. Movilidad segura e inclusiva',
    ]);
    expect(opcionesDe(el, 'ods')).toEqual([
      '17. Alianzas para lograr los objetivos',
      '9. Industria, innovación e infraestructura',
    ]);
    expect(campo(el, 'objetivoPdd').value).toBe(OBJETIVO_3);
    expect(campo(el, 'estrategiaPd').value).toBe('Estrategia de Internacionalización');
    expect(campo(el, 'politicaPublica').value).toBe('No aplica');
    expect(campo(el, 'programa').value).toBe('3.22. Bogotá, una ciudad de puertas abiertas al mundo');
    expect(campo(el, 'ods').value).toBe('17. Alianzas para lograr los objetivos');
  });

  it('al cambiar el objetivo, la lista de estrategias muestra solo las de ese objetivo y deja elegida la primera', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;

    escribir(el, 'objetivoPdd', OBJETIVO_1);
    await fixture.whenStable();

    expect(opcionesDe(el, 'estrategiaPd')).toEqual([
      'Seguridad y justicia fortalecidas',
      'Espacio público óptimo y movilidad segura',
    ]);
    expect(campo(el, 'estrategiaPd').value).toBe('Seguridad y justicia fortalecidas');
  });

  it('al enviar, manda también el objetivo, la estrategia, la política, el programa y el ODS', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    escribir(el, 'objetivoPdd', OBJETIVO_1);
    await fixture.whenStable();
    escribir(el, 'estrategiaPd', 'Espacio público óptimo y movilidad segura');
    escribir(el, 'politicaPublica', 'Turismo');
    escribir(el, 'programa', '1.06. Movilidad segura e inclusiva');
    escribir(el, 'ods', '9. Industria, innovación e infraestructura');

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });

    expect(peticion.request.body).toMatchObject({
      objetivoPdd: OBJETIVO_1,
      estrategiaPd: 'Espacio público óptimo y movilidad segura',
      politicaPublica: 'Turismo',
      programa: '1.06. Movilidad segura e inclusiva',
      ods: '9. Industria, innovación e infraestructura',
    });
  });

  it('después de registrar, el plan vuelve a los valores por defecto', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    escribir(el, 'objetivoPdd', OBJETIVO_1);
    await fixture.whenStable();
    escribir(el, 'estrategiaPd', 'Espacio público óptimo y movilidad segura');
    escribir(el, 'politicaPublica', 'Turismo');

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(campo(el, 'objetivoPdd').value).toBe(OBJETIVO_3);
    expect(campo(el, 'estrategiaPd').value).toBe('Estrategia de Internacionalización');
    expect(campo(el, 'politicaPublica').value).toBe('No aplica');
    expect(campo(el, 'programa').value).toBe('3.22. Bogotá, una ciudad de puertas abiertas al mundo');
    expect(campo(el, 'ods').value).toBe('17. Alianzas para lograr los objetivos');
  });

  // ── #4e: hasta tres aliados y tres entidades ─────────────────────────────────────────────────────────────────

  const opcionesVarias = {
    ...opciones,
    aliados: [
      { id: 7, nombre: 'Air Canade' },
      { id: 8, nombre: 'Corporación ACDI VOCA' },
      { id: 9, nombre: 'BID Fondo Interamericano de Progreso' },
    ],
    entidades: [
      { id: 3, nombre: 'Instituto Distrital de Turismo' },
      { id: 4, nombre: 'Secretaría Distrital de Ambiente' },
      { id: 5, nombre: 'Secretaría Distrital de Salud' },
    ],
  };

  it('el formulario muestra tres desplegables de aliados y tres de entidades, con "Ninguno" en los opcionales', async () => {
    const el: HTMLElement = (await abrir(opcionesVarias)).nativeElement;
    const aliados = ['Air Canade', 'Corporación ACDI VOCA', 'BID Fondo Interamericano de Progreso'];
    const entidades = ['Instituto Distrital de Turismo', 'Secretaría Distrital de Ambiente', 'Secretaría Distrital de Salud'];

    expect(opcionesDe(el, 'aliadoId')).toEqual(['Seleccione…', ...aliados]);
    expect(opcionesDe(el, 'aliadoDosId')).toEqual(['Ninguno', ...aliados]);
    expect(opcionesDe(el, 'aliadoTresId')).toEqual(['Ninguno', ...aliados]);
    expect(opcionesDe(el, 'entidadId')).toEqual(['Seleccione…', ...entidades]);
    expect(opcionesDe(el, 'entidadDosId')).toEqual(['Ninguno', ...entidades]);
    expect(opcionesDe(el, 'entidadTresId')).toEqual(['Ninguno', ...entidades]);
  });

  it('al enviar con varios aliados y entidades, manda sus identificadores en orden y omite los que no se eligieron', async () => {
    const fixture = await abrir(opcionesVarias);
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el); // aliado principal 7 y entidad principal 3
    escribir(el, 'aliadoDosId', '9');
    escribir(el, 'aliadoTresId', '8');
    escribir(el, 'entidadDosId', '5');

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });

    expect(peticion.request.body).toMatchObject({
      aliadoId: 7,
      aliadoDosId: 9,
      aliadoTresId: 8,
      entidadId: 3,
      entidadDosId: 5,
    });
    expect(peticion.request.body.entidadTresId).toBeUndefined();
  });

  it('con un aliado o una entidad repetidos, o un tercero sin el segundo, muestra mensajes en español y no envía nada', async () => {
    const fixture = await abrir(opcionesVarias);
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    const comprobar = async (mensaje: string) => {
      enviar(el);
      await fixture.whenStable();
      expect(textoDeLosErrores(el)).toContain(mensaje);
    };

    escribir(el, 'aliadoDosId', '7');
    await comprobar('El segundo aliado no puede repetir a otro de la interacción');
    escribir(el, 'aliadoDosId', '');
    escribir(el, 'aliadoTresId', '8');
    await comprobar('Elija el segundo aliado antes del tercero');
    escribir(el, 'aliadoDosId', '8');
    await comprobar('El tercer aliado no puede repetir a otro de la interacción');

    escribir(el, 'aliadoDosId', '');
    escribir(el, 'aliadoTresId', '');
    escribir(el, 'entidadDosId', '3');
    await comprobar('La segunda entidad no puede repetir a otra de la interacción');
    escribir(el, 'entidadDosId', '');
    escribir(el, 'entidadTresId', '4');
    await comprobar('Elija la segunda entidad antes de la tercera');
    escribir(el, 'entidadDosId', '4');
    await comprobar('La tercera entidad no puede repetir a otra de la interacción');
    http.expectNone('/api/interno/interacciones');
  });

  it('después de registrar, los aliados y las entidades opcionales quedan en "Ninguno"', async () => {
    const fixture = await abrir(opcionesVarias);
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    escribir(el, 'aliadoDosId', '9');
    escribir(el, 'aliadoTresId', '8');
    escribir(el, 'entidadDosId', '5');
    escribir(el, 'entidadTresId', '4');

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    for (const nombre of ['aliadoId', 'entidadId', 'aliadoDosId', 'aliadoTresId', 'entidadDosId', 'entidadTresId']) {
      expect(campo(el, nombre).value).toBe('');
    }
  });

  // ── #4f: aporte no monetario del aliado y de la entidad ──────────────────────────────────────────────────────

  it('el formulario muestra los dos campos de aporte no monetario', async () => {
    const el: HTMLElement = (await abrir()).nativeElement;

    const subtitulos = Array.from(el.querySelectorAll('h3')).map((h) => h.textContent!.trim());
    expect(subtitulos).toContain('Aportes no monetarios');
    expect(campo(el, 'aporteNoMonetarioAliado').tagName).toBe('TEXTAREA');
    expect(campo(el, 'aporteNoMonetarioEntidad').tagName).toBe('TEXTAREA');
  });

  it('al enviar, manda los textos de aporte no monetario y omite los que están en blanco', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    escribir(el, 'aporteNoMonetarioAliado', '  Asistencia técnica de dos expertos  ');
    escribir(el, 'aporteNoMonetarioEntidad', '   ');

    enviar(el);
    const peticion = http.expectOne({ method: 'POST', url: '/api/interno/interacciones' });

    expect(peticion.request.body.aporteNoMonetarioAliado).toBe('Asistencia técnica de dos expertos');
    expect(peticion.request.body.aporteNoMonetarioEntidad).toBeUndefined();
  });

  it('después de registrar, los campos de aporte no monetario quedan vacíos', async () => {
    const fixture = await abrir();
    const el: HTMLElement = fixture.nativeElement;
    completarFormulario(el);
    escribir(el, 'aporteNoMonetarioAliado', 'Asistencia técnica de dos expertos');
    escribir(el, 'aporteNoMonetarioEntidad', 'Espacio y logística para el evento');

    enviar(el);
    http
      .expectOne({ method: 'POST', url: '/api/interno/interacciones' })
      .flush({ codigo: '2026-0016' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(campo(el, 'aporteNoMonetarioAliado').value).toBe('');
    expect(campo(el, 'aporteNoMonetarioEntidad').value).toBe('');
  });
});
