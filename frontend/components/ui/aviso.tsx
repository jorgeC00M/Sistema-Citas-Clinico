export function AvisoError({ children }: { children: React.ReactNode }) {
  return (
    <p role="alert" className="border-error/30 bg-error-suave text-error rounded-lg border px-3 py-2.5 text-sm">
      {children}
    </p>
  );
}
