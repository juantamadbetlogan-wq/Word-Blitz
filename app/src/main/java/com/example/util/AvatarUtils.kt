package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class PresetAvatar(
    val id: String,
    val label: String,
    @DrawableRes val drawableRes: Int
)

object AvatarCatalog {
    const val DEFAULT_AVATAR_ID = "preset:1"
    const val MAX_AVATAR_ID_LENGTH = 15_000

    val presets: List<PresetAvatar> = listOf(
        PresetAvatar("preset:1", "Scholar Owl", R.drawable.img_avatar_1_1796594878234),
        PresetAvatar("preset:2", "Astro Fox", R.drawable.img_avatar_2_1796594878353),
        PresetAvatar("preset:3", "Explorer Panda", R.drawable.img_avatar_3_1796594878361),
        PresetAvatar("preset:4", "Lab Cat", R.drawable.img_avatar_4_1796594879407),
        PresetAvatar("preset:5", "Chef Bear", R.drawable.img_avatar_5_1796594891985),
        PresetAvatar("preset:6", "DJ Frog", R.drawable.img_avatar_6_1796594892236),
        PresetAvatar("preset:7", "Athlete Lion", R.drawable.img_avatar_7_1796594892842),
        PresetAvatar("preset:8", "Detective Raccoon", R.drawable.img_avatar_8_1796594893365)
    )

    fun presetForId(avatarId: String?): PresetAvatar? {
        return presets.firstOrNull { it.id == avatarId }
    }

    fun isCustomGalleryAvatar(avatarId: String?): Boolean {
        return !avatarId.isNullOrBlank() && avatarId.startsWith("b64:")
    }

    fun sanitizeAvatarId(raw: String?): String {
        val candidate = raw?.trim().orEmpty()
        return when {
            presets.any { it.id == candidate } -> candidate
            candidate.startsWith("b64:") && candidate.length <= MAX_AVATAR_ID_LENGTH -> candidate
            else -> DEFAULT_AVATAR_ID
        }
    }

    fun decodeCustomAvatarBitmap(avatarId: String?): Bitmap? {
        if (avatarId == null || !avatarId.startsWith("b64:")) return null
        return runCatching {
            val encoded = avatarId.removePrefix("b64:")
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    suspend fun encodeGalleryUriToAvatarId(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }
                val rawW = boundsOpts.outWidth
                val rawH = boundsOpts.outHeight
                if (rawW <= 0 || rawH <= 0) return@withContext null

                var sampleSize = 1
                while (rawW / sampleSize > 256 && rawH / sampleSize > 256) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val sampled = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val side = minOf(sampled.width, sampled.height)
                val x = (sampled.width - side) / 2
                val y = (sampled.height - side) / 2
                val cropped = Bitmap.createBitmap(sampled, x, y, side, side)
                if (cropped !== sampled) {
                    sampled.recycle()
                }

                val attempts = listOf(88 to 68, 72 to 54, 64 to 42)
                var resultId: String? = null
                for ((targetPx, quality) in attempts) {
                    val scaled = Bitmap.createScaledBitmap(cropped, targetPx, targetPx, true)
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    if (scaled !== cropped) {
                        scaled.recycle()
                    }
                    val b64 = "b64:" + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (b64.length <= 12_000) {
                        resultId = b64
                        break
                    }
                }
                cropped.recycle()
                resultId
            }.getOrNull()
        }
}
