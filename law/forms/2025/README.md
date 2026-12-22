# Official tax forms 2025

The Formular-Management-System of the federal finance administration publishes these forms.
They were downloaded on 10.11.2026 from https://www.formulare-bfinv.de, under Steuerformulare >
Einkommensteuer > Einkommensteuer 2025.

| File | Form | Mark |
|---|---|---|
| `hauptvordruck-est-1-a-2025.pdf` | 005 - Hauptvordruck ESt 1 A (2025) | 2025ESt1A011NET and 2025ESt1A012NET, September 2025 |
| `anlage-n-2025.pdf` | 055 - Anlage N (2025) | 2025AnlN031NET to 2025AnlN034NET, Oktober 2025 |
| `anlage-vorsorgeaufwand-2025.pdf` | 083 - Anlage Vorsorgeaufwand (2025) | 2025AnlVor241NET to 2025AnlVor243NET, Oktober 2025 |
| `anlage-haushaltsnahe-aufwendungen-2025.pdf` | 014 - Anlage Haushaltsnahe Aufwendungen (2025) | 2025Anl35a381NET, September 2025 |
| `anlage-kind-2025.pdf` | 045 - Anlage Kind (2025), Formular-ID 034025_25, downloaded on 21.12.2026 | 2025AnlKind021NET to 2025AnlKind024NET, September 2025 |
| `anlage-sonderausgaben-2025.pdf` | 013 - Anlage Sonderausgaben (2025), Formular-ID 035006_25, downloaded on 21.12.2026 | 2025AnlSonderausgaben401NET and 2025AnlSonderausgaben402NET, September 2025 |
| `anlage-aussergewoehnliche-belastungen-2025.pdf` | 012 - Anlage Außergewöhnliche Belastungen (2025), Formular-ID 035007_25, downloaded on 21.12.2026 | 2025Anl-agB391NET and 2025Anl-agB392NET, September 2025 |

## Lines that the wage tax certificate fills

The certificate is the sample "Ausdruck der elektronischen Lohnsteuerbescheinigung für 2025",
print mark 2.25, from the notice of the BMF of 20.02.2025, IV C 5 - S 2533/00123/006, BStBl I
2025, 650. It replaced the sample of 24.09.2024 (BStBl I 2024, 1262). The only change is line 30,
which the app does not read. The owner read the sample and checked the lines that the app uses.

- Anlage N line 51 takes Nr. 17 and Nr. 18 of the certificate in two boxes: 290 for amounts
  that the employer paid tax-free, and 295 for amounts that the employer taxed at a flat rate.
  The two lines are not added.
- Anlage N line 20 takes Nr. 15 of the certificate. Nr. 15a, the short-time allowance within
  Nr. 15, is not taken.
- Anlage Vorsorgeaufwand line 4 takes the employee share of Nr. 23 a/b in one box (300).
- Anlage Vorsorgeaufwand line 9 takes the employer share of Nr. 22 a/b in one box (304).

## Changes from 2022 that the app follows

- Anlage N line 58 (box 335) counts the days of § 4(5) sentence 1 no. 6c sentence 1 EStG: work
  mostly at home, with no visit to the first place of work. Line 59 (box 336) counts the days of
  sentence 2, for a person with no other permanent place of work. The app has a field for line 58
  only, and its help text names line 59.
- Anlage N lines 31 to 33 split the distance by the means of transport. The app shows its
  transport field on line 31.
