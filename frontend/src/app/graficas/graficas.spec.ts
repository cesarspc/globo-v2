import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DibujanteDeGraficas, Grafica } from './dibujante-de-graficas';
import { Graficas } from './graficas';

/** El entorno de pruebas no dibuja gráficas: este dibujante falso solo anota qué se le pidió dibujar. */
class DibujanteFalso {
  llamadas: { lienzo: HTMLCanvasElement; grafica: Grafica }[] = [];
  dibujar(lienzo: HTMLCanvasElement, grafica: Grafica): void {
    this.llamadas.push({ lienzo, grafica });
  }
  liberar(): void {}
  de(titulo: string): Grafica {
    return this.llamadas.filter((l) => l.grafica.titulo === titulo).at(-1)!.grafica;
  }
}

describe('Graficas', () => {
  let http: HttpTestingController;
  let dibujante: DibujanteFalso;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Graficas],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DibujanteDeGraficas, useClass: DibujanteFalso },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    dibujante = TestBed.inject(DibujanteDeGraficas) as unknown as DibujanteFalso;
  });

  const datos = {
    porAnio: [
      { anio: 2024, interacciones: 9 },
      { anio: 2025, interacciones: 26 },
      { anio: 2026, interacciones: 15 },
    ],
    porEstado: [
      { estado: 'TERMINADO', interacciones: 24 },
      { estado: 'VIGENTE', interacciones: 16 },
      { estado: 'PROPUESTA APLICACION REU INTRODUCCION', interacciones: 6 },
      { estado: 'NO ACEPTADO', interacciones: 4 },
    ],
    porTipoColaboracion: [
      { tipoColaboracion: 'EVENTO/CAMPAÑA', interacciones: 18 },
      { tipoColaboracion: 'ALIANZAS', interacciones: 5 },
      { tipoColaboracion: 'PREMIO', interacciones: 1 },
    ],
  };

  const T_ANIO = 'Interacciones por año de inicio';
  const T_ESTADO = 'Interacciones por estado';
  const T_COLABORACION = 'Interacciones por tipo de colaboración';

  async function abrir() {
    const fixture = TestBed.createComponent(Graficas);
    http.expectOne('/api/graficas').flush(datos);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('muestra las tres gráficas con su título y le pide al dibujante los datos de cada una', async () => {
    const el = await abrir();

    expect(Array.from(el.querySelectorAll('.titulo-grafica')).map((t) => t.textContent!.trim())).toEqual([
      T_ANIO,
      T_ESTADO,
      T_COLABORACION,
    ]);
    expect(dibujante.llamadas).toHaveLength(3);

    const anio = dibujante.de(T_ANIO);
    expect(anio.tipo).toBe('barras');
    expect(anio.etiquetas).toEqual(['2024', '2025', '2026']);
    expect(anio.valores).toEqual([9, 26, 15]);

    const estado = dibujante.de(T_ESTADO);
    expect(estado.tipo).toBe('rosca');
    expect(estado.etiquetas).toEqual(['TERMINADO', 'VIGENTE', 'PROPUESTA APLICACION REU INTRODUCCION', 'NO ACEPTADO']);
    expect(estado.valores).toEqual([24, 16, 6, 4]);

    const colaboracion = dibujante.de(T_COLABORACION);
    expect(colaboracion.tipo).toBe('barras-horizontales');
    expect(colaboracion.etiquetas).toEqual(['EVENTO/CAMPAÑA', 'ALIANZAS', 'PREMIO']);
    expect(colaboracion.valores).toEqual([18, 5, 1]);
  });

  it('la gráfica de estado usa los colores de las etiquetas de estado de la lista', async () => {
    await abrir();

    // Los mismos colores de texto de las etiquetas: terminado gris, vigente verde, propuesta ámbar, no aceptado rojo.
    expect(dibujante.de(T_ESTADO).colores).toEqual(['#4a5160', '#146c3b', '#8a5a00', '#a4161a']);
    // Las otras dos gráficas usan el naranja de la marca.
    expect(dibujante.de(T_ANIO).colores).toEqual(['#f05a28', '#f05a28', '#f05a28']);
    expect(dibujante.de(T_COLABORACION).colores).toEqual(['#f05a28', '#f05a28', '#f05a28']);
  });

  it('cada gráfica tiene "Ver los datos" con una tabla de sus categorías y cifras', async () => {
    const el = await abrir();

    const resumenes = Array.from(el.querySelectorAll('details summary')).map((s) => s.textContent!.trim());
    expect(resumenes).toEqual(['Ver los datos', 'Ver los datos', 'Ver los datos']);

    const tablas = Array.from(el.querySelectorAll('details table')).map((tabla) => ({
      encabezados: Array.from(tabla.querySelectorAll('th')).map((th) => th.textContent!.trim()),
      filas: Array.from(tabla.querySelectorAll('tbody tr')).map((tr) =>
        Array.from(tr.querySelectorAll('td')).map((td) => td.textContent!.trim()),
      ),
    }));
    expect(tablas[0]).toEqual({
      encabezados: ['Año', 'Interacciones'],
      filas: [['2024', '9'], ['2025', '26'], ['2026', '15']],
    });
    expect(tablas[1].encabezados).toEqual(['Estado', 'Interacciones']);
    expect(tablas[1].filas[0]).toEqual(['TERMINADO', '24']);
    expect(tablas[1].filas).toHaveLength(4);
    expect(tablas[2].encabezados).toEqual(['Tipo de colaboración', 'Interacciones']);
    expect(tablas[2].filas).toEqual([['EVENTO/CAMPAÑA', '18'], ['ALIANZAS', '5'], ['PREMIO', '1']]);
  });
});
