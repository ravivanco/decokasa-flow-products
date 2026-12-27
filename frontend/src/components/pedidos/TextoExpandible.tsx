import { useLayoutEffect, useRef, useState } from 'react';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

// Clases literales: Tailwind solo genera las que ve escritas.
const CORTE = { 2: 'line-clamp-2', 4: 'line-clamp-4' } as const;

/** Texto largo cortado a unas líneas, con «Ver más / Ver menos» solo si desborda (ADR-0038, reunión del 2026-12-18). */
export function TextoExpandible({ texto, lineas, className }: { texto: string; lineas: keyof typeof CORTE; className?: string }) {
  const parrafo = useRef<HTMLParagraphElement>(null);
  const [abierto, setAbierto] = useState(false);
  const [desborda, setDesborda] = useState(false);

  useLayoutEffect(() => {
    const elemento = parrafo.current;
    if (!elemento || abierto) return;
    const medir = () => setDesborda(elemento.scrollHeight > elemento.clientHeight + 1);
    medir();
    if (typeof ResizeObserver === 'undefined') return;
    const observador = new ResizeObserver(medir);
    observador.observe(elemento);
    return () => observador.disconnect();
  }, [texto, abierto]);

  return (
    <div className="flex flex-col items-start gap-1">
      <p ref={parrafo} className={cn('whitespace-pre-wrap break-words', !abierto && CORTE[lineas], className)}>{texto}</p>
      {(desborda || abierto) && (
        <Button variant="link" size="sm" className="h-auto min-h-0 p-0" aria-expanded={abierto} onClick={() => setAbierto(!abierto)}>
          {abierto ? 'Ver menos' : 'Ver más'}
        </Button>
      )}
    </div>
  );
}
