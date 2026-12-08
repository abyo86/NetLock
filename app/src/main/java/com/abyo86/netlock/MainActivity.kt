package com.abyo86.netlock

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val blockedPackages = linkedSetOf<String>()
    private val appRows = linkedMapOf<String, LinearLayout>()
    private lateinit var appList: LinearLayout
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        blockedPackages.addAll(
            getSharedPreferences(PREFS, MODE_PRIVATE)
                .getStringSet(KEY_BLOCKED, emptySet()).orEmpty()
        )
        render()
        showWelcomeMessage()
    }

    private fun showWelcomeMessage() {
        AlertDialog.Builder(this)
            .setTitle("أهلاً وسهلاً")
            .setMessage("أهلاً وسهلاً بكم في تطبيق عبود عظله ❤️")
            .setPositiveButton("يلا نبدأ", null)
            .setCancelable(true)
            .show()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(16))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(0xFF080F20.toInt())
        }

        root.addView(TextView(this).apply {
            text = "NetLock"
            textSize = 30f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(0xFF38BDF8.toInt())
        }, match())

        root.addView(TextView(this).apply {
            text = "اضغط على صورة التطبيق لمنع الإنترنت عنه"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(12))
            setTextColor(0xFFE2E8F0.toInt())
        }, match())

        statusText = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF7DD3FC.toInt())
            setPadding(0, 0, 0, dp(10))
        }
        root.addView(statusText, match())

        val scroll = ScrollView(this)
        appList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(appList)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(TextView(this).apply {
            text = "لإرجاع الإنترنت، اضغط على صورة التطبيق مرة ثانية"
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(8))
            setTextColor(0xFF94A3B8.toInt())
        }, match())

        root.addView(TextView(this).apply {
            text = "إيقاف الحظر عن الكل"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(dp(12), dp(13), dp(12), dp(13))
            background = rounded(0xFFDC2626.toInt(), 14)
            setOnClickListener {
                blockedPackages.clear()
                saveSelection()
                stopBlocking()
                refreshRows()
            }
        }, LinearLayout.LayoutParams(-1, dp(50)))

        setContentView(root)
        loadApps()
        refreshRows()
    }

    private fun loadApps() {
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter {
                pm.getLaunchIntentForPackage(it.packageName) != null &&
                    it.packageName != packageName
            }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        appList.removeAllViews()
        appRows.clear()

        apps.forEach { app ->
            val pkg = app.packageName
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(0xFF111D33.toInt(), 16)
                isClickable = true
                isFocusable = true
                setOnClickListener { toggleApp(pkg) }
            }

            val icon = ImageView(this).apply {
                setImageDrawable(pm.getApplicationIcon(app))
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = pm.getApplicationLabel(app).toString()
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))

            val name = TextView(this).apply {
                text = pm.getApplicationLabel(app).toString()
                textSize = 16f
                setTextColor(0xFFF8FAFC.toInt())
                setPadding(dp(12), 0, dp(8), 0)
            }
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))

            val state = TextView(this).apply {
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(7), dp(10), dp(7))
                tag = "state"
            }
            row.addView(state, LinearLayout.LayoutParams(-2, -2))

            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(8)
            appList.addView(row, params)
            appRows[pkg] = row
        }
    }

    private fun toggleApp(pkg: String) {
        if (blockedPackages.contains(pkg)) blockedPackages.remove(pkg)
        else blockedPackages.add(pkg)

        saveSelection()
        refreshRows()

        if (blockedPackages.isEmpty()) {
            stopBlocking()
            return
        }

        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            startActivityForResult(prepare, VPN_REQUEST)
        } else {
            startBlocking()
        }
    }

    private fun refreshRows() {
        appRows.forEach { (pkg, row) ->
            val state = row.findViewWithTag<TextView>("state") ?: return@forEach
            if (blockedPackages.contains(pkg)) {
                state.text = "محظور"
                state.setTextColor(0xFFFFFFFF.toInt())
                state.background = rounded(0xFFDC2626.toInt(), 20)
            } else {
                state.text = "يعمل"
                state.setTextColor(0xFFBAE6FD.toInt())
                state.background = rounded(0xFF164E63.toInt(), 20)
            }
        }
        statusText.text = "التطبيقات المحظورة: ${blockedPackages.size}"
    }

    private fun saveSelection() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putStringSet(KEY_BLOCKED, blockedPackages.toSet())
            .apply()
    }

    private fun startBlocking() {
        val intent = Intent(this, BlockVpnService::class.java)
            .putStringArrayListExtra(
                BlockVpnService.EXTRA_PACKAGES,
                ArrayList(blockedPackages)
            )
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent)
        else startService(intent)
        Toast.makeText(this, "تم تحديث حظر الإنترنت", Toast.LENGTH_SHORT).show()
    }

    private fun stopBlocking() {
        startService(
            Intent(this, BlockVpnService::class.java)
                .setAction(BlockVpnService.ACTION_STOP)
        )
        Toast.makeText(this, "تم إرجاع الإنترنت للتطبيقات", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VPN_REQUEST) {
            if (resultCode == RESULT_OK && blockedPackages.isNotEmpty()) {
                startBlocking()
            } else {
                Toast.makeText(
                    this,
                    "لازم توافق على طلب الاتصال حتى يشتغل الحظر",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun match() =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    companion object {
        private const val VPN_REQUEST = 701
        private const val PREFS = "netlock_settings"
        private const val KEY_BLOCKED = "blocked_packages"
    }
}
