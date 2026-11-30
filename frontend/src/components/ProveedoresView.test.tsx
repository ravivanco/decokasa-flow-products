import '@/test/radix';
import { screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { admin, ana, problema } from '@/test/apiFicticia';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// Proveedores del BL (V44, 2026-11-29): la admin los crea, cambia y elimina. API ficticia.
function api() {
  let lista = [
    { id: 'p-1', nombre: 'DECOKASA' },
    { id: 'p-2', nombre: 'Latinoamérica' },
  ];
  const llamadas: string[] = [];
  servidor.use(
    http.get('*/api/v1/proveedores', () => HttpResponse.json(lista)),
    http.post('*/api/v1/proveedores', async ({ request }) => {
      const { nombre } = await request.json() as { nombre: string };
      llamadas.push(`POST ${nombre}`);
      if (nombre.toLowerCase() === 'decokasa') return problema(409, 'DUPLICADO', 'Ya hay un proveedor con ese nombre.');
      const nuevo = { id: 'p-3', nombre };
      lista = [...lista, nuevo];
      return HttpResponse.json(nuevo, { status: 201 });
    }),
    http.patch('*/api/v1/proveedores/:id', async ({ params, request }) => {
      const { nombre } = await request.json() as { nombre: string };
      llamadas.push(`PATCH ${String(params.id)} ${nombre}`);
      lista = lista.map((p) => (p.id === params.id ? { ...p, nombre } : p));
      return HttpResponse.json({ id: params.id, nombre });
    }),
    http.delete('*/api/v1/proveedores/:id', ({ params }) => {
      llamadas.push(`DELETE ${String(params.id)}`);
      lista = lista.filter((p) => p.id !== params.id);
      return new HttpResponse(null, { status: 204 });
    }),
  );
  return llamadas;
}

describe('Proveedores (admin)', () => {
  it('lista, agrega, cambia el nombre y elimina', async () => {
    const llamadas = api();
    const app = abrirConSesion(admin, '/proveedores');

    expect(await screen.findByRole('cell', { name: 'DECOKASA' })).toBeInTheDocument();
    expect(screen.getByRole('cell', { name: 'Latinoamérica' })).toBeInTheDocument();

    await app.usuario.type(screen.getByLabelText('Nuevo proveedor'), 'Fábrica Ficticia');
    await app.usuario.click(screen.getByRole('button', { name: 'Agregar' }));
    expect(await screen.findByRole('cell', { name: 'Fábrica Ficticia' })).toBeInTheDocument();

    await app.usuario.click(screen.getByRole('button', { name: 'Editar Fábrica Ficticia' }));
    const edicion = await screen.findByRole('dialog', { name: 'Editar proveedor' });
    await app.usuario.clear(within(edicion).getByLabelText('Nombre'));
    await app.usuario.type(within(edicion).getByLabelText('Nombre'), 'Fábrica Nueva');
    await app.usuario.click(within(edicion).getByRole('button', { name: 'Guardar' }));
    expect(await screen.findByRole('cell', { name: 'Fábrica Nueva' })).toBeInTheDocument();

    await app.usuario.click(screen.getByRole('button', { name: 'Eliminar Fábrica Nueva' }));
    const confirmar = await screen.findByRole('dialog', { name: '¿Eliminar Fábrica Nueva?' });
    await app.usuario.click(within(confirmar).getByRole('button', { name: 'Eliminar' }));
    await waitFor(() => expect(screen.queryByRole('cell', { name: 'Fábrica Nueva' })).not.toBeInTheDocument());

    expect(llamadas).toEqual(['POST Fábrica Ficticia', 'PATCH p-3 Fábrica Nueva', 'DELETE p-3']);
  });

  it('un nombre repetido se señala en el campo y no se agrega', async () => {
    api();
    const app = abrirConSesion(admin, '/proveedores');

    await app.usuario.type(await screen.findByLabelText('Nuevo proveedor'), 'decokasa');
    await app.usuario.click(screen.getByRole('button', { name: 'Agregar' }));

    expect(await screen.findByText('Ya hay un proveedor con ese nombre.')).toBeInTheDocument();
    expect(screen.getAllByRole('row')).toHaveLength(3); // cabecera + 2
  });

  it('otro rol no ve la página ni el enlace del menú', async () => {
    api();
    abrirConSesion({ ...ana, roles: ['compras_china'] }, '/proveedores');

    expect(await screen.findByRole('heading', { name: /Sin permiso/i })).toBeInTheDocument();
    const menu = screen.getByRole('navigation', { name: 'Menú principal' });
    expect(within(menu).queryByRole('link', { name: 'Proveedores' })).not.toBeInTheDocument();
  });
});
