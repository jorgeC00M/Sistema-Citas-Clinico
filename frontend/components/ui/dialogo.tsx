"use client";

import { useEffect, useId, useRef } from "react";

/** Ventana del navegador: Escape la cierra y el foco vuelve a donde estaba. Se muestra mientras existe. */
export function Dialogo({ titulo, alCerrar, children }: { titulo: string; alCerrar: () => void; children: React.ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  const id = useId();
  useEffect(() => {
    const dialogo = ref.current;
    dialogo?.showModal();
    return () => dialogo?.close();
  }, []);
  return (
    <dialog
      ref={ref}
      aria-labelledby={id}
      onCancel={(e) => {
        e.preventDefault();
        alCerrar();
      }}
      className="m-auto w-[calc(100%-2rem)] max-w-md space-y-4 rounded-xl p-5 backdrop:bg-black/40 sm:p-6"
    >
      <h2 id={id} className="text-lg font-semibold">
        {titulo}
      </h2>
      {children}
    </dialog>
  );
}
