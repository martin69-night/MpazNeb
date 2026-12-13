package cl.duoc.mpazneb.data.repository

import cl.duoc.mpazneb.data.local.AppDatabase
import cl.duoc.mpazneb.data.local.dao.UsuarioDao
import cl.duoc.mpazneb.data.local.entity.UsuarioEntity
import cl.duoc.mpazneb.model.Perfil
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

/**
 * Pruebas del repositorio de cuentas (EFT): registro, recuperar contraseña, editar perfil,
 * cambiar contraseña y equipo. Se mockea con MockK la base de datos (AppDatabase) y el DAO de usuarios:
 * así se prueba solo la lógica del repositorio, sin Room ni emulador.
 * Cada prueba: 1) preparo el mock (coEvery), 2) ejecuto, 3) verifico (shouldBe / coVerify).
 */
class UsuarioCuentasTest : StringSpec({

    val usuarioDao = mockk<UsuarioDao>(relaxed = true)
    val db = mockk<AppDatabase>()

    val carmen = UsuarioEntity(
        id = 1, alias = "docente.demo", claveHash = hashSha256("Mpaz2026"), perfil = Perfil.DOCENTE,
        nombre = "Profesora Carmen", curso = 1, correo = "docente.demo@escuela.test", respuestaHash = hashSha256("estrella")
    )
    val rosa = carmen.copy(id = 2, alias = "asistente.demo", perfil = Perfil.ASISTENTE, nombre = "Asistente Rosa", curso = null)

    beforeTest {
        clearAllMocks(answers = false)
        every { db.usuarioDao } returns usuarioDao
    }
    afterTest { Sesion.usuario = null }

    // ---------- Registro ----------

    "registrar una docente nueva guarda la cuenta con hash y normalizada" {
        coEvery { usuarioDao.buscarPorAlias("ana.perez") } returns null
        coEvery { usuarioDao.contarCorreo("ana@escuela.cl", 0) } returns 0
        runTest {
            val errores = UsuarioRepository(db).registrar(
                " Profesora Ana ", " Ana.Perez ", "ANA@escuela.cl", Perfil.DOCENTE, 2, "Clave123", " Azul "
            )
            errores shouldBe emptyMap()
        }
        coVerify {
            usuarioDao.insert(match {
                it.alias == "ana.perez" && it.nombre == "Profesora Ana" && it.correo == "ana@escuela.cl" &&
                    it.curso == 2 && it.claveHash == hashSha256("Clave123") && it.respuestaHash == hashSha256("azul")
            })
        }
    }

    "una asistente se registra sin curso aunque llegue uno" {
        coEvery { usuarioDao.buscarPorAlias(any()) } returns null
        coEvery { usuarioDao.contarCorreo(any(), any()) } returns 0
        runTest {
            UsuarioRepository(db).registrar("Asistente Pía", "pia.rojas", "pia@escuela.cl", Perfil.ASISTENTE, 3, "Clave123", "verde")
        }
        coVerify { usuarioDao.insert(match { it.perfil == Perfil.ASISTENTE && it.curso == null }) }
    }

    "no se puede registrar un usuario que ya existe" {
        coEvery { usuarioDao.buscarPorAlias("docente.demo") } returns carmen
        runTest {
            val errores = UsuarioRepository(db).registrar("Otra", "docente.demo", "otra@escuela.cl", Perfil.DOCENTE, 1, "Clave123", "azul")
            errores shouldBe mapOf("alias" to "Ese usuario ya existe. Elige otro.")
        }
        coVerify(exactly = 0) { usuarioDao.insert(any()) }
    }

    "no se puede registrar un correo que ya existe" {
        coEvery { usuarioDao.buscarPorAlias(any()) } returns null
        coEvery { usuarioDao.contarCorreo("docente.demo@escuela.test", 0) } returns 1
        runTest {
            val errores = UsuarioRepository(db).registrar("Otra", "otra.cuenta", "docente.demo@escuela.test", Perfil.DOCENTE, 1, "Clave123", "azul")
            errores shouldBe mapOf("correo" to "Ese correo ya está registrado.")
        }
        coVerify(exactly = 0) { usuarioDao.insert(any()) }
    }

    // ---------- Recuperar contraseña ----------

    "con la palabra correcta se guarda la contraseña nueva" {
        coEvery { usuarioDao.buscarPorAlias("docente.demo") } returns carmen
        runTest { UsuarioRepository(db).recuperarClave("Docente.Demo", " ESTRELLA ", "Nueva2026") shouldBe true }
        coVerify { usuarioDao.update(carmen.copy(claveHash = hashSha256("Nueva2026"))) }
    }

    "con la palabra incorrecta no cambia nada" {
        coEvery { usuarioDao.buscarPorAlias("docente.demo") } returns carmen
        runTest { UsuarioRepository(db).recuperarClave("docente.demo", "luna", "Nueva2026") shouldBe false }
        coVerify(exactly = 0) { usuarioDao.update(any()) }
    }

    "un usuario que no existe no se puede recuperar" {
        coEvery { usuarioDao.buscarPorAlias("nadie") } returns null
        runTest { UsuarioRepository(db).recuperarClave("nadie", "estrella", "Nueva2026") shouldBe false }
    }

    // ---------- Editar perfil ----------

    "editar el perfil actualiza la base y la sesión abierta" {
        Sesion.usuario = carmen
        coEvery { usuarioDao.contarCorreo("carmen@escuela.cl", 1) } returns 0
        runTest {
            UsuarioRepository(db).actualizarPerfil(carmen, " Profe Carmen ", "Carmen@escuela.cl", 3) shouldBe emptyMap()
        }
        val esperado = carmen.copy(nombre = "Profe Carmen", correo = "carmen@escuela.cl", curso = 3)
        coVerify { usuarioDao.update(esperado) }
        Sesion.usuario shouldBe esperado
    }

    "la asistente no guarda curso al editar su perfil" {
        coEvery { usuarioDao.contarCorreo(any(), 2) } returns 0
        runTest { UsuarioRepository(db).actualizarPerfil(rosa, "Asistente Rosa", "rosa@escuela.cl", 4) }
        coVerify { usuarioDao.update(match { it.id == 2L && it.curso == null }) }
        Sesion.usuario shouldBe null // no era la sesión abierta
    }

    "no se puede usar el correo de otra persona" {
        coEvery { usuarioDao.contarCorreo("asistente.demo@escuela.test", 1) } returns 1
        runTest {
            UsuarioRepository(db).actualizarPerfil(carmen, "Profesora Carmen", "asistente.demo@escuela.test", 1) shouldBe
                mapOf("correo" to "Ese correo ya está registrado.")
        }
        coVerify(exactly = 0) { usuarioDao.update(any()) }
    }

    // ---------- Cambiar contraseña ----------

    "cambiar la contraseña exige la actual" {
        runTest {
            val repo = UsuarioRepository(db)
            repo.cambiarClave(carmen, "otra", "Nueva2026") shouldBe false
            repo.cambiarClave(carmen, "Mpaz2026", "Nueva2026") shouldBe true
        }
        coVerify(exactly = 1) { usuarioDao.update(carmen.copy(claveHash = hashSha256("Nueva2026"))) }
    }

    // ---------- Equipo (UTP) ----------

    "el equipo se lee desde Room" {
        every { usuarioDao.observeTodos() } returns flowOf(listOf(carmen, rosa))
        runTest { UsuarioRepository(db).observarEquipo().first() shouldBe listOf(carmen, rosa) }
    }
})
