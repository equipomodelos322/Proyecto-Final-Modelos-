package com.angel.modelos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(onSalir: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Administrador") },
                actions = { TextButton(onClick = onSalir) { Text("Salir") } }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.ShoppingCart, null) }, label = { Text("Nuevo pedido") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Done, null) }, label = { Text("Pedidos") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Menu, null) }, label = { Text("Menu") })
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> TomarPedidoScreen()
                1 -> PedidosAdminScreen()
                else -> MenuAdminScreen()
            }
        }
    }
}

// ======================= TOMAR PEDIDO Y COBRAR =======================
@Composable
fun TomarPedidoScreen() {
    val flow = remember { Repo.productos() }
    val productos by flow.collectAsState(emptyList())
    val carrito = remember { mutableStateMapOf<String, ItemPedido>() }
    var cliente by remember { mutableStateOf("") }
    var metodo by remember { mutableStateOf(MetodoPago.EFECTIVO) }
    var recibido by remember { mutableStateOf("") }
    var creado by remember { mutableStateOf<Pedido?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val total = carrito.values.sumOf { it.precio * it.cantidad }
    val recibidoNum = recibido.toDoubleOrNull() ?: 0.0
    val puedeCobrar = carrito.isNotEmpty() && !guardando &&
            (metodo != MetodoPago.EFECTIVO || recibidoNum >= total)

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Menu", style = MaterialTheme.typography.titleLarge) }
        items(productos.filter { it.activo }, key = { it.id }) { p ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(p.nombre, style = MaterialTheme.typography.titleMedium)
                        Text(p.precio.money())
                    }
                    FilledTonalButton(onClick = {
                        val actual = carrito[p.id] ?: ItemPedido(p.id, p.nombre, p.precio, 0)
                        carrito[p.id] = actual.copy(cantidad = actual.cantidad + 1)
                    }) { Text("Agregar") }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
        item { Text("Pedido actual", style = MaterialTheme.typography.titleLarge) }
        if (carrito.isEmpty()) item { Text("Aun no hay productos") }

        items(carrito.values.toList(), key = { "c" + it.productoId }) { linea ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(linea.nombre, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = {
                            if (linea.cantidad <= 1) carrito.remove(linea.productoId)
                            else carrito[linea.productoId] = linea.copy(cantidad = linea.cantidad - 1)
                        }) { Text("-") }
                        Text("  ${linea.cantidad}  ", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = {
                            carrito[linea.productoId] = linea.copy(cantidad = linea.cantidad + 1)
                        }) { Text("+") }
                    }
                    OutlinedTextField(
                        linea.notas,
                        { n -> carrito[linea.productoId] = linea.copy(notas = n) },
                        label = { Text("Notas (sin cebolla, sin queso...)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                cliente, { cliente = it },
                label = { Text("Nombre del cliente (opcional)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Text("Metodo de pago", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetodoPago.entries.forEach { m ->
                    FilterChip(metodo == m, { metodo = m }, label = { Text(m.etiqueta) })
                }
            }
        }
        if (metodo == MetodoPago.EFECTIVO) {
            item {
                OutlinedTextField(
                    recibido, { recibido = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Efectivo recibido") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (recibidoNum >= total && total > 0)
                    Text("Cambio: ${(recibidoNum - total).money()}", fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text(
                "TOTAL: ${total.money()}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    scope.launch {
                        guardando = true; error = null
                        try {
                            creado = Repo.crearPedido(cliente, carrito.values.toList(), metodo, recibidoNum)
                            carrito.clear(); cliente = ""; recibido = ""
                        } catch (e: Exception) {
                            error = "No se pudo guardar el pedido. Revisa tu conexion."
                        }
                        guardando = false
                    }
                },
                enabled = puedeCobrar,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text(if (guardando) "Guardando..." else "COBRAR Y ENVIAR A COCINA") }
            Spacer(Modifier.height(24.dp))
        }
    }

    creado?.let { p ->
        AlertDialog(
            onDismissRequest = { creado = null },
            title = { Text("Pedido #${p.turno} enviado a cocina") },
            text = {
                Text(
                    "Total ${p.total.money()} - ${p.metodoPago.etiqueta}" +
                            if (p.cambio > 0) "\nCambio: ${p.cambio.money()}" else ""
                )
            },
            confirmButton = { Button({ compartirTicket(context, p) }) { Text("Enviar ticket") } },
            dismissButton = { TextButton({ creado = null }) { Text("Cerrar") } }
        )
    }
}

// ======================= PEDIDOS (ADMIN) =======================
@Composable
fun PedidosAdminScreen() {
    val flow = remember { Repo.pedidos() }
    val pedidos by flow.collectAsState(emptyList())
    var soloActivos by remember { mutableStateOf(true) }
    val context = LocalContext.current

    val inicioDia = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val hoy = pedidos.filter { it.fecha >= inicioDia }
    val vendido = hoy.sumOf { it.total }
    val lista = (if (soloActivos) hoy.filter { it.estado != EstadoPedido.ENTREGADO } else hoy)
        .sortedByDescending { it.fecha }

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Ventas de hoy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        vendido.money(),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${hoy.size} pedidos")
                    MetodoPago.entries.forEach { m ->
                        val t = hoy.filter { it.metodoPago == m }.sumOf { it.total }
                        Text("${m.etiqueta}: ${t.money()}")
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(soloActivos, { soloActivos = true }, label = { Text("Activos") })
                FilterChip(!soloActivos, { soloActivos = false }, label = { Text("Todos hoy") })
            }
        }
        items(lista, key = { it.id }) { p ->
            PedidoCard(p) {
                OutlinedButton({ compartirTicket(context, p) }, Modifier.fillMaxWidth()) {
                    Text("Reenviar ticket")
                }
            }
        }
    }
}

// ======================= MENU (ADMIN) =======================
@Composable
fun MenuAdminScreen() {
    val flow = remember { Repo.productos() }
    val productos by flow.collectAsState(emptyList())
    var editando by remember { mutableStateOf<Producto?>(null) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (productos.isEmpty()) item { Text("Aun no hay productos. Toca + para agregar.") }
            items(productos, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nombre, style = MaterialTheme.typography.titleMedium)
                            Text(p.precio.money() + if (!p.activo) " - (oculto)" else "")
                        }
                        Switch(p.activo, { v -> scope.launch { Repo.guardarProducto(p.copy(activo = v)) } })
                        IconButton({ editando = p }) { Icon(Icons.Default.Edit, "Editar") }
                        IconButton({ scope.launch { Repo.eliminarProducto(p.id) } }) {
                            Icon(Icons.Default.Delete, "Eliminar")
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { editando = Producto() },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) { Icon(Icons.Default.Add, "Agregar") }
    }

    editando?.let { p ->
        var nombre by remember(p) { mutableStateOf(p.nombre) }
        var precio by remember(p) { mutableStateOf(if (p.precio == 0.0) "" else p.precio.toString()) }
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text(if (p.id.isEmpty()) "Nuevo producto" else "Editar producto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(
                        precio, { precio = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Precio") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = nombre.isNotBlank() && (precio.toDoubleOrNull() ?: 0.0) > 0,
                    onClick = {
                        scope.launch {
                            Repo.guardarProducto(p.copy(nombre = nombre.trim(), precio = precio.toDouble()))
                            editando = null
                        }
                    }
                ) { Text("Guardar") }
            },
            dismissButton = { TextButton({ editando = null }) { Text("Cancelar") } }
        )
    }
}