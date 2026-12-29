package com.discord.nyxoraz

import android.app.Activity
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.FrameLayout

class NyxorazEntry : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context?.applicationContext as? Application ?: return false
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                if (activity is NyxorazActivity) return
                val root = activity.window?.decorView as? FrameLayout ?: return
                if (root.findViewWithTag<Button>("nyxoraz_entry") != null) return
                val button = Button(activity).apply {
                    tag = "nyxoraz_entry"
                    text = "NX"
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#B46CFF"))
                    alpha = 0.92f
                }
                button.setOnClickListener {
                    activity.startActivity(Intent(activity, NyxorazActivity::class.java))
                }
                val lp = FrameLayout.LayoutParams(150, 120, Gravity.END or Gravity.BOTTOM)
                lp.rightMargin = 24
                lp.bottomMargin = 220
                root.addView(button, lp)
            }
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityStarted(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
        return true
    }
    override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): android.database.Cursor? = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
