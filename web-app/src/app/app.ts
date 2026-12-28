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
      <div class="bar">
        <a class="brand" routerLink="/lotes">
          <img src="favicon.svg" alt="" width="24" height="24" />
          AgroTrace ESG
        </a>
        <nav aria-label="Principal">
          <a routerLink="/lotes" routerLinkActive="active" ariaCurrentWhenActive="page">Lotes</a>
          <a routerLink="/certificados" routerLinkActive="active" ariaCurrentWhenActive="page"
            >Certificados</a
          >
          <a routerLink="/nfe" routerLinkActive="active" ariaCurrentWhenActive="page">NF-e</a>
        </nav>
      </div>
    </header>
    <main #main id="conteudo" tabindex="-1"><router-outlet /></main>
  `,
  styles: `
    header {
      border-bottom: 1px solid var(--line);
    }
    .bar {
      display: flex;
      flex-wrap: wrap;
      align-items: stretch;
      gap: 0 2.5rem;
      max-width: 80rem;
      margin: 0 auto;
      padding: 0 1.5rem;
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      padding: 0.75rem 0;
      color: var(--ink);
      font-size: 1.125rem;
      font-stretch: 82%;
      font-weight: 600;
      text-decoration: none;
    }
    nav {
      display: flex;
      gap: 1.5rem;
    }
    nav a {
      display: flex;
      align-items: center;
      min-height: 3.5rem;
      border-block: 2px solid transparent;
      color: var(--ink-soft);
      font-weight: 400;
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
      background: var(--page);
    }
  `,
})
export class App {}
