import { type FormEvent, useId, useState } from 'react';
import { FactoryIcon, PencilIcon, PlusIcon, RotateCwIcon, Trash2Icon } from 'lucide-react';
import { toast } from 'sonner';
import { esErrorApi } from '@/api/cliente';
import { mensajeDeError } from '@/api/mensajes';
import { type Proveedor, useMutacionesProveedores, useProveedores } from '@/api/proveedores';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Field, FieldError, FieldLabel } from '@/components/ui/field';
import { Input } from '@/components/ui/input';
import { Skeleton } from '@/components/ui/skeleton';
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';

// Proveedores del BL (V44, pedido de la usuaria, 2026-11-29): la admin crea, cambia el nombre y elimina los proveedores
// que se eligen en Gestión de embarques. Cambiar un nombre lo cambia también en los BL que lo usan; eliminarlo lo quita
// de la lista sin tocar los BL que ya lo tenían. La ruta es solo de admin y el servidor lo vuelve a decidir.

function mensaje(fallo: unknown, alternativa: string) {
  return esErrorApi(fallo, 'DUPLICADO') ? 'Ya hay un proveedor con ese nombre.' : mensajeDeError(fallo, alternativa);
}

export function ProveedoresView() {
  const ids = useId();
  const proveedores = useProveedores();
  const mutaciones = useMutacionesProveedores();
  const [nombre, setNombre] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [edicion, setEdicion] = useState<Proveedor | null>(null);
  const [eliminando, setEliminando] = useState<Proveedor | null>(null);

  function crear(evento: FormEvent) {
    evento.preventDefault();
    const limpio = nombre.trim();
    if (limpio.length < 2) { setError('Escribe el nombre del proveedor (al menos 2 caracteres).'); return; }
    setError(null);
    mutaciones.crear.mutate(limpio, {
      onSuccess: (creado) => { setNombre(''); toast.success(`Proveedor ${creado.nombre} agregado.`); },
      onError: (fallo) => setError(mensaje(fallo, 'No se pudo agregar el proveedor.')),
    });
  }

  return (
    <section className="flex max-w-3xl flex-col gap-6">
      <div className="flex flex-col gap-1">
        <h1 className="flex items-center gap-2 font-heading text-2xl font-bold text-primary">
          <FactoryIcon aria-hidden="true" className="size-6" />
          Proveedores
        </h1>
        <p className="text-muted-foreground">Se eligen en cada BL, en Gestión de embarques.</p>
      </div>

      <form onSubmit={crear} noValidate className="flex flex-wrap items-end gap-2 rounded-lg border bg-card p-4">
        <Field className="min-w-64 flex-1" data-invalid={error ? true : undefined}>
          <FieldLabel htmlFor={`${ids}-nombre`}>Nuevo proveedor</FieldLabel>
          <Input id={`${ids}-nombre`} value={nombre} maxLength={100} aria-invalid={error ? true : undefined}
            onChange={(evento) => { setNombre(evento.target.value); setError(null); }} />
          <FieldError>{error}</FieldError>
        </Field>
        <Button type="submit" disabled={mutaciones.crear.isPending}>
          <PlusIcon data-icon="inline-start" />
          Agregar
        </Button>
      </form>

      {proveedores.isPending ? (
        <Skeleton className="h-40 w-full" />
      ) : proveedores.isError ? (
        <Alert variant="destructive">
          <AlertDescription className="flex flex-wrap items-center justify-between gap-3">
            <p>{mensajeDeError(proveedores.error, 'No se pudo cargar la lista de proveedores.')}</p>
            <Button variant="outline" size="sm" onClick={() => void proveedores.refetch()}>
              <RotateCwIcon data-icon="inline-start" />
              Reintentar
            </Button>
          </AlertDescription>
        </Alert>
      ) : (
        <Table>
          <TableCaption>{proveedores.data.length} {proveedores.data.length === 1 ? 'proveedor' : 'proveedores'}</TableCaption>
          <TableHeader><TableRow><TableHead>Nombre</TableHead><TableHead className="text-right">Acciones</TableHead></TableRow></TableHeader>
          <TableBody>
            {proveedores.data.length === 0 ? (
              <TableRow><TableCell colSpan={2} className="py-10 text-center text-muted-foreground">Todavía no hay proveedores.</TableCell></TableRow>
            ) : proveedores.data.map((proveedor) => (
              <TableRow key={proveedor.id}>
                <TableCell className="whitespace-normal break-words font-medium">{proveedor.nombre}</TableCell>
                <TableCell className="text-right">
                  <div className="flex justify-end gap-2">
                    <Button variant="outline" size="sm" onClick={() => setEdicion(proveedor)} aria-label={`Editar ${proveedor.nombre}`}>
                      <PencilIcon data-icon="inline-start" />Editar
                    </Button>
                    <Button variant="outline" size="sm" onClick={() => setEliminando(proveedor)} aria-label={`Eliminar ${proveedor.nombre}`}>
                      <Trash2Icon data-icon="inline-start" />Eliminar
                    </Button>
                  </div>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}

      {edicion && <DialogoRenombrar proveedor={edicion} onCerrar={() => setEdicion(null)} />}
      {eliminando && <DialogoEliminar proveedor={eliminando} onCerrar={() => setEliminando(null)} />}
    </section>
  );
}

function DialogoRenombrar({ proveedor, onCerrar }: { proveedor: Proveedor; onCerrar: () => void }) {
  const ids = useId();
  const { renombrar } = useMutacionesProveedores();
  const [nombre, setNombre] = useState(proveedor.nombre);
  const [error, setError] = useState<string | null>(null);

  function guardar(evento: FormEvent) {
    evento.preventDefault();
    const limpio = nombre.trim();
    if (limpio.length < 2) { setError('Escribe el nombre del proveedor (al menos 2 caracteres).'); return; }
    renombrar.mutate({ id: proveedor.id, nombre: limpio }, {
      onSuccess: (cambiado) => { toast.success(`Proveedor renombrado a ${cambiado.nombre}.`); onCerrar(); },
      onError: (fallo) => setError(mensaje(fallo, 'No se pudo cambiar el nombre.')),
    });
  }

  return (
    <Dialog open onOpenChange={(abierto) => { if (!abierto) onCerrar(); }}>
      <DialogContent>
        <form onSubmit={guardar} noValidate className="flex flex-col gap-4">
          <DialogHeader>
            <DialogTitle>Editar proveedor</DialogTitle>
            <DialogDescription>El nombre nuevo se aplica también a los BL que lo usan.</DialogDescription>
          </DialogHeader>
          <Field data-invalid={error ? true : undefined}>
            <FieldLabel htmlFor={`${ids}-nombre`}>Nombre</FieldLabel>
            <Input id={`${ids}-nombre`} value={nombre} maxLength={100} aria-invalid={error ? true : undefined}
              onChange={(evento) => { setNombre(evento.target.value); setError(null); }} />
            <FieldError>{error}</FieldError>
          </Field>
          <DialogFooter>
            <Button type="button" variant="ghost" onClick={onCerrar}>Cancelar</Button>
            <Button type="submit" disabled={renombrar.isPending}>Guardar</Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}

function DialogoEliminar({ proveedor, onCerrar }: { proveedor: Proveedor; onCerrar: () => void }) {
  const { eliminar } = useMutacionesProveedores();
  const [error, setError] = useState<string | null>(null);
  return (
    <Dialog open onOpenChange={(abierto) => { if (!abierto) onCerrar(); }}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>¿Eliminar {proveedor.nombre}?</DialogTitle>
          <DialogDescription>
            Deja de aparecer en la lista para nuevos BL. Los BL que ya lo tienen lo conservan.
          </DialogDescription>
        </DialogHeader>
        {error && <p role="alert" className="text-sm text-estado-vencido">{error}</p>}
        <DialogFooter>
          <Button variant="ghost" onClick={onCerrar}>Cancelar</Button>
          <Button variant="destructive" disabled={eliminar.isPending}
            onClick={() => eliminar.mutate(proveedor.id, {
              onSuccess: () => { toast.success(`Proveedor ${proveedor.nombre} eliminado.`); onCerrar(); },
              onError: (fallo) => setError(mensaje(fallo, 'No se pudo eliminar el proveedor.')),
            })}>
            Eliminar
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
