package com.example.screenlock

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/**
 * Простой экран управления: статус блокировки, кнопка включения/выключения,
 * кнопка выдачи разрешения «поверх других окон» и (Android 13+) кнопка
 * добавления плитки в шторку системным диалогом.
 * UI собран кодом, без XML-разметки и без AndroidX.
 */
class MainActivity : Activity() {

    companion object {
        const val EXTRA_OPEN_OVERLAY_SETTINGS = "open_overlay_settings"
        private const val REQ_POST_NOTIFICATIONS = 2
    }

    private lateinit var statusText: TextView
    private lateinit var toggleButton: Button
    private lateinit var permissionButton: Button
    private lateinit var addTileButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent.getBooleanExtra(EXTRA_OPEN_OVERLAY_SETTINGS, false) &&
            !Settings.canDrawOverlays(this)
        ) {
            openOverlaySettings()
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(16))
        }

        toggleButton = makeButton("Заблокировать касания", Color.parseColor("#10B981")) {
            if (!Settings.canDrawOverlays(this@MainActivity)) {
                Toast.makeText(
                    this@MainActivity,
                    "Сначала разрешите поверх других окон",
                    Toast.LENGTH_LONG
                ).show()
                openOverlaySettings()
            } else if (LockState.isLocked(this@MainActivity)) {
                TouchBlockService.stop(this@MainActivity)
            } else {
                TouchBlockService.start(this@MainActivity)
            }
            refreshUi()
        }

        permissionButton = makeButton("Разрешить поверх других окон", Color.parseColor("#334155")) {
            openOverlaySettings()
        }

        addTileButton = makeButton("Добавить плитку в шторку", Color.parseColor("#334155")) {
            requestAddTile()
        }

        val hint = TextView(this).apply {
            text = "Плитка «Блокировка экрана» в шторке: включение одним тапом. " +
                "Снять блокировку: та же плитка или удержание значка в правом нижнем углу 2 секунды."
            textSize = 13f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(toggleButton)
        root.addView(permissionButton)
        root.addView(addTileButton)
        root.addView(hint)
        setContentView(root)

        refreshUi()

        // Android 13+: уведомление фоновой службы.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun makeButton(label: String, color: Int, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setAllCaps(false)
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(36).toFloat()
                setColor(color)
            }
            setOnClickListener { onClick() }
            val p = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            p.setMargins(0, dp(8), 0, dp(8))
            layoutParams = p
        }

    private fun refreshUi() {
        val locked = LockState.isLocked(this)
        if (locked) {
            statusText.text = "Касания ЗАБЛОКИРОВАНЫ"
            statusText.setTextColor(Color.parseColor("#EF4444"))
            toggleButton.text = "Разблокировать"
        } else {
            statusText.text = "Касания разрешены"
            statusText.setTextColor(Color.parseColor("#10B981"))
            toggleButton.text = "Заблокировать касания"
        }
        permissionButton.visibility =
            if (Settings.canDrawOverlays(this)) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
        )
    }

    /** Android 13+: системный диалог «Добавить плитку в шторку». */
    private fun requestAddTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, "Добавьте плитку вручную: шторка → изменить", Toast.LENGTH_LONG).show()
            return
        }
        val statusBar = getSystemService(STATUS_BAR_SERVICE) as StatusBarManager
        statusBar.requestAddTileService(
            ComponentName(this, LockTileService::class.java),
            getString(R.string.tile_label),
            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_lock),
            Executors.newSingleThreadExecutor()
        ) { status ->
            val message = when (status) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Плитка добавлена в шторку"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Плитка уже в шторке"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "Плитку не добавили"
                else -> "Не удалось добавить плитку"
            }
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
