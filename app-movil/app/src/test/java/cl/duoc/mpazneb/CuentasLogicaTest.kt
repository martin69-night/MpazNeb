package cl.duoc.mpazneb

import cl.duoc.mpazneb.model.PERFILES_REGISTRO
import cl.duoc.mpazneb.model.Perfil
import cl.duoc.mpazneb.model.Rol
import cl.duoc.mpazneb.model.rol
import cl.duoc.mpazneb.validacion.correoValido
import cl.duoc.mpazneb.validacion.validarCambioClave
import cl.duoc.mpazneb.validacion.validarEdicionPerfil
import cl.duoc.mpazneb.validacion.validarRecuperacion
import cl.duoc.mpazneb.validacion.validarRegistro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la lógica de cuentas (EFT): validaciones de registro, recuperación, perfil y contraseña,
 * y los 4 roles con sus privilegios (herencia y polimorfismo). Corren en la JVM, sin emulador.
 */
class CuentasLogicaTest {

    // ---------- Roles: herencia y polimorfismo ----------

    @Test
    fun cada_perfil_se_convierte_en_su_rol() {
        assertEquals(Rol.Utp, Perfil.UTP.rol)
        assertEquals(Rol.Docente, Perfil.DOCENTE.rol)
        assertEquals(Rol.Asistente, Perfil.ASISTENTE.rol)
    }

    @Test
    fun utp_tiene_todos_los_privilegios_de_gestion() {
        val rol: Rol = Rol.Utp
        assertTrue(rol.puedeCrearActividades && rol.puedeRegistrarEstudiantes && rol.puedeVerEquipo)
        assertFalse(rol.puedePracticar)
        assertEquals("Jefe/a de UTP", rol.nombre)
        assertTrue(rol.descripcion(null).contains("UTP"))
    }

    @Test
    fun docente_crea_actividades_pero_no_ve_el_equipo() {
        val rol: Rol = Rol.Docente
        assertTrue(rol.puedeCrearActividades && rol.puedeRegistrarEstudiantes)
        assertFalse(rol.puedeVerEquipo || rol.puedePracticar)
        assertEquals("Docente · 2.º básico", rol.descripcion(2))
        assertEquals("Docente · sin curso", rol.descripcion(null))
    }

    @Test
    fun asistente_registra_estudiantes_pero_no_edita_actividades() {
        val rol: Rol = Rol.Asistente
        assertTrue(rol.puedeRegistrarEstudiantes)
        assertFalse(rol.puedeCrearActividades || rol.puedeVerEquipo || rol.puedePracticar)
        assertTrue(rol.descripcion(null).startsWith("Asistente"))
    }

    @Test
    fun estudiante_solo_practica() {
        val rol: Rol = Rol.Estudiante
        assertTrue(rol.puedePracticar)
        assertFalse(rol.puedeCrearActividades || rol.puedeRegistrarEstudiantes || rol.puedeVerEquipo)
        assertEquals("Estudiante · 1.º básico", rol.descripcion(1))
        assertEquals("Estudiante · sin curso", rol.descripcion(null))
    }

    @Test
    fun polimorfismo_la_misma_pregunta_responde_distinto_segun_el_rol() {
        val roles: List<Rol> = listOf(Rol.Utp, Rol.Docente, Rol.Asistente, Rol.Estudiante)
        assertEquals(listOf(true, true, false, false), roles.map { it.puedeCrearActividades })
        assertEquals(4, roles.map { it.descripcion(3) }.toSet().size)
    }

    @Test
    fun utp_no_se_puede_elegir_al_registrarse() {
        assertEquals(listOf(Perfil.DOCENTE, Perfil.ASISTENTE), PERFILES_REGISTRO)
    }

    // ---------- Correo ----------

    @Test
    fun correo_con_formato_correcto() {
        assertTrue(correoValido("ana.perez@escuela.cl"))
        assertTrue(correoValido("  utp+demo@escuela.test "))
        assertFalse(correoValido("ana.perez"))
        assertFalse(correoValido("ana@escuela"))
        assertFalse(correoValido("ana perez@escuela.cl"))
    }

