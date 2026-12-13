package cl.duoc.mpazneb.data.repository

import cl.duoc.mpazneb.data.local.AppDatabase
import cl.duoc.mpazneb.data.local.entity.UsuarioEntity
import cl.duoc.mpazneb.model.Perfil
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio de cuentas (adultos) e ingreso de estudiantes.
 * El ViewModel no sabe de SQL: le pide los datos al repositorio y el repositorio usa los DAO.
 * Las cuentas viven en Room (almacenamiento LOCAL): las credenciales no salen del dispositivo.
 * Los errores contra la base se devuelven como mapa campo -> mensaje, igual que las validaciones.
 */
class UsuarioRepository(private val db: AppDatabase) {

    /** Validación contra la base: devuelve el usuario si alias y contraseña coinciden; si no, null. */
    suspend fun iniciarSesion(alias: String, clave: String): UsuarioEntity? {
        val usuario = db.usuarioDao.buscarPorAlias(normalizar(alias))
        if (usuario == null || usuario.claveHash != hashSha256(clave)) return null
        Sesion.usuario = usuario
        return usuario
    }

    /**
     * REGISTRO: crea la cuenta si el usuario y el correo no existen.
     * La contraseña y la palabra de recuperación se guardan como hash SHA-256.
     */
    suspend fun registrar(
        nombre: String,
        alias: String,
        correo: String,
        perfil: Perfil,
        curso: Int?,
        clave: String,
        respuesta: String
    ): Map<String, String> {
        val aliasLimpio = normalizar(alias)
        val correoLimpio = normalizar(correo)
        if (db.usuarioDao.buscarPorAlias(aliasLimpio) != null) return mapOf("alias" to "Ese usuario ya existe. Elige otro.")
        if (db.usuarioDao.contarCorreo(correoLimpio, 0) > 0) return mapOf("correo" to "Ese correo ya está registrado.")
        db.usuarioDao.insert(
            UsuarioEntity(
                alias = aliasLimpio,
                claveHash = hashSha256(clave),
                perfil = perfil,
                nombre = nombre.trim(),
                curso = if (perfil == Perfil.DOCENTE) curso else null,
                correo = correoLimpio,
                respuestaHash = hashSha256(normalizar(respuesta))
            )
        )
        return emptyMap()
    }

    /**
     * RECUPERAR CONTRASEÑA: si la palabra de recuperación coincide, guarda la contraseña nueva.
     * Devuelve false sin decir qué dato falló (así no se puede adivinar qué usuarios existen).
     */
    suspend fun recuperarClave(alias: String, respuesta: String, nuevaClave: String): Boolean {
        val usuario = db.usuarioDao.buscarPorAlias(normalizar(alias)) ?: return false
        if (usuario.respuestaHash != hashSha256(normalizar(respuesta))) return false
        db.usuarioDao.update(usuario.copy(claveHash = hashSha256(nuevaClave)))
        return true
    }

    /** EDITAR PERFIL: nombre, correo y curso. El correo no puede ser de otra persona. */
    suspend fun actualizarPerfil(usuario: UsuarioEntity, nombre: String, correo: String, curso: Int?): Map<String, String> {
        val correoLimpio = normalizar(correo)
        if (db.usuarioDao.contarCorreo(correoLimpio, usuario.id) > 0) return mapOf("correo" to "Ese correo ya está registrado.")
        val actualizado = usuario.copy(
            nombre = nombre.trim(),
            correo = correoLimpio,
            curso = if (usuario.perfil == Perfil.DOCENTE) curso else null
        )
        guardar(actualizado)
        return emptyMap()
    }

    /** CAMBIAR CONTRASEÑA desde el perfil: exige la contraseña actual. */
    suspend fun cambiarClave(usuario: UsuarioEntity, actual: String, nueva: String): Boolean {
        if (usuario.claveHash != hashSha256(actual)) return false
        guardar(usuario.copy(claveHash = hashSha256(nueva)))
        return true
    }

    /** Validación contra la base: true si el PIN coincide con el guardado para ese estudiante. */
    suspend fun pinCorrecto(estudianteId: Long, pin: String): Boolean =
        db.estudianteDao.getById(estudianteId)?.pinHash == hashSha256(pin)

    /** El profesor/a del curso del estudiante (para mostrar su nombre y foto). */
    fun observarDocenteDe(estudianteId: Long): Flow<UsuarioEntity?> = db.usuarioDao.observeDocenteDe(estudianteId)

    fun observar(id: Long): Flow<UsuarioEntity?> = db.usuarioDao.observeById(id)

    /** Todo el equipo de la escuela (solo lo ve el perfil UTP). */
    fun observarEquipo(): Flow<List<UsuarioEntity>> = db.usuarioDao.observeTodos()

    /** Guarda la ruta de la nueva foto de perfil del usuario. */
    suspend fun cambiarFoto(usuario: UsuarioEntity, fotoRuta: String) {
        guardar(usuario.copy(fotoRuta = fotoRuta))
    }

    fun cerrarSesion() {
        Sesion.usuario = null
    }

    /** Actualiza la fila en Room y, si es quien tiene la sesión abierta, también la sesión. */
    private suspend fun guardar(actualizado: UsuarioEntity) {
        db.usuarioDao.update(actualizado)
        if (Sesion.usuario?.id == actualizado.id) Sesion.usuario = actualizado
    }

    /** Usuario, correo y palabra de recuperación no distinguen mayúsculas ni espacios al borde. */
    private fun normalizar(texto: String) = texto.trim().lowercase()
}
