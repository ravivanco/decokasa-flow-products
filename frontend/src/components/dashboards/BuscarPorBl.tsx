import { CalendarRangeIcon, ChevronDownIcon, SearchIcon, ShipIcon } from 'lucide-react';
import { type FormEvent, useId, useState } from 'react';
import { Link } from 'react-router';
import { esErrorApi } from '@/api/cliente';
import { type BusquedaBl, useBuscarPorBl } from '@/api/embarques';
import { useDefinicionFlujo, usePedido } from '@/api/pedidos';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import { CronogramaPedido } from '@/components/pedidos/CronogramaPedido';
import { codigoEtapa, formatearFecha, mensajeDeErrorPedido } from '@/components/pedidos/formato';

// Búsqueda por BL (pedido de la usuaria, 2026-11-29): cualquier persona con sesión escribe el código del BL y ve sus
// fechas y los pedidos que viajan en él; cada pedido despliega su cronograma aquí mismo. Solo BL del país activo; el
// servidor decide qué puede ver cada uno.
export function BuscarPorBl() {
  const ids = useId();
  const buscar = useBuscarPorBl();
  const [codigo, setCodigo] = useState('');
  const [aviso, setAviso] = useState<string | null>(null);
  const [resultado, setResultado] = useState<BusquedaBl | null>(null);
  const [abierto, setAbierto] = useState<string | null>(null);

  function enviar(evento: FormEvent) {
    evento.preventDefault();
    const limpio = codigo.trim();
    if (limpio.length < 3) {
      setAviso('Escribe el código del BL.');
      return;
    }
    setAviso(null);
    buscar.mutate(limpio, {
      onSuccess: (encontrado) => { setResultado(encontrado); setAbierto(encontrado.pedidos.length === 1 ? encontrado.pedidos[0].id : null); },
      onError: (error) => {
        setResultado(null);
        setAviso(esErrorApi(error, 'NO_ENCONTRADO')
          ? 'No hay un BL con ese código en este país.'
          : mensajeDeErrorPedido(error, 'No se pudo buscar el BL. Intenta de nuevo.'));
      },
    });
  }

  return (
    <section aria-labelledby={`${ids}-titulo`} className="flex flex-col gap-3 rounded-lg border bg-card p-4 shadow-sm">
      <form role="search" aria-label="Buscar por BL" noValidate onSubmit={enviar} className="flex flex-col gap-1.5">
        <h2 id={`${ids}-titulo`} className="flex items-center gap-2 font-heading text-base font-semibold">
          <ShipIcon aria-hidden="true" className="size-4" />
          Buscar por BL
        </h2>
        <Label htmlFor={`${ids}-codigo`} className="sr-only">Código del BL</Label>
        <div className="flex flex-wrap gap-2">
          <Input id={`${ids}-codigo`} type="search" value={codigo} onChange={(evento) => setCodigo(evento.target.value)}
            placeholder="Código del BL" className="max-w-xs" aria-invalid={aviso ? true : undefined} aria-describedby={`${ids}-aviso`} />
          <Button type="submit" variant="outline" disabled={buscar.isPending}>
            <SearchIcon data-icon="inline-start" />
            Buscar BL
          </Button>
        </div>
        <p id={`${ids}-aviso`} aria-live="polite" className="min-h-5 text-sm text-estado-vencido">{aviso}</p>
      </form>

      {resultado && (
        <div className="flex flex-col gap-3" aria-label={`BL ${resultado.codigo}`} role="region">
          <dl className="flex flex-wrap gap-x-6 gap-y-1 text-sm">
            <div className="flex gap-1"><dt className="text-muted-foreground">BL</dt><dd className="font-medium">{resultado.codigo}</dd></div>
            <div className="flex gap-1"><dt className="text-muted-foreground">Salida</dt>
              <dd className="tabular-nums">{resultado.fechaSalida ? formatearFecha(resultado.fechaSalida) : 'Sin fecha de salida'}</dd></div>
            <div className="flex gap-1"><dt className="text-muted-foreground">Llegada estimada</dt>
              <dd className="tabular-nums font-medium">{resultado.llegadaEstimada ? formatearFecha(resultado.llegadaEstimada) : 'Por definir'}</dd></div>
            {resultado.importadora && (
              <div className="flex gap-1"><dt className="text-muted-foreground">Proveedor</dt><dd>{resultado.importadora}</dd></div>
            )}
            {resultado.contenedores != null && (
              <div className="flex gap-1"><dt className="text-muted-foreground">Contenedores</dt><dd className="tabular-nums">{resultado.contenedores}</dd></div>
            )}
          </dl>
          {resultado.pedidos.length === 0 ? (
            <p className="text-sm text-muted-foreground">Este BL no tiene pedidos que puedas ver.</p>
          ) : (
            <ul className="flex flex-col gap-2" aria-label="Pedidos en este BL">
              {resultado.pedidos.map((pedido) => (
                <li key={pedido.id} className="flex flex-col gap-2 rounded-md border p-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex min-w-0 flex-wrap items-center gap-2">
                      <Link to={`/pedidos/${pedido.id}`} className="font-medium tabular-nums underline-offset-2 hover:underline">{pedido.numero}</Link>
                      <span className="truncate text-sm text-muted-foreground">{pedido.nombre}</span>
                      <Badge variant={pedido.finalizado ? 'secondary' : 'outline'}>
                        {pedido.finalizado ? 'Finalizado' : `${codigoEtapa(pedido.tipoFlujo === 'B' ? 'B' : 'A', pedido.etapaActual)} · ${pedido.nombreEtapaActual}`}
                      </Badge>
                    </div>
                    <Button variant={abierto === pedido.id ? 'secondary' : 'outline'} size="sm" aria-expanded={abierto === pedido.id}
                      onClick={() => setAbierto((actual) => (actual === pedido.id ? null : pedido.id))}>
                      <CalendarRangeIcon data-icon="inline-start" />
                      Cronograma
                      <ChevronDownIcon data-icon="inline-end" aria-hidden="true" className={abierto === pedido.id ? 'rotate-180 transition-transform' : 'transition-transform'} />
                    </Button>
                  </div>
                  {/* Uno abierto a la vez: cada cronograma usa los mismos identificadores de sección. */}
                  {abierto === pedido.id && <CronogramaDelPedido pedidoId={pedido.id} />}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </section>
  );
}

function CronogramaDelPedido({ pedidoId }: { pedidoId: string }) {
  const pedido = usePedido(pedidoId);
  const datos = pedido.data;
  const flujo = useDefinicionFlujo(datos?.pais ?? 'EC', datos?.tipoFlujo ?? 'A', datos?.versionFlujo);
  if (pedido.isPending) return <Skeleton className="h-40 w-full" />;
  if (pedido.isError || !datos) {
    return <p className="text-sm text-estado-vencido">{mensajeDeErrorPedido(pedido.error, 'No se pudo cargar el pedido.')}</p>;
  }
  return <CronogramaPedido pedido={datos} etapaLlegada={flujo.data?.etapas.find((e) => e.registraLlegada)?.numero} />;
}
