package com.angel.modelos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsuariosScreen(onVolver: () -> Unit) {
    BackHandler(onBack = onVolver)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Usuarios") },
                actions = { TextButton(onClick = onVolver) { Text("Volver") } }
            )
        }
    ) { pad ->
        UsuariosContent(Modifier.padding(pad))
    }
}

@Composable
fun UsuariosContent(modifier: Modifier = Modifier) {
    val flow = remember { Repo.usuarios() }
    val usuarios by flow.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val miUid = remember { Repo.uidActual() }

    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var rol by remember { mutableStateOf(Rol.COCINERO) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }

    LazyColumn(
        modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nuevo usuario", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        email, { email = it }, label = { Text("Correo") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        pass, { pass = it }, label = { Text("Contraseña (mínimo 6)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Rol.entries.forEach { r ->
                            FilterChip(
                                selected = rol == r,
                                onClick = { rol = r },
                                label = { Text(r.name) }
                            )
                        }
                    }
                    mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    Button(
                        onClick = {
                            scope.launch {
                                cargando = true
                                mensaje = try {
                                    Repo.crearUsuario(email, pass, rol)
                                    email = ""
                                    pass = ""
                                    "Usuario creado"
                                } catch (e: FirebaseAuthUserCollisionException) {
                                    "Ese correo ya está registrado"
                                } catch (e: FirebaseAuthWeakPasswordException) {
                                    "La contraseña debe tener al menos 6 caracteres"
                                } catch (e: Exception) {
                                    "No se pudo crear: ${e.message}"
                                }
                                cargando = false
                            }
                        },
                        enabled = !cargando && email.isNotBlank() && pass.length >= 6,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (cargando) "Creando..." else "Crear usuario") }
                }
            }
        }
        item { Text("Usuarios con acceso", style = MaterialTheme.typography.titleMedium) }
        items(usuarios, key = { it.id }) { u ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(u.email.ifBlank { "(sin correo)" })
                        Text(u.rol.uppercase(), style = MaterialTheme.typography.labelLarge)
                    }
                    if (u.id != miUid) {
                        TextButton(onClick = { scope.launch { Repo.quitarAcceso(u.id) } }) {
                            Text("Quitar acceso")
                        }
                    }
                }
            }
        }
    }
}