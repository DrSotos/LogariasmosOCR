import { Component, inject, input, output, SecurityContext, signal } from '@angular/core';
import { DomSanitizer, SafeUrl } from '@angular/platform-browser';
import { ButtonModule } from 'primeng/button';
import { FileUpload, FileUploadModule } from 'primeng/fileupload';
import { MessageModule } from 'primeng/message';
import { ProgressBarModule } from 'primeng/progressbar';

@Component({
  selector: 'bill-upload',
  imports: [ButtonModule, FileUploadModule, MessageModule, ProgressBarModule],
  templateUrl: './upload.html',
  styleUrl: './upload.css'
})
export class Upload {
  readonly provider = input.required<string>();
  readonly setupMessage = input.required<string>();
  readonly disabled = input.required<boolean>();
  readonly reading = input.required<boolean>();
  readonly file = input.required<File | null>();
  readonly error = input.required<string>();
  readonly selected = output<File>();
  readonly warning = signal('');
  readonly dragging = signal(false);
  private readonly sanitizer = inject(DomSanitizer);

  choose(files: File[], picker: FileUpload) {
    // PrimeNG prepares a preview for every chosen image. We show only the filename.
    for (const file of files as (File & { objectURL?: SafeUrl })[]) {
      if (file.objectURL) URL.revokeObjectURL(this.sanitizer.sanitize(SecurityContext.URL, file.objectURL) ?? '');
    }
    const first = files[0];
    picker.clear();
    if (first) this.select(first);
  }

  drop(event: DragEvent) {
    event.preventDefault();
    this.dragging.set(false);
    const files = event.dataTransfer?.files;
    if (files?.length === 1) this.select(files[0]);
    else this.warning.set('Επιλέξτε ένα μόνο αρχείο.');
  }

  select(file: File) {
    if (this.disabled()) return;
    if (!/\.(pdf|jpe?g|png)$/i.test(file.name) || !file.size || file.size > 10 * 1024 * 1024) {
      this.warning.set('Επιλέξτε μη κενό PDF, JPG ή PNG έως 10 MiB.');
      return;
    }
    this.warning.set('');
    this.selected.emit(file);
  }
}
