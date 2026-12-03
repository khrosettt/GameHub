package com.meu.gamehub

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Switch
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private var all: List<AppItem> = emptyList()
    private var shown: List<AppItem> = emptyList()
    private lateinit var adapter: BaseAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        val btnOn = Button(this).apply {
            text = "Ligar bolha flutuante"
            setOnClickListener { startBubble() }
        }
        val btnOff = Button(this).apply {
            text = "Desligar bolha"
            setOnClickListener { stopService(Intent(this@MainActivity, OverlayService::class.java)) }
        }
        val floatSwitch = Switch(this).apply { text = "Abrir em janela flutuante"; isChecked = true }
        val hint = TextView(this).apply { text = "Toque: abrir • Segure: favoritar ★ (a bolha mostra só os favoritos)" }
        val search = EditText(this).apply { hint = "Buscar app..." }
        val list = ListView(this)
        root.addView(btnOn); root.addView(btnOff); root.addView(floatSwitch)
        root.addView(hint); root.addView(search); root.addView(list)
        setContentView(root)

        all = Hub.loadApps(this)
        shown = all
        adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(i: Int) = shown[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, v: View?, p: ViewGroup?) =
                Hub.row(this@MainActivity, shown[i], Hub.favs(this@MainActivity).contains(shown[i].pkg))
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, i, _ ->
            val pkg = shown[i].pkg
            if (floatSwitch.isChecked) Hub.launchFloating(this, pkg)
            else packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
        }
        list.setOnItemLongClickListener { _, _, i, _ ->
            val on = Hub.toggleFav(this, shown[i].pkg)
            adapter.notifyDataSetChanged()
            Hub.toast(this, if (on) "Favoritado" else "Removido dos favoritos")
            true
        }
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

    private fun startBubble() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Hub.toast(this, "Permita 'Sobrepor a outros apps' e volte aqui")
            return
        }
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1)
            }
        } catch (e: Throwable) {}
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 2)
        startForegroundService(Intent(this, OverlayService::class.java))
    }
}
