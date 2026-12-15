package com.codemarket.videodownloader

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoInfo
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var linkInput: EditText
    private lateinit var resultText: TextView
    private lateinit var searchButton: Button
    private lateinit var clearButton: Button
    private lateinit var pasteButton: Button
    private lateinit var downloadButton: Button
    private lateinit var preview: LinearLayout
    private lateinit var thumbnail: ImageView
    private lateinit var videoTitle: TextView
    private lateinit var formatGroup: RadioGroup
    private lateinit var qualitySpinner: Spinner
    private val worker = Executors.newSingleThreadExecutor()
    private var engineReady = false

    private var foundUrl: String? = null
    private var foundApi: String? = null // vía alternativa de X que encontró el video
    private var videoHeights: List<Int> = emptyList()

    private val mp4Id = View.generateViewId()
    private val mp3Id = View.generateViewId()
    private val m4aId = View.generateViewId()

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
        val content = column().apply { setPadding(dp(22), dp(28), dp(22), dp(28)) }
        page.addView(content)

        content.addView(label("CODEMARKET  /  ANDROID", 11f, 0xFF64748B))
        content.addView(space(14))
        content.addView(label("Video Downloader", 29f, 0xFF0F172A).apply { typeface = Typeface.DEFAULT_BOLD })
        content.addView(label("Pegá el enlace de un video público y descargalo.", 15f, 0xFF64748B).apply {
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
        content.addView(space(10))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pasteButton = actionButton("Pegar", primary = false)
        clearButton = actionButton("Borrar enlace", primary = false)
        row.addView(pasteButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
        row.addView(clearButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) })
        content.addView(row, matchWidth())
        pasteButton.setOnClickListener { pasteLink() }
        clearButton.setOnClickListener {
            linkInput.setText("")
            showResult("Listo para pegar un enlace.")
        }
        content.addView(space(10))

        searchButton = actionButton("Buscar video", primary = true)
        content.addView(searchButton, matchWidth())
        searchButton.setOnClickListener { search() }

        // Vista previa y opciones: aparecen recién cuando se encontró el video
        preview = column().apply { visibility = View.GONE }
        preview.addView(space(20))
        thumbnail = ImageView(this).apply {
            adjustViewBounds = true
            maxHeight = dp(260)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xFFE2E8F0.toInt())
            minimumHeight = dp(120)
        }
        preview.addView(thumbnail, matchWidth())
        videoTitle = label("", 14f, 0xFF0F172A).apply { setPadding(0, dp(10), 0, dp(16)) }
        preview.addView(videoTitle)

        sectionLabel(preview, "FORMATO")
        formatGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        listOf(mp4Id to "Video MP4", mp3Id to "Solo audio MP3", m4aId to "Solo audio M4A").forEach { (option, name) ->
            formatGroup.addView(RadioButton(this).apply { id = option; text = name })
        }
        formatGroup.check(mp4Id)
        formatGroup.setOnCheckedChangeListener { _, _ -> fillQualities() }
        preview.addView(formatGroup)
        preview.addView(space(12))

        sectionLabel(preview, "CALIDAD")
        qualitySpinner = Spinner(this)
        preview.addView(qualitySpinner, matchWidth())
        preview.addView(space(12))

        downloadButton = actionButton("Descargar", primary = true)
        preview.addView(downloadButton, matchWidth())
        downloadButton.setOnClickListener { download() }
        content.addView(preview, matchWidth())

        content.addView(space(20))
        sectionLabel(content, "ESTADO")
        resultText = label("Listo para pegar un enlace.", 14f, 0xFF475569).apply {
            setPadding(dp(15), dp(15), dp(15), dp(15))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(resultText, matchWidth())
        content.addView(space(10))

        val folder = actionButton("Abrir carpeta de descargas", primary = false)
        content.addView(folder, matchWidth())
        folder.setOnClickListener { openFolder() }

        content.addView(space(22))
        content.addView(label("Descargá solo videos propios o que tengas permiso para guardar. No funciona con contenido privado ni protegido.", 12f, 0xFF64748B))

        content.addView(space(22))
        val donate = actionButton("💙 Donar", primary = true)
        content.addView(donate, matchWidth())
        donate.setOnClickListener { showDonation() }

        content.addView(space(22))
        content.addView(label("Creado por CodeMarket", 14f, 0xFF0F172A).apply {
            typeface = Typeface.DEFAULT_BOLD
            gravity = android.view.Gravity.CENTER
        }, matchWidth())
        content.addView(space(8))
        val whatsapp = actionButton("WhatsApp 2615117220", primary = false)
        whatsapp.setBackgroundColor(0xFF15803D.toInt())
        whatsapp.setTextColor(0xFFFFFFFF.toInt())
        content.addView(whatsapp, matchWidth())
        // 54 9 = prefijo de celulares argentinos para WhatsApp
        whatsapp.setOnClickListener { openLink("https://wa.me/5492615117220") }

        // Si cambia el enlace, la vista previa anterior ya no corresponde
        linkInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                foundUrl = null
                preview.visibility = View.GONE
                thumbnail.setImageDrawable(null)
            }
        })
        setContentView(page)
    }

    private fun pasteLink() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        if (text.isNullOrEmpty()) {
            toast("No hay nada copiado.")
        } else {
            linkInput.setText(text)
            linkInput.setSelection(0)
        }
    }

    private fun showDonation() {
        val alias = "codemarket.mdz"
        AlertDialog.Builder(this)
            .setTitle("💙 Ayudanos a seguir creando")
            .setMessage(
                "Detrás de esta app hay muchas horas de trabajo, mates y ganas de hacer cosas útiles para vos.\n\n" +
                "Si te sirvió, tu aporte nos ayuda a seguir haciendo apps y a mejorar las que ya usás. " +
                "Cualquier monto suma, y si solo la compartís también nos das una mano enorme.\n\n" +
                "¡Gracias por estar del otro lado!\n\nAlias: $alias"
            )
            .setPositiveButton("Copiar alias") { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Alias", alias))
                toast("Alias copiado. Pegalo en tu banco o billetera.")
            }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    /* Los enlaces de X terminados en /video/1 fallan junto con --no-playlist
       ("Video #1 is unavailable"), así que se usa el enlace del posteo */
    private fun cleanUrl(url: String): String {
        val match = Regex("^(https?://(?:www\\.|mobile\\.)?(?:x|twitter)\\.com/[^?#]*?/status/\\d+)(?:/(?:video|photo)/(\\d+))?")
            .find(url) ?: return url
        val index = match.groupValues[2]
        // Si pidieron el segundo video o más, se respeta el enlace original
        return if (index.isEmpty() || index == "1") match.groupValues[1] else url
    }

    private fun search() {
        val url = currentUrl() ?: run {
            showResult("Pegá un enlace que comience con https://")
            return
        }
        setBusy(true)
        worker.execute {
            try {
                prepareEngine()
                status("Buscando el video…")
                var usedApi: String? = null
                var firstError: Exception? = null
                var found: VideoInfo? = null
                // En X se prueban varias formas de leer la publicación
                for (api in if (isX(url)) listOf(null, "syndication", "legacy") else listOf(null)) {
                    try {
                        if (api != null) status("Probando otra forma de leer el video de X…")
                        found = fetchInfo(url, api)
                        usedApi = api
                        break
                    } catch (e: Exception) {
                        if (firstError == null) firstError = e
                    }
                }
                val info: VideoInfo = found ?: throw firstError!!
                val image = loadImage(info.thumbnail)
                runOnUiThread {
                    foundUrl = url
                    foundApi = usedApi
                    // La "calidad" es el lado más corto, así los videos verticales quedan bien nombrados
                    videoHeights = info.formats.orEmpty()
                        .filter { it.vcodec != "none" && it.width > 0 && it.height > 0 }
                        .map { minOf(it.width, it.height) }
                        .filter { it >= 144 }
                        .distinct()
                        .sortedDescending()
                    thumbnail.setImageBitmap(image)
                    val time = if (info.duration > 0) "  (%d:%02d)".format(info.duration / 60, info.duration % 60) else ""
                    videoTitle.text = (info.title ?: "Video") + time
                    fillQualities()
                    preview.visibility = View.VISIBLE
                    showResult("Elegí formato y calidad, y tocá Descargar.")
                }
            } catch (e: Throwable) {
                status(explain(e.message ?: ""))
            } finally {
                runOnUiThread { setBusy(false) }
            }
        }
    }

    private fun fetchInfo(url: String, api: String?): VideoInfo {
        val request = YoutubeDLRequest(cleanUrl(url)).apply {
            addOption("--no-playlist")
            addOption("--playlist-items", "1")
            if (api != null) addOption("--extractor-args", "twitter:api=$api")
        }
        return YoutubeDL.getInstance().getInfo(request)
    }

    private fun isX(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase()?.removePrefix("www.")?.removePrefix("mobile.")
        return host == "x.com" || host == "twitter.com"
    }

    private fun loadImage(address: String?) = try {
        val connection = URL(address!!.replaceFirst("http://", "https://")).openConnection() as HttpURLConnection
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.inputStream.use { BitmapFactory.decodeStream(it) }
    } catch (_: Exception) {
        null // sin miniatura igual se puede descargar
    }

    private fun fillQualities() {
        val options = if (formatGroup.checkedRadioButtonId == mp4Id) {
            listOf("La mejor disponible") + videoHeights.map { "${it}p" }
        } else if (formatGroup.checkedRadioButtonId == mp3Id) {
            listOf("320 kbps", "192 kbps", "128 kbps")
        } else {
            listOf("Original")
        }
        qualitySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
    }

    private fun download() {
        if (Build.VERSION.SDK_INT <= 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 410)
            return
        }
        val url = foundUrl ?: return
        val api = foundApi
        val format = formatGroup.checkedRadioButtonId
        val quality = qualitySpinner.selectedItem?.toString() ?: return
        val number = quality.takeWhile { it.isDigit() }
        setBusy(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        worker.execute {
            try {
                prepareEngine()
                status("Descargando…")
                val dir = downloadFolder()
                dir.mkdirs()
                val start = System.currentTimeMillis() - 2000
                val request = YoutubeDLRequest(cleanUrl(url)).apply {
                    addOption("--no-playlist")
                    addOption("--playlist-items", "1")
                    addOption("--no-mtime")
                    if (api != null) addOption("--extractor-args", "twitter:api=$api")
                    // La calidad va en el nombre para poder bajar el mismo video en varias
                    val suffix = if (format == mp4Id) "%(height)sp" else number.ifEmpty { "audio" }
                    addOption("-o", dir.absolutePath + "/%(title).60B [%(id)s] $suffix.%(ext)s")
                    if (format == mp4Id) {
                        val res = if (number.isEmpty()) "res" else "res:$number"
                        addOption("-S", "$res,vcodec:h264,acodec:aac")
                        addOption("--merge-output-format", "mp4")
                        addOption("--remux-video", "mp4")
                    } else {
                        addOption("-f", "ba[ext=m4a]/ba/b")
                        addOption("-x")
                        if (format == mp3Id) {
                            addOption("--audio-format", "mp3")
                            addOption("--audio-quality", "${number}K")
                        } else {
                            addOption("--audio-format", "m4a")
                        }
                    }
                }
                YoutubeDL.getInstance().execute(request, "descarga") { progress, _, _ ->
                    if (progress > 0) status("Descargando… ${progress.toInt()} %")
                }
                val files = dir.listFiles()?.filter { it.isFile && it.lastModified() >= start }.orEmpty()
                if (files.isNotEmpty()) {
                    MediaScannerConnection.scanFile(applicationContext, files.map { it.absolutePath }.toTypedArray(), null, null)
                    status("Listo. Guardado en Descargas/CodeMarket:\n" + files.joinToString("\n") { it.name })
                } else {
                    status("Ese archivo ya estaba en Descargas/CodeMarket.")
                }
            } catch (e: Throwable) {
                status(explain(e.message ?: ""))
            } finally {
                runOnUiThread {
                    setBusy(false)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        listOf(searchButton, downloadButton, clearButton, pasteButton).forEach {
            it.isEnabled = !busy
            it.alpha = if (busy) 0.5f else 1f
        }
        linkInput.isEnabled = !busy
    }

    /* La primera vez descomprime el motor y busca la última versión de yt-dlp (las redes cambian seguido) */
    private fun prepareEngine() {
        if (engineReady) return
        status("Preparando el descargador… (la primera vez tarda un poco)")
        YoutubeDL.getInstance().init(applicationContext)
        FFmpeg.getInstance().init(applicationContext)
        try {
            status("Actualizando el motor de descarga…")
            YoutubeDL.getInstance().updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.NIGHTLY)
            engineReady = true
        } catch (_: Exception) {
            // Sin actualización se usa la versión incluida y se reintenta la próxima vez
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
            else -> "No se pudo completar."
        }
        val detail = error.lines().lastOrNull { it.startsWith("ERROR") } ?: error.take(300)
        val engine = try { YoutubeDL.getInstance().version(applicationContext) } catch (_: Exception) { null }
        return "$reason\n\nDetalle: $detail\n\nMotor: ${engine ?: "sin actualizar"}"
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 410) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) download()
            else toast("Se necesita permiso de almacenamiento para guardar en Descargas en esta versión de Android.")
        }
    }

    private fun downloadFolder() =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CodeMarket")

    /* Android no tiene una forma única de abrir una carpeta: se prueba la carpeta y, si no, Descargas */
    private fun openFolder() {
        downloadFolder().mkdirs()
        val folder = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FCodeMarket")
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(folder, "vnd.android.document/directory"))
        } catch (_: Exception) {
            try {
                startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            } catch (_: Exception) {
                toast("Abrí tu app de Archivos y entrá en Descargas/CodeMarket.")
            }
        }
    }

    private fun openLink(address: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
        } catch (_: Exception) {
            toast("No se encontró una aplicación para abrir este enlace.")
        }
    }

    /* Toma el primer enlace aunque se pegue junto con otro texto */
    private fun currentUrl(): String? {
        val found = Regex("https?://\\S+").find(linkInput.text.toString())?.value ?: return null
        val uri = Uri.parse(found)
        return if (uri.host.isNullOrBlank()) null else found
    }

    private fun showResult(message: String) { resultText.text = message }
    private fun status(message: String) = runOnUiThread { showResult(message) }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun label(value: String, size: Float, color: Long) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color.toInt())
    }

    private fun sectionLabel(parent: LinearLayout, value: String) {
        parent.addView(label(value, 11f, 0xFF64748B).apply {
            letterSpacing = 0.08f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(9))
        })
    }

    private fun actionButton(value: String, primary: Boolean): Button = Button(this).apply {
        text = value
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
