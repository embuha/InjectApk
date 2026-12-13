package app.froud.testapp

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Deliberately fragile app used to validate InjectApk end to end: each button
 * triggers a different crash class so the captured stack trace can be compared
 * with what the analyzer predicted.
 */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#101112"))
            setPadding(40, 60, 40, 40)
        }

        root.addView(
            TextView(this).apply {
                text = "InjectApk Test Harness"
                textSize = 22f
                setTextColor(Color.WHITE)
            }
        )
        root.addView(
            TextView(this).apply {
                text = "Pilih jenis crash untuk memverifikasi laporan."
                textSize = 12f
                setTextColor(Color.parseColor("#9AA0A6"))
                setPadding(0, 12, 0, 30)
            }
        )

        button(root, "Java: IllegalStateException") { throw IllegalStateException("injectapk-test: state invalid") }
        button(root, "Java: NullPointerException") { val value: String? = null; value!!.length }
        button(root, "Java: StackOverflowError") { recurse(0) }
        button(root, "Native: SIGSEGV") { Process.sendSignal(Process.myPid(), 11) }
        button(root, "ANR: block main thread 25s") { Thread.sleep(25_000) }
        button(root, "Memory: allocate 512MB") { allocate() }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun button(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(
            Button(this).apply {
                text = label
                textSize = 13f
                isAllCaps = false
                setOnClickListener { action() }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = 14 }
            }
        )
    }

    private fun recurse(depth: Int): Int = recurse(depth + 1) + 1

    private fun allocate() {
        val chunks = ArrayList<ByteArray>()
        while (true) {
            chunks.add(ByteArray(8 * 1024 * 1024))
        }
    }
}
