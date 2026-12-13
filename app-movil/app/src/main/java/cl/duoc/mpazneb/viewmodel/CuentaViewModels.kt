package cl.duoc.mpazneb.viewmodel

import android.app.Application
import androidx.lifecycle.viewModelScope
import cl.duoc.mpazneb.data.local.entity.UsuarioEntity
import cl.duoc.mpazneb.data.repository.Sesion
import cl.duoc.mpazneb.data.repository.UsuarioRepository
import cl.duoc.mpazneb.model.Perfil
import cl.duoc.mpazneb.validacion.validarCambioClave
import cl.duoc.mpazneb.validacion.validarEdicionPerfil
import cl.duoc.mpazneb.validacion.validarRecuperacion
import cl.duoc.mpazneb.validacion.validarRegistro
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/*
 * ViewModels de las cuentas de adultos: registro, recuperar contraseña, editar perfil y equipo (UTP).
 * Mismo patrón que el resto de la app:
 *  1) la pantalla solo dibuja el estado (StateFlow) y avisa lo que escribe la persona;
 *  2) el ViewModel valida con las funciones puras de Validaciones.kt (lógica fuera de la UI);
 *  3) si pasa, le pide al repositorio que valide contra la base y guarde en Room.
 * Al escribir después de un primer intento, los errores se recalculan en vivo campo por campo.
 */

// ---------------- Registro ----------------

data class RegistroUiState(
    val nombre: String = "",
    val alias: String = "",
    val correo: String = "",
    val perfil: Perfil? = null,
    val curso: Int? = null,
    val clave: String = "",
    val confirmacion: String = "",
    val respuesta: String = "",
    val errores: Map<String, String> = emptyMap(),
    val registrado: Boolean = false
)

class RegistroViewModel(application: Application) : BaseViewModel(application) {

    private val repository = UsuarioRepository(db)

    private val _uiState = MutableStateFlow(RegistroUiState())
    val uiState: StateFlow<RegistroUiState> = _uiState.asStateFlow()

    fun actualizar(cambio: (RegistroUiState) -> RegistroUiState) {
        _uiState.update { anterior ->
            val nuevo = cambio(anterior)
            if (anterior.errores.isEmpty()) nuevo else nuevo.copy(errores = validar(nuevo))
        }
    }

    fun registrar() {
        val estado = _uiState.value
        val errores = validar(estado)
        _uiState.update { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        executeOperation {
            val erroresBase = repository.registrar(
                estado.nombre, estado.alias, estado.correo, estado.perfil!!, estado.curso, estado.clave, estado.respuesta
            )
            _uiState.update { if (erroresBase.isEmpty()) it.copy(registrado = true) else it.copy(errores = erroresBase) }
            if (erroresBase.isEmpty()) avisar("Cuenta creada. Ya puedes ingresar.")
        }
    }

    private fun validar(s: RegistroUiState) =
        validarRegistro(s.nombre, s.alias, s.correo, s.perfil, s.curso, s.clave, s.confirmacion, s.respuesta)
}

// ---------------- Recuperar contraseña ----------------

data class RecuperarUiState(
    val alias: String = "",
    val respuesta: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val errores: Map<String, String> = emptyMap(),
    val recuperada: Boolean = false
)

class RecuperarClaveViewModel(application: Application) : BaseViewModel(application) {

    private val repository = UsuarioRepository(db)

    private val _uiState = MutableStateFlow(RecuperarUiState())
    val uiState: StateFlow<RecuperarUiState> = _uiState.asStateFlow()

    fun actualizar(cambio: (RecuperarUiState) -> RecuperarUiState) {
        _uiState.update { anterior ->
            val nuevo = cambio(anterior)
            if (anterior.errores.isEmpty()) nuevo else nuevo.copy(errores = validar(nuevo))
        }
    }

