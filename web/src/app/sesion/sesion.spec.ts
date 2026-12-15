import { TestBed } from '@angular/core/testing';
import { CLIENTE_KEYCLOAK, Sesion } from './sesion';

function keycloakDePrueba(cambios: Record<string, unknown> = {}) {
  return {
    init: vi.fn().mockResolvedValue(true),
    login: vi.fn().mockResolvedValue(undefined),
    logout: vi.fn().mockResolvedValue(undefined),
    updateToken: vi.fn().mockResolvedValue(false),
    token: 'token-vigente',
    tokenParsed: { preferred_username: 'clara', realm_access: { roles: ['CLIENTE'] } },
    ...cambios,
  };
}

function crear(keycloak = keycloakDePrueba()) {
  TestBed.configureTestingModule({
    providers: [{ provide: CLIENTE_KEYCLOAK, useValue: keycloak }],
  });
  return { sesion: TestBed.inject(Sesion), keycloak };
}

describe('Sesion', () => {
  it('pregunta en silencio si ya hay una sesión, con PKCE', async () => {
    const { sesion, keycloak } = crear();

    await sesion.iniciar();

    expect(keycloak.init).toHaveBeenCalledWith(
      expect.objectContaining({ onLoad: 'check-sso', pkceMethod: 'S256' }),
    );
    expect(sesion.usuario()).toEqual({ nombre: 'clara', esAdministrador: false, esCliente: true });
    expect(sesion.puedeComprar()).toBe(true);
    expect(sesion.iniciada()).toBe(true);
  });

  it('reconoce al administrador por el rol del realm', async () => {
    const { sesion } = crear(
      keycloakDePrueba({
        tokenParsed: { preferred_username: 'admin', realm_access: { roles: ['ADMIN'] } },
      }),
    );

    await sesion.iniciar();

    expect(sesion.esAdministrador()).toBe(true);
    expect(sesion.puedeComprar()).toBe(false);
  });

  it('un visitante puede armar el carrito: inicia sesión al confirmar', async () => {
    const { sesion } = crear(keycloakDePrueba({ init: vi.fn().mockResolvedValue(false) }));

    await sesion.iniciar();

    expect(sesion.puedeComprar()).toBe(true);
  });

  it('sin sesión abierta, sigue como visitante', async () => {
    const { sesion } = crear(keycloakDePrueba({ init: vi.fn().mockResolvedValue(false) }));

    await sesion.iniciar();

    expect(sesion.iniciada()).toBe(false);
    expect(await sesion.token()).toBeUndefined();
  });

  it('si Keycloak no responde, la app arranca igual', async () => {
    const { sesion } = crear(
      keycloakDePrueba({ init: vi.fn().mockRejectedValue(new Error('caído')) }),
    );

    await expect(sesion.iniciar()).resolves.toBeUndefined();
    expect(sesion.iniciada()).toBe(false);
  });

  it('renueva el token si está por vencer antes de usarlo', async () => {
    const { sesion, keycloak } = crear();
    await sesion.iniciar();

    expect(await sesion.token()).toBe('token-vigente');
    expect(keycloak.updateToken).toHaveBeenCalledWith(30);
  });

  it('inicia y cierra la sesión en Keycloak', async () => {
    const { sesion, keycloak } = crear();

    await sesion.iniciarSesion('http://localhost:4200/pedidos');
    await sesion.cerrarSesion();

    expect(keycloak.login).toHaveBeenCalledWith({ redirectUri: 'http://localhost:4200/pedidos' });
    expect(keycloak.logout).toHaveBeenCalledWith({ redirectUri: `${location.origin}/` });
  });
});
