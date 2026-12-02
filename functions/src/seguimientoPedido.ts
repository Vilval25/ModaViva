import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { logger } from "firebase-functions";
import { getApps, initializeApp } from "firebase-admin/app";
import { DocumentData, FieldValue, getFirestore } from "firebase-admin/firestore";

if (!getApps().length) {
  initializeApp();
}

const ETIQUETAS: Record<string, string> = {
  APROBADO: "Aprobado",
  EN_PREPARACION: "En preparación",
  DESPACHADO: "Despachado",
  ENTREGADO: "Entregado",
  ANULADO: "Anulado",
};

interface Hito {
  estado: string;
  titulo: string;
  descripcion: string;
  fechaEpochMillis: number;
}

/** Título y texto del hito (y del aviso) para el nuevo estado del pedido. */
function describirEstado(estado: string, p: DocumentData): { titulo: string; descripcion: string } {
  switch (estado) {
    case "EN_PREPARACION":
      return { titulo: "En preparación", descripcion: "Estamos preparando tu pedido." };
    case "DESPACHADO":
      return { titulo: "Pedido despachado", descripcion: "Tu pedido va en camino." };
    case "ENTREGADO":
      return { titulo: "Pedido entregado", descripcion: "Tu pedido fue entregado." };
    case "ANULADO":
      return { titulo: "Pedido anulado", descripcion: "La tienda anuló tu pedido." };
    default:
      return { titulo: ETIQUETAS[estado] ?? estado, descripcion: `Tu pedido ahora está ${ETIQUETAS[estado] ?? estado}.` };
  }
}

/**
 * HU-23 — Seguimiento del pedido.
 *
 * Los pedidos solo los cambia el back-office (consola de Firebase o el script
 * seed/pedido-estado.mjs). Cuando cambia el campo `estado`:
 * - CA-04: se agrega el hito a la línea de tiempo con fecha y hora.
 * - CA-05: se crea el aviso en Notificaciones, que enviarPush manda como push.
 *
 * Su propia escritura no cambia `estado`, así que no se vuelve a disparar.
 */
export const seguirPedido = onDocumentUpdated("clientes/{uid}/pedidos/{pedidoId}", async (event) => {
  const antes = event.data?.before.data();
  const despues = event.data?.after.data();
  if (!antes || !despues || antes.estado === despues.estado) return;

  const { uid, pedidoId } = event.params;
  const estado = String(despues.estado ?? "");
  const numero = String(despues.numeroPedido ?? pedidoId);
  const ahora = Date.now();
  const { titulo, descripcion } = describirEstado(estado, despues);

  const hito: Hito = { estado, titulo, descripcion, fechaEpochMillis: ahora };
  const db = getFirestore();
  const lote = db.batch();

  lote.update(event.data!.after.ref, {
    hitos: FieldValue.arrayUnion(hito),
    actualizadoEnMillis: ahora,
  });

  lote.set(db.collection("clientes").doc(uid).collection("notificaciones").doc(), {
    tipo: "PEDIDO",
    titulo: `Pedido ${numero}: ${ETIQUETAS[estado] ?? estado}`,
    texto: descripcion.slice(0, 500),
    creadaEn: FieldValue.serverTimestamp(),
    leida: false,
    refId: pedidoId,
  });

  await lote.commit();
  logger.info("Cambio de estado de pedido", { uid, pedidoId, de: antes.estado, a: estado });
});
