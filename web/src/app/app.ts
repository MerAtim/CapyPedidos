import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Carrito } from './carrito/carrito';
import { PanelCarrito } from './carrito/panel-carrito';
import { Sesion } from './sesion/sesion';
import { PreferenciaDeTema, Tema } from './tema/tema';

@Component({
  selector: 'app-root',
  imports: [
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatBadgeModule,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatSidenavModule,
    MatToolbarModule,
    PanelCarrito,
  ],
  templateUrl: './app.html',
  styleUrl: './app.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  protected readonly sesion = inject(Sesion);
  protected readonly carrito = inject(Carrito);
  protected readonly tema = inject(Tema);

  protected readonly opcionesDeTema: { valor: PreferenciaDeTema; texto: string; icono: string }[] =
    [
      { valor: 'claro', texto: 'Claro', icono: 'light_mode' },
      { valor: 'oscuro', texto: 'Oscuro', icono: 'dark_mode' },
      { valor: 'sistema', texto: 'Según el sistema', icono: 'contrast' },
    ];
}
