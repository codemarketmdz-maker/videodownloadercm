package com.codemarket.videodownloader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.media.MediaScannerConnection
import android.view.WindowManager
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.Executors
import android.app.Activity

class MainActivity : Activity() {
    private lateinit var linkInput: EditText
    private lateinit var resultText: TextView
    private lateinit var downloadButton: Button
    private val worker = Executors.newSingleThreadExecutor()
    private var engineReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(248, 250, 252)
        window.navigationBarColor = android.graphics.Color.rgb(248, 250, 252)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        buildScreen()
    }

    private fun buildScreen() {
        val page = ScrollView(this).apply {
            setBackgroundColor(0xFFF8FAFC.toInt())
            isFillViewport = true
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }
        page.addView(content)

        val brand = TextView(this).apply {
            text = "CODEMARKET  /  ANDROID"
            textSize = 11f
            setTextColor(0xFF64748B.toInt())
            letterSpacing = 0.12f
        }
        content.addView(brand)
        content.addView(space(14))
        content.addView(TextView(this).apply {
            text = "Video Downloader"
            textSize = 29f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(0xFF0F172A.toInt())
        })
        content.addView(TextView(this).apply {
            text = "Pegá el enlace de un video público y descargalo."
            textSize = 15f
            setTextColor(0xFF64748B.toInt())
            setPadding(0, dp(8), 0, dp(22))
        })

        sectionLabel(content, "ENLACE DEL CONTENIDO")
        linkInput = EditText(this).apply {
            hint = "https://..."
            textSize = 15f
            setSingleLine(true)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setTextColor(0xFF0F172A.toInt())
            setHintTextColor(0xFF94A3B8.toInt())
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(linkInput, matchWidth())
        content.addView(space(12))

        downloadButton = actionButton("Descargar video", primary = true)
        content.addView(downloadButton, matchWidth())
        downloadButton.setOnClickListener { download() }

        content.addView(space(22))
        sectionLabel(content, "ESTADO")
        resultText = TextView(this).apply {
            text = "Listo para pegar un enlace."
            textSize = 14f
            setTextColor(0xFF475569.toInt())
            setPadding(dp(15), dp(15), dp(15), dp(15))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(resultText, matchWidth())

        content.addView(space(10))
        val open = actionButton("Abrir plataforma", primary = false)
        content.addView(open, matchWidth())
        open.setOnClickListener { openPlatform() }

        content.addView(space(26))
        sectionLabel(content, "PLATAFORMAS")
        content.addView(TextView(this).apply {
            text = "YouTube  ·  Instagram  ·  Facebook  ·  TikTok  ·  X"
            textSize = 13f
            setTextColor(0xFF475569.toInt())
            setPadding(0, dp(8), 0, dp(8))
        })
        content.addView(space(16))
        content.addView(TextView(this).apply {
            text = "Descargá solo videos propios o que tengas permiso para guardar. No funciona con contenido privado ni protegido."
            textSize = 12f
            setTextColor(0xFF64748B.toInt())
            setPadding(0, dp(14), 0, dp(14))
        })
        setContentView(page)
    }

    private fun download() {
        if (Build.VERSION.SDK_INT <= 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 410)
            return
        }
        val url = currentUrl() ?: run {
            showResult("Pegá un enlace que comience con https://")
            return
        }
        downloadButton.isEnabled = false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        worker.execute {
            try {
                prepareEngine()
                status("Buscando el video…")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CodeMarket")
                dir.mkdirs()
                val start = System.currentTimeMillis() - 2000
                val request = YoutubeDLRequest(url).apply {
                    addOption("--no-playlist")
                    addOption("--no-mtime")
                    // Prefiere MP4 (H.264 + AAC) hasta 1080p, que reproduce cualquier celular
                    addOption("-S", "vcodec:h264,res:1080,acodec:aac")
                    addOption("--merge-output-format", "mp4")
                    addOption("-o", dir.absolutePath + "/%(title).60B [%(id)s].%(ext)s")
                }
                YoutubeDL.getInstance().execute(request, "descarga") { progress, _, _ ->
                    if (progress > 0) status("Descargando… ${progress.toInt()} %")
                }
                val files = dir.listFiles()?.filter { it.isFile && it.lastModified() >= start }.orEmpty()
                if (files.isNotEmpty()) {
                    MediaScannerConnection.scanFile(applicationContext, files.map { it.absolutePath }.toTypedArray(), null, null)
                    status("Listo. Guardado en Descargas/CodeMarket.")
                } else {
                    status("Ese video ya estaba en Descargas/CodeMarket.")
                }
            } catch (e: Throwable) {
                status(explain(e.message ?: ""))
            } finally {
                runOnUiThread {
                    downloadButton.isEnabled = true
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    /* La primera vez descomprime el motor y busca la última versión de yt-dlp (las redes cambian seguido) */
    private fun prepareEngine() {
        if (engineReady) return
        status("Preparando el descargador… (la primera vez tarda un poco)")
        YoutubeDL.getInstance().init(applicationContext)
        FFmpeg.getInstance().init(applicationContext)
        try {
            status("Actualizando el motor de descarga…")
            YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.STABLE)
            engineReady = true
        } catch (_: Exception) {
            // Sin actualización se usa la versión incluida y se reintenta en la próxima descarga
        }
    }

    private fun explain(error: String): String {
        val low = error.lowercase()
        val reason = when {
            "private" in low || "login" in low || "cookies" in low || "sign in" in low ->
                "El sitio pide iniciar sesión o el video es privado."
            "unsupported url" in low -> "Ese enlace no tiene un video compatible."
            "no video" in low -> "Esa publicación no tiene video."
            "unable to download" in low || "resolve" in low -> "No se pudo conectar. Revisá tu conexión y probá de nuevo."
            else -> "No se pudo descargar."
        }
        val detail = error.lines().lastOrNull { it.startsWith("ERROR") } ?: error.take(300)
        return "$reason\n\nDetalle: $detail"
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 410) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) download()
            else toast("Se necesita permiso de almacenamiento para guardar en Descargas en esta versión de Android.")
        }
    }

    private fun openPlatform() {
        val url = currentUrl() ?: run {
            toast("Ingresá un enlace válido primero.")
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            toast("No se encontró una aplicación para abrir este enlace.")
        }
    }

    /* Toma el primer enlace aunque se pegue junto con otro texto */
    private fun currentUrl(): String? {
        val found = Regex("https?://\\S+").find(linkInput.text.toString())?.value ?: return null
        return parseHttpUri(found)?.toString()
    }

    private fun parseHttpUri(value: String): Uri? {
        if (value.isBlank()) return null
        return try {
            val uri = Uri.parse(value)
            if ((uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()) uri else null
        } catch (_: Exception) { null }
    }

    private fun showResult(message: String) { resultText.text = message }
    private fun status(message: String) = runOnUiThread { showResult(message) }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun sectionLabel(parent: LinearLayout, label: String) {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 11f
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF64748B.toInt())
            setPadding(0, 0, 0, dp(9))
        })
    }

    private fun actionButton(label: String, primary: Boolean): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        minHeight = dp(48)
        setTextColor(if (primary) 0xFFFFFFFF.toInt() else 0xFF1E293B.toInt())
        setBackgroundColor(if (primary) 0xFF2563EB.toInt() else 0xFFE2E8F0.toInt())
    }

    private fun space(height: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(height)) }
    private fun matchWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
