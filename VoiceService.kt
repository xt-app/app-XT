package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.net.URLEncoder

class VoiceService : Service() {

    // தமிழ் பெயர் to contacts-ல் உள்ள பெயர். தேவையானதைச் சேர்க்கலாம்.
    private val aliases = mapOf(
        "பாஸ்" to "Boss",
        "ரஞ்சித்" to "Ranjith"
    )

    private var sr: SpeechRecognizer? = null
    private val h = Handler(Looper.getMainLooper())
    private var tamil = true

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("v", "Voice", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "v")
            .setContentTitle("குரல் உதவியாளர் கேட்கிறது")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }
        listen()
        return START_STICKY
    }

    private fun listen() {
        sr?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        sr = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) {
                val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t != null) handle(t)
                again()
            }
            override fun onError(e: Int) { again() }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (tamil) "ta-IN" else "en-IN")
        r.startListening(i)
    }

    private fun again() {
        tamil = !tamil
        h.postDelayed({ listen() }, 700)
    }

    private fun handle(t: String) {
        val s = t.lowercase()
        if (Regex("யூ ?டி?யூப்|யூட்யூப்|youtube|you tube").containsMatchIn(s)) {
            val q = s
                .replace(Regex("(யூ ?டி?யூப்|யூட்யூப்|youtube|you tube)\\S*"), " ")
                .replace(Regex("\\b(go to|open|search|play|for|the|in)\\b|சர்ச்|பண்ணு|பண்ணுங்க|போடு|ஓபன்|கோ டு|போய்"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val u = Uri.parse("https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8"))
            val yt = Intent(Intent.ACTION_VIEW, u)
                .setPackage("com.google.android.youtube")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(yt)
            } catch (e: Exception) {
                startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } else if (Regex("call|கால்|கூப்பிடு|அழை").containsMatchIn(s)) {
            val num = findNumber(s) ?: return
            startActivity(
                Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun findNumber(s: String): String? {
        val names = ArrayList<String>()
        for ((k, v) in aliases) {
            if (s.contains(k)) names.add(v)
        }
        for (w in s.split(" ")) {
            if (w.length > 2) names.add(w)
        }
        val col = ContactsContract.CommonDataKinds.Phone.NUMBER
        for (n in names) {
            val c = contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(col),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%" + n + "%"),
                null
            )
            c?.use {
                if (it.moveToFirst()) return it.getString(0)
            }
        }
        return null
    }

    override fun onDestroy() {
        sr?.destroy()
        super.onDestroy()
    }
}
