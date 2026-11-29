import { BotIcon, CheckCircle2Icon, CircleAlertIcon, PowerIcon, PowerOffIcon, RotateCwIcon, ShieldCheckIcon } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { toast } from 'sonner';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { mensajeDeError } from '@/api/mensajes';
import { useSesion } from '@/auth/SesionProvider';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

// ADR-0036: Admin valida la tarifa del modelo y activa o apaga el asistente. La clave de OpenAI nunca llega aquí: el
// servidor solo dice si el entorno está habilitado (clave y modelo configurados). El servidor vuelve a exigir admin.

const esquemaPrecios = z.object({
  entradaMicroUsdMtok: z.number(),
  salidaMicroUsdMtok: z.number(),
  lecturaCacheMicroUsdMtok: z.number(),
});

const esquemaConfiguracion = z.object({
  habilitada: z.boolean(),
  motivoDeshabilitada: z.string().nullish(),
  entornoHabilitado: z.boolean(),
  modelo: z.string().nullish(),
  disponible: z.boolean(),
  version: z.number(),
  limites: z.object({
    consultasUsuarioDia: z.number(),
    presupuestoMesUsd: z.string(),
  }),
  tarifa: z.object({
    id: z.string(),
    modelo: z.string(),
    vigenteDesde: z.string(),
    base: esquemaPrecios,
    fuente: z.string(),
    validada: z.boolean(),
  }).nullish(),
});

const esquemaConsumo = z.object({ presupuestoMesUsd: z.string(), consumidoMesUsd: z.string() });

/** Micro-USD por millón de tokens → «US$0,25». */
function usd(micro: number): string {
  return `US$${(micro / 1_000_000).toLocaleString('es-EC', { minimumFractionDigits: 2, maximumFractionDigits: 3 })}`;
}

