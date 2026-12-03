"""Mini aplicație accesibilă pentru înregistrarea unei sarcini de studiu.

Interfața folosește controale standard Tkinter, expuse de Tk prin suportul
de accesibilitate al controalelor native Windows (MSAA/UI Automation).
"""

import tkinter as tk
from tkinter import ttk
import tk_uia


class StudyTaskApp:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.root.title("Jurnal de studiu")
        self.root.geometry("700x590")
        self.root.minsize(520, 440)
        self.root.maxsize(1000, 850)

        container = ttk.Frame(root, padding=20)
        container.grid(row=0, column=0, sticky="nsew")
        root.columnconfigure(0, weight=1)
        root.rowconfigure(0, weight=1)
        container.columnconfigure(0, weight=1)

        ttk.Label(container, text="Jurnal de studiu", font=("Segoe UI", 16, "bold")).grid(
            row=0, column=0, sticky="w", pady=(0, 8)
        )
        ttk.Label(
            container,
            text="Adaugă o activitate și marcheaz-o ca finalizată.",
            wraplength=380,
        ).grid(row=1, column=0, sticky="w", pady=(0, 16))

        self.task_label = ttk.Label(container, text="Activitate de studiu:")
        self.task_label.grid(row=2, column=0, sticky="w")
        self.task_entry = ttk.Entry(container, width=40)
        self.task_entry.grid(row=3, column=0, sticky="ew", pady=(4, 8))

        self.add_button = ttk.Button(
            container,
            text="Adaugă activitatea",
            command=self.add_task,
            takefocus=True,
        )
        self.add_button.grid(row=4, column=0, sticky="w", pady=(0, 12))

        self.list_label = ttk.Label(container, text="Activități:")
        self.list_label.grid(row=5, column=0, sticky="w")
        list_frame = ttk.Frame(container)
        list_frame.grid(row=6, column=0, sticky="ew", pady=(4, 8))

        self.task_list = tk.Listbox(
            list_frame,
            height=8,
            activestyle="dotbox",
            exportselection=False,
            selectmode=tk.SINGLE,
        )
        scrollbar = ttk.Scrollbar(list_frame, orient=tk.VERTICAL, command=self.task_list.yview)
        self.task_list.configure(yscrollcommand=scrollbar.set)
        self.task_list.grid(row=0, column=0, sticky="ew")
        scrollbar.grid(row=0, column=1, sticky="ns")
        list_frame.columnconfigure(0, weight=1)

        self.complete_button = ttk.Button(
            container, text="Marchează ca finalizată", command=self.complete_task
        )
        self.complete_button.grid(row=7, column=0, sticky="w", pady=(0, 8))

        self.status = tk.StringVar(value="Gata. Introdu o activitate.")
        self.status_label = ttk.Label(container, textvariable=self.status, wraplength=380)
        self.status_label.grid(row=8, column=0, sticky="w", pady=(4, 0))

        # Tk 8.6 nu atribuie corect nume și roluri tuturor controalelor.
        # tk-uia le expune prin MSAA și UI Automation pentru cititoarele de ecran.
        tk_uia.enable(self.root)
        tk_uia.label_for(self.task_label, self.task_entry)
        tk_uia.label_for(self.list_label, self.task_list)

        # Limitează Enter la câmp; un bind pe fereastră ar intercepta și Enter
        # când butonul are focus, împiedicând activarea lui standard.
        self.task_entry.bind("<Return>", self._on_entry_return)
        self.root.bind("<Configure>", self._resize_list, add="+")
        # La pornire, mută focusul din terminalul care poate fi în spatele
        # ferestrei pe un control real din aplicație. Nu folosim câmpul de text,
        # ca Narrator să nu intre direct în modul de editare.
        self.root.after(250, self._focus_initial_control)

    def _focus_initial_control(self) -> None:
        self.root.lift()
        self.root.update_idletasks()
        # Focus the actual child control, not the top-level pane. This is the
        # element that Narrator should announce and whose bounds it should show.
        self.add_button.focus_force()

    def _resize_list(self, event: tk.Event) -> None:
        if event.widget is not self.root:
            return
        rows = max(5, min(12, (event.height - 320) // 24))
        if int(self.task_list.cget("height")) != rows:
            self.task_list.configure(height=rows)

    def _on_entry_return(self, _event: tk.Event) -> str:
        # Enter adaugă activitatea doar când câmpul de text are focus.
        self.add_task()
        return "break"

    def add_task(self) -> None:
        task = self.task_entry.get().strip()
        if not task:
            self.status.set("Eroare: scrie numele activității înainte de a o adăuga.")
            self.task_entry.focus_set()
            return
        self.task_list.insert(tk.END, f"De făcut: {task}")
        self.task_entry.delete(0, tk.END)
        self.status.set(f"Activitate adăugată: {task}.")
        self.task_entry.focus_set()

    def complete_task(self) -> None:
        selection = self.task_list.curselection()
        if not selection:
            self.status.set("Selectează o activitate din listă mai întâi.")
            self.task_list.focus_set()
            return
        index = selection[0]
        current = self.task_list.get(index)
        if current.startswith("Finalizată:"):
            self.status.set(f"Activitatea este deja finalizată: {current.removeprefix('Finalizată: ')}.")
            return
        task = current.removeprefix("De făcut: ")
        self.task_list.delete(index)
        self.task_list.insert(index, f"Finalizată: {task}")
        self.task_list.selection_set(index)
        self.task_list.activate(index)
        self.status.set(f"Activitate finalizată: {task}.")


def main() -> None:
    root = tk.Tk()
    StudyTaskApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()
