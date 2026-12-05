package com.ehab.arkeyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(pad, pad, pad, pad)
        col.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val title = TextView(this)
        title.text = "ArKeyboard"
        title.textSize = 26f
        col.addView(title)

        val info = TextView(this)
        info.text = "١) فعّل الكيبورد من الزر الأول.\n٢) اختره كالكيبورد الحالي من الزر الثاني.\n٣) جرّب الكتابة في الحقل بالأسفل."
        info.textSize = 16f
        info.setPadding(0, pad / 2, 0, pad / 2)
        col.addView(info)

        val b1 = Button(this)
        b1.text = "تفعيل الكيبورد"
        b1.setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        col.addView(b1)

        val b2 = Button(this)
        b2.text = "اختيار الكيبورد"
        b2.setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }
        col.addView(b2)

        val et = EditText(this)
        et.hint = "جرّب الكيبورد هنا"
        col.addView(et)

        val sv = ScrollView(this)
        sv.addView(col)
        setContentView(sv)
    }
}
