package com.mikonoma.remindmed.evals

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.mikonoma.noteparser.engines.GoogleGemini
import com.mikonoma.remindmed.RemindMedApp
import com.mikonoma.remindmed.ui.RemindMedTheme
import kotlinx.coroutines.launch
import java.io.File

/**
 * Reads the notes of the evals with one of Gemini's two models, as scripts/eval-on-phone.sh asks. It is a page, and keeps the screen on, because
 * the phone's model answers only an app that is open.
 */
class EvalActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val graph = (application as RemindMedApp).graph
        val model = intent.getStringExtra("model").orEmpty()
        val collector = ReplyCollector(File(filesDir, "evals"), model) { question ->
            if (model == GoogleGemini.PHONE_MODEL.id) graph.phoneModel.ask(question) else graph.onlineModel.ask(question)
        }
        setContent {
            RemindMedTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.Center) { Text("$model\n${collector.progress.collectAsStateWithLifecycle().value}") }
                }
            }
        }
        lifecycleScope.launch { collector.collect() }
    }
}
