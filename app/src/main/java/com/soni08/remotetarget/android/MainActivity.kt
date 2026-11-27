package com.soni08.remotetarget.android

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("android_daemon_prefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#F9FAFB")) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 64)
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val idInput = EditText(this).apply { hint = "アカウントID"; setText(prefs.getString("login_id", "")) }
        val pwInput = EditText(this).apply {
            hint = "パスワード (PW)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("password", ""))
        }
        val keyInput = EditText(this).apply { hint = "接続キー"; setText(prefs.getString("connect_key", "")) }
        val ansInput = EditText(this).apply { hint = "秘密の質問の答え"; setText(prefs.getString("secret_answer", "")) }
        val status = TextView(this).apply { text = "状態: バックグラウンドサービス常時起動中" }

        root.addView(TextView(this).apply { text = "RemoteTargetAndroidDaemon"; textSize = 19f })
        root.addView(idInput)
        root.addView(pwInput)
        root.addView(keyInput)
        root.addView(ansInput)
        root.addView(Button(this).apply {
            text = "保存して常時稼働を開始"
            setOnClickListener {
                prefs.edit()
                    .putString("login_id", idInput.text.toString().trim())
                    .putString("password", pwInput.text.toString())
                    .putString("connect_key", keyInput.text.toString().trim())
                    .putString("secret_answer", ansInput.text.toString())
                    .putString("channel_id", "")
                    .putString("session_token", "")
                    .apply()
                RemoteTargetService.startService(this@MainActivity)
                status.text = "状態: 保存完了・バックグラウンド常時稼働中"
            }
        })
        root.addView(status)

        scroll.addView(root)
        setContentView(scroll)
        RemoteTargetService.startService(this)
    }
}
