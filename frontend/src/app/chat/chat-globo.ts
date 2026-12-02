import { HttpClient, HttpEventType } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { afterNextRender, Component, DestroyRef, effect, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { filter, finalize, switchMap, tap, timer } from 'rxjs';
import { Grafica } from '../graficas/dibujante-de-graficas';
import { Sesion } from '../interno/sesion';
import { GraficaDeReporte } from '../reportes/grafica-de-reporte';
import { DatosTablaReporte, TablaDeReporte } from '../reportes/tabla-de-reporte';

interface VistaReporte extends DatosTablaReporte {
  titulo: string;
  origen: 'publicado' | 'generado';
  categoria: string | null;
  fecha: string | null;
  medida: string;
  totalFilas: number;
  totalColumnas: number;
  enlace: string;
  grafica?: Grafica['tipo'];
  avisoGrafica?: string;
}

interface Respuesta {
  texto: string;
  fuentesGlobo: { codigo: string; titulo: string }[];
  fuentesWeb: { titulo: string; url: string }[];
  incompleta: boolean;
  introduccion?: string;
  reporte?: VistaReporte;
  reportes?: { titulo: string; enlace: string }[];
}

interface TurnoGuardado {
  pregunta: string;
  respuesta: Respuesta;
}

/** Conserva el tema para un seguimiento acotado, como «¿Y en 2025?». */
const esSeguimiento = (pregunta: string) =>
  /^[¿\s]*(?:(?:y|tambi[eé]n|ahora)\s+(?:en|para|con)\b|(?:en|para)\s+20\d{2}\b)/i.test(pregunta);

interface EventoChat {
  etapa?: string;
  respuesta?: Respuesta;
  error?: string;
}

interface Consulta {
  pregunta: string;
  anterior: string;
}

interface Turno {
  consulta: Consulta;
  respuesta?: Respuesta;
  error?: string;
  etapa?: string;
}

@Component({
  selector: 'app-chat-globo',
  imports: [RouterLink, DatePipe, TablaDeReporte, GraficaDeReporte],
  templateUrl: './chat-globo.html',
  styleUrl: './chat-globo.scss',
})
export class ChatGlobo {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly destruir = inject(DestroyRef);
  protected readonly sesion = inject(Sesion);
  private readonly lanzador = viewChild<ElementRef<HTMLButtonElement>>('lanzador');
  private readonly campo = viewChild<ElementRef<HTMLTextAreaElement>>('campo');
  private readonly conversacion = viewChild<ElementRef<HTMLDivElement>>('conversacion');
  private contexto = '';

  protected readonly abierto = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly texto = signal('');
  protected readonly turnos = signal<Turno[]>([]);
  protected readonly ejemplos = [
    '¿Cuántas interacciones están vigentes?',
    '¿Qué proyectos tuvo Bogotá con Canadá?',
    'Genera un reporte por administración',
    'Muéstrame reportes publicados',
  ];

  constructor() {
    // Con sesión, el chat muestra el historial guardado del servidor; sin ella (o al cerrarla), queda vacío.
    effect(() => {
      if (this.sesion.nombre()) {
        this.cargarHistorial();
      } else {
        this.vaciar();
      }
    });
  }

  protected abrir(): void {
    this.abierto.set(true);
    this.alRenderizar(() => this.campo()?.nativeElement.focus());
  }

  protected cerrar(devolverFoco = true): void {
    this.abierto.set(false);
    if (devolverFoco) this.alRenderizar(() => this.lanzador()?.nativeElement.focus());
  }

  protected alSalir(evento: FocusEvent): void {
    const contenedor = evento.currentTarget;
    const destino = evento.relatedTarget;
    if (contenedor instanceof HTMLElement && destino instanceof Node && !contenedor.contains(destino)) {
      this.cerrar(false);
    }
  }

  protected reiniciar(): void {
    if (this.ocupado()) return;
    this.vaciar();
    this.alRenderizar(() => this.campo()?.nativeElement.focus());
  }

  /** El historial guardado pasa al archivo en el servidor: aquí solo se vacía la pantalla. */
  protected borrarHistorial(): void {
    if (this.ocupado()) return;
    this.http.post('/api/interno/chat/historial/borrar', {}).subscribe({ next: () => this.vaciar() });
  }

  protected enviar(evento?: Event, pregunta = this.texto()): void {
    evento?.preventDefault();
    const consulta = pregunta.trim();
    if (this.ocupado() || !consulta || consulta.length > 480) return;
    this.cargar({ pregunta: consulta, anterior: this.contexto });
    this.texto.set('');
  }

  protected atajo(evento: KeyboardEvent): void {
    if (evento.key === 'Enter' && !evento.shiftKey && !evento.isComposing) this.enviar(evento);
  }

  protected reintentar(indice: number, consulta: Consulta): void {
    this.cargar(consulta, indice);
  }

  protected destino(enlace: string) {
    return this.router.parseUrl(enlace);
  }

  private cargar(consulta: Consulta, indice = this.turnos().length): void {
    if (this.ocupado()) return;
    this.ocupado.set(true);
    const inicio = performance.now();
    this.actualizarTurno(indice, { consulta, etapa: 'Revisando tu pregunta…' });
    this.alRenderizar(() => this.campo()?.nativeElement.focus({ preventScroll: true }));
    this.alFinal();
    let leido = 0;
    let pendiente = '';
    let ultimo: EventoChat = {};
    const procesar = (texto: string) => {
      pendiente += texto.slice(leido);
      leido = texto.length;
      const lineas = pendiente.split('\n');
      pendiente = lineas.pop() ?? '';
      for (const linea of lineas) {
        if (!linea.trim()) continue;
        const evento = JSON.parse(linea) as EventoChat;
        if (evento.etapa) this.actualizarTurno(indice, { consulta, etapa: evento.etapa });
        if (evento.respuesta || evento.error) ultimo = evento;
      }
    };
    this.http.post('/api/chat/flujo', consulta, {
      observe: 'events', responseType: 'text', reportProgress: true,
    }).pipe(
      tap((evento) => {
        if (evento.type === HttpEventType.DownloadProgress && evento.partialText) procesar(evento.partialText);
        if (evento.type === HttpEventType.Response && evento.body) procesar(evento.body);
      }),
      filter((evento) => evento.type === HttpEventType.Response),
      switchMap(() => timer(Math.max(0, 350 - (performance.now() - inicio)))),
      takeUntilDestroyed(this.destruir),
      finalize(() => this.ocupado.set(false)),
    ).subscribe({
      next: () => {
        const respuesta = ultimo.respuesta;
        if (!respuesta) {
          this.actualizarTurno(indice, {
            consulta, error: ultimo.error ?? 'No se completó la consulta. Intenta de nuevo.',
          });
          this.alFinal();
          return;
        }
        if (!esSeguimiento(consulta.pregunta) || !this.contexto) {
          this.contexto = consulta.pregunta;
        }
        this.actualizarTurno(indice, { consulta, respuesta });
        this.alFinal();
      },
      error: () => {
        this.actualizarTurno(indice, {
          consulta,
          error: 'No pudimos conectar con GLOBO. Intenta de nuevo.',
        });
        this.alFinal();
      },
    });
  }

  private vaciar(): void {
    this.contexto = '';
    this.turnos.set([]);
    this.texto.set('');
  }

  private cargarHistorial(): void {
    this.http.get<TurnoGuardado[]>('/api/interno/chat/historial').subscribe((guardado) => {
      this.contexto = '';
      for (const turno of guardado) {
        if (!esSeguimiento(turno.pregunta) || !this.contexto) this.contexto = turno.pregunta;
      }
      this.turnos.set(
        guardado.map((t) => ({ consulta: { pregunta: t.pregunta, anterior: '' }, respuesta: t.respuesta })),
      );
    });
  }

  private actualizarTurno(indice: number, turno: Turno): void {
    this.turnos.update((turnos) => [...turnos.slice(0, indice), turno, ...turnos.slice(indice + 1)]);
  }

  private alFinal(): void {
    this.alRenderizar(() => {
      const elemento = this.conversacion()?.nativeElement;
      if (elemento) elemento.scrollTop = elemento.scrollHeight;
    });
  }

  private alRenderizar(accion: () => void): void {
    afterNextRender(accion, { injector: this.injector });
  }
}
