package com.angel.modelos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme { Surface(Modifier.fillMaxSize()) { App() } }
        }
    }
}

@Composable
fun App() {
    var sesion by remember { mutableStateOf<Sesion>(Sesion.Cargando) }

    LaunchedEffect(Unit) { sesion = Repo.sesionActual() }

    val salir = { Repo.logout(); sesion = Sesion.SinSesion }

    when (val s = sesion) {
        Sesion.Cargando -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        Sesion.SinSesion -> LoginScreen { email, pass ->
            try {
                Repo.login(email, pass)
                sesion = Repo.sesionActual()
                if (sesion is Sesion.SinSesion) "Tu usuario no tiene rol asignado" else null
            } catch (e: Exception) {
                "Correo o contraseña incorrectos"
            }
        }
        is Sesion.Activa -> when (s.rol) {
            Rol.ADMIN -> AdminConUsuarios(onSalir = salir)
            Rol.COCINERO -> CocineroScreen(onSalir = salir)
        }
    }
}

// Pantalla de admin + boton flotante para administrar usuarios
@Composable
fun AdminConUsuarios(onSalir: () -> Unit) {
    var verUsuarios by remember { mutableStateOf(false) }
    if (verUsuarios) {
        UsuariosScreen(onVolver = { verUsuarios = false })
    } else {
        Box(Modifier.fillMaxSize()) {
            AdminScreen(onSalir = onSalir)
            ExtendedFloatingActionButton(
                onClick = { verUsuarios = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 104.dp)
            ) { Text("Usuarios") }
        }
    }
}

@Composable
fun LoginScreen(onLogin: suspend (String, String) -> String?) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Hamburguesas", style = MaterialTheme.typography.headlineLarge)
            Text("Inicia sesión para continuar")
            OutlinedTextField(
                email, { email = it }, label = { Text("Correo") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                pass, { pass = it }, label = { Text("Contraseña") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation()
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    scope.launch {
                        cargando = true
                        error = onLogin(email, pass)
                        cargando = false
                    }
                },
                enabled = !cargando && email.isNotBlank() && pass.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (cargando) "Entrando..." else "Entrar") }
        }
    }
}