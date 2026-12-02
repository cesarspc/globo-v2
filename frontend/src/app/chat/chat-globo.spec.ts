import { HttpEventType, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Sesion } from '../interno/sesion';
import { ChatGlobo } from './chat-globo';

describe('Pregúntale a GLOBO', () => {
  let clienteHttp: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [ChatGlobo],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    clienteHttp = TestBed.inject(HttpTestingController);
  });

  afterEach(() => clienteHttp.verify());

  function abrirChat() {
    const fixture = TestBed.createComponent(ChatGlobo);
    fixture.detectChanges();
    const pagina = fixture.nativeElement as HTMLElement;
    pagina.querySelector<HTMLButtonElement>('.lanzador-chat')!.click();
    fixture.detectChanges();
    return { fixture, pagina, http: TestBed.inject(HttpTestingController) };
  }

  async function terminar(fixture: ComponentFixture<ChatGlobo>, peticion: TestRequest, evento: object, antes = '') {
    peticion.flush(antes + JSON.stringify(evento) + '\n');
    await new Promise((resolver) => setTimeout(resolver, 375));
    fixture.detectChanges();
  }

  it('envía una sugerencia sin habilitar la web y enlaza los registros encontrados', async () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    const peticion = http.expectOne({ method: 'POST', url: '/api/chat/flujo' });
    expect(peticion.request.body).toEqual({
      pregunta: '¿Cuántas interacciones están vigentes?', anterior: '',
    });
    await terminar(fixture, peticion, { respuesta: {
      texto: 'Hay una interacción vigente (2026-0002).',
      fuentesGlobo: [{ codigo: '2026-0002', titulo: 'Interacción de ejemplo' }],
      fuentesWeb: [], ofrecerWeb: false, incompleta: false,
    } });
    expect(pagina.querySelector('.texto-respuesta')?.textContent).toContain('2026-0002');
    expect(pagina.querySelector('.fuentes-chat a')?.getAttribute('href')).toBe('/interacciones?texto=2026-0002');
  });

  it('muestra la búsqueda automática y distingue las fuentes externas', async () => {
    const { fixture, pagina, http } = abrirChat();
    const campo = pagina.querySelector<HTMLTextAreaElement>('textarea')!;
    campo.value = '¿Cuál es el sitio oficial de este aliado?';
    campo.dispatchEvent(new Event('input'));
    pagina.querySelector('form')!.dispatchEvent(new Event('submit'));
    const peticion = http.expectOne('/api/chat/flujo');
    expect(peticion.request.body).not.toHaveProperty('buscarWeb');
    expect(pagina.querySelector('input[type=checkbox]')).toBeNull();
    const progreso = '{"etapa":"Buscando fuentes en la web…"}\n';
    peticion.event({ type: HttpEventType.DownloadProgress, partialText: progreso, loaded: progreso.length });
    fixture.detectChanges();
    expect(pagina.querySelector('[role=status]')?.textContent).toContain('Buscando fuentes en la web');
    await terminar(fixture, peticion, { respuesta: {
      texto: 'Encontré una publicación externa.',
      fuentesGlobo: [], fuentesWeb: [{ titulo: 'Fuente externa', url: 'https://example.org/' }],
      ofrecerWeb: false, incompleta: false,
    } }, progreso);
    expect(pagina.querySelector('.fuentes-chat summary')?.textContent).toBe('Fuentes web externas');
  });

  it('permite reintentar la misma pregunta si falla la conexión', async () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    const primera = http.expectOne('/api/chat/flujo');
    await terminar(fixture, primera, { error: 'El asistente está ocupado.' });
    expect(pagina.querySelector('[role=alert]')?.textContent).toContain('El asistente está ocupado.');
    pagina.querySelector<HTMLButtonElement>('.accion-chat')!.click();
    const segunda = http.expectOne('/api/chat/flujo');
    expect(segunda.request.body).toEqual(primera.request.body);
    await terminar(fixture, segunda, { respuesta: {
      texto: 'Listo', fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: false, incompleta: false,
    } });
    expect(pagina.querySelectorAll('.pregunta-chat')).toHaveLength(1);
    expect(pagina.querySelector('.texto-respuesta')?.textContent).toBe('Listo');
  });

  it('muestra progreso real y conserva el orden introducción, reporte e interpretación', async () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li:nth-child(3) button')!.click();
    fixture.detectChanges();
    expect(pagina.querySelector('[role=status]')?.textContent).toContain('Revisando tu pregunta');
    const peticion = http.expectOne('/api/chat/flujo');
    const progreso = '{"etapa":"Generando el reporte en GLOBO…"}\n';
    peticion.event({ type: HttpEventType.DownloadProgress, partialText: progreso, loaded: progreso.length });
    fixture.detectChanges();
    expect(pagina.querySelector('[role=status]')?.textContent).toContain('Generando el reporte');
    await terminar(fixture, peticion, { respuesta: {
      introduccion: 'Aquí tienes la comparación.',
      texto: 'El periodo reciente registra más interacciones.',
      fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: false, incompleta: false,
      reporte: { titulo: 'Reporte por Administración', origen: 'generado', fecha: null, medida: 'Interacciones',
        agrupacion: 'Administración', columnas: ['Interacciones'], filas: [{ grupo: '2024-2027', valores: [50] }],
        totalFilas: 1, totalColumnas: 1, enlace: '/reportes?agrupacion=administracion' },
    } }, progreso);
    const parrafos = pagina.querySelectorAll('.texto-respuesta');
    const cuadro = pagina.querySelector('.reporte-en-chat')!;
    expect(parrafos[0].compareDocumentPosition(cuadro) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(cuadro.compareDocumentPosition(parrafos[1]) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(cuadro.querySelector('table')?.textContent).toContain('50');
    expect(cuadro.querySelector('a')?.getAttribute('href')).toBe('/reportes?agrupacion=administracion');
  });

  it('sin sesión no pide el historial ni muestra "Borrar historial"', async () => {
    const { fixture, pagina, http } = abrirChat();
    pagina.querySelector<HTMLButtonElement>('.bienvenida-chat li button')!.click();
    const peticion = http.expectOne({ method: 'POST', url: '/api/chat/flujo' });
    await terminar(fixture, peticion, { respuesta: {
      texto: 'Hay 16 interacciones vigentes.', fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: false, incompleta: false,
    } });

    expect(pagina.querySelector('.reiniciar-chat')).not.toBeNull();
    expect(pagina.querySelector('.borrar-historial')).toBeNull();
    // afterEach comprueba que no hubo ninguna petición al historial.
  });

  describe('con sesión iniciada', () => {
    const respuesta = (texto: string) => ({
      texto, fuentesGlobo: [], fuentesWeb: [], ofrecerWeb: false, incompleta: false,
    });
    const guardado = [
      { pregunta: '¿Cuántas interacciones están vigentes?', respuesta: respuesta('Hay 16 interacciones vigentes.') },
      { pregunta: '¿Y en 2025?', respuesta: respuesta('En 2025 se iniciaron 26.') },
    ];

    beforeEach(() => {
      sessionStorage.setItem('globo.token', 'token-de-prueba');
      sessionStorage.setItem('globo.nombre', 'Servidor Demo');
    });
    afterEach(() => sessionStorage.clear());

    async function abrirConHistorial(historial: object[] = guardado) {
      const { fixture, pagina, http } = abrirChat();
      http.expectOne({ method: 'GET', url: '/api/interno/chat/historial' }).flush(historial);
      await fixture.whenStable();
      fixture.detectChanges();
      return { fixture, pagina, http };
    }

    it('al abrir el chat muestra el historial guardado, en orden', async () => {
      const { pagina } = await abrirConHistorial();

      const preguntas = Array.from(pagina.querySelectorAll('.turno .pregunta-chat')).map((p) => p.textContent);
      expect(preguntas).toHaveLength(2);
      expect(preguntas[0]).toContain('¿Cuántas interacciones están vigentes?');
      expect(preguntas[1]).toContain('¿Y en 2025?');
      const textos = Array.from(pagina.querySelectorAll('.texto-respuesta')).map((p) => p.textContent);
      expect(textos[0]).toContain('Hay 16 interacciones vigentes.');
      expect(textos[1]).toContain('En 2025 se iniciaron 26.');
    });

    it('una pregunta de seguimiento usa como contexto la última pregunta guardada', async () => {
      const { pagina, http } = await abrirConHistorial();

      const campo = pagina.querySelector<HTMLTextAreaElement>('textarea')!;
      campo.value = '¿Y en 2026?';
      campo.dispatchEvent(new Event('input'));
      pagina.querySelector('form')!.dispatchEvent(new Event('submit'));

      const peticion = http.expectOne('/api/chat/flujo');
      // "¿Y en 2025?" también era un seguimiento: el contexto sigue siendo la pregunta que lo abrió.
      expect(peticion.request.body).toEqual({
        pregunta: '¿Y en 2026?', anterior: '¿Cuántas interacciones están vigentes?',
      });
    });

    it('"Borrar historial" aparece con sesión y al pulsarlo vacía la pantalla y llama al servidor', async () => {
      const { fixture, pagina, http } = await abrirConHistorial();
      const boton = pagina.querySelector<HTMLButtonElement>('.borrar-historial')!;
      expect(boton.textContent).toContain('Borrar historial');
      expect(pagina.querySelector('.nota-historial')!.textContent).toContain('archiva');

      boton.click();
      http.expectOne({ method: 'POST', url: '/api/interno/chat/historial/borrar' }).flush(null);
      await fixture.whenStable();
      fixture.detectChanges();

      expect(pagina.querySelectorAll('.turno')).toHaveLength(0);
      expect(pagina.querySelector('.bienvenida-chat')).not.toBeNull();
    });

    it('al cerrar la sesión el chat se vacía en pantalla', async () => {
      const { fixture, pagina } = await abrirConHistorial();
      expect(pagina.querySelectorAll('.turno')).toHaveLength(2);

      TestBed.inject(Sesion).cerrar();
      await fixture.whenStable();
      fixture.detectChanges();

      expect(pagina.querySelectorAll('.turno')).toHaveLength(0);
    });
  });
});
