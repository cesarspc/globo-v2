import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Subject, catchError, combineLatest, distinctUntilChanged, map, of, startWith, switchMap, tap } from 'rxjs';

interface Evidencia {
  codigo: string;
  nombre: string;
  inicio: string;
  entidad: string;
  estado: string;
}

interface Ruta {
  objetivos: string[];
  objetivo: string;
  aliados: { nombre: string; pais: string; antecedentes: number; evidencias: Evidencia[] }[];
}

type Aliado = Ruta['aliados'][number];

@Component({
  selector: 'app-ruta-cooperacion',
  imports: [RouterLink],
  templateUrl: './ruta-cooperacion.html',
  styleUrl: './ruta-cooperacion.scss',
})
export class RutaCooperacion {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly ruta = inject(ActivatedRoute);
  protected readonly objetivos = signal<string[]>([]);
  protected readonly recargar = new Subject<void>();
  protected readonly aliadoElegido = signal('');
  protected readonly borrador = signal('');
  protected readonly avisoCopia = signal('');
  private readonly ods = this.ruta.queryParamMap.pipe(
    map(params => params.get('ods') ?? '3'), distinctUntilChanged(),
    tap(() => this.aliadoElegido.set('')),
  );
  protected readonly resultado = toSignal(combineLatest([this.ods, this.recargar.pipe(startWith(undefined))]).pipe(
    switchMap(([ods]) => this.http.get<Ruta>('/api/interno/ruta-cooperacion', { params: { ods } }).pipe(
      tap(datos => this.objetivos.set(datos.objetivos)),
      map(datos => ({ ods, datos, error: false })),
      catchError(() => of({ ods, datos: null, error: true })),
      startWith({ ods, datos: null, error: false }),
    )),
  ));

  protected seleccionar(ods: string): void {
    void this.router.navigate([], { relativeTo: this.ruta, queryParams: { ods } });
  }

  protected imprimir(): void {
    window.print();
  }

  protected preparar(objetivo: string, aliado: Aliado): void {
    const reciente = aliado.evidencias[0];
    const enlaces = aliado.evidencias.map(e => {
      const ruta = this.router.serializeUrl(this.router.createUrlTree(['/interacciones'], { queryParams: { texto: e.codigo } }));
      return e.codigo + ' · ' + new URL(ruta, document.baseURI).href;
    });
    this.borrador.set([
      'Asunto: Explorar cooperación con ' + aliado.nombre + ' sobre ' + objetivo.replace(/^\d+\. /, ''),
      'Equipo de ' + reciente.entidad + ',',
      'En GLOBO encontramos su participación en «' + reciente.nombre + '» (' + reciente.codigo
        + '). Queremos explorar si esa experiencia permite una nueva colaboración con ' + aliado.nombre + '.',
      '¿Podrían confirmar si el vínculo sigue activo y facilitarnos una presentación por el canal institucional?',
      'Antecedentes de GLOBO:\n' + enlaces.join('\n'),
    ].join('\n\n'));
    this.aliadoElegido.set(aliado.nombre);
    this.avisoCopia.set('');
  }

  protected async copiar(campo: HTMLTextAreaElement): Promise<void> {
    try {
      await navigator.clipboard.writeText(campo.value);
      this.avisoCopia.set('Borrador copiado.');
    } catch {
      campo.focus();
      campo.select();
      this.avisoCopia.set('Texto seleccionado. Usa la opción Copiar de tu dispositivo.');
    }
  }
}
