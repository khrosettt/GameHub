package com.meu.gamehub

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Rect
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
            Toast.makeText(this, "Não consegui abrir esse app", Toast.LENGTH_SHORT).show()
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        try {
            if (floating) {
                val dm = resources.displayMetrics
                val w = (dm.widthPixels * 0.85).toInt()
                val h = (dm.heightPixels * 0.5).toInt()
                val left = (dm.widthPixels - w) / 2
                val top = (dm.heightPixels * 0.1).toInt()
                val opts = ActivityOptions.makeBasic()
                opts.setLaunchBounds(Rect(left, top, left + w, top + h))
                try {
                    ActivityOptions::class.java
                        .getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                        .invoke(opts, 5) // 5 = modo janela livre (freeform)
                } catch (e: Throwable) {
                    Toast.makeText(this, "Modo janela livre indisponível: ${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
                }
                startActivity(intent, opts.toBundle())
            } else {
                startActivity(intent)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Erro: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
