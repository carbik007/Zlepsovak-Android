package cz.zlepsovak.webapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ShopMessaging : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel("novinky", "Akce a novinky", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        manager.notify(System.currentTimeMillis().toInt(), NotificationCompat.Builder(this, "novinky").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(message.notification?.title ?: message.data["title"] ?: "Zlepsovak.cz").setContentText(message.notification?.body ?: message.data["body"] ?: "Novinky v e-shopu").setContentIntent(intent).setAutoCancel(true).build())
    }
}
