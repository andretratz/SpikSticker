@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.spiksticker.app.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.spiksticker.core.StickerSpec
import com.spiksticker.core.Trim
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Gera os arquivos da figurinha, tudo no aparelho:
 *  - MP4 512×512 com o som (H.264 + AAC): é o que vai no criador de figurinhas do WhatsApp.
 *  - M4A com só o trecho de áudio: para a opção "Arquivo de áudio" do editor do WhatsApp.
 *  - WebP 512×512 estático (≤100 KB): figurinha comum, para quem ainda não tem figurinhas com som.
 */
class StickerMaker(private val context: Context) {

    data class Result(val video: Uri, val audio: Uri, val webp: Uri)

    suspend fun make(audio: File, range: Trim.Range, image: Uri?, name: String): Result {
        val work = File(context.cacheDir, "out").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val safe = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(30).ifEmpty { "figurinha" }

        val source = withContext(Dispatchers.IO) { loadImage(image) }
        val framePng = File(work, "frame_$stamp.png")
        withContext(Dispatchers.IO) {
            framePng.outputStream().use { compose(source, Color.WHITE).compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val mp4 = File(work, "${safe}_$stamp.mp4")
        exportVideo(framePng, audio, range, mp4)
        val m4a = File(work, "${safe}_$stamp.m4a")
        exportAudio(audio, range, m4a)
        val webpBytes = withContext(Dispatchers.Default) { webp(compose(source, Color.TRANSPARENT)) }

        return withContext(Dispatchers.IO) {
            Result(
                video = saveToGallery(mp4.readBytes(), "${safe}_figurinha.mp4", "video/mp4", Environment.DIRECTORY_MOVIES),
                audio = saveToGallery(m4a.readBytes(), "${safe}_trecho.m4a", "audio/mp4", Environment.DIRECTORY_MUSIC),
                webp = saveToGallery(webpBytes, "${safe}_figurinha.webp", "image/webp", Environment.DIRECTORY_PICTURES),
            ).also {
                framePng.delete(); mp4.delete(); m4a.delete()
            }
        }
    }

    // ---- Imagem ----

    private fun loadImage(uri: Uri?): Bitmap? = uri?.let {
        context.contentResolver.openInputStream(it).use { input -> BitmapFactory.decodeStream(input) }
    }

    /** Desenha a imagem centralizada em 512×512. Sem imagem, usa um ícone de alto-falante. */
    private fun compose(src: Bitmap?, background: Int): Bitmap {
        val size = StickerSpec.SIZE_PX
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (src != null) {
            val (w, h) = StickerSpec.fit(src.width, src.height)
            val left = (size - w) / 2
            val top = (size - h) / 2
            canvas.drawBitmap(src, null, Rect(left, top, left + w, top + h), paint)
        } else {
            paint.color = Color.rgb(37, 211, 102)
            canvas.drawCircle(size / 2f, size / 2f, size * 0.42f, paint)
            paint.color = Color.WHITE
            paint.textSize = size * 0.45f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("🔊", size / 2f, size / 2f + paint.textSize / 3, paint)
        }
        return out
    }

    /** Comprime em WebP abaixando a qualidade até caber em 100 KB. */
    private fun webp(bitmap: Bitmap): ByteArray {
        var quality = 90
        while (true) {
            val bytes = ByteArrayOutputStream().use {
                bitmap.compress(webpFormat(), quality, it); it.toByteArray()
            }
            if (bytes.size <= StickerSpec.STATIC_MAX_BYTES || quality <= 10) return bytes
            quality -= 10
        }
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat =
        if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP

    // ---- Media3 Transformer ----

    private fun clipped(audio: File, range: Trim.Range): MediaItem =
        MediaItem.Builder()
            .setUri(Uri.fromFile(audio))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(range.startMs)
                    .setEndPositionMs(range.endMs)
                    .build(),
            )
            .build()

    private suspend fun exportVideo(frame: File, audio: File, range: Trim.Range, out: File) {
        val image = EditedMediaItem.Builder(
            MediaItem.Builder()
                .setUri(Uri.fromFile(frame))
                .setImageDurationMs(range.durationMs)
                .build(),
        ).setFrameRate(30).build()
        val sound = EditedMediaItem.Builder(clipped(audio, range)).setRemoveVideo(true).build()

        val composition = Composition.Builder(
            EditedMediaItemSequence.Builder(image).build(),
            EditedMediaItemSequence.Builder(sound).build(),
        ).build()
        run(composition, out, video = true)
    }

    private suspend fun exportAudio(audio: File, range: Trim.Range, out: File) {
        val sound = EditedMediaItem.Builder(clipped(audio, range)).setRemoveVideo(true).build()
        run(Composition.Builder(EditedMediaItemSequence.Builder(sound).build()).build(), out, video = false)
    }

    /** O Transformer precisa rodar numa thread com Looper; usamos a principal. */
    private suspend fun run(composition: Composition, out: File, video: Boolean) =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val builder = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)
                if (video) builder.setVideoMimeType(MimeTypes.VIDEO_H264)
                val transformer = builder
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            cont.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            cont.resumeWithException(exportException)
                        }
                    })
                    .build()
                transformer.start(composition, out.absolutePath)
                cont.invokeOnCancellation { transformer.cancel() }
            }
        }

    // ---- Galeria ----

    private fun saveToGallery(bytes: ByteArray, name: String, mime: String, dir: String): Uri {
        val collection = when (dir) {
            Environment.DIRECTORY_MOVIES -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            Environment.DIRECTORY_MUSIC -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/SpikSticker")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = requireNotNull(resolver.insert(collection, values)) { "Não consegui salvar $name" }
        resolver.openOutputStream(uri).use { requireNotNull(it).write(bytes) }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }
}
