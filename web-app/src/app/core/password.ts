import { FormControl, Validators } from '@angular/forms';

export const PASSWORD_HINT = 'De 12 a 72 caracteres. Uma frase é mais fácil de lembrar.';

/** Mesmas regras do servidor. */
export function newPasswordControl(): FormControl<string> {
  return new FormControl('', {
    nonNullable: true,
    validators: [
      Validators.required,
      Validators.pattern(/\S/),
      Validators.minLength(12),
      Validators.maxLength(72),
    ],
  });
}
