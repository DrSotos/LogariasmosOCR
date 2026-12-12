import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import type { Bill, Extraction } from './bill';

@Injectable({ providedIn: 'root' })
export class BillApi {
  private readonly http = inject(HttpClient);

  settings() {
    return this.http.get<{ provider: string; configured: boolean }>('/api/extract', { timeout: 10000 });
  }

  extract(file: File, provider: string) {
    // The endpoint inspects bytes directly and never needs the local filename.
    return this.http.post<Extraction>('/api/extract', file, {
      headers: { 'Content-Type': 'application/octet-stream', 'X-Expected-Provider': provider },
      timeout: 180_000
    });
  }

  submit(bill: Bill) {
    return this.http.post<{ message: string }>('/api/submit', bill, { timeout: 20_000 });
  }
}
