package com.pubgstream.vpn

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var connect: Button
    private lateinit var importButton: Button
    private var config: Config? = null
    private var tunnel: AppTunnel? = null
    private var backend: GoBackend? = null
    private var isUp = false

    private val pickConfig = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) loadConfig(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        backend = GoBackend(this)
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 48, 32, 48)
            setBackgroundColor(0xFF07111F.toInt())
        }
        val title = TextView(this).apply {
            text = "PUBG STREAM"
            textSize = 30f
            setTextColor(0xFF36C5F0.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "WIREGUARD VPN"
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "ابتدا فایل کانفیگ WireGuard را وارد کن"
            textSize = 16f
            setTextColor(0xFFB8C7D9.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 40, 0, 24)
        }
        importButton = Button(this).apply {
            text = "انتخاب فایل کانفیگ (.conf)"
            setOnClickListener { pickConfig.launch(arrayOf("text/*", "application/octet-stream")) }
        }
        connect = Button(this).apply {
            text = "اتصال"
            isEnabled = false
            setOnClickListener { toggleVpn() }
        }
        val note = TextView(this).apply {
            text = "برای اتصال واقعی، کانفیگ معتبر و سرور فعال WireGuard لازم است."
            textSize = 12f
            setTextColor(0xFF8FA3B8.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        root.addView(importButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(connect, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
        root.addView(note)
        setContentView(root)
    }

    private fun loadConfig(uri: Uri) {
        try {
            contentResolver.openInputStream(uri).use { stream ->
                requireNotNull(stream) { "امکان خواندن فایل وجود ندارد" }
                val text = BufferedReader(InputStreamReader(stream)).readText()
                require(text.contains("[Interface]") && text.contains("[Peer]")) {
                    "فایل، کانفیگ معتبر WireGuard نیست"
                }
                config = Config.parse(text.byteInputStream())
                tunnel = AppTunnel()
                status.text = "کانفیگ بارگذاری شد؛ آماده اتصال"
                connect.isEnabled = true
            }
        } catch (e: Exception) {
            status.text = "خطا در خواندن کانفیگ: ${e.message ?: "نامشخص"}"
            connect.isEnabled = false
        }
    }

    private fun toggleVpn() {
        val cfg = config ?: return
        val t = tunnel ?: return
        try {
            if (!isUp) {
                val intent = GoBackend.VpnService.prepare(this)
                if (intent != null) {
                    startActivityForResult(intent, 701)
                    pendingConnect = true
                } else {
                    startTunnel(cfg, t)
                }
            } else {
                backend?.setState(t, Tunnel.State.DOWN, null)
                isUp = false
                connect.text = "اتصال"
                status.text = "اتصال قطع شد"
            }
        } catch (e: Exception) {
            status.text = "خطا: ${e.message ?: "اتصال ناموفق"}"
        }
    }

    private var pendingConnect = false

    @Deprecated("Handled for Android VPN consent result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 701 && resultCode == Activity.RESULT_OK && pendingConnect) {
            pendingConnect = false
            val cfg = config
            val t = tunnel
            if (cfg != null && t != null) startTunnel(cfg, t)
        } else if (requestCode == 701) {
            pendingConnect = false
            status.text = "مجوز VPN داده نشد"
        }
    }

    private fun startTunnel(cfg: Config, t: AppTunnel) {
        Thread {
            try {
                backend?.setState(t, Tunnel.State.UP, cfg)
                runOnUiThread {
                    isUp = true
                    connect.text = "قطع اتصال"
                    status.text = "درخواست اتصال ارسال شد"
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "اتصال ناموفق: ${e.message ?: "خطای نامشخص"}" }
            }
        }.start()
    }

    private class AppTunnel : Tunnel {
        override fun getName(): String = "PUBG_STREAM"
        override fun onStateChange(newState: Tunnel.State) {}
    }
}
