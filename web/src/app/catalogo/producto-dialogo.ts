import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { CatalogoApi } from '../api/catalogo-api';
import { ProductoExistente, mensajeDeError, productoExistente } from '../api/errores';
import { Producto } from '../api/modelos';

/**
 * Cómo termina el diálogo: con el producto guardado, o pidiendo reponer o reactivar el que ya
 * tenía ese nombre.
 */
export type ResultadoProducto =
  | { tipo: 'guardado'; producto: Producto }
  | { tipo: 'reponer'; id: string }
  | { tipo: 'reactivar'; id: string };

/**
 * Alta o edición de un producto, solo para administradores. Valida lo mismo que el catálogo. Al
 * editar no se cambia el stock: eso se hace reponiendo.
 */
@Component({
  selector: 'app-producto-dialogo',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ editando ? 'Editar producto' : 'Nuevo producto' }}</h2>
    <form [formGroup]="formulario" (ngSubmit)="guardar()">
      <mat-dialog-content>
        <mat-form-field>
          <mat-label>Nombre</mat-label>
          <input matInput formControlName="nombre" maxlength="120" cdkFocusInitial />
          @if (formulario.controls.nombre.hasError('required')) {
            <mat-error>El nombre es obligatorio</mat-error>
          }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Descripción</mat-label>
          <textarea matInput formControlName="descripcion" maxlength="500" rows="2"></textarea>
        </mat-form-field>
        <div class="fila">
          <mat-form-field>
            <mat-label>Precio</mat-label>
            <span matTextPrefix>$&nbsp;</span>
            <input matInput type="number" formControlName="precio" min="0.01" step="0.01" />
            @if (formulario.controls.precio.invalid) {
              <mat-error>Mayor a cero, con hasta dos decimales</mat-error>
            } @else if (editando) {
              <mat-hint>Los pedidos ya hechos conservan su precio</mat-hint>
            }
          </mat-form-field>
          @if (!editando) {
            <mat-form-field>
              <mat-label>Stock</mat-label>
              <input matInput type="number" formControlName="stock" min="0" step="1" />
              @if (formulario.controls.stock.invalid) {
                <mat-error>Un entero, cero o más</mat-error>
              }
            </mat-form-field>
          }
        </div>
        @if (error(); as mensaje) {
          <p class="error" role="alert">{{ mensaje }}</p>
        }
        @if (existente(); as otro) {
          <button matButton="tonal" type="button" (click)="usarExistente(otro)">
            <mat-icon>{{ otro.dadoDeBaja ? 'unarchive' : 'add_box' }}</mat-icon>
            {{ otro.dadoDeBaja ? 'Reactivar ese producto' : 'Reponer ese producto' }}
          </button>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" mat-dialog-close>Cancelar</button>
        <button matButton="filled" type="submit" [disabled]="guardando()">Guardar</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-form-field {
      width: 100%;
    }
    .fila {
      display: flex;
      gap: 16px;
    }
    .error {
      color: var(--mat-sys-error);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProductoDialogo {
  private readonly api = inject(CatalogoApi);
  private readonly referencia = inject(MatDialogRef<ProductoDialogo, ResultadoProducto>);
  /** El producto a editar; sin él, el diálogo da de alta uno nuevo. */
  private readonly aEditar = inject<Producto | null>(MAT_DIALOG_DATA, { optional: true });
  protected readonly editando = this.aEditar != null;

  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly existente = signal<ProductoExistente | null>(null);

  private readonly campos = inject(NonNullableFormBuilder);

  protected readonly formulario = this.campos.group({
    nombre: [this.aEditar?.nombre ?? '', [Validators.required, Validators.maxLength(120)]],
    descripcion: [this.aEditar?.descripcion ?? '', Validators.maxLength(500)],
    precio: this.campos.control<number | null>(this.aEditar?.precio ?? null, [
      Validators.required,
      Validators.min(0.01),
      Validators.pattern(/^\d+(\.\d{1,2})?$/),
    ]),
    // Al editar el stock no se toca: el control queda deshabilitado y no se valida.
    stock: this.campos.control<number | null>({ value: null, disabled: this.editando }, [
      Validators.required,
      Validators.min(0),
      Validators.pattern(/^\d+$/),
    ]),
  });

  guardar(): void {
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    this.error.set(null);
    this.existente.set(null);
    this.enviar().subscribe({
      next: (producto) => this.referencia.close({ tipo: 'guardado', producto }),
      error: (error) => {
        this.error.set(mensajeDeError(error));
        // Ofrecer reponer o reactivar el otro solo tiene sentido en un alta.
        this.existente.set(this.editando ? null : productoExistente(error));
        this.guardando.set(false);
      },
    });
  }

  usarExistente(otro: ProductoExistente): void {
    this.referencia.close({ tipo: otro.dadoDeBaja ? 'reactivar' : 'reponer', id: otro.id });
  }

  private enviar(): Observable<Producto> {
    const { nombre, descripcion, precio, stock } = this.formulario.getRawValue();
    // Los validadores ya garantizan que precio y stock tienen valor.
    const datos = { nombre: nombre.trim(), descripcion, precio: precio! };
    return this.aEditar
      ? this.api.actualizar(this.aEditar.id, datos)
      : this.api.crear({ ...datos, stock: stock! });
  }
}
