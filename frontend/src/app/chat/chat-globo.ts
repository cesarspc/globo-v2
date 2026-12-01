import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { afterNextRender, Component, DestroyRef, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

interface Respuesta {
  texto: string;
  fuentesGlobo: { codigo: string; titulo: string }[];
  fuentesWeb: { titulo: string; url: string }[];
  ofrecerWeb: boolean;
  incompleta: boolean;
}

interface Consulta {
  pregunta: string;
  anterior: string;
  buscarWeb: boolean;
}

interface Turno {
  consulta: Consulta;
  respuesta?: Respuesta;
  error?: string;
}

@Component({
  selector: 'app-chat-globo',
  imports: [RouterLink],
  templateUrl: './chat-globo.html',
  styleUrl: './chat-globo.scss',
})
export class ChatGlobo {
  private readonly http = inject(HttpClient);
  private readonly injector = inject(Injector);
  private readonly destruir = inject(DestroyRef);
  private readonly lanzador = viewChild<ElementRef<HTMLButtonElement>>('lanzador');
  private readonly campo = viewChild<ElementRef<HTMLTextAreaElement>>('campo');
  private readonly conversacion = viewChild<ElementRef<HTMLDivElement>>('conversacion');
  private contexto = '';

  protected readonly abierto = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly texto = signal('');
  protected readonly web = signal(false);
  protected readonly turnos = signal<Turno[]>([]);
  protected readonly ejemplos = [
    '¿Cuántas interacciones están vigentes?',
    '¿Qué proyectos tuvo Bogotá con Canadá?',
    'Compara las interacciones de 2024 y 2025',
  ];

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
    this.contexto = '';
    this.turnos.set([]);
    this.texto.set('');
    this.web.set(false);
    this.alRenderizar(() => this.campo()?.nativeElement.focus());
  }

  protected enviar(evento?: Event, pregunta = this.texto()): void {
    evento?.preventDefault();
    const consulta = pregunta.trim();
    if (this.ocupado() || !consulta || consulta.length > 480) return;
    this.cargar({ pregunta: consulta, anterior: this.contexto, buscarWeb: this.web() });
    this.texto.set('');
    this.web.set(false);
  }

  protected atajo(evento: KeyboardEvent): void {
    if (evento.key === 'Enter' && !evento.shiftKey && !evento.isComposing) this.enviar(evento);
  }

  protected buscarEnWeb(consulta: Consulta): void {
    this.cargar({ ...consulta, buscarWeb: true });
  }

  protected reintentar(indice: number, consulta: Consulta): void {
    this.cargar(consulta, indice);
  }

  private cargar(consulta: Consulta, indice = this.turnos().length): void {
    if (this.ocupado()) return;
    this.ocupado.set(true);
    this.actualizarTurno(indice, { consulta });
    this.alRenderizar(() => this.campo()?.nativeElement.focus({ preventScroll: true }));
    this.alFinal();
    this.http.post<Respuesta>('/api/chat', consulta).pipe(
      takeUntilDestroyed(this.destruir),
      finalize(() => this.ocupado.set(false)),
    ).subscribe({
      next: (respuesta) => {
        if (!/^[¿\s]*(?:y\b|tambi[eé]n\b|ahora\b)/i.test(consulta.pregunta) || !this.contexto) {
          this.contexto = consulta.pregunta;
        }
        this.actualizarTurno(indice, { consulta, respuesta });
        this.alFinal();
      },
      error: (fallo: HttpErrorResponse) => {
        this.actualizarTurno(indice, {
          consulta,
          error: fallo.error?.mensaje ?? 'No pudimos conectar con GLOBO. Intenta de nuevo.',
        });
        this.alFinal();
      },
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
