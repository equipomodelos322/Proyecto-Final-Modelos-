package com.angel.modelos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun colorEstado(e: EstadoPedido): Color = when (e) {
    EstadoPedido.RECIBIDO -> Color(0xFFF59E0B)
    EstadoPedido.EN_PREPARACION -> Color(0xFF2563EB)
    EstadoPedido.LISTO -> Color(0xFF16A34A)
    EstadoPedido.ENTREGADO -> Color(0xFF6B7280)
}

@Composable
fun EstadoChip(e: EstadoPedido) {
    Text(
        e.etiqueta,
        color = Color.White,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .background(colorEstado(e), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
fun PedidoCard(
    p: Pedido,
    modifier: Modifier = Modifier,
    acciones: @Composable ColumnScope.() -> Unit = {}
) {
    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(p.fecha))
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    "#${p.turno} - ${p.cliente}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                EstadoChip(p.estado)
            }
            Text(
                "$hora - ${p.metodoPago.etiqueta} - ${p.total.money()}",
                style = MaterialTheme.typography.bodyMedium
            )
            HorizontalDivider()
            p.items.forEach {
                Text("${it.cantidad}x ${it.nombre}", style = MaterialTheme.typography.titleMedium)
                if (it.notas.isNotBlank()) {
                    Text("   NOTA: ${it.notas}", color = MaterialTheme.colorScheme.error)
                }
            }
            acciones()
        }
    }
}