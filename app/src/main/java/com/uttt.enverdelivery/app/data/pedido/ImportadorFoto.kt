package com.uttt.enverdelivery.app.data.pedido

import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Copia el contenido de un URI de galería (`content://`, que no es una ruta de archivo) a un
 * temporal propio, para que [PreparadorFoto] lo procese como la captura de la cámara. El
 * original nunca se modifica. Si algo falla, no queda un temporal parcial.
 */
object ImportadorFoto {
    /** Tope de lo que se copia antes de decodificar (el decodificador submuestrea, no carga todo). */
    const val MAX_ORIGEN_BYTES = 64L * 1024 * 1024

    enum class Fallo { INACCESIBLE, VACIA, DEMASIADO_GRANDE, ESCRITURA }

    sealed interface Resultado {
        data class Ok(val archivo: File) : Resultado
        data class Error(val fallo: Fallo, val excepcion: String? = null) : Resultado
    }

    fun copiar(abrir: () -> InputStream?, destino: File, maxBytes: Long = MAX_ORIGEN_BYTES): Resultado {
        val entrada = try {
            abrir()
        } catch (e: SecurityException) {
            return Resultado.Error(Fallo.INACCESIBLE, e.javaClass.simpleName)
        } catch (e: IOException) {
            return Resultado.Error(Fallo.INACCESIBLE, e.javaClass.simpleName)
        } catch (e: IllegalStateException) {
            return Resultado.Error(Fallo.INACCESIBLE, e.javaClass.simpleName)
        } ?: return Resultado.Error(Fallo.INACCESIBLE, "stream nulo")
        var total = 0L
        try {
            entrada.use { origen ->
                destino.parentFile?.mkdirs()
                destino.outputStream().use { salida ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val n = origen.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > maxBytes) { descartar(destino); return Resultado.Error(Fallo.DEMASIADO_GRANDE) }
                        salida.write(buffer, 0, n)
                    }
                }
            }
        } catch (e: IOException) {
            descartar(destino)
            // No distingue lectura de escritura de forma fiable; el tipo de excepción queda en el registro.
            return Resultado.Error(if (destino.parentFile?.canWrite() == false) Fallo.ESCRITURA else Fallo.INACCESIBLE, e.javaClass.simpleName)
        } catch (e: SecurityException) {
            descartar(destino)
            return Resultado.Error(Fallo.INACCESIBLE, e.javaClass.simpleName)
        }
        if (total == 0L) { descartar(destino); return Resultado.Error(Fallo.VACIA) }
        return Resultado.Ok(destino)
    }

    private fun descartar(f: File) { runCatching { f.delete() } }
}
