package app.ports.launcher.dados

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import app.ports.launcher.MainActivity
import app.ports.launcher.R

/** Mantém o processo vivo enquanto há download, mesmo com um jogo aberto na frente. Quem baixa é o Repositorio. */
class ServicoDownload : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CANAL, "Downloads", NotificationManager.IMPORTANCE_LOW))
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val aviso = Notification.Builder(this, CANAL).setSmallIcon(R.drawable.ph_download_simple).setContentTitle("Baixando").setContentIntent(abrir).setOngoing(true).build()
        startForeground(1, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        // se o Android matar o processo, o download morreu junto: não há o que retomar
        return START_NOT_STICKY
    }

    /** O Android 15 limita esse tipo de serviço a 6 h por dia. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    companion object {
        private const val CANAL = "downloads"
        fun ligar(c: Context) { try { c.startForegroundService(Intent(c, ServicoDownload::class.java)) } catch (_: IllegalStateException) { /* app fora da tela: baixa sem o serviço */ } }
        fun desligar(c: Context) { c.stopService(Intent(c, ServicoDownload::class.java)) }
    }
}