function usdTexto(valor: string): string {
  return `US$${Number(valor).toLocaleString('es-EC', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function mesEcuador(): { desde: string; hasta: string } {
  const hoy = new Date(Date.now() - 5 * 3_600_000).toISOString().slice(0, 10);
  return { desde: `${hoy.slice(0, 8)}01`, hasta: hoy };
}

export function ConfiguracionAsistente() {
  const { pedir, sesionId } = useSesion();
  const consultas = useQueryClient();
  const [error, setError] = useState<string | null>(null);
  const configuracion = useQuery({
    queryKey: ['sesion', sesionId, 'asistente', 'configuracion'] as const,
    queryFn: ({ signal }) => pedir('/asistente/configuracion', { esquema: esquemaConfiguracion, signal }),
  });
  const rango = mesEcuador();
  const consumo = useQuery({
    queryKey: ['sesion', sesionId, 'asistente', 'consumo', rango.desde] as const,
    queryFn: ({ signal }) => pedir(`/asistente/consumo?desde=${rango.desde}&hasta=${rango.hasta}`,
      { esquema: esquemaConsumo, signal }),
  });
  const actualizar = () => consultas.invalidateQueries({ queryKey: ['sesion', sesionId, 'asistente'] });
  const validar = useMutation({
    mutationFn: (tarifaId: string) =>
      pedir(`/asistente/tarifas/${encodeURIComponent(tarifaId)}/validacion`, { metodo: 'POST' }),
    onSettled: actualizar,
  });
  const cambiar = useMutation({
    mutationFn: (cuerpo: { habilitada: boolean; version: number }) =>
      pedir('/asistente/configuracion', { metodo: 'PATCH', cuerpo }),
    onSettled: actualizar,
  });

  const navegar = useNavigate();
  async function ejecutar(accion: () => Promise<unknown>, falla: string): Promise<boolean> {
    setError(null);
    try {
      await accion();
      return true;
    } catch (fallo) {
      setError(mensajeDeError(fallo, falla));
      return false;
    }
  }
  // 2026-11-29: tras activar el asistente se vuelve al Inicio con un aviso; si falla, se queda aquí con el error.
  async function activar(version: number) {
    const hecho = await ejecutar(() => cambiar.mutateAsync({ habilitada: true, version }), 'No se pudo activar el asistente.');
    if (!hecho) return;
    toast.success('Asistente IA activado.', { id: 'asistente-activado' });
    navegar('/inicio');
  }

  const datos = configuracion.data;
  const tarifa = datos?.tarifa ?? null;
  return (
    <section className="flex max-w-3xl flex-col gap-6">
      <div className="flex flex-col gap-1">
        <h1 className="font-heading text-2xl font-bold text-primary">Asistente IA</h1>
        <p className="text-muted-foreground">Consultas sobre pedidos y BL para Admin, Compras China y Asistente de Compras.</p>
      </div>

      {error && <Alert variant="destructive"><CircleAlertIcon /><AlertDescription>{error}</AlertDescription></Alert>}

      {configuracion.isPending ? (
        <Skeleton className="h-48 w-full" />
      ) : configuracion.isError || !datos ? (
        <Alert variant="destructive">
          <AlertDescription className="flex flex-wrap items-center justify-between gap-3">
            <p>{mensajeDeError(configuracion.error, 'No se pudo cargar el asistente.')}</p>
            <Button variant="outline" size="sm" onClick={() => void configuracion.refetch()}>
              <RotateCwIcon data-icon="inline-start" />
              Reintentar
            </Button>
          </AlertDescription>
        </Alert>
      ) : (
        <>
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <BotIcon aria-hidden="true" className="size-5" />
                Estado
                {datos.disponible
                  ? <Badge><CheckCircle2Icon data-icon="inline-start" />Activo</Badge>
                  : <Badge variant="outline">Apagado</Badge>}
              </CardTitle>
              <CardDescription>Modelo: {datos.modelo || 'sin configurar'}</CardDescription>
            </CardHeader>
            <CardContent className="flex flex-col gap-4">
              {!datos.entornoHabilitado && (
                <Alert>
                  <CircleAlertIcon />
                  <AlertTitle>Falta la configuración del servidor</AlertTitle>
                  <AlertDescription>
                    El servidor necesita la clave de OpenAI, el modelo e IA_HABILITADA=true. Se configuran en el archivo
                    privado del servidor, nunca aquí.
                  </AlertDescription>
                </Alert>
              )}
              {tarifa ? (
                <div className="flex flex-col gap-2 rounded-md border p-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="font-medium">Tarifa de {tarifa.modelo}</p>
                    {tarifa.validada
                      ? <Badge variant="secondary"><ShieldCheckIcon data-icon="inline-start" />Validada</Badge>
                      : <Badge variant="outline">Sin validar</Badge>}
                  </div>
                  <p className="text-sm text-muted-foreground">
                    Por millón de tokens: entrada {usd(tarifa.base.entradaMicroUsdMtok)} · salida{' '}
                    {usd(tarifa.base.salidaMicroUsdMtok)} · en caché {usd(tarifa.base.lecturaCacheMicroUsdMtok)}
                  </p>
                  {!tarifa.validada && (
                    <div className="flex flex-wrap items-center gap-3">
                      <a href={tarifa.fuente} target="_blank" rel="noreferrer noopener"
                        className="text-sm text-primary underline underline-offset-4">
                        Comparar con la página oficial de precios
                      </a>
                      <Button size="sm" disabled={validar.isPending}
                        onClick={() => void ejecutar(() => validar.mutateAsync(tarifa.id), 'No se pudo validar la tarifa.')}>
                        <ShieldCheckIcon data-icon="inline-start" />
                        Los precios coinciden: validar
                      </Button>
                    </div>
                  )}
                </div>
              ) : (
                <p className="text-sm text-muted-foreground">No hay tarifa registrada para el modelo configurado.</p>
              )}
              {!datos.habilitada && datos.motivoDeshabilitada && (
                <p className="text-sm text-muted-foreground">Motivo: {datos.motivoDeshabilitada}</p>
              )}
              <div>
                {datos.habilitada ? (
                  <Button variant="outline" disabled={cambiar.isPending}
                    onClick={() => void ejecutar(() => cambiar.mutateAsync({ habilitada: false, version: datos.version }),
                      'No se pudo apagar el asistente.')}>
                    <PowerOffIcon data-icon="inline-start" />
                    Apagar asistente
                  </Button>
                ) : (
                  <Button disabled={cambiar.isPending || !datos.entornoHabilitado || !tarifa?.validada}
                    onClick={() => void activar(datos.version)}>
                    <PowerIcon data-icon="inline-start" />
                    Activar asistente
                  </Button>
                )}
              </div>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle>Consumo del mes</CardTitle>
              <CardDescription>
                Al llegar al presupuesto, el asistente se pausa hasta el mes siguiente. Máximo{' '}
                {datos.limites.consultasUsuarioDia} preguntas por persona al día.
              </CardDescription>
            </CardHeader>
            <CardContent>
              {consumo.data ? (
                <p className="text-2xl font-semibold tabular-nums">
                  {usdTexto(consumo.data.consumidoMesUsd)}
                  <span className="text-base font-normal text-muted-foreground"> de {usdTexto(consumo.data.presupuestoMesUsd)}</span>
                </p>
              ) : (
                <Skeleton className="h-8 w-40" />
              )}
            </CardContent>
          </Card>
        </>
      )}
    </section>
  );
}
