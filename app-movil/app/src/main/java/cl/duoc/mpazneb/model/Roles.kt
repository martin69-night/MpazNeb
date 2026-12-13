package cl.duoc.mpazneb.model

/*
 * PROGRAMACIÓN ORIENTADA A OBJETOS: los 4 roles de la app.
 *
 * - HERENCIA: Rol es una clase abstracta (sealed) y cada rol hereda de ella.
 * - POLIMORFISMO: cada rol sobrescribe (override) sus privilegios y su descripción.
 *   La interfaz solo pregunta "rol.puedeCrearActividades" sin saber qué rol es:
 *   cada objeto responde a su manera.
 * - sealed: el compilador conoce todos los roles, así un "when" sobre Rol no puede olvidar ninguno.
 */
sealed class Rol(val nombre: String) {

    /** Crear, editar, publicar y eliminar actividades (contenido pedagógico). */
    abstract val puedeCrearActividades: Boolean

    /** Registrar estudiantes nuevos y escribir observaciones. */
    abstract val puedeRegistrarEstudiantes: Boolean

    /** Ver al equipo completo de la escuela (todos los adultos registrados). */
    abstract val puedeVerEquipo: Boolean

    /** Practicar actividades en el camino de estrellas. */
    abstract val puedePracticar: Boolean

    /** Texto que ve cada persona en "Mi perfil": cada rol se describe distinto. */
    abstract fun descripcion(curso: Int?): String

    /** Jefe/a de UTP: coordina a todos los cursos. Tiene todos los privilegios de gestión. */
    data object Utp : Rol("Jefe/a de UTP") {
        override val puedeCrearActividades = true
        override val puedeRegistrarEstudiantes = true
        override val puedeVerEquipo = true
        override val puedePracticar = false
        override fun descripcion(curso: Int?) = "Jefe/a de UTP · coordina los 4 cursos"
    }

    /** Docente: crea las actividades y registra a los estudiantes de su curso. */
    data object Docente : Rol("Docente") {
        override val puedeCrearActividades = true
        override val puedeRegistrarEstudiantes = true
        override val puedeVerEquipo = false
        override val puedePracticar = false
        override fun descripcion(curso: Int?) = "Docente · ${curso?.let { etiquetaCurso(it) } ?: "sin curso"}"
    }

    /** Asistente de aula: registra estudiantes y observaciones, pero no edita actividades. */
    data object Asistente : Rol("Asistente de aula") {
        override val puedeCrearActividades = false
        override val puedeRegistrarEstudiantes = true
        override val puedeVerEquipo = false
        override val puedePracticar = false
        override fun descripcion(curso: Int?) = "Asistente de aula · apoya a todos los cursos"
    }

    /** Estudiante: solo practica. Ingresa con su apodo y PIN, no con usuario y contraseña. */
    data object Estudiante : Rol("Estudiante") {
        override val puedeCrearActividades = false
        override val puedeRegistrarEstudiantes = false
        override val puedeVerEquipo = false
        override val puedePracticar = true
        override fun descripcion(curso: Int?) = "Estudiante · ${curso?.let { etiquetaCurso(it) } ?: "sin curso"}"
    }
}

/** Convierte el perfil guardado en Room en su rol con privilegios. */
val Perfil.rol: Rol
    get() = when (this) {
        Perfil.UTP -> Rol.Utp
        Perfil.DOCENTE -> Rol.Docente
        Perfil.ASISTENTE -> Rol.Asistente
    }

/** Perfiles que se pueden elegir al crear una cuenta. UTP no se autoregistra: es el privilegio más alto. */
val PERFILES_REGISTRO = listOf(Perfil.DOCENTE, Perfil.ASISTENTE)
