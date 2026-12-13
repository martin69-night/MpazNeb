package cl.duoc.mpazneb.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.mpazneb.model.CURSOS
import cl.duoc.mpazneb.model.PERFILES_REGISTRO
import cl.duoc.mpazneb.model.Perfil
import cl.duoc.mpazneb.model.etiquetaCurso
import cl.duoc.mpazneb.model.rol
import cl.duoc.mpazneb.ui.components.BotonPrincipal
import cl.duoc.mpazneb.ui.components.CampoTexto
import cl.duoc.mpazneb.ui.components.DialogoCargando
import cl.duoc.mpazneb.ui.components.SelectorChips
import cl.duoc.mpazneb.viewmodel.EditarPerfilViewModel
import cl.duoc.mpazneb.viewmodel.RecuperarClaveViewModel
import cl.duoc.mpazneb.viewmodel.RegistroViewModel

/*
 * Pantallas de cuentas de adultos: crear cuenta, recuperar contraseña y editar perfil.
 * Ninguna valida: muestran lo que entrega su ViewModel (errores por campo con ícono y mensaje).
 */

// ======================= Crear cuenta =======================

@Composable
fun RegistroScreen(onVolver: () -> Unit, viewModel: RegistroViewModel = viewModel()) {
    val ui by viewModel.uiState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    DialogoCargando(isLoading, "Creando tu cuenta…")

    // Cuenta creada: vuelve al ingreso.
    LaunchedEffect(ui.registrado) { if (ui.registrado) onVolver() }

    FormularioCuenta("Crear cuenta", onVolver) {
        Text(
            "Para docentes y asistentes de aula. La cuenta de Jefe/a de UTP la entrega la escuela.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CampoTexto(ui.nombre, { v -> viewModel.actualizar { it.copy(nombre = v) } }, "Nombre (ej: Profesora Ana)", Icons.Filled.Badge, ui.errores["nombre"])
        CampoTexto(ui.alias, { v -> viewModel.actualizar { it.copy(alias = v) } }, "Usuario (ej: ana.perez)", Icons.Filled.Person, ui.errores["alias"])
        CampoTexto(
            ui.correo, { v -> viewModel.actualizar { it.copy(correo = v) } }, "Correo", Icons.Filled.Email, ui.errores["correo"],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        SelectorChips(
            "Perfil", PERFILES_REGISTRO, ui.perfil, { it.etiqueta },
            { p -> viewModel.actualizar { it.copy(perfil = p, curso = if (p == Perfil.DOCENTE) it.curso else null) } },
            ui.errores["perfil"]
        )
        // ANIMACIÓN: el curso solo aparece (deslizándose) si la persona elige el perfil Docente.
        AnimatedVisibility(visible = ui.perfil == Perfil.DOCENTE) {
            SelectorChips("Curso a tu cargo", CURSOS, ui.curso, ::etiquetaCurso, { c -> viewModel.actualizar { it.copy(curso = c) } }, ui.errores["curso"])
        }
        CampoClave(ui.clave, { v -> viewModel.actualizar { it.copy(clave = v) } }, "Contraseña (letras y números)", ui.errores["clave"])
        CampoClave(ui.confirmacion, { v -> viewModel.actualizar { it.copy(confirmacion = v) } }, "Repite la contraseña", ui.errores["confirmacion"])
        CampoTexto(
            ui.respuesta, { v -> viewModel.actualizar { it.copy(respuesta = v) } },
            "Palabra de recuperación", Icons.Filled.Key, ui.errores["respuesta"]
        )
        Text(
            "Elige una palabra fácil de recordar, como tu color favorito. Si olvidas tu contraseña, te la pediremos para crear una nueva.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        BotonPrincipal("Crear cuenta", onClick = viewModel::registrar, cargando = isLoading)
    }
}

// ======================= Recuperar contraseña =======================

@Composable
fun RecuperarClaveScreen(onVolver: () -> Unit, viewModel: RecuperarClaveViewModel = viewModel()) {
    val ui by viewModel.uiState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    DialogoCargando(isLoading, "Actualizando tu contraseña…")

    LaunchedEffect(ui.recuperada) { if (ui.recuperada) onVolver() }

    FormularioCuenta("Recuperar contraseña", onVolver) {
        Text(
            "Escribe tu usuario y la palabra de recuperación que elegiste al crear tu cuenta.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        CampoTexto(ui.alias, { v -> viewModel.actualizar { it.copy(alias = v) } }, "Usuario", Icons.Filled.Person, ui.errores["alias"])
        CampoTexto(ui.respuesta, { v -> viewModel.actualizar { it.copy(respuesta = v) } }, "Palabra de recuperación", Icons.Filled.Key, ui.errores["respuesta"])
        CampoClave(ui.clave, { v -> viewModel.actualizar { it.copy(clave = v) } }, "Contraseña nueva", ui.errores["clave"])
        CampoClave(ui.confirmacion, { v -> viewModel.actualizar { it.copy(confirmacion = v) } }, "Repite la contraseña nueva", ui.errores["confirmacion"])
        // ANIMACIÓN: el error de la base de datos aparece suavemente.
        AnimatedVisibility(visible = "general" in ui.errores) {
            Text(ui.errores["general"].orEmpty(), color = MaterialTheme.colorScheme.error)
        }
        BotonPrincipal("Cambiar contraseña", onClick = viewModel::recuperar, cargando = isLoading)
    }
}

// ======================= Editar perfil =======================

@Composable
fun EditarPerfilScreen(onVolver: () -> Unit, viewModel: EditarPerfilViewModel = viewModel()) {
    val ui by viewModel.uiState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    DialogoCargando(isLoading)

    LaunchedEffect(ui.guardado) { if (ui.guardado) onVolver() }

    FormularioCuenta("Editar perfil", onVolver) {
        // POLIMORFISMO: cada rol entrega su propia descripción.
        Text(ui.perfil?.rol?.descripcion(ui.curso).orEmpty(), style = MaterialTheme.typography.titleMedium)

        Text("Tus datos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        CampoTexto(ui.nombre, { v -> viewModel.actualizar { it.copy(nombre = v) } }, "Nombre", Icons.Filled.Badge, ui.errores["nombre"])
        CampoTexto(
            ui.correo, { v -> viewModel.actualizar { it.copy(correo = v) } }, "Correo", Icons.Filled.Email, ui.errores["correo"],
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        if (ui.perfil == Perfil.DOCENTE) {
            SelectorChips("Curso a tu cargo", CURSOS, ui.curso, ::etiquetaCurso, { c -> viewModel.actualizar { it.copy(curso = c) } }, ui.errores["curso"])
        }
        BotonPrincipal("Guardar datos", onClick = viewModel::guardarDatos, cargando = isLoading)

        HorizontalDivider(Modifier.padding(vertical = 8.dp))

        Text("Cambiar contraseña", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        CampoClave(ui.claveActual, { v -> viewModel.actualizar { it.copy(claveActual = v) } }, "Contraseña actual", ui.erroresClave["actual"])
        CampoClave(ui.claveNueva, { v -> viewModel.actualizar { it.copy(claveNueva = v) } }, "Contraseña nueva", ui.erroresClave["clave"])
        CampoClave(ui.confirmacion, { v -> viewModel.actualizar { it.copy(confirmacion = v) } }, "Repite la contraseña nueva", ui.erroresClave["confirmacion"])
        BotonPrincipal("Cambiar contraseña", onClick = viewModel::cambiarClave, cargando = isLoading)
    }
}

// ======================= Piezas comunes =======================

/** Estructura de los 3 formularios: barra superior con "Volver" y contenido con scroll. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormularioCuenta(titulo: String, onVolver: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = { IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } }
            )
        }
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            content = contenido
        )
    }
}

/** Campo de contraseña: oculta lo que se escribe y muestra el teclado de contraseña. */
@Composable
private fun CampoClave(valor: String, onValorChange: (String) -> Unit, etiqueta: String, error: String?) {
    CampoTexto(
        valor, onValorChange, etiqueta, Icons.Filled.Lock, error,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation()
    )
}
