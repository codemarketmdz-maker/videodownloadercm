package com.codemarket.videodownloader

import android.Manifest
import android.app.DownloadManager
import android.content.pm.PackageManager
import android.os.Build
import android.content.Context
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
import android.app.Activity

class MainActivity : Activity() {
    private lateinit var linkInput: EditText
    private lateinit var resultText: TextView
    private var detectedPlatform: String = "Enlace no analizado"
    private var lastPlatformUrl: String? = null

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
            text = "Pegá un enlace y comprobá si existe una descarga directa autorizada."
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

        val analyze = actionButton("Analizar enlace", primary = true)
        content.addView(analyze, matchWidth())
        analyze.setOnClickListener { analyzeLink() }

        content.addView(space(22))
        sectionLabel(content, "RESULTADO")
        resultText = TextView(this).apply {
            text = "Todavía no analizaste ningún enlace."
            textSize = 14f
            setTextColor(0xFF475569.toInt())
            setPadding(dp(15), dp(15), dp(15), dp(15))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(resultText, matchWidth())
        content.addView(space(12))

        val download = actionButton("Descargar archivo directo", primary = true)
        content.addView(download, matchWidth())
        download.setOnClickListener { downloadDirectFile() }

        content.addView(space(10))
        val open = actionButton("Abrir plataforma", primary = false)
        content.addView(open, matchWidth())
        open.setOnClickListener { openPlatform() }

        content.addView(space(26))
        sectionLabel(content, "PLATAFORMAS RECONOCIDAS")
        content.addView(TextView(this).apply {
            text = "YouTube  ·  Instagram  ·  Facebook  ·  TikTok  ·  X"
            textSize = 13f
            setTextColor(0xFF475569.toInt())
            setPadding(0, dp(8), 0, dp(8))
        })
        content.addView(space(16))
        content.addView(TextView(this).apply {
            text = "Las publicaciones de redes sociales se abren en su plataforma. La descarga integrada acepta enlaces directos a archivos multimedia que tengas derecho a guardar. No elimina DRM ni evita restricciones de acceso."
            textSize = 12f
            setTextColor(0xFF64748B.toInt())
            setPadding(0, dp(14), 0, dp(14))
        })
        setContentView(page)
    }

    private fun analyzeLink() {
        val raw = linkInput.text.toString().trim()
        val uri = parseHttpUri(raw)
        if (uri == null) {
            showResult("Ingresá un enlace válido que comience con https:// o http://.")
            return
        }
        val host = (uri.host ?: "").lowercase().removePrefix("www.")
        detectedPlatform = when {
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" -> "YouTube"
            host == "instagram.com" || host.endsWith(".instagram.com") -> "Instagram"
            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" -> "Facebook"
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> "TikTok"
            host == "x.com" || host.endsWith(".x.com") || host == "twitter.com" || host.endsWith(".twitter.com") -> "X"
            else -> "Enlace web / archivo directo"
        }
        lastPlatformUrl = uri.toString()
        val direct = isSupportedDirectMedia(uri)
        val message = if (direct) {
            "Tipo detectado: $detectedPlatform\n\nParece ser un enlace directo a un archivo multimedia compatible. Podés iniciar la descarga si tenés autorización para guardarlo."
        } else if (detectedPlatform != "Enlace web / archivo directo") {
            "Plataforma detectada: $detectedPlatform\n\nEste es un enlace a una publicación, no un archivo descargable directo. Abrí la plataforma y usá sus opciones oficiales de descarga o guardado cuando estén disponibles."
        } else {
            "Enlace web detectado. Para descargar desde esta app, pegá la URL directa de un archivo .mp4, .webm, .mp3, .m4a o .mov."
        }
        showResult(message)
    }

    private fun downloadDirectFile() {
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 410)
            return
        }
        val uri = parseHttpUri(linkInput.text.toString().trim())
        if (uri == null) {
            toast("Primero ingresá y analizá un enlace válido.")
            return
        }
        if (!isSupportedDirectMedia(uri)) {
            toast("No es un enlace directo compatible. Usá la descarga oficial de la plataforma.")
            return
        }
        try {
            val fileName = (uri.lastPathSegment ?: "archivo_multimedia").substringAfterLast('/')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "archivo_multimedia" }
            val request = DownloadManager.Request(uri).apply {
                setTitle(fileName)
                setDescription("Video Downloader CodeMarket")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            toast("Descarga iniciada. Revisá la notificación de Android.")
        } catch (e: Exception) {
            toast("No se pudo iniciar la descarga: ${e.localizedMessage ?: "error desconocido"}")
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 410) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) downloadDirectFile()
            else toast("Se necesita permiso de almacenamiento para guardar en Descargas en esta versión de Android.")
        }
    }

    private fun openPlatform() {
        val uri = parseHttpUri(linkInput.text.toString().trim()) ?: run {
            toast("Ingresá un enlace válido primero.")
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            toast("No se encontró una aplicación para abrir este enlace.")
        }
    }

    private fun parseHttpUri(value: String): Uri? {
        if (value.isBlank()) return null
        return try {
            val uri = Uri.parse(value)
            if ((uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()) uri else null
        } catch (_: Exception) { null }
    }

    private fun isSupportedDirectMedia(uri: Uri): Boolean {
        val path = (uri.path ?: "").lowercase()
        return listOf(".mp4", ".webm", ".mp3", ".m4a", ".mov").any { path.endsWith(it) }
    }

    private fun showResult(message: String) { resultText.text = message }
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
