import { Component, computed, inject, input, output, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { Actor } from '../core/actor';
import { EventDefinition, EventField } from '../core/event-definitions';
import { EventPayload, PayloadValue } from '../core/models';

export interface EventSubmission {
  actorId: string;
  payload: EventPayload;
}

/** Formulário gerado a partir da definição do evento. */
@Component({
  selector: 'app-event-form',
  imports: [ReactiveFormsModule],
  template: `
    <form [formGroup]="form()" (ngSubmit)="submit()">
      <div class="form-grid">
        @for (field of definition().fields; track field.key) {
          @if (field.type === 'boolean') {
            <div class="field wide">
              <label class="check">
                <input type="checkbox" [formControlName]="field.key" />
                {{ field.label }}
              </label>
            </div>
          } @else {
            <div class="field" [class.wide]="!!field.pattern">
              <label [for]="field.key"
                >{{ field.label }}{{ field.optional ? ' (opcional)' : '' }}</label
              >
              <input
                [id]="field.key"
                [type]="field.type"
                [formControlName]="field.key"
                [attr.max]="field.type === 'date' && !field.allowFuture ? today : null"
                [attr.step]="field.type === 'number' ? 'any' : null"
                [attr.aria-describedby]="field.key + '-help'"
              />
              @if (invalid(field.key)) {
                <small class="field-error" [id]="field.key + '-help'">{{ problem(field) }}</small>
              } @else if (field.hint) {
                <small [id]="field.key + '-help'">{{ field.hint }}</small>
              }
            </div>
          }
        }
        <div class="field wide">
          <label for="actorId">Responsável pelo registro</label>
          <input
            id="actorId"
            formControlName="actorId"
            autocomplete="name"
            aria-describedby="actorId-help"
          />
          @if (invalid('actorId')) {
            <small class="field-error" id="actorId-help">Informe quem está registrando.</small>
          } @else {
            <small id="actorId-help">Fica gravado na trilha, junto com a data e a hora.</small>
          }
        </div>
      </div>
      <div class="actions">
        <button class="button" [disabled]="busy()">
          {{ busy() ? 'Gravando…' : submitLabel() }}
        </button>
        <button class="button secondary" type="button" [disabled]="busy()" (click)="fillExample()">
          Preencher com exemplo
        </button>
      </div>
    </form>
  `,
})
export class EventForm {
  private readonly actor = inject(Actor);

  readonly definition = input.required<EventDefinition>();
  readonly submitLabel = input.required<string>();
  readonly busy = input(false);
  readonly submitted = output<EventSubmission>();

  protected readonly today = new Date().toLocaleDateString('en-CA');
  protected readonly form = computed(() => this.buildForm(this.definition()));

  protected invalid(key: string): boolean {
    const control = this.form().controls[key];
    return control.touched && control.invalid;
  }

  protected problem(field: EventField): string {
    return this.form().controls[field.key].hasError('required')
      ? 'Preencha este campo.'
      : field.type === 'number'
        ? 'Use um número maior que zero.'
        : `Formato inválido. ${field.hint ?? ''}`;
  }

  protected fillExample(): void {
    const values = Object.fromEntries(
      this.definition().fields.map((field) => [field.key, field.example]),
    );
    this.form().patchValue({ ...values, actorId: this.actor.name() || 'Ana Souza' });
  }

  protected submit(): void {
    const form = this.form();
    if (form.invalid) {
      form.markAllAsTouched();
      return;
    }
    const { actorId, ...values } = form.getRawValue();
    const name = String(actorId).trim();
    this.actor.remember(name);
    const payload = Object.fromEntries(
      Object.entries(values).map(([key, value]) => [key, value === '' ? null : value]),
    );
    this.submitted.emit({ actorId: name, payload });
  }

  private buildForm(
    definition: EventDefinition,
  ): FormGroup<Record<string, FormControl<PayloadValue>>> {
    const controls: Record<string, FormControl<PayloadValue>> = {
      actorId: new FormControl<PayloadValue>(untracked(this.actor.name), [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.maxLength(100),
      ]),
    };
    for (const field of definition.fields) {
      const initial = field.type === 'boolean' ? false : field.type === 'number' ? null : '';
      controls[field.key] = new FormControl<PayloadValue>(initial, this.validators(field));
    }
    return new FormGroup(controls);
  }

  private validators(field: EventField) {
    const validators = field.optional || field.type === 'boolean' ? [] : [Validators.required];
    if (field.type === 'text' && !field.optional)
      validators.push(Validators.pattern(field.pattern ?? /\S/));
    if (field.type === 'number') validators.push(Validators.min(0.0001));
    if (field.maxLength) validators.push(Validators.maxLength(field.maxLength));
    return validators;
  }
}
