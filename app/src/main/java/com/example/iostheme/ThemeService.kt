package com.example.iostheme

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings

class ThemeService : Service() {
    private var registered = false

    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val pct = c.getSystemService(BatteryManager::class.java)
                        .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    Island.show(c, "Charging", "$pct%", Color.rgb(48, 209, 88), emoji = "⚡", bar = pct)
                    Sound.play(c)
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val name = try { d?.name } catch (e: SecurityException) { null } ?: "Bluetooth device"
                    when (i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)) {
                        BluetoothDevice.BOND_BONDING -> Island.card(c, name, "Pairing…")
                        BluetoothDevice.BOND_BONDED -> { Island.card(c, name, "Paired"); Sound.play(c) }
                    }
                }
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" ->
                    Island.cardBattery(i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1))
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val name = try { d?.name } catch (e: SecurityException) { null } ?: "Bluetooth device"
                    val lvl = try { d?.javaClass?.getMethod("getBatteryLevel")?.invoke(d) as? Int ?: -1 }
                              catch (e: Exception) { -1 }
                    Island.card(c, name, if (lvl in 0..100) "Connected · $lvl%" else "Connected")
                    Sound.play(c)
                }
            }
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("svc", "iOS Theme", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "svc")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("iOS Theme is running").build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        if (!registered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, filter, Context.RECEIVER_EXPORTED)
            else registerReceiver(rx, filter)
            registered = true
        }
        if (Settings.canDrawOverlays(this) && getSharedPreferences("p", 0).getBoolean("sb", true))
            StatusBar.show(this)
        return START_STICKY
    }

    override fun onDestroy() {
        if (registered) unregisterReceiver(rx)
        StatusBar.hide(this)
        super.onDestroy()
    }
}
