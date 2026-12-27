import { type LucideIcon, Undo2Icon, XIcon } from 'lucide-react';
import { useLayoutEffect, useRef, useState } from 'react';
import type { EventoHistorial } from '@/api/pedidos';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';
import { codigoEtapa, formatearFechaHora } from './formato';

// Motivos, comentarios y descripciones largos (pedido del cliente tras la reunión del 2026-12-18): el texto llega como
// párrafo corrido con «1.», «2.» y viñetas «- » en la misma línea. Aquí solo se ordena para leerlo; el texto no cambia.

export interface Punto {
  marca: string;
  texto: string;
  subpuntos: string[];
}

export interface TextoPartido {
  intro: string;
  puntos: Punto[];
}

const LINEA_MARCADA = /^(\d{1,2}[.)]|[-•])\s+/;
// Solo guion o punto medio rodeados de espacios: la raya «–» de los títulos («DEVOLUCIÓN – PEDIDO…») no es viñeta.
const VINETA = /\s+[-•]\s+(?=\S)/;

function conSubpuntos(marca: string, texto: string): Punto {
  const [principal = '', ...resto] = texto.split(VINETA);
  return {
    marca: marca === '-' ? '•' : marca,
    texto: principal.trim(),
    subpuntos: resto.map((s) => s.trim()).filter(Boolean),
  };
}

/**
 * Parte un texto en introducción y puntos. Los números en línea solo cuentan si van seguidos desde el 1 (1., 2., 3.…),
 * para que una fecha o una cantidad suelta no se tome por un punto. Con menos de dos puntos, todo es introducción.
 */
export function partirTexto(texto: string): TextoPartido {
  const limpio = texto.trim();
  const lineas = limpio.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);

  if (lineas.filter((l) => LINEA_MARCADA.test(l)).length >= 2) {
    const intro: string[] = [];
    const puntos: Punto[] = [];
    for (const linea of lineas) {
      const marca = LINEA_MARCADA.exec(linea);
      const ultimo = puntos.at(-1);
      if (marca) puntos.push(conSubpuntos(marca[1], linea.slice(marca[0].length)));
      else if (ultimo) ultimo.texto = `${ultimo.texto} ${linea}`;
      else intro.push(linea);
    }
    return { intro: intro.join('\n'), puntos };
  }

  const cortes: { desde: number; texto: number; marca: string }[] = [];
  let esperado = 1;
  for (const m of limpio.matchAll(/(^|\s)(\d{1,2})([.)])\s+/g)) {
    if (Number(m[2]) !== esperado) continue;
    const indice = m.index ?? 0;
    cortes.push({ desde: indice + m[1].length, texto: indice + m[0].length, marca: `${m[2]}${m[3]}` });
    esperado++;
  }
  if (cortes.length >= 2) {
    return {
      intro: limpio.slice(0, cortes[0].desde).trim(),
      puntos: cortes.map((c, i) => conSubpuntos(c.marca, limpio.slice(c.texto, cortes[i + 1]?.desde ?? limpio.length))),
    };
  }

  const partes = limpio.split(VINETA);
  if (partes.length >= 3) {
    return { intro: partes[0].trim(), puntos: partes.slice(1).map((t) => ({ marca: '•', texto: t.trim(), subpuntos: [] })) };
  }
  return { intro: limpio, puntos: [] };
}

// Alto de 3 líneas de text-sm con leading-6 (24 px cada una). Clase literal: Tailwind solo genera lo que ve escrito.
const TRES_LINEAS = 'max-h-18 overflow-hidden';

/**
 * Texto ordenado en párrafo o lista. Con `recortar`, muestra unas 3 líneas y «Ver más / Ver menos» solo si hay más.
 */
