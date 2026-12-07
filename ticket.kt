package com.angel.modelos

import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun textoTicket(p: Pedido): String = buildString {
    val f = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(p.fecha))
    appendLine("TICKET DE COMPRA")
    appendLine("Turno #${p.turno} - ${p.cliente}")
    appendLine(f)
    appendLine("------------------------")
    p.items.forEach {
        appendLine("${it.cantidad}x ${it.nombre}  ${(it.precio * it.cantidad).money()}")
        if (it.notas.isNotBlank()) appendLine("   - ${it.notas}")
    }
    appendLine("------------------------")
    appendLine("TOTAL: ${p.total.money()}")
    appendLine("Pago: ${p.metodoPago.etiqueta}")
    if (p.metodoPago == MetodoPago.EFECTIVO) {
        appendLine("Recibido: ${p.pagoRecibido.money()}")
        appendLine("Cambio: ${p.cambio.money()}")
    }
    appendLine("Gracias por tu compra")
}

/** Abre el selector de Android: WhatsApp, SMS, correo, etc. */
fun compartirTicket(context: Context, p: Pedido) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, textoTicket(p))
    }
    context.startActivity(
        Intent.createChooser(intent, "Enviar ticket").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}