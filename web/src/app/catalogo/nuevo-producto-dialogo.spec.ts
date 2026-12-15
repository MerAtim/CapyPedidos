import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MatDialogRef } from '@angular/material/dialog';
import { YERBA } from '../../pruebas/datos';
import { NuevoProductoDialogo } from './nuevo-producto-dialogo';

function crear() {
  const referencia = { close: vi.fn() };
  TestBed.configureTestingModule({
    imports: [NuevoProductoDialogo],
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: MatDialogRef, useValue: referencia },
    ],
  });
  const fixture = TestBed.createComponent(NuevoProductoDialogo);
  fixture.detectChanges();
  const pagina = fixture.nativeElement as HTMLElement;
  const escribir = (nombre: string, valor: string) => {
    const campo = pagina.querySelector<HTMLInputElement | HTMLTextAreaElement>(
      `[formControlName="${nombre}"]`,
    )!;
    campo.value = valor;
    campo.dispatchEvent(new Event('input'));
  };
  const guardar = () => {
    pagina.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  };
  return {
    fixture,
    pagina,
    escribir,
    guardar,
    referencia,
    servidor: TestBed.inject(HttpTestingController),
  };
}

describe('NuevoProductoDialogo', () => {
  it('crea el producto y cierra el diálogo con el resultado', () => {
    const { escribir, guardar, referencia, servidor } = crear();
    escribir('nombre', '  Yerba mate ');
    escribir('descripcion', '1 kg, con palo');
    escribir('precio', '4500.50');
    escribir('stock', '3');

    guardar();
    const peticion = servidor.expectOne('/api/productos');
    expect(peticion.request.body).toEqual({
      nombre: 'Yerba mate',
      descripcion: '1 kg, con palo',
      precio: 4500.5,
      stock: 3,
    });
    peticion.flush(YERBA);

    expect(referencia.close).toHaveBeenCalledWith({ tipo: 'creado', producto: YERBA });
  });

  it('arranca con el precio y el stock vacíos', () => {
    const { pagina } = crear();

    expect(pagina.querySelector<HTMLInputElement>('[formControlName=precio]')!.value).toBe('');
    expect(pagina.querySelector<HTMLInputElement>('[formControlName=stock]')!.value).toBe('');
  });

  it('no manda nada si los datos no son válidos', () => {
    const { pagina, escribir, guardar, servidor } = crear();
    escribir('precio', '1.999');
    escribir('stock', '-1');

    guardar();

    servidor.expectNone('/api/productos');
    expect(pagina.textContent).toContain('El nombre es obligatorio');
    expect(pagina.textContent).toContain('Mayor a cero, con hasta dos decimales');
    expect(pagina.textContent).toContain('Un entero, cero o más');
  });

  it('si ya hay un producto con ese nombre, ofrece reponerlo', () => {
    const { pagina, fixture, escribir, guardar, referencia, servidor } = crear();
    escribir('nombre', 'yerba MATE');
    escribir('precio', '10');
    escribir('stock', '1');

    guardar();
    servidor
      .expectOne('/api/productos')
      .flush(
        { detail: 'Ya hay un producto llamado Yerba mate en el catálogo.', idExistente: YERBA.id },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(pagina.textContent).toContain('Ya hay un producto llamado Yerba mate');
    [...pagina.querySelectorAll('button')]
      .find((b) => b.textContent?.includes('Reponer ese producto'))!
      .click();
    expect(referencia.close).toHaveBeenCalledWith({ tipo: 'reponer', id: YERBA.id });
  });

  it('si el usuario no es administrador, lo avisa', () => {
    const { pagina, fixture, escribir, guardar, referencia, servidor } = crear();
    escribir('nombre', 'Yerba');
    escribir('precio', '10');
    escribir('stock', '1');

    guardar();
    servidor.expectOne('/api/productos').flush(null, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(pagina.textContent).toContain('No tenés permiso para hacer esto.');
    expect(referencia.close).not.toHaveBeenCalled();
  });
});
