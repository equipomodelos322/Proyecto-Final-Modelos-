package com.angel.modelos

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale

// ======================= ENUMS =======================
enum class MetodoPago(val etiqueta: String) {
    EFECTIVO("Efectivo"),
    TARJETA("Tarjeta"),
    TRANSFERENCIA("Transferencia")
}

enum class EstadoPedido(val etiqueta: String) {
    RECIBIDO("Recibido"),
    EN_PREPARACION("En preparacion"),
    LISTO("Listo"),
    ENTREGADO("Entregado");

    fun siguiente(): EstadoPedido? = when (this) {
        RECIBIDO -> EN_PREPARACION
        EN_PREPARACION -> LISTO
        LISTO -> ENTREGADO
        ENTREGADO -> null
    }
}

enum class Rol { ADMIN, COCINERO }

sealed class Sesion {
    object Cargando : Sesion()
    object SinSesion : Sesion()
    data class Activa(val rol: Rol) : Sesion()
}

// ======================= MODELOS =======================
// Todos con valores por defecto: Firestore necesita un constructor vacio.
data class Producto(
    @DocumentId val id: String = "",
    val nombre: String = "",
    val precio: Double = 0.0,
    val activo: Boolean = true
)

data class Usuario(
    @DocumentId val id: String = "",
    val email: String = "",
    val rol: String = ""
)

data class ItemPedido(
    val productoId: String = "",
    val nombre: String = "",
    val precio: Double = 0.0,
    val cantidad: Int = 0,
    val notas: String = ""
)

data class Pedido(
    @DocumentId val id: String = "",
    val turno: Int = 0,
    val cliente: String = "",
    val items: List<ItemPedido> = emptyList(),
    val metodoPago: MetodoPago = MetodoPago.EFECTIVO,
    val total: Double = 0.0,
    val pagoRecibido: Double = 0.0,
    val cambio: Double = 0.0,
    val estado: EstadoPedido = EstadoPedido.RECIBIDO,
    val fecha: Long = 0L
)

// ======================= UTILIDADES =======================
fun Double.money(): String = String.format(Locale.US, "$%,.2f", this)

// ======================= REPOSITORIO (FIREBASE) =======================
object Repo {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    // --- Sesion ---
    suspend fun login(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email.trim(), pass).await()
    }

    fun logout() = auth.signOut()

    fun uidActual(): String? = auth.currentUser?.uid

    // El rol vive en Firestore: coleccion "usuarios", documento = uid, campo "rol" = "ADMIN" o "COCINERO"
    suspend fun sesionActual(): Sesion {
        val user = auth.currentUser ?: return Sesion.SinSesion
        val texto = try {
            db.collection("usuarios").document(user.uid).get().await().getString("rol")
        } catch (e: Exception) {
            android.util.Log.e("ROL", "Error leyendo rol. UID=${user.uid}", e)
            null
        }
        val rol = runCatching { Rol.valueOf(texto.orEmpty().trim().uppercase()) }.getOrNull()
        return if (rol != null) Sesion.Activa(rol) else Sesion.SinSesion
    }

    // --- Usuarios (solo admin) ---
    fun usuarios(): Flow<List<Usuario>> = callbackFlow {
        val reg = db.collection("usuarios")
            .addSnapshotListener { snap, _ ->
                if (snap != null) trySend(snap.toObjects(Usuario::class.java))
            }
        awaitClose { reg.remove() }
    }

    // Crea la cuenta con una segunda instancia de Firebase para no cerrar la sesion del admin
    suspend fun crearUsuario(email: String, pass: String, rol: Rol) {
        val principal = FirebaseApp.getInstance()
        val secundaria = try {
            FirebaseApp.getInstance("registro")
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(principal.applicationContext, principal.options, "registro")
        }
        val authSec = FirebaseAuth.getInstance(secundaria)
        val uid = authSec.createUserWithEmailAndPassword(email.trim(), pass).await().user!!.uid
        authSec.signOut()
        db.collection("usuarios").document(uid)
            .set(mapOf("email" to email.trim(), "rol" to rol.name)).await()
    }

    // Quita el acceso: sin documento de rol, la app no lo deja entrar
    suspend fun quitarAcceso(uid: String) {
        db.collection("usuarios").document(uid).delete().await()
    }

    // --- Productos ---
    fun productos(): Flow<List<Producto>> = callbackFlow {
        val reg = db.collection("productos").orderBy("nombre")
            .addSnapshotListener { snap, _ ->
                if (snap != null) trySend(snap.toObjects(Producto::class.java))
            }
        awaitClose { reg.remove() }
    }

    suspend fun guardarProducto(p: Producto) {
        val col = db.collection("productos")
        val ref = if (p.id.isEmpty()) col.document() else col.document(p.id)
        ref.set(p).await()
    }

    suspend fun eliminarProducto(id: String) {
        db.collection("productos").document(id).delete().await()
    }

    // --- Pedidos ---
    fun pedidos(): Flow<List<Pedido>> = callbackFlow {
        val reg = db.collection("pedidos")
            .orderBy("fecha", Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snap, _ ->
                if (snap != null) trySend(snap.toObjects(Pedido::class.java))
            }
        awaitClose { reg.remove() }
    }

    suspend fun crearPedido(
        cliente: String,
        items: List<ItemPedido>,
        metodo: MetodoPago,
        recibido: Double
    ): Pedido {
        val total = items.sumOf { it.precio * it.cantidad }
        val cambio = if (metodo == MetodoPago.EFECTIVO) (recibido - total).coerceAtLeast(0.0) else 0.0

        // Numero de turno consecutivo con una transaccion
        val contador = db.collection("meta").document("contador")
        val turno = db.runTransaction { tx ->
            val actual = tx.get(contador).getLong("turno") ?: 0L
            tx.set(contador, mapOf("turno" to actual + 1))
            (actual + 1).toInt()
        }.await()

        val ref = db.collection("pedidos").document()
        val pedido = Pedido(
            id = ref.id,
            turno = turno,
            cliente = cliente.trim().ifBlank { "Mostrador" },
            items = items,
            metodoPago = metodo,
            total = total,
            pagoRecibido = if (metodo == MetodoPago.EFECTIVO) recibido else total,
            cambio = cambio,
            estado = EstadoPedido.RECIBIDO,
            fecha = System.currentTimeMillis()
        )
        ref.set(pedido).await()
        return pedido
    }

    suspend fun actualizarEstado(id: String, estado: EstadoPedido) {
        db.collection("pedidos").document(id).update("estado", estado.name).await()
    }
}