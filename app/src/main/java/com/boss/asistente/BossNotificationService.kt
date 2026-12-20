package com.boss.asistente

import android.app.Notification
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BossNotificationService : NotificationListenerService() {
    companion object {
        var ultimoMensaje: String? = null
        private var ultimaNotificacion: StatusBarNotification? = null
        private var servicio: BossNotificationService? = null

        fun responder(texto: String): Boolean {
            val sbn = ultimaNotificacion ?: return false
            val accion = sbn.notification.actions
                ?.firstOrNull { it.remoteInputs != null } ?: return false
            val intent = Intent()
            val bundle = Bundle()
            accion.remoteInputs.forEach {
                bundle.putCharSequence(it.resultKey, texto)
            }
            RemoteInput.addResultsToIntent(accion.remoteInputs, intent, bundle)
            return try {
                accion.actionIntent.send(servicio, 0, intent)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    override fun onListenerConnected() {
        servicio = this
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val titulo = extras.getString(Notification.EXTRA_TITLE) ?: return
        val mensaje = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
        if (sbn.packageName == packageName) return
        ultimoMensaje = "$titulo dice: $mensaje"
        ultimaNotificacion = sbn
    }
}
