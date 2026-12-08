package com.abyo86.netlock

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val checks = linkedMapOf<String, CheckBox>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26, 24, 26, 20)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(0xFFF5F6FA.toInt())
        }
        root.addView(TextView(this).apply {
            text = "NetLock"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(0xFF172554.toInt())
        }, match())

        root.addView(TextView(this).apply {
            text = "اختار التطبيقات اللي تريد تمنع عنها الإنترنت"
            textSize = 16f
            setPadding(0, 16, 0, 12)
            setTextColor(0xFF334155.toInt())
        }, match())

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        checks.clear()
        apps.forEach { app ->
            val cb = CheckBox(this).apply {
                text = pm.getApplicationLabel(app).toString()
                textSize = 16f
                tag = app.packageName
                setTextColor(0xFF111827.toInt())
                setPadding(4, 9, 4, 9)
            }
            checks[app.packageName] = cb
            list.addView(cb, match())
        }

        root.addView(Button(this).apply {
            text = "حظر الإنترنت عن المحدد"
            setOnClickListener { requestVpn() }
        }, match())
        root.addView(Button(this).apply {
            text = "إيقاف الحظر"
            setOnClickListener {
                startService(Intent(this@MainActivity, BlockVpnService::class.java).setAction(BlockVpnService.ACTION_STOP))
                Toast.makeText(this@MainActivity, "تم إيقاف الحظر", Toast.LENGTH_SHORT).show()
            }
        }, match())
        setContentView(root)
    }

    private fun requestVpn() {
        val selected = ArrayList(checks.filterValues { it.isChecked }.keys)
        if (selected.isEmpty()) {
            Toast.makeText(this, "حدد تطبيق واحد على الأقل", Toast.LENGTH_SHORT).show()
            return
        }
        val prepare = VpnService.prepare(this)
        if (prepare != null) startActivityForResult(prepare, VPN_REQUEST)
        else startBlocking(selected)
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VPN_REQUEST && resultCode == RESULT_OK) {
            startBlocking(ArrayList(checks.filterValues { it.isChecked }.keys))
        } else if (requestCode == VPN_REQUEST) {
            Toast.makeText(this, "وافِق على طلب VPN حتى يعمل الحظر", Toast.LENGTH_LONG).show()
        }
    }

    private fun startBlocking(packages: ArrayList<String>) {
        val intent = Intent(this, BlockVpnService::class.java)
            .putStringArrayListExtra(BlockVpnService.EXTRA_PACKAGES, packages)
        if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
        Toast.makeText(this, "تم تشغيل NetLock", Toast.LENGTH_LONG).show()
    }

    private fun match() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    companion object { private const val VPN_REQUEST = 701 }
}
