package com.hantekllc.iptvrs.host

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** About, the locally accepted notice, and user-initiated GitHub updates. */
internal class CarAbout(private val activity: Activity) {
    private val preferences = activity.getSharedPreferences("car-about", Activity.MODE_PRIVATE)
    private val repository = "https://github.com/bieji-works/zap-n7"
    private val notice = """
        闪电台是一款免费的开源播放器，由 Zap（闪电台）项目适配车载 Android 系统。感谢 joeseesun、Patina IPTV 和所有贡献者。本项目与比亚迪、腾势及其他汽车厂商或内容平台无官方关联。

        请遵守道路交通安全法律法规。驾驶员行车时请勿观看视频或操作屏幕，请在驻车时操作。

        频道和节目来自第三方，播放地址、可用性、版权与内容由各自提供方负责。使用者应自行确认使用权限并遵守适用法律。

        软件按现状提供，兼容性、频道持续可用性和数据完整性无法保证。安装更新由用户自行确认，请自行评估风险。
    """.trimIndent()

    fun onStart() {
        if (!preferences.getBoolean("noticeAccepted", false)) {
            showNotice(required = true)
        } else {
            checkAutomatically()
        }
    }

    private fun showNotice(required: Boolean) {
        val dialog = AlertDialog.Builder(activity)
            .setTitle("使用协议与免责声明")
            .setMessage(notice)
            .setPositiveButton("我已知晓并同意") { _, _ ->
                preferences.edit().putBoolean("noticeAccepted", true).apply()
                if (required) checkAutomatically()
            }
            .setNegativeButton(if (required) "不同意并退出" else "关闭") { _, _ ->
                if (required) activity.finish()
            }
            .setCancelable(!required)
            .create()
        dialog.show()
    }

    fun show() {
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(10), dp(22), dp(16))
        }
        fun text(value: String, size: Float = 16f) {
            column.addView(TextView(activity).apply {
                this.text = value
                textSize = size
                setPadding(0, dp(8), 0, dp(8))
            })
        }
        fun button(label: String, click: () -> Unit) {
            column.addView(android.widget.Button(activity).apply {
                this.text = label
                isAllCaps = false
                setOnClickListener { click() }
            })
        }
        text("闪电台 ${BuildConfig.VERSION_NAME}", 22f)
        text("基于 joeseesun/zap 和 Patina IPTV，遵循 AGPL-3.0 开源协议。")
        button("检查在线更新") { checkUpdate(manual = true) }
        column.addView(android.widget.Switch(activity).apply {
            text = "自动检查更新"
            isChecked = preferences.getBoolean("autoUpdates", true)
            setOnCheckedChangeListener { _, checked ->
                preferences.edit().putBoolean("autoUpdates", checked).apply()
            }
        })
        button("使用协议与免责声明") { showNotice(required = false) }
        button("项目源码与发布页面") { openUrl(repository) }
        button("原项目") { openUrl("https://github.com/joeseesun/zap") }
        val images = LinearLayout(activity).apply { gravity = Gravity.CENTER }
        fun code(resource: Int, label: String) {
            images.addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(8), dp(8), dp(8))
                addView(ImageView(activity).apply {
                    setBackgroundColor(Color.WHITE)
                    setImageResource(resource)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = label
                }, LinearLayout.LayoutParams(dp(150), dp(150)))
                addView(TextView(activity).apply { text = label; gravity = Gravity.CENTER })
            })
        }
        code(R.drawable.car_account, "微信公众号 bieji")
        code(R.drawable.car_reward, "微信赞赏")
        column.addView(images)
        val scroll = ScrollView(activity).apply { addView(column) }
        AlertDialog.Builder(activity).setTitle("关于闪电台").setView(scroll)
            .setPositiveButton("关闭", null).show()
    }

    private fun checkAutomatically() {
        val last = preferences.getLong("lastUpdateCheck", 0)
        if (preferences.getBoolean("autoUpdates", true) && System.currentTimeMillis() - last >= 86_400_000L) {
            checkUpdate(manual = false)
        }
    }

    private fun checkUpdate(manual: Boolean) {
        if (manual) toast("正在检查更新")
        Thread {
            try {
                val connection = URL("https://api.github.com/repos/bieji-works/zap-n7/releases/latest")
                    .openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.setRequestProperty("User-Agent", "Zap-Android")
                val release = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(release)
                preferences.edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply()
                val version = json.getString("tag_name").removePrefix("v")
                val newer = newerVersion(version, BuildConfig.VERSION_NAME)
                val assets = json.getJSONArray("assets")
                var url: String? = null
                for (index in 0 until assets.length()) {
                    val asset = assets.getJSONObject(index)
                    val candidate = asset.optString("browser_download_url")
                    if (asset.optString("name").endsWith(".apk") &&
                        candidate.startsWith("$repository/releases/download/")) {
                        url = candidate
                        break
                    }
                }
                val download = url
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    when {
                        !newer -> if (manual) toast("当前已是最新版本")
                        download == null -> if (manual) toast("发布页没有可用的安装包")
                        else -> AlertDialog.Builder(activity)
                            .setTitle("发现新版本 $version")
                            .setMessage("更新由你主动安装。请确认车机处于适合操作的状态。")
                            .setNegativeButton("稍后", null)
                            .setPositiveButton("下载并安装") { _, _ -> download(download) }
                            .show()
                    }
                }
            } catch (_: Exception) {
                if (manual) activity.runOnUiThread { toast("检查更新失败，请检查网络后重试") }
            }
        }.start()
    }

    private fun download(url: String) {
        toast("正在下载更新，请稍候")
        Thread {
            val dir = File(activity.cacheDir, "car-updates")
            val partial = File(dir, "update.part")
            val apk = File(dir, "update.apk")
            try {
                check(dir.exists() || dir.mkdirs())
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 20000
                connection.readTimeout = 60000
                connection.setRequestProperty("User-Agent", "Zap-Android")
                check(connection.responseCode == HttpURLConnection.HTTP_OK)
                connection.inputStream.use { input ->
                    partial.outputStream().use { output -> input.copyTo(output) }
                }
                connection.disconnect()
                check(partial.length() > 1024 * 1024)
                check(partial.renameTo(apk))
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                    AlertDialog.Builder(activity).setTitle("下载完成")
                        .setMessage("系统会要求确认安装。")
                        .setNegativeButton("稍后", null)
                        .setPositiveButton("安装") { _, _ -> install(apk) }.show()
                }
            } catch (_: Exception) {
                partial.delete()
                activity.runOnUiThread { toast("下载失败，请检查网络后重试") }
            }
        }.start()
    }

    private fun install(apk: File) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.packageName)))
                toast("允许安装后，返回更新页面重新下载并安装")
                return
            }
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".updates", apk)
            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(
                uri, "application/vnd.android.package-archive",
            ).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) {
            toast("无法打开安装程序，请前往发布页面下载安装")
        }
    }

    private fun newerVersion(remote: String, local: String): Boolean {
        val pattern = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$")
        val a = pattern.matchEntire(remote)?.groupValues?.drop(1)?.map { it.toLongOrNull() ?: return false }
            ?: return false
        val b = pattern.matchEntire(local)?.groupValues?.drop(1)?.map { it.toLongOrNull() ?: return false }
            ?: return false
        for (index in a.indices) if (a[index] != b[index]) return a[index] > b[index]
        return false
    }

    private fun openUrl(url: String) {
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { toast("无法打开网页") }
    }

    private fun toast(message: String) = Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
}
