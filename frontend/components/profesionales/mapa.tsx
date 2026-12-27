"use client";

import "leaflet/dist/leaflet.css";
import type { Map, Marker } from "leaflet";
import { useEffect, useRef } from "react";
import { t } from "@/textos/es";

export type Punto = { lat: number; lng: number };

/** Mapa de OpenStreetMap para marcar un lugar con un toque. Solo se descarga cuando alguien lo abre. */
export function Mapa({ punto, centro, alMarcar }: { punto: Punto | null; centro: Punto; alMarcar: (p: Punto) => void }) {
  const caja = useRef<HTMLDivElement>(null);
  const mapa = useRef<Map>(null);
  const marca = useRef<Marker>(null);
  const alMarcarActual = useRef(alMarcar);
  const inicio = useRef(punto ?? centro);
  const cerca = useRef(punto ? 17 : 13);
  useEffect(() => {
    alMarcarActual.current = alMarcar;
  });

  useEffect(() => {
    let vigente = true;
    void import("leaflet").then((L) => {
      if (!vigente || !caja.current) return;
      const m = L.map(caja.current).setView(inicio.current, cerca.current);
      L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
        maxZoom: 19,
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
      }).addTo(m);
      const icono = L.divIcon({ className: "", html: '<span class="marca-mapa"></span>', iconSize: [28, 28], iconAnchor: [14, 28] });
      const poner = (p: Punto) => {
        if (marca.current) marca.current.setLatLng(p);
        else marca.current = L.marker(p, { icon: icono, alt: t.sedes.marcado }).addTo(m);
      };
      if (cerca.current === 17) poner(inicio.current);
      m.on("click", (e) => {
        const p = { lat: e.latlng.lat, lng: e.latlng.lng };
        poner(p);
        alMarcarActual.current(p);
      });
      mapa.current = m;
    });
    return () => {
      vigente = false;
      mapa.current?.remove();
      mapa.current = null;
      marca.current = null;
    };
  }, []);

  return <div ref={caja} role="application" aria-label={t.sedes.mapa} className="border-borde isolate h-72 w-full rounded-lg border" />;
}
