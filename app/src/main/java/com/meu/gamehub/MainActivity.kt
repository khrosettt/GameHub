package com.meu.gamehub

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import rikka.shizuku.Shizuku

data class AppItem(val label: String, val pkg: String, val icon: Drawable)

class MainActivity : Activity() {

    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()
    private lateinit var floatSwitch: Switch
    private lateinit var adapter: BaseAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        floatSwitch = Switch(this).apply {
            text = "Abrir em janela flutuante"
            isChecked = true
        }
        val search = EditText(this).apply { hint = "Buscar app..." }
        val list = ListView(this)
        root.addView(floatSwitch)
        root.addView(search)
        root.addView(list)
        setContentView(root)

        all = loadApps()
        shown = all
        adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(i: Int) = shown[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, v: View?, p: ViewGroup?): View {
                val item = shown[i]
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, pad / 2, 0, pad / 2)
                }
                val size = (44 * resources.displayMetrics.density).toInt()
                row.addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(item.icon)
                    layoutParams = LinearLayout.LayoutParams(size, size)
                })
                row.addView(TextView(this@MainActivity).apply {
                    text = item.label
                    textSize = 17f
                    setPadding(pad, 0, 0, 0)
                })
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, i, _ -> launch(shown[i].pkg, floatSwitch.isChecked) }

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().trim()
                shown = if (q.isEmpty()) all else all.filter { it.label.contains(q, true) }
                adapter.notifyDataSetChanged()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }

    private fun loadApps(): List<AppItem> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { AppItem(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.loadIcon(packageManager)) }
            .filter { it.pkg != packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun launch(pkg: String, floating: Boolean) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            toast("Não consegui abrir esse app")
            return
        }
        if (!floating) {
            startActivity(intent)
            return
        }
        try {
            if (!Shizuku.pingBinder()) {
                toast("Abra o app Shizuku e inicie ele primeiro")
                return
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1)
                toast("Autorize o GameHub no Shizuku e toque no app de novo")
                return
            }
            val comp = intent.component!!.flattenToShortString()
            thread {
                val out = try { shizukuExec("am start --windowingMode 5 -n $comp") } catch (e: Throwable) { "Erro: ${e.message}" }
                runOnUiThread { if (out.contains("Error", true) || out.contains("Erro")) toast(out.take(200)) }
            }
        } catch (e: Throwable) {
            toast("Erro: ${e.message}")
        }
    }

    private fun shizukuExec(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        p.waitFor()
        return out
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
