import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CirculoDelMapa, DibujanteDeMapa } from './dibujante-de-mapa';
import { Mapa } from './mapa';

/** El entorno de pruebas no dibuja mapas: este dibujante falso solo anota los círculos que se le piden. */
class DibujanteFalso {
  llamadas: CirculoDelMapa[][] = [];
  dibujar(_contenedor: HTMLElement, circulos: CirculoDelMapa[]): void {
    this.llamadas.push(circulos);
  }
  get ultimo(): CirculoDelMapa[] {
    return this.llamadas[this.llamadas.length - 1];
  }
}

describe('Mapa', () => {
  let http: HttpTestingController;
  let dibujante: DibujanteFalso;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Mapa],
      providers: [provideHttpClient(), provideHttpClientTesting(), { provide: DibujanteDeMapa, useClass: DibujanteFalso }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    dibujante = TestBed.inject(DibujanteDeMapa) as unknown as DibujanteFalso;
  });

  const datos = {
    paises: [
      { pais: 'ESPAÑA', interacciones: 8, aliados: 5, latitud: 40, longitud: -4 },
      { pais: 'ESTADOS UNIDOS', interacciones: 8, aliados: 8, latitud: 38, longitud: -97 },
      { pais: 'SUECIA', interacciones: 1, aliados: 1, latitud: 62, longitud: 15 },
    ],
    interaccionesSinUbicar: 6,
  };

  async function abrir(respuesta = datos) {
    const fixture = TestBed.createComponent(Mapa);
    http.expectOne('/api/mapa').flush(respuesta);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('el mapa recibe un círculo por país, más grande cuanto más interacciones tiene', async () => {
    await abrir();

    const circulos = dibujante.ultimo;
    expect(circulos).toHaveLength(3);
    expect(circulos.map((c) => [c.latitud, c.longitud])).toEqual([
      [40, -4],
      [38, -97],
      [62, 15],
    ]);
    const [espana, estadosUnidos, suecia] = circulos;
    expect(espana.radio).toBeGreaterThan(suecia.radio);
    expect(espana.radio).toBe(estadosUnidos.radio); // empatan en interacciones
  });

  it('cada círculo trae el texto con el nombre del país, sus interacciones y sus aliados', async () => {
    await abrir();

    expect(dibujante.ultimo.map((c) => c.texto)).toEqual([
      'ESPAÑA: 8 interacciones, 5 aliados',
      'ESTADOS UNIDOS: 8 interacciones, 8 aliados',
      'SUECIA: 1 interacción, 1 aliado',
    ]);
  });

  it('debajo del mapa hay una tabla con los países y sus cifras, de más a menos interacciones', async () => {
    const el = await abrir();

    const encabezados = Array.from(el.querySelectorAll('.tabla-paises th')).map((th) => th.textContent!.trim());
    expect(encabezados).toEqual(['País', 'Interacciones', 'Aliados']);
    const filas = Array.from(el.querySelectorAll('.tabla-paises tbody tr')).map((tr) =>
      Array.from(tr.querySelectorAll('td')).map((td) => td.textContent!.trim()),
    );
    expect(filas).toEqual([
      ['ESPAÑA', '8', '5'],
      ['ESTADOS UNIDOS', '8', '8'],
      ['SUECIA', '1', '1'],
    ]);
  });

  it('muestra la nota con las interacciones que no aparecen en el mapa, y no la muestra si son cero', async () => {
    const conVarias = await abrir();
    expect(conVarias.querySelector('.nota-mapa')!.textContent).toContain(
      '6 interacciones con organismos sin país no aparecen en el mapa',
    );

    const conUna = await abrir({ ...datos, interaccionesSinUbicar: 1 });
    expect(conUna.querySelector('.nota-mapa')!.textContent).toContain(
      '1 interacción con organismos sin país no aparece en el mapa',
    );

    const sinNinguna = await abrir({ ...datos, interaccionesSinUbicar: 0 });
    expect(sinNinguna.querySelector('.nota-mapa')).toBeNull();
  });
});
