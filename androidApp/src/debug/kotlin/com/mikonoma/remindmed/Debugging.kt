package com.mikonoma.remindmed

import android.content.Context
import org.fuusio.kide.devtools.mcp.KideMcpServer
import org.fuusio.kide.devtools.mcp.start

/** Lets a computer connected by `adb` read and control the screens (docs/debugging.md). Release builds don't contain any of it. */
fun startDebugging(context: Context) {
    KideMcpServer.start(context)
}
