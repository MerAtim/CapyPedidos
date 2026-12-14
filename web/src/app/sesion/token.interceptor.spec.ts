import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CLARA, sesionDePrueba } from '../../pruebas/datos';
import { Sesion } from './sesion';
import { tokenInterceptor } from './token.interceptor';

function preparar(sesion: ReturnType<typeof sesionDePrueba>) {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(withInterceptors([tokenInterceptor])),
      provideHttpClientTesting(),
      { provide: Sesion, useValue: sesion },
    ],
  });
  return { http: TestBed.inject(HttpClient), servidor: TestBed.inject(HttpTestingController) };
}

describe('tokenInterceptor', () => {
  it('agrega el encabezado Authorization', async () => {
    const { http, servidor } = preparar(sesionDePrueba(CLARA));

    http.get('/api/pedidos').subscribe();
    const peticion = await vi.waitFor(() => servidor.expectOne('/api/pedidos'));

    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-de-prueba');
  });

  it('sin sesión, la llamada sale sin token', async () => {
    const { http, servidor } = preparar(sesionDePrueba(null));

    http.get('/api/productos').subscribe();
    const peticion = await vi.waitFor(() => servidor.expectOne('/api/productos'));

    expect(peticion.request.headers.has('Authorization')).toBe(false);
  });

  it('no le manda el token a otros sitios', () => {
    const sesion = sesionDePrueba(CLARA);
    const { http, servidor } = preparar(sesion);

    http.get('https://otro-sitio.example/datos').subscribe();
    const peticion = servidor.expectOne('https://otro-sitio.example/datos');

    expect(peticion.request.headers.has('Authorization')).toBe(false);
    expect(sesion.token).not.toHaveBeenCalled();
  });
});
