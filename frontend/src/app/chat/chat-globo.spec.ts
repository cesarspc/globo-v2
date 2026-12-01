import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ChatGlobo } from './chat-globo';

describe('Pregúntale a GLOBO', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ChatGlobo],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  function abrirChat() {
    const fixture = TestBed.createComponent(ChatGlobo);
    fixture.detectChanges();
    const pagina = fixture.nativeElement as HTMLElement;
    pagina.querySelector<HTMLButtonElement>('.lanzador-chat')!.click();
    fixture.detectChanges();
    return { fixture, pagina, http: TestBed.inject(HttpTestingController) };
  }

  it('envía una sugerencia sin habilitar la web y enlaza los registros encontrados', () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    const peticion = http.expectOne({ method: 'POST', url: '/api/chat' });
    expect(peticion.request.body).toEqual({
      pregunta: '¿Cuántas interacciones están vigentes?', anterior: '', buscarWeb: false,
    });
    peticion.flush({
      texto: 'Hay una interacción vigente (2026-0002).',
      fuentesGlobo: [{ codigo: '2026-0002', titulo: 'Interacción de ejemplo' }],
      fuentesWeb: [], ofrecerWeb: false, incompleta: false,
    });
    fixture.detectChanges();
    expect(pagina.querySelector('.texto-respuesta')?.textContent).toContain('2026-0002');
    expect(pagina.querySelector('.fuentes-chat a')?.getAttribute('href')).toBe('/interacciones?texto=2026-0002');
  });

  it('usa la web cuando el usuario acepta y distingue las fuentes externas', () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    http.expectOne('/api/chat').flush({
      texto: 'No tengo evidencia suficiente en GLOBO.',
      fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: true, incompleta: false,
    });
    fixture.detectChanges();
    pagina.querySelector<HTMLButtonElement>('.accion-chat')!.click();
    const peticion = http.expectOne('/api/chat');
    expect(peticion.request.body.buscarWeb).toBe(true);
    peticion.flush({
      texto: 'Encontré una publicación externa.',
      fuentesGlobo: [], fuentesWeb: [{ titulo: 'Fuente externa', url: 'https://example.org/' }],
      ofrecerWeb: false, incompleta: false,
    });
    fixture.detectChanges();
    expect(pagina.querySelector('.fuentes-chat summary')?.textContent).toBe('Fuentes web externas');
  });

  it('permite reintentar la misma pregunta si falla la conexión', () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    const primera = http.expectOne('/api/chat');
    primera.flush({ mensaje: 'El asistente está ocupado.' }, { status: 429, statusText: 'Too Many Requests' });
    fixture.detectChanges();
    expect(pagina.querySelector('[role=alert]')?.textContent).toContain('El asistente está ocupado.');
    pagina.querySelector<HTMLButtonElement>('.accion-chat')!.click();
    const segunda = http.expectOne('/api/chat');
    expect(segunda.request.body).toEqual(primera.request.body);
    segunda.flush({ texto: 'Listo', fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: false, incompleta: false });
    fixture.detectChanges();
    expect(pagina.querySelectorAll('.pregunta-chat')).toHaveLength(1);
    expect(pagina.querySelector('.texto-respuesta')?.textContent).toBe('Listo');
  });
});
