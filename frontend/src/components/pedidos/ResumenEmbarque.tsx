import { AlertTriangleIcon, ChevronDownIcon, FileSpreadsheetIcon, HistoryIcon, LoaderIcon, PackageIcon, ShipIcon, SparklesIcon } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { z } from 'zod';
import { useSesion } from '@/auth/SesionProvider';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/utils';
import { formatearFecha, formatearFechaHora } from './formato';

// ADR-0037: resumen de embarque por IA. Al enviar a aprobación, qué pedidos viajan en cada BL, cuáles son anteriores y
// lo solicitado por cada uno (leído por la IA de su Orden de Pedido). Solo Admin y Asistente de Compras; el servidor lo
// vuelve a decidir. Mientras la IA lee, la tarjeta se actualiza sola.

const esquemaCantidad = z.object({ concepto: z.string(), cantidad: z.number() });
const esquemaResumen = z.object({
  envioNumero: z.number(),
  estadoEnvio: z.string(),
  enviadoPor: z.string().nullish(),
  enviadoEn: z.string().nullish(),
  iaDisponible: z.boolean(),
  leyendo: z.boolean(),
  bls: z.array(z.object({
    codigo: z.string(),
    importadora: z.string().nullish(),
    fechaSalida: z.string().nullish(),
    llegadaEstimada: z.string().nullish(),
    packingList: z.string().nullish(),
    versionPackingList: z.number(),
    pedidos: z.array(z.string()),
  })),
  pedidos: z.array(z.object({
    id: z.string(),
    numero: z.string(),
    nombre: z.string().nullish(),
    esEste: z.boolean(),
    anterior: z.boolean(),
    etapa: z.string(),
    finalizado: z.boolean(),
    bls: z.array(z.string()),
    estadoLectura: z.string(),
    archivoSolicitud: z.string().nullish(),
    productos: z.array(z.object({
      codigo: z.string(),
      codigoProveedor: z.string().nullish(),
      descripcion: z.string().nullish(),
      cantidades: z.array(esquemaCantidad),
    })),
    totales: z.array(esquemaCantidad),
    avisos: z.array(z.string()),
  })),
  totales: z.array(esquemaCantidad),
  avisos: z.array(z.string()),
});
type Resumen = z.infer<typeof esquemaResumen>;
type PedidoResumen = Resumen['pedidos'][number];

const ROLES = ['admin', 'asistente_compras'];

export function puedeVerResumenEmbarque(roles: readonly string[]): boolean {
  return roles.some((rol) => ROLES.includes(rol));
}

const numero = new Intl.NumberFormat('es-EC', { maximumFractionDigits: 2 });

function useResumenEmbarque(pedidoId: string, habilitado: boolean) {
  const { pedir, sesionId } = useSesion();
  return useQuery({
    queryKey: ['sesion', sesionId, 'pedidos', pedidoId, 'resumen-embarque'] as const,
    queryFn: async ({ signal }) =>
      (await pedir(`/pedidos/${encodeURIComponent(pedidoId)}/resumen-embarque`, { esquema: esquemaResumen, signal })) ?? null,
    enabled: habilitado,
    staleTime: 10_000,
    // Mientras la IA lee las Órdenes de Pedido, se vuelve a consultar cada pocos segundos.
    refetchInterval: (consulta) => (consulta.state.data?.leyendo ? 4_000 : false),
  });
}

