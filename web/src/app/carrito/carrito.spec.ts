import { TestBed } from '@angular/core/testing';
import { MATE, YERBA } from '../../pruebas/datos';
import { Carrito } from './carrito';

describe('Carrito', () => {
  let carrito: Carrito;

  beforeEach(() => {
    sessionStorage.clear();
    carrito = TestBed.inject(Carrito);
  });

  it('suma unidades y calcula el total', () => {
    carrito.agregar(YERBA);
    carrito.agregar(YERBA);

    expect(carrito.cantidadDe(YERBA.id)).toBe(2);
    expect(carrito.unidades()).toBe(2);
    expect(carrito.total()).toBe(9001);
  });

  it('no deja pedir más que el stock del catálogo', () => {
    carrito.cambiar(YERBA, 10);
    expect(carrito.cantidadDe(YERBA.id)).toBe(3);

    carrito.agregar(MATE);
    expect(carrito.cantidadDe(MATE.id)).toBe(0);
  });

  it('saca el producto cuando la cantidad llega a cero', () => {
    carrito.agregar(YERBA);
    carrito.quitar(YERBA);

    expect(carrito.vacio()).toBe(true);
  });

  it('arma los ítems del pedido sin el precio', () => {
    carrito.cambiar(YERBA, 2);

    expect(carrito.items()).toEqual([{ productoId: YERBA.id, cantidad: 2 }]);
  });

  it('sobrevive al ir y volver del login de Keycloak', () => {
    carrito.cambiar(YERBA, 2);
    TestBed.tick();

    TestBed.resetTestingModule();
    const despuesDelLogin = TestBed.inject(Carrito);

    expect(despuesDelLogin.cantidadDe(YERBA.id)).toBe(2);
  });

  it('arranca vacío si lo guardado está roto', () => {
    sessionStorage.setItem('capypedidos.carrito', '{roto');
    TestBed.resetTestingModule();

    expect(TestBed.inject(Carrito).vacio()).toBe(true);
  });
});
