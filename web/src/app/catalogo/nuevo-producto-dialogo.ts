import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { CatalogoApi } from '../api/catalogo-api';
import { idDelProductoExistente, mensajeDeError } from '../api/errores';
import { Producto } from '../api/modelos';

/** Cómo termina el alta: con el producto creado, o pidiendo reponer el que ya tenía ese nombre. */
export type ResultadoNuevoProducto =
  { tipo: 'creado'; producto: Producto } | { tipo: 'reponer'; id: string };

/** Alta de un producto, solo para administradores. Valida lo mismo que el catálogo. */
@Component({
  selector: 'app-nuevo-producto-dialogo',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>Nuevo producto</h2>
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
            }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Stock</mat-label>
            <input matInput type="number" formControlName="stock" min="0" step="1" />
            @if (formulario.controls.stock.invalid) {
              <mat-error>Un entero, cero o más</mat-error>
            }
          </mat-form-field>
        </div>
        @if (error(); as mensaje) {
          <p class="error" role="alert">{{ mensaje }}</p>
        }
        @if (idExistente(); as id) {
          <button matButton="tonal" type="button" (click)="reponerExistente(id)">
            <mat-icon>add_box</mat-icon>
            Reponer ese producto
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
export class NuevoProductoDialogo {
  private readonly api = inject(CatalogoApi);
  private readonly referencia = inject(MatDialogRef<NuevoProductoDialogo, ResultadoNuevoProducto>);

  protected readonly guardando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly idExistente = signal<string | null>(null);

  private readonly campos = inject(NonNullableFormBuilder);

  protected readonly formulario = this.campos.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    descripcion: ['', Validators.maxLength(500)],
    precio: this.campos.control<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
      Validators.pattern(/^\d+(\.\d{1,2})?$/),
    ]),
    stock: this.campos.control<number | null>(null, [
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
    this.idExistente.set(null);
    const { nombre, descripcion, precio, stock } = this.formulario.getRawValue();
    // Los validadores ya garantizan que precio y stock tienen valor.
    this.api
      .crear({ nombre: nombre.trim(), descripcion, precio: precio!, stock: stock! })
      .subscribe({
        next: (producto) => this.referencia.close({ tipo: 'creado', producto }),
        error: (error) => {
          this.error.set(mensajeDeError(error));
          this.idExistente.set(idDelProductoExistente(error));
          this.guardando.set(false);
        },
      });
  }

  reponerExistente(id: string): void {
    this.referencia.close({ tipo: 'reponer', id });
  }
}
