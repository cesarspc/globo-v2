import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

interface Referencia {
  id: number;
  nombre: string;
}

interface PorDefecto {
  tipoInstrumento: string;
  formalizacionLegal: string;
  reembolsable: string;
}

interface Objetivo {
  nombre: string;
  estrategias: string[];
}

interface PlanPorDefecto {
  objetivoPdd: string;
  estrategiaPd: string;
  politicaPublica: string;
  programa: string;
  ods: string;
}

interface Opciones {
  tiposAccion: string[];
  tiposColaboracion: string[];
  estados: string[];
  tiposInstrumento: string[];
  formalizaciones: string[];
  reembolsables: string[];
  monedas: string[];
  monedaLocal: string;
  porDefecto: PorDefecto;
  objetivos: Objetivo[];
  politicas: string[];
  programas: string[];
  ods: string[];
  planPorDefecto: PlanPorDefecto;
  aliados: Referencia[];
  entidades: Referencia[];
}

interface Valores {
  nombre: string;
  descripcion: string;
  tipoAccion: string;
  tipoColaboracion: string;
  esAplicacion: boolean;
  estado: string;
  fechaInicio: string;
  fechaFinalizacion: string;
  aliadoId: string;
  entidadId: string;
  aliadoDosId: string;
  aliadoTresId: string;
  entidadDosId: string;
  entidadTresId: string;
  tipoInstrumento: string;
  formalizacionLegal: string;
  reembolsable: string;
  acompanamientoCdri: boolean;
  comentarios: string;
  valorAporteAliado: number | null;
  monedaAporteAliado: string;
  valorContrapartida: number | null;
  monedaContrapartida: string;
  aporteNoMonetarioAliado: string;
  aporteNoMonetarioEntidad: string;
  objetivoPdd: string;
  estrategiaPd: string;
  politicaPublica: string;
  programa: string;
  ods: string;
}

/** Los mensajes de validación de un aporte en dinero; son los mismos que devuelve el servidor. */
interface TextosAporte {
  incompleto: string;
  valor: string;
  moneda: string;
}

/** Los mensajes de validación de un grupo de hasta tres aliados o tres entidades; son los del servidor. */
interface TextosGrupo {
  segundoRepetido: string;
  tercerRepetido: string;
  saltado: string;
}

const TEXTOS_ALIADOS: TextosGrupo = {
  segundoRepetido: 'El segundo aliado no puede repetir a otro de la interacción',
  tercerRepetido: 'El tercer aliado no puede repetir a otro de la interacción',
  saltado: 'Elija el segundo aliado antes del tercero',
};

const TEXTOS_ENTIDADES: TextosGrupo = {
  segundoRepetido: 'La segunda entidad no puede repetir a otra de la interacción',
  tercerRepetido: 'La tercera entidad no puede repetir a otra de la interacción',
  saltado: 'Elija la segunda entidad antes de la tercera',
};

const TEXTOS_ALIADO: TextosAporte = {
  incompleto: 'El aporte del aliado necesita su valor y su moneda',
  valor: 'El valor del aporte del aliado debe ser mayor que cero',
  moneda: 'La moneda del aporte del aliado no es una opción válida',
};

const TEXTOS_CONTRAPARTIDA: TextosAporte = {
  incompleto: 'La contrapartida necesita su valor y su moneda',
  valor: 'El valor de la contrapartida debe ser mayor que cero',
  moneda: 'La moneda de la contrapartida no es una opción válida',
};

const texto = () => new FormControl('', { nonNullable: true });

@Component({
  selector: 'app-registrar-interaccion',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatButtonModule],
  templateUrl: './registrar-interaccion.html',
})
export class RegistrarInteraccion {
  private readonly http = inject(HttpClient);

