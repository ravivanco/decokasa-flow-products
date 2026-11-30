import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { z } from 'zod';
import { useSesion } from '@/auth/SesionProvider';

// Proveedores del BL (V44, 2026-11-29): todos los consultan para elegirlo en el BL; solo la admin los crea, cambia y
// elimina. El servidor decide cada permiso.

const esquemaProveedor = z.object({ id: z.string(), nombre: z.string() });
export type Proveedor = z.infer<typeof esquemaProveedor>;

const clave = (sesion: number) => ['sesion', sesion, 'proveedores'] as const;

export function useProveedores(habilitada = true) {
  const { pedir, sesionId } = useSesion();
  return useQuery({
    queryKey: clave(sesionId),
    queryFn: ({ signal }) => pedir('/proveedores', { esquema: z.array(esquemaProveedor), signal }),
    enabled: habilitada,
    staleTime: 60_000,
  });
}

export function useMutacionesProveedores() {
  const { pedir, sesionId } = useSesion();
  const consultas = useQueryClient();
  const refrescar = () => consultas.invalidateQueries({ queryKey: clave(sesionId) });
  return {
    crear: useMutation({
      mutationFn: (nombre: string) => pedir('/proveedores', { metodo: 'POST', cuerpo: { nombre }, esquema: esquemaProveedor }),
      onSettled: refrescar,
    }),
    renombrar: useMutation({
      mutationFn: ({ id, nombre }: { id: string; nombre: string }) =>
        pedir(`/proveedores/${encodeURIComponent(id)}`, { metodo: 'PATCH', cuerpo: { nombre }, esquema: esquemaProveedor }),
      // Los BL que usaban el nombre anterior cambian con él.
      onSettled: () => { void refrescar(); void consultas.invalidateQueries({ queryKey: ['sesion', sesionId, 'pedidos'] }); },
    }),
    eliminar: useMutation({
      mutationFn: (id: string) => pedir(`/proveedores/${encodeURIComponent(id)}`, { metodo: 'DELETE' }),
      onSettled: refrescar,
    }),
  };
}
