import { Injectable, InjectionToken, computed, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK } from '../config';

/** El cliente de keycloak-js. Es un token para que los tests puedan reemplazarlo. */
export const CLIENTE_KEYCLOAK = new InjectionToken<Keycloak>('CLIENTE_KEYCLOAK', {
  factory: () => new Keycloak(KEYCLOAK),
});

/** Lo que la app necesita saber de quien está usando la tienda. */
export interface Usuario {
  nombre: string;
  esAdministrador: boolean;
  esCliente: boolean;
}

/**
 * La sesión del usuario con Keycloak. Al arrancar pregunta en silencio si ya hay una sesión abierta
 * (check-sso), así el catálogo se puede ver sin login y el usuario solo inicia sesión para comprar.
 */
@Injectable({ providedIn: 'root' })
export class Sesion {
  private readonly keycloak = inject(CLIENTE_KEYCLOAK);
  private readonly usuarioActual = signal<Usuario | null>(null);

  readonly usuario = this.usuarioActual.asReadonly();
  readonly iniciada = computed(() => this.usuarioActual() !== null);
  readonly esAdministrador = computed(() => this.usuarioActual()?.esAdministrador ?? false);
  /**
   * Un visitante puede armar el carrito: inicia sesión al confirmar. Con la sesión iniciada, compra
   * solo quien tiene el rol de cliente; la API rechaza el pedido de cualquier otro.
   */
  readonly puedeComprar = computed(() => this.usuarioActual()?.esCliente ?? true);

  /** Si Keycloak no responde, la app arranca igual: el catálogo es público. */
  async iniciar(): Promise<void> {
    try {
      const autenticado = await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        checkLoginIframe: false,
      });
      if (autenticado) {
        this.usuarioActual.set(this.leerUsuario());
      }
    } catch {
      this.usuarioActual.set(null);
    }
  }

  iniciarSesion(volverA = location.href): Promise<void> {
    return this.keycloak.login({ redirectUri: volverA });
  }

  cerrarSesion(): Promise<void> {
    return this.keycloak.logout({ redirectUri: `${location.origin}/` });
  }

  /** Un token vigente para llamar a la API: si vence en menos de 30 segundos, lo renueva antes. */
  async token(): Promise<string | undefined> {
    if (!this.iniciada()) {
      return undefined;
    }
    await this.keycloak.updateToken(30);
    return this.keycloak.token;
  }

  private leerUsuario(): Usuario {
    const datos = this.keycloak.tokenParsed ?? {};
    const roles: string[] = datos.realm_access?.roles ?? [];
    return {
      nombre: (datos['preferred_username'] as string | undefined) ?? 'Cliente',
      esAdministrador: roles.includes('ADMIN'),
      esCliente: roles.includes('CLIENTE'),
    };
  }
}
