import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTableModule } from '@angular/material/table';

export interface Aliado {
  nombre: string;
  nacionalidad: string;
  naturaleza: string;
}

export interface Entidad {
  nombre: string;
  sector: string;
}

export interface Interaccion {
  codigo: string;
  aliados: Aliado[];
  entidades: Entidad[];
  [campo: string]: unknown;
}

@Component({
  selector: 'app-lista-interacciones',
  imports: [MatTableModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './lista-interacciones.html',
})
export class ListaInteracciones {
  private readonly http = inject(HttpClient);

  protected readonly columnas = [
    { id: 'codigo', titulo: 'Código' },
    { id: 'fechaRegistro', titulo: 'Fecha de registro' },
    { id: 'responsable', titulo: 'Responsable' },
    { id: 'acompanamientoCdri', titulo: 'Acompañamiento CDRI' },
    { id: 'aliados', titulo: 'Aliados' },
    { id: 'entidades', titulo: 'Entidades' },
    { id: 'tipoAccion', titulo: 'Tipo de acción' },
    { id: 'tipoColaboracion', titulo: 'Tipo de colaboración' },
    { id: 'nombre', titulo: 'Nombre' },
    { id: 'descripcion', titulo: 'Descripción' },
    { id: 'esAplicacion', titulo: 'Convocatoria' },
    { id: 'reembolsable', titulo: 'Reembolsable' },
    { id: 'tipoInstrumento', titulo: 'Tipo de instrumento' },
    { id: 'aporteAliado', titulo: 'Aporte del aliado' },
    { id: 'contrapartida', titulo: 'Contrapartida de la entidad' },
    { id: 'valorTotal', titulo: 'Valor total (COP)' },
    { id: 'estado', titulo: 'Estado' },
    { id: 'formalizacionLegal', titulo: 'Formalización legal' },
    { id: 'fechaInicio', titulo: 'Fecha de inicio' },
    { id: 'fechaFinalizacion', titulo: 'Fecha de finalización' },
    { id: 'objetivoPdd', titulo: 'Objetivo del plan' },
    { id: 'estrategiaPd', titulo: 'Estrategia del plan' },
    { id: 'politicaPublica', titulo: 'Política pública' },
    { id: 'programa', titulo: 'Programa' },
    { id: 'ods', titulo: 'ODS' },
    { id: 'comentarios', titulo: 'Comentarios' },
  ];
  protected readonly ids = this.columnas.map((c) => c.id);
  protected readonly interacciones = signal<Interaccion[]>([]);
  protected readonly cargado = signal(false);

  protected texto(columna: string, fila: Interaccion): string {
    switch (columna) {
      case 'aliados':
        return fila.aliados.map((a) => `${a.nombre} (${a.nacionalidad}, ${a.naturaleza})`).join('\n');
      case 'entidades':
        return fila.entidades.map((e) => `${e.nombre} (${e.sector})`).join('\n');
      case 'acompanamientoCdri':
      case 'esAplicacion':
        return fila[columna] ? 'Sí' : 'No';
      case 'aporteAliado':
        return this.aporte(fila['valorAporteAliado'], fila['monedaAporteAliado'], fila['valorAporteAliadoCop']);
      case 'contrapartida':
        return this.aporte(fila['valorContrapartida'], fila['monedaContrapartida'], fila['valorContrapartidaCop']);
      case 'valorTotal':
        return this.numero(fila['valorTotal']);
      default:
        return String(fila[columna] ?? '');
    }
  }

  private numero(valor: unknown): string {
    return typeof valor === 'number' ? valor.toLocaleString('es-CO') : '';
  }

  private aporte(valor: unknown, moneda: unknown, equivalenteCop: unknown): string {
    if (typeof valor !== 'number') {
      return '';
    }
    const enPesos = moneda === 'PESO COLOMBIANO';
    return `${this.numero(valor)} ${moneda}` + (enPesos ? '' : ` (≈ ${this.numero(equivalenteCop)} COP)`);
  }

  protected readonly opciones = signal<Record<string, string[]>>({ estado: [], anio: [], entidad: [], pais: [] });
  private filtros: Record<string, string> = {};

  constructor() {
    this.cargar(true);
  }

  protected buscar(evento: Event, texto: string): void {
    evento.preventDefault();
    this.filtrar('texto', texto.trim());
  }

  protected filtrar(filtro: string, valor: string): void {
    if (valor) {
      this.filtros[filtro] = valor;
    } else {
      delete this.filtros[filtro];
    }
    this.cargar(false);
  }

  private cargar(esCargaInicial: boolean): void {
    this.cargado.set(false);
    this.http
      .get<Interaccion[]>('/api/interacciones', { params: this.filtros })
      .subscribe((datos) => {
        this.interacciones.set(datos);
        this.cargado.set(true);
        if (esCargaInicial) {
          this.opciones.set(this.calcularOpciones(datos));
        }
      });
  }

  private calcularOpciones(datos: Interaccion[]): Record<string, string[]> {
    const unicos = (valores: string[]) => [...new Set(valores)].sort((a, b) => a.localeCompare(b));
    return {
      estado: unicos(datos.map((d) => String(d['estado']))),
      anio: unicos(datos.map((d) => String(d['fechaInicio']).slice(0, 4))).reverse(),
      entidad: unicos(datos.flatMap((d) => d.entidades.map((e) => e.nombre))),
      pais: unicos(datos.flatMap((d) => d.aliados.map((a) => a.nacionalidad))),
    };
  }
}
