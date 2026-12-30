package com.metronome.toolshell

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.util.concurrent.Executors

/** 启动阶段只拉工具列表并渲染原生首页，不创建 WebView、不检查或下载任何工具包。 */
class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            setBackgroundColor(Color.WHITE)
        }
        val title = TextView(this).apply {
            text = "工具"
            textSize = 24f
            setTextColor(Color.rgb(17, 24, 39))
            gravity = Gravity.START
            setPadding(0, 0, 0, 32)
        }
        container.addView(title)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(list)
        setContentView(ScrollView(this).apply { addView(container) })

        loadTools(list)
    }

    private fun loadTools(list: LinearLayout) {
        io.execute {
            try {
                val arr = ApiClient.getArray("/client/tools")
                val tools = (0 until arr.length()).map { i ->
                    val obj = arr.getJSONObject(i)
                    ClientTool(
                        code = obj.optString("code"),
                        name = obj.optString("name"),
                        icon = obj.optString("icon"),
                        description = obj.optString("description"),
                        sort = obj.optInt("sort"),
                        version = obj.optString("version"),
                        packageHash = obj.optString("packageHash"),
                        fileSize = obj.optLong("fileSize")
                    )
                }
                runOnUiThread {
                    list.removeAllViews()
                    if (tools.isEmpty()) {
                        list.addView(errorView("暂无已发布的工具包"))
                        return@runOnUiThread
                    }
                    tools.forEach { tool -> list.addView(toolCard(tool)) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    list.removeAllViews()
                    list.addView(errorView("加载工具列表失败：${e.message}"))
                }
            }
        }
    }

    private fun toolCard(tool: ClientTool): Button {
        val label = buildString {
            append(tool.name)
            append("  ·  ")
            append(tool.version)
            if (tool.description.isNotBlank()) {
                append("\n")
                append(tool.description)
            }
        }
        return Button(this).apply {
            text = label
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(32, 32, 32, 32)
            setTextColor(Color.rgb(17, 24, 39))
            setBackgroundColor(Color.rgb(239, 246, 255))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ToolWebActivity::class.java).apply {
                    putExtra("code", tool.code)
                    putExtra("name", tool.name)
                })
            }
        }
    }

    private fun errorView(msg: String): TextView = TextView(this).apply {
        text = msg
        textSize = 15f
        setTextColor(Color.rgb(185, 28, 28))
        setPadding(0, 16, 0, 16)
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdownNow()
    }
}
