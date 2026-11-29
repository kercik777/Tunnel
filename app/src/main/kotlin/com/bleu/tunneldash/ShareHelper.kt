package com.bleu.tunneldash

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import java.io.File

/** Shares a picture of the game background with the player's high score on top. */
object ShareHelper {

    private const val TAG = "ShareHelper"

    /**
     * @param text already-localized share message (build it with [Strings.shareText])
     * @param chooserTitle already-localized chooser title
     * @param errorToast already-localized fallback error message
     */
    fun shareScore(
        context: Context,
        highScore: Int,
        tint: Color,
        text: String,
        chooserTitle: String = "Share your score",
        errorToast: String = "Image share failed",
        cardLabel: String = "HIGH SCORE"
    ) {
        try {
            val file = renderCard(context, highScore, tint, cardLabel)
                ?: error("Could not render the share image")
            val authority = "${context.packageName}.fileprovider"
            check(context.packageManager.resolveContentProvider(authority, 0) != null) {
                "FileProvider '$authority' is missing from AndroidManifest.xml"
            }
            val uri = FileProvider.getUriForFile(context, authority, file)

            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, text)
                clipData = ClipData.newRawUri(null, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, chooserTitle))
        } catch (e: Throwable) {
            // Never crash on share: log the reason and fall back to a text-only share.
            Log.e(TAG, "Image share failed", e)
            Toast.makeText(context, "$errorToast: ${e.message}", Toast.LENGTH_LONG).show()
            runCatching {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(send, chooserTitle))
            }
        }
    }

    private fun renderCard(context: Context, highScore: Int, tint: Color, cardLabel: String): File? = runCatching {
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)

        // 1) Game background, drawn with the same code as the in-app cover
        val composeCanvas = Canvas(bitmap.asImageBitmap())
        CanvasDrawScope().draw(
            Density(1f), LayoutDirection.Ltr, composeCanvas, Size(w.toFloat(), h.toFloat())
        ) {
            drawTunnelScene(tint, scroll = 0.35f, craftSway = 0f)
        }

        // 2) Title + score text
        val c = android.graphics.Canvas(bitmap)

        val scrim = Paint().apply {
            shader = LinearGradient(
                0f, h * 0.55f, 0f, h.toFloat(),
                intArrayOf(0x00000000, 0xCC000000.toInt()), null, Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, h * 0.55f, w.toFloat(), h.toFloat(), scrim)

        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 44f
            letterSpacing = 0.25f
        }
        c.drawText(cardLabel, w / 2f, h - 270f, label)

        val score = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.White.toArgb()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 190f
            setShadowLayer(16f, 0f, 6f, 0x99000000.toInt())
        }
        c.drawText(formatScore(highScore), w / 2f, h - 110f, score)

        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "tunnel_dash_score.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.onFailure { Log.e(TAG, "renderCard failed", it) }.getOrNull()
}
