import { Component, computed, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, fromEvent, of, startWith, switchMap } from 'rxjs';
import { ButtonModule } from 'primeng/button';
import { MessageModule } from 'primeng/message';
import { BillApi } from '../bill-api';
import { Bill, Extraction } from '../bill';
import { ReviewForm } from '../review-form/review-form';
import { Upload } from '../upload/upload';

@Component({
  selector: 'bill-page',
  imports: [Upload, ReviewForm, ButtonModule, MessageModule],
  templateUrl: './bill-page.html',
  styleUrl: './bill-page.css'
})
export class BillPage {
  readonly dark = signal(false);
  private readonly api = inject(BillApi);
  private readonly review = viewChild(ReviewForm);
  readonly reading = signal(false);
  readonly submitting = signal(false);
  readonly busy = computed(() => this.reading() || this.submitting());
  readonly file = signal<File | null>(null);
  readonly suggestion = signal<Extraction | null>(null);
  readonly readError = signal('');
  readonly submitError = signal('');
  readonly confirmation = signal('');

  readonly destination = signal('');
  readonly setupMessage = signal('Έλεγχος διαθεσιμότητας…');

  constructor() {
    try {
      this.dark.set(localStorage.getItem('bill-theme') === 'dark');
    } catch { /* Storage may be disabled. */ }
    document.documentElement.classList.toggle('dark', this.dark());

    // A tab may outlive a launcher restart. Refresh the destination without resetting edits.
    fromEvent(window, 'focus').pipe(
      startWith(null),
      switchMap(() => this.api.settings().pipe(catchError(() => of(null)))),
      takeUntilDestroyed()
    ).subscribe(settings => {
      this.destination.set(settings?.configured ? settings.provider : '');
      this.setupMessage.set(settings
        ? 'Δεν έχει ρυθμιστεί κλειδί για ' + settings.provider
          + '. Αποθηκεύστε το .env και εκτελέστε ξανά το start.cmd.'
        : 'Η υπηρεσία ανάγνωσης δεν είναι διαθέσιμη. Ανανεώστε τη σελίδα.');
    });
  }

  toggleTheme() {
    this.dark.set(document.documentElement.classList.toggle('dark'));
    try {
      localStorage.setItem('bill-theme', this.dark() ? 'dark' : 'light');
    } catch { /* The theme still works for this page. */ }
  }

  extract(file: File) {
    if (this.busy() || !this.destination()) return;
    if (this.review()?.edited() && !confirm('Η νέα ανάγνωση θα αντικαταστήσει τις αλλαγές σας. Συνέχεια;')) return;
    this.file.set(file);
    this.readError.set('');
    this.submitError.set('');
    this.reading.set(true);
    // Reset on replacement to prevent mixing two accounts after a failed read.
    this.suggestion.set(null);
    this.review()?.reset();
    this.api.extract(file, this.destination()).subscribe({
      next: result => {
        this.suggestion.set(result);
        this.reading.set(false);
      },
      error: error => {
        this.readError.set(error.error?.message || 'Η ανάγνωση απέτυχε. Δοκιμάστε ξανά ή συμπληρώστε τα πεδία.');
        this.reading.set(false);
      }
    });
  }

  submit(bill: Bill) {
    if (this.busy() || this.confirmation()) return;
    this.submitting.set(true);
    this.submitError.set('');
    this.api.submit(bill).subscribe({
      next: response => {
        this.confirmation.set(response.message);
        this.file.set(null);
        this.suggestion.set(null);
        this.readError.set('');
        this.submitting.set(false);
      },
      error: error => {
        this.submitError.set(error.error?.message || 'Η υποβολή απέτυχε. Ελέγξτε τη σύνδεσή σας και δοκιμάστε ξανά.');
        this.submitting.set(false);
      }
    });
  }
}
