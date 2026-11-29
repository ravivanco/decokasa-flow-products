import { screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { admin, problema } from '@/test/apiFicticia';
import { definicionFlujoA } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// 2026-11-29: tras conectar Google Drive o activar el asistente IA se vuelve al Inicio con un aviso. API ficticia.
const avisos = vi.hoisted(() => ({ exito: vi.fn() }));
vi.mock('sonner', async (original) => ({ ...(await original<typeof import('sonner')>()),
  toast: Object.assign(vi.fn(), { success: avisos.exito, error: vi.fn() }) }));
afterEach(() => vi.clearAllMocks());

const configuracion = {
  habilitada: false, motivoDeshabilitada: null, entornoHabilitado: true, modelo: 'gpt-5-mini', disponible: false, version: 3,
  limites: { consultasUsuarioDia: 20, presupuestoMesUsd: '10.00' },
  tarifa: { id: 'tarifa-ficticia', modelo: 'gpt-5-mini', vigenteDesde: '2026-11-22', fuente: 'https://ejemplo.test/precios',
    validada: true, base: { entradaMicroUsdMtok: 250_000, salidaMicroUsdMtok: 2_000_000, lecturaCacheMicroUsdMtok: 25_000 } },
};

function apiAsistente(respuestaActivar: () => Response) {
  const cuerpos: unknown[] = [];
  servidor.use(
    http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(definicionFlujoA)),
    http.get('*/api/v1/asistente/configuracion', () => HttpResponse.json(configuracion)),
    http.get('*/api/v1/asistente/consumo', () => HttpResponse.json({ presupuestoMesUsd: '10.00', consumidoMesUsd: '0.00' })),
    http.patch('*/api/v1/asistente/configuracion', async ({ request }) => { cuerpos.push(await request.json()); return respuestaActivar(); }),
  );
  return cuerpos;
}

describe('Volver al Inicio tras conectar', () => {
  it('al activar el asistente vuelve al Inicio con un aviso', async () => {
    const cuerpos = apiAsistente(() => HttpResponse.json({ ...configuracion, habilitada: true, disponible: true, version: 4 }));
    const app = abrirConSesion(admin, '/configuracion/asistente');

    await app.usuario.click(await screen.findByRole('button', { name: 'Activar asistente' }));

    await waitFor(() => expect(app.router.state.location.pathname).toBe('/inicio'));
    expect(cuerpos).toEqual([{ habilitada: true, version: 3 }]);
    expect(avisos.exito).toHaveBeenCalledWith('Asistente IA activado.', expect.anything());
  });

  it('si el servidor rechaza la activación se queda en la configuración con el error', async () => {
    apiAsistente(() => problema(409, 'VERSION_DESACTUALIZADA', 'Otra persona cambió la configuración.'));
    const app = abrirConSesion(admin, '/configuracion/asistente');

    await app.usuario.click(await screen.findByRole('button', { name: 'Activar asistente' }));

    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(app.router.state.location.pathname).toBe('/configuracion/asistente');
    expect(avisos.exito).not.toHaveBeenCalled();
  });

  it('al volver de Google con ?google=conectado avisa una vez y limpia la dirección', async () => {
    servidor.use(http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(definicionFlujoA)));
    const app = abrirConSesion(admin, '/inicio?google=conectado');

    await waitFor(() => expect(avisos.exito).toHaveBeenCalledWith(
      'Google Drive conectado. Ya se pueden subir documentos.', expect.anything()));
    await waitFor(() => expect(app.router.state.location.search).toBe(''));
    expect(app.router.state.location.pathname).toBe('/inicio');
    expect(avisos.exito).toHaveBeenCalledTimes(1);
  });

  it('en el Inicio normal no muestra el aviso de Google', async () => {
    servidor.use(http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(definicionFlujoA)));
    abrirConSesion(admin, '/inicio');

    expect(await screen.findByRole('heading', { name: /Hola, Admin Prueba/ })).toBeInTheDocument();
    expect(avisos.exito).not.toHaveBeenCalled();
  });
});
