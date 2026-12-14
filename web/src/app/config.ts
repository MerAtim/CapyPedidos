/**
 * Dónde está Keycloak y con qué cliente inicia sesión la app. El cliente es público: el login usa
 * authorization code con PKCE, así que en el navegador no se guarda ningún secreto.
 */
export const KEYCLOAK = {
  url: 'http://localhost:8180',
  realm: 'capypedidos',
  clientId: 'capypedidos-web',
};
