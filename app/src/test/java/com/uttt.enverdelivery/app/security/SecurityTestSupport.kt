package com.uttt.enverdelivery.app.security

import java.io.File

/**
 * Utilidades compartidas de la suite de seguridad FT-09.
 * Localiza `src/main` del módulo `app` sin importar si el working dir es la
 * raíz del repo o el módulo (Gradle puede usar cualquiera de las dos).
 */
object SecurityTestSupport {

    val srcMain: File by lazy {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidato = File(dir, "src/main")
            if (candidato.isDirectory) return@lazy candidato
            val enModulo = File(dir, "app/src/main")
            if (enModulo.isDirectory) return@lazy enModulo
            dir = dir.parentFile
        }
        error("No se encontró src/main desde ${System.getProperty("user.dir")}")
    }

    fun kotlinFiles(): List<File> = srcMain
        .walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .toList()

    fun xmlFile(nombre: String): File = File(srcMain, "res/xml/$nombre")
}
