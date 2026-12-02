import { onDocumentUpdated } from "firebase-functions/v2/firestore";
import { logger } from "firebase-functions";
import { getApps, initializeApp } from "firebase-admin/app";
import { DocumentData, DocumentReference, FieldValue, Firestore, getFirestore } from "firebase-admin/firestore";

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

/** Unidades descontadas de una tienda al crear el pedido (crearPedido). */
interface Asignacion {
  varianteId: string;
  tiendaId: string;
  cantidad: number;
}

/**
 * Estados en los que las prendas aún están en la tienda y se pueden devolver
 * al stock. PENDIENTE solo existe en pedidos de prueba anteriores al cambio a
 * "stock solo al pagar".
 */
const ANULABLES_CON_DEVOLUCION = ["APROBADO", "EN_PREPARACION", "PENDIENTE"];

interface Novedad {
  /** Título del aviso en Notificaciones. */
  aviso: string;
  hito: Hito;
}

const texto = (v: unknown): string => (typeof v === "string" ? v.trim() : "");

/** Título y texto del hito (y del aviso) para el nuevo estado del pedido. */
function describirEstado(estado: string, p: DocumentData): { titulo: string; descripcion: string } {
  const recojo = p.tipoEntrega === "recojo";
  switch (estado) {
    case "EN_PREPARACION":
      return { titulo: "En preparación", descripcion: "Estamos preparando tu pedido." };
    case "DESPACHADO": {
      // CA-06: el back-office completa empresaTransporte y numeroSeguimiento.
      const empresa = texto(p.empresaTransporte);
      const guia = texto(p.numeroSeguimiento);
      const detalle = [
        empresa ? `con ${empresa}` : "",
        guia ? `Número de seguimiento: ${guia}.` : "",
      ];
      return {
        titulo: "Pedido despachado",
        descripcion: `Tu pedido va en camino${detalle[0] ? ` ${detalle[0]}` : ""}.${detalle[1] ? ` ${detalle[1]}` : ""}`,
      };
    }
    case "ENTREGADO":
      return recojo
        ? {
            titulo: "Pedido recogido",
            descripcion: `Recogiste tu pedido en ${texto(p.tiendaRecojoNombre) || "la tienda"}.`,
          }
        : {
            titulo: "Pedido entregado",
            descripcion: texto(p.direccionEntrega)
              ? `Tu pedido se entregó en ${texto(p.direccionEntrega)}.`
              : "Tu pedido fue entregado.",
          };
    case "ANULADO": {
      const motivo = texto(p.motivoAnulacion);
      return {
        titulo: "Pedido anulado",
        descripcion:
          `La tienda anuló tu pedido${motivo ? `: ${motivo}` : ""}.` +
          " El pago se devuelve al mismo medio con el que pagaste.",
      };
    }
    default:
      return { titulo: ETIQUETAS[estado] ?? estado, descripcion: `Tu pedido ahora está ${ETIQUETAS[estado] ?? estado}.` };
  }
}

/** CA-07: aviso de recojo con la tienda, su dirección y su horario. */
function describirListoParaRecoger(p: DocumentData): { titulo: string; descripcion: string } {
  const tienda = texto(p.tiendaRecojoNombre) || "la tienda";
  const direccion = texto(p.tiendaRecojoDireccion);
  const horario = texto(p.tiendaRecojoHorario);
  return {
    titulo: "Listo para recoger",
    descripcion:
      `Recoge tu pedido en ${tienda}${direccion ? ` (${direccion})` : ""}.` +
      (horario ? ` Horario: ${horario}.` : ""),
  };
}

/**
 * HU-23 — Seguimiento del pedido.
 *
 * Los pedidos solo los cambia el back-office (consola de Firebase o el script
 * seed/pedido-estado.mjs). Cuando cambia el campo `estado`, o cuando un pedido
 * de recojo se marca `listoParaRecoger`:
 * - CA-04: se agrega el hito a la línea de tiempo con fecha y hora.
 * - CA-05: se crea el aviso en Notificaciones, que enviarPush manda como push.
 * - CA-06: el hito de 'Despachado' lleva la empresa y el número de seguimiento.
 * - CA-07: el aviso de listo para recoger lleva la tienda y su horario.
 * - Al pasar a 'Entregado' se guarda entregadoEnMillis, del que depende el
 *   plazo de 7 días para cambios y devoluciones (HU-24 CA-01).
 * - Si la tienda anula un pedido que aún no se despachó, las unidades vuelven
 *   al stock de la tienda de donde salieron (una sola vez).
 *
 * Su propia escritura no cambia `estado` ni `listoParaRecoger`, así que no se
 * vuelve a disparar.
 */
