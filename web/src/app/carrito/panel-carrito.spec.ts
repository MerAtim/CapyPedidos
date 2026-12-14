import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { CLARA, YERBA, pedido, sesionDePrueba } from '../../pruebas/datos';
import { provideEspanolDeArgentina } from '../localizacion';
import { Sesion } from '../sesion/sesion';
import { Carrito } from './carrito';
import { PanelCarrito } from './panel-carrito';

function crear(sesion = sesionDePrueba(CLARA)) {
  sessionStorage.clear();
  TestBed.configureTestingModule({
    imports: [PanelCarrito],
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      provideEspanolDeArgentina(),
      { provide: Sesion, useValue: sesion },
    ],
  });
  const carrito = TestBed.inject(Carrito);
  carrito.cambiar(YERBA, 2);
  const fixture = TestBed.createComponent(PanelCarrito);
  fixture.detectChanges();
  const pagina = fixture.nativeElement as HTMLElement;
  const confirmar = () => pagina.querySelector<HTMLButtonElement>('.confirmar')!.click();
  return { fixture, pagina, carrito, confirmar, servidor: TestBed.inject(HttpTestingController) };
}

describe('PanelCarrito', () => {
  it('muestra las líneas y el total', () => {
    const { pagina } = crear();

    expect(pagina.textContent).toContain('Yerba mate');
    expect(pagina.querySelector('.total')?.textContent).toMatch(/\$\s9\.001,00/);
  });

  it('confirma el pedido, vacía el carrito y lleva a seguirlo', () => {
    const { fixture, carrito, confirmar, servidor } = crear();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const cerrado = vi.fn();
    fixture.componentInstance.cerrar.subscribe(cerrado);

    confirmar();
    const peticion = servidor.expectOne('/api/pedidos');
    expect(peticion.request.body).toEqual({ items: [{ productoId: YERBA.id, cantidad: 2 }] });
    peticion.flush(pedido());

    expect(carrito.vacio()).toBe(true);
    expect(cerrado).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/pedidos'], {
      queryParams: { nuevo: pedido().id },
    });
  });

  it('si no alcanza el stock, lo explica y conserva el carrito', () => {
    const { fixture, pagina, carrito, confirmar, servidor } = crear();

    confirmar();
    servidor
      .expectOne('/api/pedidos')
      .flush(
        { detail: 'Stock insuficiente de Yerba mate: se pidieron 2 y hay 1' },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(pagina.querySelector('[role=alert]')?.textContent).toContain('Stock insuficiente');
    expect(carrito.vacio()).toBe(false);
  });

  it('sin sesión, primero lleva al login', async () => {
    const sesion = sesionDePrueba(null);
    const { pagina, confirmar, servidor } = crear(sesion);

    expect(pagina.querySelector('.confirmar')?.textContent).toContain('Iniciá sesión para comprar');
    confirmar();

    await vi.waitFor(() => expect(sesion.iniciarSesion).toHaveBeenCalled());
    servidor.expectNone('/api/pedidos');
  });

  it('se puede vaciar', () => {
    const { fixture, pagina, carrito } = crear();

    pagina.querySelector<HTMLButtonElement>('.vaciar')!.click();
    fixture.detectChanges();

    expect(carrito.vacio()).toBe(true);
    expect(pagina.textContent).toContain('Todavía no agregaste productos');
  });
});
