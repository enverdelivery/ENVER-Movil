package com.uttt.enverdelivery.app.security

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.uttt.enverdelivery.app.data.pedido.PreparadorFoto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

/**
 * DevSecOps Fase 4 · Privacidad y robustez de la foto del pedido en DISPOSITIVO REAL
 * (MASVS-PRIVACY / M6). Las pruebas JVM usan un motor simulado; aquí se decodifica y
 * recodifica con BitmapFactory real. Solo usa archivos temporales propios en cacheDir.
 */
@RunWith(AndroidJUnit4::class)
class FotoDispositivoTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "prueba_instrumentada_fotos").apply { mkdirs() }

    @After
    fun limpiar() { dir.deleteRecursively() }

    private fun jpegConGps(ancho: Int, alto: Int, orientacion: Int): File {
        val f = File(dir, "captura_${ancho}x$alto.jpg")
        val bmp = Bitmap.createBitmap(ancho, alto, Bitmap.Config.RGB_565).apply { eraseColor(Color.rgb(30, 140, 90)) }
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        ExifInterface(f.absolutePath).apply {
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "20/1,7/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            setAttribute(ExifInterface.TAG_GPS_LONGITUDE, "99/1,20/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, "W")
            setAttribute(ExifInterface.TAG_MAKE, "MarcaDePrueba")
            setAttribute(ExifInterface.TAG_ORIENTATION, orientacion.toString())
            saveAttributes()
        }
        assertTrue("La foto de prueba debe llevar GPS", ExifInterface(f.absolutePath).getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null)
        return f
    }

    @Test
    fun la_foto_preparada_no_conserva_gps_ni_metadatos_y_respeta_el_contrato() {
        val r = PreparadorFoto.preparar(jpegConGps(3000, 2000, ExifInterface.ORIENTATION_NORMAL))
        assertTrue("Debe prepararse: $r", r is PreparadorFoto.Resultado.Ok)
        val bytes = (r as PreparadorFoto.Resultado.Ok).bytes
        val exif = ExifInterface(ByteArrayInputStream(bytes))
        assertNull("La ubicación del usuario no debe salir del teléfono", exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        assertNull(exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE))
        assertNull(exif.getAttribute(ExifInterface.TAG_MAKE))
        val dims = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dims)
        assertEquals(PreparadorFoto.LADO_MAX, maxOf(dims.outWidth, dims.outHeight))
        assertTrue("Contrato de Media: ≤ 5 MiB", bytes.size in 1..(5 * 1024 * 1024))
    }

    @Test
    fun la_orientacion_exif_se_aplica_en_pixeles() {
        val r = PreparadorFoto.preparar(jpegConGps(1200, 800, ExifInterface.ORIENTATION_ROTATE_90))
        val bytes = (r as PreparadorFoto.Resultado.Ok).bytes
        val dims = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, dims)
        assertTrue("Girada: alto > ancho (${dims.outWidth}x${dims.outHeight})", dims.outHeight > dims.outWidth)
    }

    @Test
    fun un_archivo_que_no_es_imagen_se_rechaza_sin_fallar() {
        val falso = File(dir, "no_es_foto.jpg").apply { writeText("<script>alert(1)</script>\u0000ÿ".repeat(200)) }
        val r = PreparadorFoto.preparar(falso)
        assertTrue("Debe ser NO_ES_IMAGEN: $r",
            r is PreparadorFoto.Resultado.Fallo && r.etapa == PreparadorFoto.Etapa.NO_ES_IMAGEN)
    }
}
