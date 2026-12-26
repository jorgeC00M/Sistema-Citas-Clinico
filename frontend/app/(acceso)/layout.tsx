import { t } from "@/textos/es";

export default function DisenoAcceso({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col justify-center px-4 py-10">
      <p className="text-marca-fuerte mb-6 text-lg font-semibold">{t.producto}</p>
      <div className="border-borde space-y-6 rounded-xl border bg-white p-6 sm:p-8">{children}</div>
    </main>
  );
}
