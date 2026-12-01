import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ListaInteracciones } from './lista-interacciones';

describe('ListaInteracciones', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ListaInteracciones],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  it('muestra los encabezados de todos los campos en español', async () => {
    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([]);
    await fixture.whenStable();

    const encabezados = Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('th')).map((th) =>
      th.textContent!.trim(),
    );
    expect(encabezados).toEqual([
      'Código',
      'Fecha de registro',
      'Responsable',
      'Acompañamiento CDRI',
      'Aliados',
      'Entidades',
      'Tipo de acción',
      'Tipo de colaboración',
      'Nombre',
      'Descripción',
      'Convocatoria',
      'Reembolsable',
      'Tipo de instrumento',
      'Aporte del aliado',
      'Contrapartida de la entidad',
      'Aporte no monetario del aliado',
      'Aporte no monetario de la entidad',
      'Valor total (COP)',
      'Estado',
      'Formalización legal',
      'Fecha de inicio',
      'Fecha de finalización',
      'Objetivo del plan',
      'Estrategia del plan',
      'Política pública',
      'Programa',
      'ODS',
      'Comentarios',
    ]);
  });

  it('muestra una fila por cada interacción recibida, con todos sus aliados y entidades', async () => {
    const conVariosAliados = {
      codigo: '2025-0012',
      aliados: [
        { nombre: 'Corporación ACDI VOCA', nacionalidad: 'ESTADOS UNIDOS', naturaleza: 'ESAL ONG FUNDACION' },
        { nombre: 'JICA Oficina de Colaboración Global del Japón', nacionalidad: 'JAPON', naturaleza: 'GOBIERNO NACIONAL' },
        { nombre: 'BID Fondo Interamericano de Progreso', nacionalidad: 'ORGANISMO NO ESTATAL', naturaleza: 'RED ORGANISMOS MULTILATERALES' },
      ],
      entidades: [
        { nombre: 'Instituto Distrital de Recreación y Deporte', sector: 'Cultura, Recreación y Deporte' },
        { nombre: 'Secretaría General Alcaldía Mayor de Bogotá', sector: 'Gestión Pública' },
      ],
    };
    const sencilla = {
      codigo: '2026-0011',
      aliados: [{ nombre: 'Air Canade', nacionalidad: 'CANADA', naturaleza: 'EMPRESA' }],
      entidades: [{ nombre: 'Instituto Distrital de Turismo', sector: 'Desarrollo Económico Industria y Turismo' }],
    };

    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([conVariosAliados, sencilla]);
    await fixture.whenStable();

    const filas = fixture.nativeElement.querySelectorAll('tr[mat-row]');
    expect(filas.length).toBe(2);
    const aliados = filas[0].querySelector('.mat-column-aliados').textContent;
    for (const esperado of ['Corporación ACDI VOCA', 'ESTADOS UNIDOS', 'JICA Oficina de Colaboración Global del Japón', 'JAPON', 'BID Fondo Interamericano de Progreso', 'ORGANISMO NO ESTATAL']) {
      expect(aliados).toContain(esperado);
    }
    const entidades = filas[0].querySelector('.mat-column-entidades').textContent;
    for (const esperado of ['Instituto Distrital de Recreación y Deporte', 'Cultura, Recreación y Deporte', 'Secretaría General Alcaldía Mayor de Bogotá', 'Gestión Pública']) {
      expect(entidades).toContain(esperado);
    }
    expect(filas[1].querySelector('.mat-column-codigo').textContent).toContain('2026-0011');
  });

  it('muestra los aportes con su moneda y los sí/no en español', async () => {
    const conAportes = {
      codigo: '2026-0100',
      aliados: [],
      entidades: [],
      acompanamientoCdri: true,
      esAplicacion: false,
      valorAporteAliado: 25000,
      monedaAporteAliado: 'USD DOLAR AMERICANO',
      valorAporteAliadoCop: 100000000,
      valorContrapartida: 50000000,
      monedaContrapartida: 'PESO COLOMBIANO',
      valorContrapartidaCop: 50000000,
      valorTotal: 150000000,
    };
    const sinAportes = { codigo: '2026-0101', aliados: [], entidades: [], valorAporteAliado: null, valorTotal: 0 };

    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([conAportes, sinAportes]);
    await fixture.whenStable();

    const filas = fixture.nativeElement.querySelectorAll('tr[mat-row]');
    const celda = (fila: number, columna: string) =>
      filas[fila].querySelector(`.mat-column-${columna}`).textContent.trim();
    expect(celda(0, 'acompanamientoCdri')).toBe('Sí');
    expect(celda(0, 'esAplicacion')).toBe('No');
    expect(celda(0, 'aporteAliado')).toBe('25.000 USD DOLAR AMERICANO (≈ 100.000.000 COP)');
    expect(celda(0, 'contrapartida')).toBe('50.000.000 PESO COLOMBIANO');
    expect(celda(0, 'valorTotal')).toBe('150.000.000');
    expect(celda(1, 'aporteAliado')).toBe('');
  });

  it('al elegir filtros, muestra solo las interacciones que devuelve el servidor para esos filtros', async () => {
    const interaccion = (codigo: string, estado: string, fechaInicio: string, entidad: string, pais: string) => ({
      codigo,
      estado,
      fechaInicio,
      aliados: [{ nombre: 'Aliado', nacionalidad: pais, naturaleza: 'EMPRESA' }],
      entidades: [{ nombre: entidad, sector: 'Movilidad' }],
    });
    const vigenteJapon = interaccion('2025-0012', 'VIGENTE', '2025-07-19', 'Secretaría Distrital de Movilidad', 'JAPON');
    const terminadoCanada = interaccion('2024-0009', 'TERMINADO', '2024-11-11', 'Instituto Distrital de Turismo', 'CANADA');

    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([vigenteJapon, terminadoCanada]);
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    const opciones = (nombre: string) =>
      Array.from(el.querySelectorAll<HTMLOptionElement>(`select[name=${nombre}] option`)).map((o) => o.textContent!.trim());
    expect(opciones('estado')).toEqual(['Todos', 'TERMINADO', 'VIGENTE']);
    expect(opciones('anio')).toEqual(['Todos', '2025', '2024']);
    expect(opciones('entidad')).toEqual(['Todas', 'Instituto Distrital de Turismo', 'Secretaría Distrital de Movilidad']);
    expect(opciones('pais')).toEqual(['Todos', 'CANADA', 'JAPON']);

    const elegir = (nombre: string, valor: string) => {
      const select = el.querySelector<HTMLSelectElement>(`select[name=${nombre}]`)!;
      select.value = valor;
      select.dispatchEvent(new Event('change'));
    };
    const codigosEnPantalla = () =>
      Array.from(el.querySelectorAll('tr[mat-row] .mat-column-codigo')).map((c) => c.textContent!.trim());

    elegir('estado', 'VIGENTE');
    http
      .expectOne((r) => r.url === '/api/interacciones' && r.params.toString() === 'estado=VIGENTE')
      .flush([vigenteJapon]);
    await fixture.whenStable();
    expect(codigosEnPantalla()).toEqual(['2025-0012']);

    elegir('pais', 'JAPON');
    http
      .expectOne((r) => r.params.get('estado') === 'VIGENTE' && r.params.get('pais') === 'JAPON' && r.params.keys().length === 2)
      .flush([]);
    await fixture.whenStable();
    expect(codigosEnPantalla()).toEqual([]);
  });

  // Ayudantes de las pruebas de búsqueda por texto.
  const interaccionDe = (codigo: string, estado = 'VIGENTE', pais = 'CANADA') => ({
    codigo,
    estado,
    fechaInicio: '2025-07-19',
    aliados: [{ nombre: 'Aliado', nacionalidad: pais, naturaleza: 'EMPRESA' }],
    entidades: [{ nombre: 'Entidad', sector: 'Movilidad' }],
  });
  const escribirYBuscar = (el: HTMLElement, texto: string) => {
    el.querySelector<HTMLInputElement>('input[name=texto]')!.value = texto;
    el.querySelector('form')!.dispatchEvent(new Event('submit'));
  };
  const elegirFiltro = (el: HTMLElement, nombre: string, valor: string) => {
    const select = el.querySelector<HTMLSelectElement>(`select[name=${nombre}]`)!;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  };
  const codigosVisibles = (el: HTMLElement) =>
    Array.from(el.querySelectorAll('tr[mat-row] .mat-column-codigo')).map((c) => c.textContent!.trim());

  it('al escribir un texto y buscar, pide al servidor las interacciones con ese texto y muestra solo las que devuelve', async () => {
    const kosovo = interaccionDe('2026-0002');
    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([kosovo, interaccionDe('2025-0001')]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    escribirYBuscar(el, 'KOSOVO');
    http.expectOne((r) => r.url === '/api/interacciones' && r.params.toString() === 'texto=KOSOVO').flush([kosovo]);
    await fixture.whenStable();

    expect(codigosVisibles(el)).toEqual(['2026-0002']);
  });

  it('combina el texto con los filtros elegidos en la misma consulta', async () => {
    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([interaccionDe('2026-0002'), interaccionDe('2025-0001')]);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;

    elegirFiltro(el, 'estado', 'VIGENTE');
    http.expectOne((r) => r.params.toString() === 'estado=VIGENTE').flush([interaccionDe('2026-0002')]);
    await fixture.whenStable();

    escribirYBuscar(el, 'kosovo');
    http
      .expectOne((r) => r.params.get('estado') === 'VIGENTE' && r.params.get('texto') === 'kosovo' && r.params.keys().length === 2)
      .flush([interaccionDe('2026-0002')]);
    await fixture.whenStable();

    elegirFiltro(el, 'pais', 'CANADA');
    http
      .expectOne(
        (r) =>
          r.params.get('estado') === 'VIGENTE' &&
          r.params.get('texto') === 'kosovo' &&
          r.params.get('pais') === 'CANADA' &&
          r.params.keys().length === 3,
      )
      .flush([interaccionDe('2026-0002')]);
    await fixture.whenStable();
    expect(codigosVisibles(el)).toEqual(['2026-0002']);
  });

  it('muestra "No se encontraron interacciones" cuando la búsqueda no devuelve resultados, y no lo muestra mientras carga ni cuando hay resultados', async () => {
    const fixture = TestBed.createComponent(ListaInteracciones);
    const el: HTMLElement = fixture.nativeElement;
    const mensaje = () => el.querySelector('.sin-resultados');

    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // todavía carga

    http.expectOne('/api/interacciones').flush([interaccionDe('2026-0002')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados

    escribirYBuscar(el, 'sin-coincidencias');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando
    http.expectOne((r) => r.params.get('texto') === 'sin-coincidencias').flush([]);
    await fixture.whenStable();
    expect(mensaje()!.textContent).toContain('No se encontraron interacciones');

    escribirYBuscar(el, 'otro-texto');
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // buscando otra vez
    http.expectOne((r) => r.params.get('texto') === 'otro-texto').flush([interaccionDe('2026-0002')]);
    await fixture.whenStable();
    expect(mensaje()).toBeNull(); // hay resultados otra vez
  });

  it('muestra el aporte no monetario del aliado y de la entidad en cada fila', async () => {
    const conAportes = {
      codigo: '2026-0100',
      aliados: [],
      entidades: [],
      aporteNoMonetarioAliado: 'Asistencia técnica de dos expertos',
      aporteNoMonetarioEntidad: 'Espacio y logística para el evento',
    };
    const sinAportes = { codigo: '2026-0101', aliados: [], entidades: [], aporteNoMonetarioAliado: null };

    const fixture = TestBed.createComponent(ListaInteracciones);
    http.expectOne('/api/interacciones').flush([conAportes, sinAportes]);
    await fixture.whenStable();

    const filas = fixture.nativeElement.querySelectorAll('tr[mat-row]');
    const celda = (fila: number, columna: string) =>
      filas[fila].querySelector(`.mat-column-${columna}`).textContent.trim();
    expect(celda(0, 'aporteNoMonetarioAliado')).toBe('Asistencia técnica de dos expertos');
    expect(celda(0, 'aporteNoMonetarioEntidad')).toBe('Espacio y logística para el evento');
    expect(celda(1, 'aporteNoMonetarioAliado')).toBe('');
    expect(celda(1, 'aporteNoMonetarioEntidad')).toBe('');
  });
});
