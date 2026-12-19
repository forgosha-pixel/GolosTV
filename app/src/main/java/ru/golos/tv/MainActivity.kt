package ru.golos.tv

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import java.util.Locale

data class TvApp(val label: String, val packageName: String)

class MainActivity : Activity() {
    private val apps = mutableListOf<TvApp>()
    private val enabled = mutableSetOf<String>()
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var queryText: TextView
    private val prefs by lazy { getSharedPreferences("golos_settings", MODE_PRIVATE) }
    private val requestVoice = 501
    private val requestMic = 502

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 15, 35)
        window.navigationBarColor = Color.BLACK
        enabled.addAll(prefs.getStringSet("enabled_apps", emptySet()) ?: emptySet())
        buildUi()
        scanApps()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 24, 36, 24)
            setBackgroundColor(Color.rgb(7, 18, 40))
        }
        val header = TextView(this).apply {
            text = "ГОЛОС"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(header)
        status = TextView(this).apply {
            text = "Готов к поиску"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(0, 8, 0, 18)
        }
        root.addView(status)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(button("🎙  Голосовой поиск") { startVoiceSearch() })
        actions.addView(button("⚙  Источники") { showSettings() })
        root.addView(actions)
        queryText = TextView(this).apply {
            text = "Выберите голосовой поиск или источник"
            textSize = 22f
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 14)
        }
        root.addView(queryText)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun button(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 17f
            isFocusable = true
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(0, 64, 1f).apply {
                setMargins(0, 0, 16, 0)
            }
        }

    private fun scanApps() {
        apps.clear()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val found = packageManager.queryIntentActivities(intent, 0)
        found.forEach {
            val packageName = it.activityInfo.packageName
            if (packageName != packageNameForThisApp()) {
                val label = it.loadLabel(packageManager).toString()
                if (apps.none { a -> a.packageName == packageName }) apps.add(TvApp(label, packageName))
            }
        }
        apps.sortBy { it.label.lowercase(Locale.getDefault()) }
        if (enabled.isEmpty()) enabled.addAll(apps.map { it.packageName })
        renderApps()
        status.text = "Найдено приложений: ${apps.size}"
    }

    private fun packageNameForThisApp() = "ru.golos.tv"

    private fun renderApps(filter: String = "") {
        list.removeAllViews()
        val shown = apps.filter {
            enabled.contains(it.packageName) &&
                (filter.isBlank() || it.label.contains(filter, true))
        }
        if (shown.isEmpty()) {
            list.addView(TextView(this).apply {
                text = if (filter.isBlank()) "Включите приложения в настройках источников."
                       else "Совпадений среди названий приложений нет."
                textSize = 18f
                setTextColor(Color.LTGRAY)
                setPadding(8, 18, 8, 18)
            })
        }
        shown.forEach { app ->
            val row = TextView(this).apply {
                text = "▶   ${app.label}"
                textSize = 20f
                setTextColor(Color.WHITE)
                setPadding(18, 16, 18, 16)
                isFocusable = true
                isClickable = true
                background = roundedBackground()
                setOnClickListener { launchApp(app.packageName) }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) })
        }
    }

    private fun roundedBackground() = GradientDrawable().apply {
        setColor(Color.rgb(20, 42, 75))
        cornerRadius = 12f
    }

    private fun showSettings() {
        val labels = apps.map { it.label }.toTypedArray()
        val checked = BooleanArray(apps.size) { enabled.contains(apps[it].packageName) }
        AlertDialog.Builder(this)
            .setTitle("Приложения-источники")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) enabled.add(apps[which].packageName)
                else enabled.remove(apps[which].packageName)
            }
            .setPositiveButton("Сохранить") { _, _ ->
                prefs.edit().putStringSet("enabled_apps", enabled.toSet()).apply()
                renderApps()
                status.text = "Источники сохранены"
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun startVoiceSearch() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), requestMic)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Назовите фильм или приложение")
        }
        try {
            startActivityForResult(intent, requestVoice)
        } catch (_: Exception) {
            status.text = "На телевизоре не найден сервис распознавания речи."
        }
    }

    @Deprecated("Legacy activity result API kept for Android TV compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestVoice && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            queryText.text = "Вы сказали: $spoken"
            status.text = "Распознано. Поиск по каталогам фильмов ещё не подключён."
            // The first prototype filters installed app names only; film-catalog search
            // requires supported APIs or app-specific integrations.
            renderApps(spoken)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (requestCode == requestMic && results.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startVoiceSearch()
        } else if (requestCode == requestMic) {
            status.text = "Для голосового поиска нужно разрешить доступ к микрофону."
        }
    }

    private fun launchApp(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch)
        else status.text = "Не удалось открыть приложение."
    }
}
