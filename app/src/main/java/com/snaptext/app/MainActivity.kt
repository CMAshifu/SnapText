package com.snaptext.app

import android.content.ClipData
import android.content.ClipboardManager
import android.Manifest
import android.content.Intent
import android.provider.Settings
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.view.GestureDetector
import android.view.Menu
import android.view.MotionEvent
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

class MainActivity : AppCompatActivity() {

    companion object {
        const val ACTION_TAKE_PHOTO = "com.snaptext.app.TAKE_PHOTO"
        const val ACTION_PICK_IMAGE = "com.snaptext.app.PICK_IMAGE"
        const val ACTION_OPEN_SAVED = "com.snaptext.app.OPEN_SAVED"
    }

    private lateinit var swipeDetector: GestureDetector

    // Asks for text-message (and notification) permission for Auto-copy codes
    private val codePermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (CodeCopier.hasSmsPermission(this)) {
                CodeCopier.setEnabled(this, true)
                toast(getString(R.string.auto_code_on))
            } else {
                CodeCopier.setEnabled(this, false)
                showSmsBlockedHelp()
            }
            invalidateOptionsMenu()
        }

    private lateinit var preview: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var resultText: EditText
    private var pendingPhotoUri: Uri? = null

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    // Opens the phone's camera app and saves the full-resolution photo to our cache
    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            val uri = pendingPhotoUri
            if (saved && uri != null) recognize(uri)
        }

    // Opens the system photo picker (no storage permission needed)
    private val pickImage =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) recognize(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        preview = findViewById(R.id.preview)
        progress = findViewById(R.id.progress)
        resultText = findViewById(R.id.resultText)

        findViewById<Button>(R.id.btnCamera).setOnClickListener { launchCamera() }
        findViewById<Button>(R.id.btnGallery).setOnClickListener { launchGallery() }
        findViewById<Button>(R.id.btnCopy).setOnClickListener { copyAll() }
        findViewById<Button>(R.id.btnShare).setOnClickListener { shareText() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { saveText() }
        findViewById<View>(R.id.website).setOnClickListener { openWebsite() }
        findViewById<android.widget.TextView>(R.id.credit).text =
            withRedBusinessName(getString(R.string.credit))
        findViewById<android.widget.TextView>(R.id.versionLabel).text =
            getString(R.string.version_fmt, appVersion())

        setUpGestures()
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Handles shared images, icon shortcuts and the Quick Settings tile. */
    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> handleSharedImage(intent)
            ACTION_TAKE_PHOTO -> launchCamera()
            ACTION_PICK_IMAGE -> launchGallery()
            ACTION_OPEN_SAVED -> openSaved()
        }
        intent?.action = Intent.ACTION_MAIN // don't repeat it when the screen rotates
    }

    private fun launchGallery() {
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun openSaved() {
        startActivity(Intent(this, SavedActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    private fun setUpGestures() {
        // Swipe left anywhere on the main screen -> Saved texts
        swipeDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vX: Float, vY: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                val minDist = 120 * resources.displayMetrics.density
                if (dx < -minDist && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 2 &&
                    kotlin.math.abs(vX) > 800
                ) {
                    openSaved()
                    return true
                }
                return false
            }
        })

        // Double-tap the text box -> copy all
        val doubleTap = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (resultText.text.isNotBlank()) {
                    copyAll()
                    if (Build.VERSION.SDK_INT >= 33) toast(getString(R.string.copied_all))
                }
                return false
            }
        })
        @Suppress("ClickableViewAccessibility")
        resultText.setOnTouchListener { _, event -> doubleTap.onTouchEvent(event); false }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (::swipeDetector.isInitialized && swipeDetector.onTouchEvent(ev)) {
            // Cancel the touch for the views underneath so nothing else reacts
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun handleSharedImage(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        uri?.let { recognize(it) }
    }

    private fun launchCamera() {
        val dir = File(cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "capture.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        pendingPhotoUri = uri
        try {
            takePicture.launch(uri)
        } catch (e: Exception) {
            toast("No camera app found")
        }
    }

    private fun recognize(uri: Uri) {
        preview.setImageURI(null)
        preview.setImageURI(uri)
        preview.visibility = View.VISIBLE
        progress.visibility = View.VISIBLE

        val image = try {
            InputImage.fromFilePath(this, uri) // also corrects photo rotation
        } catch (e: Exception) {
            progress.visibility = View.GONE
            toast("Couldn't open image: ${e.message}")
            return
        }

        recognizer.process(image)
            .addOnSuccessListener { result ->
                val text = result.text.trim()
                resultText.setText(text)
                if (text.isEmpty()) toast("No text found. Try a closer, sharper photo.")
            }
            .addOnFailureListener { e -> toast("Recognition failed: ${e.message}") }
            .addOnCompleteListener { progress.visibility = View.GONE }
    }

    private fun copyAll() {
        val text = resultText.text.toString()
        if (text.isBlank()) { toast("Nothing to copy yet"); return }
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("Recognized text", text))
        // Android 13+ shows its own "Copied" confirmation
        if (Build.VERSION.SDK_INT < 33) toast("Copied to clipboard")
    }

    private fun saveText() {
        val text = resultText.text.toString().trim()
        if (text.isEmpty()) { toast("Nothing to save yet"); return }
        if (SavedStore.add(this, text)) toast(getString(R.string.saved_toast))
        else toast(getString(R.string.already_saved))
    }

    private fun shareText() {
        val text = resultText.text.toString()
        if (text.isBlank()) { toast("Nothing to share yet"); return }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_auto_code)?.isChecked =
            CodeCopier.isEnabled(this) && CodeCopier.hasSmsPermission(this)
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_auto_code -> { toggleAutoCode(); true }
        R.id.action_saved -> { openSaved(); true }
        R.id.action_theme -> { chooseTheme(); true }
        R.id.action_help -> { showHelp(); true }
        R.id.action_about -> { showAbout(); true }
        else -> super.onOptionsItemSelected(item)
    }

    // Theme: 0 = System default, 1 = Light, 2 = Dark (saved on the phone)
    private val themeModes = intArrayOf(
        AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
        AppCompatDelegate.MODE_NIGHT_NO,
        AppCompatDelegate.MODE_NIGHT_YES
    )

    private fun savedThemeIndex(): Int =
        getSharedPreferences("settings", MODE_PRIVATE).getInt("theme", 0).coerceIn(0, 2)

    private fun applySavedTheme() {
        AppCompatDelegate.setDefaultNightMode(themeModes[savedThemeIndex()])
    }

    private fun chooseTheme() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.theme)
            .setSingleChoiceItems(R.array.theme_options, savedThemeIndex()) { dialog, which ->
                getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("theme", which).apply()
                dialog.dismiss()
                AppCompatDelegate.setDefaultNightMode(themeModes[which])
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun toggleAutoCode() {
        if (CodeCopier.isEnabled(this) && CodeCopier.hasSmsPermission(this)) {
            CodeCopier.setEnabled(this, false)
            toast(getString(R.string.auto_code_off))
            invalidateOptionsMenu()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.auto_code)
            .setMessage(R.string.auto_code_intro)
            .setPositiveButton(R.string.turn_on) { _, _ ->
                val perms = mutableListOf(Manifest.permission.RECEIVE_SMS)
                if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                codePermissions.launch(perms.toTypedArray())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSmsBlockedHelp() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sms_blocked_title)
            .setMessage(R.string.sms_blocked_text)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.fromParts("package", packageName, null))
                )
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
    } catch (e: Exception) { "?" }

    private fun showHelp() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.help_title)
            .setMessage(R.string.help_text)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun showAbout() {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.mipmap.ic_launcher)
            .setTitle(R.string.app_name)
            .setMessage(withRedBusinessName(getString(R.string.about_text, appVersion())))
            .setPositiveButton(R.string.close, null)
            .setNeutralButton(R.string.visit_website) { _, _ -> openWebsite() }
            .show()
    }

    // Shows "Miracle Computer Technologies" in bold dark red wherever it appears
    private fun withRedBusinessName(text: String): CharSequence {
        val name = "Miracle Computer Technologies"
        val red = ContextCompat.getColor(this, R.color.business_red)
        val span = SpannableString(text)
        var start = text.indexOf(name)
        while (start >= 0) {
            val end = start + name.length
            span.setSpan(ForegroundColorSpan(red), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            span.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            start = text.indexOf(name, end)
        }
        return span
    }

    private fun openWebsite() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://MiracleComputer.us")))
        } catch (e: Exception) {
            toast("No browser found")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