export const seguirPedido = onDocumentUpdated("clientes/{uid}/pedidos/{pedidoId}", async (event) => {
  const antes = event.data?.before.data();
  const despues = event.data?.after.data();
  if (!antes || !despues) return;

  const { uid, pedidoId } = event.params;
  const estado = String(despues.estado ?? "");
  const numero = String(despues.numeroPedido ?? pedidoId);
  const ahora = Date.now();
  const novedades: Novedad[] = [];

  if (antes.estado !== despues.estado) {
    const { titulo, descripcion } = describirEstado(estado, despues);
    novedades.push({
      aviso: `Pedido ${numero}: ${ETIQUETAS[estado] ?? estado}`,
      hito: { estado, titulo, descripcion, fechaEpochMillis: ahora },
    });
  }

  if (despues.tipoEntrega === "recojo" && despues.listoParaRecoger === true && antes.listoParaRecoger !== true) {
    const { titulo, descripcion } = describirListoParaRecoger(despues);
    novedades.push({
      aviso: `Pedido ${numero}: listo para recoger`,
      hito: { estado, titulo, descripcion, fechaEpochMillis: ahora },
    });
  }

  if (novedades.length === 0) return;

  const db = getFirestore();
  const lote = db.batch();
  const cambios: Record<string, unknown> = {
    hitos: FieldValue.arrayUnion(...novedades.map((n) => n.hito)),
    actualizadoEnMillis: ahora,
  };
  if (estado === "ENTREGADO" && despues.entregadoEnMillis == null) {
    cambios.entregadoEnMillis = ahora;
  }
  lote.update(event.data!.after.ref, cambios);

  for (const n of novedades) {
    lote.set(db.collection("clientes").doc(uid).collection("notificaciones").doc(), {
      tipo: "PEDIDO",
      titulo: n.aviso,
      texto: n.hito.descripcion.slice(0, 500),
      creadaEn: FieldValue.serverTimestamp(),
      leida: false,
      refId: pedidoId,
    });
  }

  await lote.commit();
  logger.info("Novedad de pedido", { uid, pedidoId, de: antes.estado, a: estado, novedades: novedades.length });

  if (antes.estado !== estado && estado === "ANULADO") {
    if (ANULABLES_CON_DEVOLUCION.includes(String(antes.estado))) {
      await devolverStock(db, event.data!.after.ref);
    } else {
      logger.warn("Pedido anulado después de despachado: el stock no se devuelve", { uid, pedidoId, de: antes.estado });
    }
  }
});

/**
 * Devuelve al stock las unidades que crearPedido descontó, por tienda y talla.
 * La marca stockDevuelto evita devolverlas dos veces si la función se reintenta.
 * sincronizarStock no vuelve a escribir porque total y stockTotal ya cuadran.
 */
async function devolverStock(db: Firestore, pedidoRef: DocumentReference): Promise<void> {
  await db.runTransaction(async (tx) => {
    const pedido = await tx.get(pedidoRef);
    if (pedido.get("stockDevuelto") === true) return;

    // Los pedidos creados antes del cambio a "stock solo al pagar" lo guardaban como stockReservado.
    const asignaciones = (pedido.get("stockDescontado") ?? pedido.get("stockReservado") ?? []) as Asignacion[];
    const porVariante = new Map<string, Asignacion[]>();
    for (const a of asignaciones) {
      if (!a?.varianteId || !a?.tiendaId || !(a.cantidad > 0)) continue;
      porVariante.set(a.varianteId, [...(porVariante.get(a.varianteId) ?? []), a]);
    }

    const ids = [...porVariante.keys()];
    const docs = ids.length ? await tx.getAll(...ids.map((id) => db.collection("stock").doc(id))) : [];

    for (const doc of docs) {
      if (!doc.exists) continue;
      const porTienda: Record<string, number> = { ...(doc.get("porTienda") ?? {}) };
      let devueltas = 0;
      for (const a of porVariante.get(doc.id) ?? []) {
        porTienda[a.tiendaId] = (porTienda[a.tiendaId] ?? 0) + a.cantidad;
        devueltas += a.cantidad;
      }
      const total = Object.values(porTienda).reduce((x, y) => x + y, 0);
      tx.update(doc.ref, { porTienda, total, actualizadoEn: FieldValue.serverTimestamp() });

      const prendaId = typeof doc.get("prendaId") === "string" ? doc.get("prendaId") : doc.id.split("_")[0];
      tx.update(db.collection("prendas").doc(prendaId), { stockTotal: FieldValue.increment(devueltas) });
    }

    tx.update(pedidoRef, { stockDevuelto: true });
  });
  logger.info("Stock devuelto por anulación", { pedido: pedidoRef.path });
}
