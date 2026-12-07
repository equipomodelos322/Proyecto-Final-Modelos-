package com.angel.modelos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CocineroScreen(onSalir: () -> Unit) {
    val flow = remember { Repo.pedidos() }
    val pedidos by flow.collectAsState(emptyList())
    val activos = pedidos.filter { it.estado != EstadoPedido.ENTREGADO }.sortedBy { it.fecha }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cocina - ${activos.size} pendientes") },
                actions = { TextButton(onClick = onSalir) { Text("Salir") } }
            )
        }
    ) { pad ->
        if (activos.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad), Alignment.Center) {
                Text("Sin pedidos pendientes", style = MaterialTheme.typography.titleLarge)
            }
        } else {
            LazyColumn(
                Modifier.padding(pad),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(activos, key = { it.id }) { p ->
                    PedidoCard(p) {
                        val sig = p.estado.siguiente()
                        if (sig != null) {
                            Button(
                                onClick = { scope.launch { Repo.actualizarEstado(p.id, sig) } },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Marcar: ${sig.etiqueta}") }
                        }
                    }
                }
            }
        }
    }
}