    // ---------- Registro ----------

    private fun registro(
        nombre: String = "Profesora Ana",
        alias: String = "ana.perez",
        correo: String = "ana@escuela.cl",
        perfil: Perfil? = Perfil.DOCENTE,
        curso: Int? = 2,
        clave: String = "Clave123",
        confirmacion: String = "Clave123",
        respuesta: String = "azul"
    ) = validarRegistro(nombre, alias, correo, perfil, curso, clave, confirmacion, respuesta)

    @Test
    fun registro_completo_es_valido() {
        assertTrue(registro().isEmpty())
        assertTrue(registro(perfil = Perfil.ASISTENTE, curso = null).isEmpty())
    }

    @Test
    fun registro_vacio_marca_todos_los_campos() {
        val errores = validarRegistro("", "", "", null, null, "", "", "")
        assertEquals(setOf("nombre", "alias", "correo", "perfil", "clave", "confirmacion", "respuesta"), errores.keys)
    }

    @Test
    fun docente_sin_curso_es_error() {
        assertEquals("Selecciona el curso a tu cargo", registro(curso = null)["curso"])
    }

    @Test
    fun registro_rechaza_datos_mal_escritos() {
        assertEquals("Solo letras, números y puntos", registro(alias = "ana perez")["alias"])
        assertEquals("Correo no válido (ej: nombre@escuela.cl)", registro(correo = "ana@")["correo"])
        assertEquals("No uses RUT: escribe un nombre para mostrar", registro(nombre = "12.345.678-9")["nombre"])
        assertEquals("Debe tener entre 3 y 20 caracteres", registro(respuesta = "ab")["respuesta"])
    }

    @Test
    fun contrasena_debe_ser_segura_y_coincidir() {
        assertEquals("Mínimo 6 caracteres", registro(clave = "ab1", confirmacion = "ab1")["clave"])
        assertEquals("Usa letras y números", registro(clave = "abcdefg", confirmacion = "abcdefg")["clave"])
        assertEquals("Usa letras y números", registro(clave = "1234567", confirmacion = "1234567")["clave"])
        assertEquals("Las contraseñas no coinciden", registro(confirmacion = "Clave124")["confirmacion"])
        assertEquals("Repite la contraseña", registro(confirmacion = "")["confirmacion"])
    }

    // ---------- Recuperar contraseña ----------

    @Test
    fun recuperacion_valida_y_con_errores() {
        assertTrue(validarRecuperacion("docente.demo", "estrella", "Nueva2026", "Nueva2026").isEmpty())
        assertEquals(setOf("alias", "respuesta", "clave", "confirmacion"), validarRecuperacion("", "", "", "").keys)
    }

    // ---------- Editar perfil ----------

    @Test
    fun edicion_de_perfil() {
        assertTrue(validarEdicionPerfil("Profesora Carmen", "carmen@escuela.cl", Perfil.DOCENTE, 1).isEmpty())
        assertTrue(validarEdicionPerfil("Jefa de UTP", "utp@escuela.cl", Perfil.UTP, null).isEmpty())
        val errores = validarEdicionPerfil("", "sin-arroba", Perfil.DOCENTE, null)
        assertEquals(setOf("nombre", "correo", "curso"), errores.keys)
    }

    // ---------- Cambiar contraseña ----------

    @Test
    fun cambio_de_contrasena() {
        assertTrue(validarCambioClave("Mpaz2026", "Nueva2026", "Nueva2026").isEmpty())
        assertEquals("Escribe tu contraseña actual", validarCambioClave("", "Nueva2026", "Nueva2026")["actual"])
        assertEquals("La nueva debe ser distinta a la actual", validarCambioClave("Mpaz2026", "Mpaz2026", "Mpaz2026")["clave"])    
    }
    @Test
    fun registro_sin_correo_marca_error_obligatorio() {
        assertEquals("Este campo es obligatorio", registro(correo = "")["correo"])
    }

    @Test
    fun asistente_no_necesita_curso() {
        assertFalse("curso" in registro(perfil = Perfil.ASISTENTE, curso = null))
    }
}