export function TextoOrdenado({ texto, recortar = true, className }: { texto: string; recortar?: boolean; className?: string }) {
  const caja = useRef<HTMLDivElement>(null);
  const [abierto, setAbierto] = useState(false);
  const [desborda, setDesborda] = useState(false);
  const { intro, puntos } = partirTexto(texto);
  const cerrado = recortar && !abierto;

  useLayoutEffect(() => {
    const elemento = caja.current;
    if (!elemento || !cerrado) return;
    const medir = () => setDesborda(elemento.scrollHeight > elemento.clientHeight + 1);
    medir();
    if (typeof ResizeObserver === 'undefined') return;
    const observador = new ResizeObserver(medir);
    observador.observe(elemento);
    return () => observador.disconnect();
  }, [texto, cerrado]);

  return (
    <div className="flex flex-col items-start gap-1">
      <div ref={caja} className={cn('flex max-w-prose flex-col gap-2 text-sm leading-6 break-words text-foreground', cerrado && TRES_LINEAS, className)}>
        {intro && <p className="whitespace-pre-wrap">{intro}</p>}
        {puntos.length > 0 && (
          <ol className="flex flex-col gap-2">
            {puntos.map((punto, i) => (
              <li key={i} className="flex gap-2">
                <span aria-hidden="true" className="min-w-5 shrink-0 font-semibold tabular-nums">{punto.marca}</span>
                <div className="flex min-w-0 flex-col gap-1">
                  {punto.texto && <span>{punto.texto}</span>}
                  {punto.subpuntos.length > 0 && (
                    <ul className="flex list-disc flex-col gap-1 pl-4 marker:text-muted-foreground">
                      {punto.subpuntos.map((sub, j) => <li key={j}>{sub}</li>)}
                    </ul>
                  )}
                </div>
              </li>
            ))}
          </ol>
        )}
      </div>
      {recortar && (desborda || abierto) && (
        <Button variant="link" size="sm" className="px-0" aria-expanded={abierto} onClick={() => setAbierto(!abierto)}>
          {abierto ? 'Ver menos' : 'Ver más'}
        </Button>
      )}
    </div>
  );
}

const TONO = {
  aviso: { borde: 'border-l-estado-aviso', texto: 'text-estado-aviso' },
  vencido: { borde: 'border-l-estado-vencido', texto: 'text-estado-vencido' },
  neutro: { borde: 'border-l-border', texto: 'text-foreground' },
} as const;

interface Props {
  /** «Devolución», «Rechazo», «Demora reportada»…: va escrito siempre, el color solo acompaña. */
  tipo: string;
  icono: LucideIcon;
  texto: string;
  autor?: string | null;
  fecha?: string | null;
  /** Línea opcional bajo el título, p. ej. «Vuelve a A2». */
  detalle?: string;
  tono?: keyof typeof TONO;
  recortar?: boolean;
  id?: string;
}

/** Motivo con tipo, autor y fecha arriba y el texto ordenado debajo. Un solo bloque por motivo en cada panel. */
export function MotivoDestacado({ tipo, icono: Icono, texto, autor, fecha, detalle, tono = 'aviso', recortar = true, id }: Props) {
  const estilo = TONO[tono];
  return (
    <section id={id} aria-label={tipo} className={cn('flex scroll-mt-4 flex-col gap-2 rounded-md border border-l-4 bg-card px-4 py-3', estilo.borde)}>
      <header className="flex flex-col gap-0.5">
        <h3 className={cn('flex items-center gap-2 text-sm font-semibold', estilo.texto)}>
          <Icono aria-hidden="true" className="size-4 shrink-0" />
          {tipo}
        </h3>
        {(autor || fecha) && (
          <p className="text-sm text-foreground">
            {autor}
            {autor && fecha ? ' · ' : ''}
            {fecha && <time dateTime={fecha} className="tabular-nums">{formatearFechaHora(fecha)}</time>}
          </p>
        )}
        {detalle && <p className="text-sm text-foreground">{detalle}</p>}
      </header>
      <TextoOrdenado texto={texto} recortar={recortar} />
    </section>
  );
}

const MOTIVO: Partial<Record<EventoHistorial['tipo'], { tipo: string; icono: LucideIcon; tono: 'aviso' | 'vencido' }>> = {
  PEDIDO_DEVUELTO: { tipo: 'Devolución', icono: Undo2Icon, tono: 'aviso' },
  ETAPA_RECHAZADA: { tipo: 'Rechazo', icono: XIcon, tono: 'vencido' },
};

/** Motivo de una devolución o un rechazo del historial (panel de la etapa y diálogo «Ver motivo»). */
export function MotivoDeEvento({ evento, tipoFlujo, recortar = true }: { evento: EventoHistorial; tipoFlujo: string; recortar?: boolean }) {
  const motivo = MOTIVO[evento.tipo];
  if (!motivo || !evento.observacion) return null;
  const clase = evento.detalle?.motivoDevolucion === 'ERROR' ? ' por error' : evento.detalle?.motivoDevolucion === 'PRODUCTO_NUEVO' ? ' por producto nuevo' : '';
  const destino = evento.detalle?.etapaDestino;
  return (
    <MotivoDestacado
      tipo={`${motivo.tipo}${clase} · ${codigoEtapa(tipoFlujo, evento.etapa)}`}
      icono={motivo.icono}
      tono={motivo.tono}
      autor={evento.usuario?.nombre ?? 'Sistema'}
      fecha={evento.fecha}
      detalle={destino != null ? `Vuelve a ${codigoEtapa(tipoFlujo, destino)}` : undefined}
      texto={evento.observacion}
      recortar={recortar}
    />
  );
}
