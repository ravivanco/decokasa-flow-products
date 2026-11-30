import { setupServer } from 'msw/node';
import { http, HttpResponse } from 'msw';
import { flujoBReal } from './flujosFase6';
import { sinSesionGuardada } from './apiFicticia';
import { estadisticasVacias } from './estadisticasFicticias';

// Servidor MSW de las pruebas: cada prueba registra las respuestas de la API que necesita con servidor.use(...).
// Por defecto no hay sesión que recuperar (/auth/renovar responde 401, como sin cookie). Una llamada sin respuesta
// registrada es un error, para no esconder llamadas inesperadas.
export const servidor = setupServer(
  sinSesionGuardada(),
  http.get('*/api/v1/flujos/EC/B', () => HttpResponse.json(flujoBReal)),
  // Superficies nuevas: los casos que las ejercitan reemplazan estos vacíos explícitos.
  http.get('*/api/v1/estadisticas/pedidos', ({ request }) =>
    HttpResponse.json(estadisticasVacias(Number(new URL(request.url).searchParams.get('anio'))))),
  http.get('*/api/v1/alertas', () => HttpResponse.json([])),
  // ADR-0032: la campana y Mi bandeja piden los avisos de etapa en cada pantalla con sesión.
  http.get('*/api/v1/avisos', () =>
    HttpResponse.json({ avisos: [], noLeidos: 0, leidasHasta: '2026-10-27T00:00:00Z' })),
  http.post('*/api/v1/avisos/leidos', () => HttpResponse.json({ leidasHasta: '2026-10-27T00:00:00Z' })),
  http.get('*/api/v1/pedidos/:id/documentos', () => HttpResponse.json([])),
  // ADR-0035: un pedido de las versiones anteriores no gestiona BL ni tiene checklist ni alertas simuladas.
  http.get('*/api/v1/pedidos/:id/embarques', () => HttpResponse.json({
    gestionaEmbarques: false, apruebaEmbarques: false, puedeEditar: false, puedeRevisar: false, transitoDias: null,
    bls: [], envios: [],
  })),
  http.get('*/api/v1/pedidos/:id/checklist-documentos', () => HttpResponse.json({
    aplica: false, pendienteDefinicion: false, total: 0, confirmados: 0, requisitos: [],
  })),
  http.get('*/api/v1/pedidos/:id/alertas-simuladas', () => HttpResponse.json([])),
  // V44 (2026-11-29): la lista de proveedores que se elige en cada BL.
  http.get('*/api/v1/proveedores', () => HttpResponse.json([
    { id: '01a14000-0000-7000-8000-000000000001', nombre: 'DECOKASA' },
    { id: '01a14000-0000-7000-8000-000000000002', nombre: 'Latinoamérica' },
  ])),
  http.get('*/api/v1/pedidos/:id/carpeta-drive', ({ params }) => HttpResponse.json({
    pedidoId: params.id, estado: 'SIN_PROGRAMAR', intentos: 0, ultimoError: null, programadaEn: null, creadaEn: null,
  })),
);