export function ResumenEmbarque({ pedidoId, roles }: { pedidoId: string; roles: readonly string[] }) {
  const habilitado = puedeVerResumenEmbarque(roles);
  const resumen = useResumenEmbarque(pedidoId, habilitado);
  if (!habilitado || resumen.isError || resumen.data === null) return null;
  if (resumen.isPending) return <Skeleton className="h-40 w-full" />;
  const datos = resumen.data;
  const anteriores = datos.pedidos.filter((p) => p.anterior);

  return (
    <Card aria-label="Resumen del embarque" className="overflow-hidden">
      <CardHeader className="gap-1 border-b bg-secondary/40">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <CardTitle className="flex items-center gap-2 text-lg">
            <SparklesIcon aria-hidden="true" className="size-5 text-primary" />
            Resumen del embarque
          </CardTitle>
          <div className="flex flex-wrap items-center gap-1.5">
            <Badge variant="outline">Envío {datos.envioNumero}</Badge>
            <Badge variant="secondary">Generado con IA</Badge>
          </div>
        </div>
        <CardDescription>
          {datos.enviadoPor ? `Enviado por ${datos.enviadoPor}` : 'Enviado a aprobación'}
          {datos.enviadoEn ? ` · ${formatearFechaHora(datos.enviadoEn)}` : ''}
        </CardDescription>
        {datos.leyendo && (
          <p role="status" className="flex items-center gap-1.5 text-sm text-muted-foreground">
            <LoaderIcon aria-hidden="true" className="size-4 animate-spin" />
            La IA está leyendo las Órdenes de Pedido…
          </p>
        )}
      </CardHeader>

      <CardContent className="flex flex-col gap-5 pt-5">
        {/* Indicadores */}
        <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          <Indicador icono={ShipIcon} etiqueta="BL" valor={datos.bls.length} />
          <Indicador icono={PackageIcon} etiqueta="Pedidos" valor={datos.pedidos.length} />
          <Indicador icono={HistoryIcon} etiqueta="Anteriores" valor={anteriores.length} resaltado={anteriores.length > 0} />
          {datos.totales.slice(0, 1).map((t) => (
            <Indicador key={t.concepto} icono={FileSpreadsheetIcon} etiqueta={t.concepto} valor={t.cantidad} />
          ))}
        </dl>
        {datos.totales.length > 1 && (
          <p className="-mt-2 text-sm text-muted-foreground">
            Solicitado en total: {datos.totales.map((t) => `${numero.format(t.cantidad)} ${t.concepto.toLowerCase()}`).join(' · ')}
          </p>
        )}

        {datos.avisos.length > 0 && (
          <Alert className="border-estado-aviso/40 bg-estado-aviso-fondo">
            <AlertTriangleIcon className="text-estado-aviso" />
            <AlertTitle>Revisa antes de aprobar</AlertTitle>
            <AlertDescription>
              <ul className="flex list-disc flex-col gap-0.5 pl-4">
                {datos.avisos.map((aviso) => <li key={aviso}>{aviso}</li>)}
              </ul>
            </AlertDescription>
          </Alert>
        )}

        {/* BL del envío */}
        <section aria-label="BL del envío" className="flex flex-col gap-2">
          <h3 className="text-sm font-semibold text-muted-foreground">BL de este envío</h3>
          <ul className="flex flex-col divide-y rounded-md border">
            {datos.bls.map((bl) => (
              <li key={bl.codigo} className="flex flex-col gap-1.5 px-3 py-2.5 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex min-w-0 flex-col">
                  <span className="font-medium tabular-nums">
                    {bl.codigo}
                    {bl.importadora && <span className="font-normal text-muted-foreground"> · {bl.importadora}</span>}
                  </span>
                  <span className="text-xs text-muted-foreground">
                    Sale {bl.fechaSalida ? formatearFecha(bl.fechaSalida) : '—'} · llega {bl.llegadaEstimada ? formatearFecha(bl.llegadaEstimada) : '—'}
                    {bl.packingList ? ` · ${bl.packingList} v${bl.versionPackingList}` : ''}
                  </span>
                </div>
                <div className="flex flex-wrap gap-1">
                  {bl.pedidos.map((n) => {
                    const pedido = datos.pedidos.find((p) => p.numero === n);
                    return (
                      <Badge key={n} variant={pedido?.esEste ? 'default' : 'outline'}
                        className={cn('tabular-nums', pedido?.anterior && 'border-estado-aviso text-estado-aviso')}>
                        {n}
                      </Badge>
                    );
                  })}
                </div>
              </li>
            ))}
          </ul>
        </section>

        {/* Pedidos y lo solicitado */}
        <section aria-label="Pedidos y cantidades" className="flex flex-col gap-2">
          <h3 className="text-sm font-semibold text-muted-foreground">Pedidos y cantidades solicitadas</h3>
          <div className="flex flex-col gap-2">
            {datos.pedidos.map((pedido) => <PedidoDelEnvio key={pedido.id} pedido={pedido} iaDisponible={datos.iaDisponible} />)}
          </div>
        </section>

        <p className="text-xs text-muted-foreground">
          Cantidades leídas por IA de la Orden de Pedido de cada pedido. Revisa los avisos antes de aprobar.
        </p>
      </CardContent>
    </Card>
  );
}

function Indicador({ icono: Icono, etiqueta, valor, resaltado }: {
  icono: typeof ShipIcon; etiqueta: string; valor: number; resaltado?: boolean;
}) {
  return (
    <div className={cn('flex flex-col gap-1 rounded-md border bg-card px-3 py-2', resaltado && 'border-estado-aviso/50 bg-estado-aviso-fondo')}>
      <dt className="flex items-center gap-1.5 truncate text-xs text-muted-foreground">
        <Icono aria-hidden="true" className="size-3.5" />
        {etiqueta}
      </dt>
      <dd className="text-xl font-semibold tabular-nums">{numero.format(valor)}</dd>
    </div>
  );
}

const ESTADO_LECTURA: Record<string, string> = {
  PENDIENTE: 'Leyendo la Orden de Pedido…',
  SIN_SOLICITUD: 'Sin Orden de Pedido en la etapa 1',
  NO_LEGIBLE: 'La Orden de Pedido no es un Excel legible',
  FALLIDA: 'No se pudo leer la Orden de Pedido',
};