  protected readonly opciones = signal<Opciones>({
    tiposAccion: [],
    tiposColaboracion: [],
    estados: [],
    tiposInstrumento: [],
    formalizaciones: [],
    reembolsables: [],
    monedas: [],
    monedaLocal: '',
    porDefecto: { tipoInstrumento: '', formalizacionLegal: '', reembolsable: '' },
    objetivos: [],
    politicas: [],
    programas: [],
    ods: [],
    planPorDefecto: { objetivoPdd: '', estrategiaPd: '', politicaPublica: '', programa: '', ods: '' },
    aliados: [],
    entidades: [],
  });
  protected readonly errores = signal<string[]>([]);
  protected readonly codigoRegistrado = signal<string | null>(null);

  protected readonly formulario = new FormGroup({
    nombre: texto(),
    descripcion: texto(),
    tipoAccion: texto(),
    tipoColaboracion: texto(),
    esAplicacion: new FormControl(false, { nonNullable: true }),
    enlacePostulacion: texto(),
    estado: texto(),
    fechaInicio: texto(),
    fechaFinalizacion: texto(),
    aliadoId: texto(),
    entidadId: texto(),
    aliadoDosId: texto(),
    aliadoTresId: texto(),
    entidadDosId: texto(),
    entidadTresId: texto(),
    tipoInstrumento: texto(),
    formalizacionLegal: texto(),
    reembolsable: texto(),
    acompanamientoCdri: new FormControl(false, { nonNullable: true }),
    comentarios: texto(),
    valorAporteAliado: new FormControl<number | null>(null),
    monedaAporteAliado: texto(),
    valorContrapartida: new FormControl<number | null>(null),
    monedaContrapartida: texto(),
    aporteNoMonetarioAliado: texto(),
    aporteNoMonetarioEntidad: texto(),
    // El objetivo va antes que la estrategia: al reiniciar el formulario, la estrategia se elige después.
    objetivoPdd: texto(),
    estrategiaPd: texto(),
    politicaPublica: texto(),
    programa: texto(),
    ods: texto(),
  });

  constructor() {
    this.http.get<Opciones>('/api/interno/opciones-interaccion').subscribe((datos) => {
      this.opciones.set(datos);
      this.formulario.patchValue(datos.porDefecto);
      this.formulario.patchValue(datos.planPorDefecto);
    });
    // Al cambiar el objetivo, si la estrategia elegida ya no es suya, pasa a ser la primera de ese objetivo.
    this.formulario.controls.objetivoPdd.valueChanges.subscribe((objetivo) => {
      const estrategias = this.estrategiasDe(objetivo);
      if (!estrategias.includes(this.formulario.controls.estrategiaPd.value)) {
        this.formulario.controls.estrategiaPd.setValue(estrategias[0] ?? '');
      }
    });
  }

  /** Las estrategias que pertenecen al objetivo. */
  protected estrategiasDe(objetivo: string): string[] {
    return this.opciones().objetivos.find((o) => o.nombre === objetivo)?.estrategias ?? [];
  }

  /** Con una moneda distinta de la local, el servidor calcula el equivalente en pesos con la TRM de hoy. */
  protected convierteConTrm(moneda: string): boolean {
    return moneda !== '' && moneda !== this.opciones().monedaLocal;
  }

