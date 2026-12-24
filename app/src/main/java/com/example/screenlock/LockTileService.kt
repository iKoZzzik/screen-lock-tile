package com.example.screenlock

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast

/**
 * Плитка в шторке быстрых настроек: включает и снимает блокировку касаний.
 * Сам оверлей держит TouchBlockService (foreground service), плитка только
 * переключает состояние.
 */
class LockTileService : TileService() {

    override fun onClick() {
        super.onClick()

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Сначала разрешите поверх других окон",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(MainActivity.EXTRA_OPEN_OVERLAY_SETTINGS, true)
            startActivity(intent)
            return
        }

        if (LockState.isLocked(this)) {
            TouchBlockService.stop(this)
        } else {
            TouchBlockService.start(this)
        }
        syncTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        tile.state = if (LockState.isLocked(this)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        /** Просит систему перечитать состояние плитки (например, после unlock через значок). */
        fun requestUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                requestListeningState(
                    context,
                    android.content.ComponentName(context, LockTileService::class.java)
                )
            }
        }
    }
}
