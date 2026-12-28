import { TestBed } from '@angular/core/testing';
import { EVENT_DEFINITIONS } from '../core/event-definitions';
import { EventForm, EventSubmission } from './event-form';

describe('EventForm', () => {
  beforeEach(() => localStorage.clear());

  async function render(type: string) {
    const fixture = TestBed.createComponent(EventForm);
    fixture.componentRef.setInput(
      'definition',
      EVENT_DEFINITIONS.find((d) => d.type === type),
    );
    fixture.componentRef.setInput('submitLabel', 'Registrar evento');
    const submissions: EventSubmission[] = [];
    fixture.componentInstance.submitted.subscribe((submission) => submissions.push(submission));
    await fixture.whenStable();
    const element = fixture.nativeElement as HTMLElement;
    const [submit, example] = Array.from(element.querySelectorAll('button'));
    return { fixture, element, submit, example, submissions };
  }

  it('não envia o formulário vazio e aponta os campos', async () => {
    const { fixture, element, submit, submissions } = await render('HarvestRecorded');

    submit.click();
    await fixture.whenStable();

    expect(submissions).toEqual([]);
    expect(element.querySelectorAll('.field-error').length).toBe(3);
  });

  it.each(EVENT_DEFINITIONS.map((d) => d.type))(
    'envia o exemplo de %s com os tipos do contrato',
    async (type) => {
      const { submit, example, submissions } = await render(type);

      example.click();
      submit.click();

      const fields = EVENT_DEFINITIONS.find((d) => d.type === type)!.fields;
      expect(submissions).toEqual([
        {
          actorId: 'Ana Souza',
          payload: Object.fromEntries(fields.map((field) => [field.key, field.example])),
        },
      ]);
    },
  );
});
