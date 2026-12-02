import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { ResumenDiario } from './resumen-diario';

describe('ResumenDiario', () => {
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResumenDiario],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  const noticia = {
    tipo: 'NOTICIA',
    titulo: 'Ciudad de Ejemplo reduce inundaciones',
    fecha: '2026-11-15',
    fuenteNombre: 'Diario de Ejemplo',
    fuenteUrl: 'https://example.org/noticia',
    relevancia: 'Su solución de drenaje podría servir en Bogotá.',
    contacto: null,
    plazo: null,
  };
  const convocatoriaCompleta = {
    tipo: 'CONVOCATORIA',
    titulo: 'Convocatoria de movilidad activa',
    fecha: '2026-11-28',
    fuenteNombre: 'Red de Ejemplo',
    fuenteUrl: 'https://example.org/convocatoria',
    relevancia: 'Admite gobiernos locales de Colombia.',
    contacto: 'Secretariado de la Red',
    plazo: '2027-01-31',
  };
  const convocatoriaPendiente = {
    ...convocatoriaCompleta,
    titulo: 'Becas de gestión urbana',
    contacto: null,
    plazo: null,
  };
  const reconocimiento = { ...noticia, tipo: 'RECONOCIMIENTO', titulo: 'Premio a las bicicletas compartidas' };

  async function abrir(respuesta: object) {
    const fixture = TestBed.createComponent(ResumenDiario);
    http.expectOne('/api/interno/resumen-diario').flush(respuesta);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const edicion = (novedades: unknown[], ejemplo = false) => ({ edicion: { fecha: '2026-12-01', ejemplo, novedades } });

  it('muestra el progreso y conserva la edición mientras se consulta otra', async () => {
    const fixture = TestBed.createComponent(ResumenDiario);
    const original = { ...edicion([noticia], true), puedeRegenerar: true };
    http.expectOne('/api/interno/resumen-diario').flush(original);
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    const opciones = el.querySelector('details')!;
    expect(opciones.open).toBe(false);
    opciones.open = true;
    vi.useFakeTimers();
    try {
      opciones.querySelector('button')!.click();
      http.expectOne({ url: '/api/interno/resumen-diario/regenerar', method: 'POST' }).flush(null);
      await vi.advanceTimersByTimeAsync(0);
      http.expectOne('/api/interno/resumen-diario').flush({ ...original, etapa: 'REDACCION' });
      fixture.detectChanges();
      expect(el.querySelector('.progreso-boletin')?.textContent).toContain('La IA relaciona');
      expect(el.querySelector('.novedad-titulo')?.textContent).toContain(noticia.titulo);
      expect(opciones.querySelector('button')?.disabled).toBe(true);
      await vi.advanceTimersByTimeAsync(1200);
      http.expectOne('/api/interno/resumen-diario').flush({
        ...edicion([reconocimiento]), puedeRegenerar: true, etapa: 'LISTA',
      });
      fixture.detectChanges();
      expect(el.querySelector('.novedad-titulo')?.textContent).toContain(reconocimiento.titulo);
      expect(opciones.querySelector('button')?.disabled).toBe(false);
      http.verify();
    } finally {
      vi.useRealTimers();
    }
  });

  it('muestra la fecha de la edición y cada novedad con titular, fecha, fuente enlazada, tipo y por qué importa', async () => {
    const el = await abrir(edicion([noticia, reconocimiento]));

    expect(el.querySelector('.edicion-fecha')!.textContent).toContain('01/12/2026');
    const novedades = Array.from(el.querySelectorAll('.novedad'));
    expect(novedades).toHaveLength(2);

    const primera = novedades[0];
    expect(primera.querySelector('.novedad-titulo')!.textContent!.trim()).toBe('Ciudad de Ejemplo reduce inundaciones');
    expect(primera.querySelector('.novedad-tipo')!.textContent!.trim()).toBe('Noticia');
    expect(primera.querySelector('time')!.textContent!.trim()).toBe('15/11/2026');
    const fuente = primera.querySelector<HTMLAnchorElement>('a.novedad-fuente')!;
    expect(fuente.textContent!.trim()).toBe('Diario de Ejemplo');
    expect(fuente.getAttribute('href')).toBe('https://example.org/noticia');
    expect(fuente.getAttribute('target')).toBe('_blank');
    expect(fuente.getAttribute('rel')).toContain('noopener');
    expect(primera.querySelector('.novedad-relevancia')!.textContent).toContain('Su solución de drenaje podría servir en Bogotá.');

    expect(novedades[1].querySelector('.novedad-tipo')!.textContent!.trim()).toBe('Reconocimiento');
  });

  it('una convocatoria muestra su contacto y su plazo, o "pendiente" cuando la fuente no los confirma', async () => {
    const el = await abrir(edicion([convocatoriaCompleta, convocatoriaPendiente, noticia]));

    const [completa, pendiente, sinOportunidad] = Array.from(el.querySelectorAll('.novedad'));
    expect(completa.querySelector('.novedad-tipo')!.textContent!.trim()).toBe('Convocatoria');
    expect(completa.querySelector('.novedad-contacto')!.textContent).toContain('Contacto: Secretariado de la Red');
    expect(completa.querySelector('.novedad-plazo')!.textContent).toContain('Plazo: 31/01/2027');
    expect(pendiente.querySelector('.novedad-contacto')!.textContent).toContain('Contacto: pendiente');
    expect(pendiente.querySelector('.novedad-plazo')!.textContent).toContain('Plazo: pendiente');
    // Una noticia no es una oportunidad de cooperación: no lleva contacto ni plazo.
    expect(sinOportunidad.querySelector('.novedad-contacto')).toBeNull();
    expect(sinOportunidad.querySelector('.novedad-plazo')).toBeNull();
  });

  it('una edición de ejemplo se rotula como ejemplo', async () => {
    const deEjemplo = await abrir(edicion([noticia], true));
    expect(deEjemplo.querySelector('.rotulo-ejemplo')!.textContent).toContain('Edición de demostración');

    const real = await abrir(edicion([noticia], false));
    expect(real.querySelector('.rotulo-ejemplo')).toBeNull();
  });

  it('sin novedades muestra el aviso "La edición de hoy no tiene novedades"', async () => {
    const el = await abrir(edicion([]));

    expect(el.querySelector('.aviso-resumen')!.textContent).toContain('La edición de hoy no tiene novedades');
    expect(el.querySelector('.novedad')).toBeNull();
  });

  it('sin ninguna edición muestra el aviso "Todavía no hay una edición del resumen"', async () => {
    const el = await abrir({ edicion: null });

    expect(el.querySelector('.aviso-resumen')!.textContent).toContain('Todavía no hay una edición del resumen');
    expect(el.querySelector('.novedad')).toBeNull();
  });

  it('muestra el aviso "La actualización de hoy quedó pendiente" con la fecha de la última edición', async () => {
    const el = await abrir({ ...edicion([noticia]), actualizacionPendiente: true });

    const aviso = el.querySelector('.aviso-pendiente')!;
    expect(aviso.textContent).toContain('La actualización de hoy quedó pendiente');
    expect(aviso.textContent).toContain('01/12/2026');
    expect(el.querySelector('.novedad')).not.toBeNull(); // sigue mostrando la última edición
  });

  it('no muestra el aviso cuando la actualización no está pendiente', async () => {
    const el = await abrir({ ...edicion([noticia]), actualizacionPendiente: false });

    expect(el.querySelector('.aviso-pendiente')).toBeNull();
  });

  it('una novedad vinculada muestra "Responde a: …" y una sin vínculo no muestra esa línea', async () => {
    const vinculada = { ...noticia, titulo: 'Ciclorrutas premiadas', respondeA: 'Ampliar la red de ciclorrutas' };
    const el = await abrir(edicion([vinculada, { ...noticia, respondeA: null }, noticia]));

    const [conVinculo, conNulo, sinCampo] = Array.from(el.querySelectorAll('.novedad'));
    expect(conVinculo.querySelector('.novedad-responde')!.textContent).toContain('Responde a: Ampliar la red de ciclorrutas');
    expect(conNulo.querySelector('.novedad-responde')).toBeNull();
    expect(sinCampo.querySelector('.novedad-responde')).toBeNull();
  });
});
