import { Component, effect, inject, input, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { Bill, Extraction } from '../bill';

const textRules = [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)];

@Component({
  selector: 'bill-review-form',
  imports: [ButtonModule, InputTextModule, ReactiveFormsModule],
  templateUrl: './review-form.html',
  styleUrl: './review-form.css'
})
export class ReviewForm {
  readonly suggestion = input.required<Extraction | null>();
  readonly submitting = input.required<boolean>();
  readonly disabled = input.required<boolean>();
  readonly reviewed = output<Bill>();
  readonly form = inject(NonNullableFormBuilder).group({
    full_name: ['', textRules],
    street_address: ['', textRules],
    postal_code: ['', [...textRules, Validators.pattern(/^\d{3} ?\d{2}$/)]],
    city_or_area: ['', textRules],
    supply_number: ['', [...textRules, Validators.pattern(/^\d(?:[ -]?\d){7,13}$/)]]
  });
  readonly fields = [
    { key: 'full_name', label: 'Ονοματεπώνυμο κατόχου', hint: 'Όνομα και επώνυμο' },
    { key: 'street_address', label: 'Διεύθυνση παροχής', hint: 'Οδός και αριθμός' },
    { key: 'postal_code', label: 'Τ.Κ.', hint: '5 ψηφία' },
    { key: 'city_or_area', label: 'Πόλη / Περιοχή', hint: 'Περιοχή παροχής' },
    { key: 'supply_number', label: 'Αριθμός παροχής', hint: '8 έως 14 ψηφία' }
  ] as const;

  constructor() {
    // Update suggestions only when a new result arrives, never on a submit retry.
    effect(() => {
      const result = this.suggestion();
      if (result) {
        this.reset();
        for (const { key } of this.fields) this.form.controls[key].setValue(result[key] ?? '');
      }
    });
  }

  reset() { this.form.reset(); }
  edited() { return this.form.dirty; }

  send() {
    if (this.disabled()) return;
    for (const control of Object.values(this.form.controls)) control.setValue(control.value.trim());
    this.form.markAllAsTouched();
    if (this.form.valid) this.reviewed.emit(this.form.getRawValue());
  }
}
