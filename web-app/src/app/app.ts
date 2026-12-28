import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <a class="skip" href="#conteudo" (click)="main.focus(); $event.preventDefault()"
      >Ir para o conteúdo</a
    >
    <header>
      <a class="brand" routerLink="/lotes">
        <img src="favicon.svg" alt="" width="28" height="28" />
        AgroTrace ESG
      </a>
      <nav aria-label="Principal">
        <a routerLink="/lotes" routerLinkActive="active" ariaCurrentWhenActive="page">Lotes</a>
        <a routerLink="/certificados" routerLinkActive="active" ariaCurrentWhenActive="page"
          >Certificados</a
        >
        <a routerLink="/nfe" routerLinkActive="active" ariaCurrentWhenActive="page">NF-e</a>
      </nav>
    </header>
    <main #main id="conteudo" tabindex="-1"><router-outlet /></main>
  `,
  styles: `
    header {
      display: flex;
      flex-wrap: wrap;
      align-items: stretch;
      gap: 0 2rem;
      padding: 0 1.5rem;
      border-bottom: 1px solid var(--line);
      background: var(--surface);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 0.625rem;
      padding: 0.75rem 0;
      color: var(--ink);
      font-size: 1.0625rem;
      font-weight: 700;
      text-decoration: none;
    }
    nav {
      display: flex;
      gap: 1.5rem;
    }
    nav a {
      display: flex;
      align-items: center;
      min-height: 2.75rem;
      border-block: 2px solid transparent;
      color: var(--ink-soft);
      font-weight: 550;
      text-decoration: none;
    }
    nav a:hover {
      color: var(--ink);
    }
    nav a.active {
      border-bottom-color: var(--soil);
      color: var(--ink);
    }
    main:focus {
      outline: none;
    }
    .skip {
      position: absolute;
      left: -100rem;
    }
    .skip:focus {
      left: 1rem;
      top: 0.5rem;
      padding: 0.5rem;
      background: var(--surface);
    }
  `,
})
export class App {}
