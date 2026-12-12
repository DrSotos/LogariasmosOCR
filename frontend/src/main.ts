import { provideHttpClient } from '@angular/common/http';
import { bootstrapApplication } from '@angular/platform-browser';
import { definePreset } from '@primeuix/themes';
import Aura from '@primeuix/themes/aura';
import { providePrimeNG } from 'primeng/config';
import { BillPage } from './app/bill-page/bill-page';

const preset = definePreset(Aura, {
  semantic: {
    colorScheme: {
      light: {
        primary: { color: '#006b5c', hoverColor: '#005747', activeColor: '#004638' },
        formField: { borderColor: '#cbd6da', placeholderColor: '#677881' }
      },
      dark: {
        primary: { color: '#69dfc3', hoverColor: '#86ecd4', activeColor: '#4bc7aa', contrastColor: '#09231e' },
        formField: { background: '#0e1d23', borderColor: '#506771', placeholderColor: '#99b1ba' }
      }
    },
    focusRing: { width: '2px', color: '#008476', offset: '3px' }
  }
});

bootstrapApplication(BillPage, {
  providers: [
    provideHttpClient(),
    providePrimeNG({
      theme: { preset, options: { darkModeSelector: '.dark' } },
      translation: { aria: { browseFiles: 'Επιλογή αρχείου' } }
    })
  ]
});
