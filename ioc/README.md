# Jurnal de studiu — mini-aplicație accesibilă

Aplicație desktop scrisă în Python cu Tkinter și pachetul `tk-uia`. Utilizatorul poate introduce o activitate de studiu, o poate selecta din listă și o poate marca drept finalizată. Mesajele de stare comunică și cazurile de eroare. Fereastra pornește la 700×590 px, poate fi redimensionată între 520×440 și 1000×850 px, iar lista se ajustează între 5 și 12 rânduri. La pornire, focusul merge pe butonul „Adaugă activitatea”, nu pe terminalul din spate sau direct în câmpul de text.

## API de accesibilitate

API-ul ales este **Windows UI Automation (UIA)**, oferit împreună cu API-ul MSAA pentru compatibilitate de către `tk-uia`, puntea Python pentru Tkinter. Tk 8.6 de unul singur poate expune widgeturi Tk cu nume sau roluri incorecte; `tk_uia.enable(root)` îmbunătățește expunerea lor către cititoare de ecran și instrumentele UIA. Aplicația asociază și eticheta câmpului cu intrarea prin `tk_uia.label_for`. (Sursă: [documentația proiectului tk-uia](https://github.com/HuzPro/tk-uia); pentru API-urile Windows: [Microsoft UI Automation](https://learn.microsoft.com/windows/win32/winauto).)

## Rulare

Necesită Python 3, Tkinter și Windows.

```powershell
python -m pip install -r requirements.txt
pythonw run_app.pyw
```

După instalare, `run_app.pyw` poate fi pornit și prin dublu clic. Lansatorul nu creează o fereastră de consolă în spatele aplicației.

## Testare cu Narrator în Windows

1. Pornește Narrator cu `Win+Ctrl+Enter`, apoi deschide setările cu `Win+Ctrl+N`. În setările cursorului Narrator, activează **Show the Narrator cursor** și **Sync the Narrator cursor and system focus**. Cursorul Narrator este chenarul albastru care arată elementul citit/focalizat.
2. Deschide aplicația cu `run_app.pyw`. `Caps Lock+Săgeată dreapta/stânga` mută cursorul Narrator la următorul sau precedentul element; `Tab` mută focusul tastaturii. Sunt două moduri de navigare diferite. Cu cursorul Narrator pe un control al aplicației, `Caps Lock+'` mută și focusul tastaturii pe acel control. Scan mode (`Caps Lock+Space`) este opțional și se poate opri automat la intrarea în câmpul de editare.
3. Folosește `Tab` și `Shift+Tab` ca să te deplasezi între controalele interactive. Verifică anunțarea numelui și rolului fiecărui control și urmărește chenarul albastru.
4. Tastează o activitate și apasă `Enter`. Verifică mesajul „Activitate adăugată” și apariția elementului în listă.
5. Apasă `Tab` până la listă, deplasează-te cu săgețile și verifică anunțarea elementului selectat. Apoi folosește `Tab` până la „Marchează ca finalizată” și `Enter`; verifică mesajul de confirmare.
6. Încearcă să adaugi un câmp gol și să finalizezi fără selecție. Verifică mesajele explicative.
7. Inspectează arborele UI Automation cu Inspect SDK (Inspect.exe) sau Accessibility Insights for Windows. Confirmă că butoanele au nume și tip Button, câmpul are tip Edit și numele „Activitate de studiu”, iar elementele listei se pot selecta.

## Observații pentru evaluare

- Controalele pot fi folosite cu tastatura; nu este necesar mouse-ul.
- Etichetele și textele butoanelor au formulări explicite, iar câmpul este asociat cu eticheta sa în UIA.
- Eticheta „Activități” este asociată direct cu lista în UIA, iar poziția și dimensiunea controalelor urmează fereastra Tk.
- Erorile și confirmările apar într-un text de stare vizibil.
- Verificarea Narrator este manuală; comportamentul trebuie confirmat pe versiunea de Windows, Tcl/Tk și `tk-uia` folosită la demonstrație. Proiectul `tk-uia` notează că validarea sa este făcută pe arborele UIA, iar ieșirea vocală Narrator/NVDA trebuie verificată separat.