  protected enviar(): void {
    const v = this.formulario.getRawValue();
    this.codigoRegistrado.set(null);
    const errores = this.validar(v);
    this.errores.set(errores);
    if (errores.length > 0) {
      return;
    }
    this.http
      .post<{ codigo: string }>('/api/interno/interacciones', {
        nombre: v.nombre.trim(),
        descripcion: v.descripcion.trim() || null,
        tipoAccion: v.tipoAccion,
        tipoColaboracion: v.tipoColaboracion,
        esAplicacion: v.esAplicacion,
        ...(v.esAplicacion && v.enlacePostulacion.trim() ? { enlacePostulacion: v.enlacePostulacion.trim() } : {}),
        estado: v.estado,
        fechaInicio: v.fechaInicio,
        fechaFinalizacion: v.fechaFinalizacion || null,
        aliadoId: Number(v.aliadoId),
        entidadId: Number(v.entidadId),
        // Los opcionales que no se eligieron no se envían.
        aliadoDosId: v.aliadoDosId ? Number(v.aliadoDosId) : undefined,
        aliadoTresId: v.aliadoTresId ? Number(v.aliadoTresId) : undefined,
        entidadDosId: v.entidadDosId ? Number(v.entidadDosId) : undefined,
        entidadTresId: v.entidadTresId ? Number(v.entidadTresId) : undefined,
        tipoInstrumento: v.tipoInstrumento,
        formalizacionLegal: v.formalizacionLegal,
        reembolsable: v.reembolsable,
        acompanamientoCdri: v.acompanamientoCdri,
        comentarios: v.comentarios.trim() || null,
        valorAporteAliado: v.valorAporteAliado,
        monedaAporteAliado: v.monedaAporteAliado || null,
        valorContrapartida: v.valorContrapartida,
        monedaContrapartida: v.monedaContrapartida || null,
        // Los textos en blanco no se envían.
        aporteNoMonetarioAliado: v.aporteNoMonetarioAliado.trim() || undefined,
        aporteNoMonetarioEntidad: v.aporteNoMonetarioEntidad.trim() || undefined,
        objetivoPdd: v.objetivoPdd,
        estrategiaPd: v.estrategiaPd,
        politicaPublica: v.politicaPublica,
        programa: v.programa,
        ods: v.ods,
      })
      .subscribe({
        next: (respuesta) => {
          this.codigoRegistrado.set(respuesta.codigo);
          this.formulario.reset({ ...this.opciones().porDefecto, ...this.opciones().planPorDefecto });
        },
        error: (e) => this.errores.set(e.error?.errores ?? ['No se pudo registrar la interacción']),
      });
  }

  private validar(v: Valores): string[] {
    const errores: string[] = [];
    if (!v.nombre.trim()) errores.push('El nombre es obligatorio');
    if (!v.tipoAccion) errores.push('El tipo de acción es obligatorio');
    if (!v.tipoColaboracion) errores.push('El tipo de colaboración es obligatorio');
    if (!v.estado) errores.push('El estado es obligatorio');
    this.validarAporte(errores, v.valorAporteAliado, v.monedaAporteAliado, TEXTOS_ALIADO);
    this.validarAporte(errores, v.valorContrapartida, v.monedaContrapartida, TEXTOS_CONTRAPARTIDA);
    if (!v.fechaInicio) {
      errores.push('La fecha de inicio es obligatoria');
    } else if (v.fechaFinalizacion && v.fechaFinalizacion < v.fechaInicio) {
      errores.push('La fecha de finalización no puede ser anterior a la de inicio');
    }
    if (!v.aliadoId) errores.push('El aliado es obligatorio');
    if (!v.entidadId) errores.push('La entidad es obligatoria');
    this.validarGrupo(errores, v.aliadoId, v.aliadoDosId, v.aliadoTresId, TEXTOS_ALIADOS);
    this.validarGrupo(errores, v.entidadId, v.entidadDosId, v.entidadTresId, TEXTOS_ENTIDADES);
    return errores;
  }

  /** El segundo y el tercero son opcionales: no se repiten dentro de la interacción ni se elige el tercero sin el segundo. */
  private validarGrupo(errores: string[], principal: string, dos: string, tres: string, textos: TextosGrupo): void {
    if (!dos && tres) errores.push(textos.saltado);
    if (dos && dos === principal) errores.push(textos.segundoRepetido);
    if (tres && (tres === principal || tres === dos)) errores.push(textos.tercerRepetido);
  }

  /** Un aporte es opcional; si se indica, necesita valor y moneda. */
  private validarAporte(errores: string[], valor: number | null, moneda: string, textos: TextosAporte): void {
    const hayValor = valor !== null;
    const hayMoneda = moneda !== '';
    if (!hayValor && !hayMoneda) {
      return;
    }
    if (hayValor !== hayMoneda) {
      errores.push(textos.incompleto);
      return;
    }
    if (valor! <= 0) {
      errores.push(textos.valor);
    }
  }
}
