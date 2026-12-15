import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ADMIN, CLARA, YERBA, sesionDePrueba } from '../pruebas/datos';
import { App } from './app';
import { Carrito } from './carrito/carrito';
import { Sesion } from './sesion/sesion';

function crear(sesion: ReturnType<typeof sesionDePrueba>) {
  TestBed.configureTestingModule({
    imports: [App],
    providers: [
      provideRouter([]),
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: Sesion, useValue: sesion },
    ],
  });
  const fixture = TestBed.createComponent(App);
  fixture.detectChanges();
  return fixture.nativeElement as HTMLElement;
}

describe('App', () => {
  beforeEach(() => sessionStorage.clear());

  it('sin sesión ofrece iniciarla', () => {
    const sesion = sesionDePrueba(null);
    const pagina = crear(sesion);

    const boton = [...pagina.querySelectorAll('button')].find((b) =>
      b.textContent?.includes('Iniciar sesión'),
    );
    boton?.click();

    expect(sesion.iniciarSesion).toHaveBeenCalled();
  });

  it('con sesión muestra el usuario y sus pedidos', () => {
    const pagina = crear(sesionDePrueba(CLARA));

    expect(pagina.textContent).toContain('clara');
    expect(pagina.textContent).toContain('Mis pedidos');
    expect(pagina.textContent).not.toContain('Iniciar sesión');
  });

  it('un administrador ve todos los pedidos', () => {
    const pagina = crear(sesionDePrueba(ADMIN));

    expect(pagina.querySelector('nav')?.textContent).toContain('Pedidos');
    expect(pagina.querySelector('nav')?.textContent).not.toContain('Mis pedidos');
  });

  it('un administrador no tiene carrito: no compra con esa cuenta', () => {
    const pagina = crear(sesionDePrueba(ADMIN));

    expect(pagina.querySelector('[aria-label="Abrir el carrito"]')).toBeNull();
  });

  it('el carrito muestra cuántas unidades lleva', () => {
    const pagina = crear(sesionDePrueba(null));
    TestBed.inject(Carrito).cambiar(YERBA, 2);
    TestBed.tick();

    expect(pagina.querySelector('.mat-badge-content')?.textContent).toBe('2');
  });
});