function PedidoDelEnvio({ pedido, iaDisponible }: { pedido: PedidoResumen; iaDisponible: boolean }) {
  const conceptos = [...new Map(pedido.productos.flatMap((p) => p.cantidades.map((c) => [c.concepto.toLowerCase(), c.concepto] as const))).values()];
  const resumenTotales = pedido.totales.map((t) => `${numero.format(t.cantidad)} ${t.concepto.toLowerCase()}`).join(' · ');
  return (
    <details className="group rounded-md border bg-card open:shadow-sm" open={pedido.esEste}>
      <summary className="flex cursor-pointer list-none flex-col gap-1 px-3 py-2.5 outline-none focus-visible:ring-3 focus-visible:ring-ring sm:flex-row sm:items-center sm:justify-between [&::-webkit-details-marker]:hidden">
        <div className="flex min-w-0 flex-wrap items-center gap-2">
          <ChevronDownIcon aria-hidden="true" className="size-4 shrink-0 text-muted-foreground transition-transform group-open:rotate-180" />
          <Link to={`/pedidos/${encodeURIComponent(pedido.id)}`} className="font-semibold tabular-nums text-primary hover:underline"
            onClick={(e) => e.stopPropagation()}>
            {pedido.numero}
          </Link>
          {pedido.esEste && <Badge>Este pedido</Badge>}
          {pedido.anterior && (
            <Badge variant="outline" className="border-estado-aviso text-estado-aviso">
              <HistoryIcon data-icon="inline-start" />
              Pedido anterior
            </Badge>
          )}
          <span className="text-xs text-muted-foreground">{pedido.etapa}</span>
        </div>
        <span className="pl-6 text-sm tabular-nums text-muted-foreground sm:pl-0">
          {pedido.estadoLectura === 'LISTA'
            ? resumenTotales || `${pedido.productos.length} productos`
            : !iaDisponible && pedido.estadoLectura === 'PENDIENTE' ? 'IA apagada' : ESTADO_LECTURA[pedido.estadoLectura] ?? ''}
        </span>
      </summary>

      <div className="flex flex-col gap-2 border-t px-3 py-3">
        <p className="text-xs text-muted-foreground">
          {pedido.nombre ? `${pedido.nombre} · ` : ''}BL: {pedido.bls.join(', ') || '—'}
          {pedido.archivoSolicitud ? ` · ${pedido.archivoSolicitud}` : ''}
        </p>
        {pedido.estadoLectura === 'LISTA' && pedido.productos.length > 0 ? (
          <div className="overflow-x-auto rounded-md border">
            <table className="w-full text-sm">
              <thead className="bg-muted/60 text-left text-xs text-muted-foreground">
                <tr>
                  <th scope="col" className="px-2 py-1.5 font-medium">Código</th>
                  <th scope="col" className="px-2 py-1.5 font-medium">Código proveedor</th>
                  {conceptos.map((c) => <th key={c} scope="col" className="px-2 py-1.5 text-right font-medium">{c}</th>)}
                </tr>
              </thead>
              <tbody className="divide-y">
                {pedido.productos.map((producto) => (
                  <tr key={producto.codigo} className="even:bg-muted/20">
                    <td className="px-2 py-1.5 font-medium tabular-nums">{producto.codigo}</td>
                    <td className="px-2 py-1.5 tabular-nums text-muted-foreground">{producto.codigoProveedor ?? '—'}</td>
                    {conceptos.map((c) => {
                      const cantidad = producto.cantidades.find((x) => x.concepto.toLowerCase() === c.toLowerCase());
                      return <td key={c} className="px-2 py-1.5 text-right tabular-nums">{cantidad ? numero.format(cantidad.cantidad) : '—'}</td>;
                    })}
                  </tr>
                ))}
              </tbody>
              <tfoot className="border-t bg-muted/40 font-semibold">
                <tr>
                  <th scope="row" colSpan={2} className="px-2 py-1.5 text-left">Total</th>
                  {conceptos.map((c) => {
                    const total = pedido.totales.find((t) => t.concepto.toLowerCase() === c.toLowerCase());
                    return <td key={c} className="px-2 py-1.5 text-right tabular-nums">{total ? numero.format(total.cantidad) : '—'}</td>;
                  })}
                </tr>
              </tfoot>
            </table>
          </div>
        ) : (
          <p className="text-sm text-muted-foreground">
            {!iaDisponible && pedido.estadoLectura === 'PENDIENTE'
              ? 'La IA está apagada: el desglose aparecerá cuando Admin la active.'
              : ESTADO_LECTURA[pedido.estadoLectura] ?? 'Sin desglose.'}
          </p>
        )}
        {pedido.avisos.length > 0 && (
          <ul className="flex flex-col gap-1 rounded-md bg-estado-aviso-fondo px-3 py-2 text-sm text-estado-aviso">
            {pedido.avisos.map((aviso) => (
              <li key={aviso} className="flex gap-1.5">
                <AlertTriangleIcon aria-hidden="true" className="mt-0.5 size-3.5 shrink-0" />
                <span className="text-foreground">{aviso}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </details>
  );
}
