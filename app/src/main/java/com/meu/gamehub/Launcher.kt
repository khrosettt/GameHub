package com.meu.gamehub

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import rikka.shizuku.Shizuku

data class AppItem(val label: String, val pkg: String, val icon: Drawable)

object Hub {
    fun loadApps(ctx: Context): List<AppItem> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .filter { it.pkg != ctx.packageName }
            .sortedBy { it.label.lowercase() }
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("hub", Context.MODE_PRIVATE)

    fun favs(ctx: Context): Set<String> = prefs(ctx).getStringSet("fav", emptySet()) ?: emptySet()

    fun toggleFav(ctx: Context, pkg: String): Boolean {
        val s = favs(ctx).toMutableSet()
        val added = if (s.contains(pkg)) { s.remove(pkg); false } else { s.add(pkg); true }
        prefs(ctx).edit().putStringSet("fav", s).apply()
        return added
    }

    fun toast(ctx: Context, msg: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() }
    }

    fun row(ctx: Context, item: AppItem, star: Boolean): View {
        val d = ctx.resources.displayMetrics.density
        val pad = (8 * d).toInt()
        val size = (40 * d).toInt()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(ImageView(ctx).apply {
                setImageDrawable(item.icon)
                layoutParams = LinearLayout.LayoutParams(size, size)
            })
            addView(TextView(ctx).apply {
                text = (if (star) "★ " else "") + item.label
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(pad * 2, 0, 0, 0)
            })
        }
    }

    fun launchFloating(ctx: Context, pkg: String): Boolean {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) { toast(ctx, "Não consegui abrir esse app"); return false }
        try {
            if (!Shizuku.pingBinder()) { toast(ctx, "Inicie o Shizuku primeiro"); return false }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1)
                toast(ctx, "Autorize o GameHub no Shizuku e tente de novo")
                return false
            }
        } catch (e: Throwable) { toast(ctx, "Erro: ${e.message}"); return false }
        val comp = intent.component!!.flattenToShortString()
        thread {
            val out = try { shell("am start --windowingMode 5 -n $comp") } catch (e: Throwable) { "Erro: ${e.message}" }
            if (out.contains("Error", true) || out.contains("Erro")) toast(ctx, out.take(200))
        }
        return true
    }

    private fun shell(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        p.waitFor()
        return out
    }
}
