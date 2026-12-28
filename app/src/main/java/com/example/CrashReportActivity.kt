package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

private const val EXTRA_CRASH_TEXT = "extra_crash_text"
private const val TAG = "PitchMeetCrash"

fun installCrashReporter(context: Context) {
    val appContext = context.applicationContext
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    if (previousHandler is PitchMeetCrashHandler) return
    Thread.setDefaultUncaughtExceptionHandler(PitchMeetCrashHandler(appContext, previousHandler))
}

private class PitchMeetCrashHandler(
    private val appContext: Context,
    private val previousHandler: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val trace = sw.toString().take(4000)
        Log.e(TAG, "Uncaught exception on thread ${thread.name}: $trace")

        // Avoid infinite loops if CrashReportActivity itself throws
        if (trace.contains(CrashReportActivity::class.java.name)) {
            previousHandler?.uncaughtException(thread, throwable)
            return
        }

        try {
            val intent = Intent(appContext, CrashReportActivity::class.java).apply {
                putExtra(EXTRA_CRASH_TEXT, "${throwable::class.java.name}: ${throwable.message}\n\n$trace")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            appContext.startActivity(intent)
            Process.killProcess(Process.myPid())
            exitProcess(10)
        } catch (e: Exception) {
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}

class CrashReportActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashText = intent.getStringExtra(EXTRA_CRASH_TEXT) ?: "Unknown runtime error."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0E11"))
            setPadding(48, 96, 48, 64)
        }

        val title = TextView(this).apply {
            text = "PitchMeet hit a snag"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3F6FA"))
        }

        val subtitle = TextView(this).apply {
            text = "Tap Copy Details and paste this error in chat so I can fix the exact line."
            textSize = 14f
            setTextColor(Color.parseColor("#A8B3C2"))
            setPadding(0, 12, 0, 28)
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#14181F"))
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            )
        }

        val details = TextView(this).apply {
            text = crashText
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#FBBF24"))
            setTextIsSelectable(true)
        }
        scroll.addView(details)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }

        val copyBtn = Button(this).apply {
            text = "Copy Details"
            setOnClickListener {
                val cb = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cb?.setPrimaryClip(ClipData.newPlainText("PitchMeet error", crashText))
                Toast.makeText(this@CrashReportActivity, "Error details copied", Toast.LENGTH_SHORT).show()
            }
        }

        val restartBtn = Button(this).apply {
            text = "Try Again"
            setOnClickListener {
                val launch = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(launch)
                finish()
            }
        }

        buttonRow.addView(copyBtn)
        buttonRow.addView(restartBtn)

        root.addView(title)
        root.addView(subtitle)
        root.addView(scroll)
        root.addView(buttonRow)

        setContentView(root)
    }
}
