// Back-office de pedidos para la demo (HU-23): cambia el estado de un pedido
// como lo haría la tienda. La Cloud Function seguirPedido agrega el hito a la
// línea de tiempo, avisa al cliente y, si se anula, devuelve el stock.
//
// Uso (sin --si solo muestra el pedido y lo que haría):
//   node pedido-estado.mjs --produccion --credenciales <clave.json> MV-000012
//   node pedido-estado.mjs --produccion --credenciales <clave.json> MV-000012 EN_PREPARACION --si
//   node pedido-estado.mjs ... MV-000012 DESPACHADO --transporte "Olva Courier" --guia OLVA-123456 --si
//   node pedido-estado.mjs ... MV-000012 --listo-para-recoger --si
//   node pedido-estado.mjs ... MV-000012 ENTREGADO --si
//   node pedido-estado.mjs ... MV-000012 ANULADO --motivo "Sin stock en almacén" --si
//   node pedido-estado.mjs --emulador MV-000012 ...
//
// --credenciales <ruta>  clave de la cuenta de servicio (o GOOGLE_APPLICATION_CREDENTIALS),
//                        siempre fuera del repositorio.

import { cert, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";

const ETIQUETAS = {
  APROBADO: "Aprobado",
  EN_PREPARACION: "En preparación",
  DESPACHADO: "Despachado",
  ENTREGADO: "Entregado",
  ANULADO: "Anulado",
};

// Recorrido permitido. Despachado es solo para despacho a domicilio; con
// recojo el pedido pasa de 'En preparación' a 'Entregado' cuando lo recogen.
const SIGUIENTES = {
  APROBADO: ["EN_PREPARACION", "ANULADO"],
  EN_PREPARACION: ["DESPACHADO", "ENTREGADO", "ANULADO"],
  DESPACHADO: ["ENTREGADO"],
  ENTREGADO: [],
  ANULADO: [],
  // Pedidos de prueba creados antes de quitar el estado 'Pendiente'.
  PENDIENTE: ["ANULADO"],
};

const args = process.argv.slice(2);
const flag = (n) => args.includes(n);
const valor = (n) => {
  const i = args.indexOf(n);
  return i >= 0 ? args[i + 1] : undefined;
};
const conValor = new Set(["--credenciales", "--transporte", "--guia", "--motivo"]);
const posicionales = args.filter((a, i) => !a.startsWith("--") && !conValor.has(args[i - 1]));

function salir(mensaje) {
  console.error(mensaje);
  process.exit(1);
}

const emulador = flag("--emulador");
const produccion = flag("--produccion");
if (emulador === produccion) salir("Indica el destino: --emulador o --produccion.");

const [numeroArg, nuevoEstadoArg] = posicionales;
if (!numeroArg) salir("Indica el número de pedido, por ejemplo MV-000012.");
const numero = numeroArg.toUpperCase();
const nuevoEstado = nuevoEstadoArg?.toUpperCase();
const listo = flag("--listo-para-recoger");
if (nuevoEstado && !ETIQUETAS[nuevoEstado]) salir(`Estado desconocido: ${nuevoEstadoArg}. Usa ${Object.keys(ETIQUETAS).join(", ")}.`);

if (emulador) {
  process.env.FIRESTORE_EMULATOR_HOST ??= "127.0.0.1:8080";
} else {
  const credenciales = valor("--credenciales") ?? process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (!credenciales) salir("Indica la clave de la cuenta de servicio con --credenciales <ruta>.");
  process.env.GOOGLE_APPLICATION_CREDENTIALS = credenciales;
}
initializeApp({
  projectId: emulador ? "demo-modaviva" : "modaviva-dsm",
  ...(emulador ? {} : { credential: cert(process.env.GOOGLE_APPLICATION_CREDENTIALS) }),
});
const db = getFirestore();

// El id del pedido se deriva de su número (crearPedido); se busca en cada
// cliente para no necesitar un índice de grupo de colecciones.
const pedidoId = `ped_${numero.toLowerCase()}`;
const clientes = await db.collection("clientes").listDocuments();
const encontrados = (
  await Promise.all(clientes.map((c) => c.collection("pedidos").doc(pedidoId).get()))
).filter((d) => d.exists);
if (encontrados.length === 0) salir(`No existe el pedido ${numero}.`);
const doc = encontrados[0];
const p = doc.data();

const recojo = p.tipoEntrega === "recojo";
console.log(`Pedido ${p.numeroPedido} (${doc.ref.path})`);
console.log(`  Estado:   ${ETIQUETAS[p.estado] ?? p.estado}`);
console.log(`  Entrega:  ${recojo ? `recojo en ${p.tiendaRecojoNombre ?? "tienda"}` : `despacho a ${p.distrito ?? ""}`}`);
console.log(`  Total:    S/ ${Number(p.total ?? 0).toFixed(2)}`);
if (recojo) console.log(`  Listo para recoger: ${p.listoParaRecoger ? "sí" : "no"}`);

const permitidos = SIGUIENTES[p.estado] ?? [];
if (!nuevoEstado && !listo) {
  console.log(`  Puede pasar a: ${permitidos.map((e) => ETIQUETAS[e]).join(", ") || "ninguno (estado final)"}`);
  process.exit(0);
}

const cambios = {};
if (nuevoEstado) {
  if (!permitidos.includes(nuevoEstado)) {
    salir(`No se puede pasar de ${ETIQUETAS[p.estado] ?? p.estado} a ${ETIQUETAS[nuevoEstado]}.`);
  }
  if (nuevoEstado === "DESPACHADO") {
    if (recojo) salir("Un pedido de recojo no se despacha: márcalo --listo-para-recoger y luego ENTREGADO.");
    const transporte = valor("--transporte");
    const guia = valor("--guia");
    if (!transporte || !guia) salir("Para despachar indica --transporte <empresa> y --guia <número de seguimiento>.");
    cambios.empresaTransporte = transporte;
    cambios.numeroSeguimiento = guia;
  }
  if (nuevoEstado === "ANULADO" && valor("--motivo")) cambios.motivoAnulacion = valor("--motivo");
  cambios.estado = nuevoEstado;
}
if (listo) {
  if (!recojo) salir("Solo un pedido de recojo en tienda se marca listo para recoger.");
  if ((cambios.estado ?? p.estado) !== "EN_PREPARACION") salir("Márcalo listo para recoger cuando esté 'En preparación'.");
  if (p.listoParaRecoger) salir("El pedido ya está marcado listo para recoger.");
  cambios.listoParaRecoger = true;
}

console.log("\nCambios:", cambios);
if (!flag("--si")) {
  console.log("Vista previa. Agrega --si para aplicarlos.");
  process.exit(0);
}
await doc.ref.update(cambios);
console.log("Listo. seguirPedido registrará el hito y avisará al cliente.");
