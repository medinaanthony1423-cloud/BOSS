package com.boss.asistente

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var texto: TextView
    private var esperandoConfirmacion: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        texto = TextView(this).apply {
            text = "BOSS\n\nTócame y dime algo"
            textSize = 24f
        }
        val boton = Button(this).apply {
            text = "🎤 Hablar con BOSS"
            textSize = 20f
            setOnClickListener { escuchar() }
        }
        layout.addView(texto)
        layout.addView(boton)
        setContentView(layout)
        requestPermissions(
            arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS
            ), 1
        )
    }

    override fun onInit(status: Int) {
        tts.language = Locale("es", "ES")
    }

    private fun hablar(s: String) {
        texto.text = "BOSS: $s"
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "boss")
    }

    private fun escuchar() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dime, ¿qué quieres?")
        }
        startActivityForResult(intent, 10)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 10 || resultCode != RESULT_OK) return
        val orden = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.lowercase() ?: return
        texto.text = "Tú: $orden"
        ejecutar(orden)
    }

    private fun ejecutar(o: String) {
        if (esperandoConfirmacion != null) {
            if (o.contains("sí") || o.contains("si") || o.contains("mándalo") || o.contains("mandalo")) {
                val ok = BossNotificationService.responder(esperandoConfirmacion!!)
                hablar(if (ok) "Listo, mensaje enviado" else "No pude enviarlo, esa notificación ya no está")
            } else {
                hablar("Ok, no lo mando")
            }
            esperandoConfirmacion = null
            return
        }

        when {
            o.contains("qué hora") || o.contains("que hora") ->
                hablar("Son las " + SimpleDateFormat("h:mm a", Locale("es")).format(Date()))

            o.contains("batería") || o.contains("bateria") -> {
                val nivel = (getSystemService(BATTERY_SERVICE) as BatteryManager)
                    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                hablar("Te queda $nivel por ciento de batería")
            }

            o.contains("quién me escribió") || o.contains("quien me escribio") ||
            o.contains("último mensaje") || o.contains("ultimo mensaje") ->
                hablar(BossNotificationService.ultimoMensaje ?: "No tienes mensajes nuevos que yo haya visto")

            o.startsWith("respóndele") || o.startsWith("respondele") || o.startsWith("responde") -> {
                val msg = o.substringAfter("que ").trim()
                if (msg.isBlank() || msg == o) {
                    hablar("¿Qué le respondo?")
                } else {
                    esperandoConfirmacion = msg
                    hablar("¿Le mando '$msg'? Dime sí o no")
                }
            }

            o.contains("linterna") -> {
                val cm = getSystemService(CAMERA_SERVICE) as CameraManager
                cm.setTorchMode(cm.cameraIdList[0], o.contains("prende") || o.contains("enciende"))
                hablar("Listo")
            }

            o.contains("música") || o.contains("musica") -> {
                val cancion = o.substringAfter("pon")
                    .replace("música", "").replace("musica", "").trim()
                val uri = Uri.parse(
                    "https://www.youtube.com/results?search_query=" +
                    Uri.encode(cancion.ifBlank { "música" })
                )
                startActivity(Intent(Intent.ACTION_VIEW, uri))
                hablar("Poniendo $cancion")
            }

            o.contains("whatsapp") -> abrirApp("com.whatsapp", "WhatsApp")
            o.contains("youtube") -> abrirApp("com.google.android.youtube", "YouTube")
            o.contains("instagram") -> abrirApp("com.instagram.android", "Instagram")

            o.contains("llama a") -> {
                val numero = o.filter { it.isDigit() }
                if (numero.length >= 7) {
                    startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:$numero")))
                    hablar("Llamando")
                } else {
                    hablar("Dime el número completo, todavía no busco por nombre en esta versión")
                }
            }

            else -> hablar("Eso todavía no lo sé hacer. Prueba: qué hora es, pon música, abre WhatsApp, o respóndele que voy en camino")
        }
    }

    private fun abrirApp(paquete: String, nombre: String) {
        val intent = packageManager.getLaunchIntentForPackage(paquete)
        if (intent != null) {
            startActivity(intent)
            hablar("Abriendo $nombre")
        } else {
            hablar("No tienes $nombre instalado")
        }
    }
}
