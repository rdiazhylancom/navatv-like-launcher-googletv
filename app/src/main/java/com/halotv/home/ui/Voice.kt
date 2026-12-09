package com.halotv.home.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/** Returns a function that opens Google's voice input and passes the spoken text to [onText]. */
@Composable
fun rememberVoiceInput(onText: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val cb = rememberUpdatedState(onText)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { cb.value(it) }
        }
    }
    return {
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
            // Skip Android's "complete action using" chooser: Google TV's own voice service (katniss) first.
            val katniss = Intent(i).setPackage("com.google.android.katniss")
            launcher.launch(if (katniss.resolveActivity(ctx.packageManager) != null) katniss else i)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "Voice input isn't available on this TV", Toast.LENGTH_SHORT).show()
        }
    }
}

/** Spoken links: "dot" becomes a period and spaces are removed. */
fun spokenToLink(s: String) = s.lowercase().replace(" dot ", ".").replace(" slash ", "/").replace(" colon ", ":").replace(" ", "")