    fun recuperar() {
        val estado = _uiState.value
        val errores = validar(estado)
        _uiState.update { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        executeOperation {
            val ok = repository.recuperarClave(estado.alias, estado.respuesta, estado.clave)
            _uiState.update {
                if (ok) it.copy(recuperada = true)
                else it.copy(errores = mapOf("general" to "El usuario o la palabra de recuperación no coinciden."))
            }
            if (ok) avisar("Contraseña actualizada. Ingresa con la nueva.")
        }
    }

    private fun validar(s: RecuperarUiState) = validarRecuperacion(s.alias, s.respuesta, s.clave, s.confirmacion)
}

// ---------------- Editar perfil y cambiar contraseña ----------------

data class EditarPerfilUiState(
    val perfil: Perfil? = null,
    val nombre: String = "",
    val correo: String = "",
    val curso: Int? = null,
    val claveActual: String = "",
    val claveNueva: String = "",
    val confirmacion: String = "",
    /** Errores de los datos (nombre, correo, curso). */
    val errores: Map<String, String> = emptyMap(),
    /** Errores del cambio de contraseña (actual, clave, confirmacion). */
    val erroresClave: Map<String, String> = emptyMap(),
    val guardado: Boolean = false
)

class EditarPerfilViewModel(application: Application) : BaseViewModel(application) {

    private val repository = UsuarioRepository(db)

    // Parte con los datos de quien tiene la sesión abierta.
    private val _uiState = MutableStateFlow(
        Sesion.usuario.let { u -> EditarPerfilUiState(u?.perfil, u?.nombre.orEmpty(), u?.correo.orEmpty(), u?.curso) }
    )
    val uiState: StateFlow<EditarPerfilUiState> = _uiState.asStateFlow()

    fun actualizar(cambio: (EditarPerfilUiState) -> EditarPerfilUiState) {
        _uiState.update { anterior ->
            val nuevo = cambio(anterior)
            nuevo.copy(
                errores = if (anterior.errores.isEmpty()) nuevo.errores else validarDatos(nuevo),
                erroresClave = if (anterior.erroresClave.isEmpty()) nuevo.erroresClave else validarClave(nuevo)
            )
        }
    }

    fun guardarDatos() {
        val estado = _uiState.value
        val usuario = Sesion.usuario ?: return
        val errores = validarDatos(estado)
        _uiState.update { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        executeOperation {
            val erroresBase = repository.actualizarPerfil(usuario, estado.nombre, estado.correo, estado.curso)
            _uiState.update { if (erroresBase.isEmpty()) it.copy(guardado = true) else it.copy(errores = erroresBase) }
            if (erroresBase.isEmpty()) avisar("Perfil actualizado")
        }
    }

    fun cambiarClave() {
        val estado = _uiState.value
        val usuario = Sesion.usuario ?: return
        val errores = validarClave(estado)
        _uiState.update { it.copy(erroresClave = errores) }
        if (errores.isNotEmpty()) return

        executeOperation {
            if (repository.cambiarClave(usuario, estado.claveActual, estado.claveNueva)) {
                _uiState.update { it.copy(claveActual = "", claveNueva = "", confirmacion = "", erroresClave = emptyMap()) }
                avisar("Contraseña actualizada")
            } else {
                _uiState.update { it.copy(erroresClave = mapOf("actual" to "La contraseña actual no es correcta")) }
            }
        }
    }

    private fun validarDatos(s: EditarPerfilUiState) = validarEdicionPerfil(s.nombre, s.correo, s.perfil, s.curso)
    private fun validarClave(s: EditarPerfilUiState) = validarCambioClave(s.claveActual, s.claveNueva, s.confirmacion)
}

// ---------------- Equipo (solo UTP) ----------------

class EquipoViewModel(application: Application) : BaseViewModel(application) {
    private val repository = UsuarioRepository(db)

    /** Lista en vivo desde Room: si alguien se registra, aparece sola. */
    val equipo: StateFlow<List<UsuarioEntity>> = repository.observarEquipo()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
